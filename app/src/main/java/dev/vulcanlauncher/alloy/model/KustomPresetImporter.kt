package dev.vulcanlauncher.alloy.model

import java.util.Base64
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure-JVM importer for Kustom `.kwgt` / `.klwp` `preset.json` files into native `vwgt-2` [WidgetDocument].
 *
 * Maps Kustom's coordinate space, globals, module tree (`TextModule`, `ShapeModule`, `ProgressModule`,
 * `OverlapLayerModule`, `StackLayerModule`, `KomponentModule`, `BitmapModule`, `FontIconModule`),
 * formula overrides (`internal_formulas`), touch actions (`internal_events`), and KLWP animations
 * (`internal_animations`) while enforcing Alloy depth and node caps.
 */
object KustomPresetImporter {
    fun isKustomPreset(obj: JSONObject): Boolean =
        obj.has("preset_root") || (obj.has("preset_info") && obj.has("internal_type"))

    private class BundledFontCatalog(bundledFonts: Map<String, ByteArray>) {
        data class Entry(val family: String, val bytes: ByteArray)

        private val byFamily = LinkedHashMap<String, Entry>()
        private val lookup = LinkedHashMap<String, Entry>()
        private val used = LinkedHashSet<String>()

        init {
            for ((rawName, bytes) in bundledFonts) {
                if (bytes.isEmpty() || bytes.size > VWGT_MAX_FONT_BYTES) continue
                val fileName = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
                if (fileName.isEmpty()) continue
                val stem = fileName.substringBeforeLast('.', fileName)
                val family = sanitizeFontFamily(stem)
                if (family.isEmpty()) continue
                val entry = byFamily.getOrPut(family) { Entry(family, bytes) }
                lookup.putIfAbsent(fileName.lowercase(Locale.US), entry)
                lookup.putIfAbsent(stem.lowercase(Locale.US), entry)
                lookup.putIfAbsent(family.lowercase(Locale.US), entry)
            }
        }

        fun resolve(raw: String): String? {
            if (raw.isBlank() || byFamily.isEmpty()) return null
            val trimmed = raw.trim()
            val fileName = trimmed.substringAfterLast('/').substringAfterLast('\\').trim()
            val stem = fileName.substringBeforeLast('.', fileName)
            val hit =
                lookup[fileName.lowercase(Locale.US)]
                    ?: lookup[stem.lowercase(Locale.US)]
                    ?: lookup[sanitizeFontFamily(stem).lowercase(Locale.US)]
                    ?: return null
            used += hit.family
            return hit.family
        }

        fun toEmbeddedFonts(): Map<String, String> {
            if (byFamily.isEmpty()) return emptyMap()
            val ordered = ArrayList<Entry>(byFamily.size)
            for (fam in used) byFamily[fam]?.let { ordered += it }
            for ((fam, entry) in byFamily) {
                if (fam !in used) ordered += entry
            }
            val out = LinkedHashMap<String, String>()
            var totalBytes = 0
            for (entry in ordered) {
                if (out.size >= VWGT_MAX_FONTS) break
                if (entry.bytes.size > VWGT_MAX_FONT_BYTES) continue
                if (totalBytes + entry.bytes.size > VWGT_MAX_TOTAL_FONT_BYTES) continue
                totalBytes += entry.bytes.size
                out[entry.family] = Base64.getEncoder().encodeToString(entry.bytes)
            }
            return out
        }
    }

