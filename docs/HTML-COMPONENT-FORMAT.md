# Alloy Universal Component Format (`vhtml-2` → `vwgt-2`)

**Alloy** compiles a strictly constrained, expressive **HTML/CSS + declarative data attribute** authoring language (`vhtml-2`) on Desktop Web directly into **100% native Android Skia `Canvas` Intermediate Representation (`vwgt-2`)** — **zero WebView, zero HTML parser, and zero JavaScript on Android**.

Backward compatibility: Android `WidgetCodec` reads both `v: 1` (`vwgt-1`) and `v: 2` (`vwgt-2`) seamlessly.

---

## 1. Enforced Constraints & Budgets (Compiler + Android Runtime)

Every widget is statically validated on the Web AND guarded at runtime inside Android `WidgetCodec` and `CanvasRenderer` so home-screen rendering stays `< 16 ms` and `< 1 MB`:

| Constraint | Hard Cap | Enforcement |
|---|---|---|
| Rendered nodes (post-`RepeatLayer`) | `≤ 250` | Compiler warning + renderer stops emitting after 250 nodes |
| Layer tree depth | `≤ 12` | Codec + compiler reject deeper nesting |
| SVG path operations | `≤ 256` / path · `≤ 2,000` total | `VectorIcons.buildScaledPath` + compiler meter |
| Intra-widget glass blurs (`data-blur-behind`) | `≤ 4` layers · `≤ 24 dp` radius | Clamped & capped in compiler + `CanvasRenderer` |
| Repeat list items (`data-each`) | `≤ 24` items | Clamped in `RepeatLayer` |
| JSON document size | `≤ 128 KB` target (`256 KB` hard cap, excluding embedded fonts) | Live meter + `WidgetCodec` size cap |
| Embedded custom fonts (`@font-face` / `fonts`) | `≤ 4` fonts · `≤ 1 MB` / font · `≤ 2 MB` total (`.ttf` / `.otf` / `.ttc`) | Live meter + web compiler + `WidgetCodec` caps |
| Forbidden / ignored features | `<script>`, `<iframe>`, `@keyframes`, `<input>`, `overflow: scroll`, OS-wallpaper `backdrop-filter` | Stripped by sanitizer or flagged with actionable compiler warnings |

---

## 2. Universal HTML & CSS Features Compiled to Native Skia

1. **Layout:** Full CSS Flexbox, CSS Grid, absolute/relative positioning, padding, gaps, alignment (measured once in a zero-script sandbox iframe and lowered into exact dp coordinates).
2. **CSS Color 4:** `#RGB`, `#RRGGBB`, `#AARRGGBB`, `rgb()`, `rgba()`, `hsl()`, `oklch()`, `color-mix()`, named colors — normalized to `#AARRGGBB` / `#RRGGBB`.
3. **N-Stop Gradients:** `linear-gradient()` (angles AND direction keywords like `to right`, `to bottom right`), `radial-gradient()`, `conic-gradient()` with arbitrary N stops and `%` positions (`FillSpec.stops`).
4. **Multi-Color, Multi-Path `<svg>`:** Every `<path>`, `<circle>`, `<ellipse>`, `<rect>`, `<line>`, `<polyline>`, `<polygon>` compiles into its own native **`PathLayer`** preserving exact `viewBox`, individual `fill` (including `url(#linearGradient)` / `url(#radialGradient)` inside `<defs>`), `stroke` (including `stroke-dasharray`), `fill-rule="evenodd"`, and `opacity`. Non-rendered `<defs>`/`<clipPath>`/`<mask>`/`<filter>` geometry is automatically skipped.
5. **CSS `clip-path`:** `clip-path: polygon(...)`, `circle(...)`, and `ellipse(...)` compile into native **`PathLayer`** shapes or `OverlapGroup` clip masks.
6. **Per-Side Borders & Dividers:** `border-top`, `border-right`, `border-bottom`, `border-left` (with solid/dashed/dotted styles) compile to `ShapeLayer.sideBorders`; `<hr>` compiles to a crisp `ShapeLayer(kind="line")`.
7. **Multiple & Inset Shadows:** Comma-separated `box-shadow` stacks including `inset` shadows compile to `ShapeLayer.shadows[]`.
8. **Gradient Text:** `background: linear-gradient(...); -webkit-background-clip: text; color: transparent;` compiles to native `TextLayer.textFill` Skia gradient shader!
9. **Pseudo-Elements:** Decorative `::before` and `::after` badges, bars, and text labels compile automatically.
10. **Blend, Clip Masks & Dynamic Transforms:** `mix-blend-mode` / `data-blend` (`multiply`, `screen`, `overlay`, `darken`, `lighten`, `soft_light`, `color_dodge`, `dst_in`, `dst_out`), `data-clip="clip_next|clip_all|clear"`, and live formula positioning/visibility/rotation (`data-x`, `data-y`, `data-rot`, `data-vis`, `data-opacity`) on any element or container group. Single-line dynamic formula text layers auto-enable `fitWidth` (opt out with `data-fit="false"`) with safe horizontal headroom for Android Roboto parity.
11. **Embedded Custom Fonts (`@font-face` & Variable `wght`):** Declare `@font-face` rules with a `data:` URL or pick/drop `.ttf` / `.otf` / `.ttc` files in Web Studio (`+ Font`). The compiler embeds font bytes as base64 in the document's top-level `fonts` map (counted in a separate font budget, not against the 128 KB / 256 KB document budget). Android loads and caches each font once via `Typeface.Builder` (honouring `weight`, `italic`, and variable `wght` axes via `setFontVariationSettings`), falls back safely to system families on missing/corrupt fonts, and never fetches remote font URLs. Kustom `.kwgt` / `.klwp` ZIP imports automatically carry bundled `fonts/*` entries into `doc.fonts`.

