package dev.vulcanlauncher.alloy.model

import java.util.Locale
import org.json.JSONObject

/**
 * Converts legacy `vulcan-card-1` JSON templates (such as those in `vulcan-addons`) into fully editable
 * `WidgetDocument` layer trees so community presets continue working seamlessly in Alloy.
 */
object VulcanCardImporter {
    private val HEX_COLOR_RE = Regex("^#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$")

    private fun validHexColor(raw: String?, fallback: String): String {
        val s = raw?.trim().orEmpty()
        if (!HEX_COLOR_RE.matches(s)) return fallback
        return if (s.startsWith("#")) s else "#$s"
    }

    fun importLegacyCard(root: JSONObject): CodecResult<WidgetDocument> {
        val blocks = root.optJSONArray("blocks")
        if (blocks == null || blocks.length() == 0) return CodecResult.Error("missing_blocks")
        val id = sanitizeId(root.optString("id")).ifEmpty { newLayerId("card") }
        val name = sanitizeInline(root.optString("name"), 48).ifEmpty { id }
        val sizeParts = root.optString("size", "4x2").lowercase(Locale.US).split('x')
        val cols = sizeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(2, 6) ?: 4
        val rows = sizeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 6) ?: 2
        val designW = (cols * 78f).coerceIn(156f, 420f)
        val designH = (rows * 78f).coerceIn(78f, 360f)

        val colorsObj = root.optJSONObject("colors")
        val bgHex = validHexColor(colorsObj?.optString("bg"), "#F7F5F0")
        val fgHex = validHexColor(colorsObj?.optString("text"), "#1A1B1D")
        val accentHex = validHexColor(colorsObj?.optString("accent"), "#E8721C")
        val subHex = "#99" + fgHex.removePrefix("#").takeLast(6)

        val globals = ArrayList<GlobalVar>()
        root.optJSONObject("params")?.let { paramsObj ->
            val keys = paramsObj.keys()
            while (keys.hasNext() && globals.size < VWGT_MAX_GLOBALS) {
                val rawKey = keys.next()
                val key = sanitizeId(rawKey)
                if (key.isEmpty()) continue
                val def = paramsObj.optJSONObject(rawKey) ?: continue
                val type =
                    when (def.optString("type").lowercase(Locale.US)) {
                        "toggle" -> GlobalType.SWITCH
                        "int" -> GlobalType.NUMBER
                        "choice" -> GlobalType.LIST
                        "tz" -> GlobalType.TIMEZONE
                        else -> GlobalType.TEXT
                    }
                val opts = ArrayList<String>()
                def.optJSONArray("options")?.let { arr ->
                    for (i in 0 until minOf(arr.length(), 24)) opts += arr.optString(i).take(128)
                }
                globals +=
                    GlobalVar(
                        name = key,
                        type = type,
                        label = sanitizeInline(def.optString("label"), 32).ifEmpty { key },
                        value = def.opt("default")?.toString()?.take(512).orEmpty(),
                        options = opts,
                        min = optFiniteDouble(def, "min", 0.0).toFloat(),
                        max = optFiniteDouble(def, "max", 1000.0).toFloat(),
                    )
            }
        }

        val convertedLayers = ArrayList<WidgetLayer>()
        val layerCount = intArrayOf(1) // root OverlapGroup counts as 1

        fun budgetFor(n: Int): Boolean {
            if (layerCount[0] + n > VWGT_MAX_LAYERS) return false
            layerCount[0] += n
            return true
        }