    fun importPresetJson(
        obj: JSONObject,
        bundledAssetMap: Map<String, String> = emptyMap(),
        bundledFonts: Map<String, ByteArray> = emptyMap(),
    ): CodecResult<WidgetDocument> {
        val info = obj.optJSONObject("preset_info") ?: JSONObject()
        val rootObj = obj.optJSONObject("preset_root") ?: return CodecResult.Error("missing_kustom_root")
        val fontCatalog = BundledFontCatalog(bundledFonts)

        val title = sanitizeInline(info.optString("title").ifBlank { info.optString("name") }, 48).ifEmpty { "Imported Kustom" }
        val author = sanitizeInline(info.optString("author"), 48)
        val desc = sanitizeInline(info.optString("description"), 160)

        val rawW = optFiniteDouble(info, "width", 720.0).toFloat().takeIf { it.isFinite() && it > 40f } ?: 720f
        val rawH = optFiniteDouble(info, "height", 360.0).toFloat().takeIf { it.isFinite() && it > 40f } ?: 360f
        val xScreens = info.optInt("xscreens", 1).coerceIn(1, 9)
        val isWallpaper = xScreens > 1 || (rawH / rawW >= 1.45f) || info.optString("type").equals("KLWP", true)

        val targetW = if (isWallpaper) 360f else 320f
        val scale = (targetW / rawW).coerceIn(0.2f, 2.0f)
        val targetH = (rawH * scale).coerceIn(60f, 1200f)

        val globals = parseGlobals(rootObj.optJSONObject("globals"), fontCatalog)
        val bgColor = normalizeKustomColor(rootObj.optString("background_color"), if (isWallpaper) "#0E1117" else "#00000000")
        val bgMode = if (bgColor.startsWith("#00") && bgColor.length == 9) FillMode.NONE else FillMode.SOLID

        val counter = intArrayOf(0)
        val children = parseChildren(rootObj.optJSONArray("viewgroup_items"), scale, depth = 1, count = counter, bundledAssetMap = bundledAssetMap, fontCatalog = fontCatalog)

        val rootTouch = parseTouchEvents(rootObj.optJSONArray("internal_events"))
        val rootGroup =
            WidgetLayer.OverlapGroup(
                id = "root",
                name = "Root",
                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                children = children,
            )

        val doc =
            WidgetDocument(
                version = VWGT_SCHEMA_VERSION,
                id = sanitizeId("kw_${title}").ifEmpty { newLayerId("kw") },
                name = title,
                author = author,
                description = desc.ifEmpty { if (isWallpaper) "Imported from KLWP" else "Imported from KWGT" },
                category = if (isWallpaper) "Wallpaper" else "Imported",
                kind = if (isWallpaper) DocumentKind.WALLPAPER else DocumentKind.WIDGET,
                screenCount = if (isWallpaper) xScreens.coerceAtLeast(1) else 1,
                defaultScreen = if (isWallpaper && xScreens >= 3) (xScreens + 1) / 2 else 1,
                designWidthDp = targetW,
                designHeightDp = targetH,
                scaleMode = if (isWallpaper) ScaleMode.FILL else ScaleMode.FIT,
                background =
                    WidgetBackground(
                        fill = FillSpec(mode = bgMode, color = bgColor),
                        cornerRadiusDp = if (isWallpaper) 0f else 20f,
                    ),
                globals = globals,
                fonts = fontCatalog.toEmbeddedFonts(),
                root = rootGroup,
                rootTouch = rootTouch,
            )
        return CodecResult.Ok(doc)
    }

    private fun parseGlobals(obj: JSONObject?, fontCatalog: BundledFontCatalog): List<GlobalVar> {
        if (obj == null) return emptyList()
        val out = ArrayList<GlobalVar>()
        val keys = obj.keys()
        while (keys.hasNext() && out.size < VWGT_MAX_GLOBALS) {
            val rawKey = keys.next()
            val g = obj.optJSONObject(rawKey) ?: continue
            val name = sanitizeId(g.optString("index").ifBlank { rawKey })
            if (name.isEmpty()) continue
            val label = sanitizeInline(g.optString("title").ifBlank { rawKey }, 32).ifEmpty { name }
            val kType = g.optString("type", "TEXT").uppercase(Locale.US)
            val rawVal = g.opt("value")?.toString().orEmpty().take(512)
            val type =
                when (kType) {
                    "COLOR" -> GlobalType.COLOR
                    "SWITCH" -> GlobalType.SWITCH
                    "NUMBER" -> GlobalType.NUMBER
                    "LIST" -> GlobalType.LIST
                    "FONT" -> GlobalType.FONT
                    "BITMAP" -> GlobalType.IMAGE
                    else -> GlobalType.TEXT
                }
            val value =
                when (type) {
                    GlobalType.COLOR -> normalizeKustomColor(rawVal, "#2563EB")
                    GlobalType.SWITCH -> if (rawVal == "1" || rawVal.equals("true", true)) "true" else "false"
                    GlobalType.FONT -> fontCatalog.resolve(rawVal) ?: rawVal.take(256)
                    else -> rawVal.take(256)
                }.take(512)
            val opts =
                g.optString("list_entries", "")
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .take(16)
            out +=
                GlobalVar(
                    name = name,
                    type = type,
                    label = label,
                    value = value,
                    options = opts,
                    min = optFiniteDouble(g, "number_min", 0.0).toFloat(),
                    max = optFiniteDouble(g, "number_max", 100.0).toFloat(),
                )
        }
        return out
    }

