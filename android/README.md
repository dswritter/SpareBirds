# SpareBirds for Android

The native app: Kotlin, Jetpack Compose (Material 3, themed entirely with SpareBirds tokens), Hilt, Navigation Compose and supabase-kt (auth, postgrest, storage, realtime) on the Ktor OkHttp engine. It uses minSdk 26 and compiles and targets API 37 (Android 17; compileSdk 37.2 because Compose 1.13 needs it). The application id is `app.sparebirds`.

The app builds against `docs/contract.md` and `docs/product-rules.md`. The visual reference is the "Mobile app" row in `mockups/a2-unified.html`.

## Run it

```bash
cp local.properties.example local.properties
```

Fill in `sdk.dir`, `SUPABASE_URL` and `SUPABASE_ANON_KEY`. `local.properties` is git-ignored. Only use the anon/publishable key, never the service-role key. Then:

```bash
./gradlew assembleDebug lint
```

```bash
./gradlew installDebug
```

- **Without a URL or key, the app still launches.** It opens on a "Backend not configured" screen. "Look around anyway" enters the app, and each data screen then shows the same notice.
- **Google sign-in** also needs `GOOGLE_WEB_CLIENT_ID`: the *Web* OAuth client id configured on Supabase's Google provider. The app's SHA-1 must be registered on an Android OAuth client in the same Google Cloud project. Until then the Google button says it isn't set up.
- **Auth redirects** use `sparebirds://auth-callback`. Add it to Supabase → Authentication → URL configuration.

### Design tokens

`app/src/main/java/app/sparebirds/design/SpareBirdsTokens.kt` is a copy of `design/dist/SpareBirdsTokens.kt`. After editing `design/tokens.json`:

```bash
node ../design/build-tokens.mjs && ./gradlew :app:syncDesignTokens
```

`preBuild` depends on `checkDesignTokens`, so the build fails if the copy drifts from `design/dist`.

### Screen previews (debug only)

Before a Supabase project exists, the debug build's "Backend not configured" screen has a "Preview screens with sample data" button. It renders each screen's stateless composable with synthetic UI state, so the screens can be compared with the mockup. You can also open one preview directly:

```bash
adb shell am start -S -n app.sparebirds/.MainActivity --ei preview 3
```

Indices follow the gallery list: 0 sign-up, 1 and 2 preferences, 3 Explore, 4 gate, 5 Post, 6 My slots, 7 posted detail, 8 Community, 9 person profile, 10 business profile, 11 slot detail.

The sample data lives in `src/debug`, and release builds ship an empty list. It is not a mock backend: no data path reads from it.

## Layout

| Package | What |
|---|---|
| `core` | `BackendConfig` (BuildConfig), `AppError` (contract codes → copy), `Fmt` (IST times, en-IN ₹), categories |
| `data` | DTOs mirroring the contract, repositories (`Auth`, `Slot`, `Profile`, `Community`), `LocalStore` (DataStore), `LocationProvider` (FusedLocationProvider) |
| `di` | `Backend` (the single `SupabaseClient`, or null when not configured), app scope, push binding |
| `push` | `PushRegistrar` seam (no-op). FCM plugs in here |
| `ui/gate` | `SignInGate`: holds the pending action and re-runs it after sign-in |
| `ui/*` | One package per feature, each with a `…ViewModel` and a stateless `…Screen(state, callbacks)` |

## What's wired (all against the real contract)

- **Auth**
  - Phone OTP: `signInWith(OTP)` with `display_name`, `is_business` and `business_name` metadata, then `verifyPhoneOtp(SMS)`.
  - Google: Credential Manager (hashed nonce), then `signInWith(IDToken)`.
  - Guests: "Skip for now, just look around".
  - The session is stored by `SettingsSessionManager` over **EncryptedSharedPreferences** (AES-256, Keystore master key) and excluded from backups.
- **Preferences**
  - Two steps: scope, radius slider (1–20 km), the 7×3 availability grid saved as the 21-character string, and women-safe first. Then work types and minimum pay.
  - Saved on the device for guests, and to `preferences` when signed in. Skippable.