---

## 3. Beyond-KWGT `vwgt-2` Native Primitives

| Primitive | HTML Hook | Native Android Layer |
|---|---|---|
| **Dynamic Repeat List** | `<div data-each="api.hn.items" data-limit="4" data-as="item" data-gap="6">...</div>` | `RepeatLayer` (`api.<id>.<path>`, `calendar.events`, `weather.daily`, `weather.hourly`, `rss.<url>`) |
| **Native 7×N Heatmap** | `<div data-heatmap="habit" data-cols="12" data-rows="7" data-empty="#E4ECE7" data-accent="#15803D"></div>` | `HeatmapLayer` (counter history, CSV, or `api.<id>.<path>`) |
| **Native QR Code** | `<div data-qr="https://vulcanlauncher.dev" data-fg="#14171D" data-bg="#FFFFFF" data-quiet="2"></div>` | `QrLayer` (zero-dependency pure-Kotlin ISO QR encoder) |
| **Intra-Widget Glass Blur** | `<div data-blur-behind="12" style="background:rgba(255,255,255,0.68);">` | `ShapeLayer.blurBehindDp` (StackBlur of layers already rendered behind the glass card) |
| **Procedural Surface Texture** | `<div data-texture="grain|dots|grid|hatch" data-texture-alpha="0.06">` | `FillSpec.texture` (cached tiled `BitmapShader`) |
| **Responsive Size Classes** | `data-when="compact|wide|tall|large"` (supports `!compact` negation & comma lists) | `LayerTransform.whenSize` |
| **Any-API Charts** | `<div data-chart="api.metrics.series" data-chart-kind="area|line|bars|step">` | `ChartLayer` (built-in series OR any JSON array from `apiFeeds`) |

---

## 4. Expressions: Modern `{{ expr | pipe }}` + Classic `$...$`

Both expression syntaxes work identically on Web and Android (`FormulaEngine.kt`):

- **Mustache & Pipes:**
  - `{{ api.github.stargazers_count | compact }}` → `1.2k` (`1.5M`, `2.1B`)
  - `{{ item.title | upper }}` / `{{ item.author | lower }}` / `{{ wi(temp) | round }}`
  - `{{ vars.city }}` (reads Quick Global `city`)
  - `{{ item.<field> }}`, `{{ index }}`, `{{ index1 }}` inside `data-each` repeat templates