    private fun parseChildren(
        arr: JSONArray?,
        scale: Float,
        depth: Int,
        count: IntArray,
        bundledAssetMap: Map<String, String>,
        fontCatalog: BundledFontCatalog,
    ): List<WidgetLayer> {
        if (arr == null || depth > VWGT_MAX_DEPTH) return emptyList()
        val out = ArrayList<WidgetLayer>(arr.length())
        for (i in 0 until arr.length()) {
            if (count[0] >= VWGT_MAX_LAYERS) break
            val item = arr.optJSONObject(i) ?: continue
            parseModule(item, scale, depth, count, bundledAssetMap, fontCatalog)?.let { out += it }
        }
        return out
    }

    private fun parseModule(
        m: JSONObject,
        scale: Float,
        depth: Int,
        count: IntArray,
        bundledAssetMap: Map<String, String>,
        fontCatalog: BundledFontCatalog,
    ): WidgetLayer? {
        if (depth > VWGT_MAX_DEPTH || count[0] >= VWGT_MAX_LAYERS) return null
        count[0]++

        val type = m.optString("internal_type", "")
        val title = sanitizeInline(m.optString("internal_title"), 36)
        val formulas = m.optJSONObject("internal_formulas")
        val touch = parseTouchEvents(m.optJSONArray("internal_events"))
        val anims = parseAnimations(m.optJSONArray("internal_animations"), scale)

        val anchor = mapKustomAnchor(m.optString("position_anchor", "CENTER"))
        val xExpr =
            formulas?.optString("position_offset_x")?.takeIf { it.isNotBlank() }?.take(MAX_TRANSFORM_EXPR_CHARS)
                ?: formatDp(optFiniteDouble(m, "position_offset_x", 0.0).toFloat() * scale)
        val yExpr =
            formulas?.optString("position_offset_y")?.takeIf { it.isNotBlank() }?.take(MAX_TRANSFORM_EXPR_CHARS)
                ?: formatDp(optFiniteDouble(m, "position_offset_y", 0.0).toFloat() * scale)
        val rotExpr =
            formulas?.optString("text_rotate_offset")?.takeIf { it.isNotBlank() }?.take(MAX_TRANSFORM_EXPR_CHARS)
                ?: formulas?.optString("shape_rotate_offset")?.takeIf { it.isNotBlank() }?.take(MAX_TRANSFORM_EXPR_CHARS)
                ?: formatDp(
                    (optFiniteDouble(m, "text_rotate_offset", Double.NaN).takeIf { it.isFinite() }
                        ?: optFiniteDouble(m, "shape_rotate_offset", 0.0)).toFloat(),
                )
        val visExpr =
            formulas?.optString("config_visible")?.takeIf { it.isNotBlank() }?.take(MAX_TRANSFORM_EXPR_CHARS)
                ?: if (m.optString("config_visible", "ALWAYS").equals("NEVER", true) ||
                    m.optString("config_visible", "ALWAYS").equals("REMOVE", true)
                ) "0" else "1"

        val opacityExpr =
            formulas?.optString("paint_alpha")?.takeIf { it.isNotBlank() }?.take(MAX_TRANSFORM_EXPR_CHARS)
                ?: m.optInt("paint_alpha", 100).coerceIn(0, 100).toString()

        val baseTransform =
            LayerTransform(
                anchor = anchor,
                xDp = xExpr,
                yDp = yExpr,
                rotationDeg = rotExpr,
                opacity = opacityExpr,
                visible = visExpr,
                animations = anims,
            )

        return when (type) {
            "OverlapLayerModule" -> {
                val kids = parseChildren(m.optJSONArray("viewgroup_items"), scale, depth + 1, count, bundledAssetMap, fontCatalog)
                WidgetLayer.OverlapGroup(
                    id = newLayerId("ov"),
                    name = title.ifEmpty { "Overlap Group" },
                    transform = baseTransform.copy(width = SizeSpec.WrapContent, height = SizeSpec.WrapContent),
                    touch = touch,
                    children = kids,
                )
            }
            "StackLayerModule" -> {
                val stacking = m.optString("config_stacking", "VERTICAL_CENTER").uppercase(Locale.US)
                val orient = if (stacking.startsWith("HORIZONTAL")) StackOrientation.HORIZONTAL else StackOrientation.VERTICAL
                val align =
                    when {
                        stacking.endsWith("LEFT") || stacking.endsWith("TOP") -> CrossAlign.START
                        stacking.endsWith("RIGHT") || stacking.endsWith("BOTTOM") -> CrossAlign.END
                        else -> CrossAlign.CENTER
                    }
                val gap = (optFiniteDouble(m, "config_margin", 6.0).toFloat() * scale).coerceIn(0f, 64f)
                val kids = parseChildren(m.optJSONArray("viewgroup_items"), scale, depth + 1, count, bundledAssetMap, fontCatalog)
                WidgetLayer.StackGroup(
                    id = newLayerId("st"),
                    name = title.ifEmpty { "Stack Group" },
                    transform = baseTransform,
                    touch = touch,
                    orientation = orient,
                    align = align,
                    gapDp = gap,
                    children = kids,
                )
            }
            "KomponentModule" -> {
                val kGlobals = parseGlobals(m.optJSONObject("globals"), fontCatalog)
                val kids = parseChildren(m.optJSONArray("viewgroup_items"), scale, depth + 1, count, bundledAssetMap, fontCatalog)
                WidgetLayer.KomponentLayer(
                    id = newLayerId("km"),
                    name = title.ifEmpty { "Komponent" },
                    transform = baseTransform,
                    touch = touch,
                    globals = kGlobals,
                    children = kids,
                )
            }
            "TextModule", "CurvedTextModule" -> {
                val rawText = m.optString("text_expression", "").take(512)
                val sizeSp = (optFiniteDouble(m, "text_size", 24.0).toFloat() * scale).coerceIn(7f, 160f)
                val color =
                    formulas?.optString("paint_color")?.takeIf { it.isNotBlank() }
                        ?: normalizeKustomColor(m.optString("paint_color"), "#FFFFFF")
                val align =
                    when (m.optString("text_align", "LEFT").uppercase(Locale.US)) {
                        "CENTER" -> TextAlignMode.CENTER
                        "RIGHT" -> TextAlignMode.RIGHT
                        else -> TextAlignMode.LEFT
                    }
                val caseMode =
                    when (m.optString("text_filter", "").uppercase(Locale.US)) {
                        "UP" -> TextCaseMode.UPPER
                        "LOW" -> TextCaseMode.LOWER
                        "CAP" -> TextCaseMode.CAPITALIZE
                        else -> TextCaseMode.NONE
                    }
                val rawFont = formulas?.optString("text_family")?.takeIf { it.isNotBlank() } ?: m.optString("text_family")
                val fontKey =
                    if (rawFont.startsWith("$") || rawFont.contains("{{")) {
                        rawFont
                    } else {
                        fontCatalog.resolve(rawFont)
                            ?: resolveKustomAsset(rawFont, bundledAssetMap, defaultVal = mapKustomSystemFont(rawFont))
                    }
                val arcRad =
                    if (type == "CurvedTextModule") {
                        (optFiniteDouble(m, "text_rotate_radius", 80.0).toFloat() * scale).coerceIn(0f, 300f)
                    } else 0f
                val maxW = optFiniteDouble(m, "text_width", 0.0).toFloat() * scale
                val wSpec = if (maxW > 12f) SizeSpec.Fixed(maxW.coerceAtMost(1000f)) else SizeSpec.WrapContent
                val maxLines = m.optInt("text_lines", if (rawText.contains('\n')) 4 else 1).coerceIn(1, 12)
                WidgetLayer.TextLayer(
                    id = newLayerId("tx"),
                    name = title.ifEmpty { "Text" },
                    transform = baseTransform.copy(width = wSpec, height = SizeSpec.WrapContent),
                    touch = touch,
                    text = rawText,
                    fontFamily = fontKey,
                    sizeSp = sizeSp,
                    color = color,
                    align = align,
                    caseMode = caseMode,
                    maxLines = maxLines,
                    shadow = parseKustomShadow(m, scale),
                    arcRadiusDp = arcRad,
                )
            }
            "ShapeModule" -> {
                val kindRaw = m.optString("shape_type", "RECT").uppercase(Locale.US)
                val shapeKind =
                    when (kindRaw) {
                        "CIRCLE" -> ShapeKind.CIRCLE
                        "OVAL" -> ShapeKind.OVAL
                        "TRIANGLE", "RTRIANGLE" -> ShapeKind.TRIANGLE
                        "HEXAGON", "PENTAGON" -> ShapeKind.POLYGON
                        "ARC" -> ShapeKind.ARC
                        "SLICE" -> ShapeKind.PIE
                        "SQUARE", "RECT" ->
                            if (optFiniteDouble(m, "shape_corners", 0.0) > 0.5) ShapeKind.ROUND_RECT else ShapeKind.RECT
                        else -> ShapeKind.ROUND_RECT
                    }
                val wDp = (optFiniteDouble(m, "shape_width", 120.0).toFloat() * scale).coerceIn(2f, 1200f)
                val hRaw = optFiniteDouble(m, "shape_height", Double.NaN).takeIf { it.isFinite() } ?: optFiniteDouble(m, "shape_width", 120.0)
                val hDp =
                    if (kindRaw == "SQUARE" || kindRaw == "CIRCLE") wDp
                    else (hRaw.toFloat() * scale).coerceIn(2f, 1200f)
                val corners = (optFiniteDouble(m, "shape_corners", 0.0).toFloat() * scale).coerceIn(0f, 200f)
                val isStroke = m.optString("paint_style", "FILL").equals("STROKE", true)
                val mainColor =
                    formulas?.optString("paint_color")?.takeIf { it.isNotBlank() }
                        ?: normalizeKustomColor(m.optString("paint_color"), "#E5EAF2")
                val fill =
                    if (isStroke) {
                        FillSpec(FillMode.NONE, "#00000000")
                    } else {
                        parseKustomFill(m, mainColor)
                    }
                val stroke =
                    if (isStroke) {
                        StrokeSpec(
                            widthDp = (optFiniteDouble(m, "paint_stroke", 2.0).toFloat() * scale).coerceIn(0.5f, 32f),
                            color = mainColor,
                        )
                    } else {
                        StrokeSpec()
                    }
                val clipMode =
                    when (m.optString("fx_mask", "").uppercase(Locale.US)) {
                        "CLIP_NEXT" -> ClipMode.CLIP_NEXT
                        "CLIP_ALL" -> ClipMode.CLIP_ALL
                        else -> ClipMode.NORMAL
                    }
                WidgetLayer.ShapeLayer(
                    id = newLayerId("sh"),
                    name = title.ifEmpty { "Shape" },
                    transform = baseTransform.copy(width = SizeSpec.Fixed(wDp), height = SizeSpec.Fixed(hDp)),
                    touch = touch,
                    kind = shapeKind,
                    cornerRadiusDp = corners,
                    sides = if (kindRaw == "PENTAGON") 5 else 6,
                    fill = fill,
                    stroke = stroke,
                    shadow = parseKustomShadow(m, scale),
                    clipMode = clipMode,
                )
            }
            "ProgressModule" -> {
                val style = m.optString("progress_style", "LINEAR").uppercase(Locale.US)
                val mode = m.optString("progress_mode", "FLAT").uppercase(Locale.US)
                val pKind =
                    when {
                        style == "CIRCULAR" && mode == "SPLIT" -> ProgressKind.SEGMENTED_RING
                        style == "CIRCULAR" -> ProgressKind.RING
                        mode == "SPLIT" -> ProgressKind.SEGMENTED_BAR
                        else -> ProgressKind.LINEAR
                    }
                val progType = m.optString("progress_progress", "BATTERY").uppercase(Locale.US)
                val valueExpr =
                    formulas?.optString("progress_level")?.takeIf { it.isNotBlank() }
                        ?: when (progType) {
                            "BATTERY" -> "\$bi(level)\$"
                            "MUSIC" -> "\$mi(percent)\$"
                            "VOLUME" -> "\$si(vol)\$"
                            "TIME" -> "\$dp(day)\$"
                            else -> optFiniteDouble(m, "progress_level", 50.0).roundToInt().toString()
                        }
                val sizeDp = (optFiniteDouble(m, "progress_size", 180.0).toFloat() * scale).coerceIn(16f, 600f)
                val thickDp = (optFiniteDouble(m, "progress_height", 12.0).toFloat() * scale).coerceIn(2f, 48f)
                val wSpec = SizeSpec.Fixed(sizeDp)
                val hSpec = if (pKind == ProgressKind.RING || pKind == ProgressKind.SEGMENTED_RING) SizeSpec.Fixed(sizeDp) else SizeSpec.Fixed(thickDp)
                val fg = normalizeKustomColor(m.optString("color_fgcolor"), "#2563EB")
                val bg = normalizeKustomColor(m.optString("color_bgcolor"), "#33000000")
                WidgetLayer.ProgressLayer(
                    id = newLayerId("pr"),
                    name = title.ifEmpty { "Progress" },
                    transform = baseTransform.copy(width = wSpec, height = hSpec),
                    touch = touch,
                    kind = pKind,
                    value = valueExpr,
                    min = optFiniteDouble(m, "progress_min", 0.0).roundToInt().toString(),
                    max = optFiniteDouble(m, "progress_max", 100.0).roundToInt().toString(),
                    thicknessDp = thickDp,
                    segments = m.optInt("progress_count", 10).coerceIn(3, 36),
                    fillColor = fg,
                    trackColor = bg,
                )
            }
            "BitmapModule" -> {
                val wDp = (optFiniteDouble(m, "bitmap_width", 120.0).toFloat() * scale).coerceIn(8f, 1200f)
                val hRaw = optFiniteDouble(m, "bitmap_height", Double.NaN).takeIf { it.isFinite() } ?: optFiniteDouble(m, "bitmap_width", 120.0)
                val hDp = (hRaw.toFloat() * scale).coerceIn(8f, 1200f)
                val rawSrc = formulas?.optString("bitmap_bitmap")?.takeIf { it.isNotBlank() } ?: m.optString("bitmap_bitmap", "")
                val resolved = resolveKustomAsset(rawSrc, bundledAssetMap, defaultVal = rawSrc)
                val corners = (optFiniteDouble(m, "bitmap_corners", 0.0).toFloat() * scale).coerceIn(0f, 200f)
                WidgetLayer.ImageLayer(
                    id = newLayerId("im"),
                    name = title.ifEmpty { "Image" },
                    transform = baseTransform.copy(width = SizeSpec.Fixed(wDp), height = SizeSpec.Fixed(hDp)),
                    touch = touch,
                    source = resolved,
                    cornerRadiusDp = corners,
                    mask = if (corners > 0f) ImageMask.ROUND_RECT else ImageMask.NONE,
                )
            }
            "FontIconModule" -> {
                val sizeDp = (optFiniteDouble(m, "icon_size", 32.0).toFloat() * scale).coerceIn(10f, 160f)
                val glyph = m.optString("icon_glyph", "star").lowercase(Locale.US)
                val color = normalizeKustomColor(m.optString("paint_color"), "#FFFFFF")
                WidgetLayer.IconLayer(
                    id = newLayerId("ic"),
                    name = title.ifEmpty { "Icon" },
                    transform = baseTransform.copy(width = SizeSpec.Fixed(sizeDp), height = SizeSpec.Fixed(sizeDp)),
                    touch = touch,
                    icon = mapKustomGlyph(glyph),
                    color = color,
                )
            }
            else -> null
        }
    }

