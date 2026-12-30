# Alloy Universal Component Format (`vhtml-2` → `vwgt-2`)

**Alloy** compiles a strictly constrained, expressive **HTML/CSS + declarative data attribute** authoring language (`vhtml-2`) on Desktop Web directly into **100% native Android Skia `Canvas` Intermediate Representation (`vwgt-2`)** — **zero WebView, zero HTML parser, and zero JavaScript on Android**.

Studio's editor takes compile-time JSX that compiles down to this HTML/CSS; see [JSX-AUTHORING.md](JSX-AUTHORING.md).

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
| Live GPU shader layers (`data-shader`) | `≤ 2` layers · `30 fps` cap · built-in names only | Capped in compiler, `WidgetCodec`, and `CanvasRenderer`; no custom AGSL source |
| Repeat list items (`data-each`) | `≤ 24` items | Clamped in `RepeatLayer` (static or scrollable `ListView`) |
| Pager pages (`data-pager`) | `≤ 8` pages · `1.5–60 s` auto or `0`/`manual` tap-only | Clamped in `WidgetCodec`, compiler, and `CanvasRenderer` |
| JSON document size | `≤ 128 KB` target (`256 KB` hard cap, excluding embedded fonts) | Live meter + `WidgetCodec` size cap |
| Embedded custom fonts (`@font-face` / `fonts`) | `≤ 4` fonts · `≤ 1 MB` / font · `≤ 2 MB` total (`.ttf` / `.otf` / `.ttc`) | Live meter + web compiler + `WidgetCodec` caps |
| **Particle layers (`data-particles`)** | `≤ 2` layers · `≤ 120` particles each (`4` min) · `40` in eco/Battery Saver | Capped in compiler, `WidgetCodec`, and `CanvasRenderer`; static snapshot fallback on widgets |
| **Scene variables (`$sv` / `data-state` scope="scene")** | `≤ 64` vars | Clamped in `SceneBus` + compiler meter |
| **Boolean path sub-paths (`data-boolean-paths`)** | `≤ 8` sub-paths | Clamped in compiler + `CanvasRenderer` |
| **Stacked fills (multi-layer backgrounds)** | `≤ 6` fills | Clamped in compiler + `CanvasRenderer` |
| **Text shadows (multi `text-shadow`)** | `≤ 6` shadows | Clamped in compiler + `CanvasRenderer` |
| **Variable font axes (`font-variation-settings` / `data-font-axes`)** | `≤ 8` axes | Clamped in compiler + `CanvasRenderer` |
| **Chart colors (`data-chart-colors`)** | `≤ 12` colors | Clamped in compiler + `CanvasRenderer` |
| **Chart labels (`data-chart-labels`)** | `≤ 16` labels | Clamped in compiler + `CanvasRenderer` |
| **Activity rings (`data-progress-kind="activity_rings"`)** | `≤ 5` rings | Clamped in compiler + `CanvasRenderer` |
| Forbidden / ignored features | `<script>`, inline `on*` handlers, `<video>`/`<audio>`/`<iframe>`, text `<input>`/`<textarea>`, `:hover`/`:focus`, CSS `transition` on widgets, `overflow: scroll` (except on `data-each` lists), OS-wallpaper `backdrop-filter` | Stripped by sanitizer or flagged with actionable compiler warnings (no silent drops) |

---

## 2. Universal HTML & CSS Features Compiled to Native Skia

