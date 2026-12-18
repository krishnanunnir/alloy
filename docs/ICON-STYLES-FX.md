# Proposal for texture in vstyle-1 (Historical)

> **Historical proposal — superseded.** Alloy adopted general indexed filter graphs, pattern paints, alpha masks and group rotation in `vstyle-1` instead of fixed bespoke `fx` tuples. See [ICON-STYLES.md](ICON-STYLES.md) for the live specification. The Chrome parity numbers and JVM timings below remain as historical reference for the underlying kernels.

Status — historical design note. The reference art is Anvil's SVG at 11d89d8, including the original Clay and Paper Cut in a.ts. The comparisons below measure primitives, not complete icons.

## Layer extension

Add one optional `fx` array per non-erase layer. Render the layer or group into transparent black, apply its effect, then apply existing blur or shadow, clip and opacity. Use the 108-square user frame, with outside samples transparent. Colours resolve as in [the existing format](ICON-STYLES.md). SVG must set `color-interpolation-filters="sRGB"` explicitly, including where the original art left it implicit. Keep intermediates premultiplied except for matrix inputs and displacement selectors. Use 8-bit premultiplied intermediate noise surfaces and clamped light edges for Chrome parity.

These are closed tuples. All arguments are required, all numbers finite, ranges inclusive, angles in degrees and lengths in user units. The fixed constants below are part of the effect definition. A free-form filter graph would require extra validation, memory scheduling and cache analysis.

| Tuple | Parameters and result |
|---|---|
| `["print", cell, pitch, extent, turn, color, fade]` | cell is `"dot"` or `"bar"`, pitch 0.75–12, extent >0 up to half the pitch for centred dot radius or full pitch for left bar width, turn −360…360 around the origin, color any existing colour. Return the pattern multiplied by input alpha. Fade is null or a v1 linear user gradient whose stop opacities multiply coverage, ignoring RGB. |
| `["fibre", frequency, seed]` | frequency 0–2, seed integer 0–65535. Three octaves of fractal noise. Return straight RGB (.45,.36,.22) with alpha clamp(.62 − .9 × noise alpha) times input alpha. |
| `["carve", distance, turn]` | distance 0–3, turn −180…180. In a frame turned about (54,54), counter-rotate content so the mark stays upright. Displace the input by distance using R/G of two-octave turbulence (.55, seed 7). Remove gaps with OUT. The gap mask is OVER of two black masks with clamped alpha 16R − 11 and 18R − 14.2, from fractal noise (.03,.55, two octaves, seed 11) and (1.4,1.4, one octave, seed 5) respectively. Rotate the result back into canvas space with the frame. |
| `["grain", frequency, seed, height]` | frequency 0–2, seed integer 0–65535, height 0–5. Light the alpha of three-octave fractal noise with white distant light at azimuth 235 and elevation 55, diffuse constant 1. Return black with alpha clamp(.95 − 1.1 × lit red) times input alpha. |
| `["puff", sigma, height, gain]` | sigma 0–5, height 0–5, gain 0–2. Blur input alpha using the existing Gaussian approximation with sigma × pixels per unit. Light it as above at 225 and 52. Composite light IN input alpha, then arithmetic multiply input by that result with k1 = gain, k2 = k3 = k4 = 0. |
| `["paper", frequency, seed]` | frequency 0–2, seed integer 0–65535. Use two octaves of fractal noise. Form opaque grey clamp(.92 + .12 × noise alpha), composite IN input alpha, then blend the input over it in multiply mode. |

For Pop-Art, also allow `"turn"` on a group (−360…360, default 0, about 54,54 before group offset). Place the print layer in the glyph's transformed frame so its local origin coincides with the top left of the 24-grid. For a glyph only, interpret print pitch, extent and fade coordinates in that grid before the glyph scale. Other effects use the full canvas. This avoids exposing general transforms and mask references.

## Sketches

Fragments below show the changed layers. Retain the ordinary shadows, outlines, clips, cuts and colour definitions. Named colours stand for the corresponding recipe colours.

- **Pop-Art** — in a group with turn −7 and dy −2.2, duplicate the main blob immediately above itself. Use `{"glyph":{"mode":"blob","scale":3.15,"width":[0.75,2.5,0],"color":"main"},"fx":["print","dot",0.9,0.27,45,["mix","main","#5a1a00",0.45],{"linear":[-10,-10,34,34],"units":"user","stops":[[0,"#ffffff",0],[0.4,"#ffffff",0],[0.7,"#ffffff",1]]}]}`. Close halftone, with small antialias differences. The original secondary colour switches for hues within 40° of 355°. A luma-only choice can miss this. Exact colour parity would require an additional hue condition.
- **Linocut** — duplicate the paper tile with `"fx":["fibre",0.9,3],"opacity":0.55`. Group three round scale-2.9 glyphs in ink, paper and ink with widths [1,0,5.6], [1,0,4.4], [1,0,1]. Give the group `"fx":["carve",1.3,-32]`. Expect similar texture, with the weakest pixel correspondence of the five. Rotation resampling and thresholded unpremultiplied red amplify small differences.
- **Stitched Leather** — add `"fx":["grain",0.75,4,1.4],"opacity":0.55` to a copy of the hide tile. Duplicate the cream glyph at scale 2.55 and width [1,0,0.5] with `"fx":["print","bar",1.3,0.45,40,"#a08a5e",null],"opacity":0.22`. Use existing dash [2.4,1.7] with round caps. Close at equal raster sizes. Hatch softness varies with pixel density.
- **Clay** — tile `"fx":["puff",4.5,4.5,1.25]`, mark `"fx":["puff",2.2,1.3,1.24]` inside its shadow group. Expect similar relief, with some rim differences from the three-box Gaussian and filter region clipping.
- **Paper Cut** — wrap the finished cut sheet, shadowed base and mark in a group with `"fx":["paper",0.85,3]`. The subtle grain should match closely. Preserve multiply's source-over alpha at antialiased edges.

