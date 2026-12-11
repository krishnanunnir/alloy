# Alloy

**HTML/CSS Component Studio on Desktop Web + Native Android Skia Widget Bridge (`dev.vulcanlauncher.alloy`)** — zero WebView, zero HTML parser, and zero JavaScript on Android.

## How It Works

1. **Author on Desktop Web ([web/index.html](web/index.html)):**
   - Write standard **HTML + CSS** (`vhtml-2`) with Flexbox/Grid, CSS Color 4 (`oklch`, `hsl`, `color-mix`), N-stop gradients, multi-color inline `<svg>`, `clip-path`, per-side borders, multiple & `inset` shadows, gradient text (`background-clip: text`), procedural textures (`data-texture`), intra-widget glass blur (`data-blur-behind`), dynamic repeating lists (`data-each`), native heatmaps (`data-heatmap`), and native QR codes (`data-qr`).
   - Compiles live client-side into **native Android Skia `Canvas` IR (`vwgt-2`)** with enforced budgets (`≤250` nodes, `≤12` depth, `≤256` ops/path · `2000` total, `≤4` blurs `≤24dp`, `≤24` repeat items, `≤128 KB` target).
   - Includes a local-only **3rd-Party API tester**, live budget meter, **Format Spec** reference ([docs/HTML-COMPONENT-FORMAT.md](docs/HTML-COMPONENT-FORMAT.md)), **Copy AI Prompt**, `.vkomp.json` / `.vwgt` export, **`.kwgt` / `.klwp` preset import**, **Desktop LAN Live Sync**, and instant **Send to Phone** QR / `alloy://import#w=...` bridge.
2. **Browse, Personalize & Enable on Android (`app/`):**
   - **Market / Saved / Enabled:** Full-Stage Snap Showcase Deck, Web Bridge receiver (`alloy://`, `#w=`, `.vwgt`, `.kwgt`, `.klwp`, `.json`, Share Sheet), 1-tap `requestPinAppWidget()`, Android 16 **Lock Screen / Hub Mode** (`keyguard`), Android 15+ **Generated Picker Previews** (`setWidgetPreview`), **KLWP-style Live Wallpaper** (`onComputeColors` Material You extraction & `onZoomChanged` shade zoom), **StandBy / Desk Clock** (`DreamService` with interactive touch zones), Widgy-style **Transparent Wallpaper Cutout**, `.vwgtpack` full-library backup/restore, and Quick Globals customization.
   - **15 Native Skia Layers (`vwgt-2`, backward-compatible with `vwgt-1`):** `OverlapGroup`, `StackGroup`, `TextLayer` (BBCode, curved arc, gradient `textFill`), `ShapeLayer` (13 kinds, `sideBorders`, multi/inset `shadows`, `blurBehind`, `texture`, blend/clip masks), `ProgressLayer`, `ClockLayer`, `ChartLayer` (built-in or any `api.*` array), `IconLayer`, `ImageLayer` (7 FX), `KomponentLayer`, `CalendarLayer`, `PathLayer`, `RepeatLayer`, `HeatmapLayer`, and `QrLayer` (zero-dependency pure-Kotlin ISO QR encoder).
   - **Touch Actions & Expressions:** Up to 5 `;`-chained actions per tap with optional per-action **haptic feedback** (`|haptic` / `data-haptic="true"`), permission-free **flashlight toggle** (`toggle_flashlight` + `$si(torch)$`), guarded activity-only **generic intents** (`launch_intent` for dialing, navigation, and settings panels), plus both `{{ expr | compact|upper|lower|round }}` and `$...$` AST engine (zero `eval`), offline NOAA astronomy, **100% offline Breezy Weather / Gadgetbridge** broadcast weather, optional Open-Meteo weather/AQI, **Bluetooth accessory batteries** (`$bt$`), **Digital Wellbeing Screen Time** (`$ut$`), **offline step counter & health** (`$hc$`), Tasker/MacroDroid bridge, global **Offline-only** shield, and hardware-backed **AndroidKeyStore AES-256-GCM API Vault** (auth tokens never leave the phone or export).

## Build & Test

```sh
# 1. Shared Web <-> Android Golden Parity Suite (34 formula vectors + compiler/security checks)
node scripts/test-web-parity.mjs

# 2. Android JVM Unit Tests & Debug APK
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```
