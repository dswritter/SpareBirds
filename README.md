# SpareBirds

A marketplace for weekend and time-slot jobs. Anyone can pick up a slot or post one. Businesses can sign up to post only. India-first. Live at [sparebirds.com](https://sparebirds.com).

| Folder | What |
|---|---|
| `supabase/` | Backend: Postgres + PostGIS migrations, RLS, RPC functions, seed data, Edge Functions (OTP hook, email) |
| `web/` | Next.js web app |
| `android/` | Native Android app: Kotlin + Jetpack Compose |
| `ios/` | Native iOS app: Swift + SwiftUI |
| `design/` | `tokens.json`, the generator and the generated platform tokens |
| `docs/` | `contract.md` (API), `product-rules.md` (behaviour), `setup.md` (backend setup) |
| `mockups/` | Approved HTML mockups. `a2-unified.html` is the reference |

Start with `docs/product-rules.md` and `docs/contract.md`. All three clients build against the same Supabase project and contract.

Database check. This runs on a throwaway local Postgres + PostGIS, with no Docker or Supabase project needed. Each `== n` section prints what it expects, and the `ERROR` lines are deliberate rejections that check the security rules:
```bash
bash supabase/tests/run.sh
```

Design tokens:
```bash
node design/build-tokens.mjs
```