- **Classic `$...$` Functions:**
  - Time & Astro: `$df("HH:mm")$`, `$df("EEE, MMM d")$`, numeric unpadded tokens `$df(H)$`/`$df(m)$`/`$df(s)$`/`$df(d)$`/`$df(M)$`/`$df(yyyy)$`, `$dp(day|year|greeting)$`, `$ai(sunrise|sunset|daylight|isday|mphase|millum)$`, `$tz(NYC, time)$`
  - Weather & AQI: `$wi(temp|cond|feels|hum|wind|uv)$`, `$wf(0, max)$`, `$aq(aqi|label)$`, `$li(city)$` (supports both optional Open-Meteo AND 100% offline **Breezy Weather / Gadgetbridge** `ACTION_GENERIC_WEATHER` broadcasts)
  - Device, Sensors & Media: `$bi(level|charging|temp|eta|cycles|health)$`, `$rm(mpct)$`, `$si(accent|vol|torch|flashlight|lux|pressure|altitude)$`, `$nc(ssid|cell|wsig|wlevel|wrssi|csig)$`, `$ts(mobile_today|mobile_month|wifi_today|wifi_month|total_today|total_month|*_bytes|source)$`, `$mi(title|artist|pos|len|percent|cover)$`, `$ci(title, 0)$`, `$ni(count)$`
  - Bluetooth, Screen Time & Health: `$bt(count|name|bat|type|summary, 0)$` (repeat: `bluetooth.devices`), `$ut(total|mins|hours|pickups|app|app_mins|app_time|app_pct, 0)$` (repeat: `usage.topApps`), `$hc(steps|goal|pct|hr|sleep|sleep_min|cal)$` (chart/heatmap: `health.steps_week`)
  - State & APIs: `$st(counter, habit)$`, `$gv(name)$`, `$api("id", "path")$`, `$api_len("id", "path")$`, `$if(cond, a, b)$`, `$num(x)$`, `$tc(...)$`, `$mu(...)$`, `$ce(...)$`

---

## 5. Touch Actions, Quick Globals & Reusable `.vkomp.json`

