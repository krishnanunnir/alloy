<div align="center">

<img src="web/icon.svg" width="112" height="112" alt="Alloy cast ingot logo">

# Alloy

**Write it in HTML. Pour it into metal.**<br>
Design Android home-screen widgets and live wallpapers on the web, compiled straight into native Android Skia — no WebView, no JavaScript on your phone.

### 0 WebViews · 15 native Skia layers · Offline-first

[![Web Studio](https://img.shields.io/badge/studio-alloy.vulcanlauncher.dev-B8501A)](https://alloy.vulcanlauncher.dev)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-2F7D4F?logo=android&logoColor=white)](#build--test)
[![Zero WebView](https://img.shields.io/badge/runtime-native%20Skia-1D1814)](docs/HTML-COMPONENT-FORMAT.md)
[![Privacy](https://img.shields.io/badge/ads%20%26%20analytics-none-655A4E)](PRODUCT.md)

<a href="https://alloy.vulcanlauncher.dev"><img src="https://img.shields.io/badge/Open%20Web%20Studio-B8501A?style=for-the-badge" height="44" alt="Open Alloy Web Studio"></a>
&nbsp;
<a href="docs/HTML-COMPONENT-FORMAT.md"><img src="https://img.shields.io/badge/Format%20Spec-1D1814?style=for-the-badge" height="44" alt="Read the Alloy HTML Component Format Spec"></a>

<br>

<img src="docs/screenshots/studio.jpg" width="88%" alt="Alloy Web Studio showing the HTML editor, preset bar, live native Skia preview of the Pressed Vinyl Deck widget, and render budget meter">

</div>

## Features

- **Author on the web:** write standard HTML and CSS in [Alloy Studio](https://alloy.vulcanlauncher.dev) with Flexbox, Grid, CSS Color 4, multi-stop gradients, inline SVG, `clip-path`, blur, repeating lists, heatmaps, and native QR codes — with live render-budget checks.
- **100% native Android Skia:** compiles client-side into compact `vwgt-2` layers drawn directly on Android `Canvas` — zero WebView, zero HTML parser, and zero JavaScript engine on your phone.
- **Widgets, live wallpapers & StandBy:** pin freely resizable `1×1`–`5×2` widgets on Vulcan Launcher or any Android launcher (including Android 16 Lock Screen / Hub Mode and Android 15+ generated picker previews), run KLWP-style live wallpapers (`WallpaperService`), or dock as an OLED-friendly desk clock (`DreamService`).
- **Live formulas & device data:** supports both `{{ expr | pipe }}` and KWGT-style `$...$` expressions (no `eval`), offline NOAA astronomy, offline Breezy Weather / Gadgetbridge broadcasts, Bluetooth accessory batteries, Digital Wellbeing screen time, step counts, calendar, media controls, and Tasker/MacroDroid variables.
- **Custom fonts:** embed up to 4 `.ttf` / `.otf` fonts per widget with `@font-face` (variable `wght` supported); fonts inside `.kwgt` / `.klwp` presets come along on import.
- **Motion without wakeups (Android 12+):** a launcher-ticked analog clock with a real second hand (`data-live`), per-second timers (`data-timer`), scrollable lists (`data-scroll`), and auto-cycling pages (`data-pager`) — no foreground service or notification needed.
- **More to tap and read:** flashlight toggle, guarded generic intents (dial, navigate, settings panels), optional haptic feedback, plus data usage (`$ts$`), signal strength, light / pressure / altitude sensors, and battery cycle count.
- **Bring your presets:** import `.vwgt`, `.kwgt`, `.klwp`, and `.json` files, back up your whole library to `.vwgtpack`, and tweak colors, labels, or timezones in one tap with Quick Globals.
- **Instant phone bridge:** send edits straight to Android via QR code, `alloy://` deep link, or Desktop LAN live sync over Wi-Fi.
- **Private by design:** global **Offline-only** shield, zero ads or analytics, and hardware-backed Android Keystore AES-256-GCM storage for optional 3rd-party API keys (secrets never leave your phone or export).

## How it works

1. **Author on desktop web** at [alloy.vulcanlauncher.dev](https://alloy.vulcanlauncher.dev) (`web/studio.html`) — write a stateless JSX component (with offline Tailwind-style classes) or start from a built-in preset; it compiles once in the browser to HTML/CSS, so no JS reaches the phone. Inspect the live compiled `vwgt-2` output, and check node/path/blur budgets in real time.
2. **Send to your phone** via QR code, `alloy://import#w=...` link, `.vwgt` file, or LAN live hot-reload.
3. **Personalize & enable** in the Android app (`dev.vulcanlauncher.alloy`) — pick from the built-in **Gallery** or **Scan** a widget's QR code from the web, add it to Home in one tap, then find it under **My widgets** to tweak Quick Globals or set it as your live wallpaper.

## Build & test

```sh
# 1. Web (Vite + TypeScript + React Studio)
npm install
npm run dev        # local Studio, Home and Gallery with hot reload
npm run build      # type-check + bundle to dist/ (what Cloudflare serves, and what scripts/alloy-render.mjs drives)
npm test           # Vitest unit tests + Web <-> Android golden parity suite

# 2. Android JVM unit tests & debug APK
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```

## Learn more

- [Web Studio](https://alloy.vulcanlauncher.dev): live browser editor, API tester, and preset gallery
- [HTML Component Format Spec](docs/HTML-COMPONENT-FORMAT.md), [Writing widgets in JSX](docs/JSX-AUTHORING.md) and [JSON schema](docs/schema/alloy-1.json)
- [Design System](DESIGN.md) and [Product Spec](PRODUCT.md)
- [Vulcan Launcher](https://vulcanlauncher.dev): companion offline-first Android launcher