1. **Layout:** Full CSS Flexbox, CSS Grid, absolute/relative positioning, padding, gaps, alignment (measured once in a zero-script sandbox iframe and lowered into exact dp coordinates).
2. **CSS Color 4:** `#RGB`, `#RRGGBB`, `#AARRGGBB`, `rgb()`, `rgba()`, `hsl()`, `oklch()`, `color-mix()`, named colors — normalized to `#AARRGGBB` / `#RRGGBB`.
3. **N-Stop Gradients:** `linear-gradient()` (angles AND direction keywords like `to right`, `to bottom right`), `radial-gradient()`, `conic-gradient()` with arbitrary N stops and `%` positions (`FillSpec.stops`).
4. **Multi-Color, Multi-Path `<svg>`:** Every `<path>`, `<circle>`, `<ellipse>`, `<rect>`, `<line>`, `<polyline>`, `<polygon>` compiles into its own native **`PathLayer`** preserving exact `viewBox`, individual `fill` (including `url(#linearGradient)` / `url(#radialGradient)` inside `<defs>`, measured on the shape's box by default or in viewBox units with `gradientUnits="userSpaceOnUse"`, compiled to `FillSpec.geo`), `stroke` (including `stroke-dasharray`), `fill-rule="evenodd"`, and `opacity` / `data-opacity` / `data-vis` per path (nested under the `<svg>`'s own). Non-rendered `<defs>`/`<clipPath>`/`<mask>`/`<filter>` geometry is automatically skipped.
5. **CSS `clip-path`:** `clip-path: polygon(...)`, `circle(...)`, and `ellipse(...)` compile into native **`PathLayer`** shapes or `OverlapGroup` clip masks.
6. **Per-Side Borders & Dividers:** `border-top`, `border-right`, `border-bottom`, `border-left` (with solid/dashed/dotted styles) compile to `ShapeLayer.sideBorders`; `<hr>` compiles to a crisp `ShapeLayer(kind="line")`.
7. **Multiple & Inset Shadows:** Comma-separated `box-shadow` stacks including `inset` shadows compile to `ShapeLayer.shadows[]`.
8. **Gradient Text:** `background: linear-gradient(...); -webkit-background-clip: text; color: transparent;` compiles to native `TextLayer.textFill` Skia gradient shader!
9. **Pseudo-Elements:** Decorative `::before` and `::after` badges, bars, and text labels compile automatically.
10. **Blend, Clip Masks & Dynamic Transforms:** `mix-blend-mode` / `data-blend` — **16 blend modes**: `normal`, `multiply`, `screen`, `overlay`, `darken`, `lighten`, `soft_light`, `color_dodge`, `add` (lighter), `xor`, `src_in` (source-in), `src_atop` (source-atop), `difference`, `exclusion`, `dst_in`, `dst_out` — plus `data-clip="clip_next|clip_all|clear"`, and live formula positioning/visibility/rotation (`data-x`, `data-y`, `data-rot`, `data-vis`, `data-opacity`) on any element or container group. Single-line dynamic formula text layers auto-enable `fitWidth` (opt out with `data-fit="false"`) with safe horizontal headroom for Android Roboto parity.
10b. **Multi-Layer Fills & Gradient Borders:** Stacked background fills (up to 6 layers) via multiple `background` declarations compile to `FillSpec.fills[]`. Gradient borders via `data-border-gradient="linear-gradient(...)"` or CSS `border-image` compile to `ShapeLayer.stroke.fill` with gradient shader.
10c. **Outer Glow:** `data-glow="<radius>"` / `data-glow-color="#..."` on shapes, paths, and images compiles to `glowR` / `glowC` — a Skia blur-based outer glow drawn behind the layer.
10d. **Star & Superellipse Shapes:** `data-shape="star"` with `data-inner-ratio="0..1"` (inner radius ratio, clamped 0–1) and `data-shape="round_rect"` with `data-exp="2..12"` (superellipse exponent for squircle shapes, clamped 2–12).
10e. **Boolean Path Operations:** `data-boolean-op="union|intersect|subtract|xor|difference|reverse_difference"` with `data-boolean-paths="M...||M...||M..."` (up to 8 `||`-separated SVG path sub-paths) on `<svg>` elements compiles to Skia `Path.op()` boolean combination.
10f. **Path Trim:** `data-trim-start="0..1"` / `data-trim-end="0..1"` on `<svg>` paths trims the stroke to a fraction of the path length (Skia `PathMeasure` segment extraction).
10g. **Image Color Adjustments:** `data-hue="<deg>"` or CSS `filter: hue-rotate(<deg>)` rotates image hue; `data-color-matrix="<20 comma-separated floats>"` applies a custom 4×5 Skia `ColorMatrix` (exactly 20 floats required).
10h. **Transform Origin & Static 3D:** CSS `transform-origin` (px or %) compiles to `LayerTransform.ox`/`oy`; static `transform: rotateX(<deg>)`, `rotateY(<deg>)`, and `perspective(<px>)` compile to `LayerTransform.rx`/`ry`/`persp` (default perspective 600, only emitted when ≠ 600).
10i. **Procedural Surface Textures (9 total):** `data-texture="grain|dots|grid|hatch|waves|crosshatch|checker|scanlines|noise-color"` with `data-texture-alpha="0..1"` compiles to `FillSpec.texture` (cached tiled `BitmapShader`).
10j. **Responsive Layout Constraints:** Runtime `min-width`/`max-width`/`min-height`/`max-height`/`aspect-ratio` on any layer compile to `LayerTransform.minW`/`maxW`/`minH`/`maxH`/`ar` — the Android runtime re-layouts natively on resize without recompiling. JSX shorthand: `minW`, `maxW`, `minH`, `maxH`, `aspect`.
11. **Embedded Custom Fonts (`@font-face` & Variable Axes):** Declare `@font-face` rules with a `data:` URL or pick/drop `.ttf` / `.otf` / `.ttc` files in Web Studio (`+ Font`). The compiler embeds font bytes as base64 in the document's top-level `fonts` map (counted in a separate font budget, not against the 128 KB / 256 KB document budget). Android loads and caches each font once via `Typeface.Builder` (honouring `weight`, `italic`, and up to **8 variable font axes** — `wght`, `wdth`, `slnt`, `opsz`, `GRAD`, etc. — via `setFontVariationSettings`), falls back safely to system families on missing/corrupt fonts, and never fetches remote font URLs. Kustom `.kwgt` / `.klwp` ZIP imports automatically carry bundled `fonts/*` entries into `doc.fonts`.
11b. **Variable Font Axes:** CSS `font-variation-settings: 'wdth' 115, 'slnt' -8;` or `data-font-axes="&quot;wdth&quot; 115, &quot;slnt&quot; -8"` compiles to `TextLayer.axes` (up to 8 axes). JSX shorthand: `fontAxes`.
11c. **Multiple Text Shadows:** Comma-separated `text-shadow` stacks (up to 6) compile to `TextLayer.shadows[]` — each with independent offset, blur, and color.
11d. **Word Spacing:** CSS `word-spacing: <px>;` or `data-word-spacing="<px>"` compiles to `TextLayer.wordSp`. JSX shorthand: `wordSpacing`.
11e. **Image-Filled Text:** `data-text-image="$mi(cover)$"` (or any image source formula) fills text glyphs with a bitmap shader (`TextLayer.textImg`). JSX shorthand: `textImage`.
11f. **Text Along SVG Path:** `data-text-path="M 10,80 Q 100,10 190,80"` with optional `data-text-path-offset="<px>"` renders text along an arbitrary SVG path via Skia `drawTextOnPath` (`TextLayer.pathD` / `pathOff`). JSX shorthand: `textPath`, `textPathOffset`.
11g. **Auto-Fit Text Bounds:** `data-min-size="<sp>"` / `data-max-size="<sp>"` clamps auto-fitting text to a size range (`TextLayer.minSp` / `maxSp`). JSX shorthand: `minSize`, `maxSize`.
11h. **BBCode `[bg]` & `[icon]`:** Inline `[bg=#RRGGBB]...[/bg]` highlights text runs with a background color; `[icon=name]` or `[icon=name:#color]` embeds inline vector icons within text (`RichTextMarkup.kt`).
12. **Background Images, Outlines, Text Clamping & Decorations:**
    - `background-image: url(...)`, `background-size` (`cover`/`contain`/`100% 100%`/`auto`/explicit dp), `background-position` (`posX`/`posY`), `background-repeat` (`no-repeat`/`repeat`/`repeat-x`/`repeat-y`), `object-position`, and per-corner `radii` compile natively to `ImageLayer` (`scale`, `posX`, `posY`, `repeat`, `tileW`, `tileH`, `radii`). Embedded raster `data:image/(png|webp|jpeg);base64,...` URIs decode natively on Android with zero network access.
    - `outline` + `outline-offset` compile to `ShapeLayer.outline` / `outlineOffset` following the shape's radii.
    - `text-overflow: ellipsis` / `clip` (`ellipsis`), `-webkit-line-clamp` / `line-clamp` (`maxLines`), `white-space: normal|nowrap|pre|pre-wrap|pre-line` (`ws`), and `text-decoration` (`underline`/`line-through`/`overline`, `color`, `style: solid|dashed|dotted|double|wavy`, `w`) compile natively to `TextLayer`.
    - `aspect-ratio` resolves naturally through the Studio browser layout pass.
    - Simple infinite `@keyframes` (`opacity`, `transform` `translate`/`rotate`/`scale`, `linear`/`ease`, `normal`/`alternate`) map onto native `loop` / `loop_return` `complex` animations (`t.anims`).
