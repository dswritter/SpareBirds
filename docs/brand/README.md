# SpareBirds logo: "Clock perch"

A bird perched on a clock whose hands open from 10 to 2, the highlighted slot. Every SVG here is pure paths: the wordmark is outlined from Alfa Slab One, so nothing depends on an installed font.

## The idea

**Spare hours, and someone ready to fill them.**

- **The clock** is the product: on SpareBirds the unit of work is a time slot, not a job.
- **The highlighted wedge, 10 to 2,** is one slot, the same one used on every example board: `SAT 10 AM – 2 PM · ₹600`.
- **The hands at 10 and 2** also open like a pair of wings: the hours are ready to take off.
- **The bird** is the person with spare hours, perched on top of their time and ready to land a slot. A bird lands, does the work and flies on: short, time-bound work with no long commitment.
- **Blue and yellow** are the colours of Indian road and shop signs, and they stay readable in sunlight on a mid-range phone.
- **The offset shadow** on the ring is the sign painter's drop shadow, the same one on the wordmark and the slot boards.

## Files

| File | Use it for |
|---|---|
| `logo-horizontal.svg` | Default logo on light backgrounds: site header, documents, decks |
| `logo-horizontal-on-dark.svg` | On signboard blue (`#16348A`) or darker: the app top bar, dark slides |
| `logo-mark.svg` / `logo-mark-on-dark.svg` | The mark alone, when the name is already on screen |
| `logo-wordmark.svg` / `logo-wordmark-on-dark.svg` | The name alone, e.g. the in-app top bar (matches `.wordmark` in the mockups) |
| `logo-mark-mono-ink.svg` / `logo-mark-mono-white.svg` | One-colour printing: stamps, T-shirts, newspaper ads, photocopied posters |
| `app-icon.svg` → `png/app-icon-1024.png` | App Store / Play Store icon. Square and opaque; the store applies the rounding |
| `app-icon-yellow.svg` | Alternate icon on painted yellow |
| `favicon.svg`, `png/favicon-32.png`, `png/apple-touch-icon-180.png` | Web favicon and iOS home-screen bookmark. A simplified mark (thicker ring, bigger bird, no ticks) for 16–48 px |
| `ic_launcher_foreground.xml` | Android adaptive-icon foreground, kept inside the 66 dp safe zone |
| `png/social-avatar-800.png` | Instagram, LinkedIn, WhatsApp Business and X profile picture (safe in a circle crop) |
| `png/og-image-1200x630.png` | Link previews (Open Graph / Twitter card) for sparebirds.com |

## Rules
- **Clear space:** keep at least the ring's thickness × 3 empty on every side.
- **Minimum size:** horizontal logo 96 px wide on screen, 25 mm in print. Below 48 px, use `favicon.svg`.
- **Colours:** only the brand tokens: signboard blue `#16348A`, board ink `#0D2265`, painted yellow `#FFC62B`, mustard `#E9A800`. Don't recolour the bird alone, add gradients, or stretch the mark.
- **On blue, the clock and bird are yellow; on light or yellow, they turn blue.** Never put a yellow bird on yellow.
- **The hands always read 10 and 2.** Don't animate them to other times in static uses; the wedge is the slot.

## Where it's used
- **Web:** `web/src/app/icon.svg` (a copy of `favicon.svg`). Still to add: `apple-icon.png` and `opengraph-image.png` from `png/`.
- **Android:** `android/app/src/main/res/drawable/ic_launcher_foreground.xml` (a copy of `ic_launcher_foreground.xml`), on `@color/board`.
- **iOS:** `ios/SpareBirds/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png` (a copy of `png/app-icon-1024.png`).

After rebuilding, copy those three files again.

## Rebuild
```bash
pip install fonttools pillow
python3 docs/brand/build-brand.py
```
PNG export also needs Google Chrome or Chromium on the PATH.
