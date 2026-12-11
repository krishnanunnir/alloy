package dev.vulcanlauncher.alloy.data

import dev.vulcanlauncher.alloy.model.Anchor
import dev.vulcanlauncher.alloy.model.AnimAction
import dev.vulcanlauncher.alloy.model.AnimEase
import dev.vulcanlauncher.alloy.model.AnimTrigger
import dev.vulcanlauncher.alloy.model.AnimationSpec
import dev.vulcanlauncher.alloy.model.ChartKind
import dev.vulcanlauncher.alloy.model.ClockStyle
import dev.vulcanlauncher.alloy.model.CrossAlign
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.FillMode
import dev.vulcanlauncher.alloy.model.FillSpec
import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.GlobalVar
import dev.vulcanlauncher.alloy.model.ImageMask
import dev.vulcanlauncher.alloy.model.LayerTransform
import dev.vulcanlauncher.alloy.model.ProgressKind
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.ShapeKind
import dev.vulcanlauncher.alloy.model.SizeSpec
import dev.vulcanlauncher.alloy.model.StackDistribute
import dev.vulcanlauncher.alloy.model.StackOrientation
import dev.vulcanlauncher.alloy.model.StrokeSpec
import dev.vulcanlauncher.alloy.model.TextAlignMode
import dev.vulcanlauncher.alloy.model.TextCaseMode
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetBackground
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer

/** Thirteen curated KWGT-grade starter presets demonstrating offline telemetry, BBCode rich text, monthly calendars, astronomy, AQI, weather, media, and interactive controls. */
object BuiltinPresets {
    val ALL: List<WidgetDocument> by lazy {
        listOf(
            dailyCommandBento(),
            braunClock(),
            editorialWordClock(),
            weatherBento(),
            sunMoonAirQuality(),
            monthlyCalendarAgenda(),
            batteryRing(),
            nowPlayingVinyl(),
            yearProgress(),
            worldClocks(),
            focusAndHabits(),
            quickControlsPill(),
            smartStackHub(),
            systemPulse(),
            meridianHorizonWallpaper(),
            auroraVeilWallpaper(),
        )
    }

