package dev.vulcanlauncher.alloy.model

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONObject

const val VWGTPACK_MAX_BYTES = 24 * 1024 * 1024
const val VWGTPACK_MAX_ENTRY_BYTES = 4 * 1024 * 1024

/**
 * Portable full-library backup bundle (`.vwgtpack` ZIP archive).
 *
 * Includes Saved widgets, reusable Komponents, active Live Wallpaper / StandBy scenes,
 * local assets/fonts, and non-secret settings — and **never** includes encrypted API Vault tokens.
 */
data class WidgetBackupBundle(
    val presets: List<WidgetDocument> = emptyList(),
    val komponents: List<WidgetLayer.KomponentLayer> = emptyList(),
    val activeWallpaper: WidgetDocument? = null,
    val activeDream: WidgetDocument? = null,
    val assets: Map<String, ByteArray> = emptyMap(),
    val prefsJson: String? = null,
    val stateJson: String? = null,
    val themesJson: String? = null,
    val looksJson: String? = null,
    val wallpaperBackdrop: ByteArray? = null,
)

data class ParsedBackupPrefs(
    /** Null when the pack did not include `offlineOnly`, so restore keeps the user's current privacy setting. */
    val offlineOnly: Boolean?,
    val weatherCity: String,
    val weatherLat: Double,
    val weatherLon: Double,
    val refreshIntervalMin: Int,
    val studioUrl: String?,
    val taskerBridgeEnabled: Boolean,
    val updateModeId: String,
)

object WidgetBackupPack {
    fun encodePack(bundle: WidgetBackupBundle): ByteArray {
        val baos = ByteArrayOutputStream()
        var totalRaw = 0
        var writtenEntries = 0
        fun tryWrite(zos: ZipOutputStream, name: String, bytes: ByteArray): Boolean {
            if (writtenEntries >= MAX_ZIP_ENTRIES - 1) return false
            if (bytes.size > VWGTPACK_MAX_ENTRY_BYTES) return false
            if (totalRaw + bytes.size > VWGTPACK_MAX_BYTES) return false
            writeEntry(zos, name, bytes)
            totalRaw += bytes.size
            writtenEntries++
            return true
        }
        ZipOutputStream(baos).use { zos ->
            val manifest =
                JSONObject()
                    .put("format", "vwgtpack")
                    .put("v", 1)
                    .put("presetCount", bundle.presets.size)
                    .put("komponentCount", bundle.komponents.size)
                    .put("assetCount", bundle.assets.size)
                    .put("excludesApiSecrets", true)
            tryWrite(zos, "manifest.json", manifest.toString(2).toByteArray(Charsets.UTF_8))

            bundle.prefsJson?.takeIf { it.isNotBlank() }?.let {
                tryWrite(zos, "prefs.json", it.toByteArray(Charsets.UTF_8))
            }
            bundle.stateJson?.takeIf { it.isNotBlank() }?.let {
                tryWrite(zos, "state.json", it.toByteArray(Charsets.UTF_8))
            }
            bundle.themesJson?.takeIf { it.isNotBlank() }?.let {
                tryWrite(zos, "themes.json", it.toByteArray(Charsets.UTF_8))
            }
            bundle.looksJson?.takeIf { it.isNotBlank() }?.let {
                tryWrite(zos, "looks.json", it.toByteArray(Charsets.UTF_8))
            }
            bundle.activeWallpaper?.let {
                tryWrite(zos, "wallpaper.json", WidgetCodec.encodeJson(it, pretty = true).toByteArray(Charsets.UTF_8))
            }
            bundle.activeDream?.let {
                tryWrite(zos, "dream.json", WidgetCodec.encodeJson(it, pretty = true).toByteArray(Charsets.UTF_8))
            }

            val seenIds = HashSet<String>()
            for ((idx, doc) in bundle.presets.take(200).withIndex()) {
                val safe = sanitizeId(doc.id).ifEmpty { "widget_$idx" }
                var unique = safe
                var suffix = idx
                while (!seenIds.add(unique)) {
                    unique = "${safe}_${suffix++}"
                }
                if (!tryWrite(zos, "presets/$unique.json", WidgetCodec.encodeJson(doc, pretty = true).toByteArray(Charsets.UTF_8))) break
            }

            val seenKomps = HashSet<String>()
            for ((idx, komp) in bundle.komponents.take(100).withIndex()) {
                val safe = sanitizeId(komp.id).ifEmpty { "komp_$idx" }
                var unique = safe
                var suffix = idx
                while (!seenKomps.add(unique)) {
                    unique = "${safe}_${suffix++}"
                }
                if (!tryWrite(zos, "komponents/$unique.vkomp", WidgetCodec.encodeKomponentJson(komp).toByteArray(Charsets.UTF_8))) break
            }

            bundle.wallpaperBackdrop?.takeIf { it.isNotEmpty() && it.size <= VWGTPACK_MAX_ENTRY_BYTES }?.let {
                tryWrite(zos, "backdrop.png", it)
            }

            val seenAssets = HashSet<String>()
            for ((rel, bytes) in bundle.assets) {
                val safe = sanitizePackAssetPath(rel) ?: continue
                if (bytes.size > VWGTPACK_MAX_ENTRY_BYTES) continue
                if (!seenAssets.add(safe)) continue
                tryWrite(zos, safe, bytes)
            }
        }
        return baos.toByteArray()
    }