    private fun parseKustomFill(m: JSONObject, mainColor: String): FillSpec {
        val grad = m.optString("fx_gradient", "NONE").uppercase(Locale.US)
        val endColor = normalizeKustomColor(m.optString("fx_gradient_color"), mainColor)
        return when (grad) {
            "HORIZONTAL" -> FillSpec(FillMode.LINEAR_GRADIENT, mainColor, endColor, angleDeg = 0f)
            "VERTICAL" -> FillSpec(FillMode.LINEAR_GRADIENT, mainColor, endColor, angleDeg = 90f)
            "RADIAL" -> FillSpec(FillMode.RADIAL_GRADIENT, mainColor, endColor)
            "SWEEP" -> FillSpec(FillMode.SWEEP_GRADIENT, mainColor, endColor)
            else -> FillSpec(FillMode.SOLID, mainColor)
        }
    }

    private fun parseKustomShadow(m: JSONObject, scale: Float): ShadowSpec {
        val kind = m.optString("fx_shadow", "NONE").uppercase(Locale.US)
        if (kind == "NONE" || kind.isEmpty()) return ShadowSpec()
        val blur = (optFiniteDouble(m, "fx_shadow_blur", 8.0).toFloat() * scale).coerceIn(0f, 48f)
        val dist = (optFiniteDouble(m, "fx_shadow_distance", 4.0).toFloat() * scale).coerceIn(0f, 48f)
        val dirDeg = optFiniteDouble(m, "fx_shadow_direction", 90.0)
        val rad = Math.toRadians(dirDeg)
        val dx = (kotlin.math.cos(rad) * dist).toFloat()
        val dy = (kotlin.math.sin(rad) * dist).toFloat()
        val col = normalizeKustomColor(m.optString("fx_shadow_color"), "#55000000")
        return ShadowSpec(radiusDp = blur, dxDp = dx, dyDp = dy, color = col)
    }