        for (i in 0 until minOf(blocks.length(), 8)) {
            val b = blocks.optJSONObject(i) ?: continue
            val whenExpr = b.optString("when").trim().ifEmpty { "1" }
            when (b.optString("type").lowercase(Locale.US)) {
                "ring" -> {
                    if (!budgetFor(5)) continue
                    val ringSize = minOf(designW, designH) - 24f
                    val group =
                        WidgetLayer.OverlapGroup(
                            name = "Ring",
                            transform =
                                LayerTransform(
                                    anchor = Anchor.CENTER,
                                    width = SizeSpec.Fixed(ringSize),
                                    height = SizeSpec.Fixed(ringSize),
                                    visible = whenExpr,
                                ),
                            children =
                                listOfNotNull(
                                    WidgetLayer.ProgressLayer(
                                        name = "Ring Arc",
                                        transform =
                                            LayerTransform(
                                                anchor = Anchor.CENTER,
                                                width = SizeSpec.MatchParent,
                                                height = SizeSpec.MatchParent,
                                            ),
                                        kind = ProgressKind.RING,
                                        value = b.optString("value", "50"),
                                        thicknessDp = 9f,
                                        fillColor = accentHex,
                                        trackColor = "#241A1B1D",
                                    ),
                                    b.optString("label").takeIf { it.isNotEmpty() }?.let { lbl ->
                                        WidgetLayer.TextLayer(
                                            name = "Label",
                                            transform = LayerTransform(anchor = Anchor.CENTER, yDp = "-26"),
                                            text = lbl,
                                            sizeSp = 10f,
                                            weight = 600,
                                            letterSpacing = 0.12f,
                                            caseMode = TextCaseMode.UPPER,
                                            color = subHex,
                                            align = TextAlignMode.CENTER,
                                        )
                                    },
                                    WidgetLayer.TextLayer(
                                        name = "Value",
                                        transform = LayerTransform(anchor = Anchor.CENTER),
                                        text = b.optString("text", b.optString("value", "")),
                                        sizeSp = 28f,
                                        weight = 300,
                                        color = fgHex,
                                        align = TextAlignMode.CENTER,
                                    ),
                                    b.optString("subtext").takeIf { it.isNotEmpty() }?.let { sub ->
                                        WidgetLayer.TextLayer(
                                            name = "Subtext",
                                            transform = LayerTransform(anchor = Anchor.CENTER, yDp = "28"),
                                            text = sub,
                                            sizeSp = 10.5f,
                                            weight = 500,
                                            color = subHex,
                                            align = TextAlignMode.CENTER,
                                        )
                                    },
                                ),
                        )
                    convertedLayers += group
                }
                "clock" -> {
                    if (!budgetFor(1)) continue
                    val dialSize = minOf(designW, designH) - 20f
                    convertedLayers +=
                        WidgetLayer.ClockLayer(
                            name = "Analog Clock",
                            transform =
                                LayerTransform(
                                    anchor = Anchor.CENTER,
                                    width = SizeSpec.Fixed(dialSize),
                                    height = SizeSpec.Fixed(dialSize),
                                    visible = whenExpr,
                                ),
                            style = ClockStyle.BRAUN,
                            brandLabel = b.optString("label", "VULCAN"),
                            showDate = b.optString("showDate", "true") != "false",
                            tickColor = fgHex,
                            handColor = fgHex,
                            accentColor = accentHex,
                        )
                }
                "hero" -> {
                    if (!budgetFor(5)) continue
                    val items = ArrayList<WidgetLayer>()
                    b.optString("label").takeIf { it.isNotEmpty() }?.let {
                        items +=
                            WidgetLayer.TextLayer(
                                name = "Hero Label",
                                text = it,
                                sizeSp = 10.5f,
                                weight = 600,
                                letterSpacing = 0.12f,
                                caseMode = TextCaseMode.UPPER,
                                color = subHex,
                            )
                    }
                    items +=
                        WidgetLayer.TextLayer(
                            name = "Hero Value",
                            text = b.optString("value", ""),
                            sizeSp = 34f,
                            weight = 300,
                            color = fgHex,
                        )
                    b.optString("detail").takeIf { it.isNotEmpty() }?.let {
                        items +=
                            WidgetLayer.TextLayer(
                                name = "Hero Detail",
                                text = it,
                                sizeSp = 12f,
                                color = subHex,
                            )
                    }
                    b.opt("progress")?.toString()?.takeIf { it.isNotEmpty() && it != "null" }?.let { prog ->
                        items +=
                            WidgetLayer.ProgressLayer(
                                name = "Hero Progress",
                                transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(6f)),
                                kind = ProgressKind.LINEAR,
                                value = prog,
                                thicknessDp = 6f,
                                fillColor = accentHex,
                                trackColor = "#241A1B1D",
                            )
                    }
                    convertedLayers +=
                        WidgetLayer.StackGroup(
                            name = "Hero",
                            transform = LayerTransform(width = SizeSpec.MatchParent, visible = whenExpr),
                            orientation = StackOrientation.VERTICAL,
                            align = CrossAlign.START,
                            gapDp = 4f,
                            children = items,
                        )
                }
                "dots" -> {
                    if (!budgetFor(1)) continue
                    val labels = ArrayList<String>()
                    b.optJSONArray("labels")?.let { arr ->
                        for (j in 0 until minOf(arr.length(), 24)) labels += arr.optString(j).take(64)
                    }
                    convertedLayers +=
                        WidgetLayer.ProgressLayer(
                            name = "Dots",
                            transform =
                                LayerTransform(
                                    width = SizeSpec.MatchParent,
                                    height = SizeSpec.Fixed(26f),
                                    visible = whenExpr,
                                ),
                            kind = ProgressKind.DOTS,
                            fillColor = accentHex,
                            trackColor = "#261A1B1D",
                            dotSeries = b.optString("source", "year.months"),
                            dotLabels = labels,
                        )
                }
                "columns" -> {
                    val colLayers = ArrayList<WidgetLayer>()
                    b.optJSONArray("items")?.let { arr ->
                        for (j in 0 until arr.length()) {
                            if (!budgetFor(4)) break
                            val c = arr.optJSONObject(j) ?: continue
                            val colKids = ArrayList<WidgetLayer>()
                            c.optString("label").takeIf { it.isNotEmpty() }?.let {
                                colKids +=
                                    WidgetLayer.TextLayer(
                                        name = "Col Label",
                                        text = it,
                                        sizeSp = 10f,
                                        weight = 600,
                                        caseMode = TextCaseMode.UPPER,
                                        color = subHex,
                                        align = TextAlignMode.CENTER,
                                    )
                            }
                            c.optString("symbol").takeIf { it.isNotEmpty() }?.let {
                                colKids +=
                                    WidgetLayer.IconLayer(
                                        name = "Col Icon",
                                        transform = LayerTransform(width = SizeSpec.Fixed(18f), height = SizeSpec.Fixed(18f)),
                                        icon = it,
                                        color = accentHex,
                                    )
                            }
                            c.optString("value").takeIf { it.isNotEmpty() }?.let {
                                colKids +=
                                    WidgetLayer.TextLayer(
                                        name = "Col Value",
                                        text = it,
                                        sizeSp = 13.5f,
                                        weight = 600,
                                        color = fgHex,
                                        align = TextAlignMode.CENTER,
                                    )
                            }
                            colLayers +=
                                WidgetLayer.StackGroup(
                                    name = "Column ${j + 1}",
                                    orientation = StackOrientation.VERTICAL,
                                    align = CrossAlign.CENTER,
                                    gapDp = 3f,
                                    children = colKids,
                                )
                        }
                    }
                    if (colLayers.isNotEmpty() && budgetFor(1)) {
                        convertedLayers +=
                            WidgetLayer.StackGroup(
                                name = "Columns",
                                transform = LayerTransform(width = SizeSpec.MatchParent, visible = whenExpr),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                distribute = StackDistribute.EQUAL,
                                gapDp = 6f,
                                children = colLayers,
                            )
                    }
                }
                "sparkline" -> {
                    if (!budgetFor(1)) continue
                    val bars = b.optString("style").equals("bars", ignoreCase = true)
                    convertedLayers +=
                        WidgetLayer.ChartLayer(
                            name = "Sparkline",
                            transform =
                                LayerTransform(
                                    width = SizeSpec.MatchParent,
                                    height = SizeSpec.Fixed(40f),
                                    visible = whenExpr,
                                ),
                            kind = if (bars) ChartKind.BARS else ChartKind.AREA,
                            source = b.optString("source", "battery.history"),
                            strokeColor = fgHex,
                            accentColor = accentHex,
                            minLabel = b.optString("minLabel", ""),
                            maxLabel = b.optString("maxLabel", ""),
                        )
                }
                "chips" -> {
                    val chipLayers = ArrayList<WidgetLayer>()
                    b.optJSONArray("items")?.let { arr ->
                        for (j in 0 until arr.length()) {
                            if (!budgetFor(3)) break
                            val c = arr.optJSONObject(j) ?: continue
                            val act = parseLegacyAction(c.optString("actionId"), c.optString("copyText"))
                            chipLayers +=
                                WidgetLayer.OverlapGroup(
                                    name = c.optString("label", "Action"),
                                    transform =
                                        LayerTransform(
                                            width = SizeSpec.Fixed(84f),
                                            height = SizeSpec.Fixed(30f),
                                        ),
                                    touch = act,
                                    children =
                                        listOf(
                                            WidgetLayer.ShapeLayer(
                                                name = "Chip Bg",
                                                transform =
                                                    LayerTransform(
                                                        width = SizeSpec.MatchParent,
                                                        height = SizeSpec.MatchParent,
                                                    ),
                                                kind = ShapeKind.ROUND_RECT,
                                                cornerRadiusDp = 15f,
                                                fill = FillSpec(FillMode.SOLID, "#1A1A1B1D"),
                                            ),
                                            WidgetLayer.TextLayer(
                                                name = "Chip Label",
                                                transform = LayerTransform(anchor = Anchor.CENTER),
                                                text = c.optString("label", ""),
                                                sizeSp = 11.5f,
                                                weight = 600,
                                                color = fgHex,
                                                align = TextAlignMode.CENTER,
                                            ),
                                        ),
                                )
                        }
                    }
                    if (chipLayers.isNotEmpty() && budgetFor(1)) {
                        convertedLayers +=
                            WidgetLayer.StackGroup(
                                name = "Actions",
                                transform = LayerTransform(width = SizeSpec.MatchParent, visible = whenExpr),
                                orientation = StackOrientation.HORIZONTAL,
                                align = CrossAlign.CENTER,
                                gapDp = 8f,
                                children = chipLayers,
                            )
                    }
                }
            }
        }

        val rootChildren =
            if (convertedLayers.size == 1 && (convertedLayers[0] is WidgetLayer.ClockLayer || convertedLayers[0] is WidgetLayer.OverlapGroup)) {
                convertedLayers
            } else if (budgetFor(1)) {
                listOf(
                    WidgetLayer.StackGroup(
                        name = "Card Stack",
                        transform =
                            LayerTransform(
                                anchor = Anchor.CENTER,
                                width = SizeSpec.MatchParent,
                                height = SizeSpec.WrapContent,
                            ),
                        orientation = StackOrientation.VERTICAL,
                        align = CrossAlign.START,
                        gapDp = 8f,
                        children = convertedLayers,
                    ),
                )
            } else {
                convertedLayers
            }

        return CodecResult.Ok(
            WidgetDocument(
                id = id,
                name = name,
                category = "Imported",
                designWidthDp = designW,
                designHeightDp = designH,
                scaleMode = ScaleMode.FIT,
                background =
                    WidgetBackground(
                        fill = FillSpec(FillMode.SOLID, bgHex),
                        cornerRadiusDp = 24f,
                        stroke = StrokeSpec(1f, "#221A1B1D"),
                        paddingDp = 14f,
                    ),
                globals = globals,
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                        children = rootChildren,
                    ),
                rootTouch = parseLegacyAction(root.optString("tap"), ""),
            ),
        )
    }

    private fun parseLegacyAction(raw: String, copyText: String): TouchAction {
        if (copyText.isNotEmpty()) return TouchAction(TouchActionType.COPY_TEXT, copyText)
        return when {
            raw.startsWith("counter:") -> {
                val p = raw.removePrefix("counter:").split(':')
                val key = p.getOrNull(0).orEmpty()
                val op = p.getOrNull(1).orEmpty()
                if (op == "reset") TouchAction(TouchActionType.COUNTER_RESET, key)
                else TouchAction(TouchActionType.COUNTER_STEP, key, op.ifEmpty { "1" })
            }
            raw.startsWith("timer:") -> {
                val p = raw.removePrefix("timer:").split(':')
                val key = p.getOrNull(0).orEmpty()
                val op = p.getOrNull(1).orEmpty()
                if (op == "reset") TouchAction(TouchActionType.TIMER_RESET, key)
                else TouchAction(TouchActionType.TIMER_TOGGLE, key, p.getOrNull(2) ?: "25")
            }
            raw.startsWith("media:") -> TouchAction(TouchActionType.MEDIA, raw.removePrefix("media:"))
            raw.startsWith("copy:") -> TouchAction(TouchActionType.COPY_TEXT, raw.removePrefix("copy:"))
            else -> TouchAction(TouchActionType.OPEN_EDITOR)
        }
    }
}