    fun decodePack(zipBytes: ByteArray): CodecResult<WidgetBackupBundle> {
        if (zipBytes.size > VWGTPACK_MAX_BYTES) return CodecResult.Error("pack_too_large")
        var hasManifest = false
        val presets = ArrayList<WidgetDocument>()
        val komponents = ArrayList<WidgetLayer.KomponentLayer>()
        var wallpaper: WidgetDocument? = null
        var dream: WidgetDocument? = null
        var prefsJson: String? = null
        var stateJson: String? = null
        var themesJson: String? = null
        var looksJson: String? = null
        var wallpaperBackdrop: ByteArray? = null
        val assets = LinkedHashMap<String, ByteArray>()
        var totalRead = 0

        var entryCount = 0
        runCatching {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (++entryCount > MAX_ZIP_ENTRIES) return CodecResult.Error("too_many_zip_entries")
                    if (!entry.isDirectory) {
                        val name = entry.name.replace('\\', '/').trimStart('/')
                        if (name.contains("..")) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var entryRead = 0
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            entryRead += n
                            totalRead += n
                            if (entryRead > VWGTPACK_MAX_ENTRY_BYTES || totalRead > VWGTPACK_MAX_BYTES) {
                                return CodecResult.Error("pack_entry_too_large")
                            }
                            out.write(buf, 0, n)
                        }
                        val bytes = out.toByteArray()
                        when {
                            name == "manifest.json" -> {
                                val obj = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull()
                                if (obj?.optString("format") == "vwgtpack") hasManifest = true
                            }
                            name.startsWith("presets/") && name.endsWith(".json") && presets.size < 200 -> {
                                (WidgetCodec.decodeAny(String(bytes, Charsets.UTF_8)) as? CodecResult.Ok)?.value?.let { presets += it }
                            }
                            name.startsWith("komponents/") && name.endsWith(".vkomp") && komponents.size < 100 -> {
                                WidgetCodec.decodeKomponentJson(String(bytes, Charsets.UTF_8))?.let { komponents += it }
                            }
                            name == "wallpaper.json" -> {
                                wallpaper = (WidgetCodec.decodeAny(String(bytes, Charsets.UTF_8)) as? CodecResult.Ok)?.value
                            }
                            name == "dream.json" -> {
                                dream = (WidgetCodec.decodeAny(String(bytes, Charsets.UTF_8)) as? CodecResult.Ok)?.value
                            }
                            name == "prefs.json" -> {
                                prefsJson = String(bytes, Charsets.UTF_8)
                            }
                            name == "state.json" -> {
                                stateJson = String(bytes, Charsets.UTF_8)
                            }
                            name == "themes.json" -> {
                                themesJson = String(bytes, Charsets.UTF_8)
                            }
                            name == "looks.json" -> {
                                looksJson = String(bytes, Charsets.UTF_8)
                            }
                            name == "backdrop.png" -> {
                                wallpaperBackdrop = bytes
                            }
                            else -> {
                                val safe = sanitizePackAssetPath(name)
                                if (safe != null) assets[safe] = bytes
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }.onFailure { return CodecResult.Error("invalid_pack_zip") }

        if (!hasManifest && presets.isEmpty() && komponents.isEmpty() && wallpaper == null && dream == null && prefsJson == null && stateJson == null && themesJson == null && looksJson == null) {
            return CodecResult.Error("empty_or_invalid_pack")
        }
        return CodecResult.Ok(
            WidgetBackupBundle(
                presets = presets,
                komponents = komponents,
                activeWallpaper = wallpaper,
                activeDream = dream,
                assets = assets,
                prefsJson = prefsJson,
                stateJson = stateJson,
                themesJson = themesJson,
                looksJson = looksJson,
                wallpaperBackdrop = wallpaperBackdrop,
            ),
        )
    }

    private val ISO_DAY_RE = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val KNOWN_PREF_KEYS =
        setOf("offlineOnly", "weatherCity", "weatherLat", "weatherLon", "refreshIntervalMin", "studioUrl", "taskerBridgeEnabled", "updateMode")

    /** Validates a Studio URL: strictly `https://` or local `http://localhost` / `http://127.0.0.1` (no userinfo or subdomain spoof). */
    fun isValidStudioUrl(raw: String?): Boolean {
        val s = raw?.trim() ?: return false
        val uri = runCatching { java.net.URI(s) }.getOrNull() ?: return false
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true || uri.rawAuthority?.contains('\\') == true) return false
        val host = uri.host?.lowercase(java.util.Locale.US)?.trimEnd('.') ?: return false
        if (host.isEmpty()) return false
        val scheme = uri.scheme?.lowercase(java.util.Locale.US) ?: return false
        return when (scheme) {
            "https" -> true
            "http" -> host == "localhost" || host == "127.0.0.1"
            else -> false
        }
    }

    /** Parses and validates `prefs.json` from a backup pack without trusting arbitrary fields. */
    fun parsePrefsJson(raw: String?): ParsedBackupPrefs? {
        if (raw.isNullOrBlank()) return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (KNOWN_PREF_KEYS.none { o.has(it) }) return null
        val city = o.optString("weatherCity", "").trim().take(80)
        val rawLat = if (o.has("weatherLat") && !o.isNull("weatherLat")) o.optDouble("weatherLat", Double.NaN) else Double.NaN
        val rawLon = if (o.has("weatherLon") && !o.isNull("weatherLon")) o.optDouble("weatherLon", Double.NaN) else Double.NaN
        val validCoords = city.isNotEmpty() && rawLat.isFinite() && rawLon.isFinite() && rawLat in -90.0..90.0 && rawLon in -180.0..180.0
        val rawStudio = o.optString("studioUrl", "").trim()
        val studioUrl = rawStudio.takeIf { isValidStudioUrl(it) }
        val offlineOnly = if (o.has("offlineOnly") && !o.isNull("offlineOnly")) o.optBoolean("offlineOnly", true) else null
        return ParsedBackupPrefs(
            offlineOnly = offlineOnly,
            weatherCity = if (validCoords) city else "",
            weatherLat = if (validCoords) rawLat else Double.NaN,
            weatherLon = if (validCoords) rawLon else Double.NaN,
            refreshIntervalMin = o.optInt("refreshIntervalMin", 30).coerceIn(15, 360),
            studioUrl = studioUrl,
            taskerBridgeEnabled = o.optBoolean("taskerBridgeEnabled", true),
            updateModeId = o.optString("updateMode", "smart"),
        )
    }

    /** Sanitizes `state.json` (habit counters, daily counter history, timers) before writing to app prefs. */
    fun sanitizeStateJson(raw: String?): JSONObject? {
        if (raw.isNullOrBlank()) return null
        val src = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val out = JSONObject()
        src.optJSONObject("counters")?.let { cObj ->
            val clean = JSONObject()
            var count = 0
            val ks = cObj.keys()
            while (ks.hasNext() && count < 200) {
                val origKey = ks.next()
                val k = sanitizeId(origKey)
                if (k.isEmpty()) continue
                clean.put(k, cObj.optInt(origKey, 0).coerceIn(0, 99_999))
                count++
            }
            if (clean.length() > 0) out.put("counters", clean)
        }
        src.optJSONObject("counterDays")?.let { dObj ->
            val cleanDays = JSONObject()
            var keyCount = 0
            val ks = dObj.keys()
            while (ks.hasNext() && keyCount < 200) {
                val origKey = ks.next()
                val k = sanitizeId(origKey)
                val perKey = dObj.optJSONObject(origKey) ?: continue
                if (k.isEmpty()) continue
                val cleanPerKey = JSONObject()
                var dayCount = 0
                val dks = perKey.keys()
                while (dks.hasNext() && dayCount < 400) {
                    val dk = dks.next()
                    if (!ISO_DAY_RE.matches(dk)) continue
                    cleanPerKey.put(dk, perKey.optInt(dk, 0).coerceIn(0, 99_999))
                    dayCount++
                }
                if (cleanPerKey.length() > 0) {
                    cleanDays.put(k, cleanPerKey)
                    keyCount++
                }
            }
            if (cleanDays.length() > 0) out.put("counterDays", cleanDays)
        }
        src.optJSONObject("timers")?.let { tObj ->
            val cleanTimers = JSONObject()
            var count = 0
            val ks = tObj.keys()
            while (ks.hasNext() && count < 50) {
                val origKey = ks.next()
                val k = sanitizeId(origKey)
                val t = tObj.optJSONObject(origKey) ?: continue
                if (k.isEmpty()) continue
                cleanTimers.put(
                    k,
                    JSONObject()
                        .put("targetMs", t.optLong("targetMs", 0L).coerceAtLeast(0L))
                        .put("remainingMs", t.optLong("remainingMs", 0L).coerceAtLeast(0L))
                        .put("running", t.optBoolean("running", false)),
                )
                count++
            }
            if (cleanTimers.length() > 0) out.put("timers", cleanTimers)
        }
        return out.takeIf { it.length() > 0 }
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun sanitizePackAssetPath(raw: String): String? {
        val norm = raw.replace('\\', '/').trimStart('/')
        if (norm.contains("..") || norm.startsWith("/")) return null
        if (!(norm.startsWith("assets/") || norm.startsWith("fonts/"))) return null
        val clean = norm.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "/._-" }
        return clean.takeIf { it == norm && it.length in 8..96 }
    }
}