13. **Automatic Subtree Baking & No-Silent-Drop Diagnostics:**
    - Static subtrees whose appearance depends on unsupported Skia primitives (SVG `<filter>`/`<mask>`/`<clipPath>`/`<text>`/transforms, `mask-image`, `border-image`, complex `filter` chains, repeating/layered/sized CSS gradients, skew/3D transforms, vertical `writing-mode`, `<canvas>`, form controls) are automatically rasterized in Web Studio via SVG / `<foreignObject>` to compact embedded WebP/PNG `ImageLayer`s at adaptive density (2×→1×), respecting the 128 KB target / 256 KB hard cap.
    - Elements containing live formulas (`$...$`, `{{...}}`), `data-touch` actions, or live hooks (`data-clock`, `data-timer`, `data-pager`, `data-each`, etc.) are **never** baked.
    - Every baked element (with tag/class/id, reason, and byte cost), every widget-incompatible construct (`<script>`, `on*`, `<video>`/`<audio>`/`<iframe>`, text inputs, `:hover`/`:focus`, CSS `transition`, remote resources), and any remaining non-default unsupported CSS properties are reported explicitly in the Studio notices panel.

---

## 3. Beyond-KWGT `vwgt-2` Native Primitives

| Primitive | HTML Hook | Native Android Layer |
|---|---|---|
| **Dynamic Repeat List** | `<div data-each="api.hn.items" data-limit="12" data-scroll="true" data-as="item" data-gap="6">...</div>` (or `overflow-y: scroll` on `data-each`) | `RepeatLayer` (`api.<id>.<path>`, `calendar.events`, `weather.daily`, `weather.hourly`, `rss.<url>`); optional API 31+ scrollable `ListView` with per-row taps |
| **Animated Pager (Auto or Tap-Driven)** | `<div data-pager="manual" data-transition="flip" data-touch="pager:next"><div>Face 1</div><div>Face 2</div></div>` (or `data-pager="4000"` / `data-interval="0"`) | `OverlapGroup(pager=true)` → API 31+ `ViewFlipper` (`≤ 8` pages, `1500–60000 ms` auto or `0` manual, `fade`/`slide`/`flip`, zero wakeups; bitmap redraw fallback on API <31) |
| **Live Analog Clock** | `<div data-clock="braun" data-live="true" data-show-sec="true" data-tz="Asia/Tokyo"></div>` | `ClockLayer(live=true)` → dial in bitmap + API 31+ launcher-ticked `AnalogClock` hand `Icon`s (incl. seconds & timezone, zero wakeups) |
| **Live Digital Timer** | `<div data-timer="focus" data-timer-format="Focus %s" data-touch="timer_toggle:focus:25">$st(timer, focus)$</div>` | `TextLayer(liveTimer="focus")` → API 31+ launcher-ticked `Chronometer` driven by `timer_toggle` / `timer_reset` (zero wakeups) |
| **Native 7×N Heatmap** | `<div data-heatmap="habit" data-cols="12" data-rows="7" data-empty="#E4ECE7" data-accent="#15803D"></div>` | `HeatmapLayer` (counter history, CSV, or `api.<id>.<path>`, `*` flattens arrays: `api.commits.*.days`). Values 0-4 are levels; larger raw counts are graded by quartiles, newest last. |
| **Declared API Connection** | `<div data-api="gh" data-url="https://api.github.com/repos/o/r" data-method="GET" data-headers="Authorization" data-sample='{"stargazers_count":12}'></div>` (JSX: `<Api id="gh" url="..." sample={...} />`) | None: removed from the layout and exported as an `apiSpecs` blueprint (URL, method, header names; never header values or the sample). The phone asks for the header values when the widget is added. `data-sample` is Studio/Gallery preview data only. |
| **Logic Flow** | `<div data-flow="plug" data-flow-on="$bi(charging)$" data-flow-if="$bi(charging)=1$" data-flow-do="set_global:mode:charging; counter_step:plugs"></div>` (JSX: `<Flow id="plug" on="..." if="..." do="..." />`) | None: removed from the layout and exported in `flows` (at most 8). Fires when `on` changes between widget updates and `if` holds; the first value is a baseline. Use `on="event:<name>"` to fire on named events emitted via `emit_event:<name>`. Only tap-free actions run (globals, scene vars, counters, timers, media, `api_call`, `refresh`, `broadcast`, `emit_event`, `math_global`, `math_scene_var`, `set/toggle/cycle_scene_var`); others are dropped with a warning. Flows now also run on **live wallpapers** (not just widgets). |
| **Native QR Code** | `<div data-qr="https://vulcanlauncher.dev" data-fg="#14171D" data-bg="#FFFFFF" data-quiet="2"></div>` | `QrLayer` (zero-dependency pure-Kotlin ISO QR encoder) |
| **Intra-Widget Glass Blur** | `<div data-blur-behind="12" style="background:rgba(255,255,255,0.68);">` | `ShapeLayer.blurBehindDp` (StackBlur of layers already rendered behind the glass card) |
| **Procedural Surface Texture** | `<div data-texture="grain|dots|grid|hatch|waves|crosshatch|checker|scanlines|noise-color" data-texture-alpha="0.06">` | `FillSpec.texture` (cached tiled `BitmapShader`, 9 kinds) |
| **Live GPU Shader** | `<div data-shader="aurora|liquid-metal|mesh-gradient|glass|grain|ripple|starfield|nebula|plasma|dynamic-sky|rain-glass|chromatic" data-shader-colors="#06101F,#10B981,#38BDF8,#818CF8" data-shader-speed="1" data-shader-intensity="1" data-shader-scale="1"></div>` | `ShaderLayer` (API 33+ AGSL `RuntimeShader` on Wallpaper & StandBy; static gradient fallback on API <33 & widgets; 12 built-in names) |
| **Responsive Size Classes & Numeric Container Queries** | `data-when="compact|wide|tall|large"` (keywords) OR `data-when="w>=280"` / `data-when="h<140"` / `data-when="aspect>1.5"` (numeric) with `&` (AND), `,` (OR), `!` (negation) | `LayerTransform.whenSize` — evaluated at runtime on resize |
| **Any-API Charts (9 kinds)** | `<div data-chart="api.metrics.series" data-chart-kind="line|area|bars|step|pie|donut|radar|stacked_bars|sparkline" data-chart-colors="#FF0000,#00FF00" data-chart-labels="A,B,C" data-threshold="25" data-threshold-color="#DC2626" data-markers="true" data-show-labels="true" data-grid="true" data-min="0" data-max="100" data-donut-ratio="0.6">` | `ChartLayer` (built-in series OR any JSON array from `apiFeeds`; ≤12 colors, ≤16 labels) |
| **Activity Rings & Gauge Progress** | `<div data-progress="$bi(level)$" data-progress-kind="activity_rings|gauge" data-values="75,50,25" data-colors="#FF0000,#00FF00,#0000FF" data-max-values="100,100,100" data-ring-gap="6" data-ticks="true" data-needle-color="#DC2626">` | `ProgressLayer` (`activity_rings`: ≤5 concentric rings; `gauge`: needle dial with optional ticks) |
| **Native Particle Engine** | `<div data-particles="rain|snow|stars|embers|bubbles|confetti|fireflies|flow_field|custom" data-count="48" data-speed="1" data-gx="0" data-gy="0" data-spread="360" data-size-min="2" data-size-max="6" data-shape="circle|line|star|square|ring" data-colors="#FFF,#ACC" data-turbulence="0.4" data-gyro="true" data-touch-react="none|attract|repel|burst" data-audio-react="false" data-bounce="false" data-fade="true" data-seed="1337" data-blend="normal">` | `ParticleLayer` (9 emitters, deterministic seeded physics, gyro/touch/audio reactivity, bounce/wrap, edge fade; ≤2 layers, ≤120 particles each, 40 in eco mode; static snapshot fallback on widgets) |
| **Persistent Scene Variables** | `<div data-state="mode" data-type="text" data-scope="scene" data-default="idle" data-persist="true"></div>` | `doc.globals` entry with `scope: "scene"` — shared across widgets & wallpaper via `$sv(name)$` / `{{ scene.name }}` (≤64 vars) |
| **Repeat Layer Filter/Sort/Grid** | `<div data-each="weather.daily" data-filter="item.max > 20" data-sort-by="max" data-sort-dir="desc" data-cols="2" data-empty="No data">` | `RepeatLayer.filterExpr` / `sortBy` / `sortDir` / `columns` / `emptyText` |
| **StackGroup Wrap & Grid** | `<div data-wrap="true" data-cross-gap="12" data-cols="3" data-auto-fit="60" style="display:flex;flex-wrap:wrap;gap:6px;">` | `StackGroup.wrap` / `crossGap` / `cols` / `autoFit` |

