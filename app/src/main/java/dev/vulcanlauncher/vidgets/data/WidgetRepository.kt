package dev.vulcanlauncher.vidgets.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import dev.vulcanlauncher.vidgets.formula.TimerSnapshot
import dev.vulcanlauncher.vidgets.model.CodecResult
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.model.sanitizeId
import java.io.File
import java.util.Calendar
import java.util.Locale
import org.json.JSONObject

data class PlacedWidgetBinding(
    val appWidgetId: Int,
    val document: WidgetDocument,
    val widthDp: Float,
    val heightDp: Float,
)

data class AppPrefs(
    val offlineOnly: Boolean = false,
    val weatherCity: String = "Bengaluru",
    val weatherLat: Double = 12.9716,
    val weatherLon: Double = 77.5946,
    val refreshIntervalMin: Int = 30,
)

/**
 * File-backed repository for user presets, placed home-screen widget instances, local assets/fonts,
 * persistent counters/timers, and privacy/network settings.
 */
class WidgetRepository(context: Context) {
    private val app = context.applicationContext
    private val presetsDir = File(app.filesDir, "presets").apply { mkdirs() }
    private val instancesDir = File(app.filesDir, "instances").apply { mkdirs() }
    private val komponentsDir = File(app.filesDir, "komponents").apply { mkdirs() }
    private val assetsDir = File(app.filesDir, "assets").apply { mkdirs() }
    private val fontsDir = File(app.filesDir, "fonts").apply { mkdirs() }
    private val prefs = app.getSharedPreferences("vidgets_prefs", Context.MODE_PRIVATE)
    private val statePrefs = app.getSharedPreferences("vidgets_state", Context.MODE_PRIVATE)
    private val extVarsPrefs = app.getSharedPreferences("vidgets_extvars", Context.MODE_PRIVATE)
    private val apiPrefs = app.getSharedPreferences("vidgets_api_conns", Context.MODE_PRIVATE)

    // ----- Local Named 3rd-Party API Connections (never exported in .vwgt/.json) -----

    fun listApiConnections(): List<ApiConnection> =
        synchronized(lock) {
            decodeApiConnections(apiPrefs.getString("conns_json", "[]") ?: "[]")
        }

    fun saveApiConnection(conn: ApiConnection) {
        synchronized(lock) {
            val cleanId = conn.id.trim().lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
            if (cleanId.isEmpty()) return
            val fixed = conn.copy(id = cleanId)
            val cur = listApiConnections().filterNot { it.id == cleanId } + fixed
            apiPrefs.edit().putString("conns_json", encodeApiConnections(cur)).apply()
        }
    }

    fun deleteApiConnection(id: String) {
        synchronized(lock) {
            val cur = listApiConnections().filterNot { it.id.equals(id, true) }
            apiPrefs.edit().putString("conns_json", encodeApiConnections(cur)).apply()
        }
    }
    private val lock = Any()

    // ----- Komponent Library (reusable .vkomp sub-widgets) -----

    fun listKomponents(): List<dev.vulcanlauncher.vidgets.model.WidgetLayer.KomponentLayer> =
        synchronized(lock) {
            komponentsDir.listFiles { f -> f.isFile && f.name.endsWith(".vkomp") }
                ?.sortedByDescending { it.lastModified() }
                ?.mapNotNull { f ->
                    runCatching { f.readText(Charsets.UTF_8) }.getOrNull()?.let { WidgetCodec.decodeKomponentJson(it) }
                }
                .orEmpty()
        }

    fun saveKomponent(k: dev.vulcanlauncher.vidgets.model.WidgetLayer.KomponentLayer) {
        synchronized(lock) {
            val safe = sanitizeId(k.id).ifEmpty { "komp" }
            writeAtomic(File(komponentsDir, "$safe.vkomp"), WidgetCodec.encodeKomponentJson(k.copy(id = safe)))
        }
    }