    private fun parseTouchEvents(arr: JSONArray?): TouchAction {
        if (arr == null || arr.length() == 0) return TouchAction()
        val actions = ArrayList<TouchAction>(minOf(arr.length(), 5))
        for (i in 0 until minOf(arr.length(), 5)) {
            val ev = arr.optJSONObject(i) ?: continue
            val act = ev.optString("action", "").uppercase(Locale.US)
            val mapped =
                when (act) {
                    "SWITCH_GLOBAL" -> TouchAction(TouchActionType.TOGGLE_GLOBAL, sanitizeId(ev.optString("switch_name")))
                    "LAUNCH_APP" -> TouchAction(TouchActionType.LAUNCH_APP, ev.optString("intent_pkg"))
                    "OPEN_LINK" -> TouchAction(TouchActionType.OPEN_URL, ev.optString("url"))
                    "FORCE_UPDATE" -> TouchAction(TouchActionType.REFRESH)
                    "MUSIC_CONTROLS" -> {
                        val mc =
                            when (ev.optString("music_action", "PLAY_PAUSE").uppercase(Locale.US)) {
                                "NEXT" -> "next"
                                "PREVIOUS" -> "prev"
                                else -> "toggle"
                            }
                        TouchAction(TouchActionType.MEDIA, mc)
                    }
                    else -> null
                }
            if (mapped != null) actions += mapped
        }
        if (actions.isEmpty()) return TouchAction()
        return if (actions.size == 1) actions[0] else actions[0].copy(chain = actions.drop(1))
    }

