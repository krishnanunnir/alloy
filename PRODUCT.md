# Product

<!-- impeccable:product-schema 1 -->

## Platform

android + web

## Users

Android home-screen customizers spanning two complementary loops:
- **Curators & customizers (Android app):** Pick a built-in widget from the Gallery or scan one from the web, test taps and tweak colors/timezones/labels in one tap via Quick Globals, connect local API tokens safely on-device, and enable widgets directly onto Home (`requestPinAppWidget`).
- **Makers & tinkerers (Web Studio):** Design or remix widgets on a real screen with a mouse, drag-and-drop blocks, marquee multi-select, Pro KWGT formulas/JSON, and AI prompting — then beam them straight to Android via QR code or `alloy://import#w=...`.

## Product Purpose

Alloy is an open-source, privacy-first **Web Widget Studio + Android Marketplace & Enabler Bridge** (`dev.vulcanlauncher.alloy`). All heavy widget authoring lives on the Web (`web/studio.html`) where visual creation actually feels great; the Android app stays lean, calm, and rock-solid as the **Marketplace**, **Personalizer**, and **Native Bridge** (rendering widgets onto any launcher, piping phone sensors/calendar/media/Tasker/local API keys, and handling taps with zero persistent notification).

## Positioning

KWGT-level native rendering and formula power without KWGT's cramped phone editor, ads, trackers, or persistent notification — make on the web, scan/tap to bridge, customize Globals, and enable on Android in seconds.

## Operating Context

- **Web (`web/studio.html` + `web/catalog.json`):** Zero-backend browser studio & marketplace with live canvas previews, QR code bridge, 1-tap `alloy://` deep links, `#w=` hash auto-load for remixing, and AI JSON authoring.
- **Android (`dev.vulcanlauncher.alloy`):** two daylight tabs with **Scan** between them. **Gallery** is a fixed starter set of built-in widgets bundled in the APK (no network, no store, no accounts); **My widgets** lists only what the user has, on Home or not. Widgets made on the web get in by **Scan QR** (paste a link lives inside Scan) or **a link** (`alloy://import#w=...` / `https://alloy.vulcanlauncher.dev/#w=...`; an unchanged built-in widget uses the short `#p=<id>`). No in-app marketplace, file import, or share-sheet import; browsing other people's widgets happens on the web.
  1. **Your widgets** — one list of everything received, each marked *On Home* or *Not placed*; tapping one opens its sheet (preview, customize, Add to Home, Edit on web, copy link).
  2. **Settings** — offline-only, connected services (local token vault), web studio address, desktop live sync, backup/restore, update mode, permissions.
- Works on Vulcan Launcher and any Android launcher via 6 standard AppWidget slots (`1×1`, `2×2`, `4×1`, `4×2`, `4×4`, `5×2`) and Android 8+ `requestPinAppWidget()`.

## Capabilities and Constraints

- Native Android runtime built with Kotlin + Jetpack Compose Material 3 (`minSdk 26`, `targetSdk 36`).
- 11 composable native canvas layers + full `$...$` formula engine + BBCode + offline NOAA astronomy + Tasker/MacroDroid `ACTION_SET_VAR` bridge.
- Privacy-first: global **Offline-only** shield; zero ads, analytics, or cloud accounts; 3rd-party API auth headers stay strictly on-device and never export.
- F-Droid clean (`dependenciesInfo { includeInApk = false }`).

## Brand Commitments

- **Name:** Alloy
- **Package:** `dev.vulcanlauncher.alloy`
- **File format:** `.vwgt` / `vwgt-1` JSON + `alloy-catalog-1` Marketplace feed (with legacy `vulcan-card-1` import support)
- **Light-first daylight UI:** Clean white/light primary workspace across both Android and Web Studio.
