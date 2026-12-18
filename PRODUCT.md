# Product

<!-- impeccable:product-schema 1 -->

## Platform

android + web

## Users

Android home-screen customizers spanning two complementary loops:
- **Curators & customizers (Android app):** Start from a built-in wallpaper, widget or icon style in its tab's Starters, or bring one in with a link or QR code, test taps and tweak colors/timezones/labels in one tap via Quick Globals, connect local API tokens safely on-device, and enable widgets directly onto Home (`requestPinAppWidget`).
- **Makers & tinkerers (Web Studio):** Design or remix widgets on a real screen with a mouse, drag-and-drop blocks, marquee multi-select, Pro KWGT formulas/JSON, and AI prompting — then beam them straight to Android via QR code or `alloy://import#w=...`.

## Product Purpose

Alloy is an open-source, privacy-first **engine**: the widget and theme compiler and renderers, two authoring studios (Studio and Theme Studio) and Docs on the web, and a **native Android runtime** (`dev.vulcanlauncher.alloy`) that draws widgets, live wallpapers and icons. It is not a catalog or store: browsing other people's themes and widgets lives on a separate site, which hands items to the app through the same `alloy://import` / `https://alloy.vulcanlauncher.dev/open#...` links and QR codes. Those links are the stable contract between the two. All heavy widget authoring lives on the Web (`web/studio.html` and `web/themes.html`) where visual creation actually feels great; the Android app stays lean, calm, and rock-solid as the **Native Skia Runtime**, **Personalizer**, and **Bridge** (rendering widgets onto any launcher, piping phone sensors/calendar/media/Tasker/local API keys, and handling taps with zero persistent notification).

## Positioning

KWGT-level native rendering and formula power without KWGT's cramped phone editor, ads, trackers, or persistent notification — make on the web, scan/tap to bridge, customize Globals, and enable on Android in seconds.

Alloy is an engine, not a store: no catalog, browse or marketplace pages on alloy.vulcanlauncher.dev or in the app.

## Operating Context

- **Web (`web/studio.html` + `web/themes.html` + `web/docs.html`):** Zero-backend browser studio & theme engine with live canvas previews, QR code bridge, 1-tap `alloy://` deep links, `#w=` / `#theme=` hash auto-load for remixing, and AI JSON authoring.
- **Android (`dev.vulcanlauncher.alloy`):** three daylight tabs, **Wallpapers · Widgets · Icons**, with a round copper **Scan** at the dock's end and a **Themes** button (the current set's palette) next to Settings in the top bar. Every tab has the same switch: **Starters** (built-in examples of what the engine can do, shipped in the APK; no network, no store, no accounts) and **Yours** (what the user added or scanned). Widgets made on the web get in by **Scan QR** (paste a link lives inside Scan) or **a link** (`alloy://import#w=...` / `https://alloy.vulcanlauncher.dev/#w=...`; an unchanged built-in widget uses the short `#p=<id>`); Alloy reads the kind from the link and files it in its tab. A theme link (`#theme=`) asks which parts to add (wallpaper, widgets, icons; an optional `"parts"` hint preselects them) and files each in its own tab. No in-app marketplace, catalog, file import, or share-sheet import; browsing other people's widgets happens on a separate site that sends them here through those same links.
  1. **Wallpapers** — the built-in live wallpapers and the current set's three still scenes (chips: Live / Still). Live ones go on through Android's wallpaper picker; a still one is set by Alloy after it asks. Yours marks each *Live now* or *Not set*, and the set's still wallpaper *On Home* only when Android lets Alloy check.
  2. **Widgets** — built-in widgets with size chips; Yours lists the user's widgets, each *On Home* or *Not placed*; tapping one opens its sheet (preview, customize, Add to Home, Edit on web, copy link).
  3. **Icons** — one card per icon style, recolored by palette chips; tapping one applies it to the current set. Yours shows the pack in use (export, or pick an installed Alloy pack in the launcher) and the user's apps, each tappable for its own color or a themed Home shortcut. Alloy never claims to know which icon pack a launcher uses.
  4. **Settings** — offline-only, connected services (local token vault), web studio address, backup/restore, update mode, permissions.
- Works on Vulcan Launcher and any Android launcher via 6 standard AppWidget slots (`1×1`, `2×2`, `4×1`, `4×2`, `4×4`, `5×2`) and Android 8+ `requestPinAppWidget()`.

## Capabilities and Constraints

- Native Android runtime built with Kotlin + Jetpack Compose Material 3 (`minSdk 26`, `targetSdk 36`).
- 11 composable native canvas layers + full `$...$` formula engine + BBCode + offline NOAA astronomy + Tasker/MacroDroid `ACTION_SET_VAR` bridge.
- Privacy-first: global **Offline-only** shield; zero ads, analytics, or cloud accounts; 3rd-party API auth headers stay strictly on-device and never export.
- F-Droid clean (`dependenciesInfo { includeInApk = false }`).

## Brand Commitments

- **Name:** Alloy
- **Package:** `dev.vulcanlauncher.alloy`
- **File format:** `.vwgt` / `vwgt-2` JSON + `#theme=` link codec (with legacy `vulcan-card-1` and Kustom `.kwgt`/`.klwp` import support)
- **Light-first daylight UI:** Clean white/light primary workspace across both Android and Web Studio.