    private fun parseAnimations(arr: JSONArray?, scale: Float): List<AnimationSpec> {
        if (arr == null || arr.length() == 0) return emptyList()
        val out = ArrayList<AnimationSpec>(minOf(arr.length(), 8))
        for (i in 0 until minOf(arr.length(), 8)) {
            val a = arr.optJSONObject(i) ?: continue
            val trig =
                when (a.optString("type", "").uppercase(Locale.US)) {
                    "BG_SCROLL" -> AnimTrigger.BG_SCROLL
                    "GYRO" -> AnimTrigger.GYRO
                    "SWITCH" -> AnimTrigger.GLOBAL_SWITCH
                    "FORMULA" -> AnimTrigger.FORMULA
                    "LOOP_FW" -> AnimTrigger.LOOP
                    "LOOP_2W" -> AnimTrigger.LOOP_RETURN
                    "UNLOCK" -> AnimTrigger.UNLOCK
                    else -> continue
                }
            val act =
                when (a.optString("action", "").uppercase(Locale.US)) {
                    "SCROLL" -> AnimAction.SCROLL
                    "FADE" -> AnimAction.FADE_OUT
                    "FADE_INVERTED" -> AnimAction.FADE_IN
                    "SCALE" -> AnimAction.SCALE_OUT
                    "SCALE_INVERTED" -> AnimAction.SCALE_IN
                    "ROTATE" -> AnimAction.ROTATE
                    "COMPLEX" -> AnimAction.COMPLEX
                    else -> AnimAction.SCROLL
                }
            val rawAmt = boundedFloat(optFiniteDouble(a, "amount", 100.0), 100f, -10_000f, 10_000f)
            val amount = (if (act == AnimAction.SCROLL) rawAmt * scale else rawAmt).coerceIn(-10_000f, 10_000f)
            val ease =
                when (a.optString("ease", "NORMAL").uppercase(Locale.US)) {
                    "STRAIGHT" -> AnimEase.STRAIGHT
                    "INVERTED" -> AnimEase.INVERTED
                    "OVERSHOOT" -> AnimEase.OVERSHOOT
                    else -> AnimEase.NORMAL
                }
            out +=
                AnimationSpec(
                    trigger = trig,
                    action = act,
                    globalName = a.optString("switch_name").ifBlank { a.optString("formula") },
                    amount = amount,
                    angleDeg = boundedFloat(optFiniteDouble(a, "angle", 0.0), 0f, -3600f, 3600f),
                    centerScreen = a.optInt("center", 2).coerceIn(1, 9),
                    speed = boundedFloat(optFiniteDouble(a, "speed", 100.0), 100f, 5f, 400f),
                    durationMs = (boundedDouble(optFiniteDouble(a, "duration", 10.0), 10.0, -1000.0, 1000.0) * 100.0).roundToInt().coerceIn(80, 20_000),
                    delayMs = (boundedDouble(optFiniteDouble(a, "delay", 0.0), 0.0, -1000.0, 1000.0) * 100.0).roundToInt().coerceIn(0, 10_000),
                    ease = ease,
                )
        }
        return out
    }

