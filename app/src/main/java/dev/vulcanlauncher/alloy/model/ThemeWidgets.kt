package dev.vulcanlauncher.alloy.model

import kotlin.math.roundToInt

/** Turn set controls into ordinary, independently editable native widgets. */
object ThemeWidgets {
    private fun ink(palette: String, fraction: Double): String {
        val accent = ThemeCodec.palettes.getValue(palette).first()
        val base = "#201724"
        return "#" + listOf(1, 3, 5).joinToString("") { i ->
            val a = accent.substring(i, i + 2).toInt(16)
            val b = base.substring(i, i + 2).toInt(16)
            (a * fraction + b * (1 - fraction)).roundToInt().toString(16).padStart(2, '0')
        }
    }

    private fun background(color: String) =
        WidgetBackground(fill = FillSpec(color = color), cornerRadiusDp = 24f, stroke = StrokeSpec(), paddingDp = 0f)

    fun clock(t: AlloyTheme): WidgetDocument {
        val color = ink(t.clockPalette ?: t.palette, .36)
        val layers = buildList {
            add(WidgetLayer.TextLayer(
                name = "Date", text = "\$df(\"EEEE, MMMM d\")\$", color = color,
                sizeSp = 14f, weight = 600, caseMode = TextCaseMode.UPPER,
                transform = LayerTransform(yDp = "-58", width = SizeSpec.Fixed(312f)),
                align = TextAlignMode.CENTER, fitWidth = true,
            ))
            add(WidgetLayer.TextLayer(
                name = "Time", text = if (t.hours == 0) "\$df(\"HH:mm\")\$" else "\$df(\"h:mm a\")\$",
                fontFamily = if (t.widget == 0) "serif" else "sans",
                color = color, sizeSp = if (t.hours == 0) 78f else 58f, weight = if (t.widget == 2) 800 else 500,
                transform = LayerTransform(width = SizeSpec.Fixed(312f), yDp = if (t.weather == 0) "0" else "10"),
                align = TextAlignMode.CENTER, fitWidth = true,
            ))
            if (t.weather == 0) add(WidgetLayer.TextLayer(
                name = "Weather",
                text = "\$if(wi(cond)=\"Offline\", \"\", wi(temp) + \"° · \" + wi(cond))\$",
                color = color, sizeSp = 15f, weight = 500, align = TextAlignMode.CENTER,
                transform = LayerTransform(yDp = "59", width = SizeSpec.Fixed(312f)),
            ))
        }
        return WidgetDocument(
            name = "${t.name} · Clock", category = "Clock", designWidthDp = 336f, designHeightDp = 168f,
            background = background(if (t.widget == 1) "#EDFFFAF0" else "#00000000"),
            root = WidgetLayer.OverlapGroup(id = "root", children = layers),
            rootTouch = TouchAction(TouchActionType.OPEN_CLOCK, label = "Open clock"),
        )
    }

    fun music(t: AlloyTheme): WidgetDocument {
        val accent = ink(t.musicPalette ?: t.palette, .55)
        val alpha = (t.opacity * 2.55).roundToInt().toString(16).padStart(2, '0')
        val start = if (t.player == 0) 86 else 20
        val toggle = TouchAction(TouchActionType.MEDIA, "toggle", label = "Play or pause")
        val layers = buildList {
            if (t.player == 0) add(WidgetLayer.ImageLayer(
                name = "Artwork", source = "\$mi(cover)\$",
                transform = LayerTransform(anchor = Anchor.CENTER_LEFT, xDp = "14", width = SizeSpec.Fixed(58f), height = SizeSpec.Fixed(58f)),
            ))
            fun label(name: String, text: String, y: Int, size: Float, weight: Int) {
                add(WidgetLayer.TextLayer(
                    name = name, text = text, sizeSp = size, weight = weight, color = accent,
                    transform = LayerTransform(anchor = Anchor.CENTER_LEFT, xDp = start.toString(), yDp = y.toString(),
                        width = SizeSpec.Fixed(260f - start)),
                ))
            }
            label("Title", "\$if(mi(title)=\"\", \"No music playing\", mi(title))\$", -11, 17f, 700)
            label("Artist", "\$mi(artist)\$", 12, 14f, 400)
            add(WidgetLayer.IconLayer(
                name = "Playback", icon = "\$mi(icon)\$", touch = toggle, color = accent,
                transform = LayerTransform(anchor = Anchor.CENTER_RIGHT, xDp = "-18", width = SizeSpec.Fixed(38f), height = SizeSpec.Fixed(38f)),
            ))
        }
        return WidgetDocument(
            name = "${t.name} · Music", category = "Music", designWidthDp = 336f, designHeightDp = 92f,
            background = background("#${alpha}fffdf3"),
            root = WidgetLayer.OverlapGroup(id = "root", children = layers), rootTouch = toggle,
        )
    }
}