---

## 3b. Launcher-Driven Widget Motion (API 31+, Zero App Wakeups)

All four launcher-driven overlays below are positioned at the exact layer `rectDp` on API 31+ (`RemoteViews.setViewLayoutMargin/Width/Height`), require **zero background wakeups** and **no foreground service**, and fall back transparently to static Skia bitmap rendering on API 26–30, rotated/scaled parent transforms, or launchers without API 31+ support:

1. **Live Analog Clock (`data-clock="..." data-live="true"` → `ClockLayer.live`):**
   - The dial, ticks, brand label, and date window stay in the Skia background bitmap; hour, minute, and optional second hands (`data-show-sec="true"`) are rendered as narrow pivot-centered bitmaps and passed via API 31+ `RemoteViews.setIcon` (`setDial`, `setHourHand`, `setMinuteHand`, `setSecondHand`) + `setTimeZone` (`data-tz`).
   - Up to 2 live clocks per widget. Existing clocks (`live = false`) render identically to before.
   - **Hand styling** (live and baked hands share `ClockHands.kt` geometry; Studio uses the same numbers): `data-hands="round|square|taper"` (stroke cap or needle), `data-hand-width` (multiplier, 0.25–4, default 1), `data-hour-len` / `data-min-len` / `data-sec-len` (% of the dial radius, 10–100, defaults 52 / 76 / 80). Colors: `data-hand` (hour/minute), `data-accent` (seconds hand and centre dot).
   - **Stacking:** `AnalogClock` is a view above the widget bitmap, so layers painted after a live clock are rendered into a second bitmap (`widget_image_top`) stacked above the clock views; they appear above the hands as in Studio. Platform limits that remain: (a) with two live clocks, layers between them sit below the first clock's hands; (b) live timers, scrollable lists and pagers are views above both bitmaps, so one placed *before* a clock still covers its hands; (c) `data-blur-behind` on a layer after a clock blurs the bitmap below it but not the hands; (d) hands can't have shadows or gradients (one solid-colour bitmap per hand, rotated by the launcher).
