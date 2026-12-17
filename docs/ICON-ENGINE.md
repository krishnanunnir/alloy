# Alloy vector icons

The framework-free engine emits SVG strings. It requires no network, React or Android runtime. The website and Android app share the converted Lawnicons library in `app/src/main/assets/icons`. The upstream SVG checkout and exported packs stay outside the app.

## Color defaults

New sets start in **App defaults**. Choose **Palette** to coordinate icons with the set. This mode uses hand-picked accents for familiar apps and a deterministic Sorbet color for every other glyph. Both editors use the same glyph ID, so the result survives sorting, searches and sharing.

A custom color takes precedence over an individual palette, then app defaults, the pack palette and finally the shared palette. Reset an individual icon to inherit the pack again. When updating the library, keep the eight entries in `src/themes/preview-glyphs.json` in sync for immediate rendering before the full pack loads. The preview test checks these against the bundled library.

## Build an Android icon pack for testing

Export the icons from Android or unzip the web pack to get `theme.json`. Install the project dependencies with `npm install`. Use Node 22.18+, JDK 21, Android platform 36 and Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory. Run `./gradlew assembleDebug` once to create a local debug signing key.

```sh
node scripts/build-icon-pack.mjs .local/theme.json .local/pack.apk
```

Install the generated APK on the test emulator. In Vulcan, open Settings → Look & feel → Icon pack and choose the Alloy entry named for the set. The pack contains static 192 px icons, an app filter, and Lawnicons attribution. Apps without matches keep their original icons. Each change requires another build and install. Use a fresh output path. Packs with the same normalized theme name update the same package. If the launcher caches old images, switch to System icons and back.

## Rebuild the local library

Use Python 3 and an extracted [Lawnicons source tree](https://github.com/LawnchairLauncher/lawnicons/tree/079ad1b95e7127a0ef6c0e23731d85d336f7a856). Run from the Alloy root. The export command uses Node 22.18+ and creates a new directory to avoid overwriting an existing pack.

```sh
python3 scripts/import-lawnicons.py /path/to/lawnicons .local/icons/lawn/pack
node scripts/export-icons.mjs .local/icons/lawn/pack .local/icons/my-pack glaze '#654bc1' 2 30
```

Arguments after the output directory are finish, accent, weight, radius and optional space-separated glyph IDs. Use a hex accent or a quoted palette name such as `"Candy Shop"` or `"Monsoon"`. Palette names are case-insensitive. Each glyph ID maps to a stable swatch, including in partial exports. Omit the IDs for the full library. Finishes are ink, solid, press, glaze, porcelain, pals and sticker. Weight 2 preserves source stroke widths before styling. Radius affects backing tiles. Sticker follows the artwork silhouette. Pals defaults to a frog unless the glyph supplies a pal.

Keep the upstream license, attribution and any supplied notices with redistributed assets. The importer copies these into the output alongside glyphs.json and mappings.json. The latter keeps ordered alternatives, day-specific calendar prefixes and malformed components separately.

## Use from TypeScript

```ts
import { renderIcon, lookupIcons, defaultIconTheme, type IconMappings, type VectorGlyph } from './src/engine/icons.ts';

function themedIcon(index: IconMappings, library: Record<string, VectorGlyph>, pkg: string, activity: string) {
  const [id] = lookupIcons(index, pkg, activity, new Date().getDate());
  return id && library[id] ? renderIcon(library[id], { ...defaultIconTheme, style: 'glaze' }) : undefined;
}
```

Use renderGlyph for an undecorated monochrome SVG or renderIconPack for a lazy sequence of styled SVGs. Each glyph has a square source size and a list of paths, circles, ellipses and rectangles. Import resolves inherited paint, preserves primitive transforms and rejects unsupported elements. The importer targets trusted Lawnicons source trees. It is not a general SVG parser. The renderer recolors monochrome art and does not infer separate semantic parts from path order.

### Color variation

The glyph ID determines the base swatch and a small hue and brightness adjustment. The finish, page and selection order do not affect the accent. The initial switch to the mixed hash changes some previous swatch assignments. Set the theme's optional `variation` from 0 (exact swatches) to 1 (default, full variation). A single hex accent bypasses variation. The CLI accepts percentages via the environment, for example

```sh
ALLOY_ICON_VARIATION=40 node scripts/export-icons.mjs .local/icons/lawn/pack .local/icons/coast-40 glaze Coast 2 30
```
