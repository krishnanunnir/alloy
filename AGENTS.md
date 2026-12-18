# AGENTS.md

Alloy (`dev.vulcanlauncher.alloy`) — open-source HTML/CSS Studio & native Android Skia widget/wallpaper engine.

## Build & Test

```sh
npm install && npm run build && npm test   # web: type-check, bundle to dist/, Vitest + golden parity
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```

## Architecture & Rules

- **Engine only:** Alloy is the engine (compiler/renderers, Studio, Docs, Android runtime). Don't add catalog, browse, shelf or marketplace pages, or remote catalogs, to the website or the app. Browsing lives on a separate site that talks to Alloy only through import links. Built-in presets are starters/examples.
- **Pure-JVM Core:** `model/` (`WidgetDocument`, `WidgetCodec`, `VulcanCardImporter`, `SvgPathParser`) and `formula/` (`FormulaData`, `FormulaEngine`, `FormulaAnalyzer`) stay pure JVM so every formula, codec, and security cap is unit-tested on JVM without Robolectric.
- **Single Canvas Renderer:** `render/CanvasRenderer.kt` renders both the Compose Editor live preview and the `AppWidgetProvider` bitmaps — keep WYSIWYG parity 1:1.
- **Binder 1 MB Safety:** Large/hi-DPI widget bitmaps go through `host/WidgetImageProvider.kt` (`ContentProvider` PNG URI) rather than overflowing `RemoteViews.setImageViewBitmap`.
- **Privacy-First Network:** Never make background network calls unless `offlineOnly == false` AND an active widget explicitly declares a `WEATHER` or `NETWORK_URLS` dependency via `FormulaAnalyzer`. The only other fetches are looks: a look file only when the person opens or scans a `#look=` link, and a picture wallpaper only when the person sets up a look whose wallpaper is a picture, never in the background. Both go through `httpGetBytesSafe` in `data/NetworkDataStore.kt` (HTTPS, DNS private-IP block, no redirects, timeouts), with caps: look file 18,432 bytes; picture 8 MiB, SHA-256 must match, must decode as a bitmap (sampled to at most 4096 px a side). Both are refused while `offlineOnly` is on, with a plain message to turn Offline-only off in Settings. All HTTP fetches must use HTTPS and pass the SSRF guard (no private/loopback IPs). Zero ads, analytics, or crash-reporting libraries.
- **Web Layout (Vite + TypeScript):** `web/*.html` are thin Vite entry pages that load `web/entry/*.ts(x)`. Code lives in `src/`: `src/engine/` is the framework-free engine (`core.js` compiler/renderer/codecs, `jsx-compiler.ts`, `jsx-presets.ts` built-in widgets, `html-to-jsx.ts`; public API in `index.ts`), shared by the React Studio (`src/studio/`), the vanilla-TS Home page and site nav (`src/site/`), `scripts/alloy-render.mjs` and the tests. Keep React out of `src/engine/`. `npm run build` writes `dist/`, which `wrangler.jsonc` deploys; static files that must ship as-is go in `STATIC_WEB_ASSETS` in `vite.config.ts`.
- **JSX Runs Only at Compile Time:** JSX/TSX executes once in the browser and becomes HTML + utility CSS → `vwgt-2`. Never add a path that ships JS to Android. Authoring rules: `docs/JSX-AUTHORING.md`.
- **CLI Bridge:** `scripts/alloy-render.mjs` drives the built `dist/studio.html` over CDP through the `window.__alloyEngine` / `window.*` globals set in `src/studio/main.tsx`; keep those names when refactoring, and rebuild before using the CLI.
- **Device Safety:** Run automated tests/installs on a disposable emulator; never touch a connected personal phone unless explicitly requested.
