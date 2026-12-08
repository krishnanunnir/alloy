package dev.vulcanlauncher.widgets.data

import dev.vulcanlauncher.widgets.model.Anchor
import dev.vulcanlauncher.widgets.model.ChartKind
import dev.vulcanlauncher.widgets.model.ClockStyle
import dev.vulcanlauncher.widgets.model.CrossAlign
import dev.vulcanlauncher.widgets.model.FillMode
import dev.vulcanlauncher.widgets.model.FillSpec
import dev.vulcanlauncher.widgets.model.GlobalType
import dev.vulcanlauncher.widgets.model.GlobalVar
import dev.vulcanlauncher.widgets.model.ImageMask
import dev.vulcanlauncher.widgets.model.LayerTransform
import dev.vulcanlauncher.widgets.model.ProgressKind
import dev.vulcanlauncher.widgets.model.ShapeKind
import dev.vulcanlauncher.widgets.model.SizeSpec
import dev.vulcanlauncher.widgets.model.StackDistribute
import dev.vulcanlauncher.widgets.model.StackOrientation
import dev.vulcanlauncher.widgets.model.StrokeSpec
import dev.vulcanlauncher.widgets.model.TextAlignMode
import dev.vulcanlauncher.widgets.model.TextCaseMode
import dev.vulcanlauncher.widgets.model.TouchAction
import dev.vulcanlauncher.widgets.model.TouchActionType
import dev.vulcanlauncher.widgets.model.WidgetBackground
import dev.vulcanlauncher.widgets.model.WidgetDocument
import dev.vulcanlauncher.widgets.model.WidgetLayer

/** Eight curated KWGT-grade starter presets demonstrating offline telemetry, weather, media, and interactive widgets. */
object BuiltinPresets {
    val ALL: List<WidgetDocument> by lazy {
        listOf(
            braunClock(),
            weatherBento(),
            batteryRing(),
            nowPlayingVinyl(),
            yearProgress(),
            worldClocks(),
            focusAndHabits(),
            systemPulse(),
        )
    }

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
}
