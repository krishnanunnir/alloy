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
| `<Api>` | `id`, `url`, `method` (`GET`), `name`, `body`, `headers` (names only), `lan`, `sample` | `apiSpecs` blueprint; removed from the layout |
| `<Flow>` | `id`, `on`, `if`, `do` | `flows` entry; removed from the layout |
| `<Clock>` | `kind` (`braun`), `live`, `showSec`, `showDate` (true), `tz`, `brand`, `dial`, `tick`, `hand`, `accent`, `hands` (`round`/`square`/`taper`), `handWidth` (1), `hourLen` (52), `minLen` (76), `secLen` (80) — lengths in % of the dial radius | `data-clock` |
| `<Timer>` | `id` (`focus`), `format` | `data-timer`; default text `$st(timer, <id>)$` |
| `<Each>` | `from`, `as` (`item`), `limit` (6), `scroll`, `gap`, `dir` | `data-each` repeater |
| `<Pager>` / `<Page>` | `mode="manual"` or `interval` (4000 ms), `transition` (`fade`/`slide`/`flip`) | `data-pager`; each `<Page>` is one face |
| `<Chart>` | `source` (`weather.hourly_temp`), `kind` (`area`) | `data-chart` |
| `<Heatmap>` | `source` (`habit`), `cols` (12), `rows` (7), `gap` (3), `radius` (3), `empty`, `accent` | `data-heatmap` |
| `<Qr>` | `value`, `fg`, `bg`, `quiet` (2) | `data-qr` |
| `<Shader>` | `kind` (`aurora`), `colors` (array or CSV), `speed`, `intensity`, `scale` | `data-shader` |
| `<Progress>` | `value` (`$bi(level)$`), `kind` (`ring`), `min`, `max`, `start`, `sweep`, `thickness`, `segments`, `gap`, `roundCap`, `fill`, `endFill`, `track`, `dotSeries`, `dotLabels` | `data-progress` |
| `<Icon>` | `name` (`sun`), `strokeWidth` | `data-icon` |
| `<Visualizer>` | `kind` (`bars`), `bars` (20), `gap` (3), `radius` (3) | `data-visualizer` |
| `<Calendar>` | `monday` (true), `header`, `headerFmt`, `accent`, `weekend`, `todayText`; text scales with the box size | `data-calendar` |
| `<Shape>` | `kind` (`round_rect`), `sides`, `start`, `sweep`, `dash`, `gap` | `data-shape` |
| `<Scene>` | `mode` (`ripple`), `color`, `duration` | `data-scene` |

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

## Shorthand props

Any element accepts these, and they become the `data-*` attribute on the right:

`touch`, `haptic`, `blurBehind`, `texture`, `textureAlpha`, `rot`, `vis`, `when`, `anim`, `fit`, `arc`, `arcStart`, `blend`, `clip`, `name`, `colorExpr` (`data-color`), `bgExpr` (`data-bg`), `bgEnd`, `bgMid`, `opacityExpr` (`data-opacity`), `xExpr` (`data-x`), `yExpr` (`data-y`), `maxLines`, `strokeColor`, `strokeW`, `komponent`.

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