## Limits and execution

Keep the 12,000-character, depth-10 and 48-layer limits. Count all groups recursively. Allow at most two effects total, no more than eight noise octaves combined and at most two blur passes introduced by puff. Reject unknown keys, malformed tuples and over-budget combinations at parse time. Cap the working surface at 192 × 192 per icon, scaling the result to the requested size. Render larger exports with the same working scale on both platforms for consistent noise. The 216 px fixtures deliberately test the lower-level primitives independently of this proposed cap.

Budget **8 ms per icon** for texture work on a background worker after warming shared textures. Reuse noise, masks and tiles across the whole pack, keyed by effect parameters, frame, resolution and resolved colours where relevant. Keep an 8 MiB LRU for shared surfaces. Recycle intermediates after their last use and limit scratch to eight RGBA float surfaces (4.5 MiB at 192 px) per worker. Use one worker, check cancellation between stages and cache completed icons. If a batch exceeds budget, reduce the working size for the whole batch to 128 and remeasure. Never do this work during a UI draw. These are proposed integration limits. The isolated functions allocate fresh arrays and do not implement a cache or scheduler.

## Chrome parity

Regenerate offline with `CHROME=/path/to/chrome-headless-shell node scripts/build-style-filter-fixtures.mjs`. The checked-in sources and transparent PNGs use Chrome for Testing 153.0.8010.12, software rendering, 108 units at 216 px. Compare each rounded premultiplied channel on the 0–255 scale, including alpha and all border pixels. Mean is total absolute error divided by 186,624 samples. Each test enforces both a maximum and a mean.

| Fixture | Max | Mean | Allowed max / mean |
|---|---:|---:|---:|
| Turbulence | 1 | 0.000445 | 1 / 0.001 |
| Fractal | 1 | 0.000279 | 1 / 0.001 |
| Anisotropic fractal | 1 | 0.000268 | 1 / 0.001 |
| Matrix, diffuse light, displacement, offset, flood, IN, OUT, arithmetic, multiply (each) | 0 | 0 | 1 / 0.001 |
| OVER | 1 | 0.078704 | 1 / 0.08 |
| Turbulence → displacement | 0 | 0 | 1 / 0.001 |
| Fractal → light | 1 | 0.001238 | 1 / 0.002 |
| Dots at Pop-Art's 3.15 scale | 9 | 0.665145 | 10 / 0.7 |
| Bars | 1 | 0.152419 | 1 / 0.16 |

Chrome samples noise one device pixel beyond the pixel centre. Displacement uses nearest sampling with ties toward the lower texel. The combined fixtures quantize the noise surface before use. The leather comparison uses the optional clamped-edge mode. Applying SVG's one-sided Sobel kernels instead on this same quantized noise raises the maximum error to 83 at the border. The JVM plane test separately verifies those default kernels at all four corners, edges and the centre. Dots differ most because the tiny browser circle's antialias coverage is approximated with sampled chords.

## JVM cost at 192 px

Run `ALLOY_FILTER_BENCH=1 ./gradlew --offline testDebugUnitTest --tests '*StyleFilters*' --rerun-tasks` and read the test XML's standard output. This local sample used OpenJDK 21 on Apple M5, ten warm-ups and 25 timed iterations per operation, including fresh buffer allocations. Times vary with competing builds and GC. These are texture costs on a synthetic opaque layer. They exclude glyph rasterization, transforms, final presentation and Android runtime overhead.

| Work per icon | Median ms | p95 ms |
|---|---:|---:|
| Three-octave noise | 2.01 | 3.36 |
| Pop-Art dots only | 0.57 | 0.86 |
| Leather bars only | 0.47 | 0.52 |
| Paper Cut grain and multiply | 2.87 | 8.78 |
| Linocut fibre and carving | 15.63 | 16.30 |
| Carving with precomputed noise and gap mask only | 0.55 | 0.59 |
| Clay, both relief passes including existing blur | 10.54 | 12.12 |
| Leather grain, lighting and hatch | 5.93 | 6.53 |

Linocut and Clay miss the median target without reuse. Cache Linocut's paper tile, gap mask and displacement map and Clay's tile relief once per matching style, colour and radius. The cached carving measurement isolates the remaining displacement and OUT operation. It excludes composing the paper. Paper Cut also misses at p95 in this run. Profile on Android before enabling any effect for a full pack.

A second run with the full suite and concurrent work showed substantial variability. Median / p95 in ms were 8.26 / 13.35 for noise, 2.67 / 4.28 for dots, 1.75 / 2.92 for bars, 4.79 / 6.47 for Paper Cut, 27.89 / 48.59 for Linocut, 1.91 / 6.17 for cached carving, 22.97 / 76.09 for Clay and 18.19 / 43.66 for Leather. Treat 8 ms as a target pending device measurements, especially for Leather.
