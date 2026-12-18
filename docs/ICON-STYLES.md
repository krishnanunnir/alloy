# Icon styles (`vstyle-1`)

An icon style is data: a short list of layers that Alloy's engine draws around each app's glyph. The same JSON draws on the web (`src/engine/icon-style.ts`, SVG) and on Android (`render/StyleIconPainter.kt`, Canvas). Designs live in the anvil repo; Alloy only knows this format. No code runs from a style.

A style travels inside a look, as `icons.style` (see [LOOK-LINKS.md](LOOK-LINKS.md)). A v1 theme keeps it as the string field `iconStyle` (the style's JSON), which older apps ignore.

## Inputs

Each icon is drawn on a 108 × 108 canvas from:

- `accent`: the app's colour (`#rrggbb`), the same one the built-in finishes get.
- `radius`: the set's corner radius, 0–50.
- `weight`: the set's line weight, 0.5–4 (`iconsWeight / 10`).
- the glyph (`VectorGlyph` from `app/src/main/assets/icons/glyphs.json`).

## Top level

```json
{ "v": 1, "name": "Neon", "colors": [["tube", ["hsl", "accent", 0, [1, 0, 0.8, 1], 0.58]]], "layers": [ ... ] }
```

| Key | Rule |
|---|---|
| `v` | `1` |
| `name` | 1–32 characters, no control characters |
| `colors` | optional; up to 32 `[name, colour]` pairs, evaluated in order. A name is `[a-z][a-zA-Z0-9]{0,15}`, not `accent`, and not used twice. |
| `layers` | 1–48 layers in all, groups' children included; groups nest at most 3 deep |

Unknown keys anywhere are an error. The JSON of a style is at most 12,000 characters (compact, as `JSON.stringify` writes it) and nests at most 10 deep, counting the style object as 1, so a look carrying it stays within the look reader's depth of 12.

A number whose range is not given below is −200..300.

## Colours

A colour is a string or an expression array, nested at most 6 deep.

| Form | Result |
|---|---|
| `"#rrggbb"` | that colour (hex digits in either case; evaluated colours are lowercase) |
| `"accent"` | the app's colour |
| `"name"` | an earlier entry of `colors` |
| `["tint", c, a]` | a in −1..1. Each channel `round(ch × (1 − abs(a)) + 255 × max(0, a))`: toward white above 0, toward black below |
| `["mix", c1, c2, t]` | t in 0..1. Each channel `round(ch1 + (ch2 − ch1) × t)` |
| `["hsl", c, dh, s, l]` | c in HSL (as `hslOf` in anvil's `b.ts`), hue + dh (−360..360), then saturation and lightness from `s` and `l`. Each is a number 0..1 (set it), or `[mul, add, lo, hi]` (`clamp(v × mul + add, lo, hi)`, with `lo` ≤ `hi`, both 0..1). Back to RGB as `hsl()` in `b.ts`, channels rounded |
| `["luma", c, t, above, below]` | `above` when c's luma > t, else `below`. Luma = `(0.299 r + 0.587 g + 0.114 b) / 255` |
| `["hueNear", c, centre, tolerance, yes, no]` | `yes` when the shortest HSL hue distance between `c` (grey has hue 0) and `centre` (0..360) is strictly below `tolerance` (0..180), else `no` |
| `["darken", c, max, toward, step]` | step in 0..1: mix c toward `toward` by `step` while its luma > `max`, at most 40 times |

`round` is JavaScript `Math.round` (halves up). Colours are opaque; opacity comes from layers and gradient stops.

## Paint

A paint is a colour, a gradient object, or (on shapes only) a repeating pattern:

```json
{ "linear": [x1, y1, x2, y2], "stops": [[0, "#ffffff", 0.9], [1, "accent"]], "units": "box" }
{ "radial": [cx, cy, r], "stops": [...], "units": "user" }
{ "pattern": ["dot", 2.835, 0.8505, 45, 16.2, 16.2, "#5a1a00", 1] }
```

- `linear` and `radial` numbers are −200..300; `r` is above 0.
- `stops`: 2–8 of `[offset 0..1, colour, opacity 0..1 (default 1)]`, offsets not decreasing.
- `units`: `box` (default) maps 0..1 to the shape's bounding box, like SVG's `objectBoundingBox`; `user` uses canvas units. A glyph layer only takes `user` gradients. A `radial` in `box` units on a non-square box is an ellipse, as in SVG.
- Spread is pad (clamp).
- `pattern`: `[kind, pitch, extent, angle, x, y, colour, opacity]` on a shape's `fill` or `stroke` only. Square SVG `userSpaceOnUse` tile transformed by `translate(x y) rotate(angle)` with `x`, `y` in −200..300, `angle` in −360..360, `pitch` in 0.75..48, `opacity` in 0..1. `"dot"` draws a centred circle of radius `(0, pitch / 2]`; `"bar"` draws a full-height left stripe of width `(0, pitch]`. To pattern a glyph, fill a rectangle with a pattern and apply a `mask`.

## Layers

Every layer has exactly one kind key, plus any of these:

| Key | Rule |
|---|---|
| `opacity` | 0..1, applied last |
| `dx`, `dy` | offset, −54..54 |
| `blur` | Gaussian standard deviation in canvas units, 0..20. Not with `shadow` or `filter` |
| `shadow` | `{"dx", "dy", "blur", "color", "opacity"}`: a drop shadow under the layer (SVG `feDropShadow`). `color` (a colour, not a gradient) is required; `dx`, `dy` −54..54 and `blur` 0..20 default to 0, `opacity` 0..1 to 1. Not with `blur` or `filter` |
| `filter` | 1–12 ordered filter tuples (see [Filters](#filters) below). Not with `blur`, `shadow` or `erase` |
| `space` | only with `filter`: `"sRGB"` (default) or `"linearRGB"`, mapping to SVG `color-interpolation-filters` |
| `region` | only with `filter`, `blur` or `shadow`: `"canvas"` (`[0, 0, 108, 108]`, the default for `filter`) or `["box", x, y, w, h]` (`x`, `y` in −0.5..0; `w`, `h` in 1..2; fractions of the layer's transformed geometric bounding box before strokes, clips, masks and effects). Clamped to `[−64, 172]²`. Legacy `blur` and `shadow` without `region` keep their `[−64, −64, 236, 236]` default |
| `clip` | a shape (`rect`, `circle`, `ellipse` or `path`, with its geometry keys only) in canvas units: draw only inside it. The offset does not move it |
| `mask` | one ordinary non-erase layer (including a group) on a non-erase layer. Rendered independently in parent coordinates and multiplied as an alpha mask (`mask-type: alpha`, `userSpaceOnUse`). No `mask` inside a `mask`; no `erase` at the mask root. Descendants count toward every style cap |
| `erase` | `true`: only on a shape or `glyph` layer inside a group, and not with `blur`, `shadow`, `filter`, `clip` or `mask`. The layer cuts its shape out of everything else in that group, wherever it sits in the list; its own `opacity` makes the cut partial |
| `turn` | only on a `group`: rotation in degrees (−360..360, default 0) about `(54, 54)`, wrapping the complete layer |

Order of effects inside `turn`: content (with group cuts) → `dx`/`dy` → one of `filter`, `blur` or `shadow` → `clip` → `mask` → `opacity`. Nest groups for multiple filter passes.

### Filters

Each entry of `filter` is a tuple whose input index `i` or `j` is `"S"` (`SourceGraphic`), `"A"` (black `SourceAlpha`), or an integer index `< current step`. The last step's output is the filter's result; every earlier step must be reachable from it. Primitives run in user units over the layer's `region` (transparent outside).

| Tuple | SVG equivalent and bounds |
|---|---|
| `["noise", kind, fx, fy, octaves, seed]` | `feTurbulence` (`"turbulence"` or `"fractalNoise"`), no stitch, `fx`/`fy` 0..2, integer `octaves` 1..4, integer `seed` 0..65535 |
| `["matrix", i, m0..m19]` | `feColorMatrix` type `matrix` (20 inline numbers, rows RGBA + bias, straight channels, coefficients −32..32, clamp then premultiply) |
| `["blur", i, sigma]` | `feGaussianBlur` isotropic `sigma` 0..8, transparent edges |
| `["light", i, height, azimuth, elevation, colour, gain]` | `feDiffuseLighting` on alpha with `feDistantLight`: `height` (`surfaceScale`) 0..8, `azimuth` −360..360, `elevation` 0..90, `gain` (`diffuseConstant`) 0..2 |
| `["warp", i, j, scale, xChannel, yChannel]` | `feDisplacementMap` (`in=i`, `in2=j`, `scale` −12..12, selectors `"R"`, `"G"`, `"B"` or `"A"`) |
| `["offset", i, dx, dy]` | `feOffset`, `dx`/`dy` −54..54 |
| `["flood", colour, opacity]` | `feFlood`, `opacity` 0..1 |
| `["comp", i, j, op]` | `feComposite` (`"over"`, `"in"`, `"out"`) or `feBlend` (`"multiply"`, `i` as source) |
| `["math", i, j, k1, k2, k3, k4]` | `feComposite` `arithmetic` on premultiplied channels, `k1..k4` −8..8, clamp alpha then RGB to alpha |

### Shapes

| Kind | Geometry |
|---|---|
| `"rect": [x, y, w, h]` | `w`, `h` ≥ 0. `rx`: a number 0..300, or `[mul, add]` for `max(0, radius × mul + add)`; capped at half the shorter side |
| `"circle": [cx, cy, r]` | `r` ≥ 0 |
| `"ellipse": [cx, cy, rx, ry]` | `rx`, `ry` ≥ 0. `rotate`: degrees about its centre, −360..360 |
| `"path": "M…"` | SVG path data in canvas units, at most 600 characters, same characters as glyph paths |

Coordinates are −200..300. A shape takes `fill` (paint) and/or `stroke` (paint), at least one, with `width` (0..30, default 1), `dash` (1–4 numbers in 0.25..300, at most 4,096 dash segments along the path's conservative length) and `cap` (`butt` default, `round`); `width`, `dash` and `cap` need `stroke`.

### `glyph`

```json
{ "glyph": { "scale": 2.85, "width": [1.4, 0, 0], "color": "#ffffff" } }
```

The app's glyph, centred: `translate(54 − 12 × scale, 54 − 12 × scale) scale(scale)` on the 24-unit grid, then the glyph's own `scale(24 / size)`, as in `vectorMark`.

| Key | Rule |
|---|---|
| `scale` | 1..4, required |
| `color` | paint for the body (a `user` gradient or a colour), required |
| `detail` | paint for detail shapes (default: `color`). With `split: true`, every shape after the first is a detail shape (glyphs carry no detail role) |
| `parts` | `all` (default, the original shapes), `outer` or `inner`: the pieces from the part analysis below |
| `mode` | `stroke` (default), `blob` or `outline`. `blob` and `outline` refuse `detail`, `split` and gradient paints; `blob`'s `all` is every piece |
| `width` | `[mul, add, extra]`. In `stroke` mode it is `vectorMark`'s weight argument: `weight × mul + add + extra / k`, where `k = stroke-width × 12 / size` of the glyph's first stroked shape (0.75 when none). In `blob` and `outline` modes it is the outline width on the 24 grid: `weight × mul + add` (`mul` and `add` each 0..8, `extra` must be 0). Default `[1, 0, 0]` |
| `round` | `true`: round caps and joins unless a shape sets its own |

`stroke` draws each shape as `vectorMark` does: stroked when it has a stroke, filled when it has a fill, with `stroke-width × weightArg / 2`. `blob` draws every closed piece filled and stroked, and every open piece stroked only, all at the outline width, with round caps and joins (anvil `b.ts` `blob`). `outline` forces both fill and stroke on every selected shape (including open paths) at the outline width, preserving normal caps/joins unless `round` is set. `blob` and `outline` take colours, not gradients.

**Part analysis** (anvil `b.ts` `analyse`, ported exactly): split each path into subpaths, take each piece's box from its points and control points (ignoring per-shape transforms), and call a piece closed when it ends in `Z` or ends within `size × 0.035` of its start. A piece is inner when a closed piece whose box is at least 1.3 × its area holds its box (tolerance `size × 0.035`). When no piece is held, a piece is inner when it keeps more than `size × 0.1` from every side of the whole glyph's box; when that marks every piece inner, none is.

### `pixel`

```json
{ "pixel": { "width": [1.15, 0], "min": 1.9, "base": "accent", "edge": "dark", "hi": "hi", "shade": "shade", "spark": "spark", "mark": "#ffffff", "markShade": "ms", "outline": "dark" } }
```

A 36 × 36 grid of 3-unit cells, ported exactly from anvil `a.ts` `pixel`: a stepped rounded tile (corner `round(radius / 6)` cells) with an `edge` rim, `hi` cells on its top-left inner edge, `shade` cells on its bottom-right inner edge, `spark` and `hi` sparkles, then the glyph at scale 2.6 with stroke weight `max(weight × mul + add, min)`. Every key is required; `min` is 0..4. Sparkles replace only `base` cells. A glyph cell is on when its centre lies on the glyph (within half the stroke width of a stroked outline, or inside a filled shape; curves in 16 steps, arcs in π/16 steps). On cells are `mark`, or `markShade` when the cell down and to the right is off; cells next to the mark (8 neighbours) are `outline`. Drawn without anti-aliasing.

### `group`

```json
{ "group": [ ...layers ] }
```

Draws its 1 or more layers together, so one blur, shadow, clip or opacity covers all of them, and its `erase` layers cut through the rest.

## Limits, rendering and failures

Both readers enforce the same whole-style caps across the entire tree (masks included) before drawing or allocating:

- **Structure:** ≤ 12,000 compact JSON chars, depth ≤ 10 (12 inside a look), ≤ 32 colours (colour depth ≤ 6), ≤ 48 layers, group depth ≤ 3, path length ≤ 600, dash segments ≤ 4,096 per path.
- **Aggregate effects:** ≤ 4 `filter` graphs, ≤ 20 filter steps total (≤ 12 per graph), ≤ 8 noise octaves, ≤ 2 `light` steps, ≤ 2 `warp` steps, ≤ 3 `pattern` paints, ≤ 3 `mask` layers, ≤ 6 blur/shadow operations (including graph `blur` steps).
- **Cost & live memory:** each filter step, pattern, mask and legacy blur/shadow costs 1 unit plus 1 per noise octave, 2 per light and 3 per blur/shadow; expanded regions (`box` or legacy blur/shadow) multiply their pass by 5; total cost ≤ 128. Every graph's last-use schedule must need ≤ 6 simultaneous RGBA float buffers (with `A` counted as a view) and ≤ 32 MiB total scratch at the 216 px working size.
- **Working size:** rasterised styles draw at `N = min(target, 216)` px square and resize once above 216 px, keeping noise density and memory bounded across sizes.

A style that breaks any rule is refused whole: the look that carries it does not open. An icon whose glyph can't be drawn falls back the same way built-in finishes do (no icon for that app).
