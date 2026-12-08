# SpareBirds API contract

This is the one contract shared by **web (Next.js)**, **Android (Kotlin)** and **iOS (Swift)**. Every client talks to the same Supabase project:

- **Reads** go through PostgREST, with row-level security applied.
- **Writes that involve another person** go through the RPC functions below.

If the schema changes, change it here first, with a new migration in `supabase/migrations/`. Then regenerate types for every client.

Source of truth: `supabase/migrations/*.sql`. This file explains it.

## Clients

| Platform | SDK | Auth storage |
|---|---|---|
| Web | `@supabase/supabase-js` + `@supabase/ssr` | httpOnly cookies (SSR) |
| Android | `io.github.jan-tennert.supabase` (supabase-kt): `auth-kt`, `postgrest-kt`, `storage-kt`, `realtime-kt` | EncryptedSharedPreferences / DataStore |
| iOS | `supabase-swift` (`Supabase` package) | Keychain |

Every client gets **only** `SUPABASE_URL` and the **anon/publishable key**. The service-role key never ships in an app or a browser bundle.

**Types:**
- Web: `supabase gen types typescript --project-id <id> > web/src/lib/database.types.ts`
- Android and iOS: mirror the DTOs below by hand as `@Serializable` data classes and `Codable` structs (snake_case JSON).

## Auth

| Flow | Call |
|---|---|
| **Phone OTP** (primary) | `signInWithOtp({ phone: "+91XXXXXXXXXX" })`, then `verifyOtp({ phone, token, type: "sms" })`. The OTP is delivered by the `send-sms-hook` Edge Function through the project's existing OTP provider. |
| Email (secondary) | `signInWithOtp({ email })` or a magic link. Verification emails go through Resend, configured as Supabase Auth's custom SMTP. |
| Google | `signInWithOAuth({ provider: "google" })` on web, native Google sign-in + `signInWithIdToken` on Android/iOS. |
| Sign-up metadata | Pass `options.data = { display_name, is_business, business_name }` on the **first** OTP request. A trigger creates `profiles`, `profile_private` and `preferences`. `is_business` only takes effect when `business_name` is set, and **it cannot be changed by the client afterwards**. |
| Guest | No session. Guests may call `slots_nearby`, `slot_details` and `profile_stats`, and read `profiles`, `reviews` and `community_*`. Anything else returns `AUTH_REQUIRED` or an RLS denial, and the client opens the sign-in gate. |

## Tables clients read directly

| Table | Who can read | Client-writable columns |
|---|---|---|
| `profiles` | everyone | own row: `display_name, business_name, bio, avatar_path, home_area, city, skills, languages` |
| `profile_private` | owner | `gender, home_location, emergency_contact_name, emergency_contact_phone` |
| `preferences` | owner | `scope, radius_km, categories, availability, min_pay, women_safe_first, include_remote, city, onboarded_at` |
| `slots` | everyone (except drafts). **`location`, `address_text` and `report_note` are not selectable**: use `slot_details`. | own: `title, description, report_note` (create via `create_slot`) |
| `applications` | applicant + the slot's poster | none (RPC only) |
| `reviews` | everyone | none (`leave_review`) |
| `saved_workers` | owner (poster) | insert/delete own |
| `community_posts` | everyone | insert own, update `title, body`, delete own |
| `post_likes`, `post_replies` | everyone | insert/delete own |
| `notifications` | owner | `read_at` |

`preferences.onboarded_at` is set when the user saves or skips the first-run preferences step; clients show that step only while it is null. `include_remote` (default true) mixes remote slots into the nearby and city feeds. `city` overrides the profile city for the city scope (null = profile city).

`preferences.availability` is a 21-character string of `0` and `1`: Monday→Sunday × (morning, afternoon, evening). For example, `000000000000000111111` means all of Saturday and Sunday.

**Realtime:** subscribe to `applications` (filter `slot_id=eq.<id>`) for live applicant lists, and to `notifications` (filter `user_id=eq.<me>`) for the bell badge.

## RPC functions

Call them as `supabase.rpc('<name>', { ...params })`. Parameters are named exactly as shown.

