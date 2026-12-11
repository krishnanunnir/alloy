# Alloy

**HTML/CSS Component Studio on Desktop Web + Native Android Skia Widget Bridge (`dev.vulcanlauncher.alloy`)** — zero WebView, zero HTML parser, and zero JavaScript on Android.

## How It Works

1. **Author on Desktop Web ([web/index.html](web/index.html)):**
   - Write standard **HTML + CSS** (`vhtml-2`) with Flexbox/Grid, CSS Color 4 (`oklch`, `hsl`, `color-mix`), N-stop gradients, multi-color inline `<svg>`, `clip-path`, per-side borders, multiple & `inset` shadows, gradient text (`background-clip: text`), procedural textures (`data-texture`), intra-widget glass blur (`data-blur-behind`), dynamic repeating & scrollable lists (`data-each` + `data-scroll` / `overflow: scroll`), auto-cycling cross-fade pagers (`data-pager`), launcher-ticked live clocks & timers (`data-clock` + `data-live`, `data-timer`), native heatmaps (`data-heatmap`), and native QR codes (`data-qr`).
   - Compiles live client-side into **native Android Skia `Canvas` IR (`vwgt-2`)** with enforced budgets (`≤250` nodes, `≤12` depth, `≤256` ops/path · `2000` total, `≤4` blurs `≤24dp`, `≤24` repeat items, `≤8` pager pages, `≤128 KB` target).
   - Includes a local-only **3rd-Party API tester**, live budget meter, **Format Spec** reference ([docs/HTML-COMPONENT-FORMAT.md](docs/HTML-COMPONENT-FORMAT.md)), **Copy AI Prompt**, `.vkomp.json` / `.vwgt` export, **`.kwgt` / `.klwp` preset import**, **Desktop LAN Live Sync**, and instant **Send to Phone** QR / `alloy://import#w=...` bridge.
2. **Browse, Personalize & Enable on Android (`app/`):**
   - **Market / Saved / Enabled:** Full-Stage Snap Showcase Deck, Web Bridge receiver (`alloy://`, `#w=`, `.vwgt`, `.kwgt`, `.klwp`, `.json`, Share Sheet), 1-tap `requestPinAppWidget()`, Android 16 **Lock Screen / Hub Mode** (`keyguard`), Android 15+ **Generated Picker Previews** (`setWidgetPreview`), **StandBy / Desk Clock** (`DreamService`), Widgy-style **Transparent Wallpaper Cutout**, `.vwgtpack` full-library backup/restore, and Quick Globals customization.
   - **15 Native Skia Layers (`vwgt-2`, backward-compatible with `vwgt-1`):** `OverlapGroup` (with optional API 31+ `ViewFlipper` cross-fade pager), `StackGroup`, `TextLayer` (BBCode, curved arc, gradient `textFill`, optional API 31+ live `Chronometer` timer), `ShapeLayer` (13 kinds, `sideBorders`, multi/inset `shadows`, `blurBehind`, `texture`, blend/clip masks), `ProgressLayer`, `ClockLayer` (optional API 31+ launcher-ticked `AnalogClock` hands with seconds & timezone), `ChartLayer` (built-in or any `api.*` array), `IconLayer`, `ImageLayer` (7 FX), `KomponentLayer`, `CalendarLayer`, `PathLayer`, `RepeatLayer` (optional API 31+ scrollable `ListView` via `RemoteCollectionItems` + Binder-safe PNG URIs), `HeatmapLayer`, and `QrLayer` (zero-dependency pure-Kotlin ISO QR encoder). All launcher-driven motion costs zero wakeups and falls back cleanly to static bitmaps on API 26–30.
   - **Expressions & Privacy:** Both `{{ expr | compact|upper|lower|round }}` and `$...$` AST engine (zero `eval`), offline NOAA astronomy, **100% offline Breezy Weather / Gadgetbridge** broadcast weather, optional Open-Meteo weather/AQI, **Bluetooth accessory batteries** (`$bt$`), **Digital Wellbeing Screen Time** (`$ut$`), **offline step counter & health** (`$hc$`), Tasker/MacroDroid bridge, global **Offline-only** shield, and hardware-backed **AndroidKeyStore AES-256-GCM API Vault** (auth tokens never leave the phone or export).

## Build & Test

```sh
# 1. Shared Web <-> Android Golden Parity Suite (34 formula vectors + compiler/security checks)
node scripts/test-web-parity.mjs

# 2. Android JVM Unit Tests & Debug APK
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```
