---
name: Alloy
description: A daylight Full-Stage Snap Showcase & visual widget studio for Android; luminous cool-white stages, crisp hairline floating docks, deep carbon controls, and Studio Cobalt live states.
colors:
  canvas: "#F6F8FB"
  stage-top: "#E8EEF7"
  stage-mid: "#F7F9FC"
  stage-bot: "#EDEFF4"
  surface: "#FFFFFF"
  surface-tint: "#F2F4F8"
  well: "#E6E9F0"
  outline: "#DDE2EC"
  outline-soft: "#E9EDF4"
  ink: "#121417"
  ink-muted: "#5A6270"
  cobalt: "#2563EB"
  cobalt-soft: "#EFF6FF"
  cobalt-line: "#93C5FD"
  green: "#16A34A"
  error: "#DC2626"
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

# Design System: Alloy

## Overview

**Creative North Star: "Full-Stage Snap Showcase"**

Alloy gives every Android widget the spatial presence of a curated gallery artifact. Instead of burying live designs inside dark-grey utility drawers or generic scrolling card lists, the app opens directly onto a daylight vertical snap deck (`VerticalPager`) where one full-scale widget owns the stage, flanked by a thumb-reachable vertical right action rail (`Edit`, `Globals`, `AI`, `Share`) and anchored by a crisp floating pure-white spec dock. One tap switches between **Deck**, **Grid**, and **Home**, or steps straight into the daylight **Studio Editor** with a rounded slide-up white inspector sheet.

## Color Roles

- **Daylight Canvas (`#F6F8FB`):** Primary app shell background (`AlloyCanvas`), keeping chrome whisper-quiet so every user-created widget's own palette leads.
- **Luminous Stage Wash (`#E8EEF7 → #F7F9FC → #EDEFF4`):** Soft diagonal daylight gradient inside the Deck and Editor preview stages (`AlloyStageTop/Mid/Bot`), framed by a `1dp` `#DDE2EC` hairline.
- **Pure Floating Surface (`#FFFFFF`):** Right-rail keys, anchored spec docks, slide-up inspector sheets, Quick Globals & Formula modal sheets (`AlloySurface`).
- **Tonal Wells (`#E6E9F0` & `#F2F4F8`):** Recessed segmented switcher tracks (`Deck | Grid | Home`), inactive inspector tab pills, and unselected layer rows.
- **Ink (`#121417`) & Secondary Ink (`#5A6270`):** Primary headings, widget titles, primary `Studio` / `Save` pills, and quiet spec metadata.
- **Studio Cobalt (`#2563EB`, soft `#EFF6FF`, line `#93C5FD`):** Reserved strictly for live intent and selection — primary `Edit` rail button, Globals count badge, active Editor tab pill, active Play/Test mode pill, selected layer row highlight, and Canvas selection handles.

## Typography & Spacing

- System Android sans-serif (`Roboto`) across all UI chrome in scalable `sp` units (verified at `1.0×` and `1.3×` system font scale) with tabular monospace exclusively inside formula expressions (`$...$`) and live preview readouts.
- Wordmark `21sp` bold (`-0.5sp` tracking); Deck index headers `11sp` semibold uppercase (`0.8sp` tracking); spec dock titles `15.5sp` bold; subtitles `11.5sp`; rail captions `10sp` semibold.
- Minimum `48×48 dp` touch targets on right-rail keys and primary controls; `12–16 dp` outer stage margins; `8 dp` vertical rhythm between inspector layer rows.

## Core Components

- **Top Pill Switcher (`Deck | Grid | Home`):** Recessed `#E6E9F0` track with animated pure-white active pill.
- **Full-Stage Vertical Snap Deck:** `VerticalPager` with `beyondViewportPageCount = 1`, subtle `0.96→1.0` settle scale, expanding Cobalt progress dots (`6dp → 20dp`), floating live widget with soft offset shadow, 4-button vertical right rail (`48dp` rounded-`16dp` keys), floating spec & CTA dock, and tappable `↑ Swipe up · <Next>` cue.
- **Quick Globals Sheet:** 1-tap bottom sheet triggered straight from the Deck's `Globals` key, displaying a live updating preview alongside color swatches, switches, timezone chips, and text inputs — with direct `Save Widget` / `Apply to Home` or `Open Studio` actions.
- **Studio Editor:** Open daylight preview stage (switchable to Dark, Wallpaper, or Alpha backdrop) with Cobalt canvas selection handles, top-right `▶ Play` + `✓ Save` pills, bottom-left live status pill (turns Cobalt in Test Mode), and a rounded-`26dp` pure-white slide-up inspector sheet with 4 Cobalt pill tabs (`Items`, `Canvas`, `Globals`, `Data`) and rounded `#F7F8FB` / `#EFF6FF` layer rows.

## App Icon

- Anodized obsidian-titanium gradient background (`#1C2434 → #111622 → #0A0D14` with subtle radial Studio Cobalt glow) and a centered forged geometric **"A"** inside the `72dp` adaptive safe zone: machined titanium-white left pillar overlapping a Studio Cobalt (`#60A5FA → #2563EB → #1E40AF`) right pillar, bridged by a luminous ice-cobalt fusion crossbar (`res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml`, plus Material You `ic_launcher_monochrome.xml` and `web/icon.svg`).
