# SpareBirds for iOS

Native Swift 6 + SwiftUI app for iOS 17 and later. It uses Observation (`@Observable`) and `NavigationStack`, with supabase-swift for the backend. It follows `docs/contract.md` and `docs/product-rules.md`, and its visual reference is `mockups/a2-unified.html` (the "Mobile app" row).

## Run it

```bash
brew install xcodegen
```
```bash
cd ios && xcodegen generate
```
```bash
open ios/SpareBirds.xcodeproj
```

`project.yml` is the source of truth, and the generated `SpareBirds.xcodeproj` is committed as well. After you change `project.yml`, re-run `xcodegen generate`.

Build and test from the command line:
```bash
cd ios && xcodebuild test -project SpareBirds.xcodeproj -scheme SpareBirds -destination 'platform=iOS Simulator,name=iPhone 17 Pro'
```

## Backend config

```bash
cp ios/Config/Secrets.example.xcconfig ios/Config/Secrets.xcconfig
```
Fill in `SUPABASE_URL` and the **anon/publishable** key. The file is git-ignored. Never put the service-role key in the app.

The values flow from `Config/App.xcconfig` (which does `#include? "Secrets.xcconfig"`) into Info.plist, and from there to `AppConfig.load()`. Without them the app still launches and shows **Backend not configured**.

Optional settings:
- **Google:** native Google sign-in needs `GOOGLE_IOS_CLIENT_ID`, `GOOGLE_WEB_CLIENT_ID` and `GOOGLE_REVERSED_CLIENT_ID`.
- **Apple:** Sign in with Apple needs a development team with the capability, and the Apple provider enabled in Supabase.

## Design tokens

`project.yml` references `../design/dist/SpareBirdsTokens.swift` directly. There's no copy, so the sync step is just:
```bash
node design/build-tokens.mjs
```
Re-run it after editing `design/tokens.json`, then rebuild.

The fonts Alfa Slab One and Hind (SIL OFL; licences in `SpareBirds/Resources/Fonts`) are bundled and registered under `UIAppFonts`.

## Layout

| Path | What |
|---|---|
| `SpareBirds/Core` | `AppConfig`, the DTOs (`Models.swift`), the `SpareBirdsService` protocol and the `LiveService` Supabase implementation, error-code → copy mapping, IST and en-IN formatting, the availability grid, `AppModel` (session, sign-in gate, pending action), location, Apple/Google helpers, and the push seam |
| `SpareBirds/Design` | Theme: fonts with Dynamic Type, boards, buttons, chips, the segmented control, cards |
| `SpareBirds/Features` | Auth (sign-in screen, gate sheet), Onboarding (preferences), Explore (swipe stack, detail), Post, MySlots (lists, posted detail with Realtime), Community, Profile (person and business) |
| `SpareBirds/App/PreviewFixtures.swift` | **DEBUG only.** Sample data for SwiftUI previews and screenshots. Release builds contain only `LiveService`. |

## Screenshots

```bash
ios/scripts/screenshots.sh
```
This builds the app, installs it on a simulator and launches it with `-demo <screen>` to capture every screen into `ios/build/screenshots/`. The available screens are: `signin`, `signin-business`, `preferences`, `explore`, `gate`, `post`, `myslots`, `myslots-business`, `posted`, `community`, `profile`, `profile-business` and `notconfigured`. Demo mode is DEBUG-only and uses `PreviewFixtures`.

## Push notifications

APNs is out of scope for now. `PushRegistering` (in `Core/Services.swift`) is the seam: `AppModel` calls `register(userID:)` on sign-in and `unregister()` on sign-out. Today it's a no-op.