| Function | Who | Purpose / notes |
|---|---|---|
| `slots_nearby(p_lat, p_lng, p_scope, p_radius_km, p_city, p_from, p_to, p_categories, p_min_pay, p_limit, p_offset, p_include_remote)` | guest + signed in | **The Explore feed.** `p_scope` is `nearby` (needs lat/lng; radius 1–50 km), `city` (matches `p_city`) or `remote` (remote only). For `nearby` and `city`, remote slots are added when `p_include_remote` is true (the default). Only open and full slots inside `[p_from, p_to)`. Boosted slots come first, then by start time, then distance. Returns `distance_m` (null for remote) and `seats_taken`. Max 50 per page. |
| `slot_details(p_slot_id)` | guest + signed in | jsonb. Adds `address_text`, `report_note`, `lat` and `lng` **only** for the poster and confirmed people. Includes `my_application` and `is_mine`. |
| `create_slot(p_title, p_category, p_starts_at, p_ends_at, p_pay_per_person, p_seats, p_is_remote, p_lat, p_lng, p_address_text, p_area_text, p_city, p_description, p_report_note, p_booking_mode, p_policy, p_publish)` | signed in (people **and** businesses) | Must start more than 30 minutes from now. On-ground slots need lat/lng. `p_publish=false` saves a draft. |
| `cancel_slot(p_slot_id)` | poster | Cancels the slot and notifies everyone who applied. |
| `book_slot(p_slot_id, p_note)` | signed in, **not business** | `instant` mode: confirmed into the lowest free seat, or `waitlisted` if full. `approve` mode: `applied`. Enforces the booking policy. |
| `withdraw_application(p_application_id)` | applicant | Withdrawing a confirmed seat inside **18 hours** of the start becomes `late_cancel`, which lowers the show-up rate. In instant mode the freed seat goes to the first person on the waitlist. |
| `confirm_applicant(p_application_id)` | poster | Moves an `applied` or `waitlisted` person into a seat. |
| `decline_applicant(p_application_id)` | poster | |
| `mark_attendance(p_application_id, p_attended, p_payment)` | poster, after the start | Marks the person `completed` (with `paid_upi`, `paid_cash` or `unpaid`) or `no_show`. The slot becomes `completed` when nobody is left in `confirmed`. |
| `leave_review(p_slot_id, p_subject_id, p_rating, p_body)` | either side of a completed booking | 1–5 stars, upsert. |
| `profile_stats(p_user_id)` | everyone | `slots_done, no_shows, late_cancels, show_up_rate (0–100 or null), rating_avg, rating_count, slots_posted` |
| `my_earnings(p_from, p_to)` | self | `earned, earned_slots, awaiting, paid_out, expected`, in rupees. A record only: money is settled off-platform. |
| `my_slot_counts()` | self | `applied_upcoming, posted_upcoming, new_applicants, is_business`. Drives the **Applied ↔ Posted** toggle. |

### Error codes

Functions raise SQLSTATE `P0001` with one of these codes as the message. Clients map each code to copy; never show the raw message.

`AUTH_REQUIRED`, `LOCATION_REQUIRED`, `INVALID_LOCATION`, `SLOT_NOT_FOUND`, `SLOT_CLOSED`, `SLOT_FULL`, `SLOT_STARTS_TOO_SOON`, `SLOT_NOT_STARTED`, `OWN_SLOT`, `BUSINESS_CANNOT_APPLY`, `POLICY_WOMEN_ONLY`, `POLICY_SAVED_ONLY`, `POLICY_VERIFIED_ONLY`, `ALREADY_APPLIED`, `CANNOT_REAPPLY`, `CANNOT_WITHDRAW`, `APPLICATION_NOT_FOUND`, `INVALID_STATE`, `ATTENDANCE_LOCKED`, `REVIEW_NOT_ALLOWED`

On `AUTH_REQUIRED`, the client opens the sign-in gate with the slot preserved, then retries the same action after sign-in.

## States

```
slot:         draft → open ⇄ full → locked (2 h before start, by cron) → completed
                         ↘ cancelled (poster)
application:  applied → confirmed → completed | no_show
              waitlisted → confirmed (promoted or confirmed by poster)
              any active → withdrawn | late_cancel (applicant) | declined (poster)
```

Show-up rate = `completed / (completed + no_show + late_cancel)`.

## Storage

- `avatars` (public): `<user_id>/<uuid>.jpg|png|webp`, at most 2 MB. Save the path in `profiles.avatar_path`.
- `id-documents` (private, **upload-only**): `<user_id>/<uuid>.jpg|png|pdf`, at most 5 MB. Only the verification pipeline (service role) reads them and sets `profiles.id_verified`.

## Notifications and email

Booking events insert rows into `notifications`. A Database Webhook on `INSERT` calls the `notify-email` Edge Function, which sends the email through Resend to users with a verified email. Native apps also register for push (FCM/APNs); a push sender Edge Function is a follow-up. Housekeeping runs from pg_cron: `lock_due_slots` every 10 minutes and `queue_reminders` every 15.

## Explore → sign-in gate (all clients)

1. A guest browses `slots_nearby` (with a city default, or the device location if the user allows it).
2. They tap **Book**, **Apply**, **Post** or **Save**. If there's no session, the client shows the sign-in sheet with the slot context.
3. After sign-in, the client re-runs the pending action and lands back on the same slot.
