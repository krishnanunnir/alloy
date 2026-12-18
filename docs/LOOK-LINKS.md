# Look links

A **look** is a set of pieces (a wallpaper, widgets, an icon style) plus a palette. A look link hands one to the Alloy
app from anywhere: a web page, a QR code, a message. This page is the contract: any producer that follows it gets a
link the app opens, and the app keeps opening every link that followed an earlier version.

Code: `src/engine/theme.ts` (`themeLink`, `lookFileLink`, `parseLookLink`, `readLook`) and
`app/src/main/java/dev/vulcanlauncher/alloy/model/AlloyLook.kt` (`LookCodec`). Both decode
[`look-link-fixture.json`](look-link-fixture.json) to the same look in their tests.

## The link

```
https://alloy.vulcanlauncher.dev/open[?parts=wallpaper,widgets,icons]#theme=<payload>
alloy://import[?parts=...]#theme=<payload>
```

- `<payload>` is the look as UTF-8 JSON, base64url without padding.
- `parts` (optional) preselects some parts in the app; the user can still change the choice. Unknown names are
  ignored; missing, empty, or all three means all of them. It sits in the query, outside the JSON, so older apps
  still open the link.
- The whole link is at most **24,576 characters**. QR codes hold about 2,300, so a look with edited widgets may only
  travel as a link.

## The look-file link

```
https://alloy.vulcanlauncher.dev/open[?parts=...]#look=<url>
alloy://import[?parts=...]#look=<url>
```

- `<url>` is an https URL to a UTF-8 JSON file holding a v1 or v2 look as plain JSON (not base64), at most
  **18,432 bytes** (the same cap as a `#theme=` payload). It may be percent-encoded once (`https%3A%2F%2F...`).
- The URL follows the picture rules below: https, at most 2,048 characters, no credentials, not `localhost`,
  `.local`, `.internal` or a literal private IP.
- `parts` works as for `#theme=`.
- It exists so a QR code stays short however big the look is.

**Producers:** a QR code should carry a `#look=` link; `lookFileLink(url, parts?)` builds one. Use `#theme=` when the
look must open without a network, or fits comfortably in a QR code.

Single pieces have their own links, unchanged: `#p=<preset id>` for a built-in widget or wallpaper and `#w=<payload>`
for an edited one.

## Versions and compatibility

- `v: 1` is the original theme (one of three still scenes, one of three theme clocks, the music player, icons).
- `v: 2` is the look below.
- **Producers emit v1 whenever v1 can hold the look**, and v2 only when it needs a built-in or edited piece, leaves
  out the wallpaper or icons, puts the player before the clock, or gives the clock and player different opacities.
  `themeLink` does this for you.
- Every v1 link converts to v2 without losing anything visible. The settings of a hidden v1 clock or player are not
  part of the look and are dropped.