- **Touch Actions (+ up to 5 `;`-chained actions & optional haptics):** `data-touch="toggle_global:focus_mode; api_call:home_assistant; refresh"`
  - **Flashlight Toggle:** `data-touch="toggle_flashlight"` (optional `:on` / `:off`, zero camera permission via `CameraManager.setTorchMode`), with live state exposed as `$si(torch)$` / `$si(flashlight)$` (`1` = on, `0` = off).
  - **Generic Intent (Activities Only):** `data-touch="launch_intent:android.intent.action.DIAL|data=tel:5550199|pkg=...|cls=...|extra.<key>=<val>"` (JSON fields: `"type": "launch_intent"`, `"target"` = action, optional `"data"`, `"pkg"`, `"cls"`, `"extras"`). Enforces an untrusted-document security boundary: starts exported activities only (never services/broadcasts or Alloy's own non-exported components), strips URI permission grant flags (`FLAG_GRANT_*`), and refuses dangerous actions (`ACTION_CALL`, package install/uninstall, factory reset, device admin).
  - **Haptic Feedback:** Add `|haptic` to any action in `data-touch` (e.g. `data-touch="toggle_flashlight|haptic"`) or `data-haptic="true"` on the element (JSON: `"haptic": true`) to trigger the system's standard click feedback on tap.
  - All touch actions run through the same shared executor across home-screen widgets, Live Wallpapers, and StandBy (`DreamService`).
- **Typed Quick Globals:** CSS custom properties in `:root` (quoted or unquoted values, with optional `/* @type:tz|text|color|number|switch|list @label:City @options:BLR,NYC,LON,TYO */`) or `<div data-global="...">` automatically appear in the Android customization sheet.
- **Reusable Komponents:** Wrap any sub-component in `data-komponent="Name"` or export the current component as a portable `.vkomp.json`.

---

## 6. KLWP-Style Live Wallpapers & Animations

Alloy folds full KLWP-style **Live Wallpaper** authoring into the same `vhtml-2` → `vwgt-2` Skia pipeline (`VulcanWallpaperService`):

- **Wallpaper Metadata (`<head>`):**
  ```html
  <meta name="alloy-kind" content="wallpaper">
  <meta name="alloy-size" content="360x780">
  <meta name="alloy-screens" content="3">
  <meta name="alloy-default-screen" content="2">
  ```
- **Declarative Layer Animations (`data-anim`):** Attach one or more `;`-separated KLWP animation rules to any element or container group (up to 8 per layer):
  - Syntax: `<trigger>[:<global|expr>]:<action>[:<amount>][:angle=<deg>][:center=<page>][:speed=<pct>][:dur=<ms>][:delay=<ms>][:ease=<straight|normal|inverted|overshoot>][:kf=<p(x=..,y=..,s=..,rot=..,rx=..,ry=..,a=..,ease=..)|...>]`
  - Triggers: `bg_scroll` (multi-screen launcher parallax), `gyro` (tilt parallax via `Sensor.TYPE_ROTATION_VECTOR`, disabled when hidden), `global:<name>` (smooth transition driven by a Quick Global switch), `formula:<expr>` (driven by any live numeric/boolean formula), `loop`, `loop_return`, `unlock` (plays on `ACTION_USER_PRESENT`).
  - Actions: `scroll`, `fade_in`, `fade_out`, `scale_in`, `scale_out`, `rotate`, **`flip_x` / `rotate_3d_x`**, **`flip_y` / `rotate_3d_y`** (true 3D perspective camera transform), and **`complex`** (up to 16 keyframe stops via `kf=0(...)|50(...)|100(...)`).
  - Example: `data-anim="bg_scroll:scroll:360:angle=180:center=2; bg_scroll:flip_y:28:center=2; loop_return:complex:dur=4000:kf=0(y=0,a=0.85)|50(y=-10,s=1.08,ry=12,a=1)|100(y=0,a=0.85)"`
- **Real-Time Audio FFT Music Visualizer (`data-visualizer`):**
  - `<div data-visualizer="bars|mirror|wave|radial" data-bars="22" data-gap="3" data-radius="3" style="background: linear-gradient(90deg, #38BDF8, #818CF8);"></div>`
  - Uses Android `audiofx.Visualizer(0)` when `RECORD_AUDIO` is granted and wallpaper is visible, with an automatic smooth multi-harmonic spectrum fallback when playing without mic permission.
  - Also exposes `$mi(fft, 0..31)$` and `$mi(peak)$` (`0..100`) for custom music-reactive formulas.
- **Live Wallpaper Telemetry & System Integration (`si(...)`, Material You & Zoom):**
  - `$si(wp)$` (`1` in live wallpaper mode, `0` in widget mode), `$si(screen)$` (`1..N` active page), `$si(screenc)$` (total screens), `$si(scroll)$` (`0..100` horizontal scroll %), `$si(gyrox)$` / `$si(gyroy)$` (`-100..100` tilt).
  - API 27+ `onComputeColors()` extracts `WallpaperColors` off the draw path from a downscaled frame so Material You theming and launcher light/dark text follow the wallpaper; API 30+ `onZoomChanged(zoom)` applies subtle notification-shade zoom matching scroll parallax.
- **CLI Multi-Page Verification & AI Audit Loop:**
  ```sh
  node scripts/alloy-render.mjs web/meridian-wallpaper.html --scrolls 0,0.5,1 --grid /tmp/wp-grid.png --export-vwgt web/meridian-wallpaper.vwgt
  node scripts/alloy-ai-loop.mjs web/meridian-alloy.html --out /tmp/preview.png
  ```

---

## 7. Android 15/16 Platform Features, Imports & Live Sync

- **Android 16 Lock Screen Widgets & Hub Mode:** All 6 AppWidget slots declare `home_screen|keyguard`, and API 35+ publishes live Skia picker previews via `AppWidgetManager.setWidgetPreview()`.
- **StandBy / Docked Desk Clock (`VulcanDreamService`):** Set any widget or wallpaper as an OLED-friendly Android Screensaver with subtle anti-burn-in drift.
- **`.kwgt` / `.klwp` Preset Importer:** Open Kustom `.kwgt` / `.klwp` ZIP archives or `preset.json` files directly on Android OR Desktop Web Studio.
- **Transparent / Frosted Wallpaper Cutout:** Calibrate a blank home-screen wallpaper screenshot once in Bridge Hub and enable per-widget cropped + StackBlurred glass backdrops on any launcher.
- **Desktop LAN Live Hot-Reload:** Opt-in local-network HTTP push (`X-Alloy-Token` 6-digit pairing code) pushes Web Studio edits straight onto your phone's home screen over Wi-Fi.
- **Full Library Backup (`.vwgtpack`):** Single-file portable export/import of Saved widgets, Komponents, Wallpapers, StandBy scenes, assets, and fonts (explicitly excluding encrypted API Vault secrets).
