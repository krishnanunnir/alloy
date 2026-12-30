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
    /** Habit counters and their per-day history (`state.json`); timers are left out, they only make sense live. */
    val stateJson: String? = null,
)

object WidgetBackupPack {
    fun encodePack(bundle: WidgetBackupBundle): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            val manifest =
                JSONObject()
                    .put("format", "vwgtpack")
                    .put("v", 1)
                    .put("presetCount", bundle.presets.size)
                    .put("komponentCount", bundle.komponents.size)
                    .put("assetCount", bundle.assets.size)
                    .put("excludesApiSecrets", true)
            writeEntry(zos, "manifest.json", manifest.toString(2).toByteArray(Charsets.UTF_8))

            val seenIds = HashSet<String>()
            for ((idx, doc) in bundle.presets.take(200).withIndex()) {
                val safe = sanitizeId(doc.id).ifEmpty { "widget_$idx" }
                var unique = safe
                var suffix = idx
                while (!seenIds.add(unique)) {
                    unique = "${safe}_${suffix++}"
                }
                writeEntry(zos, "presets/$unique.json", WidgetCodec.encodeJson(doc, pretty = true).toByteArray(Charsets.UTF_8))
            }

            val seenKomps = HashSet<String>()
            for ((idx, komp) in bundle.komponents.take(100).withIndex()) {
                val safe = sanitizeId(komp.id).ifEmpty { "komp_$idx" }
                var unique = safe
                var suffix = idx
                while (!seenKomps.add(unique)) {
                    unique = "${safe}_${suffix++}"
                }
                writeEntry(zos, "komponents/$unique.vkomp", WidgetCodec.encodeKomponentJson(komp).toByteArray(Charsets.UTF_8))
            }

            bundle.activeWallpaper?.let {
                writeEntry(zos, "wallpaper.json", WidgetCodec.encodeJson(it, pretty = true).toByteArray(Charsets.UTF_8))
            }
            bundle.activeDream?.let {
                writeEntry(zos, "dream.json", WidgetCodec.encodeJson(it, pretty = true).toByteArray(Charsets.UTF_8))
            }
            bundle.prefsJson?.takeIf { it.isNotBlank() }?.let {
                writeEntry(zos, "prefs.json", it.toByteArray(Charsets.UTF_8))
            }
            bundle.stateJson?.takeIf { it.isNotBlank() }?.let {
                writeEntry(zos, "state.json", it.toByteArray(Charsets.UTF_8))
            }

            val seenAssets = HashSet<String>()
            for ((rel, bytes) in bundle.assets) {
                val safe = sanitizePackAssetPath(rel) ?: continue
                if (bytes.size > VWGTPACK_MAX_ENTRY_BYTES) continue
                if (!seenAssets.add(safe)) continue
                writeEntry(zos, safe, bytes)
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

        if (!hasManifest && presets.isEmpty() && komponents.isEmpty() && wallpaper == null && dream == null) {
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
            ),
        )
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