- **Explore**
  - `slots_nearby` with device location after an optional permission prompt. Without location it falls back to `city` scope (the profile's city, or Bengaluru).
  - The swipe stack: drag left skips and drag right books. There are also Skip / Book (or Apply) / Save buttons and accessibility custom actions.
  - "Why" lines are derived from the user's preferences.
  - Tapping a card opens `slot_details`. The address and reporting note show only for insiders.
  - Business accounts get no Book button and see "Business accounts can't book slots".
- **Sign-in gate**
  - Book, Apply, Save, Post, Write, Like and Reply open a bottom sheet that keeps the slot in view. After sign-in, the same action re-runs.
  - A server `AUTH_REQUIRED` re-opens the gate.
- **Post**: `create_slot` with category, IST date and times, seats, pay, policy, booking mode, and remote or on-ground. On-ground slots are pinned with device location, plus area, address, report note and city. "Save draft" sends `p_publish=false`.
- **My slots**
  - Applied and Posted lists. The toggle shows only when `my_slot_counts()` reports both, and never for businesses.
  - Each view hints at the other.
  - Lists are grouped into this week, this weekend, next week, later and earlier. Locally saved slots appear under Applied.
  - The bell reads `notifications` and marks them read.
- **Posted detail**
  - Seat fill, then Applied, Confirmed and Suggested tabs. Applicants are sorted by show-up rate (`profile_stats`).
  - Confirm and Pass call `confirm_applicant` and `decline_applicant`.
  - After the start, `mark_attendance` records UPI, cash, unpaid or no-show.
  - Save or remove regulars, and `cancel_slot`.
  - The applicant list updates live through Realtime on `applications`, filtered by `slot_id`.
- **Community**: Stories, Tips, Shout-outs and Questions. A linked slot shows with a Book button. Like, replies and Write (with an optional link to one of your open slots) go through the tables under RLS.
- **Profile (person)**: `profile_stats`, `my_earnings` for the month plus four weekly bars, an earnings detail sheet (week, month, all time), the last 10 boards with misses struck through, preferences, a WhatsApp toggle, profile editing and sign-out.
- **Profile (business)**: slots posted, paid-on-time rate, rating from workers, regulars, spend (`my_earnings.paid_out`), people this month, business details editing and account type.
- **Errors and accessibility**: every RPC code maps to copy and raw messages are never shown. Every control has a content description or label, and touch targets are 48dp.

## Needs the live project to verify

These paths are built and compile, but haven't run end to end because no Supabase project exists yet:

- OTP send and verify through `send-sms-hook`.
- Google ID-token sign-in.
- Every RPC and table read under real RLS, including the embedded selects:
  - `slot:slots(...)`
  - `slots!inner(...)` with the `slots.poster_id` filter
  - `profiles!worker_id`
- Realtime on `applications`.
- The deep-link callback.

## Contract gaps

Each gap below is followed by what the app does about it today.

1. **Saving a slot has nowhere to go.** There is no `saved_slots` table, and `saved_workers` is poster → worker only. Explore's Save is kept on the device, so it doesn't sync to web or iOS.
2. **Drafts can't be published.** `create_slot(p_publish=false)` makes a draft, but `status` isn't client-writable and there's no `publish_slot` RPC. "Drafts" can only copy a draft into a new slot.
3. **`slots_nearby` takes no availability or women-safe input.** Women-safe first is a client-side re-rank (women-only and verified posters first). Availability only feeds the "why" lines.
4. **There's no RPC for suggested workers or for inviting one.** The Suggested tab shows the poster's `saved_workers` who haven't applied, with no invite action.
5. **There are no like or reply counts.** PostgREST aggregates are off, so the app embeds `post_likes(user_id)` and `post_replies(id)` and counts them on the client. That won't scale; count columns or a view are needed.
6. **"Paid on time" has no server definition.** The app computes it as completed bookings with `payment_status <> 'unpaid'` on the poster's slots. There is no GSTIN or business-verification field ("GST & owner ID verified" in the mockup), so the app shows only `id_verified`.
7. **There's no WhatsApp opt-in column.** The Profile toggle is device-local.
8. **There's no `device_tokens` table for push.** `PushRegistrar` is the seam waiting for it.
9. **Delivery doesn't match the mockup's OTP button.** The mockup says "Send OTP on WhatsApp", but `send-sms-hook` sends through the SMS provider. The button says "Send OTP".
10. **There's no geocoding or place search.** `create_slot` needs lat/lng, so on-ground slots use "Use my current location" and the poster can't drop a pin elsewhere.
11. **Stats and earnings need one call each.** Applicant stats call `profile_stats` once per applicant. The weekly earnings bars call `my_earnings` once per week. Batch or by-week variants would help.
12. **Guests have no city.** When there's no profile city or location, the app falls back to "Bengaluru" (the launch city).
13. **Some mockup numbers have no source.** The mockup's community author line ("31 slots · 100% show-up") and "Poster pays on time, 23 of 23 slots" on Explore cards would need stats per author or poster in the payload. The app shows the area, or a verified or business line, instead.
14. **`docs/setup.md` doesn't cover Android Google sign-in.** It needs the web client id and the SHA-1 registration.
