# Vulcan Widgets

An open-source, KWGT-style visual widget maker for Android (`dev.vulcanlauncher.widgets`) that works on **Vulcan Launcher** and any other Android home screen.

## Highlights

- **Visual WYSIWYG Compose Editor:** Live interactive canvas (tap to select, drag with snap guides, 50-step Undo/Redo, light/dark/wallpaper backdrop switcher) and a KWGT-style tabbed inspector (**Items**, **Background**, **Globals**, **Data**).
- **10 Composable Layer Types:** Overlap Group, Stack Group (H/V), Text (with shadows, strokes, and curved arc text), Shape (Rect, RoundRect, Circle, Oval, Arc, Pie, Triangle, Polygon, Star, Squircle, Line — gradients, strokes, shadows, and KWGT clip masks), Progress (Linear, Ring, Arc, Segmented, Dots), Analog Clock, Chart (Line/Area/Bars/Step), Icon & Custom SVG Path, Image (local SAF or dynamic album art), and reusable Komponents.
- **KWGT-Inspired `$...$` Formula Engine:** Safe AST evaluator supporting arithmetic, conditionals (`if`), math/text/color functions, dynamic palette extraction (`$bp(...)$`), Material You tokens (`$si(...)$`), offline telemetry (`df`, `dp`, `bi`, `rm`, `si`, `mi`, `ni`, `ci`, `st`, `gv`), and optional network sources (`wi`/`wf` Open-Meteo weather with zero API keys, `rss`, `wg` JSON).
- **Interactive Per-Layer Touch Zones:** Launch apps, toggle global switches, cycle global lists, step counters, run Pomodoro timers, control media, refresh data, copy text, or jump straight into editing.
- **Privacy-First & Open:** Global **Offline-only** switch; zero ads, analytics, or trackers; zero network calls unless a placed widget explicitly uses a weather/RSS/JSON formula; F-Droid friendly build.
- **Portable Presets:** Export/import `.vwgt` ZIP archives (with assets/fonts), `.json` documents, `#c=` share links, and legacy `vulcan-card-1` presets.

## Build & Test

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```
