# Writing Widgets in JSX

Alloy Studio's editor takes **compile-time JSX/TSX**. The source runs **once, in the browser**, when you compile. It turns into the same HTML + CSS described in [HTML-COMPONENT-FORMAT.md](HTML-COMPONENT-FORMAT.md), which then compiles to `vwgt-2` native Skia layers. Nothing in your JSX runs on the phone.

```
JSX/TSX ──(Sucrase + static h(), once in browser)──▶ HTML + utility CSS ──▶ vwgt-2 ──▶ Android Canvas
```

So JavaScript is for **building the layout** (loops, helper components, geometry math). Anything that changes on the phone (time, battery, media, API data, taps) is a **formula** or a **data attribute**, exactly as in HTML mode.

The compiler lives in `src/engine/jsx-compiler.ts`; the built-in widgets in `src/engine/jsx-presets.ts` are working examples.

## A minimal widget

```jsx
function Stat({ label, value }) {
  return (
    <div className="flex flex-col gap-1">
      <span className="text-xs font-semibold uppercase tracking-wide text-alloy-muted">{label}</span>
      <span className="text-[28px] font-light tabular-nums text-alloy-ink">{value}</span>
    </div>
  );
}

export default function Clock() {
  return (
    <Widget className="flex items-center justify-between p-4 rounded-[26px] bg-alloy-surface" texture="grain">
      <Global name="accent" type="color" label="Accent" value="#B8501A" />
      <Stat label="Time" value={f('df("HH:mm")')} />
      <Stat label="Battery" value={f('bi(level)')} />
    </Widget>
  );
}
```

- Export a default component, or write a single JSX element at the top level. If there is no default export, a function named `Widget`, `App` or `Main` is used.
- Primitives (`<Widget>`, `<Global>`, …) and the `f()` / `expr()` helpers are pre-injected. Don't import anything.
- TypeScript annotations are fine; they are stripped.

## Live values: `f()` and `expr()`

| Helper | Writes | Example |
|---|---|---|
| `f('…')` | a classic `$…$` formula | `f('df("HH:mm")')` → `$df("HH:mm")$` |
| `expr('…')` | a modern `{{ … }}` expression | `expr('api.gh.stargazers_count \| compact')` → `{{ api.gh.stargazers_count \| compact }}` |

Both are plain strings, so they work as children or as prop values (`<Progress value={f('bi(level)')} />`). See section 4 of the [format spec](HTML-COMPONENT-FORMAT.md) for every function and pipe.

## Primitives

Each primitive renders a `<div>` with the matching `data-*` attributes from the format spec. Any other props (`className`, `style`, shorthand props below) pass straight through.

| Primitive | Props (default) | Becomes |
|---|---|---|
| `<Widget>` | any | root `<div>` at `width:100%;height:100%` |
| `<Global>` | `name`, `type` (`text`), `label`, `value`, `options` (array or CSV), `min`, `max`, `step` | `data-global` Quick Global |
| `<State>` | `name`, `type` (`text`/`switch`/`number`/`list`), `default`, `label`, `options`, `scope` (`widget`/`scene`), `persist` (true), `min`, `max`, `step` | `data-state` scoped state declaration |
| `<Api>` | `id`, `url`, `method` (`GET`), `name`, `body`, `headers` (names only), `lan`, `sample` | `apiSpecs` blueprint; removed from the layout |
| `<Flow>` | `id`, `on`, `if`, `do` | `flows` entry; removed from the layout |
| `<Clock>` | `kind` (`braun`), `live`, `showSec`, `showDate` (true), `tz`, `brand`, `dial`, `tick`, `hand`, `accent`, `hands` (`round`/`square`/`taper`), `handWidth` (1), `hourLen` (52), `minLen` (76), `secLen` (80) — lengths in % of the dial radius | `data-clock` |
| `<Timer>` | `id` (`focus`), `format` | `data-timer`; default text `$st(timer, <id>)$` |
| `<Each>` | `from`, `as` (`item`), `limit` (6), `scroll`, `gap`, `dir`, `filter`, `sortBy`, `sortDir`, `cols`, `empty` | `data-each` repeater |
| `<Pager>` / `<Page>` | `mode="manual"` or `interval` (4000 ms), `transition` (`fade`/`slide`/`flip`) | `data-pager`; each `<Page>` is one face |
| `<Chart>` | `source` (`weather.hourly_temp`), `kind` (`area`/`line`/`bars`/`step`/`pie`/`donut`/`radar`/`stacked_bars`/`sparkline`), `colors`, `labels`, `threshold`, `thresholdColor`, `markers`, `showLabels`, `grid`, `min`, `max`, `donutRatio` | `data-chart` |
| `<Heatmap>` | `source` (`habit`), `cols` (12), `rows` (7), `gap` (3), `radius` (3), `empty`, `accent` | `data-heatmap` |
| `<Qr>` | `value`, `fg`, `bg`, `quiet` (2) | `data-qr` |
| `<Shader>` | `kind` (`aurora` + 11 more), `colors` (array or CSV), `speed`, `intensity`, `scale` | `data-shader` |
| `<Progress>` | `value` (`$bi(level)$`), `kind` (`ring`/`linear`/`arc`/`seg_bar`/`seg_ring`/`dots`/`activity_rings`/`gauge`), `min`, `max`, `start`, `sweep`, `thickness`, `segments`, `gap`, `roundCap`, `fill`, `endFill`, `track`, `dotSeries`, `dotLabels`, `values`, `colors`, `maxValues`, `ringGap`, `ticks`, `needleColor` | `data-progress` |
| `<Icon>` | `name` (`sun`), `strokeWidth` | `data-icon` |
| `<Visualizer>` | `kind` (`bars`), `bars` (20), `gap` (3), `radius` (3) | `data-visualizer` |
| `<Calendar>` | `monday` (true), `header`, `headerFmt`, `accent`, `weekend`, `todayText`; text scales with the box size | `data-calendar` |
| `<Shape>` | `kind` (`round_rect`), `sides`, `start`, `sweep`, `dash`, `gap` | `data-shape` |
| `<Scene>` | `mode` (`ripple`), `color`, `duration`, `fps` (10–60), `batteryMode` (`auto`/`eco`/`full`) | `data-scene` |