- Readers reject unknown fields at every level, so a new field means a new `v`. The one exception is the optional `icons.style`: apps released before it refuse a v2 look that carries one
  (v1's `iconStyle` they ignore).
- Apps released before v2 can't read a v2 link. They show "Couldn't read that theme link" and change nothing.

## v2 payload

```json
{
  "v": 2,
  "name": "Groove",
  "palette": "Candy Shop",
  "wallpaper": { "preset": "pop_groove_wallpaper" },
  "widgets": [
    { "preset": "pop_groove_clock" },
    { "clock": 0, "hours": 0, "weather": 0, "opacity": 92 },
    { "player": 0, "opacity": 92, "palette": "Iris" },
    { "w": "H4sIAAAAAAAA..." }
  ],
  "icons": { "finish": "sticker", "radius": 30, "weight": 20, "variation": 100,
             "palette": "Candy Shop", "appColors": false, "overrides": {} }
}
```

| Field | Rule |
|---|---|
| `v` | `2` |
| `name` | 1–48 characters, no control characters; trimmed |
| `palette` | One of the icon palettes in `src/engine/icon-palettes.ts` (`Dusk`, `Candy Shop`, …). Pieces without their own `palette` follow it. |
| `wallpaper` | Optional. A still scene `{ scene, seed, horizon, palette? }`, a built-in live wallpaper `{ preset }`, an edited live wallpaper `{ w }` or a picture `{ image, sha256 }` |
| `widgets` | Required list, at most **12** entries, in order. At most one `clock` and one `player`. |
| `icons` | Optional icon style |

Wallpaper:

| Field | Rule |
|---|---|
| `scene` | 0 Stillwater, 1 Petal press, 2 Silk dunes |
| `seed` | integer 0–999999 |
| `horizon` | integer 38–66 |
| `palette` | optional palette |
| `preset` | built-in preset id, `[a-z0-9_]{1,64}`, of a wallpaper |
| `w` | an edited live wallpaper: the payload of a `#w=` link (as for widgets). The app decodes it with the `#w=` caps and uses it as a wallpaper. |
| `image` | a picture: an https URL of at most 2,048 characters, no credentials, not `localhost`, `.local`, `.internal` or a literal private IP |
| `sha256` | required with `image`: the picture's SHA-256 as 64 lowercase hex digits |

Each shape takes only its own keys: `{ preset }`, `{ w }`, `{ image, sha256 }` or the still's four.

Widgets, one of:

| Entry | Fields |
|---|---|
| Built-in widget | `preset` (id as above), optional `size` hint `NxM` with N, M in 1–8 (the app may ignore it) |
| Theme clock | `clock` 0–2 (Almanac, Day card, Bold), `hours` 0–1, `weather` 0–1, `opacity` 50–100, optional `palette` |
| Music player | `player` 0–1, `opacity` 50–100, optional `palette` |
| Edited widget | `w`: the payload of a `#w=` link (gzipped vwgt JSON, base64url, at least 8 characters). The app decodes it with the same caps as a `#w=` link. |

Icons:

| Field | Rule |
|---|---|
| `finish` | `porcelain`, `pals`, `glaze`, `ink`, `sticker`, `solid` or `press` |
| `radius` | integer 0–50 |
| `weight` | integer 10–30 |
| `variation` | integer 0–100 |
| `palette` | optional palette |
| `appColors` | boolean: each app's own brand color instead of the palette |
| `overrides` | optional, at most **64** entries keyed by app id `[a-zA-Z0-9_-]{1,128}`, each with optional `palette`, `finish`, `radius` 0–50, `weight` 10–30, `color` `#rrggbb` |
| `style` | optional icon style (`vstyle-1`, [ICON-STYLES.md](ICON-STYLES.md)), drawn instead of `finish` for every icon without its own `finish` override. A style that breaks any of its rules makes the whole look invalid. |

A v1 theme carries the same style as the optional string field `iconStyle` (the style's JSON). Apps that predate
styles ignore it and draw `finish`, so a look with a style still travels as v1 when v1 can hold the rest.

The look JSON nests at most **12** deep.

## What the app does with a look

The app lists the parts the look carries and the user picks which to add:

- **Wallpaper**: a still becomes the current set's wallpaper, as with v1. A built-in or edited live wallpaper is added
  to the user's wallpapers and opens Android's live wallpaper picker. A picture is downloaded, checked and set as the
  Home wallpaper (not the lock screen); a copy becomes the backdrop for transparent widgets.
- **Widgets**: the theme clock and player go into the current set; built-in and edited widgets are added to the
  user's widgets, the same as opening their own links.
- **Icons**: as with v1.

A built-in id this app doesn't have, or an edited widget or wallpaper it can't decode, is skipped and the user is told;
the rest of the look still opens.

## Network

The app is offline unless a person asks for something online. For looks:

- It fetches a look file only when the person opens or scans a `#look=` link, and a picture only when the person sets
  up a look whose wallpaper is a picture. Never in the background.
- Both go through the app's guarded fetch: HTTPS only, hosts that resolve to private addresses are refused, no
  redirects, timeouts.
- Caps: a look file is at most 18,432 bytes; a picture at most 8 MiB, its SHA-256 must match `sha256`, and it must
  decode as an image (drawn at most 4,096 px a side).
- With **Offline-only** on, both are refused and the app says to turn Offline-only off in Settings.

The built-in looks ship in `app/src/main/assets/gallery/looks.json` as `[{ "id", "look" }]` with v2 payloads, and each
preset's `does` (clock, date, weather, music, calendar, battery, steps, tasks, web, tools) and `look` id in
`meta.json`. Both are written by `scripts/build-app-gallery.mjs` from `src/engine/looks.ts` and
`src/engine/jsx-presets.ts`.