2. **Live Digital Timer (`data-timer="<key>"` + optional `data-timer-format="... %s"` → `TextLayer.liveTimer` / `liveTimerFmt`):**
   - Paired with `timer_toggle:<key>:<mins>` and `timer_reset:<key>` touch actions. While the timer is running or paused (`remainingMs > 0`), Android renders a native `Chronometer` in countdown mode (`setChronometerCountDown(true)` + `setChronometer`), counting every second in the launcher process. When idle or expired, it falls back to static Skia text.
   - **RemoteViews `Chronometer` styling limits:** RemoteViews supports text color (`setTextColor`), scaled text size (`setTextViewTextSize`), horizontal alignment (`setGravity`), letter spacing (`setLetterSpacing`), tabular numerals (`fontFeatureSettings="tnum"`), and `%s` format strings (`setFormat`). It does **not** support custom font families, bold/italic weights (uses system sans-serif), text stroke, drop shadow, gradient `textFill`, curved arc text, BBCode markup, `fitWidth` shrinking, or auto-stopping at `00:00` (RemoteViews cannot attach an `OnChronometerTickListener`, so an un-reset countdown continues into negative values `-00:01` until refreshed/reset).
3. **Scrollable Repeat Lists (`data-each="..." data-scroll="true"` or `overflow: scroll` / `overflow-y: scroll` on `data-each` → `RepeatLayer.scrollable`):**
   - Vertical repeat lists (`≤ 24` items) render each row to an individual PNG served through `WidgetImageProvider` (`content://dev.vulcanlauncher.alloy.render/...`, keeping Binder IPC well below 1 MB) and bind them to a `ListView` via `RemoteViews.RemoteCollectionItems` (API 31+).
   - Per-row `data-touch` actions (including interpolated `{{ item.* }}` targets like `open_url:{{ item.url }}`) work via `setPendingIntentTemplate` + `setOnClickFillInIntent`.
   - Below API 31 (or for horizontal repeats), falls back to today's clamped static list. Up to 2 scrollable lists per widget.
4. **Animated Pages — Auto-Cycling or Tap-Driven (`data-pager="4000"` | `data-pager="manual"` | `data-interval="0"`, optional `data-transition="fade|slide|flip"` → `OverlapGroup.pager` / `pagerIntervalMs` / `pagerTransition`):**
   - Direct child elements become pages (capped at **8 pages**). Use a positive interval (`1,500–60,000 ms`, default `4,000 ms`) for auto-cycling (`android:autoStart="true"` + remotable `setFlipInterval`), or `data-pager="manual"` / `data-pager="0"` / `data-interval="0"` (JSON `"interval": 0`) for a tap-only pager (`android:autoStart="false"`).
   - Transition per pager (`data-transition="fade|slide|flip"`, JSON `"transition"` omitted for default `"fade"`):
     - `fade` (default): framework alpha cross-fade (`@android:anim/fade_in` / `@android:anim/fade_out`).
     - `slide`: horizontal slide in from right / out to left (`@anim/pager_slide_in` / `@anim/pager_slide_out`).
     - `flip`: two-phase scale-X card turn (`@anim/pager_flip_in` / `@anim/pager_flip_out` — classic View animation `<scale>` + `<alpha>` with `startOffset`, since `ViewFlipper` cannot run 3D `ObjectAnimator` flips).
   - Pair with `data-touch="pager:next"`, `data-touch="pager:prev"`, or `data-touch="pager:<0-based-index>"` (optional `:<slot|name|id>`, e.g. `pager:next:1` or `pager:2:deck`, JSON `{ "type": "pager", "target": "next|prev|0..7", "arg": "" }`). On API 31+, tapping sends a partial `RemoteViews` update (`partiallyUpdateAppWidget` with `setDisplayedChild` / `showNext` / `showPrevious`) so the launcher animates the change in place without rebuilding the bitmap, and persists the active page per widget ID and slot so periodic redraws never snap back to page 0.
   - Below API 31 (or rotated/scaled fallback), tapping updates the persisted page index and redraws the static Skia bitmap to show the selected page without animation. Up to 2 live pagers per widget.

---

## 4. Expressions: Modern `{{ expr | pipe }}` + Classic `$...$`

Both expression syntaxes work identically on Web and Android (`FormulaEngine.kt`):

- **Mustache & Pipes (19 chained pipes):**
  - `{{ api.github.stargazers_count | compact }}` → `1.2k` (`1.5M`, `2.1B`)
  - `{{ item.title | upper }}` / `{{ item.author | lower }}` / `{{ wi(temp) | round }}`
  - `{{ vars.city }}` (reads Quick Global `city`)
  - `{{ scene.theme }}` (reads scene variable `theme`) / `{{ state.mode }}` (reads widget global `mode`)
  - `{{ item.<field> }}`, `{{ index }}`, `{{ index1 }}` inside `data-each` repeat templates
  - **All 19 pipes:** `upper`/`uppercase`, `lower`/`lowercase`, `cap`/`capitalize`, `compact`, `round`/`int`, `floor`, `ceil`, `abs`, `trim`, `percent`, `c2f`, `f2c`, `km2mi`, `mi2km`, `dur`, `fixed:N`, `pad:N`, `truncate:N`, `default:fallback` — chainable: `{{ 1234 | compact | upper }}` → `1.2K`
