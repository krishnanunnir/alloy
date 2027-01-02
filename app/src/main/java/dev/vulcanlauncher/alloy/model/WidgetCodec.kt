package dev.vulcanlauncher.alloy.model

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

const val VWGT_MAX_JSON_BYTES = 256 * 1024
const val VWGT_MAX_JSON_WITH_FONTS_BYTES = VWGT_MAX_JSON_BYTES + (VWGT_MAX_FONTS * VWGT_MAX_FONT_BYTES * 4 / 3) + 8192
const val VWGT_MAX_LINK_BYTES = 24 * 1024
const val VWGT_MAX_LAYERS = VWGT_MAX_RENDER_NODES
const val VWGT_MAX_GLOBALS = 48
const val VWGT_MAX_ZIP_ASSET_BYTES = 2 * 1024 * 1024
const val VWGT_MAX_ZIP_TOTAL_BYTES = 8 * 1024 * 1024
const val MAX_ZIP_ENTRIES = 512
const val MAX_TRANSFORM_EXPR_CHARS = 512

const val DEFAULT_STUDIO_BASE_URL = "https://alloy.vulcanlauncher.dev/"
private val LINK_REGEX = Regex("(?:^|[#?&])[wc]=([A-Za-z0-9_-]{8,})")
private val PRESET_LINK_REGEX = Regex("(?:^|[#?&])p=([A-Za-z0-9_-]{1,64})(?:&|$)")

/**
 * Reads a finite double from a JSON object, rejecting NaN/Infinity strings that would otherwise
 * bypass downstream coerceIn/coerceAtLeast clamps when cast to Float.
 */
fun optFiniteDouble(obj: JSONObject, key: String, fallback: Double): Double {
    if (!obj.has(key)) return fallback
    val v = obj.optDouble(key, fallback)
    return if (v.isFinite()) v else fallback
}

sealed class CodecResult<out T> {
    data class Ok<T>(val value: T) : CodecResult<T>()

    data class Error(val reason: String) : CodecResult<Nothing>()
}

/** Decoded `.vwgt` archive (JSON document + optional bundled assets/fonts). */
data class WidgetPackage(
    val document: WidgetDocument,
    val assets: Map<String, ByteArray> = emptyMap(),
)

object WidgetCodec {
    const val MAX_FLOWS = 8

    fun encodeJson(doc: WidgetDocument, pretty: Boolean = false): String {
        val root =
            JSONObject()
                .put("format", "vwgt")
                .put("v", doc.version)
                .put("id", doc.id)
                .put("name", doc.name)
                .put("author", doc.author)
                .put("description", doc.description)
                .put("category", doc.category)
                .apply {
                    if (doc.kind != DocumentKind.WIDGET) put("kind", doc.kind.wire)
                    if (doc.kind == DocumentKind.WALLPAPER || doc.screenCount > 1) put("screens", doc.screenCount)
                    if (doc.kind == DocumentKind.WALLPAPER || doc.defaultScreen > 1) put("defaultScreen", doc.defaultScreen)
                }
                .put("w", doc.designWidthDp.toDouble())
                .put("h", doc.designHeightDp.toDouble())
                .put("scaleMode", doc.scaleMode.wire)
                .put("bg", encodeBg(doc.background))
                .put("globals", JSONArray().apply { doc.globals.forEach { put(encodeGlobal(it)) } })
                .apply {
                    if (doc.apiSpecs.isNotEmpty()) put("apiSpecs", encodeApiBlueprints(doc.apiSpecs))
                    if (doc.flows.isNotEmpty()) put("flows", encodeFlows(doc.flows))
                    if (doc.fonts.isNotEmpty()) put("fonts", encodeFonts(doc.fonts))
                    if (doc.scene.ripple || doc.scene.targetFps != 30 || doc.scene.batteryMode != "auto") put("scene", encodeScene(doc.scene))
                }
                .put("root", encodeLayer(doc.root))
                .put("rootTouch", encodeTouch(doc.rootTouch))
        return if (pretty) root.toString(2) else root.toString()
    }

    /**
     * Parses a `vwgt-1` JSON string, `#w=` / `#c=` share link, markdown-fenced AI output,
     * or legacy `vulcan-card-1` JSON automatically, repairing common LLM formatting quirks.
     */
    /** What a person can bring in by hand (paste or QR): a share link only, never raw JSON. */
    fun decodeLink(raw: String?): CodecResult<WidgetDocument> {
        val t = raw?.trim().orEmpty()
        if (t.startsWith("{") || !LINK_REGEX.containsMatchIn(t)) return CodecResult.Error("not_a_link")
        return decodeAny(t)
    }

    /** The built-in widget id in a short link (`https://.../#p=horizon`, `alloy://import#p=horizon`), or null. */
    fun presetIdFromLink(raw: String?): String? {
        val t = raw?.trim().orEmpty()
        if (!t.startsWith("alloy://") && !t.startsWith("vidgets://") && !t.startsWith("http")) return null
        return PRESET_LINK_REGEX.find(t)?.groupValues?.get(1)
    }

    private fun exceedsJsonDepth(json: String, maxDepth: Int = 96): Boolean {
        var quoted = false
        var escaped = false
        var depth = 0
        for (c in json) {
            when {
                escaped -> escaped = false
                quoted && c == '\\' -> escaped = true
                c == '"' -> quoted = !quoted
                quoted -> continue
                c == '{' || c == '[' -> if (++depth > maxDepth) return true
                c == '}' || c == ']' -> if (--depth < 0) return true
            }
        }
        return quoted || depth != 0
    }

    fun decodeAny(rawInput: String?): CodecResult<WidgetDocument> {
        if (rawInput.isNullOrBlank()) return CodecResult.Error("empty_input")
        val stripped = extractJsonOrLink(rawInput)
        val json = if (stripped.startsWith("{")) stripped else (decodeShareLink(stripped) ?: stripped)
        val bytes = json.toByteArray(Charsets.UTF_8).size
        if (bytes > VWGT_MAX_JSON_WITH_FONTS_BYTES) return CodecResult.Error("document_too_large")
        if (bytes > VWGT_MAX_JSON_BYTES && !json.contains("\"fonts\"")) return CodecResult.Error("document_too_large")
        if (!json.startsWith("{") || exceedsJsonDepth(json)) return CodecResult.Error("malformed_json")
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return CodecResult.Error("malformed_json")
        if (bytes > VWGT_MAX_JSON_BYTES && measureJsonBytesWithoutFonts(obj) > VWGT_MAX_JSON_BYTES) {
            return CodecResult.Error("document_too_large")
        }

        // Auto-detect legacy vulcan-card-1 format (has "blocks" array and no "root").
        if (obj.has("blocks") && !obj.has("root") && !obj.has("children")) {
            return VulcanCardImporter.importLegacyCard(obj)
        }
        // Auto-detect Kustom .kwgt / .klwp preset.json!
        if (KustomPresetImporter.isKustomPreset(obj)) {
            return KustomPresetImporter.importPresetJson(obj)
        }
        return decodeJsonObject(obj)
    }