    private fun boundedFloat(v: Double, fallback: Float, min: Float, max: Float): Float {
        val f = v.toFloat()
        return if (f.isFinite()) f.coerceIn(min, max) else fallback
    }

    private fun boundedDouble(v: Double, fallback: Double, min: Double, max: Double): Double =
        if (v.isFinite()) v.coerceIn(min, max) else fallback

    private fun mapKustomAnchor(raw: String): Anchor =
        when (raw.uppercase(Locale.US)) {
            "TOPLEFT" -> Anchor.TOP_LEFT
            "TOP", "TOPCENTER" -> Anchor.TOP_CENTER
            "TOPRIGHT" -> Anchor.TOP_RIGHT
            "CENTERLEFT", "LEFT" -> Anchor.CENTER_LEFT
            "CENTERRIGHT", "RIGHT" -> Anchor.CENTER_RIGHT
            "BOTTOMLEFT" -> Anchor.BOTTOM_LEFT
            "BOTTOM", "BOTTOMCENTER" -> Anchor.BOTTOM_CENTER
            "BOTTOMRIGHT" -> Anchor.BOTTOM_RIGHT
            else -> Anchor.CENTER
        }

    private fun mapKustomSystemFont(raw: String): String {
        val low = raw.lowercase(Locale.US)
        return when {
            low.contains("mono") -> "mono"
            low.contains("serif") && !low.contains("sans") -> "serif"
            low.contains("condensed") -> "condensed"
            else -> "sans"
        }
    }

