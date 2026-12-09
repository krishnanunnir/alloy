# Product

<!-- impeccable:product-schema 1 -->

## Platform

android + web

## Users

Android home-screen customizers spanning two complementary loops:
- **Curators & customizers (Android app):** Browse the Vidgets Marketplace on their phone, test taps and tweak colors/timezones/labels in one tap via Quick Globals, connect local API tokens safely on-device, and enable widgets directly onto Home (`requestPinAppWidget`).
- **Makers & tinkerers (Web Studio):** Design or remix widgets on a real screen with a mouse, drag-and-drop blocks, marquee multi-select, Pro KWGT formulas/JSON, and AI prompting — then beam them straight to Android via QR code or `vidgets://import#w=...`.

## Product Purpose

Vidgets is an open-source, privacy-first **Web Widget Studio + Android Marketplace & Enabler Bridge** (`dev.vulcanlauncher.vidgets`). All heavy widget authoring lives on the Web (`web/index.html`) where visual creation actually feels great; the Android app stays lean, calm, and rock-solid as the **Marketplace**, **Personalizer**, and **Native Bridge** (rendering widgets onto any launcher, piping phone sensors/calendar/media/Tasker/local API keys, and handling taps with zero persistent notification).

## Positioning

KWGT-level native rendering and formula power without KWGT's cramped phone editor, ads, trackers, or persistent notification — make on the web, scan/tap to bridge, customize Globals, and enable on Android in seconds.

## Operating Context

- **Web (`web/index.html` + `web/catalog.json`):** Zero-backend browser studio & marketplace with live canvas previews, QR code bridge, 1-tap `vidgets://` deep links, `#w=` hash auto-load for remixing, and AI JSON authoring.
- **Android (`dev.vulcanlauncher.vidgets`):** 3-tab daylight shell (**Market** | **Saved** | **Enabled**):
  1. **Market** — Full-Stage Snap Showcase Deck + searchable Browse Grid (curated offline presets + optional remote `vidgets-catalog-1` community feed).
  2. **Saved** — Widgets received from Web Studio (`vidgets://`, `#w=`, `.vwgt`, `.json`, Share Sheet) with 1-tap **Edit on Web** remix handoff.
  3. **Enabled** — Placed Home widgets (`1×1`–`5×2`) + **Android Bridge Hub** (local-only API Vault, Offline Shield, Calendar/Media/Battery permissions, manual refresh).
- Works on Vulcan Launcher and any Android launcher via 6 standard AppWidget slots (`1×1`, `2×2`, `4×1`, `4×2`, `4×4`, `5×2`) and Android 8+ `requestPinAppWidget()`.

## Capabilities and Constraints

- Native Android runtime built with Kotlin + Jetpack Compose Material 3 (`minSdk 26`, `targetSdk 36`).
- 11 composable native canvas layers + full `$...$` formula engine + BBCode + offline NOAA astronomy + Tasker/MacroDroid `ACTION_SET_VAR` bridge.
- Privacy-first: global **Offline-only** shield; zero ads, analytics, or cloud accounts; 3rd-party API auth headers stay strictly on-device and never export.
- F-Droid clean (`dependenciesInfo { includeInApk = false }`).

## Brand Commitments

- **Name:** Vidgets
- **Package:** `dev.vulcanlauncher.vidgets`
- **File format:** `.vwgt` / `vwgt-1` JSON + `vidgets-catalog-1` Marketplace feed (with legacy `vulcan-card-1` import support)
- **Light-first daylight UI:** Clean white/light primary workspace across both Android and Web Studio.
