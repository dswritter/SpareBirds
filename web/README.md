# SpareBirds web

Next.js 16 (App Router, TypeScript, Tailwind v4) on the shared Supabase backend (`../supabase`, contract in `../docs/contract.md`).

```bash
npm install
```
```bash
cp .env.example .env.local
```
```bash
npm run dev
```

`.env.local` takes only `NEXT_PUBLIC_SUPABASE_URL` and `NEXT_PUBLIC_SUPABASE_ANON_KEY`. Without them, every screen still renders with a "Backend not configured" state.

## How it's put together

- **Auth and writes run on the server.** Sign-in (phone OTP, email OTP, Google) and every RPC or insert goes through Server Actions in `src/app/actions.ts`. `@supabase/ssr` keeps the session in **httpOnly** cookies (`src/lib/supabase/server.ts`), and `src/proxy.ts` refreshes it on each request.
- **Realtime** (live applicant lists, the bell badge) uses a browser client with no stored session. The server passes it the short-lived access token (`src/lib/supabase/realtime.ts`, `src/components/live.tsx`).
- **CSP:** `src/proxy.ts` sets a per-request nonce with `strict-dynamic`, so every page renders dynamically (`connection()` in the root layout) and Cache Components is off. `next.config.ts` adds the other security headers. No `dangerouslySetInnerHTML` anywhere.
- **Guest gate:** Book, Apply, Post, Save, Write, Like and Reply open the sign-in dialog with the slot shown. The pending action travels in the URL (`?resume=book.<id>`), so it also survives the Google redirect, and `Resumer` finishes it once you're signed in.
- **Times** are shown in IST and **money** in en-IN ₹ (`src/lib/format.ts`). RPC error codes map to copy in `src/lib/errors.ts`.
- **Types:** `src/lib/database.types.ts` is hand-written from the migrations. Once a project is linked, replace it with `supabase gen types typescript --project-id <id> > src/lib/database.types.ts`.
- **Design tokens:** `npm run tokens` (also runs before `dev` and `build`) copies `../design/dist/tokens.css` into `src/styles/tokens.css`. `globals.css` ports the mockup's component styles onto those tokens.
- **Places seam:** `src/components/location-input.tsx`. Swap `CoordinatesField` for an autocomplete that calls `onChange({ lat, lng, addressText, areaText, city })`.

## Routes

| Route | Screen |
|---|---|
| `/` | Explore (guest OK): preference bar, feed by day, detail panel (`?slot=`) |
| `/signin`, `/onboarding` | Sign in / sign up, then preferences (`?edit=1` from Profile) |
| `/post` | Post a slot with a live board preview |
| `/my-slots` | Applied ↔ Posted, applicants, confirm/pass, attendance, reviews |
| `/community` | Posts by kind, linked slot with Book, likes, replies (`?post=`) |
| `/profile`, `/u/[id]` | Own profile (person or business) and public profiles |
| `/notifications`, `/messages` | Bell inbox; Messages placeholder (no backend yet) |