    private fun resolveKustomAsset(raw: String, bundledAssetMap: Map<String, String>, defaultVal: String): String {
        if (raw.isBlank()) return defaultVal
        if (raw.startsWith("https://", true) || raw.startsWith("$")) return raw
        val fileName = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        if (fileName.isNotEmpty()) {
            bundledAssetMap[fileName.lowercase(Locale.US)]?.let { return it }
        }
        return defaultVal
    }

    private fun mapKustomGlyph(glyph: String): String =
        when {
            glyph.contains("sun") || glyph.contains("clear") -> "sun"
            glyph.contains("moon") -> "moon"
            glyph.contains("cloud") -> "cloud"
            glyph.contains("rain") -> "rain"
            glyph.contains("snow") -> "snow"
            glyph.contains("storm") || glyph.contains("bolt") -> "storm"
            glyph.contains("play") -> "play"
            glyph.contains("pause") -> "pause"
            glyph.contains("next") || glyph.contains("forward") -> "next"
            glyph.contains("prev") || glyph.contains("back") -> "prev"
            glyph.contains("bat") -> "battery"
            glyph.contains("wifi") -> "wifi"
            glyph.contains("cal") -> "calendar"
            glyph.contains("clock") || glyph.contains("time") -> "clock"
            glyph.contains("bell") || glyph.contains("notif") -> "bell"
            glyph.contains("heart") -> "heart"
            glyph.contains("music") -> "music"
            else -> "spark"
        }

    private fun normalizeKustomColor(raw: String?, fallback: String): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return fallback
        if (s.startsWith("$")) return s
        val hex = if (s.startsWith("#")) s.substring(1) else s
        return if ((hex.length == 6 || hex.length == 8) && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            "#${hex.uppercase(Locale.US)}"
        } else {
            fallback
        }
    }

    private fun formatDp(v: Float): String {
        val rounded = (v * 10f).roundToInt() / 10f
        return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
    }
}