### Scoped state: `<State>`

```jsx
<State name="mode" default="idle" type="text" scope="scene" />
<State name="theme" default="light" type="list" options={["light", "dark", "auto"]} scope="widget" />
<State name="count" default={0} type="number" scope="scene" persist={true} />
```

- `scope="widget"` (default): per-widget state, read via `$gv(name)$` / `{{ state.name }}`.
- `scope="scene"`: persistent cross-widget + wallpaper state, read via `$sv(name)$` / `{{ scene.name }}` / `$sc(var, name)$`. Up to 64 scene variables.
- `persist={false}` keeps the value in memory only (resets on reboot).

### Action helpers (compile-time string builders)

These pure functions build `data-touch` action strings at compile time — zero JS ships to Android:

| Helper | Output | Example |
|---|---|---|
| `toggle(name, scope?)` | `toggle_global:name` / `toggle_scene_var:name` | `onTap={toggle('mode')}` |
| `setState(name, value, scope?)` | `set_global:name:value` / `set_scene_var:name:value` | `onTap={setState('alert', 'low', 'scene')}` |
| `mathState(name, expr, scope?)` | `math_global:name:expr` / `math_scene_var:name:expr` | `onTap={mathState('count', '+1')}` |
| `cycleState(name, options, scope?)` | `cycle_global:name` / `cycle_scene_var:name:opt1\|opt2` | `onTap={cycleState('theme', ['light','dark'])}` |
| `emit(event, payload?)` | `emit_event:event[:payload]` | `onTap={emit('refresh', 'now')}` |
| `whenAction(cond, action)` | `if:<cond>?<action>` | `onTap={whenAction('bi(level)<20', setState('alert','low','scene'))}` |
| `chain(...actions)` | `action1; action2; ...` | `onTap={chain(toggle('a'), emit('b'))}` |
| `stateVar(name, fallback?)` | `$sv(name)$` / `$sv(name, "fb")$` | `{stateVar('theme', 'light')}` |

### `onTap` / `visible` aliases

- `onTap="..."` is an alias for `touch="..."` — both become `data-touch`.
- `visible={...}` is an alias for `vis={...}` — both become `data-vis`.
- Passing a JS function to `onTap`/`touch` is a **compile error** — use the string helpers above.

### Design tokens: `<Tokens>` + `tok()`

```jsx
<Tokens
  colors={{ accent: '#B8501A', surface: '#FCF9F2', ink: '#1D1814' }}
  spacing={{ sm: '8px', md: '14px' }}
  radii={{ card: '24px' }}
  dark={{ surface: '#14171D', ink: '#F8FAFC' }}
  dynamic="material-you"
  exposeGlobals={false}
/>

// Use tokens anywhere:
<div style={{ color: tok('accent'), background: tok('colors.surface', '#FCF9F2'), padding: tok('spacing.md') }} />
```

