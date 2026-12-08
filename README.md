# Vulcan Widgets

An open-source, KWGT-style visual widget maker for Android (`dev.vulcanlauncher.widgets`) that works on **Vulcan Launcher** and any other Android home screen.

## Highlights

- **Visual WYSIWYG Compose Editor:** Live interactive canvas (tap to select, drag with snap guides, D-Pad precision nudge, 50-step Undo/Redo, light/dark/wallpaper backdrop switcher, aspect ratio switcher `1×1`–`5×2`, custom `.ttf`/`.otf` font picker) and a KWGT-style tabbed inspector (**Items**, **Background**, **Globals**, **Data**).
- **11 Composable Layer Types:** Overlap Group, Stack Group (H/V), Text (BBCode inline rich text `[b]`/`[i]`/`[u]`/`[s]`/`[c=#HEX]`/`[size=...]`/`[sup]`/`[sub]`, shadows, strokes, custom fonts, and curved arc text), Shape (Rect, RoundRect with per-corner radii, Circle, Oval, Arc, Pie, Triangle, Polygon, Star, Squircle, Rhombus, Capsule, Line — gradients, strokes, shadows, Blend Modes, and KWGT clip masks), Progress (Linear, Ring, Arc, Segmented, Dots), Analog Clock, Monthly Calendar Grid (with today pill & event dots), Chart (Line/Area/Bars/Step), Icon & Custom SVG Path, Image (local SAF, remote `https://` cached URLs, or dynamic album art with StackBlur, Saturation/Brightness/Contrast/Sepia/Grayscale/Invert FX & Blend Modes), and reusable Komponents (with a personal Save/Reuse Komponent library).
- **Full KWGT-Parity `$...$` Formula Engine:** Safe AST evaluator supporting arithmetic, bounded `fl()` loops, `lv()` local variables, formula-backed `gv()` globals, conditionals (`if`), `df()` date math (`a1d`/`r2h`/`a1M`/`a1y`) & `tf()` relative times, full `tc()` (`n2w`/`ord`/`reg`/`split`/`count`), `mu()` trig & hex conversion, `ce()` HSL color transforms, dynamic palette extraction (`$bp(...)$`), Material You tokens (`$si(...)$`), offline NOAA astronomy (`ai(sunrise/sunset/mphase/millum/season)`), connectivity & location (`nc`, `li`), Tasker/MacroDroid broadcast bridge (`br(source, key)` via `ACTION_SET_VAR`), offline telemetry (`dp`, `bi`, `rm`, `mi`, `ni`, `ci`, `st`), and optional network sources (`wi`/`wf` Open-Meteo weather, `aq` Air Quality / UV, `rss`, `wg` JSON/raw/RSS).
- **Interactive Per-Layer Touch Zones & Multi-Action Chains:** Launch apps, toggle/cycle/set globals, step counters, run Pomodoro timers, control media & system volume, fire custom broadcasts, open Clock/Calendar, refresh data, copy text, open URLs, or chain multiple actions on a single tap.
- **12 Built-in Presets & 6 Widget Sizes (`1×1`, `2×2`, `4×1`, `4×2`, `4×4`, `5×2`):** Braun Analog Clock, Editorial Word Clock (BBCode), Weather & 4-Day Forecast, Sun/Moon/Air Quality, Monthly Calendar & Next Event, Battery Ring, Now Playing Studio, Year Progress, World Clocks, Focus Timer & Habit Tracker, Quick Controls & Connectivity, and System Pulse.
- **Privacy-First & Open:** Global **Offline-only** switch; zero ads, analytics, or trackers; zero network calls unless a placed widget explicitly uses a weather/RSS/JSON formula; F-Droid friendly build.
- **Build with AI as a File:** Clean `vwgt-1` JSON schema ([docs/schema/vulcan-widget-1.json](docs/schema/vulcan-widget-1.json)) + built-in **Build with AI** / **Tweak with AI** prompt copier and forgiving JSON importer (auto-strips markdown fences and repairs common LLM shorthand) so any AI can generate or edit a widget as a `.json` file.
- **Interactive Play/Test Mode in Editor:** Test button touch actions (toggles, counters, timers, refresh) directly on the live preview without saving and exiting to Home.
- **Zero Persistent Notification:** Event-driven screen-on updates + boot/upgrade restoration keep clocks fresh without cluttering your notification shade.
- **Portable Presets:** Export/import `.vwgt` ZIP archives (with assets/fonts), `.json` documents, `#w=`/`#c=` share links, and legacy `vulcan-card-1` presets.

## Build & Test

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```
