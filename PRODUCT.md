# Product

<!-- impeccable:product-schema 1 -->

## Platform

android + web

## Users

Android home-screen customizers spanning two complementary loops:
- **Curators & customizers (Android app):** Start from a built-in look (or one of its wallpapers, widgets or icon styles) in Starters, or bring one in with a link or QR code, test taps and tweak colors/timezones/labels in one tap via Quick Globals, connect local API tokens safely on-device, and enable widgets directly onto Home (`requestPinAppWidget`).
- **Makers & tinkerers (Web Studio):** Design or remix widgets on a real screen with a mouse, drag-and-drop blocks, marquee multi-select, Pro KWGT formulas/JSON, and AI prompting — then beam them straight to Android via QR code or `alloy://import#w=...`.

## Product Purpose

Alloy is an open-source, privacy-first **engine**: the widget and theme compiler and renderers, one authoring Studio (Look mode for whole home screens, Code mode for widgets) and Docs on the web, and a **native Android runtime** (`dev.vulcanlauncher.alloy`) that draws widgets, live wallpapers and icons. It is not a catalog or store: browsing other people's themes and widgets lives on a separate site, which hands items to the app through the same `alloy://import` / `https://alloy.vulcanlauncher.dev/open#...` links and QR codes. Those links are the stable contract between the two. All heavy widget authoring lives on the Web (`web/studio.html`) where visual creation actually feels great; the Android app stays lean, calm, and rock-solid as the **Native Skia Runtime**, **Personalizer**, and **Bridge** (rendering widgets onto any launcher, piping phone sensors/calendar/media/Tasker/local API keys, and handling taps with zero persistent notification).

## Positioning

KWGT-level native rendering and formula power without KWGT's cramped phone editor, ads, trackers, or persistent notification — make on the web, scan/tap to bridge, customize Globals, and enable on Android in seconds.

Alloy is an engine, not a store: no catalog, browse or marketplace pages on alloy.vulcanlauncher.dev or in the app.

## Operating Context

- **Web (`web/studio.html` + `web/docs.html`):** Zero-backend browser studio & theme engine with live canvas previews, QR code bridge, 1-tap `alloy://` deep links, `#w=` / `#theme=` hash auto-load for remixing, and AI JSON authoring.
- **Android (`dev.vulcanlauncher.alloy`):** two daylight tabs, **Your screen · Starters**, with a round copper **Scan** at the dock's end. The user-facing word for a set of pieces is **Look**. It opens on Your screen once anything is set up, else on Starters. Widgets and looks made on the web get in by **Scan QR** (paste a link lives inside Scan) or **a link** (`alloy://import#w=...` / `https://alloy.vulcanlauncher.dev/#w=...`; an unchanged built-in widget uses the short `#p=<id>`; a look uses `#theme=`, or `#look=<url>` naming a small look file, which keeps a QR code short; the app fetches that file, and a look's picture wallpaper, only when the person opens the link or sets the look up, never with Offline-only on). No in-app marketplace, catalog, file import, or share-sheet import; browsing other people's looks happens on a separate site that sends them here through those same links.
  1. **Your screen** — one list of everything Alloy put on the phone (live, still and picture wallpapers, widgets, icons), each with only the state Android lets Alloy check: *Live now*, *On Home*, *Not placed*, *Not set*. An unfinished setup waits at the top; looks *Saved for later* sit below. The **palette pill** in the top bar recolors the still wallpaper, icons and the theme clock and player at once; built-in widgets keep their fixed colors. Tapping a widget opens its sheet (preview, customize, Add to Home, Edit on web, copy link); the icons row opens icon export, per-app colors and themed shortcuts. The palette sheet links to the theme editor for still scenes, clocks and icons.
  2. **Starters** — what ships in the APK, offline: looks first, then chips for Wallpapers, Widgets and Icon styles. Pieces show which look they come from; a second chip row filters by what they do. One search covers names, what pieces do and size (`4x2`).
  3. **Looks** — a look opens in a sheet (preview, palette, **Set up this look**, **Save for later**). After **Set up**, setup runs by itself in order (wallpaper, icons, widgets): a still or picture wallpaper and the icons need no confirm, and Android's live-wallpaper preview and each widget's pin dialog open one after another. Backing out of one, or a failed step, stops the run on that row with its button and **Skip**; Alloy never reopens a system dialog without a tap. **Finish later** keeps progress to resume from Your screen, which waits for a tap. A scanned look lands in the same big-preview sheet, labelled with where it came from, with its parts ticked and a line on what each will do (“Replaces your Home wallpaper”, “Android asks where to put it”); a picture wallpaper previews as its palette, since it's only downloaded at setup. A scanned single piece opens its own sheet. Alloy never claims to know which icon pack a launcher uses.
  4. **Settings** — offline-only, connected services (local token vault), web studio address, backup/restore, update mode, permissions.
- Works on Vulcan Launcher and any Android launcher via 6 standard AppWidget slots (`1×1`, `2×2`, `4×1`, `4×2`, `4×4`, `5×2`) and Android 8+ `requestPinAppWidget()`.

## Capabilities and Constraints

- Native Android runtime built with Kotlin + Jetpack Compose Material 3 (`minSdk 26`, `targetSdk 36`).
- 11 composable native canvas layers + full `$...$` formula engine + BBCode + offline NOAA astronomy + Tasker/MacroDroid `ACTION_SET_VAR` bridge.
- Privacy-first: global **Offline-only** shield; zero ads, analytics, or cloud accounts; 3rd-party API auth headers stay strictly on-device and never export.
- F-Droid clean (`dependenciesInfo { includeInApk = false }`).

## Brand Commitments

- **Name:** Alloy
- **Package:** `dev.vulcanlauncher.alloy`
- **File format:** `.vwgt` / `vwgt-2` JSON + `#theme=` link codec (with legacy `vulcan-card-1` and Kustom `.kwgt`/`.klwp` import support)
- **Light-first daylight UI:** Clean white/light primary workspace across both Android and Web Studio.