    fun deleteKomponent(id: String) {
        synchronized(lock) { File(komponentsDir, "${sanitizeId(id)}.vkomp").delete() }
    }

    // ----- Tasker / MacroDroid / Termux External Variables ($br(source, name)$) -----

    fun setExternalVar(source: String, name: String, value: String) {
        val src = sanitizeId(source).ifEmpty { "tasker" }
        val key = name.trim().take(64)
        if (key.isEmpty()) return
        extVarsPrefs.edit().putString("$src:$key", value.take(512)).apply()
    }

    fun readExternalVars(): Map<String, String> =
        extVarsPrefs.all.entries
            .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
            .toMap()

    // ----- Settings -----

    fun loadPrefs(): AppPrefs =
        AppPrefs(
            offlineOnly = prefs.getBoolean("offline_only", false),
            weatherCity = prefs.getString("weather_city", "Bengaluru") ?: "Bengaluru",
            weatherLat = java.lang.Double.longBitsToDouble(prefs.getLong("weather_lat", java.lang.Double.doubleToRawLongBits(12.9716))),
            weatherLon = java.lang.Double.longBitsToDouble(prefs.getLong("weather_lon", java.lang.Double.doubleToRawLongBits(77.5946))),
            refreshIntervalMin = prefs.getInt("refresh_min", 30).coerceIn(15, 360),
        )

    fun savePrefs(p: AppPrefs) {
        prefs.edit()
            .putBoolean("offline_only", p.offlineOnly)
            .putString("weather_city", p.weatherCity)
            .putLong("weather_lat", java.lang.Double.doubleToRawLongBits(p.weatherLat))
            .putLong("weather_lon", java.lang.Double.doubleToRawLongBits(p.weatherLon))
            .putInt("refresh_min", p.refreshIntervalMin.coerceIn(15, 360))
            .apply()
    }

    // ----- User Presets -----

    fun listPresets(): List<WidgetDocument> =
        synchronized(lock) {
            presetsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.sortedByDescending { it.lastModified() }
                ?.mapNotNull { f ->
                    val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
                    (WidgetCodec.decodeAny(raw) as? CodecResult.Ok)?.value
                }
                .orEmpty()
        }

    fun loadPreset(id: String): WidgetDocument? =
        synchronized(lock) {
            val f = File(presetsDir, "${sanitizeId(id)}.json")
            if (!f.isFile) return null
            val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: return null
            (WidgetCodec.decodeAny(raw) as? CodecResult.Ok)?.value
        }

    fun savePreset(doc: WidgetDocument) {
        synchronized(lock) {
            val safeId = sanitizeId(doc.id).ifEmpty { "widget" }
            val normalized = doc.copy(id = safeId)
            writeAtomic(File(presetsDir, "$safeId.json"), WidgetCodec.encodeJson(normalized, pretty = true))
        }
    }

    fun deletePreset(id: String) {
        synchronized(lock) {
            File(presetsDir, "${sanitizeId(id)}.json").delete()
        }
    }

    // ----- Placed Home-Screen Widget Instances -----

    fun listPlacedWidgets(): List<PlacedWidgetBinding> =
        synchronized(lock) {
            instancesDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { f ->
                    val id = f.nameWithoutExtension.toIntOrNull() ?: return@mapNotNull null
                    loadPlacedWidget(id)
                }
                ?.sortedBy { it.appWidgetId }
                .orEmpty()
        }

    fun loadPlacedWidget(appWidgetId: Int): PlacedWidgetBinding? =
        synchronized(lock) {
            val f = File(instancesDir, "$appWidgetId.json")
            if (!f.isFile) return null
            val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull() ?: return null
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            val docObj = root.optJSONObject("doc") ?: return null
            val doc = (WidgetCodec.decodeJsonObject(docObj) as? CodecResult.Ok)?.value ?: return null
            val w = root.optDouble("widthDp", doc.designWidthDp.toDouble()).toFloat().coerceIn(40f, 1200f)
            val h = root.optDouble("heightDp", doc.designHeightDp.toDouble()).toFloat().coerceIn(40f, 1200f)
            PlacedWidgetBinding(appWidgetId, doc, w, h)
        }