- **Classic `$...$` Functions:**
  - Time & Astro: `$df("HH:mm")$`, `$df("EEE, MMM d")$`, numeric unpadded tokens `$df(H)$`/`$df(m)$`/`$df(s)$`/`$df(d)$`/`$df(M)$`/`$df(yyyy)$`, `$dp(day|year|greeting)$`, `$ai(sunrise|sunset|daylight|isday|mphase|millum|mage|season|dawn|dusk)$`, `$tz(NYC, time)$`
  - **NOAA Solar Position (`$ai(...)$ expansion):** `$ai(sol_alt)$` (sun altitude °), `$ai(sol_az)$` (sun azimuth °), `$ai(sol_noon)$` (solar noon time), `$ai(golden_am)$` / `$ai(golden_pm)$` (golden hour start/end), `$ai(day_pct)$` (`0..100` % of daylight elapsed), `$ai(next_full)$` / `$ai(next_new)$` (days until next full/new moon)
  - Weather & AQI: `$wi(temp|cond|feels|hum|wind|uv|pressure|wind_dir|wind_cardinal|precip)$`, `$wf(0, max)$`, `$aq(aqi|label|usaqi|euaqi|pm25|pm10)$`, `$li(city)$` (supports both optional Open-Meteo AND 100% offline **Breezy Weather / Gadgetbridge** `ACTION_GENERIC_WEATHER` broadcasts)
  - Device, Sensors & Media: `$bi(level|charging|temp|eta|cycles|health|rem_min|rem_str)$` (rem_min/rem_str = discharge ETA), `$rm(mpct|cores)$` (cores = CPU core count), `$si(accent|vol|torch|flashlight|lux|pressure|altitude|dnd|dnd_mode|audio_out|screen_w|screen_h|dpi|refresh)$`, `$nc(ssid|cell|wsig|wlevel|wrssi|csig)$`, `$ts(mobile_today|mobile_month|wifi_today|wifi_month|total_today|total_month|*_bytes|source)$`, `$mi(title|artist|pos|len|percent|cover|fft|peak|icon)$`, `$ci(title, 0)$`, `$ni(count)$`
  - Shared Wallpaper ↔ Widget Scene (`$sc(...)$`): `$sc(tap_age)$` (seconds since last widget tap, `9999` if none), `$sc(tapped[, windowSec])$` (`1` within last `1s` or `windowSec`), `$sc(tap_x[, fb])$` / `$sc(tap_y[, fb])$` (`0..100` screen % when cutout/launcher bounds are known, else `--` or `fb`), `$sc(tap_has_pos)$`, `$sc(tap_widget)$`, `$sc(audio)$` (`0..100` shared live audio level from the wallpaper visualizer), `$sc(wall_primary[, fb])$` / `$sc(wall_secondary[, fb])$` / `$sc(wall_tertiary[, fb])$` / `$sc(accent[, fb])$` (live Alloy wallpaper `WallpaperColors` hex, falling back to `fb` or Material You tokens), `$sc(wp_active)$` (`1` when Alloy live wallpaper is active), **`$sc(event)$`** (last named event name), **`$sc(event_payload)$`** (last event payload), **`$sc(event_age)$`** (seconds since last event), **`$sc(var, name[, fb])$`** (read scene variable)
  - Bluetooth, Screen Time & Health: `$bt(count|name|bat|type|summary, 0)$` (repeat: `bluetooth.devices`), `$ut(total|mins|hours|pickups|app|app_mins|app_time|app_pct, 0)$` (repeat: `usage.topApps`), `$hc(steps|goal|pct|hr|sleep|sleep_min|cal)$` (chart/heatmap: `health.steps_week`)
  - **Persistent Scene Variables:** `$sv(name[, fallback])$` — reads a scene-scoped variable shared across all widgets & the wallpaper (case-insensitive key lookup, optional fallback)
  - State & APIs: `$st(counter, habit)$`, `$gv(name)$`, `$api("id", "path")$`, `$api_len("id", "path")$`, `$if(cond, a, b)$`, `$num(x)$`, `$tc(...)$`, `$mu(...)$`, `$ce(...)$`
  - **Bounded API Aggregations:** `$api_sum("id", "path", "field")$`, `$api_avg("id", "path", "field")$`, `$api_min("id", "path", "field")$`, `$api_max("id", "path", "field")$`, `$api_join("id", "path", "field", "sep")$`, `$api_find("id", "path", "matchField", "matchValue", "returnField")$`, `$api_count_where("id", "path", "field", "eq|gt|lt|gte|lte|neq", "value")$`
  - **Math & Interpolation:** `$lerp(a, b, t)$` (linear interpolation), `$map(v, inMin, inMax, outMin, outMax)$` (range re-mapping), `$smoothstep(edge0, edge1, x)$` (Hermite easing)
  - **Unit Conversion:** `$unit(value, from, to)$` — supports `c|f|k` (temperature), `kmh|mph` (speed), `km|mi|m` (distance), `hpa|inhg` (pressure), `gb|mb|kb|b` (bytes)
  - **Formatting:** `$fmt(n, decimals[, grouping])$` (e.g. `$fmt(1234.567, 2, true)$` → `1,234.57`), `$compact(n)$` (e.g. `1.2k`, `1.5M`), `$dur(seconds[, clock])$` (e.g. `2h 5m` or `2:05`)
  - **Extended String Ops (`$tc(...)$`):** `$tc(slug, "Hello World")$` (URL-safe), `$tc(reverse, "alloy")$`, `$tc(repeat, "ab", 3)$` (max 32), `$tc(contains, "hi world", "world")$` (`1`/`0`), `$tc(starts, ...)$`, `$tc(ends, ...)$`, `$tc(reg, input, pattern, replacement)$` (ReDoS-safe: nested quantifiers rejected)
  - **Extended Color Ops (`$ce(...)$`):** `$ce("#808080", lighten, 20)$`, `$ce("#808080", darken, 20)$`, `$ce("#FF0000", shift_hue, 120)$`, `$ce("#FF0000", hsl_h)$` / `hsl_s` / `hsl_l` (extract HSL components)

---

## 5. Touch Actions, Quick Globals & Reusable `.vkomp.json`

- **Touch Actions (+ up to 5 `;`-chained actions & optional haptics):** `data-touch="toggle_global:focus_mode; api_call:home_assistant; refresh"`
  - **Flashlight Toggle:** `data-touch="toggle_flashlight"` (optional `:on` / `:off`, zero camera permission via `CameraManager.setTorchMode`), with live state exposed as `$si(torch)$` / `$si(flashlight)$` (`1` = on, `0` = off).
  - **Generic Intent (Activities Only):** `data-touch="launch_intent:android.intent.action.DIAL|data=tel:5550199|pkg=...|cls=...|extra.<key>=<val>"` (JSON fields: `"type": "launch_intent"`, `"target"` = action, optional `"data"`, `"pkg"`, `"cls"`, `"extras"`). Enforces an untrusted-document security boundary: starts exported activities only (never services/broadcasts or Alloy's own non-exported components), strips URI permission grant flags (`FLAG_GRANT_*`), and refuses dangerous actions (`ACTION_CALL`, package install/uninstall, factory reset, device admin).
  - **Pager Control:** `data-touch="pager:next"`, `data-touch="pager:prev"`, or `data-touch="pager:<0-based-index>"` (optional `:<slot|name|id>`, e.g. `pager:next:1`, `pager:0:deck`, aliases `pager_next` / `pager_prev` / `pager_set:<idx>`; JSON: `"type": "pager"`, `"target": "next|prev|0..7"`, optional `"arg"`). Animates the launcher `ViewFlipper` in place via partial `RemoteViews` update on API 31+, persists the active page across redraws, and redraws the selected page on API 26–30.
  - **Scene Variable Actions:** `set_scene_var:<name>:<value>`, `toggle_scene_var:<name>`, `cycle_scene_var:<name>:<opt1|opt2|opt3>`, `math_scene_var:<name>:<expr>` (e.g. `+1`, `*2`, `add:5:0:100`) — read back via `$sv(name)$` / `{{ scene.name }}`.
  - **Global Math Actions:** `math_global:<name>:<expr>` — arithmetic on Quick Globals (e.g. `math_global:goal:+5`).
  - **Named Events:** `emit_event:<name>[:<payload>]` — broadcasts a named event on the shared `SceneBus`; read back via `$sc(event)$`, `$sc(event_payload)$`, `$sc(event_age)$`. Flows can trigger on `on="event:<name>"`.
  - **Conditional Action Guards:** Prefix any action with `if:<expr>?` to run it only when the formula condition holds — e.g. `data-touch="if:bi(level)<20?set_scene_var:alert:low"`.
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
  - Syntax: `<trigger>[:<global|expr>]:<action>[:<amount>][:angle=<deg>][:center=<page>][:speed=<pct>][:dur=<ms>][:delay=<ms>][:ease=<straight|normal|inverted|overshoot|cubic(x1,y1,x2,y2)|spring(stiff,damp)>][:rep=<count>][:alt=0|1][:kf=<p(x=..,y=..,s=..,rot=..,rx=..,ry=..,a=..,c=#..,trim=..,ease=..)|...>]`
  - Triggers: `bg_scroll` (multi-screen launcher parallax), `gyro` (tilt parallax via `Sensor.TYPE_ROTATION_VECTOR`, disabled when hidden), `global:<name>` (smooth transition driven by a Quick Global switch), `formula:<expr>` (driven by any live numeric/boolean formula), `loop`, `loop_return`, `unlock` (plays on `ACTION_USER_PRESENT`), **`audio[:<band>]`** (driven by live audio level / frequency band), **`time:<second|minute|hour|day>`** (continuous time-based rotation), **`event:<name>`** (plays when a named event is emitted via `emit_event:`).
  - Actions: `scroll`, `fade_in`, `fade_out`, `scale_in`, `scale_out`, `rotate`, **`flip_x` / `rotate_3d_x`**, **`flip_y` / `rotate_3d_y`** (true 3D perspective camera transform), and **`complex`** (up to 16 keyframe stops via `kf=0(...)|50(...)|100(...)`).
  - **Easing:** `straight` (linear), `normal`, `inverted`, `overshoot`, **`cubic(x1,y1,x2,y2)`** (cubic-Bézier, e.g. `cubic(0.2,0.8,0.2,1)`), **`spring(stiff,damp)`** (damped spring physics, e.g. `spring(240,16)`).
  - **Keyframe color & path trim:** `kf=0(c=#FF0000,trim=0)|100(c=#00FF00,trim=1)` interpolates tint color and path trim fraction across keyframes.
  - **Repeat & alternate:** `rep=3` (repeat count), `alt=1` (alternate direction on repeat).
  - Example: `data-anim="bg_scroll:scroll:360:angle=180:center=2; bg_scroll:flip_y:28:center=2; loop_return:complex:dur=4000:ease=spring(240,16):kf=0(y=0,a=0.85)|50(y=-10,s=1.08,ry=12,a=1)|100(y=0,a=0.85)"`
- **Real-Time Audio FFT Music Visualizer (`data-visualizer`):**
  - `<div data-visualizer="bars|mirror|wave|radial" data-bars="22" data-gap="3" data-radius="3" style="background: linear-gradient(90deg, #38BDF8, #818CF8);"></div>`
  - Draws a smooth multi-harmonic spectrum while music plays. Alloy doesn't ask for the microphone, so it never captures audio; `AudioVisualizerSampler` would use Android `audiofx.Visualizer(0)` only if `RECORD_AUDIO` were declared and granted.
  - Also exposes `$mi(fft, 0..31)$` and `$mi(peak)$` (`0..100`) for custom music-reactive formulas.
- **Live GPU Shader Layers (`data-shader`, Android 13 / API 33+ AGSL `RuntimeShader`):**
  - `<div data-shader="aurora|liquid-metal|mesh-gradient|glass|grain|ripple|starfield|nebula|plasma|dynamic-sky|rain-glass|chromatic" data-shader-colors="#06101F,#10B981,#38BDF8,#818CF8" data-shader-speed="1" data-shader-intensity="1" data-shader-scale="1"></div>`
  - **Built-in library only (no custom AGSL source) — 12 shaders:** `aurora`, `liquid-metal`, `mesh-gradient`, `glass` (translucent frosted optical overlay with tilt-reactive caustics and Fresnel rim), `grain` (animated 35mm film grain & vignette overlay), `ripple` (touch-reactive concentric waves), `starfield` (parallax star field), `nebula` (volumetric cloud noise), `plasma` (flowing energy field), `dynamic-sky` (time-of-day sky gradient), `rain-glass` (water droplet refraction), `chromatic` (RGB split aberration). Unknown shader names are skipped cleanly and flagged via compiler/`FormulaAnalyzer` warnings.
  - **Formula-capable parameters:** `data-shader-colors` (up to 4 comma-separated hex colors, `var(--...)`, or `$...$` formulas), `data-shader-speed` (`0–4`, default `1`), `data-shader-intensity` (`0–2`, default `1`), and `data-shader-scale` (`0.25–4`, default `1`), plus inherited `border-radius` (`radius`) and `mix-blend-mode` / `data-blend` (`blend`).
  - **Reactive uniforms:** every shader receives live `uTime`, `uResolution`, device tilt (`uTilt`), last tap position & elapsed age (`uTouch`, `uTouchAge`), audio level & 4-band spectrum (`uAudio`, `uSpectrum`), and local time-of-day phase (`uDayPhase`).
  - **Hardware canvas, frame cap & battery:** renders with compiled & cached `RuntimeShader` on both `VulcanWallpaperService` (`lockHardwareCanvas()`) and `VulcanDreamService` (hardware-accelerated StandBy window) on API 33+. Continuous shader frames are **capped at 30 fps** by default (configurable via `data-fps`, see below), run only while the surface is visible and contains a valid shader layer, and stop automatically when hidden or when Android Battery Saver is active. Below API 33 and in software home-screen widgets, each shader falls back to a static gradient approximation from its evaluated colors. Capped at **2 shader layers per document**.
- **Wallpaper FPS & Battery Mode (`data-fps` / `data-battery-mode`):**
  - `<meta name="alloy-fps" content="60">` / `<meta name="alloy-battery-mode" content="eco">` in `<head>`, or `data-fps="48"` / `data-battery-mode="full"` on a `data-scene` element, or JSX `<Scene mode="ripple" fps={60} batteryMode="eco" />`.
  - **`data-fps`:** target frame rate `10–60` (default `30`). Clamped to this range; `30` is the default and not emitted in JSON.
  - **`data-battery-mode`:** `auto` (default — system decides), `eco` (reduces fps and particle count to 40 when Battery Saver is active), `full` (always maximum quality). Invalid values are ignored.
  - JSON: top-level `"scene": { "fps": 60, "battery": "eco" }`.
- **Live Wallpaper Telemetry & System Integration (`si(...)`, Material You & Zoom):**
  - `$si(wp)$` (`1` in live wallpaper mode, `0` in widget mode), `$si(screen)$` (`1..N` active page), `$si(screenc)$` (total screens), `$si(scroll)$` (`0..100` horizontal scroll %), `$si(gyrox)$` / `$si(gyroy)$` (`-100..100` tilt).
  - API 27+ `onComputeColors()` extracts `WallpaperColors` off the draw path from a downscaled frame so Material You theming and launcher light/dark text follow the wallpaper, and publishes those colors on the in-process `SceneBus` so widgets using `$sc(wall_primary|wall_secondary|wall_tertiary|accent)$` tint themselves to match. API 30+ `onZoomChanged(zoom)` applies subtle notification-shade zoom matching scroll parallax.
- **Native Particle Engine (`data-particles`):**
  - `<div data-particles="rain|snow|stars|embers|bubbles|confetti|fireflies|flow_field|custom" data-count="48" data-speed="1" data-gx="0" data-gy="0" data-spread="360" data-size-min="2" data-size-max="6" data-shape="circle|line|star|square|ring" data-colors="#FFF,#ACC" data-turbulence="0.4" data-gyro="true" data-touch-react="none|attract|repel|burst" data-audio-react="false" data-bounce="false" data-fade="true" data-seed="1337" data-blend="normal" style="position:absolute;inset:0;"></div>`
  - **9 emitters:** `rain`, `snow`, `stars`, `embers`, `bubbles`, `confetti`, `fireflies`, `flow_field`, `custom` (custom uses `data-gx`/`data-gy` for gravity direction).
  - **Physics:** deterministic seeded simulation (`data-seed`), gravity (`data-gx`/`data-gy`, clamped ±400), spread angle (`data-spread`, 0–360°), turbulence (`data-turbulence`, 0–4), speed multiplier (`data-speed`).
  - **Reactivity:** `data-gyro="true"` (tilt shifts particles), `data-touch-react="none|attract|repel|burst"` (touch interaction), `data-audio-react="true"` (audio level boosts speed).
  - **Behavior:** `data-bounce="true"` (bounce off edges vs wrap-around), `data-fade="true"` (alpha fades near edges), `data-shape="circle|line|star|square|ring"`, `data-colors` (up to 6 comma-separated), `data-blend` (any of the 16 blend modes).
  - **Budgets:** ≤2 particle layers per document, 4–120 particles per layer (clamped), reduced to 40 in eco/Battery Saver mode. Static snapshot fallback on home-screen widgets (particles are live only on Wallpaper/StandBy/Studio).
  - JSX: `<ParticleLayer emitter="stars" count={48} shape="star" gyro touch="repel" seed={2024} />` or `<Particles ...>` (alias).
- **Opt-In Connected Wallpaper ↔ Widget Ripple (`data-scene="ripple"`):)**
  - Add `<div data-scene="ripple" data-color="$gv(accent)$" data-duration="750"></div>` (or `data-scene="ripple"` on the root element, or `<meta name="alloy-scene" content="ripple">`; JSON top-level `"scene": { "ripple": true, "color": "...", "durationMs": 750 }`, duration clamped `250–2000 ms`).
  - When any Alloy home-screen widget is tapped in the shared process, an opting-in Alloy live wallpaper wakes its `Choreographer` loop strictly for the ripple's duration (then returns to its normal redraw schedule), drawing a positioned luminous ripple when the widget's screen position is known (via `BackdropCutout` or launcher `sourceBounds`) or a full-screen ambient pulse otherwise. Existing wallpapers without `scene.ripple` do not wake or change.
- **CLI Multi-Page Verification & AI Audit Loop** (run `npm run build` first; the CLI drives the built `dist/studio.html`):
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
