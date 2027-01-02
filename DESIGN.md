---
name: Alloy
description: The Android app takes its color from the look on the phone. One flat saturated field, one deep ink of the same hue, wide heavy Mona Sans titles, white for browsing.
colors:
  ground: "#FFFFFF"
  ink: "#17151A"
  muted: "#625E69"
  line: "#E4E1E8"
  soft: "#F1EFF4"
  dock: "#141216"
  good: "#1C7142"
  bad: "#B3261E"
---

# Design System: Alloy

This describes the Android app (`app/src/main/java/dev/vulcanlauncher/alloy/ui/`). The website and Studio have their own look; see the end.

## Idea

**The app takes its color from the look.** Alloy sets up a Home screen, so the look the person picked is the loudest thing in the app. Its palette fills the screen; the app adds only type, a phone and its piece rows. Light only.

## Color

- **Field and ink.** Each palette gives one flat field and one very dark ink of the same hue (`fieldOf` in `FieldLogic.kt`). Tests hold ink on field at 7:1 or more and field on ink (buttons) at 4.5:1 or more, for every palette. A widget's screen uses the widget's own dominant color.
- `ProvideField` supplies them through `LocalField` and blends changes over 450 ms. Between looks the blend follows the finger.
- **White ground** for Starters, Settings, the theme editor and trays. Wrap these in `ProvideWhite`, or text inherits the look's ink.
- No gradients, shadows behind cards, outlined cards or beige. Quiet text is the ink at lower strength, not a grey.

## Type

Mona Sans (OFL), bundled as Latin subsets named "Alloy UI"; other scripts use the system font. One scale, `AlloyType` in `ui/theme/Type.kt`. Screens never set sizes inline.

- `Title` 46sp and `TitleSmall` 36sp: wide, extra bold, tracking -0.035em. The name of the look or the screen.
- `Heading1` 24sp and `Heading2` 20sp: sections.
- `Body`, `Sub`, `RowTitle`, `RowSmall`, `Button`, `Tab`, `Dock`: everything else.

Titles wrap and never clip. US spelling in the app ("Colors").

## Parts

- **Phone** (`Phone.kt`): the look on a phone, drawn from real state. Missing pieces are dashed gaps that can be tapped; placed pieces can be tapped to edit or change. `fitWidgets` keeps widgets off the icons. Size it with `phoneWidth(max, rest)`, which leaves room for the text, rows and preset banner, and more with large text.
- **Tablet layout** — Your screen and Setup share `LookPanes`. With enough room, the preview stays on the left and the controls scroll independently on the right. In tall windows the title sits above both panes. Compact windows use one scrollable column. Each missing piece in Your screen has a matching action in the tablet list, even before it is saved.
- **Header & navigation:** no bottom dock. Your screen puts Alloy, Scan and Settings up top, with independent Wallpaper, Widgets and Icons rows plus a Use a preset banner opening standalone white pickers with Back navigation.
- **Buttons:** 60dp pills. Primary is ink with field-colored text; secondary is a 2.5dp ink outline.
- **Colors:** the look above, a white tray below. The first swatch is always Default (each app keeps its own icon color), the second is the palette in use. A line says what will change on this phone. The tray stays open after a pick.
- **Pickers:** presets (looks) and icon styles are edge-to-edge color bands across both phones and tablets; their words set the height. Wallpapers in two columns (with Choose a photo up top), widgets at their real relative size with no container.
- **Lists:** saved looks, and pieces that are not in use, can be swiped toward the end: a flat, full-height ink block with a trash icon and "Delete" comes in from the edge. The words take the width that is left; an Add or Set button makes way. Tapping Delete is the confirmation. Pieces on Home do not swipe, since Android does not let the app remove them.
- **Settings:** flat groups, hairlines between rows, no cards.

## Words

Say what Android will do before it does it. Claim only what Android lets the app check: "Live now", "On Home", "In use", "Not placed", "Not set".

## Motion

Everything settles with `EaseOutExpo`, 180 to 450 ms. One authored moment: pieces landing on the phone, in setup and on the first Welcome page. With "Remove animations" on, these are plain fades.

## Must hold

Android 8 to 17, gesture and three-button navigation, 320dp width, 1.3x text, landscape, right-to-left. Setting a wallpaper makes Android recreate the activity, so an open screen lives in the view model, not in `remember`.

## Website and Studio

Unchanged by the app's redesign: bone paper `#F5EFE4`, slag ink `#1D1814`, copper `#B8501A` for primary actions, amber `#F0A030`. Type stacks are `Iowan Old Style` / `Palatino`, `Avenir Next`, and `SF Mono` / `ui-monospace` for formulas.

## App Icon

- **Ingot:** A cast isometric copper-and-amber metal bar (`#FFE0A6 → #F0A030` top face, `#E27B2A → #A8431A` front face, `#8A3512 → #541D08` shaded side) with a luminous `#FFE7B8` four-point foundry spark on a warm slag-black radial field (`#3A2C22 → #120D0A`).
- Implemented natively in Android VectorDrawable (`res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, and Material You `ic_launcher_monochrome.xml`) plus `web/icon.svg`, `web/favicon.ico`, `web/apple-touch-icon.png`, and `web/icon-512.png`.
