---
name: Alloy
description: Foundry-warm Ingot identity for Alloy — matte bone paper, sand hairlines, cast-slag dark ink, molten amber highlights, and one hot foundry copper accent reserved for primary actions.
colors:
  canvas: "#F5EFE4"
  stage-top: "#F0E6D5"
  stage-mid: "#FAF6EE"
  stage-bot: "#EBE2D1"
  surface: "#FCF9F2"
  surface-tint: "#EFE8DA"
  well: "#E5DBC9"
  outline: "#DDD2C0"
  outline-soft: "#EBE3D4"
  ink: "#1D1814"
  ink-muted: "#655A4E"
  copper: "#B8501A"
  copper-soft: "#FBF0E6"
  copper-line: "#E0A47A"
  amber: "#F0A030"
  slag: "#2A211B"
  steel: "#8C9299"
  green: "#2F7D4F"
  error: "#C4321D"
rounded:
  grip: "99dp"
  tab-pill: "12dp"
  layer-row: "14dp"
  rail-key: "16dp"
  spec-dock: "20dp"
  grid-card: "22dp"
  editor-stage: "24dp"
  editor-sheet: "26dp"
  deck-stage: "28dp"
  pill: "99dp"
---

# Design System: Alloy (Ingot)

## Overview

**Creative North Star: "Write it in HTML. Pour it into metal."**

Alloy is a foundry for native Android widgets and live wallpapers. Its chrome stays matte, bookish, and tactile — warm bone paper (`#F5EFE4`), crisp sand hairlines (`#DDD2C0`), cast-slag dark ink (`#1D1814`), and one hot metal (**Foundry Copper** `#B8501A` / **Molten Amber** `#F0A030`) reserved strictly for primary actions and active live states.

## Color Roles

- **Bone Paper (`#F5EFE4`):** Primary app shell & studio background (`AlloyCanvas`), keeping chrome warm and quiet so widgets take center stage.
- **Parchment Stage Wash (`#F0E6D5 → #FAF6EE → #EBE2D1`):** Warm daylight stage behind Deck & Studio previews, paired with a dark **Cast Slag** (`#3A2C22 → #15100C`) backdrop option and sunset-copper phone wallpaper frame.
- **Matte Card Surface (`#FCF9F2`):** Floating spec docks, slide-up sheets, editor panes, and modal cards (`AlloySurface`), framed by `1dp` `#DDD2C0` sand hairlines.
- **Sand Wells (`#E5DBC9` & `#EFE8DA`):** Recessed segmented switcher tracks (`Starters | Yours`), inactive pills, and tinted list rows.
- **Slag Ink (`#1D1814`) & Warm Iron (`#655A4E`):** Primary display typography, active preset pills, and quiet spec metadata.
- **Foundry Copper (`#B8501A`, soft `#FBF0E6`, line `#E0A47A`) & Molten Amber (`#F0A030`):** Reserved strictly for live intent and primary actions (`Send to Phone`, `Edit`, active pager dot, live focus borders).

## Typography

One type scale for the Android app, `AlloyType` in `ui/theme/Type.kt`. Screens use these styles, never inline sizes. Every style sets an explicit line height and `includeFontPadding = false`, so text sits where the layout puts it.

- **Display serif:** Noto Serif SemiBold (600), bundled as `res/font/noto_serif_semibold.ttf` (SIL OFL 1.1, licence in `app/src/main/NotoSerif-OFL.txt` and in the font's name table). Android's system Noto Serif ships only Regular and Bold, so weight 600 used to render as Bold and looked heavy. The bundled file is one static 600 instance subset to Latin (Basic, Latin-1, Latin Extended-A, common punctuation, ×, €, ™, arrows), about 42 KB unhinted. Glyphs outside it fall back to the system font.
- **Interface sans:** the system sans (Roboto). **Specs:** the system monospace.

| Style | Face | Size / line | Tracking | Use |
|---|---|---|---|---|
| `PageTitle` | serif 600 | 38 / 40sp | −0.022em | Tab titles: "Wallpapers", "Widgets", "Icons" |
| `SheetTitle` | serif 600 | 30 / 34sp | −0.018em | Sheet headers (a widget, a still wallpaper, an app's icon, a scanned theme, Paste) |
| `AddedTitle` | serif 600 | 27 / 32sp | −0.01em | "X is on your Home screen" |
| `BarTitle` | serif 600 | 20 / 24sp | −0.01em | Scan's centred title |
| `WidgetName` | serif 600 | 16 / 19sp | 0 | Name under a wallpaper, widget or icon style on the shelf |
| `Body` | sans 400 | 15 / 22sp, muted | 0 | Subtitles and descriptions |
| `Meta` | sans 400 | 13.5 / 18sp, muted | 0 | "4×2 · Clock and weather" |
| `Label` / `Small` | sans 500 / 400 | 14 / 20, 12.5 / 17sp | 0 | Control labels, helper lines |
| `Button` / `ButtonSmall` | sans 600 | 16.5sp / 15sp | 0 | Primary buttons / Scan, secondary |
| `Callout`, `Pill`, `Action` | sans 600, 600, 500 | 14.5, 13.5, 13sp | 0 | State row, pills, sheet footer actions |
| `Tab` | sans 600 | 11.5 / 14sp | 0 | Dock labels (Wallpapers, Widgets, Icons, Scan), Yours count |
| `Spec` | mono 500 | 10.5 / 13sp, muted, uppercase | +0.12em | Size spec ("4×2"), "STILL", "LIVE", "→ WIDGETS" |
| `Status` | sans 600 | 12.5 / 15sp, green | 0 | "On Home", "Live now", "In use" (muted with a hollow dot for "Not set") |

The web Studio and site keep their own stacks: `Iowan Old Style` / `Palatino` serif, `Avenir Next` sans, `SF Mono` / `ui-monospace` for formulas and tracked uppercase eyebrows (`0.14em`).

## Surfaces and motion (app)

- **Wash:** a soft radial `#F4DFC0` light from the top right of every page fades into the canvas.
- **Widget shadows:** each widget casts a soft shadow tinted with its own dominant colour, and a sheet's stage shows the widget's own picture enlarged and blurred behind it. Both come from small bitmaps computed once per widget version on the CPU (`ui/WidgetLook.kt`), so they look the same on every Android version. The My-widget sheet's Dark switch lays the slag wall over that blurred backdrop.
- **Copper buttons:** vertical gradient `#C95D21 → #A84413`, a 1dp lighter top edge, warm copper shadow (neutral below API 28).
- **Motion:** a widget's picture rises into its sheet in 250ms and sinks back when the sheet closes; tabs cross-fade while the bar's highlight slides; the Added screen draws the icon's four-point spark once, fades it, and gives one light haptic tick. With the system "Remove animations" setting, these become plain fades.

## App Icon

- **Ingot:** A cast isometric copper-and-amber metal bar (`#FFE0A6 → #F0A030` top face, `#E27B2A → #A8431A` front face, `#8A3512 → #541D08` shaded side) with a luminous `#FFE7B8` four-point foundry spark on a warm slag-black radial field (`#3A2C22 → #120D0A`).
- Implemented natively in Android VectorDrawable (`res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, and Material You `ic_launcher_monochrome.xml`) plus `web/icon.svg`, `web/favicon.ico`, `web/apple-touch-icon.png`, and `web/icon-512.png`.