    /** Full-screen live GPU shader wallpaper (aurora backdrop + refractive glass status card). */
    fun auroraVeilWallpaper(): WidgetDocument =
        WidgetDocument(
            id = "preset_aurora_veil_wallpaper",
            name = "Aurora Veil (Shader)",
            author = "Alloy",
            description = "Live AGSL GPU shader wallpaper with tilt- and music-reactive aurora curtains plus a refractive glass clock card.",
            category = "Wallpaper",
            kind = DocumentKind.WALLPAPER,
            screenCount = 3,
            defaultScreen = 2,
            designWidthDp = 360f,
            designHeightDp = 780f,
            scaleMode = ScaleMode.FILL,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.SOLID, "#06101F"),
                    cornerRadiusDp = 0f,
                    stroke = StrokeSpec(0f, "#00000000"),
                    paddingDp = 0f,
                ),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Aurora Emerald", "#10B981"),
                    GlobalVar("shader_speed", GlobalType.NUMBER, "Flow Speed", "1", min = 0f, max = 3f, step = 0.25f),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.ShaderLayer(
                                id = "shd_aurora_bg",
                                name = "Aurora Sky",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_LEFT,
                                        xDp = "0",
                                        yDp = "0",
                                        width = SizeSpec.MatchParent,
                                        height = SizeSpec.MatchParent,
                                    ),
                                shader = "aurora",
                                colors = listOf("#06101F", "\$gv(accent)\$", "#38BDF8", "#818CF8"),
                                speed = "\$gv(shader_speed)\$",
                                intensity = "1.1",
                                scale = "1",
                            ),
                            WidgetLayer.ShaderLayer(
                                id = "shd_glass_card",
                                name = "Glass Clock Card",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        xDp = "0",
                                        yDp = "128",
                                        width = SizeSpec.Fixed(304f),
                                        height = SizeSpec.Fixed(156f),
                                    ),
                                shader = "glass",
                                colors = listOf("#FFFFFF", "#BAE6FD", "#E0E7FF", "#0F172A"),
                                speed = "0.8",
                                intensity = "0.95",
                                scale = "1",
                                cornerRadiusDp = 28f,
                            ),
                            WidgetLayer.TextLayer(
                                id = "tx_aurora_time",
                                name = "Clock",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        xDp = "0",
                                        yDp = "148",
                                        width = SizeSpec.Fixed(264f),
                                        height = SizeSpec.WrapContent,
                                    ),
                                text = "\$df(\"HH:mm\")\$",
                                fontFamily = "sans",
                                weight = 300,
                                sizeSp = 64f,
                                color = "#FFFFFF",
                                align = TextAlignMode.CENTER,
                                letterSpacing = -0.02f,
                                fitWidth = true,
                            ),
                            WidgetLayer.TextLayer(
                                id = "tx_aurora_date",
                                name = "Date & Telemetry",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        xDp = "0",
                                        yDp = "224",
                                        width = SizeSpec.Fixed(264f),
                                        height = SizeSpec.WrapContent,
                                    ),
                                text = "\$df(\"EEEE, MMM d\")\$ · \$bi(level)\$%",
                                fontFamily = "sans",
                                weight = 600,
                                sizeSp = 13f,
                                color = "#E2E8F0",
                                align = TextAlignMode.CENTER,
                                fitWidth = true,
                            ),
                            WidgetLayer.TextLayer(
                                id = "tx_aurora_media",
                                name = "Now Playing",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        xDp = "0",
                                        yDp = "250",
                                        width = SizeSpec.Fixed(256f),
                                        height = SizeSpec.WrapContent,
                                    ),
                                text = "\$if(mi(state)='PLAYING', \"♪ \" + mi(title), wi(temp) + \"° · \" + wi(cond))\$",
                                fontFamily = "sans",
                                weight = 500,
                                sizeSp = 12f,
                                color = "#CBD5E1",
                                align = TextAlignMode.CENTER,
                                fitWidth = true,
                                touch = TouchAction(TouchActionType.MEDIA, target = "toggle", label = "Play / Pause"),
                            ),
                        ),
                ),
            rootTouch = TouchAction(TouchActionType.NONE),
        )

    /** Full-screen 3-page KLWP-style Live Wallpaper with multi-screen scroll parallax, gyro tilt, solar horizon, and animated drawer. */
    fun meridianHorizonWallpaper(): WidgetDocument =
        WidgetDocument(
            id = "preset_meridian_wallpaper",
            name = "Meridian Horizon (KLWP)",
            author = "Alloy",
            description = "3-screen KLWP live wallpaper with celestial parallax scroll, gyro depth, live solar weather, and animated quick drawer.",
            category = "Wallpaper",
            kind = DocumentKind.WALLPAPER,
            screenCount = 3,
            defaultScreen = 2,
            designWidthDp = 360f,
            designHeightDp = 780f,
            scaleMode = ScaleMode.FILL,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.LINEAR_GRADIENT, "#0F172A", "#1E293B", midColor = "#172038", angleDeg = 165f, texture = "grain", textureAlpha = 0.04f),
                    cornerRadiusDp = 0f,
                    stroke = StrokeSpec(0f, "#00000000"),
                    paddingDp = 0f,
                ),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Horizon Glow", "#F59E0B"),
                    GlobalVar("drawer_open", GlobalType.SWITCH, "Quick Drawer", "false"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            // Celestial Sun/Moon Halo — moves with slow BG_SCROLL parallax + GYRO tilt + gentle breathing loop
                            WidgetLayer.ShapeLayer(
                                id = "wp_celestial_glow",
                                name = "Celestial Halo",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        yDp = "84",
                                        width = SizeSpec.Fixed(260f),
                                        height = SizeSpec.Fixed(260f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 90f, angleDeg = 180f, centerScreen = 2),
                                                AnimationSpec(AnimTrigger.GYRO, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 18f),
                                                AnimationSpec(AnimTrigger.LOOP_RETURN, AnimAction.SCALE_IN, AnimEase.NORMAL, amount = 8f, durationMs = 7000),
                                            ),
                                    ),
                                kind = ShapeKind.CIRCLE,
                                fill = FillSpec(FillMode.RADIAL_GRADIENT, "#66F59E0B", "#00F59E0B"),
                            ),
                            WidgetLayer.ShapeLayer(
                                id = "wp_celestial_orb",
                                name = "Celestial Orb",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        yDp = "162",
                                        width = SizeSpec.Fixed(74f),
                                        height = SizeSpec.Fixed(74f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 115f, angleDeg = 180f, centerScreen = 2),
                                                AnimationSpec(AnimTrigger.GYRO, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 24f),
                                            ),
                                    ),
                                kind = ShapeKind.CIRCLE,
                                fill = FillSpec(FillMode.LINEAR_GRADIENT, "#FDE68A", "#EA580C", angleDeg = 140f),
                            ),
                            // Far Horizon Ridge (slow parallax)
                            WidgetLayer.PathLayer(
                                id = "wp_ridge_far",
                                name = "Far Mountain Ridge",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.BOTTOM_CENTER,
                                        width = SizeSpec.Fixed(520f),
                                        height = SizeSpec.Fixed(300f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 55f, angleDeg = 180f, centerScreen = 2),
                                                AnimationSpec(AnimTrigger.GYRO, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 10f),
                                            ),
                                    ),
                                pathData = "M0,170 Q110,95 230,145 T460,115 L520,130 L520,300 L0,300 Z",
                                viewBoxW = 520f,
                                viewBoxH = 300f,
                                fill = FillSpec(FillMode.LINEAR_GRADIENT, "#26334D", "#151D30", angleDeg = 90f),
                            ),
                            // Near Horizon Ridge (faster parallax)
                            WidgetLayer.PathLayer(
                                id = "wp_ridge_near",
                                name = "Near Mountain Ridge",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.BOTTOM_CENTER,
                                        width = SizeSpec.Fixed(560f),
                                        height = SizeSpec.Fixed(220f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 110f, angleDeg = 180f, centerScreen = 2),
                                                AnimationSpec(AnimTrigger.GYRO, AnimAction.SCROLL, AnimEase.STRAIGHT, amount = 18f),
                                            ),
                                    ),
                                pathData = "M0,120 Q135,55 275,112 T560,92 L560,220 L0,220 Z",
                                viewBoxW = 560f,
                                viewBoxH = 220f,
                                fill = FillSpec(FillMode.LINEAR_GRADIENT, "#111827", "#090D16", angleDeg = 90f),
                            ),
                            // ── PAGE 2 (CENTER HOME): Editorial Hero Clock + Live Weather + Drawer Toggle ──
                            WidgetLayer.StackGroup(
                                id = "wp_p2_hero",
                                name = "Page 2 Hero",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.TOP_CENTER,
                                        yDp = "268",
                                        width = SizeSpec.Fixed(308f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.NORMAL, amount = 340f, angleDeg = 180f, centerScreen = 2),
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.FADE_OUT, AnimEase.NORMAL, amount = 95f, centerScreen = 2),
                                                AnimationSpec(AnimTrigger.UNLOCK, AnimAction.FADE_IN, AnimEase.NORMAL, amount = 100f, durationMs = 600),
                                            ),
                                    ),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.CENTER,
                                gapDp = 6f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "wp_p2_date",
                                            name = "Date Eyebrow",
                                            text = "\$df(EEEE)\$ · \$df(MMM d)\$ · \$li(city)\$",
                                            fontFamily = "mono",
                                            sizeSp = 10.5f,
                                            weight = 700,
                                            letterSpacing = 0.12f,
                                            caseMode = TextCaseMode.UPPER,
                                            color = "#CBD5E1",
                                            align = TextAlignMode.CENTER,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "wp_p2_clock",
                                            name = "Hero Time",
                                            touch = TouchAction(TouchActionType.OPEN_CLOCK, label = "Open Clock"),
                                            text = "\$df(HH:mm)\$",
                                            sizeSp = 68f,
                                            weight = 300,
                                            letterSpacing = -0.04f,
                                            color = "#F8FAFC",
                                            align = TextAlignMode.CENTER,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "wp_p2_weather",
                                            name = "Live Weather & Sun",
                                            touch = TouchAction(TouchActionType.REFRESH, label = "Refresh Weather"),
                                            text = "\$if(wi(cond)!=\"Offline\", wi(temp) + \"° \" + wi(cond) + \"  ·  \", \"\")\$↑ \$ai(sunrise)\$  ↓ \$ai(sunset)\$",
                                            sizeSp = 12.5f,
                                            weight = 500,
                                            color = "#E2E8F0",
                                            align = TextAlignMode.CENTER,
                                        ),
                                        // Interactive KLWP Global Switch Drawer Button
                                        WidgetLayer.OverlapGroup(
                                            id = "wp_drawer_btn",
                                            name = "Quick Drawer Button",
                                            transform = LayerTransform(yDp = "12", width = SizeSpec.Fixed(148f), height = SizeSpec.Fixed(34f)),
                                            touch = TouchAction(TouchActionType.TOGGLE_GLOBAL, "drawer_open", label = "Toggle Quick Drawer"),
                                            children =
                                                listOf(
                                                    WidgetLayer.ShapeLayer(
                                                        id = "wp_drawer_btn_bg",
                                                        name = "Drawer Pill Bg",
                                                        transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                                        kind = ShapeKind.CAPSULE,
                                                        fill = FillSpec(FillMode.SOLID, "\$if(gv(drawer_open), gv(accent), \"#28FFFFFF\")\$"),
                                                        stroke = StrokeSpec(1f, "#38FFFFFF"),
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_drawer_btn_txt",
                                                        name = "Drawer Pill Text",
                                                        transform = LayerTransform(anchor = Anchor.CENTER),
                                                        text = "\$if(gv(drawer_open), \"✕ Close Panel\", \"▲ Quick Panel\")\$",
                                                        sizeSp = 11f,
                                                        weight = 700,
                                                        color = "\$if(gv(drawer_open), \"#0F172A\", \"#F8FAFC\")\$",
                                                        align = TextAlignMode.CENTER,
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                            // Animated Global-Switch Quick Panel (slides up & fades in when drawer_open == true!)
                            WidgetLayer.OverlapGroup(
                                id = "wp_drawer_card",
                                name = "Animated Quick Panel",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.BOTTOM_CENTER,
                                        yDp = "-112",
                                        width = SizeSpec.Fixed(308f),
                                        height = SizeSpec.Fixed(122f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.GLOBAL_SWITCH, AnimAction.FADE_IN, AnimEase.NORMAL, amount = 100f, durationMs = 360, globalName = "drawer_open"),
                                                AnimationSpec(AnimTrigger.GLOBAL_SWITCH, AnimAction.SCROLL, AnimEase.OVERSHOOT, amount = 26f, angleDeg = 270f, durationMs = 420, globalName = "drawer_open"),
                                            ),
                                    ),
                                children =
                                    listOf(
                                        WidgetLayer.ShapeLayer(
                                            id = "wp_drawer_bg",
                                            name = "Panel Surface",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                            kind = ShapeKind.ROUND_RECT,
                                            cornerRadiusDp = 24f,
                                            fill = FillSpec(FillMode.SOLID, "#CC1E293B"),
                                            stroke = StrokeSpec(1f, "#33FFFFFF"),
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "wp_drawer_body",
                                            name = "Panel Content",
                                            transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.Fixed(276f)),
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.START,
                                            gapDp = 8f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_dr_hdr",
                                                        name = "Panel Header",
                                                        text = "LIVE TELEMETRY · BATTERY \$bi(level)\$% · RAM \$rm(mempct)\$%",
                                                        fontFamily = "mono",
                                                        sizeSp = 9.5f,
                                                        weight = 700,
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_dr_cal",
                                                        name = "Next Event",
                                                        text = "\$if(ci(title,0)!=\"\", \"Next: \" + ci(start,0) + \" · \" + ci(title,0), \"Moon: \" + ai(mphase) + \" (\" + ai(millum) + \"% lit)\")\$",
                                                        sizeSp = 12.5f,
                                                        weight = 600,
                                                        color = "#F8FAFC",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_dr_focus",
                                                        name = "Focus Counter",
                                                        touch = TouchAction(TouchActionType.COUNTER_STEP, "focus", "1", "Log focus session"),
                                                        text = "Focus sessions today: \$st(counter, focus)\$   [c=#F59E0B][b]+1 Log[/b][/c]",
                                                        sizeSp = 11.5f,
                                                        color = "#CBD5E1",
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                            // ── PAGE 1 (LEFT SCREEN): Focus & System Card ──
                            WidgetLayer.OverlapGroup(
                                id = "wp_p1_card",
                                name = "Page 1 System Card",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.CENTER,
                                        yDp = "-24",
                                        width = SizeSpec.Fixed(308f),
                                        height = SizeSpec.Fixed(196f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.NORMAL, amount = 360f, angleDeg = 180f, centerScreen = 1),
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.FADE_OUT, AnimEase.NORMAL, amount = 100f, centerScreen = 1),
                                            ),
                                    ),
                                children =
                                    listOf(
                                        WidgetLayer.ShapeLayer(
                                            id = "wp_p1_bg",
                                            name = "System Surface",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                            kind = ShapeKind.ROUND_RECT,
                                            cornerRadiusDp = 26f,
                                            fill = FillSpec(FillMode.SOLID, "#B81E293B"),
                                            stroke = StrokeSpec(1f, "#2EFFFFFF"),
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "wp_p1_col",
                                            name = "System Telemetry",
                                            transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.Fixed(268f)),
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.START,
                                            gapDp = 10f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_p1_k",
                                                        name = "Label",
                                                        text = "PAGE 1 · SYSTEM & POWER",
                                                        fontFamily = "mono",
                                                        sizeSp = 9.5f,
                                                        weight = 700,
                                                        letterSpacing = 0.1f,
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_p1_bat",
                                                        name = "Battery Headline",
                                                        text = "\$bi(level)\$% Battery · \$if(bi(charging),\"Charging\",bi(tempc)+\"°C\")\$",
                                                        sizeSp = 22f,
                                                        weight = 600,
                                                        color = "#F8FAFC",
                                                    ),
                                                    WidgetLayer.ProgressLayer(
                                                        id = "wp_p1_bar",
                                                        name = "Battery Bar",
                                                        transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(8f)),
                                                        kind = ProgressKind.LINEAR,
                                                        value = "\$bi(level)\$",
                                                        thicknessDp = 8f,
                                                        trackColor = "#2EFFFFFF",
                                                        fillColor = "#22C55E",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_p1_ram",
                                                        name = "RAM & Storage",
                                                        text = "RAM \$rm(mempct)\$% (\$rm(memused)\$/\$rm(memtot)\$ GB) · Storage \$rm(stfree)\$ GB free",
                                                        sizeSp = 11.5f,
                                                        color = "#CBD5E1",
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                            // ── PAGE 3 (RIGHT SCREEN): Live Media & Weather Studio Card ──
                            WidgetLayer.OverlapGroup(
                                id = "wp_p3_card",
                                name = "Page 3 Media Card",
                                transform =
                                    LayerTransform(
                                        anchor = Anchor.CENTER,
                                        yDp = "-24",
                                        width = SizeSpec.Fixed(308f),
                                        height = SizeSpec.Fixed(196f),
                                        animations =
                                            listOf(
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.SCROLL, AnimEase.NORMAL, amount = 360f, angleDeg = 180f, centerScreen = 3),
                                                AnimationSpec(AnimTrigger.BG_SCROLL, AnimAction.FADE_OUT, AnimEase.NORMAL, amount = 100f, centerScreen = 3),
                                            ),
                                    ),
                                children =
                                    listOf(
                                        WidgetLayer.ShapeLayer(
                                            id = "wp_p3_bg",
                                            name = "Media Surface",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                            kind = ShapeKind.ROUND_RECT,
                                            cornerRadiusDp = 26f,
                                            fill = FillSpec(FillMode.SOLID, "#B81E293B"),
                                            stroke = StrokeSpec(1f, "#2EFFFFFF"),
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "wp_p3_col",
                                            name = "Media Controls",
                                            transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.Fixed(268f)),
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.START,
                                            gapDp = 8f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_p3_k",
                                                        name = "Label",
                                                        text = "PAGE 3 · NOW PLAYING · \$mi(state)\$",
                                                        fontFamily = "mono",
                                                        sizeSp = 9.5f,
                                                        weight = 700,
                                                        letterSpacing = 0.1f,
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_p3_title",
                                                        name = "Track Title",
                                                        transform = LayerTransform(width = SizeSpec.MatchParent),
                                                        text = "\$mi(title)\$",
                                                        sizeSp = 22f,
                                                        weight = 600,
                                                        color = "#F8FAFC",
                                                        maxLines = 1,
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wp_p3_artist",
                                                        name = "Track Artist",
                                                        transform = LayerTransform(width = SizeSpec.MatchParent),
                                                        text = "\$if(mi(artist)!=\"\", mi(artist), \"Tap play to resume audio\")\$",
                                                        sizeSp = 12f,
                                                        color = "#CBD5E1",
                                                        maxLines = 1,
                                                    ),
                                                    WidgetLayer.StackGroup(
                                                        id = "wp_p3_btns",
                                                        name = "Transport",
                                                        orientation = StackOrientation.HORIZONTAL,
                                                        align = CrossAlign.CENTER,
                                                        gapDp = 12f,
                                                        children =
                                                            listOf(
                                                                pillButton("wp_prev", "Prev", "#28FFFFFF", "#F8FAFC", TouchAction(TouchActionType.MEDIA, "prev", label = "Previous")),
                                                                pillButton("wp_play", "\$if(mi(playing),\"Pause\",\"Play\")\$", "\$gv(accent)\$", "#0F172A", TouchAction(TouchActionType.MEDIA, "toggle", label = "Play or pause")),
                                                                pillButton("wp_next", "Next", "#28FFFFFF", "#F8FAFC", TouchAction(TouchActionType.MEDIA, "next", label = "Next")),
                                                            ),
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                            // Bottom Live Page Indicator Pill ($si(screen)$ / $si(screenc)$)
                            WidgetLayer.TextLayer(
                                id = "wp_page_ind",
                                name = "Screen Indicator",
                                transform = LayerTransform(anchor = Anchor.BOTTOM_CENTER, yDp = "-48"),
                                text = "SCREEN \$si(screen)\$ / \$si(screenc)\$  ·  SCROLL \$si(scroll)\$%",
                                fontFamily = "mono",
                                sizeSp = 9.5f,
                                weight = 600,
                                letterSpacing = 0.12f,
                                color = "#94A3B8",
                                align = TextAlignMode.CENTER,
                            ),
                        ),
                ),
        )

    fun dailyCommandBento(): WidgetDocument =
        WidgetDocument(
            id = "preset_daily_command_bento",
            name = "Daily Command Bento",
            author = "Alloy",
            description = "Editorial clock, live battery ring, sunrise/moon & calendar strip, plus a 1-tap Focus toggle.",
            category = "Dashboard",
            designWidthDp = 336f,
            designHeightDp = 168f,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.LINEAR_GRADIENT, "#FFFFFF", "#F4F7FC", angleDeg = 145f),
                    cornerRadiusDp = 26f,
                    stroke = StrokeSpec(1.2f, "#DDE2EC"),
                    paddingDp = 14f,
                ),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Accent Color", "#2563EB"),
                    GlobalVar("title", GlobalType.TEXT, "Header Tag", "DAILY COMMAND"),
                    GlobalVar("focus_mode", GlobalType.SWITCH, "Focus Mode", "false"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "dc_main",
                                name = "Bento Stack",
                                transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                orientation = StackOrientation.VERTICAL,
                                distribute = StackDistribute.SPACE_BETWEEN,
                                align = CrossAlign.START,
                                gapDp = 10f,
                                children =
                                    listOf(
                                        // Top row: Hero Clock & Date on left, Live Battery Ring tile on right
                                        WidgetLayer.StackGroup(
                                            id = "dc_top",
                                            name = "Top Row",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            orientation = StackOrientation.HORIZONTAL,
                                            distribute = StackDistribute.SPACE_BETWEEN,
                                            align = CrossAlign.CENTER,
                                            gapDp = 10f,
                                            children =
                                                listOf(
                                                    WidgetLayer.StackGroup(
                                                        id = "dc_clock_col",
                                                        name = "Clock Column",
                                                        orientation = StackOrientation.VERTICAL,
                                                        align = CrossAlign.START,
                                                        gapDp = 2f,
                                                        children =
                                                            listOf(
                                                                WidgetLayer.TextLayer(
                                                                    id = "dc_eyebrow",
                                                                    name = "Status Tag",
                                                                    text = "\$if(gv(focus_mode), \"● FOCUS ACTIVE\", gv(title))\$",
                                                                    sizeSp = 9.5f,
                                                                    weight = 700,
                                                                    letterSpacing = 0.14f,
                                                                    caseMode = TextCaseMode.UPPER,
                                                                    color = "\$gv(accent)\$",
                                                                ),
                                                                WidgetLayer.TextLayer(
                                                                    id = "dc_time",
                                                                    name = "Hero Time",
                                                                    text = "\$df(HH:mm)\$",
                                                                    sizeSp = 40f,
                                                                    weight = 300,
                                                                    color = "#121417",
                                                                ),
                                                                WidgetLayer.TextLayer(
                                                                    id = "dc_date",
                                                                    name = "Date & Sun",
                                                                    text = "\$df(EEE)\$, \$df(MMM)\$ \$tc(ord, df(d))\$  ·  ↑\$ai(sunrise)\$",
                                                                    sizeSp = 11f,
                                                                    weight = 500,
                                                                    color = "#5F6673",
                                                                ),
                                                            ),
                                                    ),
                                                    // Live Battery Ring Module
                                                    WidgetLayer.OverlapGroup(
                                                        id = "dc_bat_tile",
                                                        name = "Battery Tile",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(86f), height = SizeSpec.Fixed(86f)),
                                                        children =
                                                            listOf(
                                                                WidgetLayer.ShapeLayer(
                                                                    id = "dc_bat_bg",
                                                                    name = "Battery Card",
                                                                    transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                                                    kind = ShapeKind.ROUND_RECT,
                                                                    cornerRadiusDp = 20f,
                                                                    fill = FillSpec(FillMode.SOLID, "#F1F5FB"),
                                                                    stroke = StrokeSpec(1f, "#E1E7F2"),
                                                                ),
                                                                WidgetLayer.ProgressLayer(
                                                                    id = "dc_bat_ring",
                                                                    name = "Battery Ring",
                                                                    transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.Fixed(68f), height = SizeSpec.Fixed(68f)),
                                                                    kind = ProgressKind.RING,
                                                                    value = "\$bi(level)\$",
                                                                    min = "0",
                                                                    max = "100",
                                                                    thicknessDp = 6f,
                                                                    trackColor = "#DDE4F0",
                                                                    fillColor = "\$if(bi(charging), \"#16A34A\", if(bi(level) <= 20, \"#DC2626\", gv(accent)))\$",
                                                                ),
                                                                WidgetLayer.StackGroup(
                                                                    id = "dc_bat_lbl",
                                                                    name = "Battery Readout",
                                                                    transform = LayerTransform(anchor = Anchor.CENTER),
                                                                    orientation = StackOrientation.VERTICAL,
                                                                    align = CrossAlign.CENTER,
                                                                    gapDp = 0f,
                                                                    children =
                                                                        listOf(
                                                                            WidgetLayer.TextLayer(
                                                                                id = "dc_bat_pct",
                                                                                name = "Battery %",
                                                                                text = "\$bi(level)\$%",
                                                                                sizeSp = 15f,
                                                                                weight = 700,
                                                                                color = "#121417",
                                                                                align = TextAlignMode.CENTER,
                                                                            ),
                                                                            WidgetLayer.TextLayer(
                                                                                id = "dc_bat_sub",
                                                                                name = "Battery Temp",
                                                                                text = "\$if(bi(charging), \"CHG\", bi(tempc) + \"°C\")\$",
                                                                                sizeSp = 9f,
                                                                                weight = 600,
                                                                                color = "#5F6673",
                                                                                align = TextAlignMode.CENTER,
                                                                            ),
                                                                        ),
                                                                ),
                                                            ),
                                                    ),
                                                ),
                                        ),
                                        // Bottom row: Next Event / Weather Pill + Interactive Focus Toggle Button
                                        WidgetLayer.StackGroup(
                                            id = "dc_bottom",
                                            name = "Bottom Bar",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            orientation = StackOrientation.HORIZONTAL,
                                            distribute = StackDistribute.SPACE_BETWEEN,
                                            align = CrossAlign.CENTER,
                                            gapDp = 8f,
                                            children =
                                                listOf(
                                                    WidgetLayer.OverlapGroup(
                                                        id = "dc_agenda_pill",
                                                        name = "Agenda Pill",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(214f), height = SizeSpec.Fixed(36f)),
                                                        children =
                                                            listOf(
                                                                WidgetLayer.ShapeLayer(
                                                                    id = "dc_agenda_bg",
                                                                    name = "Agenda Surface",
                                                                    transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                                                    kind = ShapeKind.ROUND_RECT,
                                                                    cornerRadiusDp = 12f,
                                                                    fill = FillSpec(FillMode.SOLID, "#F1F5FB"),
                                                                    stroke = StrokeSpec(1f, "#E1E7F2"),
                                                                ),
                                                                WidgetLayer.TextLayer(
                                                                    id = "dc_agenda_txt",
                                                                    name = "Next Event / Sky",
                                                                    transform = LayerTransform(anchor = Anchor.CENTER_LEFT, xDp = "10", width = SizeSpec.Fixed(194f)),
                                                                    text = "\$if(ci(title, 0) != \"\", ci(start, 0) + \" · \" + ci(title, 0), ai(mphase) + \" · ↓\" + ai(sunset))\$",
                                                                    sizeSp = 11f,
                                                                    weight = 600,
                                                                    color = "#121417",
                                                                    maxLines = 1,
                                                                ),
                                                            ),
                                                    ),
                                                    WidgetLayer.OverlapGroup(
                                                        id = "dc_focus_btn",
                                                        name = "Focus Button",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(84f), height = SizeSpec.Fixed(36f)),
                                                        touch = TouchAction(TouchActionType.TOGGLE_GLOBAL, "focus_mode", label = "Toggle Focus Mode"),
                                                        children =
                                                            listOf(
                                                                WidgetLayer.ShapeLayer(
                                                                    id = "dc_focus_bg",
                                                                    name = "Focus Pill Bg",
                                                                    transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                                                    kind = ShapeKind.ROUND_RECT,
                                                                    cornerRadiusDp = 12f,
                                                                    fill = FillSpec(FillMode.SOLID, "\$if(gv(focus_mode), gv(accent), \"#121417\")\$"),
                                                                ),
                                                                WidgetLayer.TextLayer(
                                                                    id = "dc_focus_txt",
                                                                    name = "Focus Label",
                                                                    transform = LayerTransform(anchor = Anchor.CENTER),
                                                                    text = "\$if(gv(focus_mode), \"Focus ON\", \"▶ Focus\")\$",
                                                                    sizeSp = 11.5f,
                                                                    weight = 700,
                                                                    color = "#FFFFFF",
                                                                    align = TextAlignMode.CENTER,
                                                                ),
                                                            ),
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun braunClock(): WidgetDocument =
        WidgetDocument(
            id = "preset_braun_clock",
            name = "Braun Analog Clock",
            author = "Vulcan",
            description = "Minimalist Dieter Rams dial with date complication and customizable accent.",
            category = "Clocks",
            designWidthDp = 160f,
            designHeightDp = 160f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 28f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 10f),
            globals =
                listOf(
                    GlobalVar("brand", GlobalType.TEXT, "Dial Label", "VULCAN"),
                    GlobalVar("accent", GlobalType.COLOR, "Pivot Accent", "#E8721C"),
                    GlobalVar("tz", GlobalType.TIMEZONE, "Timezone (blank = local)", ""),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.ClockLayer(
                                id = "dial",
                                name = "Braun Dial",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                style = ClockStyle.BRAUN,
                                timezone = "\$gv(tz)\$",
                                brandLabel = "\$gv(brand)\$",
                                showDate = true,
                                tickColor = "#1A1B1D",
                                handColor = "#1A1B1D",
                                accentColor = "\$gv(accent)\$",
                            ),
                        ),
                ),
        )

    fun weatherBento(): WidgetDocument =
        WidgetDocument(
            id = "preset_weather_bento",
            name = "Weather & 4-Day Forecast",
            author = "Vulcan",
            description = "Open-Meteo live conditions + 4-day forecast with tap-to-refresh (zero API key).",
            category = "Weather",
            designWidthDp = 328f,
            designHeightDp = 160f,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.LINEAR_GRADIENT, "#F8F6F1", "#ECE7DC", angleDeg = 145f),
                    cornerRadiusDp = 24f,
                    stroke = StrokeSpec(1f, "#221A1B1D"),
                    paddingDp = 16f,
                ),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Accent", "#E8721C"),
                    GlobalVar("ink", GlobalType.COLOR, "Ink", "#1A1B1D"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "top_left",
                                name = "Current Weather",
                                transform = LayerTransform(anchor = Anchor.TOP_LEFT),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 2f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "city",
                                            name = "City",
                                            text = "\$wi(city)\$ · \$wi(cond)\$",
                                            sizeSp = 11f,
                                            weight = 600,
                                            letterSpacing = 0.08f,
                                            caseMode = TextCaseMode.UPPER,
                                            color = "#62666D",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "temp",
                                            name = "Temperature",
                                            text = "\$wi(temp)\$°",
                                            sizeSp = 40f,
                                            weight = 300,
                                            color = "\$gv(ink)\$",
                                        ),
                                    ),
                            ),
                            WidgetLayer.StackGroup(
                                id = "top_right",
                                name = "Condition & Refresh",
                                transform = LayerTransform(anchor = Anchor.TOP_RIGHT),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                gapDp = 10f,
                                children =
                                    listOf(
                                        WidgetLayer.IconLayer(
                                            id = "w_icon",
                                            name = "Weather Icon",
                                            transform = LayerTransform(width = SizeSpec.Fixed(34f), height = SizeSpec.Fixed(34f)),
                                            icon = "\$wi(icon)\$",
                                            color = "\$gv(accent)\$",
                                        ),
                                        WidgetLayer.IconLayer(
                                            id = "w_refresh",
                                            name = "Refresh Button",
                                            transform = LayerTransform(width = SizeSpec.Fixed(22f), height = SizeSpec.Fixed(22f)),
                                            touch = TouchAction(TouchActionType.REFRESH, label = "Refresh Weather"),
                                            icon = "refresh",
                                            color = "#62666D",
                                        ),
                                    ),
                            ),
                            WidgetLayer.StackGroup(
                                id = "forecast_row",
                                name = "4-Day Forecast",
                                transform = LayerTransform(anchor = Anchor.BOTTOM_CENTER, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                distribute = StackDistribute.EQUAL,
                                gapDp = 6f,
                                children =
                                    (0..3).map { d ->
                                        WidgetLayer.StackGroup(
                                            id = "fc_$d",
                                            name = "Day ${d + 1}",
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.CENTER,
                                            gapDp = 3f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "fc_d_$d",
                                                        name = "Day Name",
                                                        text = "\$wf($d, day)\$",
                                                        sizeSp = 10f,
                                                        weight = 600,
                                                        caseMode = TextCaseMode.UPPER,
                                                        color = "#62666D",
                                                        align = TextAlignMode.CENTER,
                                                    ),
                                                    WidgetLayer.IconLayer(
                                                        id = "fc_i_$d",
                                                        name = "Day Icon",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(18f), height = SizeSpec.Fixed(18f)),
                                                        icon = "\$wf($d, icon)\$",
                                                        color = "\$gv(ink)\$",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "fc_t_$d",
                                                        name = "Hi/Lo",
                                                        text = "\$wf($d, max)\$°/\$wf($d, min)\$°",
                                                        sizeSp = 11.5f,
                                                        weight = 600,
                                                        color = "\$gv(ink)\$",
                                                        align = TextAlignMode.CENTER,
                                                    ),
                                                ),
                                        )
                                    },
                            ),
                        ),
                ),
        )

    fun batteryRing(): WidgetDocument =
        WidgetDocument(
            id = "preset_battery_ring",
            name = "Battery Ring",
            author = "Vulcan",
            description = "Dynamic ring color shifting by charge state & low-battery threshold.",
            category = "System",
            designWidthDp = 160f,
            designHeightDp = 160f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 28f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 12f),
            globals =
                listOf(
                    GlobalVar("label", GlobalType.TEXT, "Title", "POWER"),
                    GlobalVar("accent", GlobalType.COLOR, "Normal Color", "#E8721C"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.ProgressLayer(
                                id = "bat_ring",
                                name = "Charge Ring",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                kind = ProgressKind.RING,
                                value = "\$bi(level)\$",
                                thicknessDp = 10f,
                                trackColor = "#201A1B1D",
                                fillColor = "\$if(bi(level) <= 20 && !bi(charging), \"#D93025\", bi(charging), \"#2D7A36\", gv(accent))\$",
                            ),
                            WidgetLayer.TextLayer(
                                id = "bat_lbl",
                                name = "Top Label",
                                transform = LayerTransform(anchor = Anchor.CENTER, yDp = "-28"),
                                text = "\$gv(label)\$",
                                sizeSp = 10f,
                                weight = 600,
                                letterSpacing = 0.14f,
                                caseMode = TextCaseMode.UPPER,
                                color = "#62666D",
                                align = TextAlignMode.CENTER,
                            ),
                            WidgetLayer.TextLayer(
                                id = "bat_val",
                                name = "Percent",
                                transform = LayerTransform(anchor = Anchor.CENTER),
                                text = "\$bi(level)\$%",
                                sizeSp = 30f,
                                weight = 300,
                                color = "#1A1B1D",
                                align = TextAlignMode.CENTER,
                            ),
                            WidgetLayer.TextLayer(
                                id = "bat_sub",
                                name = "Temp & Bolt",
                                transform = LayerTransform(anchor = Anchor.CENTER, yDp = "28"),
                                text = "\$bi(bolt)\$\$bi(temp)\$°C",
                                sizeSp = 11f,
                                weight = 500,
                                color = "#62666D",
                                align = TextAlignMode.CENTER,
                            ),
                        ),
                ),
        )

    fun nowPlayingVinyl(): WidgetDocument =
        WidgetDocument(
            id = "preset_now_playing",
            name = "Now Playing Studio",
            author = "Vulcan",
            description = "Live album art, dynamic Palette tinting, and interactive Prev / Play-Pause / Next controls.",
            category = "Media",
            designWidthDp = 328f,
            designHeightDp = 136f,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.SOLID, "\$bp(dominant, \"#1E2024\")\$"),
                    cornerRadiusDp = 24f,
                    stroke = StrokeSpec(1f, "#33FFFFFF"),
                    paddingDp = 14f,
                ),
            globals = listOf(GlobalVar("accent", GlobalType.COLOR, "Control Accent", "#E8721C")),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.ImageLayer(
                                id = "cover",
                                name = "Album Art",
                                transform = LayerTransform(anchor = Anchor.CENTER_LEFT, width = SizeSpec.Fixed(96f), height = SizeSpec.Fixed(96f)),
                                source = "\$mi(cover)\$",
                                mask = ImageMask.ROUND_RECT,
                                cornerRadiusDp = 16f,
                            ),
                            WidgetLayer.StackGroup(
                                id = "meta",
                                name = "Track Info & Controls",
                                transform = LayerTransform(anchor = Anchor.CENTER_LEFT, xDp = "110", width = SizeSpec.Fixed(186f)),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 4f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "m_state",
                                            name = "Status",
                                            text = "\$mi(state)\$",
                                            sizeSp = 10f,
                                            weight = 600,
                                            letterSpacing = 0.12f,
                                            color = "\$gv(accent)\$",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "m_title",
                                            name = "Track Title",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            text = "\$mi(title)\$",
                                            sizeSp = 17f,
                                            weight = 600,
                                            color = "#F7F5F0",
                                            maxLines = 1,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "m_artist",
                                            name = "Artist",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            text = "\$mi(artist)\$",
                                            sizeSp = 12.5f,
                                            color = "#B8F7F5F0",
                                            maxLines = 1,
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "m_ctrls",
                                            name = "Transport Row",
                                            transform = LayerTransform(yDp = "6"),
                                            orientation = StackOrientation.HORIZONTAL,
                                            align = CrossAlign.CENTER,
                                            gapDp = 16f,
                                            children =
                                                listOf(
                                                    WidgetLayer.IconLayer(
                                                        id = "btn_prev",
                                                        name = "Previous",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(24f), height = SizeSpec.Fixed(24f)),
                                                        touch = TouchAction(TouchActionType.MEDIA, "prev", label = "Previous track"),
                                                        icon = "prev",
                                                        color = "#F7F5F0",
                                                    ),
                                                    WidgetLayer.OverlapGroup(
                                                        id = "btn_play",
                                                        name = "Play / Pause",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(36f), height = SizeSpec.Fixed(36f)),
                                                        touch = TouchAction(TouchActionType.MEDIA, "toggle", label = "Play or pause"),
                                                        children =
                                                            listOf(
                                                                WidgetLayer.ShapeLayer(
                                                                    id = "play_bg",
                                                                    name = "Play Pill",
                                                                    transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                                                    kind = ShapeKind.CIRCLE,
                                                                    fill = FillSpec(FillMode.SOLID, "\$gv(accent)\$"),
                                                                ),
                                                                WidgetLayer.IconLayer(
                                                                    id = "play_ic",
                                                                    name = "Play Icon",
                                                                    transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.Fixed(18f), height = SizeSpec.Fixed(18f)),
                                                                    icon = "\$mi(icon)\$",
                                                                    color = "#FFFFFF",
                                                                ),
                                                            ),
                                                    ),
                                                    WidgetLayer.IconLayer(
                                                        id = "btn_next",
                                                        name = "Next",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(24f), height = SizeSpec.Fixed(24f)),
                                                        touch = TouchAction(TouchActionType.MEDIA, "next", label = "Next track"),
                                                        icon = "next",
                                                        color = "#F7F5F0",
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun yearProgress(): WidgetDocument =
        WidgetDocument(
            id = "preset_year_progress",
            name = "Year Progress",
            author = "Vulcan",
            description = "Live calendar year percentage, 12-month dot strip, and week/month/day breakdown.",
            category = "Productivity",
            designWidthDp = 328f,
            designHeightDp = 156f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 24f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 16f),
            globals = listOf(GlobalVar("accent", GlobalType.COLOR, "Accent", "#E8721C")),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "yp_stack",
                                name = "Year Stack",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 8f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "yp_lbl",
                                            name = "Header",
                                            text = "\$df(yyyy)\$ PROGRESS · Q\$dp(quarter)\$",
                                            sizeSp = 10.5f,
                                            weight = 600,
                                            letterSpacing = 0.12f,
                                            color = "#62666D",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "yp_val",
                                            name = "Percentage",
                                            text = "\$dp(year1)\$%",
                                            sizeSp = 34f,
                                            weight = 300,
                                            color = "#1A1B1D",
                                        ),
                                        WidgetLayer.ProgressLayer(
                                            id = "yp_dots",
                                            name = "Months Strip",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(26f)),
                                            kind = ProgressKind.DOTS,
                                            fillColor = "\$gv(accent)\$",
                                            trackColor = "#241A1B1D",
                                            dotSeries = "year.months",
                                            dotLabels = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"),
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "yp_meta",
                                            name = "Sub Stats",
                                            text = "Day \$dp(year_day)\$/\$dp(year_days)\$ · Month \$dp(month)\$% · Today \$dp(day)\$%",
                                            sizeSp = 11.5f,
                                            color = "#62666D",
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun worldClocks(): WidgetDocument =
        WidgetDocument(
            id = "preset_world_clocks",
            name = "World Clocks",
            author = "Vulcan",
            description = "Four customizable timezones with live day/night indicators.",
            category = "Clocks",
            designWidthDp = 328f,
            designHeightDp = 82f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 22f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 12f),
            globals =
                listOf(
                    GlobalVar("c1", GlobalType.TIMEZONE, "City 1", "Asia/Kolkata"),
                    GlobalVar("c2", GlobalType.TIMEZONE, "City 2", "Asia/Tokyo"),
                    GlobalVar("c3", GlobalType.TIMEZONE, "City 3", "Europe/London"),
                    GlobalVar("c4", GlobalType.TIMEZONE, "City 4", "America/New_York"),
                    GlobalVar("accent", GlobalType.COLOR, "Icon Accent", "#E8721C"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "wc_row",
                                name = "Cities",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                distribute = StackDistribute.EQUAL,
                                gapDp = 6f,
                                children =
                                    listOf("c1", "c2", "c3", "c4").map { k ->
                                        WidgetLayer.StackGroup(
                                            id = "wc_$k",
                                            name = "City $k",
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.CENTER,
                                            gapDp = 3f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "wc_c_$k",
                                                        name = "Code",
                                                        text = "\$tz(gv($k), code)\$",
                                                        sizeSp = 10f,
                                                        weight = 600,
                                                        letterSpacing = 0.08f,
                                                        color = "#62666D",
                                                        align = TextAlignMode.CENTER,
                                                    ),
                                                    WidgetLayer.IconLayer(
                                                        id = "wc_i_$k",
                                                        name = "Day/Night",
                                                        transform = LayerTransform(width = SizeSpec.Fixed(16f), height = SizeSpec.Fixed(16f)),
                                                        icon = "\$tz(gv($k), icon)\$",
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "wc_t_$k",
                                                        name = "Time",
                                                        text = "\$tz(gv($k), 24h)\$",
                                                        sizeSp = 14f,
                                                        weight = 600,
                                                        color = "#1A1B1D",
                                                        align = TextAlignMode.CENTER,
                                                    ),
                                                ),
                                        )
                                    },
                            ),
                        ),
                ),
        )

    fun focusAndHabits(): WidgetDocument =
        WidgetDocument(
            id = "preset_focus_habits",
            name = "Focus Timer & Habit Tracker",
            author = "Vulcan",
            description = "Interactive Pomodoro countdown + tap-to-increment habit counter with 7-day streak dots.",
            category = "Productivity",
            designWidthDp = 328f,
            designHeightDp = 156f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 24f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 16f),
            globals =
                listOf(
                    GlobalVar("habit_name", GlobalType.TEXT, "Habit Label", "WATER"),
                    GlobalVar("goal", GlobalType.NUMBER, "Daily Goal", "8", min = 1f, max = 20f),
                    GlobalVar("accent", GlobalType.COLOR, "Accent", "#E8721C"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "fh_left",
                                name = "Focus Timer",
                                transform = LayerTransform(anchor = Anchor.CENTER_LEFT),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 6f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "ft_lbl",
                                            name = "Label",
                                            text = "FOCUS · \$st(timer_state, focus)\$",
                                            sizeSp = 10f,
                                            weight = 600,
                                            letterSpacing = 0.1f,
                                            color = "#62666D",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "ft_val",
                                            name = "Countdown",
                                            text = "\$st(timer, focus)\$",
                                            sizeSp = 32f,
                                            weight = 300,
                                            color = "#1A1B1D",
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "ft_btns",
                                            name = "Timer Buttons",
                                            orientation = StackOrientation.HORIZONTAL,
                                            align = CrossAlign.CENTER,
                                            gapDp = 8f,
                                            children =
                                                listOf(
                                                    pillButton("ft_toggle", "\$if(st(timer_running, focus), \"Pause\", \"Start\")\$", "#1A1B1D", "#F7F5F0", TouchAction(TouchActionType.TIMER_TOGGLE, "focus", "25", "Toggle focus timer")),
                                                    pillButton("ft_reset", "Reset", "#201A1B1D", "#1A1B1D", TouchAction(TouchActionType.TIMER_RESET, "focus", label = "Reset focus timer")),
                                                ),
                                        ),
                                    ),
                            ),
                            WidgetLayer.StackGroup(
                                id = "fh_right",
                                name = "Habit Counter",
                                transform = LayerTransform(anchor = Anchor.CENTER_RIGHT, width = SizeSpec.Fixed(128f)),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.END,
                                gapDp = 6f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "hb_lbl",
                                            name = "Habit Title",
                                            text = "\$gv(habit_name)\$ · \$st(streak, water)\$d",
                                            sizeSp = 10f,
                                            weight = 600,
                                            letterSpacing = 0.1f,
                                            color = "#62666D",
                                            align = TextAlignMode.RIGHT,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "hb_val",
                                            name = "Count",
                                            text = "\$st(counter, water)\$/\$gv(goal)\$",
                                            sizeSp = 28f,
                                            weight = 300,
                                            color = "#1A1B1D",
                                            align = TextAlignMode.RIGHT,
                                        ),
                                        WidgetLayer.ProgressLayer(
                                            id = "hb_dots",
                                            name = "7-Day Strip",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(14f)),
                                            kind = ProgressKind.DOTS,
                                            fillColor = "\$gv(accent)\$",
                                            trackColor = "#241A1B1D",
                                            dotSeries = "counter.week:water",
                                        ),
                                        pillButton("hb_plus", "+1 Log", "\$gv(accent)\$", "#FFFFFF", TouchAction(TouchActionType.COUNTER_STEP, "water", "1", "Add 1 to habit")),
                                    ),
                            ),
                        ),
                ),
        )

    fun systemPulse(): WidgetDocument =
        WidgetDocument(
            id = "preset_system_pulse",
            name = "System Pulse",
            author = "Vulcan",
            description = "100% offline RAM sparkline, storage free space, and uptime monitor.",
            category = "System",
            designWidthDp = 328f,
            designHeightDp = 156f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#1B1D21"), cornerRadiusDp = 24f, stroke = StrokeSpec(1f, "#26FFFFFF"), paddingDp = 16f),
            globals = listOf(GlobalVar("accent", GlobalType.COLOR, "Graph Accent", "#E8721C")),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "sp_stack",
                                name = "Telemetry Stack",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 8f,
                                children =
                                    listOf(
                                        WidgetLayer.StackGroup(
                                            id = "sp_hdr",
                                            name = "Top Stats",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            orientation = StackOrientation.HORIZONTAL,
                                            align = CrossAlign.CENTER,
                                            distribute = StackDistribute.SPACE_BETWEEN,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "sp_title",
                                                        name = "Title",
                                                        text = "RAM \$rm(mempct)\$% · \$rm(memused)\$/\$rm(memtot)\$ GB",
                                                        sizeSp = 12f,
                                                        weight = 600,
                                                        color = "#F4F2EE",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "sp_up",
                                                        name = "Uptime",
                                                        text = "UP \$rm(uptime)\$",
                                                        sizeSp = 10.5f,
                                                        weight = 600,
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                ),
                                        ),
                                        WidgetLayer.ChartLayer(
                                            id = "sp_chart",
                                            name = "RAM History",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(52f)),
                                            kind = ChartKind.AREA,
                                            source = "ram.history",
                                            strokeColor = "#F4F2EE",
                                            accentColor = "\$gv(accent)\$",
                                            smooth = true,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "sp_foot",
                                            name = "Storage",
                                            text = "Storage \$rm(stfree)\$ GB free of \$rm(sttot)\$ GB · Battery \$bi(level)\$%",
                                            sizeSp = 11.5f,
                                            color = "#A0F4F2EE",
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun editorialWordClock(): WidgetDocument =
        WidgetDocument(
            id = "preset_word_clock",
            name = "Editorial Word Clock",
            author = "Vulcan",
            description = "Magazine-style typography using BBCode rich-text tags and KWGT number-to-words.",
            category = "Clocks",
            designWidthDp = 328f,
            designHeightDp = 160f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 24f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 18f),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Highlight", "#E8721C"),
                    GlobalVar("ink", GlobalType.COLOR, "Text Ink", "#1A1B1D"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "wc_ed_stack",
                                name = "Word Clock Stack",
                                transform = LayerTransform(anchor = Anchor.CENTER_LEFT, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 6f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "wc_ed_date",
                                            name = "Ordinal Date",
                                            text = "\$df(EEEE)\$ · THE \$tc(ord, df(d))\$ OF \$df(MMMM)\$",
                                            sizeSp = 10.5f,
                                            weight = 600,
                                            letterSpacing = 0.12f,
                                            caseMode = TextCaseMode.UPPER,
                                            color = "#62666D",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "wc_ed_words",
                                            name = "Spoken Time",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            text = "It is [c=\$gv(accent)\$][b]\$tc(n2w, df(h))\$[/b][/c] [i]\$if(df(m) == 0, \"o'clock\", tc(n2w, df(m)))\$[/i]",
                                            fontFamily = "serif",
                                            sizeSp = 28f,
                                            weight = 400,
                                            color = "\$gv(ink)\$",
                                            maxLines = 2,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "wc_ed_foot",
                                            name = "Greeting & Battery",
                                            text = "\$dp(greeting)\$ · [b]\$bi(level)\$%[/b] battery · Sunset \$ai(sunset)\$",
                                            sizeSp = 11.5f,
                                            color = "#62666D",
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun monthlyCalendarAgenda(): WidgetDocument =
        WidgetDocument(
            id = "preset_monthly_calendar",
            name = "Monthly Calendar & Next Event",
            author = "Vulcan",
            description = "Native KWGT-style monthly calendar grid with today highlight, event dots, and next agenda item.",
            category = "Calendar",
            designWidthDp = 328f,
            designHeightDp = 328f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 26f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 16f),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Today Accent", "#E8721C"),
                    GlobalVar("ink", GlobalType.COLOR, "Ink", "#1A1B1D"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.CalendarLayer(
                                id = "cal_grid",
                                name = "Month Grid",
                                transform = LayerTransform(anchor = Anchor.TOP_CENTER, width = SizeSpec.MatchParent, height = SizeSpec.Fixed(236f)),
                                touch = TouchAction(TouchActionType.OPEN_CALENDAR, label = "Open Calendar"),
                                startOnMonday = true,
                                showHeader = true,
                                textColor = "\$gv(ink)\$",
                                mutedColor = "#8862666D",
                                accentColor = "\$gv(accent)\$",
                                todayTextColor = "#FFFFFF",
                                weekendColor = "#62666D",
                            ),
                            WidgetLayer.OverlapGroup(
                                id = "cal_next_bar",
                                name = "Next Event Card",
                                transform = LayerTransform(anchor = Anchor.BOTTOM_CENTER, width = SizeSpec.MatchParent, height = SizeSpec.Fixed(48f)),
                                touch = TouchAction(TouchActionType.OPEN_CALENDAR, label = "Open Calendar"),
                                children =
                                    listOf(
                                        WidgetLayer.ShapeLayer(
                                            id = "cal_next_bg",
                                            name = "Event Pill",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                            kind = ShapeKind.ROUND_RECT,
                                            cornerRadiusDp = 14f,
                                            fill = FillSpec(FillMode.SOLID, "#EDEAE4"),
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "cal_next_row",
                                            name = "Event Text",
                                            transform = LayerTransform(anchor = Anchor.CENTER_LEFT, xDp = "12", width = SizeSpec.Fixed(272f)),
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.START,
                                            gapDp = 2f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "cal_next_lbl",
                                                        name = "Next Label",
                                                        text = "\$if(ci(count) > 0, \"UP NEXT · \" + ci(start, 0) + \" · \" + ci(in, 0), \"UP NEXT\")\$",
                                                        sizeSp = 9.5f,
                                                        weight = 700,
                                                        letterSpacing = 0.08f,
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "cal_next_title",
                                                        name = "Event Title",
                                                        transform = LayerTransform(width = SizeSpec.MatchParent),
                                                        text = "\$if(ci(count) > 0, ci(title, 0), \"No more events today\")\$",
                                                        sizeSp = 13f,
                                                        weight = 600,
                                                        color = "\$gv(ink)\$",
                                                        maxLines = 1,
                                                    ),
                                                ),
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun sunMoonAirQuality(): WidgetDocument =
        WidgetDocument(
            id = "preset_sun_moon_aqi",
            name = "Sun, Moon & Air Quality",
            author = "Vulcan",
            description = "Offline NOAA sunrise/sunset & moon illumination paired with Open-Meteo US AQI & PM2.5.",
            category = "Weather",
            designWidthDp = 328f,
            designHeightDp = 160f,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.LINEAR_GRADIENT, "#1C2029", "#282F3D", angleDeg = 140f),
                    cornerRadiusDp = 24f,
                    stroke = StrokeSpec(1f, "#26FFFFFF"),
                    paddingDp = 16f,
                ),
            globals =
                listOf(
                    GlobalVar("accent", GlobalType.COLOR, "Solar Accent", "#F59E0B"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "sma_top",
                                name = "Header",
                                transform = LayerTransform(anchor = Anchor.TOP_CENTER, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                distribute = StackDistribute.SPACE_BETWEEN,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "sma_loc",
                                            name = "Location & Season",
                                            text = "\$li(city)\$ · \$ai(season)\$",
                                            sizeSp = 11f,
                                            weight = 600,
                                            letterSpacing = 0.1f,
                                            caseMode = TextCaseMode.UPPER,
                                            color = "#A8F4F2EE",
                                        ),
                                        WidgetLayer.IconLayer(
                                            id = "sma_ref",
                                            name = "Refresh AQI",
                                            transform = LayerTransform(width = SizeSpec.Fixed(20f), height = SizeSpec.Fixed(20f)),
                                            touch = TouchAction(TouchActionType.REFRESH, label = "Refresh AQI"),
                                            icon = "refresh",
                                            color = "#A8F4F2EE",
                                        ),
                                    ),
                            ),
                            WidgetLayer.StackGroup(
                                id = "sma_left",
                                name = "Solar & Lunar",
                                transform = LayerTransform(anchor = Anchor.CENTER_LEFT, yDp = "6"),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                gapDp = 4f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "sma_sun",
                                            name = "Sunrise / Sunset",
                                            text = "[c=\$gv(accent)\$][b]↑ \$ai(sunrise)\$[/b][/c]  ↓ \$ai(sunset)\$",
                                            sizeSp = 16f,
                                            weight = 500,
                                            color = "#F7F5F0",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "sma_moon",
                                            name = "Moon Phase",
                                            text = "\$ai(mphase)\$ · \$ai(millum)\$% lit",
                                            sizeSp = 12f,
                                            color = "#B8F7F5F0",
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "sma_day",
                                            name = "Daylight",
                                            text = "Daylight \$ai(daylight)\$",
                                            sizeSp = 11f,
                                            color = "#88F7F5F0",
                                        ),
                                    ),
                            ),
                            WidgetLayer.StackGroup(
                                id = "sma_right",
                                name = "Air Quality",
                                transform = LayerTransform(anchor = Anchor.CENTER_RIGHT, yDp = "6"),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.END,
                                gapDp = 2f,
                                children =
                                    listOf(
                                        WidgetLayer.TextLayer(
                                            id = "sma_aqi_lbl",
                                            name = "AQI Header",
                                            text = "US AQI",
                                            sizeSp = 10f,
                                            weight = 700,
                                            letterSpacing = 0.12f,
                                            color = "#94A3B8",
                                            align = TextAlignMode.RIGHT,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "sma_aqi_val",
                                            name = "AQI Value",
                                            text = "\$aq(aqi)\$",
                                            sizeSp = 34f,
                                            weight = 300,
                                            color = "#F7F5F0",
                                            align = TextAlignMode.RIGHT,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "sma_aqi_sub",
                                            name = "AQI Status",
                                            text = "\$aq(label)\$ · PM2.5 \$aq(pm25)\$",
                                            sizeSp = 11f,
                                            color = "\$gv(accent)\$",
                                            align = TextAlignMode.RIGHT,
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    fun quickControlsPill(): WidgetDocument =
        WidgetDocument(
            id = "preset_quick_controls",
            name = "Quick Controls & Connectivity",
            author = "Vulcan",
            description = "Compact 4×1 pill with interactive Global switch toggle, Volume controls, and live network/battery telemetry.",
            category = "System",
            designWidthDp = 328f,
            designHeightDp = 82f,
            background = WidgetBackground(FillSpec(FillMode.SOLID, "#F7F5F0"), cornerRadiusDp = 22f, stroke = StrokeSpec(1f, "#221A1B1D"), paddingDp = 12f),
            globals =
                listOf(
                    GlobalVar("focus_mode", GlobalType.SWITCH, "Focus Mode", "false"),
                    GlobalVar("accent", GlobalType.COLOR, "Active Accent", "#E8721C"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "qc_row",
                                name = "Controls Row",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                distribute = StackDistribute.SPACE_BETWEEN,
                                gapDp = 8f,
                                children =
                                    listOf(
                                        WidgetLayer.StackGroup(
                                            id = "qc_info",
                                            name = "Status Info",
                                            orientation = StackOrientation.VERTICAL,
                                            align = CrossAlign.START,
                                            gapDp = 2f,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "qc_net",
                                                        name = "Network",
                                                        text = "\$nc(dtypes)\$ · \$bi(level)\$%",
                                                        sizeSp = 13f,
                                                        weight = 700,
                                                        color = "#1A1B1D",
                                                    ),
                                                    WidgetLayer.TextLayer(
                                                        id = "qc_mode",
                                                        name = "Mode State",
                                                        text = "\$if(gv(focus_mode), \"Focus ON\", \"Standard\")\$ · \$if(nc(bt), \"BT On\", \"BT Off\")\$",
                                                        sizeSp = 10.5f,
                                                        color = "#62666D",
                                                    ),
                                                ),
                                        ),
                                        WidgetLayer.StackGroup(
                                            id = "qc_btns",
                                            name = "Action Buttons",
                                            orientation = StackOrientation.HORIZONTAL,
                                            align = CrossAlign.CENTER,
                                            gapDp = 6f,
                                            children =
                                                listOf(
                                                    pillButton(
                                                        "qc_focus",
                                                        "\$if(gv(focus_mode), \"Focus\", \"Idle\")\$",
                                                        "\$if(gv(focus_mode), gv(accent), \"#201A1B1D\")\$",
                                                        "\$if(gv(focus_mode), \"#FFFFFF\", \"#1A1B1D\")\$",
                                                        TouchAction(TouchActionType.TOGGLE_GLOBAL, "focus_mode", label = "Toggle Focus"),
                                                    ),
                                                    pillButton("qc_vdn", "Vol-", "#201A1B1D", "#1A1B1D", TouchAction(TouchActionType.VOLUME_STEP, "down", label = "Volume Down")),
                                                    pillButton("qc_vup", "Vol+", "#1A1B1D", "#F7F5F0", TouchAction(TouchActionType.VOLUME_STEP, "up", label = "Volume Up")),
                                                ),
                                        ),
                                    ),
                            ),
                        ),
                ),
        )

    private fun pillButton(id: String, label: String, bg: String, fg: String, touch: TouchAction): WidgetLayer.OverlapGroup =
        WidgetLayer.OverlapGroup(
            id = id,
            name = label,
            transform = LayerTransform(width = SizeSpec.Fixed(64f), height = SizeSpec.Fixed(28f)),
            touch = touch,
            children =
                listOf(
                    WidgetLayer.ShapeLayer(
                        id = "${id}_bg",
                        name = "Pill Bg",
                        transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                        kind = ShapeKind.ROUND_RECT,
                        cornerRadiusDp = 14f,
                        fill = FillSpec(FillMode.SOLID, bg),
                    ),
                    WidgetLayer.TextLayer(
                        id = "${id}_txt",
                        name = "Pill Text",
                        transform = LayerTransform(anchor = Anchor.CENTER),
                        text = label,
                        sizeSp = 11.5f,
                        weight = 600,
                        color = fg,
                        align = TextAlignMode.CENTER,
                    ),
                ),
        )

    /** Interactive 3-page Smart Stack cycling Activity ($hc$), Screen Time ($ut$), and Bluetooth ($bt$). */
    fun smartStackHub(): WidgetDocument =
        WidgetDocument(
            id = "preset_smart_stack_hub",
            name = "Smart Stack Hub",
            author = "Alloy Curated",
            description = "Tap to cycle 3 live pages: Activity & Steps, Digital Wellbeing Screen Time, and Bluetooth Accessory Batteries.",
            category = "Productivity",
            designWidthDp = 328f,
            designHeightDp = 156f,
            background =
                WidgetBackground(
                    fill = FillSpec(FillMode.SOLID, "#FFFFFF"),
                    stroke = StrokeSpec(1f, "#E2E8F0"),
                    cornerRadiusDp = 24f,
                    paddingDp = 16f,
                ),
            globals =
                listOf(
                    GlobalVar("page", GlobalType.LIST, "Active Page", "Activity", options = listOf("Activity", "Screen", "Devices")),
                    GlobalVar("accent", GlobalType.COLOR, "Accent Color", "#2563EB"),
                ),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.StackGroup(
                                id = "ss_col",
                                name = "Stack Column",
                                transform = LayerTransform(anchor = Anchor.TOP_LEFT, width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                orientation = StackOrientation.VERTICAL,
                                align = CrossAlign.START,
                                distribute = StackDistribute.SPACE_BETWEEN,
                                gapDp = 8f,
                                children =
                                    listOf(
                                        WidgetLayer.StackGroup(
                                            id = "ss_hdr",
                                            name = "Header Row",
                                            transform = LayerTransform(width = SizeSpec.MatchParent),
                                            orientation = StackOrientation.HORIZONTAL,
                                            align = CrossAlign.CENTER,
                                            distribute = StackDistribute.SPACE_BETWEEN,
                                            children =
                                                listOf(
                                                    WidgetLayer.TextLayer(
                                                        id = "ss_kicker",
                                                        name = "Page Title",
                                                        text = "\$if(gv(page)==\"Activity\", \"ACTIVITY & HEALTH\", gv(page)==\"Screen\", \"SCREEN TIME\", \"BLUETOOTH POWER\")\$",
                                                        sizeSp = 10.5f,
                                                        weight = 700,
                                                        letterSpacing = 0.08f,
                                                        color = "\$gv(accent)\$",
                                                    ),
                                                    pillButton(
                                                        "ss_next",
                                                        "\$gv(page)\$ ›",
                                                        "#EFF6FF",
                                                        "\$gv(accent)\$",
                                                        TouchAction(TouchActionType.CYCLE_GLOBAL, "page", label = "Next Stack Page"),
                                                    ),
                                                ),
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "ss_hero",
                                            name = "Hero Metric",
                                            text =
                                                "\$if(gv(page)==\"Activity\", hc(steps) + \" steps\", gv(page)==\"Screen\", ut(total), bt(summary))\$",
                                            sizeSp = 28f,
                                            weight = 800,
                                            color = "#121417",
                                            fitWidth = true,
                                        ),
                                        WidgetLayer.TextLayer(
                                            id = "ss_sub",
                                            name = "Detail Line",
                                            text =
                                                "\$if(gv(page)==\"Activity\", hc(pct) + \"% of \" + hc(goal) + \" · \" + hc(cal) + \" kcal · Sleep \" + hc(sleep), gv(page)==\"Screen\", ut(pickups) + \" pickups · Top: \" + if(ut(app, 0)!=\"\", ut(app, 0) + \" \" + ut(app_time, 0), \"Enable Usage Access\"), \"Phone \" + bi(level) + \"% · \" + bt(count) + \" BT connected\")\$",
                                            sizeSp = 12f,
                                            color = "#5A6270",
                                            maxLines = 2,
                                        ),
                                        WidgetLayer.ProgressLayer(
                                            id = "ss_prog",
                                            name = "Metric Bar",
                                            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(6f)),
                                            kind = ProgressKind.LINEAR,
                                            value = "\$if(gv(page)==\"Activity\", hc(pct), gv(page)==\"Screen\", mu(min, 100, ut(mins) * 100 / 240), if(bt(bat, 0)!=\"\", bt(bat, 0), bi(level)))\$",
                                            min = "0",
                                            max = "100",
                                            thicknessDp = 6f,
                                            fillColor = "\$gv(accent)\$",
                                            trackColor = "#E6E9F0",
                                        ),
                                    ),
                            ),
                        ),
                ),
            rootTouch = TouchAction(TouchActionType.CYCLE_GLOBAL, "page", label = "Cycle Smart Stack"),
        )
}
