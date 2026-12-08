# Product rules (all platforms)

These rules come from the approved design, mockup A2 (`mockups/a2-unified.html`), and from PRODUCT.md. Web, Android and iOS must behave identically.

## Accounts
- There is **one account type** for everyone. Any person can both apply to slots and post them, and there is no mode switch.
- At sign-up, an **"I'm a business"** checkbox asks for a business name. Business accounts only **post**:
  - Hide Book and Apply on slot cards and details, showing "Business accounts can't book slots".
  - My nest shows **Hosting only**, with no toggle.
  - Profile shows **spend** instead of earnings.
- The server also enforces this: `book_slot` rejects business accounts with `BUSINESS_CANNOT_APPLY`.

## First run
1. Sign up or log in (phone OTP first, with Google and email as alternatives), with **"Skip for now, just look around"**.
2. Preferences: radius (nearby, a whole city that can differ from the profile's, or remote only), "Also show remote work" for nearby and city, the weekly availability grid, work types, minimum pay, and women-safe first. This step is skippable.
   - It is shown **once per account**: saving or skipping sets `preferences.onboarded_at`, and later sign-ins (any method, any device) go straight on. Preferences stay editable from Profile and Explore.
3. Explore.

## Guest mode
- Guests can browse Explore, slot details (without the exact address), Community and public profiles.
- **Book, Apply, Post, Save, Write, Like and Reply** open the sign-in gate. After sign-in, return to the same screen and finish the action.

## Navigation
- **Mobile tabs:** Explore · My nest · **Post** (centre, yellow) · Community · Profile.
- **Web top bar:** Explore · My nest · Community · Messages, plus a "Post a slot" button and the avatar, which links to Profile.

## My nest
User-facing wording: the tab is **My nest**, the lists are **Going** and **Hosting**, and the Explore feed is titled **Up for grabs**. Code, routes and API names keep `my-slots`, `applied` and `posted`.
- There are two lists: **Going** (slots I booked or applied to) and **Hosting** (slots I created, with their applicants).
- Show the **Going ↔ Hosting toggle only when the user has both**, using `my_slot_counts()`. Each badge shows its count.
- Each view hints at the other, for example "5 new applicants on slots you're hosting".
- **Posted detail:** the seat fill, then tabs for Applied, Confirmed and Suggested. Applicants are sorted by show-up rate, with Confirm and Pass on each.

## Community (replaces Earnings)
- There are four post kinds: Story, Tip, Shout-out and Question.
- A post may link one of the author's own slots, which shows inline with a Book button.

## Profile
- **Person:**
  - Stats: show-up rate, slots done, rating, slots posted.
  - The last 10 slots as boards, with a missed one struck through.
  - Skills, settings, and earnings, which are recorded as slots are marked complete. They include what you paid out on your own posts.
- **Business:** slots posted, paid-on-time rate, rating from workers, regulars (saved workers), spend, and business details.

## Safety
- A slot's exact address, pin and reporting note are visible **only** to the poster and confirmed people.
- Booking policies are anyone verified, women only (checked server-side against private gender data) and saved workers only.
- Gender is private, never shown on a profile, and only used to enforce women-only slots.

## Time and money
- Store times as UTC and show them in IST. A time-slot board reads like "SAT 10 AM – 2 PM".
- Money is in whole rupees (₹), formatted for `en-IN`, e.g. ₹1,200.
- The cancellation window is 18 hours. Lineups lock 2 hours before the start.

## Design
- Use the tokens in `design/tokens.json`; run `node design/build-tokens.mjs` to regenerate them.
- Alfa Slab One is used **only** for the time-slot board, the wordmark and big numbers. Everything else is in Hind.
- Each category has one colour: events red, promo mustard (with dark text), tuition green, remote blue.
- The visual reference is `mockups/a2-unified.html`.