    fun savePlacedWidget(appWidgetId: Int, doc: WidgetDocument, widthDp: Float, heightDp: Float) {
        synchronized(lock) {
            val wrapper =
                JSONObject()
                    .put("widthDp", widthDp.toDouble())
                    .put("heightDp", heightDp.toDouble())
                    .put("doc", JSONObject(WidgetCodec.encodeJson(doc)))
            writeAtomic(File(instancesDir, "$appWidgetId.json"), wrapper.toString())
        }
    }

    fun updatePlacedWidgetSize(appWidgetId: Int, widthDp: Float, heightDp: Float) {
        synchronized(lock) {
            val cur = loadPlacedWidget(appWidgetId) ?: return
            savePlacedWidget(appWidgetId, cur.document, widthDp, heightDp)
        }
    }

    fun deletePlacedWidget(appWidgetId: Int) {
        synchronized(lock) {
            File(instancesDir, "$appWidgetId.json").delete()
        }
    }

    // ----- Assets & Custom Fonts -----

    fun saveAsset(relPath: String, bytes: ByteArray): String {
        val fileName = relPath.substringAfterLast('/').filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "._-" }
        val target = if (relPath.startsWith("fonts/")) File(fontsDir, fileName) else File(assetsDir, fileName)
        target.writeBytes(bytes)
        return if (relPath.startsWith("fonts/")) "fonts/$fileName" else "assets/$fileName"
    }

    fun loadAssetBitmap(sourceKey: String, maxSidePx: Int = 720, net: NetworkDataStore? = null): Bitmap? {
        if (sourceKey == "media:cover") return VulcanNotificationListener.latestCoverBitmap
        if (sourceKey.startsWith("https://")) return net?.loadCachedRemoteImage(sourceKey, maxSidePx)
        val name = sourceKey.removePrefix("assets/").substringAfterLast('/')
        if (name.isEmpty()) return null
        val f = File(assetsDir, name)
        if (!f.isFile) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > maxSidePx || opts.outHeight / sample > maxSidePx) sample *= 2
        val dec = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(f.absolutePath, dec) }.getOrNull()
    }

    fun loadCustomFont(fontKey: String): Typeface? {
        if (!fontKey.startsWith("fonts/")) return null
        val f = File(fontsDir, fontKey.removePrefix("fonts/").substringAfterLast('/'))
        if (!f.isFile) return null
        return runCatching { Typeface.createFromFile(f) }.getOrNull()
    }

    fun listCustomFonts(): List<String> =
        fontsDir.listFiles { f -> f.isFile && (f.name.endsWith(".ttf", true) || f.name.endsWith(".otf", true)) }
            ?.map { "fonts/${it.name}" }
            .orEmpty()

    // ----- Interactive Local State (Counters, Streaks, Timers) -----

    fun readCounters(): Map<String, Int> =
        synchronized(lock) {
            val root = readStateRoot()
            val obj = root.optJSONObject("counters") ?: return emptyMap()
            val out = LinkedHashMap<String, Int>()
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                out[k] = obj.optInt(k, 0).coerceIn(0, 99_999)
            }
            out
        }

    fun readCounterDays(): Map<String, Map<String, Int>> =
        synchronized(lock) {
            val root = readStateRoot()
            val obj = root.optJSONObject("counterDays") ?: return emptyMap()
            val out = LinkedHashMap<String, Map<String, Int>>()
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val d = obj.optJSONObject(k) ?: continue
                val map = LinkedHashMap<String, Int>()
                val dks = d.keys()
                while (dks.hasNext()) {
                    val dk = dks.next()
                    map[dk] = d.optInt(dk, 0)
                }
                out[k] = map
            }
            out
        }

    fun stepCounter(keyRaw: String, delta: Int) {
        synchronized(lock) {
            val key = sanitizeId(keyRaw)
            if (key.isEmpty()) return
            val root = readStateRoot()
            val counters = root.optJSONObject("counters") ?: JSONObject().also { root.put("counters", it) }
            val next = (counters.optInt(key, 0) + delta).coerceIn(0, 99_999)
            counters.put(key, next)
            val days = root.optJSONObject("counterDays") ?: JSONObject().also { root.put("counterDays", it) }
            val perKey = days.optJSONObject(key) ?: JSONObject().also { days.put(key, it) }
            perKey.put(todayIso(), next)
            writeStateRoot(root)
        }
    }

    fun resetCounter(keyRaw: String) {
        synchronized(lock) {
            val key = sanitizeId(keyRaw)
            if (key.isEmpty()) return
            val root = readStateRoot()
            val counters = root.optJSONObject("counters") ?: JSONObject().also { root.put("counters", it) }
            counters.put(key, 0)
            val days = root.optJSONObject("counterDays") ?: JSONObject().also { root.put("counterDays", it) }
            val perKey = days.optJSONObject(key) ?: JSONObject().also { days.put(key, it) }
            perKey.put(todayIso(), 0)
            writeStateRoot(root)
        }
    }

    fun readTimers(): Map<String, TimerSnapshot> =
        synchronized(lock) {
            val root = readStateRoot()
            val obj = root.optJSONObject("timers") ?: return emptyMap()
            val out = LinkedHashMap<String, TimerSnapshot>()
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val t = obj.optJSONObject(k) ?: continue
                out[k] =
                    TimerSnapshot(
                        targetMs = t.optLong("targetMs", 0L),
                        remainingMs = t.optLong("remainingMs", 0L),
                        running = t.optBoolean("running", false),
                    )
            }
            out
        }

    fun toggleTimer(keyRaw: String, defaultMinutes: Int) {
        synchronized(lock) {
            val key = sanitizeId(keyRaw)
            if (key.isEmpty()) return
            val nowMs = System.currentTimeMillis()
            val root = readStateRoot()
            val timers = root.optJSONObject("timers") ?: JSONObject().also { root.put("timers", it) }
            val cur = timers.optJSONObject(key)
            val curRunning = cur?.optBoolean("running", false) == true
            val curTarget = cur?.optLong("targetMs", 0L) ?: 0L
            val curRem = cur?.optLong("remainingMs", 0L) ?: 0L
            val next =
                when {
                    curRunning && curTarget > nowMs ->
                        JSONObject().put("targetMs", 0L).put("remainingMs", (curTarget - nowMs).coerceAtLeast(0L)).put("running", false)
                    !curRunning && curRem > 0L ->
                        JSONObject().put("targetMs", nowMs + curRem).put("remainingMs", curRem).put("running", true)
                    else -> {
                        val dur = defaultMinutes.coerceIn(1, 180) * 60_000L
                        JSONObject().put("targetMs", nowMs + dur).put("remainingMs", dur).put("running", true)
                    }
                }
            timers.put(key, next)
            writeStateRoot(root)
        }
    }

    fun resetTimer(keyRaw: String) {
        synchronized(lock) {
            val key = sanitizeId(keyRaw)
            if (key.isEmpty()) return
            val root = readStateRoot()
            root.optJSONObject("timers")?.remove(key)
            writeStateRoot(root)
        }
    }

    private fun readStateRoot(): JSONObject =
        runCatching { JSONObject(statePrefs.getString("state_json", "{}") ?: "{}") }.getOrElse { JSONObject() }

    private fun writeStateRoot(root: JSONObject) {
        statePrefs.edit().putString("state_json", root.toString()).apply()
    }

    private fun todayIso(): String {
        val c = Calendar.getInstance()
        return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }
}