- Emits `:root { --tok-<group>-<key>: value; --<key>: var(--tok-<group>-<key>); }` CSS variables.
- `tok('accent')` → `var(--accent)`; `tok('accent', '#B8501A')` → `var(--accent, #B8501A)`; `tok('colors.accent')` → `var(--tok-colors-accent)`.
- `dark={{ ... }}` overrides resolve via `$if(si(dark)=1, "<dark>", "<light>")$`.
- `dynamic="material-you"` resolves color tokens via `$sc(accent, "<fallback>")$`; `dynamic="wallpaper"` via `$sc(wall_primary, "<fallback>")$`.
- `exposeGlobals={true}` also emits `data-global` bindings so users can tweak tokens in the Studio UI.
- Any extra group prop (e.g. `shadows={{...}}`) is accepted beyond the built-in `colors`/`spacing`/`radii`/`typography`/`motion`.

### API data

```jsx
<Api id="gh" url="https://api.github.com/repos/o/r" headers={['Authorization']} sample={{ stargazers_count: 12 }} />
<span>{f('api("gh","stargazers_count")')}</span>
<Heatmap source="api.gh.*.days" />
```

- `headers` keeps **only header names**. If you pass an object, its values are dropped. The phone asks for the values when the widget is added.
- `sample` is preview data for Studio and the Gallery only. It is never exported.
- A `*` path segment flattens arrays (`api.gh.*.days`).

### Logic (flows)

```jsx
<Global name="mode" value="idle" />
<Flow id="plug" on="$bi(charging)$" if="$bi(charging)=1$" do="set_global:mode:charging; counter_step:plugs" />
<Flow id="morning" on="$df(d)$" do="counter_reset:water" />
```

- A flow fires when its `on` value changes between widget updates and its `if` holds. The first value it sees is only a baseline.
- `do` takes the same `type:target:arg` steps as `touch`, separated by `;`. Only steps that need no tap run: `toggle_global`, `cycle_global`, `set_global`, `counter_step`, `counter_reset`, `timer_toggle`, `timer_reset`, `media`, `api_call`, `refresh`, `broadcast`. Others (opening apps or links, flashlight, volume) are left out with a warning, because Android blocks them in the background. Flows never buzz.
- `set_global` values may be formulas (`set_global:last:$df(HH:mm)$`).
- Flows run when the widget updates and don't wake the phone. Watch values that change on their own schedule: `$df(d)$` (daily), `$df(HH)$` (hourly), `$bi(...)$`, `api(...)`. A flow's own actions never fire another flow. At most 8 per widget.
- Use `on="event:<name>"` to fire a flow when a named event is emitted via `emit_event:<name>`.

## 26 Composable Built-in Components

High-level components that compose the primitives above. All are pre-injected — no imports needed.

### Clocks & Time

| Component | Key Props | Description |
|---|---|---|
| `<AnalogClock>` | `size` (120), `color`, `accent`, `live`, `showSec`, `tz`, `hands`, `handWidth` | Analog clock face (wraps `<Clock kind="braun">`) |
| `<DigitalClock>` | `format` (`HH:mm`), `showSeconds`, `showDate`, `dateFormat`, `tz`, `size` (32), `color` | Digital time + optional date |
| `<FlipClock>` | `cardBg`, `textColor`, `dividerColor`, `radius` (12), `size` (48), `tz` | Flip-style HH/MM cards |
| `<WorldClock>` | `cities` (array of `{code, label}`), `cols`, `gap` (8), `renderCity` | Multi-timezone clock grid |
| `<Countdown>` | `date` (ISO) OR `id` (timer), `label`, `format`, `size` (24) | Date countdown or live timer countdown |
| `<Stopwatch>` | `id` (`stopwatch`), `size` (32), `showReset` | Tap-to-toggle timer with reset button |

### Weather & Calendar

| Component | Key Props | Description |
|---|---|---|
| `<WeatherIcon>` | `size` (48), `color`, `strokeWidth` (2) | Live weather condition icon (`$wi(icon)$`) |
| `<WeatherForecast>` | `mode` (`daily`/`hourly`), `limit` (5), `cols`, `gap` (6), `renderItem` | Forecast repeat list |
| `<Agenda>` | `limit` (3), `scroll`, `empty`, `gap` (4), `renderItem` | Calendar events list |
| `<Calendar>` | (see primitives) | Month calendar grid |

