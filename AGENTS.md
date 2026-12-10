# AGENTS.md

Alloy (`dev.vulcanlauncher.alloy`) — open-source HTML/CSS Studio & native Android Skia widget/wallpaper engine.

## Build & Test

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```

## Architecture & Rules

- **Pure-JVM Core:** `model/` (`WidgetDocument`, `WidgetCodec`, `VulcanCardImporter`, `SvgPathParser`) and `formula/` (`FormulaData`, `FormulaEngine`, `FormulaAnalyzer`) stay pure JVM so every formula, codec, and security cap is unit-tested on JVM without Robolectric.
- **Single Canvas Renderer:** `render/CanvasRenderer.kt` renders both the Compose Editor live preview and the `AppWidgetProvider` bitmaps — keep WYSIWYG parity 1:1.
- **Binder 1 MB Safety:** Large/hi-DPI widget bitmaps go through `host/WidgetImageProvider.kt` (`ContentProvider` PNG URI) rather than overflowing `RemoteViews.setImageViewBitmap`.
- **Privacy-First Network:** Never make background network calls unless `offlineOnly == false` AND an active widget explicitly declares a `WEATHER` or `NETWORK_URLS` dependency via `FormulaAnalyzer`. All HTTP fetches must use HTTPS and pass the SSRF guard (no private/loopback IPs). Zero ads, analytics, or crash-reporting libraries.
- **Device Safety:** Run automated tests/installs on a disposable emulator; never touch a connected personal phone unless explicitly requested.
