# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Android home-screen customizers spanning two modes of use:
- **Curators & customizers** who want to browse ready-made widgets, tweak colors/labels/timezones in one tap via Globals, and place them cleanly on any launcher.
- **Power makers & KWGT migrants** who want a deep, studio-grade workbench one tap deeper — layer trees, `$...$` formulas, BBCode rich text, image FX, interactive touch chains, reusable Komponents, and AI-authored JSON files.

## Product Purpose

Vidgets is an open-source, privacy-first visual widget studio for Android (`dev.vulcanlauncher.vidgets`) that brings full KWGT-level creative power without ads, trackers, pro-key friction, or a persistent foreground notification. Success means a newcomer gets a gorgeous, working widget onto their home screen in under 30 seconds, while a power maker can build any complex interactive widget KWGT can make — and test its taps live inside the editor.

## Positioning

Full KWGT formula, layer, and FX power packaged as a calm, daylight-first open-source Android studio with live interactive Play/Test mode, native monthly Calendar layer, offline NOAA astronomy, AI-authored `.json`/`.vwgt` files, and zero persistent foreground notification.

## Operating Context

- Used one-handed on Android phones (portrait primary, 48dp touch targets, edge-to-edge window insets, predictive Back) and optionally tablets.
- Two primary work loops:
  1. **Library & Gallery** — manage active Home widgets, personal saved widgets, and 12 curated starter presets; quick-open AI builder, `.vwgt`/`.json` import, or settings.
  2. **Studio Editor** — live interactive widget preview stage (light/dark/wallpaper backdrop, grid, touch-zone overlay, live Play/Test tap mode, drag + D-Pad nudge) paired with a tabbed inspector (Items, Background, Globals, Data), modal Formula Editor with live preview, and Komponent library.
- Works on Vulcan Launcher and any other Android launcher via 6 standard AppWidget slots (`1×1`, `2×2`, `4×1`, `4×2`, `4×4`, `5×2`).

## Capabilities and Constraints

- Native Android app built with Kotlin + Jetpack Compose Material 3 (`minSdk 26`, `targetSdk 36`).
- 11 composable layers (`OverlapGroup`, `StackGroup`, `TextLayer` with BBCode & curved arc, `ShapeLayer` with clip & blend modes, `ProgressLayer`, `ClockLayer`, `ChartLayer`, `IconLayer`/SVG, `ImageLayer` with StackBlur & ColorMatrix FX, `KomponentLayer`, `CalendarLayer`).
- Offline-by-default with global **Offline-only** toggle; optional Open-Meteo weather/AQI, RSS/Atom, HTTP JSON, and SSRF-guarded remote images; Tasker/MacroDroid `ACTION_SET_VAR` broadcast bridge.
- F-Droid clean (`dependenciesInfo { includeInApk = false }`), compact release APK (~1.5 MB).
- Independent brand identity — not bound to Vulcan Launcher's "The Appliance" visual system.

## Brand Commitments

- **Name:** Vidgets
- **Package:** `dev.vulcanlauncher.vidgets`
- **File format:** `.vwgt` / `vwgt-1` JSON (with legacy `vulcan-card-1` import support)
- **Light-first daylight UI:** Clean white/light primary workspace (widget preview stage still supports switching backdrop between Light, Dark, and Wallpaper so users can verify contrast on any home screen).

## Evidence on Hand

- Working Android codebase with 12 built-in presets, 23 passing JVM unit tests, and verified Android 15 emulator renders in `.local/qa/`.
- No invented marketing claims, user counts, ratings, or external testimonials.

## Product Principles

1. **Showcase first, studio one tap deeper** — let live rendered widgets lead; keep heavy knobs organized and progressively disclosed.
2. **Test before placing** — interactive Play/Test mode, live formula output, and accurate aspect scaling eliminate KWGT's save-exit-squint loop.
3. **Calm precision over dark-mode clutter** — every control earns its space with unmistakable legibility and touch accuracy.
4. **Open & portable** — every widget is readable JSON/ZIP that humans and AI assistants can author, share, and inspect.