### Media & Audio

| Component | Key Props | Description |
|---|---|---|
| `<MediaPlayer>` | `showProgress`, `showControls`, `accent` | Full media control bar with cover art |
| `<AlbumArtwork>` | `size` (64), `radius` (12), `blur`, `fallbackColor` | Album cover image with optional blur |
| `<AudioVisualizer>` | `kind` (`bars`/`mirror`/`wave`/`radial`), `bars` (20), `gap` (3), `radius` (3) | Real-time audio FFT visualizer |

### Gauges & Progress

| Component | Key Props | Description |
|---|---|---|
| `<BatteryGauge>` | `size` (80), `showLabel`, `showTicks`, `needleColor` | Battery level gauge dial |
| `<ActivityRing>` | `values` (array), `colors` (array), `maxValues`, `ringGap` (4), `thickness` (8), `size` (80) | Concentric activity rings (≤5) |
| `<ProgressBar>` | `value`, `fill`, `track`, `thickness` (6) | Horizontal linear progress |
| `<CircularProgress>` | `value`, `size` (64), `thickness` (6), `fill`, `track` | Ring progress with centered children |

### Data Display

| Component | Key Props | Description |
|---|---|---|
| `<Chart>` | (see primitives — 9 kinds) | Any-API charts |
| `<Heatmap>` | (see primitives) | 7×N habit heatmap |
| `<DynamicList>` | `from`, `filter`, `sortBy`, `sortDir`, `cols`, `scroll`, `empty`, `limit` (6), `gap` (6) | Filterable/sortable/grid repeat list |
| `<Carousel>` | `interval` (4000), `transition`, `showIndicators`, `indicatorColor` | Auto-cycling pager with dot indicators |
| `<Pager>` / `<Page>` | (see primitives) | Manual or auto pager |

### Effects & Layout

| Component | Key Props | Description |
|---|---|---|
| `<GlassPanel>` | `blur` (14), `tint`, `borderColor`, `radius` (20), `texture` | Frosted glass card with blur-behind |
| `<ShaderLayer>` | `kind`, `colors`, `speed`, `intensity`, `scale` | Full-bleed GPU shader background (12 kinds) |
| `<ParticleLayer>` / `<Particles>` | `emitter`, `count` (48), `speed`, `gx`, `gy`, `spread`, `sizeMin`, `sizeMax`, `shape`, `colors`, `turb`, `gyro`, `touch`, `audio`, `bounce`, `fade`, `seed`, `blend` | Native particle system (9 emitters) |
| `<SceneController>` | `mode`, `color`, `duration`, `fps`, `batteryMode`, `vars`, `flows` | Scene config + scene vars + flows in one component |

### ParticleLayer / Particles detail

```jsx
<ParticleLayer
  emitter="stars"           // rain|snow|stars|embers|bubbles|confetti|fireflies|flow_field|custom
  count={48}                // 4–120 (40 in eco mode)
  shape="star"              // circle|line|star|square|ring
  colors={['#FFFFFF', '#FDE68A']}
  gyro={true}               // tilt reactive
  touch="repel"             // none|attract|repel|burst
  audio={false}             // audio reactive
  bounce={false}            // bounce vs wrap at edges
  fade={true}               // edge alpha fade
  seed={2024}               // deterministic seed
  blend="normal"            // any of 16 blend modes
/>
```

### SceneController detail

```jsx
<SceneController
  mode="ripple"
  color="#B8501A"
  duration={600}
  fps={30}
  batteryMode="auto"
  vars={{ mode: 'idle', count: { default: 0, type: 'number' } }}
  flows={[{ id: 'f1', on: '$bi(charging)$', do: 'set_scene_var:mode:charging' }]}
>
  <div>Scene content</div>
</SceneController>
```

## Shorthand props

Any element accepts these, and they become the `data-*` attribute on the right:

