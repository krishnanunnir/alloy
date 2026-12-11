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
- **Sand Wells (`#E5DBC9` & `#EFE8DA`):** Recessed segmented switcher tracks (`Market | Saved | Enabled`), inactive pills, and tinted list rows.
- **Slag Ink (`#1D1814`) & Warm Iron (`#655A4E`):** Primary display typography, active preset pills, and quiet spec metadata.
- **Foundry Copper (`#B8501A`, soft `#FBF0E6`, line `#E0A47A`) & Molten Amber (`#F0A030`):** Reserved strictly for live intent and primary actions (`Send to Phone`, `Edit`, active pager dot, live focus borders).

## Typography

- **Display / Wordmark:** Bookish editorial serif (`Iowan Old Style` / `Palatino` / Android `FontFamily.Serif`) for brand wordmark and modal headings.
- **Interface:** Clean geometric sans (`Avenir Next` / Android `Roboto`) across controls and metadata.
- **Code & Specs:** Tabular monospace (`SF Mono` / `ui-monospace`) for formulas (`$...$`), HTML/CSS editing, and tracked uppercase eyebrows (`0.14em`).

## App Icon

- **Ingot:** A cast isometric copper-and-amber metal bar (`#FFE0A6 → #F0A030` top face, `#E27B2A → #A8431A` front face, `#8A3512 → #541D08` shaded side) with a luminous `#FFE7B8` four-point foundry spark on a warm slag-black radial field (`#3A2C22 → #120D0A`).
- Implemented natively in Android VectorDrawable (`res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, and Material You `ic_launcher_monochrome.xml`) plus `web/icon.svg`, `web/favicon.ico`, `web/apple-touch-icon.png`, and `web/icon-512.png`.