    /** Strips markdown ```json fences and leading/trailing AI commentary around a JSON object. */
    private fun extractJsonOrLink(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        // If it contains a share link, prefer that before scanning for braces.
        if (LINK_REGEX.containsMatchIn(trimmed) && !trimmed.contains("\"root\"") && !trimmed.contains("\"blocks\"")) {
            return trimmed
        }
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1).trim()
        }
        return trimmed
    }

    fun decodeJsonObject(obj: JSONObject): CodecResult<WidgetDocument> {
        val v = obj.optInt("v", 1)
        if (v !in 1..VWGT_SCHEMA_VERSION) return CodecResult.Error("unsupported_version")
        // Self-healing AI support: if an LLM put "children" at top-level without wrapping in "root", auto-wrap!
        val rootObj =
            obj.optJSONObject("root")
                ?: obj.optJSONArray("children")?.let { kids ->
                    JSONObject()
                        .put("id", "root")
                        .put("name", "Root")
                        .put("type", "overlap")
                        .put("t", JSONObject().put("anchor", "c").put("w", "match").put("h", "match"))
                        .put("children", kids)
                }
                ?: return CodecResult.Error("missing_root")
        // Ensure root is treated as an overlap group even if an LLM omitted "type" on root.
        if (rootObj.optString("type").isEmpty()) rootObj.put("type", "overlap")
        val layerCounter = intArrayOf(0, 0, 0) // [totalLayers, shaderLayers, particleLayers]
        val parsedRoot =
            when (val decodedRoot = decodeLayer(rootObj, depth = 0, count = layerCounter)) {
                is WidgetLayer.OverlapGroup -> decodedRoot
                null -> return CodecResult.Error("invalid_root_layer")
                else -> WidgetLayer.OverlapGroup(id = "root", name = "Root", children = listOf(decodedRoot))
            }

        val globals = decodeGlobals(obj.optJSONArray("globals"))
        val apiSpecs = decodeApiBlueprints(obj.optJSONArray("apiSpecs"))
        val flows = decodeFlows(obj.optJSONArray("flows"))
        val fonts =
            when (val fontsRes = decodeFonts(obj.opt("fonts"))) {
                is CodecResult.Ok -> fontsRes.value
                is CodecResult.Error -> return fontsRes
            }
        val id = sanitizeId(obj.optString("id")).ifEmpty { newLayerId("vw") }
        val name = sanitizeInline(obj.optString("name"), 48).ifEmpty { "Untitled Widget" }
        val wRaw = if (obj.has("w")) optFiniteDouble(obj, "w", 320.0) else optFiniteDouble(obj, "width", 320.0)
        val hRaw = if (obj.has("h")) optFiniteDouble(obj, "h", 156.0) else optFiniteDouble(obj, "height", 156.0)
        val w = wRaw.toFloat().takeIf { it.isFinite() }?.coerceIn(60f, 1200f) ?: 320f
        val h = hRaw.toFloat().takeIf { it.isFinite() }?.coerceIn(40f, 1200f) ?: 156f
        val bgSpec =
            when (val rawBg = obj.opt("bg") ?: obj.opt("background")) {
                is JSONObject -> decodeBg(rawBg)
                is String -> WidgetBackground(fill = FillSpec(FillMode.SOLID, normalizeColorHex(rawBg, "#F7F5F0")))
                else -> WidgetBackground()
            }
        val docKind = DocumentKind.parse(obj.optString("kind"))
        val screens = obj.optInt("screens", if (docKind == DocumentKind.WALLPAPER) 3 else 1).coerceIn(1, 9)
        val defScreen = obj.optInt("defaultScreen", if (screens >= 3) 2 else 1).coerceIn(1, screens)
        return CodecResult.Ok(
            WidgetDocument(
                version = v,
                id = id,
                name = name,
                author = sanitizeInline(obj.optString("author"), 48),
                description = sanitizeInline(obj.optString("description"), 320),
                category = sanitizeInline(obj.optString("category"), 24).ifEmpty { if (docKind == DocumentKind.WALLPAPER) "Wallpaper" else "Custom" },
                kind = docKind,
                screenCount = screens,
                defaultScreen = defScreen,
                designWidthDp = w,
                designHeightDp = h,
                scaleMode = ScaleMode.parse(obj.optString("scaleMode")),
                background = bgSpec,
                globals = globals,
                apiSpecs = apiSpecs,
                flows = flows,
                fonts = fonts,
                scene = decodeScene(obj.optJSONObject("scene")),
                root = parsedRoot,
                rootTouch = decodeTouch(obj.optJSONObject("rootTouch")),
            ),
        )
    }

    fun encodeShareLink(doc: WidgetDocument, baseUrl: String = DEFAULT_STUDIO_BASE_URL): String? {
        val raw = encodeJson(doc, pretty = false).toByteArray(Charsets.UTF_8)
        if (raw.isEmpty()) return null
        val gzipped =
            runCatching {
                ByteArrayOutputStream().use { baos ->
                    GZIPOutputStream(baos).use { it.write(raw) }
                    baos.toByteArray()
                }
            }.getOrNull()
        val payload = if (gzipped != null && gzipped.size < raw.size) gzipped else raw
        if (payload.size > VWGT_MAX_LINK_BYTES) return null
        val cleanBase = baseUrl.trim().substringBefore('#').ifEmpty { DEFAULT_STUDIO_BASE_URL }
        return "$cleanBase#w=${Base64.getUrlEncoder().withoutPadding().encodeToString(payload)}"
    }

    fun encodeDeepLink(doc: WidgetDocument): String? = encodeShareLink(doc, "alloy://import")

    fun decodeShareLink(input: String): String? {
        val m = LINK_REGEX.find(input.trim()) ?: return null
        val b64 = m.groupValues.getOrNull(1) ?: return null
        if (b64.length > VWGT_MAX_LINK_BYTES * 2) return null
        val decoded = runCatching { Base64.getUrlDecoder().decode(b64) }.getOrNull() ?: return null
        if (decoded.isEmpty() || decoded.size > VWGT_MAX_JSON_BYTES) return null
        val isGzip = decoded.size >= 2 && decoded[0] == 0x1F.toByte() && decoded[1] == 0x8B.toByte()
        val finalBytes =
            if (isGzip) {
                runCatching {
                    GZIPInputStream(ByteArrayInputStream(decoded)).use { gis ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val n = gis.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > VWGT_MAX_JSON_BYTES) return null
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    }
                }.getOrNull() ?: return null
            } else {
                decoded
            }
        return String(finalBytes, Charsets.UTF_8)
    }

    /** Packs a widget document and its local assets/fonts into a portable `.vwgt` ZIP archive. */
    fun encodeVwgtZip(pkg: WidgetPackage): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("widget.json"))
            zos.write(encodeJson(pkg.document, pretty = true).toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            val seenPaths = HashSet<String>()
            seenPaths += "widget.json"
            for ((relPath, bytes) in pkg.assets) {
                val safe = sanitizeAssetPath(relPath) ?: continue
                if (bytes.size > VWGT_MAX_ZIP_ASSET_BYTES) continue
                if (!seenPaths.add(safe)) continue
                zos.putNextEntry(ZipEntry(safe))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    /** Reads a `.vwgt`, `.kwgt`, or `.klwp` ZIP archive safely (zip-slip guard + entry size caps). */
    fun decodeVwgtZip(zipBytes: ByteArray): CodecResult<WidgetPackage> {
        if (zipBytes.size > VWGT_MAX_ZIP_TOTAL_BYTES) return CodecResult.Error("zip_too_large")
        var widgetJson: String? = null
        var kustomPresetJson: String? = null
        val assets = LinkedHashMap<String, ByteArray>()
        val kustomAssetMap = LinkedHashMap<String, String>()
        val kustomFonts = LinkedHashMap<String, ByteArray>()
        var totalRead = 0
        var entryCount = 0
        runCatching {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (++entryCount > MAX_ZIP_ENTRIES) return CodecResult.Error("too_many_zip_entries")
                    if (!entry.isDirectory) {
                        val name = entry.name.replace('\\', '/').trimStart('/')
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var entryBytes = 0
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            entryBytes += n
                            totalRead += n
                            if (entryBytes > VWGT_MAX_ZIP_ASSET_BYTES || totalRead > VWGT_MAX_ZIP_TOTAL_BYTES) {
                                return CodecResult.Error("zip_entry_too_large")
                            }
                            out.write(buf, 0, n)
                        }
                        when {
                            name.contains("..") -> Unit
                            name == "widget.json" -> widgetJson = out.toString(Charsets.UTF_8.name())
                            name == "preset.json" -> kustomPresetJson = out.toString(Charsets.UTF_8.name())
                            else -> {
                                val data = out.toByteArray()
                                val rawFileName = name.substringAfterLast('/')
                                if (name.startsWith("fonts/", ignoreCase = true) && isSupportedFontFilename(rawFileName)) {
                                    kustomFonts[rawFileName] = data
                                }
                                val safe = sanitizeAssetPath(name)
                                if (safe != null) {
                                    assets[safe] = data
                                    kustomAssetMap[safe.substringAfterLast('/').lowercase(Locale.US)] = safe
                                } else if (name.startsWith("fonts/", ignoreCase = true)) {
                                    val base = sanitizeFilename(rawFileName)
                                    if (base.isNotEmpty()) {
                                        val mapped = "fonts/$base"
                                        assets[mapped] = data
                                        kustomAssetMap[rawFileName.lowercase(Locale.US)] = mapped
                                    }
                                } else if (name.startsWith("bitmaps/") || name.startsWith("images/")) {
                                    val base = sanitizeFilename(rawFileName)
                                    if (base.isNotEmpty()) {
                                        val mapped = "assets/$base"
                                        assets[mapped] = data
                                        kustomAssetMap[rawFileName.lowercase(Locale.US)] = mapped
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }.onFailure { return CodecResult.Error("invalid_zip") }
        if (widgetJson != null) {
            return when (val decoded = decodeAny(widgetJson)) {
                is CodecResult.Ok -> CodecResult.Ok(WidgetPackage(decoded.value, assets))
                is CodecResult.Error -> decoded
            }
        }
        val kJson = kustomPresetJson ?: return CodecResult.Error("missing_widget_json")
        val kObj = runCatching { JSONObject(kJson) }.getOrNull() ?: return CodecResult.Error("malformed_json")
        return when (val decoded = KustomPresetImporter.importPresetJson(kObj, kustomAssetMap, kustomFonts)) {
            is CodecResult.Ok -> CodecResult.Ok(WidgetPackage(decoded.value, assets))
            is CodecResult.Error -> decoded
        }
    }

    private fun finiteFloat(v: Double, fallback: Float = Float.NaN): Float = v.toFloat().takeIf { it.isFinite() } ?: fallback

    private fun sanitizeFilename(raw: String): String {
        val cleaned = raw.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "._-" }
        return if (cleaned.contains("..") || cleaned.isEmpty()) "" else cleaned.take(64)
    }

    private fun sanitizeAssetPath(raw: String): String? {
        val norm = raw.replace('\\', '/').trimStart('/')
        if (norm.contains("..") || norm.startsWith("/")) return null
        if (!(norm.startsWith("assets/") || norm.startsWith("fonts/"))) return null
        val clean = norm.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "/._-" }
        return clean.takeIf { it == norm && it.length in 8..96 }
    }

    private fun isSupportedFontFilename(name: String): Boolean {
        val low = name.trim().lowercase(Locale.US)
        return low.endsWith(".ttf") || low.endsWith(".otf") || low.endsWith(".ttc")
    }

    private fun measureJsonBytesWithoutFonts(obj: JSONObject): Int {
        if (!obj.has("fonts")) return obj.toString().toByteArray(Charsets.UTF_8).size
        val stripped = JSONObject()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k != "fonts") stripped.put(k, obj.opt(k))
        }
        return stripped.toString().toByteArray(Charsets.UTF_8).size
    }

    private fun encodeFonts(fonts: Map<String, String>): JSONObject =
        JSONObject().apply {
            var count = 0
            for ((rawName, rawData) in fonts) {
                if (count >= VWGT_MAX_FONTS) break
                val name = sanitizeFontFamily(rawName)
                val clean = normalizeFontBase64(rawData)
                if (name.isEmpty() || clean.isNullOrEmpty()) continue
                put(name, clean)
                count++
            }
        }

    private fun decodeFonts(raw: Any?): CodecResult<Map<String, String>> {
        val o = raw as? JSONObject ?: return CodecResult.Ok(emptyMap())
        val out = LinkedHashMap<String, String>()
        var totalBytes = 0
        var seen = 0
        val keys = o.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next()
            seen++
            if (seen > VWGT_MAX_FONTS) return CodecResult.Error("too_many_fonts")
            val family = sanitizeFontFamily(rawKey)
            if (family.isEmpty()) continue
            when (val dec = decodeFontBase64Strict(o.optString(rawKey, ""), VWGT_MAX_FONT_BYTES)) {
                is FontDecodeResult.Ok -> {
                    totalBytes += dec.bytes.size
                    if (totalBytes > VWGT_MAX_TOTAL_FONT_BYTES) return CodecResult.Error("fonts_total_too_large")
                    out[family] = dec.normalizedBase64
                }
                FontDecodeResult.TooLarge -> return CodecResult.Error("font_too_large")
                FontDecodeResult.Invalid -> Unit
            }
        }
        return CodecResult.Ok(out)
    }

    private fun encodeFill(f: FillSpec): JSONObject =
        JSONObject()
            .put("mode", f.mode.wire)
            .put("color", f.color)
            .apply {
                if (f.mode != FillMode.SOLID && f.mode != FillMode.NONE) {
                    put("endColor", f.endColor)
                    if (f.midColor.isNotEmpty()) put("midColor", f.midColor)
                    put("angle", f.angleDeg.toDouble())
                    if (f.stops.size >= 2) {
                        put(
                            "stops",
                            JSONArray().apply {
                                f.stops.take(12).forEach { st ->
                                    put(JSONObject().put("color", st.color).apply { if (st.pos >= 0f) put("pos", st.pos.toDouble()) })
                                }
                            },
                        )
                    }
                    if (f.geo.isNotEmpty()) put("geo", JSONArray().apply { f.geo.forEach { put(it.toDouble()) } })
                }
                if (f.texture.isNotEmpty()) {
                    put("texture", f.texture)
                    put("textureAlpha", f.textureAlpha.toDouble())
                }
            }

    private fun normalizeColorHex(raw: String?, fallback: String): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return fallback
        if (s.contains('$') || s.contains('{') || s.startsWith("#")) return s
        if ((s.length == 6 || s.length == 8) && s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return "#$s"
        }
        return s
    }

    private fun decodeFillAny(raw: Any?, defaultColor: String = "#1A1B1D"): FillSpec =
        when (raw) {
            is JSONObject -> decodeFill(raw, defaultColor)
            is String -> FillSpec(FillMode.SOLID, normalizeColorHex(raw, defaultColor))
            else -> FillSpec(FillMode.SOLID, defaultColor)
        }

    private fun decodeFill(o: JSONObject?, defaultColor: String = "#1A1B1D"): FillSpec {
        if (o == null) return FillSpec(FillMode.SOLID, defaultColor)
        val stops = ArrayList<GradientStop>()
        o.optJSONArray("stops")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 12)) {
                val so = arr.optJSONObject(i) ?: continue
                val col = normalizeColorHex(so.optString("color"), "")
                if (col.isNotEmpty()) {
                    val pos = if (so.has("pos")) optFiniteDouble(so, "pos", -1.0).toFloat().coerceIn(0f, 1f) else -1f
                    stops += GradientStop(col, pos)
                }
            }
        }
        return FillSpec(
            mode = FillMode.parse(o.optString("mode")),
            color = normalizeColorHex(o.optString("color", defaultColor), defaultColor),
            endColor = normalizeColorHex(o.optString("endColor", "#E8721C"), "#E8721C"),
            midColor = o.optString("midColor", ""),
            angleDeg = optFiniteDouble(o, "angle", 135.0).toFloat().takeIf { it.isFinite() } ?: 135f,
            stops = stops,
            texture = sanitizeInline(o.optString("texture"), 16).lowercase(Locale.US),
            textureAlpha = optFiniteDouble(o, "textureAlpha", 0.08).toFloat().coerceIn(0.01f, 0.5f),
            geo =
                o.optJSONArray("geo")?.let { arr ->
                    List(arr.length()) { arr.optDouble(it, Double.NaN).toFloat() }
                        .takeIf { it.size in 3..4 && it.all(Float::isFinite) }
                        ?.map { it.coerceIn(-16f, 16f) }
                } ?: emptyList(),
        )
    }

    private fun encodeStroke(s: StrokeSpec): JSONObject =
        JSONObject()
            .put("w", s.widthDp.toDouble())
            .put("color", s.color)
            .apply {
                if (s.dashDp > 0f) put("dash", s.dashDp.toDouble()).put("gap", s.gapDp.toDouble())
                s.fill?.let { put("fill", encodeFill(it)) }
            }

    private fun decodeStroke(o: JSONObject?): StrokeSpec {
        if (o == null) return StrokeSpec()
        return StrokeSpec(
            widthDp = optFiniteDouble(o, "w", 0.0).toFloat().coerceIn(0f, 32f),
            color = o.optString("color", "#00000000"),
            dashDp = optFiniteDouble(o, "dash", 0.0).toFloat().coerceIn(0f, 64f),
            gapDp = optFiniteDouble(o, "gap", 0.0).toFloat().coerceIn(0f, 64f),
            fill = o.optJSONObject("fill")?.let { decodeFill(it, "#00000000") },
        )
    }

    private fun encodeSideBorders(sb: SideBorders): JSONObject =
        JSONObject().apply {
            sb.top?.takeIf { it.widthDp > 0f }?.let { put("top", encodeStroke(it)) }
            sb.right?.takeIf { it.widthDp > 0f }?.let { put("right", encodeStroke(it)) }
            sb.bottom?.takeIf { it.widthDp > 0f }?.let { put("bottom", encodeStroke(it)) }
            sb.left?.takeIf { it.widthDp > 0f }?.let { put("left", encodeStroke(it)) }
        }

    private fun decodeSideBorders(o: JSONObject?): SideBorders? {
        if (o == null) return null
        val sb =
            SideBorders(
                top = o.optJSONObject("top")?.let(::decodeStroke)?.takeIf { it.widthDp > 0f },
                right = o.optJSONObject("right")?.let(::decodeStroke)?.takeIf { it.widthDp > 0f },
                bottom = o.optJSONObject("bottom")?.let(::decodeStroke)?.takeIf { it.widthDp > 0f },
                left = o.optJSONObject("left")?.let(::decodeStroke)?.takeIf { it.widthDp > 0f },
            )
        return sb.takeUnless { it.isEmpty() }
    }

    private fun encodeShadow(s: ShadowSpec): JSONObject =
        JSONObject()
            .put("r", s.radiusDp.toDouble())
            .put("dx", s.dxDp.toDouble())
            .put("dy", s.dyDp.toDouble())
            .put("color", s.color)
            .apply { if (s.inset) put("inset", true) }

    private fun encodeTextDecoration(d: TextDecorationSpec): JSONObject =
        JSONObject()
            .put("line", d.line)
            .apply {
                if (d.color.isNotEmpty()) put("color", d.color)
                if (d.style != "solid") put("style", d.style)
                if (d.thicknessDp > 0f) put("w", d.thicknessDp.toDouble())
            }

    private fun decodeTextDecoration(o: JSONObject?): TextDecorationSpec? {
        if (o == null) return null
        val line = TextLayoutSupport.sanitizeDecorationLine(o.optString("line"))
        if (line.isEmpty()) return null
        val rawColor = o.optString("color", "").trim()
        return TextDecorationSpec(
            line = line,
            color = if (rawColor.isNotEmpty()) normalizeColorHex(rawColor, "") else "",
            style = TextLayoutSupport.sanitizeDecorationStyle(o.optString("style")),
            thicknessDp = optFiniteDouble(o, "w", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 16f) ?: 0f,
        )
    }

    private fun decodeShadow(o: JSONObject?): ShadowSpec {
        if (o == null) return ShadowSpec()
        val r = if (o.has("r")) optFiniteDouble(o, "r", 0.0) else optFiniteDouble(o, "blur", 0.0)
        return ShadowSpec(
            radiusDp = r.toFloat().coerceIn(0f, 48f),
            dxDp = optFiniteDouble(o, "dx", 0.0).toFloat().coerceIn(-48f, 48f),
            dyDp = optFiniteDouble(o, "dy", 2.0).toFloat().coerceIn(-48f, 48f),
            color = o.optString("color", "#33000000"),
            inset = o.optBoolean("inset", false),
        )
    }

    private fun encodeFlows(flows: List<FlowSpec>): JSONArray =
        JSONArray().apply {
            for (f in flows) {
                put(
                    JSONObject().put("id", f.id).put("on", f.on).put("do", encodeTouch(f.action))
                        .apply { if (f.condition.isNotEmpty()) put("if", f.condition) },
                )
            }
        }

    /** Docs arrive from links and QR codes: keep only actions a flow may run, and drop haptics (nothing was tapped). */
    internal fun decodeFlows(arr: JSONArray?): List<FlowSpec> {
        if (arr == null) return emptyList()
        val out = ArrayList<FlowSpec>()
        for (i in 0 until minOf(arr.length(), MAX_FLOWS)) {
            val o = arr.optJSONObject(i) ?: continue
            val on = o.optString("on").trim().take(512)
            val first = o.optJSONObject("do")?.let { decodeTouch(it) } ?: continue
            val steps = (listOf(first.copy(chain = emptyList())) + first.chain).filter { it.type in FLOW_ACTIONS }.map { it.copy(haptic = false) }
            if (on.isEmpty() || steps.isEmpty()) continue
            val id = sanitizeId(o.optString("id")).ifEmpty { "flow${i + 1}" }
            if (out.any { it.id == id }) continue
            out += FlowSpec(id, on, o.optString("if").trim().take(512), steps.first().copy(chain = steps.drop(1)))
        }
        return out
    }

    private fun encodeApiBlueprints(specs: List<ApiBlueprint>): JSONArray =
        JSONArray().apply {
            for (s in specs.take(12)) {
                put(
                    JSONObject()
                        .put("id", s.id)
                        .put("name", s.name)
                        .put("url", s.url)
                        .put("method", s.method)
                        .apply {
                            if (s.body.isNotEmpty()) put("body", s.body)
                            if (s.allowLocalLan) put("allowLocalLan", true)
                            if (s.headerNames.isNotEmpty()) put("headerNames", JSONArray(s.headerNames))
                        },
                )
            }
        }

    private fun decodeApiBlueprints(arr: JSONArray?): List<ApiBlueprint> {
        if (arr == null) return emptyList()
        val out = ArrayList<ApiBlueprint>()
        val seen = HashSet<String>()
        for (i in 0 until minOf(arr.length(), 12)) {
            val o = arr.optJSONObject(i) ?: continue
            val id = sanitizeId(o.optString("id")).lowercase(Locale.US)
            if (id.isEmpty() || !seen.add(id)) continue
            val hArr = o.optJSONArray("headerNames")
            val headers =
                if (hArr != null) {
                    (0 until minOf(hArr.length(), 8)).mapNotNull { j -> sanitizeInline(hArr.optString(j), 48).takeIf { it.isNotEmpty() } }
                } else {
                    emptyList()
                }
            val rawUrl = sanitizeInline(o.optString("url"), 256)
            val allowLocalLan = o.optBoolean("allowLocalLan", false)
            // URL must be empty (unconfigured), a formula reference, a safe https URL,
            // or an http:// LAN URL when allowLocalLan is explicitly enabled.
            val url =
                when {
                    rawUrl.isEmpty() -> ""
                    rawUrl.startsWith("$") || rawUrl.startsWith("{") || rawUrl.contains("gv(") -> rawUrl
                    rawUrl.startsWith("https://") && isSafeHttpsUrl(rawUrl) -> rawUrl
                    allowLocalLan && rawUrl.startsWith("http://") -> rawUrl
                    else -> continue
                }
            out +=
                ApiBlueprint(
                    id = id,
                    name = sanitizeInline(o.optString("name"), 48).ifEmpty { id },
                    url = url,
                    method = o.optString("method", "GET").uppercase(Locale.US).takeIf { it in setOf("GET", "POST", "PUT", "PATCH", "DELETE") } ?: "GET",
                    body = o.optString("body", "").take(2048),
                    allowLocalLan = allowLocalLan,
                    headerNames = headers,
                )
        }
        return out
    }

    private fun encodeBg(bg: WidgetBackground): JSONObject =
        JSONObject()
            .put("fill", encodeFill(bg.fill))
            .put("radius", bg.cornerRadiusDp.toDouble())
            .put("stroke", encodeStroke(bg.stroke))
            .put("pad", bg.paddingDp.toDouble())

    private fun decodeBg(o: JSONObject?): WidgetBackground {
        if (o == null) return WidgetBackground()
        val rad = if (o.has("radius")) optFiniteDouble(o, "radius", 24.0) else optFiniteDouble(o, "cornerRadius", 24.0)
        val pad = if (o.has("pad")) optFiniteDouble(o, "pad", 16.0) else optFiniteDouble(o, "padding", 16.0)
        return WidgetBackground(
            fill = decodeFillAny(o.opt("fill") ?: o.opt("color"), "#F7F5F0"),
            cornerRadiusDp = rad.toFloat().coerceIn(0f, 64f),
            stroke = decodeStroke(o.optJSONObject("stroke")),
            paddingDp = pad.toFloat().coerceIn(0f, 48f),
        )
    }

    private fun encodeGlobal(g: GlobalVar): JSONObject =
        JSONObject()
            .put("name", g.name)
            .put("type", g.type.wire)
            .put("label", g.label)
            .put("value", g.value)
            .apply {
                if (g.options.isNotEmpty()) put("options", JSONArray(g.options))
                if (g.scope != "widget") put("scope", g.scope)
                if (!g.persist) put("persist", false)
                if (g.type == GlobalType.NUMBER) {
                    put("min", g.min.toDouble()).put("max", g.max.toDouble()).put("step", g.step.toDouble())
                }
            }

    private fun decodeGlobals(arr: JSONArray?): List<GlobalVar> {
        if (arr == null) return emptyList()
        val out = ArrayList<GlobalVar>()
        val seen = HashSet<String>()
        var sceneVarCount = 0
        for (i in 0 until minOf(arr.length(), VWGT_MAX_GLOBALS)) {
            val o = arr.optJSONObject(i) ?: continue
            val name = sanitizeId(o.optString("name"))
            if (name.isEmpty() || !seen.add(name)) continue
            val scope =
                when (o.optString("scope", "widget").trim().lowercase(Locale.US)) {
                    "scene" -> "scene"
                    else -> "widget"
                }
            // Scene-scoped globals share the SceneBus budget: at most 64 across every surface.
            if (scope == "scene") {
                if (sceneVarCount >= MAX_SCENE_VARS) continue
                sceneVarCount++
            }
            val opts = ArrayList<String>()
            o.optJSONArray("options")?.let { oa ->
                for (j in 0 until minOf(oa.length(), 24)) {
                    val opt = sanitizeInline(oa.optString(j), 48)
                    if (opt.isNotEmpty()) opts += opt
                }
            }
            out +=
                GlobalVar(
                    name = name,
                    type = GlobalType.parse(o.optString("type")),
                    label = sanitizeInline(o.optString("label"), 32).ifEmpty { name },
                    value = sanitizeInline(o.optString("value"), MAX_SCENE_VAR_VALUE_CHARS),
                    options = opts,
                    min = finiteFloat(optFiniteDouble(o, "min", 0.0), 0f),
                    max = finiteFloat(optFiniteDouble(o, "max", 100.0), 100f),
                    step = finiteFloat(optFiniteDouble(o, "step", 1.0), 1f).coerceAtLeast(0.1f),
                    scope = scope,
                    persist = o.optBoolean("persist", true),
                )
        }
        return out
    }

    internal fun encodeTouch(t: TouchAction): JSONObject =
        JSONObject()
            .put("type", t.type.wire)
            .apply {
                if (t.target.isNotEmpty()) put("target", t.target)
                if (t.arg.isNotEmpty()) put("arg", t.arg)
                if (t.label.isNotEmpty()) put("label", t.label)
                if (t.condition.isNotEmpty()) put("if", t.condition)
                if (t.haptic) put("haptic", true)
                if (t.intentData.isNotEmpty()) put("data", t.intentData)
                if (t.intentPackage.isNotEmpty()) put("pkg", t.intentPackage)
                if (t.intentClass.isNotEmpty()) put("cls", t.intentClass)
                if (t.intentExtras.isNotEmpty()) {
                    val eo = JSONObject()
                    t.intentExtras.entries.take(16).forEach { (k, v) -> if (k.isNotBlank()) eo.put(k, v) }
                    if (eo.length() > 0) put("extras", eo)
                }
                if (t.chain.isNotEmpty()) put("chain", JSONArray().apply { t.chain.take(4).forEach { put(encodeTouch(it)) } })
            }

    internal fun decodeTouch(o: JSONObject?, depth: Int = 0): TouchAction {
        if (o == null) return TouchAction()
        val chain = ArrayList<TouchAction>()
        if (depth < 2) {
            o.optJSONArray("chain")?.let { arr ->
                for (i in 0 until minOf(arr.length(), 4)) {
                    arr.optJSONObject(i)?.let { chain += decodeTouch(it, depth + 1) }
                }
            }
        }
        val extras = LinkedHashMap<String, String>()
        o.optJSONObject("extras")?.let { eo ->
            val keys = eo.keys()
            while (keys.hasNext() && extras.size < 16) {
                val rawKey = keys.next()
                val k = sanitizeInline(rawKey, 64)
                if (k.isNotEmpty()) {
                    val v = sanitizeInline(eo.optString(rawKey), 512)
                    extras[k] = v
                }
            }
        }
        val rawTarget = o.optString("target").ifEmpty { o.optString("action") }
        return TouchAction(
            type = TouchActionType.parse(o.optString("type")),
            target = sanitizeInline(rawTarget, 256),
            arg = sanitizeInline(o.optString("arg"), MAX_SCENE_VAR_VALUE_CHARS),
            label = sanitizeInline(o.optString("label"), 48),
            chain = chain,
            haptic = o.optBoolean("haptic", false),
            intentData = sanitizeInline(o.optString("data"), 512),
            intentPackage = sanitizeInline(o.optString("pkg"), 128),
            intentClass = sanitizeInline(o.optString("cls"), 192),
            intentExtras = extras,
            condition = sanitizeInline(o.optString("if"), 512),
        )
    }

    private fun encodeTransform(t: LayerTransform): JSONObject =
        JSONObject()
            .put("anchor", t.anchor.wire)
            .put("x", t.xDp)
            .put("y", t.yDp)
            .put("w", t.width.toWire())
            .put("h", t.height.toWire())
            .put("rot", t.rotationDeg)
            .put("sx", t.scaleX.toDouble())
            .put("sy", t.scaleY.toDouble())
            .put("alpha", t.opacity)
            .put("pad", t.paddingDp.toDouble())
            .put("vis", t.visible)
            .apply {
                if (t.whenSize.isNotEmpty()) put("when", t.whenSize)
                if (t.flexGrow > 0f) put("grow", t.flexGrow.toDouble())
                if (t.animations.isNotEmpty()) {
                    put("anims", JSONArray().apply { t.animations.take(8).forEach { put(encodeAnim(it)) } })
                }
                if (t.originX != 0.5f) put("ox", t.originX.toDouble())
                if (t.originY != 0.5f) put("oy", t.originY.toDouble())
                if (t.rotXDeg != "0") put("rx", t.rotXDeg)
                if (t.rotYDeg != "0") put("ry", t.rotYDeg)
                if (t.perspectiveDp != 600f) put("persp", t.perspectiveDp.toDouble().coerceIn(100.0, 4000.0))
                if (t.minWidthDp > 0f) put("minW", t.minWidthDp.toDouble())
                if (t.maxWidthDp > 0f) put("maxW", t.maxWidthDp.toDouble())
                if (t.minHeightDp > 0f) put("minH", t.minHeightDp.toDouble())
                if (t.maxHeightDp > 0f) put("maxH", t.maxHeightDp.toDouble())
                if (t.aspectRatio > 0f) put("ar", t.aspectRatio.toDouble())
            }

    private fun encodeAnim(a: AnimationSpec): JSONObject =
        JSONObject()
            .put("trigger", a.trigger.wire)
            .put("action", a.action.wire)
            .put("ease", a.ease.wire)
            .put("amount", a.amount.toDouble())
            .apply {
                if (a.speed != 100f) put("speed", a.speed.toDouble())
                if (a.angleDeg != 0f) put("angle", a.angleDeg.toDouble())
                if (a.trigger == AnimTrigger.BG_SCROLL) put("center", a.centerScreen)
                if (a.durationMs != 600) put("dur", a.durationMs)
                if (a.delayMs != 0) put("delay", a.delayMs)
                if (a.globalName.isNotEmpty()) put("global", a.globalName)
                if (a.keyframes.isNotEmpty()) {
                    put("kf", JSONArray().apply { a.keyframes.take(16).forEach { put(encodeKeyframe(it)) } })
                }
                if (a.bezier.size == 4 && a.bezier.all { it.isFinite() }) {
                    put("bezier", JSONArray().apply { a.bezier.forEach { put(it.toDouble()) } })
                }
                if (a.springStiffness != 180f) put("stiff", a.springStiffness.toDouble())
                if (a.springDamping != 18f) put("damp", a.springDamping.toDouble())
                if (a.repeatCount != 0) put("rep", a.repeatCount.coerceIn(0, 1000))
                if (a.alternate) put("alt", true)
            }

    private fun encodeKeyframe(k: AnimKeyframe): JSONObject =
        JSONObject()
            .put("p", k.pos.toDouble())
            .apply {
                if (k.dxDp != 0f) put("x", k.dxDp.toDouble())
                if (k.dyDp != 0f) put("y", k.dyDp.toDouble())
                if (k.scaleX != 1f) put("sx", k.scaleX.toDouble())
                if (k.scaleY != 1f) put("sy", k.scaleY.toDouble())
                if (k.rotationDeg != 0f) put("rot", k.rotationDeg.toDouble())
                if (k.rotXDeg != 0f) put("rx", k.rotXDeg.toDouble())
                if (k.rotYDeg != 0f) put("ry", k.rotYDeg.toDouble())
                if (k.alpha != 1f) put("a", k.alpha.toDouble())
                if (k.ease != AnimEase.STRAIGHT) put("ease", k.ease.wire)
                if (k.color.isNotEmpty()) put("c", k.color)
                if (k.pathTrim >= 0f) put("trim", k.pathTrim.toDouble())
            }

    private fun decodeKeyframes(arr: JSONArray?): List<AnimKeyframe> {
        if (arr == null) return emptyList()
        val out = ArrayList<AnimKeyframe>(minOf(arr.length(), 16))
        for (i in 0 until minOf(arr.length(), 16)) {
            val o = arr.optJSONObject(i) ?: continue
            val uniformS = if (o.has("s")) optFiniteDouble(o, "s", 1.0).toFloat() else null
            out +=
                AnimKeyframe(
                    pos = optFiniteDouble(o, "p", 0.0).toFloat().coerceIn(0f, 100f),
                    dxDp = optFiniteDouble(o, "x", 0.0).toFloat().coerceIn(-2000f, 2000f),
                    dyDp = optFiniteDouble(o, "y", 0.0).toFloat().coerceIn(-2000f, 2000f),
                    scaleX = optFiniteDouble(o, "sx", (uniformS ?: 1f).toDouble()).toFloat().coerceIn(0.05f, 8f),
                    scaleY = optFiniteDouble(o, "sy", (uniformS ?: 1f).toDouble()).toFloat().coerceIn(0.05f, 8f),
                    rotationDeg = optFiniteDouble(o, "rot", 0.0).toFloat().coerceIn(-1080f, 1080f),
                    rotXDeg = optFiniteDouble(o, "rx", 0.0).toFloat().coerceIn(-360f, 360f),
                    rotYDeg = optFiniteDouble(o, "ry", 0.0).toFloat().coerceIn(-360f, 360f),
                    alpha = optFiniteDouble(o, "a", 1.0).toFloat().coerceIn(0f, 1f),
                    ease = AnimEase.parse(o.optString("ease", "straight")),
                    color = normalizeColorHex(o.optString("c", ""), ""),
                    pathTrim = optFiniteDouble(o, "trim", -1.0).toFloat().let { if (it >= 0f) it.coerceIn(0f, 1f) else -1f },
                )
        }
        return out
    }

    private fun decodeAnims(arr: JSONArray?): List<AnimationSpec> {
        if (arr == null) return emptyList()
        val out = ArrayList<AnimationSpec>(minOf(arr.length(), 8))
        for (i in 0 until minOf(arr.length(), 8)) {
            val o = arr.optJSONObject(i) ?: continue
            val bezierList = ArrayList<Float>()
            o.optJSONArray("bezier")?.let { ba ->
                if (ba.length() == 4) {
                    var allFinite = true
                    for (j in 0 until 4) {
                        val v = ba.optDouble(j, Double.NaN).toFloat()
                        if (!v.isFinite()) { allFinite = false; break }
                        bezierList += v
                    }
                    if (!allFinite) bezierList.clear()
                }
            }
            out +=
                AnimationSpec(
                    trigger = AnimTrigger.parse(o.optString("trigger")),
                    action = AnimAction.parse(o.optString("action")),
                    ease = AnimEase.parse(o.optString("ease")),
                    amount = optFiniteDouble(o, "amount", 100.0).toFloat().coerceIn(-2000f, 2000f),
                    speed = optFiniteDouble(o, "speed", 100.0).toFloat().coerceIn(0f, 1000f),
                    angleDeg = optFiniteDouble(o, "angle", 0.0).toFloat().coerceIn(-360f, 360f),
                    centerScreen = o.optInt("center", 2).coerceIn(1, 9),
                    durationMs = o.optInt("dur", 600).coerceIn(80, 60000),
                    delayMs = o.optInt("delay", 0).coerceIn(0, 10000),
                    globalName = sanitizeInline(o.optString("global"), 128),
                    keyframes = decodeKeyframes(o.optJSONArray("kf")),
                    bezier = bezierList,
                    springStiffness = optFiniteDouble(o, "stiff", 180.0).toFloat().takeIf { it.isFinite() }?.coerceIn(1f, 1000f) ?: 180f,
                    springDamping = optFiniteDouble(o, "damp", 18.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 200f) ?: 18f,
                    repeatCount = o.optInt("rep", 0).coerceIn(0, 1000),
                    alternate = o.optBoolean("alt", false),
                )
        }
        return out
    }

    private fun decodeTransform(o: JSONObject?): LayerTransform {
        if (o == null) return LayerTransform()

        fun capExpr(raw: String, fallback: String): String {
            val s = raw.ifEmpty { fallback }
            return if (s.length > MAX_TRANSFORM_EXPR_CHARS) s.take(MAX_TRANSFORM_EXPR_CHARS) else s
        }

        return LayerTransform(
            anchor = Anchor.parse(o.optString("anchor")),
            xDp = capExpr(o.optString("x", "0"), "0"),
            yDp = capExpr(o.optString("y", "0"), "0"),
            width = SizeSpec.parse(o.optString("w").take(MAX_TRANSFORM_EXPR_CHARS), SizeSpec.WrapContent),
            height = SizeSpec.parse(o.optString("h").take(MAX_TRANSFORM_EXPR_CHARS), SizeSpec.WrapContent),
            rotationDeg = capExpr(o.optString("rot", "0"), "0"),
            scaleX = optFiniteDouble(o, "sx", 1.0).toFloat().coerceIn(0.05f, 8f),
            scaleY = optFiniteDouble(o, "sy", 1.0).toFloat().coerceIn(0.05f, 8f),
            opacity = capExpr(o.optString("alpha", "100"), "100"),
            paddingDp = optFiniteDouble(o, "pad", 0.0).toFloat().coerceIn(0f, 64f),
            visible = capExpr(o.optString("vis", "1"), "1"),
            whenSize = sanitizeInline(o.optString("when"), 64).lowercase(Locale.US),
            flexGrow = optFiniteDouble(o, "grow", 0.0).toFloat().coerceIn(0f, 12f),
            animations = decodeAnims(o.optJSONArray("anims")),
            originX = optFiniteDouble(o, "ox", 0.5).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
            originY = optFiniteDouble(o, "oy", 0.5).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
            rotXDeg = capExpr(o.optString("rx", "0"), "0"),
            rotYDeg = capExpr(o.optString("ry", "0"), "0"),
            perspectiveDp = optFiniteDouble(o, "persp", 600.0).toFloat().takeIf { it.isFinite() }?.coerceIn(100f, 4000f) ?: 600f,
            minWidthDp = optFiniteDouble(o, "minW", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 2000f) ?: 0f,
            maxWidthDp = optFiniteDouble(o, "maxW", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 2000f) ?: 0f,
            minHeightDp = optFiniteDouble(o, "minH", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 2000f) ?: 0f,
            maxHeightDp = optFiniteDouble(o, "maxH", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 2000f) ?: 0f,
            aspectRatio = optFiniteDouble(o, "ar", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 10f) ?: 0f,
        )
    }

    fun encodeKomponentJson(k: WidgetLayer.KomponentLayer): String = encodeLayer(k).toString(2)

    fun decodeKomponentJson(raw: String): WidgetLayer.KomponentLayer? {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return decodeLayer(obj, depth = 0, count = intArrayOf(0, 0, 0)) as? WidgetLayer.KomponentLayer
    }

    private fun encodeLayer(layer: WidgetLayer): JSONObject {
        val o =
            JSONObject()
                .put("id", layer.id)
                .put("name", layer.name)
                .put("t", encodeTransform(layer.transform))
                .apply {
                    if (layer.touch.type != TouchActionType.NONE) put("touch", encodeTouch(layer.touch))
                    if (layer.locked) put("locked", true)
                }
        when (layer) {
            is WidgetLayer.OverlapGroup ->
                o.put("type", "overlap")
                    .put("clip", layer.clipToBounds)
                    .put("clipRadius", layer.clipRadiusDp.toDouble())
                    .apply {
                        if (layer.pager) {
                            put("pager", true)
                            put("interval", clampPagerIntervalMs(layer.pagerIntervalMs))
                            if (layer.pagerTransition != PagerTransition.FADE) {
                                put("transition", layer.pagerTransition.wire)
                            }
                        }
                    }
                    .put("children", JSONArray().apply { layer.children.forEach { put(encodeLayer(it)) } })
            is WidgetLayer.StackGroup ->
                o.put("type", "stack")
                    .put("dir", layer.orientation.wire)
                    .put("align", layer.align.wire)
                    .put("dist", layer.distribute.wire)
                    .put("gap", layer.gapDp.toDouble())
                    .apply {
                        if (layer.wrap) put("wrap", true)
                        if (layer.crossGapDp > 0f) put("crossGap", layer.crossGapDp.toDouble())
                        if (layer.columns > 0) put("cols", layer.columns.coerceIn(0, 12))
                        if (layer.autoFitMinDp > 0f) put("autoFit", layer.autoFitMinDp.toDouble().coerceIn(0.0, 400.0))
                    }
                    .put("children", JSONArray().apply { layer.children.forEach { put(encodeLayer(it)) } })
            is WidgetLayer.TextLayer ->
                o.put("type", "text")
                    .put("text", layer.text)
                    .put("font", layer.fontFamily)
                    .put("weight", layer.weight)
                    .put("italic", layer.italic)
                    .put("size", layer.sizeSp.toDouble())
                    .put("color", layer.color)
                    .put("align", layer.align.wire)
                    .put("ls", layer.letterSpacing.toDouble())
                    .put("lh", layer.lineHeightMult.toDouble())
                    .put("maxLines", layer.maxLines)
                    .put("case", layer.caseMode.wire)
                    .put("fitWidth", layer.fitWidth)
                    .put("stroke", encodeStroke(layer.stroke))
                    .put("shadow", encodeShadow(layer.shadow))
                    .put("arcR", layer.arcRadiusDp.toDouble())
                    .put("arcStart", layer.arcStartDeg.toDouble())
                    .apply {
                        layer.textFill?.let { put("textFill", encodeFill(it)) }
                        if (layer.liveTimer.isNotEmpty()) put("liveTimer", layer.liveTimer)
                        if (layer.liveTimerFormat.isNotEmpty()) put("liveTimerFmt", layer.liveTimerFormat)
                        if (!layer.ellipsis) put("ellipsis", false)
                        if (layer.whiteSpace != "normal") put("ws", layer.whiteSpace)
                        layer.decoration?.takeUnless { it.isEmpty() }?.let { put("decoration", encodeTextDecoration(it)) }
                        if (layer.fontAxes.isNotEmpty()) {
                            val axesObj = JSONObject()
                            var axisCount = 0
                            for ((tag, value) in layer.fontAxes) {
                                if (axisCount >= 8) break
                                val cleanTag = tag.take(4)
                                if (cleanTag.length == 4 && value.isFinite()) {
                                    axesObj.put(cleanTag, value.toDouble())
                                    axisCount++
                                }
                            }
                            if (axesObj.length() > 0) put("axes", axesObj)
                        }
                        if (layer.wordSpacingDp != 0f) put("wordSp", layer.wordSpacingDp.toDouble().coerceIn(-16.0, 64.0))
                        if (layer.shadows.isNotEmpty()) {
                            put("shadows", JSONArray().apply { layer.shadows.take(6).forEach { put(encodeShadow(it)) } })
                        }
                        if (layer.textImage.isNotEmpty()) put("textImg", layer.textImage.take(256))
                        if (layer.pathData.isNotEmpty()) put("pathD", layer.pathData.take(8192))
                        if (layer.pathOffsetPct != 0f) put("pathOff", layer.pathOffsetPct.toDouble().coerceIn(-100.0, 100.0))
                        if (layer.minSizeSp != 0f) put("minSp", layer.minSizeSp.toDouble().coerceIn(4.0, 200.0))
                        if (layer.maxSizeSp != 0f) put("maxSp", layer.maxSizeSp.toDouble().coerceIn(4.0, 300.0))
                    }
            is WidgetLayer.ShapeLayer ->
                o.put("type", "shape")
                    .put("kind", layer.kind.wire)
                    .put("radius", layer.cornerRadiusDp.toDouble())
                    .apply { if (layer.cornerRadiiDp.size == 4) put("radii", JSONArray(layer.cornerRadiiDp.map { it.toDouble() })) }
                    .put("startAngle", layer.startAngleDeg)
                    .put("sweepAngle", layer.sweepAngleDeg)
                    .put("sides", layer.sides)
                    .put("fill", encodeFill(layer.fill))
                    .put("stroke", encodeStroke(layer.stroke))
                    .apply {
                        layer.sideBorders?.takeUnless { it.isEmpty() }?.let { put("sideBorders", encodeSideBorders(it)) }
                        if (layer.shadows.isNotEmpty()) put("shadows", JSONArray().apply { layer.shadows.take(4).forEach { put(encodeShadow(it)) } })
                        if (layer.blurBehindDp > 0f) put("blurBehind", layer.blurBehindDp.toDouble())
                        if (layer.outline.widthDp > 0f) {
                            put("outline", encodeStroke(layer.outline))
                            if (layer.outlineOffsetDp != 0f) put("outlineOffset", layer.outlineOffsetDp.toDouble())
                        }
                        if (layer.fills.isNotEmpty()) {
                            put("fills", JSONArray().apply { layer.fills.take(6).forEach { put(encodeFill(it)) } })
                        }
                        if (layer.innerRatio != 0.45f) put("innerRatio", layer.innerRatio.toDouble().coerceIn(0.1, 0.95))
                        if (layer.superellipseExp != 4f) put("exp", layer.superellipseExp.toDouble().coerceIn(1.0, 12.0))
                        if (layer.glowRadiusDp > 0f) put("glowR", layer.glowRadiusDp.toDouble().coerceIn(0.0, 32.0))
                        if (layer.glowColor.isNotEmpty()) put("glowC", layer.glowColor)
                    }
                    .put("shadow", encodeShadow(layer.shadow))
                    .put("clipMode", layer.clipMode.wire)
                    .put("blend", layer.blendMode.wire)
            is WidgetLayer.ProgressLayer ->
                o.put("type", "progress")
                    .put("kind", layer.kind.wire)
                    .put("value", layer.value)
                    .put("min", layer.min)
                    .put("max", layer.max)
                    .put("startAngle", layer.startAngleDeg.toDouble())
                    .put("sweepAngle", layer.sweepAngleDeg.toDouble())
                    .put("thickness", layer.thicknessDp.toDouble())
                    .put("roundCap", layer.roundedCap)
                    .put("segments", layer.segments)
                    .put("gap", layer.gapDp.toDouble())
                    .put("track", layer.trackColor)
                    .put("fill", layer.fillColor)
                    .put("endFill", layer.endFillColor)
                    .put("dotSeries", layer.dotSeries)
                    .put("dotLabels", JSONArray(layer.dotLabels))
                    .apply {
                        if (layer.values.isNotEmpty()) put("vals", JSONArray().apply { layer.values.take(5).forEach { put(it) } })
                        if (layer.colors.isNotEmpty()) put("colors", JSONArray().apply { layer.colors.take(5).forEach { put(it) } })
                        if (layer.maxValues.isNotEmpty()) put("maxVals", JSONArray().apply { layer.maxValues.take(5).forEach { put(it) } })
                        if (layer.ringGapDp != 4f) put("ringGap", layer.ringGapDp.toDouble())
                        if (layer.showTicks) put("ticks", true)
                        if (layer.needleColor.isNotEmpty()) put("needleC", layer.needleColor)
                    }
            is WidgetLayer.ClockLayer ->
                o.put("type", "clock")
                    .put("style", layer.style.wire)
                    .put("tz", layer.timezone)
                    .put("brand", layer.brandLabel)
                    .put("showDate", layer.showDate)
                    .put("showSec", layer.showSeconds)
                    .apply { if (layer.live) put("live", true) }
                    .put("dial", layer.dialColor)
                    .put("tick", layer.tickColor)
                    .put("hand", layer.handColor)
                    .put("accent", layer.accentColor)
                    .apply {
                        if (layer.handShape != ClockHandShape.ROUND) put("handShape", layer.handShape.wire)
                        if (layer.handWidth != 1f) put("handWidth", layer.handWidth.toDouble())
                        if (layer.hourLenPct != 52f) put("hourLen", layer.hourLenPct.toDouble())
                        if (layer.minuteLenPct != 76f) put("minLen", layer.minuteLenPct.toDouble())
                        if (layer.secondLenPct != 80f) put("secLen", layer.secondLenPct.toDouble())
                    }
            is WidgetLayer.ChartLayer ->
                o.put("type", "chart")
                    .put("kind", layer.kind.wire)
                    .put("source", layer.source)
                    .put("stroke", layer.strokeColor)
                    .put("accent", layer.accentColor)
                    .put("smooth", layer.smooth)
                    .put("minLabel", layer.minLabel)
                    .put("maxLabel", layer.maxLabel)
                    .apply {
                        if (layer.colors.isNotEmpty()) put("colors", JSONArray().apply { layer.colors.take(12).forEach { put(it) } })
                        if (layer.labels.isNotEmpty()) put("labels", JSONArray().apply { layer.labels.take(16).forEach { put(it) } })
                        if (layer.thresholdValue.isFinite()) put("thresh", layer.thresholdValue.toDouble())
                        if (layer.thresholdColor != "#EF4444") put("threshC", layer.thresholdColor)
                        if (layer.showMarkers) put("markers", true)
                        if (layer.showLabels) put("showLabels", true)
                        if (layer.showGrid) put("grid", true)
                        if (layer.minVal.isFinite()) put("minV", layer.minVal.toDouble())
                        if (layer.maxVal.isFinite()) put("maxV", layer.maxVal.toDouble())
                        if (layer.donutRatio != 0.58f) put("donutR", layer.donutRatio.toDouble().coerceIn(0.15, 0.88))
                    }
            is WidgetLayer.IconLayer ->
                o.put("type", "icon")
                    .put("icon", layer.icon)
                    .put("color", layer.color)
                    .put("sw", layer.strokeWidthDp.toDouble())
            is WidgetLayer.ImageLayer ->
                o.put("type", "image")
                    .put("source", layer.source)
                    .put("scale", layer.scaleMode.wire)
                    .put("mask", layer.mask.wire)
                    .put("radius", layer.cornerRadiusDp.toDouble())
                    .apply {
                        if (layer.cornerRadiiDp.size == 4) put("radii", JSONArray(layer.cornerRadiiDp.map { it.toDouble() }))
                        if (layer.posX != 0.5f) put("posX", layer.posX.toDouble())
                        if (layer.posY != 0.5f) put("posY", layer.posY.toDouble())
                        if (layer.repeat != "no-repeat") put("repeat", layer.repeat)
                        if (layer.tileWidthDp > 0f) put("tileW", layer.tileWidthDp.toDouble())
                        if (layer.tileHeightDp > 0f) put("tileH", layer.tileHeightDp.toDouble())
                    }
                    .put("tint", layer.tintColor)
                    .put("gray", layer.grayscale)
                    .put("blur", layer.blurRadiusDp.toDouble())
                    .put("sat", layer.saturation.toDouble())
                    .put("bright", layer.brightness.toDouble())
                    .put("contrast", layer.contrast.toDouble())
                    .put("sepia", layer.sepia)
                    .put("invert", layer.invert)
                    .put("blend", layer.blendMode.wire)
                    .apply {
                        if (layer.hueRotateDeg != 0f) put("hue", layer.hueRotateDeg.toDouble().coerceIn(-360.0, 360.0))
                        if (layer.colorMatrix.size == 20 && layer.colorMatrix.all { it.isFinite() }) {
                            put("cm", JSONArray().apply { layer.colorMatrix.forEach { put(it.toDouble()) } })
                        }
                        if (layer.glowRadiusDp > 0f) put("glowR", layer.glowRadiusDp.toDouble().coerceIn(0.0, 32.0))
                        if (layer.glowColor.isNotEmpty()) put("glowC", layer.glowColor)
                    }
            is WidgetLayer.KomponentLayer ->
                o.put("type", "komponent")
                    .put("globals", JSONArray().apply { layer.globals.forEach { put(encodeGlobal(it)) } })
                    .put("children", JSONArray().apply { layer.children.forEach { put(encodeLayer(it)) } })
            is WidgetLayer.CalendarLayer ->
                o.put("type", "calendar")
                    .put("monday", layer.startOnMonday)
                    .put("header", layer.showHeader)
                    .put("headerFmt", layer.headerFormat)
                    .put("text", layer.textColor)
                    .put("muted", layer.mutedColor)
                    .put("accent", layer.accentColor)
                    .put("todayText", layer.todayTextColor)
                    .put("weekend", layer.weekendColor)
            is WidgetLayer.PathLayer ->
                o.put("type", "path")
                    .put("d", layer.pathData)
                    .put("vbW", layer.viewBoxW.toDouble())
                    .put("vbH", layer.viewBoxH.toDouble())
                    .put("fillRule", layer.fillRule)
                    .put("fill", encodeFill(layer.fill))
                    .put("stroke", encodeStroke(layer.stroke))
                    .put("shadow", encodeShadow(layer.shadow))
                    .put("clipMode", layer.clipMode.wire)
                    .put("blend", layer.blendMode.wire)
                    .apply {
                        if (layer.booleanOp.isNotEmpty()) put("boolOp", layer.booleanOp)
                        if (layer.booleanPaths.isNotEmpty()) {
                            put("boolPaths", JSONArray().apply {
                                layer.booleanPaths.take(8).forEach { put(it.take(8192)) }
                            })
                        }
                        if (layer.trimStart != "0") put("trimStart", layer.trimStart)
                        if (layer.trimEnd != "1") put("trimEnd", layer.trimEnd)
                        if (layer.glowRadiusDp > 0f) put("glowR", layer.glowRadiusDp.toDouble().coerceIn(0.0, 32.0))
                        if (layer.glowColor.isNotEmpty()) put("glowC", layer.glowColor)
                    }
            is WidgetLayer.RepeatLayer ->
                o.put("type", "repeat")
                    .put("source", layer.source)
                    .put("itemVar", layer.itemVar)
                    .put("limit", layer.limit)
                    .put("dir", layer.orientation.wire)
                    .put("align", layer.align.wire)
                    .put("gap", layer.gapDp.toDouble())
                    .apply {
                        if (layer.scrollable) put("scroll", true)
                        if (layer.filterExpr.isNotEmpty()) put("filter", layer.filterExpr)
                        if (layer.sortBy.isNotEmpty()) put("sortBy", layer.sortBy)
                        if (layer.sortDir != "asc") put("sortDir", layer.sortDir)
                        if (layer.columns != 1) put("cols", layer.columns.coerceIn(1, 6))
                        if (layer.emptyText.isNotEmpty()) put("empty", layer.emptyText)
                    }
                    .put("children", JSONArray().apply { layer.children.forEach { put(encodeLayer(it)) } })
            is WidgetLayer.HeatmapLayer ->
                o.put("type", "heatmap")
                    .put("source", layer.source)
                    .put("cols", layer.cols)
                    .put("rows", layer.rows)
                    .put("gap", layer.gapDp.toDouble())
                    .put("radius", layer.radiusDp.toDouble())
                    .put("empty", layer.emptyColor)
                    .put("accent", layer.accentColor)
            is WidgetLayer.QrLayer ->
                o.put("type", "qr")
                    .put("value", layer.value)
                    .put("fg", layer.fgColor)
                    .put("bg", layer.bgColor)
                    .put("quiet", layer.quietZone)
            is WidgetLayer.VisualizerLayer ->
                o.put("type", "visualizer")
                    .put("style", layer.style)
                    .put("bars", layer.bars)
                    .put("gap", layer.gapDp.toDouble())
                    .put("radius", layer.radiusDp.toDouble())
                    .put("minH", layer.minHeightPct.toDouble())
                    .put("fill", encodeFill(layer.fill))
            is WidgetLayer.ShaderLayer ->
                o.put("type", "shader")
                    .put("shader", layer.shader)
                    .apply {
                        if (layer.colors.isNotEmpty()) put("colors", JSONArray(layer.colors.take(VWGT_MAX_SHADER_COLORS)))
                        if (layer.speed != "1") put("speed", layer.speed)
                        if (layer.intensity != "1") put("intensity", layer.intensity)
                        if (layer.scale != "1") put("scale", layer.scale)
                        if (layer.cornerRadiusDp > 0f) put("radius", layer.cornerRadiusDp.toDouble())
                        if (layer.blendMode != BlendModeKind.NORMAL) put("blend", layer.blendMode.wire)
                    }
            is WidgetLayer.ParticleLayer ->
                o.put("type", "particles")
                    .put("emitter", layer.emitter)
                    .apply {
                        if (layer.count != 48) put("count", layer.count.coerceIn(4, VWGT_MAX_PARTICLES))
                        if (layer.speed != "1") put("speed", layer.speed)
                        if (layer.gravityX != 0f) put("gx", layer.gravityX.toDouble().coerceIn(-400.0, 400.0))
                        if (layer.gravityY != 0f) put("gy", layer.gravityY.toDouble().coerceIn(-400.0, 400.0))
                        if (layer.spreadDeg != 360f) put("spread", layer.spreadDeg.toDouble().coerceIn(0.0, 360.0))
                        if (layer.sizeMinDp != 2f) put("sizeMin", layer.sizeMinDp.toDouble().coerceIn(1.0, 32.0))
                        if (layer.sizeMaxDp != 6f) put("sizeMax", layer.sizeMaxDp.toDouble().coerceIn(1.0, 48.0))
                        if (layer.shape != "circle") put("shape", layer.shape)
                        if (layer.colors.isNotEmpty()) put("colors", JSONArray(layer.colors.take(VWGT_MAX_PARTICLE_COLORS)))
                        if (layer.turbulence != 0.4f) put("turb", layer.turbulence.toDouble().coerceIn(0.0, 4.0))
                        if (!layer.gyroReact) put("gyro", false)
                        if (layer.touchReact != "repel") put("touchReact", layer.touchReact)
                        if (layer.audioReact) put("audio", true)
                        if (layer.bounce) put("bounce", true)
                        if (!layer.fadeEdges) put("fade", false)
                        if (layer.seed != 1337) put("seed", layer.seed)
                        if (layer.blendMode != BlendModeKind.NORMAL) put("blend", layer.blendMode.wire)
                    }
        }
        return o
    }

    private fun decodeLayer(o: JSONObject, depth: Int, count: IntArray): WidgetLayer? {
        if (depth > VWGT_MAX_DEPTH || count[0] >= VWGT_MAX_LAYERS) return null
        count[0]++
        val id = sanitizeId(o.optString("id")).ifEmpty { newLayerId("ly") }
        val name = sanitizeInline(o.optString("name"), 40).ifEmpty { "Layer" }
        val t = decodeTransform(o.optJSONObject("t") ?: o.optJSONObject("transform"))
        val touch = decodeTouch(o.optJSONObject("touch"))
        val locked = o.optBoolean("locked", false)

        fun decodeChildren(): List<WidgetLayer> {
            val arr = o.optJSONArray("children") ?: return emptyList()
            val out = ArrayList<WidgetLayer>(minOf(arr.length(), VWGT_MAX_LAYERS))
            for (i in 0 until arr.length()) {
                if (count[0] >= VWGT_MAX_LAYERS) break
                val child = arr.optJSONObject(i)?.let { decodeLayer(it, depth + 1, count) }
                if (child != null) out += child
            }
            return out
        }

        return when (o.optString("type").lowercase(Locale.US)) {
            "overlap" -> {
                val isPager = o.optBoolean("pager", false)
                val kids = decodeChildren()
                val rawInterval =
                    when (val iv = o.opt("interval")) {
                        is String -> {
                            val low = iv.trim().lowercase(Locale.US)
                            if (low == "manual" || low == "tap" || low == "off") 0 else low.toIntOrNull() ?: VWGT_DEFAULT_PAGER_INTERVAL_MS
                        }
                        is Number -> iv.toInt()
                        else -> VWGT_DEFAULT_PAGER_INTERVAL_MS
                    }
                WidgetLayer.OverlapGroup(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    clipToBounds = o.optBoolean("clip", false),
                    clipRadiusDp = optFiniteDouble(o, "clipRadius", 0.0).toFloat().coerceIn(0f, 64f),
                    pager = isPager,
                    pagerIntervalMs = clampPagerIntervalMs(rawInterval),
                    pagerTransition = PagerTransition.parse(o.optString("transition")),
                    children = if (isPager) capPagerPages(kids) else kids,
                )
            }
            "stack" ->
                WidgetLayer.StackGroup(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    orientation = StackOrientation.parse(o.optString("dir").ifEmpty { o.optString("direction").ifEmpty { o.optString("orientation") } }),
                    align = CrossAlign.parse(o.optString("align")),
                    distribute = StackDistribute.parse(o.optString("dist").ifEmpty { o.optString("distribute") }),
                    gapDp = (if (o.has("gap")) optFiniteDouble(o, "gap", 6.0) else optFiniteDouble(o, "spacing", 6.0)).toFloat().coerceIn(0f, 64f),
                    children = decodeChildren(),
                    wrap = o.optBoolean("wrap", false),
                    crossGapDp = optFiniteDouble(o, "crossGap", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 64f) ?: 0f,
                    columns = o.optInt("cols", 0).coerceIn(0, 12),
                    autoFitMinDp = optFiniteDouble(o, "autoFit", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 400f) ?: 0f,
                )
            "text" -> {
                val fontAxes = LinkedHashMap<String, Float>()
                o.optJSONObject("axes")?.let { axesObj ->
                    val keys = axesObj.keys()
                    var axisCount = 0
                    while (keys.hasNext() && axisCount < 8) {
                        val rawTag = keys.next()
                        val tag = rawTag.take(4)
                        if (tag.length == 4) {
                            val v = optFiniteDouble(axesObj, rawTag, Double.NaN).toFloat()
                            if (v.isFinite()) {
                                fontAxes[tag] = v
                                axisCount++
                            }
                        }
                    }
                }
                val textShadows = ArrayList<ShadowSpec>()
                o.optJSONArray("shadows")?.let { sa ->
                    for (i in 0 until minOf(sa.length(), 6)) {
                        sa.optJSONObject(i)?.let { textShadows += decodeShadow(it) }
                    }
                }
                WidgetLayer.TextLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    text = o.optString("text", "").take(512),
                    fontFamily = sanitizeInline(o.optString("font").ifEmpty { o.optString("fontFamily", "sans") }, 64).ifEmpty { "sans" },
                    weight = o.optInt("weight", 400).coerceIn(100, 900),
                    italic = o.optBoolean("italic", false),
                    sizeSp = (if (o.has("size")) optFiniteDouble(o, "size", 16.0) else optFiniteDouble(o, "fontSize", 16.0)).toFloat().coerceIn(6f, 160f),
                    color = normalizeColorHex(o.optString("color", "#1A1B1D"), "#1A1B1D"),
                    align = TextAlignMode.parse(o.optString("align")),
                    letterSpacing = optFiniteDouble(o, "ls", 0.0).toFloat().coerceIn(-0.2f, 0.8f),
                    lineHeightMult = optFiniteDouble(o, "lh", 1.15).toFloat().coerceIn(0.8f, 2.5f),
                    maxLines = o.optInt("maxLines", 1).coerceIn(1, 12),
                    caseMode = TextCaseMode.parse(o.optString("case")),
                    fitWidth = o.optBoolean("fitWidth", false),
                    stroke = decodeStroke(o.optJSONObject("stroke")),
                    shadow = decodeShadow(o.optJSONObject("shadow")),
                    arcRadiusDp = optFiniteDouble(o, "arcR", 0.0).toFloat().coerceIn(-400f, 400f),
                    arcStartDeg = finiteFloat(optFiniteDouble(o, "arcStart", -90.0), -90f),
                    textFill = o.optJSONObject("textFill")?.let { decodeFill(it, "#1A1B1D") },
                    liveTimer = sanitizeInline(o.optString("liveTimer"), 64),
                    liveTimerFormat = sanitizeInline(o.optString("liveTimerFmt"), 64),
                    ellipsis = o.optBoolean("ellipsis", true),
                    whiteSpace = TextLayoutSupport.sanitizeWhiteSpace(o.optString("ws", "normal")),
                    decoration = decodeTextDecoration(o.optJSONObject("decoration")),
                    fontAxes = fontAxes,
                    wordSpacingDp = optFiniteDouble(o, "wordSp", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-16f, 64f) ?: 0f,
                    shadows = textShadows,
                    textImage = sanitizeInline(o.optString("textImg"), 256),
                    pathData = o.optString("pathD", "").take(8192),
                    pathOffsetPct = optFiniteDouble(o, "pathOff", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-100f, 100f) ?: 0f,
                    minSizeSp = optFiniteDouble(o, "minSp", 0.0).toFloat().takeIf { it.isFinite() && it > 0f }?.coerceIn(4f, 200f) ?: 0f,
                    maxSizeSp = optFiniteDouble(o, "maxSp", 0.0).toFloat().takeIf { it.isFinite() && it > 0f }?.coerceIn(4f, 300f) ?: 0f,
                )
            }
            "shape" -> {
                val radii = ArrayList<Float>()
                o.optJSONArray("radii")?.let { ra ->
                    if (ra.length() == 4) {
                        for (i in 0 until 4) {
                            val v = ra.optDouble(i, 0.0)
                            radii += (if (v.isFinite()) v else 0.0).toFloat().coerceIn(0f, 200f)
                        }
                    }
                }
                val shadows = ArrayList<ShadowSpec>()
                o.optJSONArray("shadows")?.let { sa ->
                    for (i in 0 until minOf(sa.length(), 4)) {
                        sa.optJSONObject(i)?.let { shadows += decodeShadow(it) }
                    }
                }
                val fills = ArrayList<FillSpec>()
                o.optJSONArray("fills")?.let { fa ->
                    for (i in 0 until minOf(fa.length(), 6)) {
                        fa.optJSONObject(i)?.let { fills += decodeFill(it, "#EDEAE4") }
                    }
                }
                WidgetLayer.ShapeLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    kind = ShapeKind.parse(o.optString("kind").ifEmpty { o.optString("shape") }),
                    cornerRadiusDp = (if (o.has("radius")) optFiniteDouble(o, "radius", 16.0) else optFiniteDouble(o, "cornerRadius", 16.0)).toFloat().coerceIn(0f, 200f),
                    cornerRadiiDp = radii,
                    startAngleDeg = o.optString("startAngle", "-90"),
                    sweepAngleDeg = o.optString("sweepAngle", "270"),
                    sides = o.optInt("sides", 6).coerceIn(3, 16),
                    fill = decodeFillAny(o.opt("fill") ?: o.opt("color"), "#EDEAE4"),
                    stroke = decodeStroke(o.optJSONObject("stroke")),
                    sideBorders = decodeSideBorders(o.optJSONObject("sideBorders")),
                    shadow = decodeShadow(o.optJSONObject("shadow")),
                    shadows = shadows,
                    blurBehindDp = optFiniteDouble(o, "blurBehind", 0.0).toFloat().coerceIn(0f, VWGT_MAX_BLUR_RADIUS_DP),
                    outline = decodeStroke(o.optJSONObject("outline")),
                    outlineOffsetDp = optFiniteDouble(o, "outlineOffset", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-32f, 64f) ?: 0f,
                    clipMode = ClipMode.parse(o.optString("clipMode")),
                    blendMode = BlendModeKind.parse(o.optString("blend")),
                    fills = fills,
                    innerRatio = optFiniteDouble(o, "innerRatio", 0.45).toFloat().takeIf { it.isFinite() }?.coerceIn(0.1f, 0.95f) ?: 0.45f,
                    superellipseExp = optFiniteDouble(o, "exp", 4.0).toFloat().takeIf { it.isFinite() }?.coerceIn(1f, 12f) ?: 4f,
                    glowRadiusDp = optFiniteDouble(o, "glowR", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 32f) ?: 0f,
                    glowColor = normalizeColorHex(o.optString("glowC", ""), ""),
                )
            }
            "progress" -> {
                val labels = ArrayList<String>()
                o.optJSONArray("dotLabels")?.let { la ->
                    for (i in 0 until minOf(la.length(), 24)) labels += sanitizeInline(la.optString(i), 6)
                }
                val progValues = ArrayList<String>()
                when (val va = o.opt("vals")) {
                    is JSONArray -> {
                        for (i in 0 until minOf(va.length(), 5)) progValues += sanitizeInline(va.optString(i), 64)
                    }
                    is String -> {
                        for (s in va.split(',')) {
                            if (progValues.size >= 5) break
                            val t = sanitizeInline(s, 64)
                            if (t.isNotEmpty()) progValues += t
                        }
                    }
                }
                val progColors = ArrayList<String>()
                o.optJSONArray("colors")?.let { ca ->
                    for (i in 0 until minOf(ca.length(), 5)) {
                        val c = normalizeColorHex(ca.optString(i), "")
                        if (c.isNotEmpty()) progColors += c
                    }
                }
                val progMaxValues = ArrayList<String>()
                when (val ma = o.opt("maxVals")) {
                    is JSONArray -> {
                        for (i in 0 until minOf(ma.length(), 5)) progMaxValues += sanitizeInline(ma.optString(i), 64)
                    }
                    is String -> {
                        for (s in ma.split(',')) {
                            if (progMaxValues.size >= 5) break
                            val t = sanitizeInline(s, 64)
                            if (t.isNotEmpty()) progMaxValues += t
                        }
                    }
                }
                WidgetLayer.ProgressLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    kind = ProgressKind.parse(o.optString("kind")),
                    value = o.optString("value", "50"),
                    min = o.optString("min", "0"),
                    max = o.optString("max", "100"),
                    startAngleDeg = finiteFloat(optFiniteDouble(o, "startAngle", -90.0), -90f),
                    sweepAngleDeg = finiteFloat(optFiniteDouble(o, "sweepAngle", 360.0), 360f).coerceIn(10f, 360f),
                    thicknessDp = optFiniteDouble(o, "thickness", 8.0).toFloat().coerceIn(2f, 40f),
                    roundedCap = o.optBoolean("roundCap", true),
                    segments = o.optInt("segments", 12).coerceIn(2, 32),
                    gapDp = optFiniteDouble(o, "gap", 4.0).toFloat().coerceIn(0f, 24f),
                    trackColor = o.optString("track", "#261A1B1D"),
                    fillColor = o.optString("fill", "#E8721C"),
                    endFillColor = o.optString("endFill", ""),
                    dotSeries = o.optString("dotSeries", ""),
                    dotLabels = labels,
                    values = progValues,
                    colors = progColors,
                    maxValues = progMaxValues,
                    ringGapDp = optFiniteDouble(o, "ringGap", 4.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 24f) ?: 4f,
                    showTicks = o.optBoolean("ticks", false),
                    needleColor = normalizeColorHex(o.optString("needleC", ""), ""),
                )
            }
            "clock" ->
                WidgetLayer.ClockLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    style = ClockStyle.parse(o.optString("style")),
                    timezone = o.optString("tz", ""),
                    brandLabel = o.optString("brand", "VULCAN").take(32),
                    showDate = o.optBoolean("showDate", true),
                    showSeconds = o.optBoolean("showSec", false),
                    live = o.optBoolean("live", false),
                    dialColor = o.optString("dial", "#00000000"),
                    tickColor = o.optString("tick", "#1A1B1D"),
                    handColor = o.optString("hand", "#1A1B1D"),
                    accentColor = o.optString("accent", "#E8721C"),
                    handShape = ClockHandShape.parse(o.optString("handShape")),
                    handWidth = optFiniteDouble(o, "handWidth", 1.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0.25f, 4f) ?: 1f,
                    hourLenPct = optFiniteDouble(o, "hourLen", 52.0).toFloat().takeIf { it.isFinite() }?.coerceIn(10f, 100f) ?: 52f,
                    minuteLenPct = optFiniteDouble(o, "minLen", 76.0).toFloat().takeIf { it.isFinite() }?.coerceIn(10f, 100f) ?: 76f,
                    secondLenPct = optFiniteDouble(o, "secLen", 80.0).toFloat().takeIf { it.isFinite() }?.coerceIn(10f, 100f) ?: 80f,
                )
            "chart" -> {
                val chartColors = ArrayList<String>()
                o.optJSONArray("colors")?.let { ca ->
                    for (i in 0 until minOf(ca.length(), 12)) {
                        val c = normalizeColorHex(ca.optString(i), "")
                        if (c.isNotEmpty()) chartColors += c
                    }
                }
                val chartLabels = ArrayList<String>()
                o.optJSONArray("labels")?.let { la ->
                    for (i in 0 until minOf(la.length(), 16)) {
                        chartLabels += sanitizeInline(la.optString(i), 32)
                    }
                }
                WidgetLayer.ChartLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    kind = ChartKind.parse(o.optString("kind")),
                    source = o.optString("source", "battery.history").take(128),
                    strokeColor = o.optString("stroke", "#1A1B1D"),
                    accentColor = o.optString("accent", "#E8721C"),
                    smooth = o.optBoolean("smooth", true),
                    minLabel = o.optString("minLabel", "").take(32),
                    maxLabel = o.optString("maxLabel", "").take(32),
                    colors = chartColors,
                    labels = chartLabels,
                    thresholdValue = finiteFloat(optFiniteDouble(o, "thresh", Double.NaN)),
                    thresholdColor = normalizeColorHex(o.optString("threshC", "#EF4444"), "#EF4444"),
                    showMarkers = o.optBoolean("markers", false),
                    showLabels = o.optBoolean("showLabels", false),
                    showGrid = o.optBoolean("grid", false),
                    minVal = finiteFloat(optFiniteDouble(o, "minV", Double.NaN)),
                    maxVal = finiteFloat(optFiniteDouble(o, "maxV", Double.NaN)),
                    donutRatio = optFiniteDouble(o, "donutR", 0.58).toFloat().takeIf { it.isFinite() }?.coerceIn(0.15f, 0.88f) ?: 0.58f,
                )
            }
            "icon" ->
                WidgetLayer.IconLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    icon = o.optString("icon", "sun").take(MAX_SVG_PATH_CHARS + 8),
                    color = o.optString("color", "#1A1B1D"),
                    strokeWidthDp = optFiniteDouble(o, "sw", 1.9).toFloat().coerceIn(0.8f, 4f),
                )
            "image" -> {
                val rawSrc = o.optString("source", "")
                val safeSrc =
                    when {
                        rawSrc.startsWith("data:image/") -> if (TextLayoutSupport.isSafeDataImageUri(rawSrc)) rawSrc else ""
                        else -> rawSrc.take(256)
                    }
                val imgRadii = ArrayList<Float>()
                o.optJSONArray("radii")?.let { ra ->
                    if (ra.length() == 4) {
                        for (i in 0 until 4) {
                            val v = ra.optDouble(i, 0.0)
                            imgRadii += (if (v.isFinite()) v else 0.0).toFloat().coerceIn(0f, 120f)
                        }
                    }
                }
                val colorMatrix = ArrayList<Float>()
                o.optJSONArray("cm")?.let { ca ->
                    if (ca.length() == 20) {
                        var allFinite = true
                        for (i in 0 until 20) {
                            val v = ca.optDouble(i, Double.NaN).toFloat()
                            if (!v.isFinite()) { allFinite = false; break }
                            colorMatrix += v
                        }
                        if (!allFinite) colorMatrix.clear()
                    }
                }
                WidgetLayer.ImageLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    source = safeSrc,
                    scaleMode = ImageScaleMode.parse(o.optString("scale")),
                    mask = ImageMask.parse(o.optString("mask")),
                    cornerRadiusDp = optFiniteDouble(o, "radius", 14.0).toFloat().coerceIn(0f, 120f),
                    cornerRadiiDp = imgRadii,
                    posX = optFiniteDouble(o, "posX", 0.5).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
                    posY = optFiniteDouble(o, "posY", 0.5).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
                    repeat = TextLayoutSupport.sanitizeBgRepeat(o.optString("repeat", "no-repeat")),
                    tileWidthDp = optFiniteDouble(o, "tileW", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1200f) ?: 0f,
                    tileHeightDp = optFiniteDouble(o, "tileH", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 1200f) ?: 0f,
                    tintColor = o.optString("tint", ""),
                    grayscale = o.optBoolean("gray", false),
                    blurRadiusDp = optFiniteDouble(o, "blur", 0.0).toFloat().coerceIn(0f, 32f),
                    saturation = optFiniteDouble(o, "sat", 100.0).toFloat().coerceIn(0f, 250f),
                    brightness = optFiniteDouble(o, "bright", 0.0).toFloat().coerceIn(-100f, 100f),
                    contrast = optFiniteDouble(o, "contrast", 100.0).toFloat().coerceIn(10f, 250f),
                    sepia = o.optBoolean("sepia", false),
                    invert = o.optBoolean("invert", false),
                    blendMode = BlendModeKind.parse(o.optString("blend")),
                    hueRotateDeg = optFiniteDouble(o, "hue", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-360f, 360f) ?: 0f,
                    colorMatrix = colorMatrix,
                    glowRadiusDp = optFiniteDouble(o, "glowR", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 32f) ?: 0f,
                    glowColor = normalizeColorHex(o.optString("glowC", ""), ""),
                )
            }
            "komponent" ->
                WidgetLayer.KomponentLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    globals = decodeGlobals(o.optJSONArray("globals")),
                    children = decodeChildren(),
                )
            "calendar" ->
                WidgetLayer.CalendarLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    startOnMonday = o.optBoolean("monday", true),
                    showHeader = o.optBoolean("header", true),
                    headerFormat = sanitizeInline(o.optString("headerFmt", "MMMM yyyy"), 32).ifEmpty { "MMMM yyyy" },
                    textColor = normalizeColorHex(o.optString("text", "#1A1B1D"), "#1A1B1D"),
                    mutedColor = normalizeColorHex(o.optString("muted", "#8862666D"), "#8862666D"),
                    accentColor = normalizeColorHex(o.optString("accent", "#E8721C"), "#E8721C"),
                    todayTextColor = normalizeColorHex(o.optString("todayText", "#FFFFFF"), "#FFFFFF"),
                    weekendColor = normalizeColorHex(o.optString("weekend", "#62666D"), "#62666D"),
                )
            "path" -> {
                val boolPaths = ArrayList<String>()
                o.optJSONArray("boolPaths")?.let { ba ->
                    for (i in 0 until minOf(ba.length(), 8)) {
                        val p = ba.optString(i, "").take(8192)
                        if (p.isNotEmpty()) boolPaths += p
                    }
                }
                val rawBoolOp = o.optString("boolOp", "").lowercase(Locale.US)
                val boolOp = if (rawBoolOp in setOf("union", "difference", "intersect", "xor")) rawBoolOp else ""
                WidgetLayer.PathLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    pathData = o.optString("d", "").take(4096),
                    viewBoxW = optFiniteDouble(o, "vbW", 24.0).toFloat().coerceIn(1f, 4096f),
                    viewBoxH = optFiniteDouble(o, "vbH", 24.0).toFloat().coerceIn(1f, 4096f),
                    fillRule = if (o.optString("fillRule").equals("evenodd", true)) "evenodd" else "nonzero",
                    fill = decodeFillAny(o.opt("fill"), "#2563EB"),
                    stroke = decodeStroke(o.optJSONObject("stroke")),
                    shadow = decodeShadow(o.optJSONObject("shadow")),
                    clipMode = ClipMode.parse(o.optString("clipMode")),
                    blendMode = BlendModeKind.parse(o.optString("blend")),
                    booleanOp = boolOp,
                    booleanPaths = boolPaths,
                    trimStart = o.optString("trimStart", "0").take(64),
                    trimEnd = o.optString("trimEnd", "1").take(64),
                    glowRadiusDp = optFiniteDouble(o, "glowR", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 32f) ?: 0f,
                    glowColor = normalizeColorHex(o.optString("glowC", ""), ""),
                )
            }
            "repeat" ->
                WidgetLayer.RepeatLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    source = o.optString("source", "").take(160),
                    itemVar = sanitizeId(o.optString("itemVar", "item")).ifEmpty { "item" },
                    limit = o.optInt("limit", 5).coerceIn(1, VWGT_MAX_REPEAT_ITEMS),
                    orientation = StackOrientation.parse(o.optString("dir", "v")),
                    align = CrossAlign.parse(o.optString("align", "start")),
                    gapDp = optFiniteDouble(o, "gap", 6.0).toFloat().coerceIn(0f, 64f),
                    scrollable = o.optBoolean("scroll", false),
                    children = decodeChildren(),
                    filterExpr = sanitizeInline(o.optString("filter"), 256),
                    sortBy = sanitizeInline(o.optString("sortBy"), 64),
                    sortDir = o.optString("sortDir", "asc").lowercase(Locale.US).let { if (it == "desc") "desc" else "asc" },
                    columns = o.optInt("cols", 1).coerceIn(1, 6),
                    emptyText = sanitizeInline(o.optString("empty"), 128),
                )
            "heatmap" ->
                WidgetLayer.HeatmapLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    source = o.optString("source", "habit").take(128),
                    cols = o.optInt("cols", 12).coerceIn(2, 26),
                    rows = o.optInt("rows", 7).coerceIn(1, 10),
                    gapDp = optFiniteDouble(o, "gap", 3.0).toFloat().coerceIn(0f, 12f),
                    radiusDp = optFiniteDouble(o, "radius", 3.0).toFloat().coerceIn(0f, 16f),
                    emptyColor = normalizeColorHex(o.optString("empty").ifBlank { o.optString("emptyColor", "#E5EAF2") }, "#E5EAF2"),
                    accentColor = normalizeColorHex(o.optString("accent").ifBlank { o.optString("accentColor", "#15803D") }, "#15803D"),
                )
            "qr" ->
                WidgetLayer.QrLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    value = o.optString("value", "").take(512),
                    fgColor = normalizeColorHex(o.optString("fg", "#14171D"), "#14171D"),
                    bgColor = normalizeColorHex(o.optString("bg", "#FFFFFF"), "#FFFFFF"),
                    quietZone = (if (o.has("quiet")) o.optInt("quiet", 2) else o.optInt("quietZone", 2)).coerceIn(0, 6),
                )
            "visualizer" ->
                WidgetLayer.VisualizerLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    style = o.optString("style", "bars").lowercase(Locale.US).let { if (it in setOf("bars", "mirror", "wave", "radial")) it else "bars" },
                    bars = o.optInt("bars", 18).coerceIn(4, 48),
                    gapDp = optFiniteDouble(o, "gap", 3.0).toFloat().coerceIn(0f, 16f),
                    radiusDp = optFiniteDouble(o, "radius", 3.0).toFloat().coerceIn(0f, 24f),
                    minHeightPct = optFiniteDouble(o, "minH", 0.08).toFloat().coerceIn(0.02f, 0.5f),
                    fill =
                        o.optJSONObject("fill")?.let { decodeFill(it, "#38BDF8") }
                            ?: FillSpec(mode = FillMode.LINEAR_GRADIENT, color = "#38BDF8", endColor = "#818CF8", angleDeg = 90f),
                )
            "shader" -> {
                if (count.size > 1) {
                    if (count[1] >= VWGT_MAX_SHADER_LAYERS) return null
                    count[1]++
                }
                val rawColors = ArrayList<String>(VWGT_MAX_SHADER_COLORS)
                when (val colsAny = o.opt("colors")) {
                    is JSONArray -> {
                        for (i in 0 until minOf(colsAny.length(), VWGT_MAX_SHADER_COLORS)) {
                            val c = normalizeColorHex(colsAny.optString(i), "")
                            if (c.isNotEmpty()) rawColors += c.take(256)
                        }
                    }
                    is String -> {
                        for (c in splitShaderColors(colsAny)) {
                            val norm = normalizeColorHex(c, "")
                            if (norm.isNotEmpty()) rawColors += norm.take(256)
                        }
                    }
                }
                fun optFormulaParam(key: String, defaultVal: String): String {
                    if (!o.has(key) || o.isNull(key)) return defaultVal
                    val s = o.opt(key)?.toString()?.trim().orEmpty()
                    return s.ifEmpty { defaultVal }.take(256)
                }
                WidgetLayer.ShaderLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    shader = ShaderRegistry.normalizeName(o.optString("shader")),
                    colors = rawColors,
                    speed = optFormulaParam("speed", "1"),
                    intensity = optFormulaParam("intensity", "1"),
                    scale = optFormulaParam("scale", "1"),
                    cornerRadiusDp = optFiniteDouble(o, "radius", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 200f) ?: 0f,
                    blendMode = BlendModeKind.parse(o.optString("blend")),
                )
            }
            "particles" -> {
                if (count.size > 2) {
                    if (count[2] >= VWGT_MAX_PARTICLE_LAYERS) return null
                    count[2]++
                }
                val rawColors = ArrayList<String>(VWGT_MAX_PARTICLE_COLORS)
                o.optJSONArray("colors")?.let { ca ->
                    for (i in 0 until minOf(ca.length(), VWGT_MAX_PARTICLE_COLORS)) {
                        val c = normalizeColorHex(ca.optString(i), "")
                        if (c.isNotEmpty()) rawColors += c.take(256)
                    }
                }
                val rawEmitter = o.optString("emitter", "snow").trim().lowercase(Locale.US)
                val rawShape = o.optString("shape", "circle").trim().lowercase(Locale.US)
                val rawTouch = run {
                    val tr = o.optString("touchReact", "").trim().lowercase(Locale.US)
                    if (tr.isNotEmpty()) tr
                    else if (o.optJSONObject("touch") == null) o.optString("touch", "repel").trim().lowercase(Locale.US)
                    else "repel"
                }
                val pSizeMin = optFiniteDouble(o, "sizeMin", 2.0).toFloat().takeIf { it.isFinite() }?.coerceIn(1f, 32f) ?: 2f
                val pSizeMax = maxOf(pSizeMin, optFiniteDouble(o, "sizeMax", 6.0).toFloat().takeIf { it.isFinite() }?.coerceIn(1f, 48f) ?: 6f)
                WidgetLayer.ParticleLayer(
                    id = id,
                    name = name,
                    transform = t,
                    touch = touch,
                    locked = locked,
                    emitter = if (rawEmitter in PARTICLE_EMITTERS) rawEmitter else "snow",
                    count = o.optInt("count", 48).coerceIn(4, VWGT_MAX_PARTICLES),
                    speed = o.optString("speed", "1").take(256).ifEmpty { "1" },
                    gravityX = optFiniteDouble(o, "gx", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-400f, 400f) ?: 0f,
                    gravityY = optFiniteDouble(o, "gy", 0.0).toFloat().takeIf { it.isFinite() }?.coerceIn(-400f, 400f) ?: 0f,
                    spreadDeg = optFiniteDouble(o, "spread", 360.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 360f) ?: 360f,
                    sizeMinDp = pSizeMin,
                    sizeMaxDp = pSizeMax,
                    shape = if (rawShape in PARTICLE_SHAPES) rawShape else "circle",
                    colors = rawColors,
                    turbulence = optFiniteDouble(o, "turb", 0.4).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 4f) ?: 0.4f,
                    gyroReact = o.optBoolean("gyro", true),
                    touchReact = if (rawTouch in PARTICLE_TOUCH_MODES) rawTouch else "repel",
                    audioReact = o.optBoolean("audio", false),
                    bounce = o.optBoolean("bounce", false),
                    fadeEdges = o.optBoolean("fade", true),
                    seed = o.optInt("seed", 1337),
                    blendMode = BlendModeKind.parse(o.optString("blend")),
                )
            }
            else -> null
        }
    }

    private fun encodeScene(scene: SceneConfig): JSONObject =
        JSONObject()
            .put("ripple", scene.ripple)
            .apply {
                if (scene.rippleColor.isNotBlank()) put("color", scene.rippleColor)
                if (scene.rippleDurationMs != SCENE_RIPPLE_DEFAULT_DURATION_MS) {
                    put("durationMs", SceneRippleMath.clampDurationMs(scene.rippleDurationMs))
                }
                if (scene.targetFps != 30) put("fps", clampTargetFps(scene.targetFps))
                if (scene.batteryMode != "auto") put("battery", normalizeBatteryMode(scene.batteryMode))
            }

    private fun decodeScene(obj: JSONObject?): SceneConfig {
        if (obj == null) return SceneConfig()
        val ripple = obj.optBoolean("ripple", false)
        val rawColor = obj.optString("color", "").trim()
        val color = if (rawColor.isNotEmpty()) normalizeColorHex(rawColor, "") else ""
        val dur = SceneRippleMath.clampDurationMs(obj.optInt("durationMs", SCENE_RIPPLE_DEFAULT_DURATION_MS))
        val fps = clampTargetFps(obj.optInt("fps", 30))
        val battery = normalizeBatteryMode(obj.optString("battery", "auto"))
        if (!ripple && fps == 30 && battery == "auto") return SceneConfig()
        return SceneConfig(
            ripple = ripple,
            rippleColor = if (ripple) color else "",
            rippleDurationMs = dur,
            targetFps = fps,
            batteryMode = battery,
        )
    }
}

fun sanitizeId(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val cleaned = raw.trim().lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' }
    return cleaned.dropWhile { it !in 'a'..'z' }.take(36)
}

fun sanitizeInline(raw: String?, maxChars: Int): String {
    if (raw.isNullOrEmpty() || maxChars <= 0) return ""
    val sb = StringBuilder(minOf(raw.length, maxChars))
    var prevSpace = true
    for (ch in raw) {
        if (sb.length >= maxChars) break
        if (ch == '\r' || ch == '\n' || ch == '\t' || ch.isWhitespace()) {
            if (!prevSpace) {
                sb.append(' ')
                prevSpace = true
            }
            continue
        }
        val type = Character.getType(ch)
        if (type == Character.CONTROL.toInt()) continue
        sb.append(ch)
        prevSpace = false
    }
    return sb.toString().trim()
}