**Core:** `touch` / `onTap`, `haptic`, `blurBehind`, `texture`, `textureAlpha`, `rot`, `vis` / `visible`, `when`, `anim`, `fit`, `arc`, `arcStart`, `blend`, `clip`, `name`, `colorExpr` (`data-color`), `bgExpr` (`data-bg`), `bgEnd`, `bgMid`, `opacityExpr` (`data-opacity`), `xExpr` (`data-x`), `yExpr` (`data-y)`, `maxLines`, `strokeColor`, `strokeW`, `komponent`.

**Graphics & Typography (Wave 2):** `glow` (`data-glow`), `glowColor` (`data-glow-color`), `borderGradient` (`data-border-gradient`), `innerRatio` (`data-inner-ratio`), `exp` (`data-exp`), `boolOp` (`data-boolean-op`), `boolPaths` (`data-boolean-paths`), `trimStart` (`data-trim-start`), `trimEnd` (`data-trim-end`), `hue` (`data-hue`), `colorMatrix` (`data-color-matrix`), `fontAxes` (`data-font-axes`), `wordSpacing` (`data-word-spacing`), `textImage` (`data-text-image`), `textPath` (`data-text-path`), `textPathOffset` (`data-text-path-offset`), `minSize` (`data-min-size`), `maxSize` (`data-max-size`).

**Responsive Layout (Wave 3):** `wrap` (`data-wrap`), `crossGap` (`data-cross-gap`), `cols` (`data-cols`), `autoFit` (`data-auto-fit`), `minW` (`data-min-w`), `maxW` (`data-max-w`), `minH` (`data-min-h`), `maxH` (`data-max-h`), `aspect` (`data-aspect`).

`className` becomes `class`, `style={{ fontSize: 18 }}` becomes `font-size:18px` (unitless properties such as `opacity`, `fontWeight`, `lineHeight` stay unitless), and camelCase SVG attributes (`strokeWidth`, `stopColor`, …) are written in their SVG spelling.

## Utility classes

An offline, Tailwind-compatible subset is compiled in. Only the classes you use are emitted. It also works on plain HTML imports.

- **Layout:** `flex`, `grid`, `grid-cols-*`, `col-span-*`, `flex-col`, `items-*`, `justify-*`, `self-*`, `flex-1`, `shrink-0`, `relative`, `absolute`, `inset-0`, `overflow-hidden`, `z-*`
- **Spacing & size:** `p-*`, `px-*`, `m-*`, `gap-*`, `w-*`, `h-*`, `size-*`, `min-/max-w-*`, `top-/left-*`. Numbers are 4 px steps (`p-4` = 16px); `full`, `1/2`, `1/3`, `px`, `auto` work.
- **Type:** `text-xs…`, `font-light…font-extrabold`, `font-sans/serif/mono`, `tracking-*`, `leading-*`, `uppercase`, `truncate`, `tabular-nums`
- **Colour:** `bg-*`, `text-*`, `border-*` with the Tailwind slate/stone/zinc/amber/orange/red/rose/emerald/green/teal/sky/blue/indigo/violet scales and Alloy tokens (`alloy-canvas`, `alloy-surface`, `alloy-subtle`, `alloy-line`, `alloy-ink`, `alloy-muted`, `alloy-copper`, `alloy-amber`). Add `/NN` for opacity (`bg-alloy-ink/40`).
- **Shape & effects:** `rounded-*`, `border`, `border-t`, `shadow-*`, `opacity-*`, `line-clamp-*`
- **Arbitrary values:** `p-[14px]`, `bg-[#FCF9F2]`, `text-[28px]`, `rounded-[26px]`, `bg-[linear-gradient(180deg,#fff,#eee)]` (use `_` for spaces).

Classes outside this subset produce no CSS. Use `style={{…}}` or the CSS tab for anything outside this subset.

## What's not allowed

The compiler rejects these with a hint about the Alloy alternative:

| Don't | Use instead |
|---|---|
| React hooks (`useState`, `useEffect`, `useRef`, …) | `<Global>` for user settings, formulas for live values |
| Event handlers (`onClick`, `onChange`, …) | `touch="…"` actions |
| `fetch()`, `setInterval()`, `window`, `document` | `<Api>` + formulas; launcher-driven motion (`live`, `<Timer>`, `<Pager>`) |

Limits: at most **600 nodes** and **28 levels** deep in the JSX tree, then the normal `vwgt-2` budgets from section 1 of the [format spec](HTML-COMPONENT-FORMAT.md) apply.

## HTML and imports

Studio edits JSX only. HTML presets, `.vwgt` imports, `#w=` links and AI output are converted to equivalent JSX on open (`src/engine/html-to-jsx.ts`): `{{ … }}` becomes `{expr("…")}` and attributes that aren't valid JSX are spread in. The CLI still renders `.html` files directly, and renders `.jsx`/`.tsx` files too:

```sh
npm run build
node scripts/alloy-render.mjs my-widget.jsx --size 4x2 -o my-widget.png
```
