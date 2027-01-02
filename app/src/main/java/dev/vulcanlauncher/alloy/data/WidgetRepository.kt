package dev.vulcanlauncher.alloy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import dev.vulcanlauncher.alloy.formula.TimerSnapshot
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.LIVE_PAGER_SLOTS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_PAGER_PAGES
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.sanitizeId
import java.io.File
import java.util.Calendar
import java.util.Locale
import org.json.JSONObject

enum class UpdateMode(val id: String, val label: String, val summary: String) {
    SMART("smart", "Smart Alarms", "Exact :00 ticks while screen is on, 0 sleep wakeups, no notification"),
    RELIABLE("reliable", "Reliable Service", "KWGT persistent silent sync: instant clocks, sensors & 1s timers"),
    CONSERVATIVE("conservative", "Battery Saver", "Updates every 5 min while screen is on"),
    ;

    companion object {
        fun parse(raw: String?): UpdateMode = entries.firstOrNull { it.id.equals(raw, true) } ?: SMART
    }
}

data class BackdropCutout(
    val enabled: Boolean = false,
    val xPct: Float = 0.05f,
    val yPct: Float = 0.12f,
    val wPct: Float = 0.90f,
    val hPct: Float = 0.24f,
    val blurDp: Float = 0f,
)

data class PlacedWidgetBinding(
    val appWidgetId: Int,
    val document: WidgetDocument,
    val widthDp: Float,
    val heightDp: Float,
    val scalePct: Int = 100,
    val fillWidth: Boolean = false,
    val backdrop: BackdropCutout = BackdropCutout(),
)

data class AppPrefs(
    val offlineOnly: Boolean = false,
    val weatherCity: String = "",
    val weatherLat: Double = Double.NaN,
    val weatherLon: Double = Double.NaN,
    val refreshIntervalMin: Int = 30,
    val studioUrl: String = DEFAULT_STUDIO_URL,
    val taskerBridgeEnabled: Boolean = true,
    val updateMode: UpdateMode = UpdateMode.SMART,
) {
    val hasWeatherCity: Boolean
        get() = weatherCity.isNotBlank() && weatherLat.isFinite() && weatherLon.isFinite()

    companion object {
        const val DEFAULT_STUDIO_URL = "https://alloy.vulcanlauncher.dev/"
    }
}

/** Pure-JVM decision for whether a preference change should fetch Open-Meteo weather / air quality. */
data class PrefsChangeFetchPlan(
    val fetchWeather: Boolean,
    val fetchAirQuality: Boolean,
)

fun computePrefsChangeFetchPlan(
    previous: AppPrefs,
    next: AppPrefs,
    activeNeedsWeather: Boolean,
    activeNeedsAqi: Boolean,
    viewingNeedsWeather: Boolean = false,
    viewingNeedsAqi: Boolean = false,
): PrefsChangeFetchPlan {
    if (next.offlineOnly || !next.hasWeatherCity) {
        return PrefsChangeFetchPlan(fetchWeather = false, fetchAirQuality = false)
    }
    val cityChanged =
        previous.weatherCity != next.weatherCity ||
            previous.weatherLat.toRawBits() != next.weatherLat.toRawBits() ||
            previous.weatherLon.toRawBits() != next.weatherLon.toRawBits()
    val wentOnline = previous.offlineOnly && !next.offlineOnly
    if (!cityChanged && !wentOnline) {
        return PrefsChangeFetchPlan(fetchWeather = false, fetchAirQuality = false)
    }
    val needWeather = activeNeedsWeather || viewingNeedsWeather
    val needAqi = activeNeedsAqi || viewingNeedsAqi
    return PrefsChangeFetchPlan(fetchWeather = needWeather, fetchAirQuality = needAqi)
}

/**
 * File-backed repository for user presets, placed home-screen widget instances, local assets/fonts,
 * persistent counters/timers, and privacy/network settings.
 */
class WidgetRepository(context: Context) {
    private val app = context.applicationContext
    private val presetsDir = File(app.filesDir, "presets").apply { mkdirs() }
    private val instancesDir = File(app.filesDir, "instances").apply { mkdirs() }
    private val activeWallpaperFile = File(app.filesDir, "active_wallpaper.json")
    private val activeDreamFile = File(app.filesDir, "active_dream.json")
    private val komponentsDir = File(app.filesDir, "komponents").apply { mkdirs() }
    private val assetsDir = File(app.filesDir, "assets").apply { mkdirs() }
    private val fontsDir = File(app.filesDir, "fonts").apply { mkdirs() }
    private val wallpaperBackdropFile = File(app.filesDir, "wallpaper_backdrop.png")
    private val prefs = app.getSharedPreferences("alloy_prefs", Context.MODE_PRIVATE)
    private val statePrefs = app.getSharedPreferences("alloy_state", Context.MODE_PRIVATE)
    private val pagerPrefs = app.getSharedPreferences("alloy_pager_state", Context.MODE_PRIVATE)
    private val extVarsPrefs = app.getSharedPreferences("alloy_extvars", Context.MODE_PRIVATE)
    private val apiPrefs = app.getSharedPreferences("alloy_api_conns", Context.MODE_PRIVATE)

    // ----- Local Named 3rd-Party API Connections (Android Keystore AES-GCM encrypted, never exported) -----

    fun listApiConnections(): List<ApiConnection> =
        synchronized(lock) {
            val enc = apiPrefs.getString("conns_enc", null)
            val raw =
                if (!enc.isNullOrEmpty()) {
                    when (val result = decryptVault(enc)) {
                        is VaultRead.Ok -> result.json
                        VaultRead.Corrupt -> {
                            android.util.Log.e("AlloyApiVault", "Failed to decrypt API vault; showing empty list")
                            "[]"
                        }
                        VaultRead.Transient -> {
                            android.util.Log.e("AlloyApiVault", "Transient Keystore failure reading API vault; showing empty list")
                            "[]"
                        }
                    }
                } else {
                    // Transparent migration from legacy plaintext SharedPreferences
                    val legacy = apiPrefs.getString("conns_json", "[]") ?: "[]"
                    if (legacy != "[]") {
                        encryptVault(legacy)?.let { cipher ->
                            apiPrefs.edit().putString("conns_enc", cipher).remove("conns_json").apply()
                        }
                    }
                    legacy
                }
            decodeApiConnections(raw)
        }

    fun saveApiConnection(conn: ApiConnection): Boolean {
        synchronized(lock) {
            val cleanId = conn.id.trim().lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
            if (cleanId.isEmpty()) return false
            val enc = apiPrefs.getString("conns_enc", null)
            if (!enc.isNullOrEmpty()) {
                when (decryptVault(enc)) {
                    is VaultRead.Ok -> Unit
                    VaultRead.Corrupt -> android.util.Log.e("AlloyApiVault", "Replacing unreadable encrypted API vault on save")
                    VaultRead.Transient -> {
                        android.util.Log.e("AlloyApiVault", "Transient Keystore failure; preserving existing API vault on save")
                        return false
                    }
                }
            }
            val fixed = conn.copy(id = cleanId)
            val cur = listApiConnections().filterNot { it.id == cleanId } + fixed
            return writeApiVault(encodeApiConnections(cur))
        }
    }

    fun deleteApiConnection(id: String): Boolean {
        synchronized(lock) {
            val enc = apiPrefs.getString("conns_enc", null)
            if (!enc.isNullOrEmpty()) {
                when (decryptVault(enc)) {
                    is VaultRead.Ok -> Unit
                    VaultRead.Corrupt -> android.util.Log.e("AlloyApiVault", "Replacing unreadable encrypted API vault on delete")
                    VaultRead.Transient -> {
                        android.util.Log.e("AlloyApiVault", "Transient Keystore failure; preserving existing API vault on delete")
                        return false
                    }
                }
            }
            val cur = listApiConnections().filterNot { it.id.equals(id, true) }
            return writeApiVault(encodeApiConnections(cur))
        }
    }

    private fun writeApiVault(json: String): Boolean {
        val enc = encryptVault(json) ?: run {
            android.util.Log.e("AlloyApiVault", "API vault encryption failed; refusing plaintext fallback")
            return false
        }
        apiPrefs.edit().putString("conns_enc", enc).remove("conns_json").apply()
        return true
    }

    private fun getVaultKey(): javax.crypto.SecretKey? =
        runCatching {
            val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            ks.getKey("alloy_api_vault_v1", null) as? javax.crypto.SecretKey
        }.getOrNull()

    private fun getOrCreateVaultKey(): javax.crypto.SecretKey? =
        getVaultKey() ?: runCatching {
            val kg = javax.crypto.KeyGenerator.getInstance(android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec =
                android.security.keystore.KeyGenParameterSpec.Builder(
                    "alloy_api_vault_v1",
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            kg.init(spec)
            kg.generateKey() as? javax.crypto.SecretKey
        }.getOrNull()

    private fun encryptVault(plain: String): String? =
        runCatching {
            val key = getOrCreateVaultKey() ?: return null
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ct.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
            android.util.Base64.encodeToString(combined, android.util.Base64.NO_WRAP)
        }.getOrNull()

    private sealed interface VaultRead {
        data class Ok(val json: String) : VaultRead
        object Corrupt : VaultRead
        object Transient : VaultRead
    }

    private fun decryptVault(encoded: String): VaultRead {
        val key: javax.crypto.SecretKey? =
            try {
                val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                ks.getKey("alloy_api_vault_v1", null) as? javax.crypto.SecretKey
            } catch (e: android.security.keystore.KeyPermanentlyInvalidatedException) {
                return VaultRead.Corrupt
            } catch (e: java.security.UnrecoverableKeyException) {
                return VaultRead.Corrupt
            } catch (e: Throwable) {
                android.util.Log.e("AlloyApiVault", "Keystore read failed", e)
                return VaultRead.Transient
            }
        if (key == null) return VaultRead.Corrupt
        val combined =
            try {
                android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP)
            } catch (e: IllegalArgumentException) {
                return VaultRead.Corrupt
            }
        if (combined.isEmpty()) return VaultRead.Corrupt
        val ivLen = combined[0].toInt() and 0xFF
        if (ivLen <= 0 || 1 + ivLen >= combined.size) return VaultRead.Corrupt
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ct = combined.copyOfRange(1 + ivLen, combined.size)
        return try {
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
            VaultRead.Ok(String(cipher.doFinal(ct), Charsets.UTF_8))
        } catch (e: javax.crypto.AEADBadTagException) {
            VaultRead.Corrupt
        } catch (e: android.security.keystore.KeyPermanentlyInvalidatedException) {
            VaultRead.Corrupt
        } catch (e: Throwable) {
            android.util.Log.e("AlloyApiVault", "Transient Keystore decrypt failure", e)
            VaultRead.Transient
        }
    }
    private val lock = Any()

    // ----- Komponent Library (reusable .vkomp sub-widgets) -----

    fun listKomponents(): List<dev.vulcanlauncher.alloy.model.WidgetLayer.KomponentLayer> =
        synchronized(lock) {
            komponentsDir.listFiles { f -> f.isFile && f.name.endsWith(".vkomp") }
                ?.sortedByDescending { it.lastModified() }
                ?.mapNotNull { f ->
                    runCatching { f.readText(Charsets.UTF_8) }.getOrNull()?.let { WidgetCodec.decodeKomponentJson(it) }
                }
                .orEmpty()
        }

    fun saveKomponent(k: dev.vulcanlauncher.alloy.model.WidgetLayer.KomponentLayer) {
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
        val fullKey = "$src:$key"
        synchronized(lock) {
            if (!extVarsPrefs.contains(fullKey) && extVarsPrefs.all.size >= MAX_EXTERNAL_VARS) return
            extVarsPrefs.edit().putString(fullKey, value.take(512)).apply()
        }
    }

    fun readExternalVars(): Map<String, String> =
        extVarsPrefs.all.entries
            .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
            .toMap()

    // ----- Settings -----

    fun loadPrefs(): AppPrefs {
        val rawCity = prefs.getString("weather_city", "")?.trim().orEmpty()
        val rawLat = java.lang.Double.longBitsToDouble(prefs.getLong("weather_lat", java.lang.Double.doubleToRawLongBits(Double.NaN)))
        val rawLon = java.lang.Double.longBitsToDouble(prefs.getLong("weather_lon", java.lang.Double.doubleToRawLongBits(Double.NaN)))
        val validCoords = rawCity.isNotEmpty() && rawLat.isFinite() && rawLon.isFinite() && rawLat in -90.0..90.0 && rawLon in -180.0..180.0
        return AppPrefs(
            offlineOnly = prefs.getBoolean("offline_only", false),
            weatherCity = if (validCoords) rawCity else "",
            weatherLat = if (validCoords) rawLat else Double.NaN,
            weatherLon = if (validCoords) rawLon else Double.NaN,
            refreshIntervalMin = prefs.getInt("refresh_min", 30).coerceIn(15, 360),
            studioUrl = prefs.getString("studio_url", AppPrefs.DEFAULT_STUDIO_URL)?.takeIf { it.isNotBlank() } ?: AppPrefs.DEFAULT_STUDIO_URL,
            taskerBridgeEnabled = prefs.getBoolean("tasker_bridge_enabled", true),
            updateMode = UpdateMode.parse(prefs.getString("update_mode", UpdateMode.SMART.id)),
        )
    }

    fun savePrefs(p: AppPrefs) {
        prefs.edit()
            .putBoolean("offline_only", p.offlineOnly)
            .putString("weather_city", p.weatherCity)
            .putLong("weather_lat", java.lang.Double.doubleToRawLongBits(p.weatherLat))
            .putLong("weather_lon", java.lang.Double.doubleToRawLongBits(p.weatherLon))
            .putInt("refresh_min", p.refreshIntervalMin.coerceIn(15, 360))
            .putString("studio_url", p.studioUrl.trim().ifEmpty { AppPrefs.DEFAULT_STUDIO_URL })
            .putBoolean("tasker_bridge_enabled", p.taskerBridgeEnabled)
            .putString("update_mode", p.updateMode.id)
            .apply()
    }

    // ----- Pending Pin-to-Home Queue (filesDir so OS cache cleaner won't drop it; pruned >1h) -----

    fun savePendingPin(token: String, doc: WidgetDocument) {
        synchronized(lock) {
            val safe = sanitizeId(token).ifEmpty { "pin" }
            val dir = File(app.filesDir, "pending_pins").apply { mkdirs() }
            val cutoff = System.currentTimeMillis() - 60 * 60_000L
            dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
            writeAtomic(File(dir, "$safe.json"), WidgetCodec.encodeJson(doc, pretty = false))
        }
    }

    fun consumePendingPin(token: String): WidgetDocument? =
        synchronized(lock) {
            val safe = sanitizeId(token).ifEmpty { return null }
            val f = File(File(app.filesDir, "pending_pins"), "$safe.json")
            if (!f.isFile) return null
            val raw = runCatching { f.readText(Charsets.UTF_8) }.getOrNull()
            f.delete()
            raw?.let { (WidgetCodec.decodeAny(it) as? CodecResult.Ok)?.value }
        }

    fun readAssetBytes(key: String): ByteArray? {
        val clean = key.replace('\\', '/').trimStart('/')
        val base = if (clean.startsWith("fonts/")) fontsDir else assetsDir
        val fileName = clean.substringAfterLast('/')
        if (fileName.isEmpty() || fileName == "." || fileName == "..") return null
        val f = File(base, fileName)
        return if (f.isFile) runCatching { f.readBytes() }.getOrNull() else null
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

    // ----- Active Live Wallpaper (KLWP Engine) -----

    fun loadActiveWallpaper(): WidgetDocument? =
        synchronized(lock) {
            if (!activeWallpaperFile.isFile) return null
            val raw = runCatching { activeWallpaperFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
            (WidgetCodec.decodeAny(raw) as? CodecResult.Ok)?.value
        }

    fun loadActiveWallpaperOrDefault(): WidgetDocument =
        loadActiveWallpaper() ?: BuiltinPresets.meridianHorizonWallpaper()

    fun saveActiveWallpaper(doc: WidgetDocument) {
        synchronized(lock) {
            writeAtomic(activeWallpaperFile, WidgetCodec.encodeJson(doc, pretty = true))
        }
    }

    fun clearActiveWallpaper() {
        synchronized(lock) {
            activeWallpaperFile.delete()
        }
    }

    // ----- Active StandBy / Screensaver (DreamService) -----

    fun loadActiveDream(): WidgetDocument? =
        synchronized(lock) {
            if (!activeDreamFile.isFile) return null
            val raw = runCatching { activeDreamFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
            (WidgetCodec.decodeAny(raw) as? CodecResult.Ok)?.value
        }

    fun loadActiveDreamOrDefault(): WidgetDocument =
        loadActiveDream() ?: loadActiveWallpaper() ?: BuiltinPresets.ALL.first()

    fun saveActiveDream(doc: WidgetDocument) {
        synchronized(lock) {
            writeAtomic(activeDreamFile, WidgetCodec.encodeJson(doc, pretty = true))
        }
    }

    fun clearActiveDream() {
        synchronized(lock) {
            activeDreamFile.delete()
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
            val scalePct =
                root.optInt("scalePct", 100).coerceIn(
                    dev.vulcanlauncher.alloy.model.WidgetSizeResolver.MIN_USER_SCALE_PCT,
                    dev.vulcanlauncher.alloy.model.WidgetSizeResolver.MAX_USER_SCALE_PCT,
                )
            val fillWidth = root.optBoolean("fillWidth", false)
            val bdObj = root.optJSONObject("backdrop")
            val backdrop =
                if (bdObj != null) {
                    BackdropCutout(
                        enabled = bdObj.optBoolean("enabled", false),
                        xPct = bdObj.optDouble("x", 0.05).toFloat().coerceIn(0f, 0.95f),
                        yPct = bdObj.optDouble("y", 0.12).toFloat().coerceIn(0f, 0.95f),
                        wPct = bdObj.optDouble("w", 0.90).toFloat().coerceIn(0.05f, 1f),
                        hPct = bdObj.optDouble("h", 0.24).toFloat().coerceIn(0.05f, 1f),
                        blurDp = bdObj.optDouble("blur", 0.0).toFloat().coerceIn(0f, 24f),
                    )
                } else {
                    BackdropCutout()
                }
            PlacedWidgetBinding(appWidgetId, doc, w, h, scalePct, fillWidth, backdrop)
        }

    fun savePlacedWidget(
        appWidgetId: Int,
        doc: WidgetDocument,
        widthDp: Float,
        heightDp: Float,
        scalePct: Int? = null,
        fillWidth: Boolean? = null,
        backdrop: BackdropCutout? = null,
    ) {
        synchronized(lock) {
            val prev = if (scalePct == null || fillWidth == null || backdrop == null) loadPlacedWidget(appWidgetId) else null
            val finalScale =
                (scalePct ?: prev?.scalePct ?: 100).coerceIn(
                    dev.vulcanlauncher.alloy.model.WidgetSizeResolver.MIN_USER_SCALE_PCT,
                    dev.vulcanlauncher.alloy.model.WidgetSizeResolver.MAX_USER_SCALE_PCT,
                )
            val finalFill = fillWidth ?: prev?.fillWidth ?: false
            val finalBackdrop = backdrop ?: prev?.backdrop ?: BackdropCutout()
            val wrapper =
                JSONObject()
                    .put("widthDp", widthDp.toDouble())
                    .put("heightDp", heightDp.toDouble())
                    .put("scalePct", finalScale)
                    .put("fillWidth", finalFill)
                    .apply {
                        if (finalBackdrop.enabled) {
                            put(
                                "backdrop",
                                JSONObject()
                                    .put("enabled", true)
                                    .put("x", finalBackdrop.xPct.toDouble())
                                    .put("y", finalBackdrop.yPct.toDouble())
                                    .put("w", finalBackdrop.wPct.toDouble())
                                    .put("h", finalBackdrop.hPct.toDouble())
                                    .put("blur", finalBackdrop.blurDp.toDouble()),
                            )
                        }
                    }
                    .put("doc", JSONObject(WidgetCodec.encodeJson(doc)))
            if (prev != null && prev.document.id != doc.id) {
                clearPagerPages(appWidgetId)
            }
            writeAtomic(File(instancesDir, "$appWidgetId.json"), wrapper.toString())
        }
    }

    fun updatePlacedWidgetBackdrop(appWidgetId: Int, backdrop: BackdropCutout) {
        synchronized(lock) {
            val cur = loadPlacedWidget(appWidgetId) ?: return
            savePlacedWidget(appWidgetId, cur.document, cur.widthDp, cur.heightDp, cur.scalePct, cur.fillWidth, backdrop)
        }
    }

    // ----- Widgy-style Transparent / Frosted Wallpaper Cutout -----

    fun saveWallpaperBackdrop(bytes: ByteArray): Boolean =
        synchronized(lock) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching false
                var sample = 1
                while (opts.outWidth / sample > 1440 || opts.outHeight / sample > 2880) sample *= 2
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return@runCatching false
                val tmp = File(wallpaperBackdropFile.parentFile, "${wallpaperBackdropFile.name}.tmp")
                try {
                    val compressed = tmp.outputStream().use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    if (!compressed || tmp.length() == 0L) return@runCatching false
                    if (!tmp.renameTo(wallpaperBackdropFile)) {
                        tmp.copyTo(wallpaperBackdropFile, overwrite = true)
                    }
                    true
                } finally {
                    bmp.recycle()
                    if (tmp.exists()) tmp.delete()
                }
            }.getOrDefault(false)
        }

    fun hasWallpaperBackdrop(): Boolean = wallpaperBackdropFile.isFile && wallpaperBackdropFile.length() > 0L

    fun clearWallpaperBackdrop() {
        synchronized(lock) { wallpaperBackdropFile.delete() }
    }

    fun loadWallpaperBackdropSlice(cutout: BackdropCutout): Bitmap? =
        synchronized(lock) {
            if (!cutout.enabled || !wallpaperBackdropFile.isFile) return null
            runCatching {
                val full = BitmapFactory.decodeFile(wallpaperBackdropFile.absolutePath) ?: return null
                if (full.width < 2 || full.height < 2) {
                    full.recycle()
                    return null
                }
                val x = (cutout.xPct * full.width).toInt().coerceIn(0, full.width - 2)
                val y = (cutout.yPct * full.height).toInt().coerceIn(0, full.height - 2)
                val w = (cutout.wPct * full.width).toInt().coerceIn(2, full.width - x)
                val h = (cutout.hPct * full.height).toInt().coerceIn(2, full.height - y)
                val crop = Bitmap.createBitmap(full, x, y, w, h)
                if (crop !== full) full.recycle()
                if (cutout.blurDp >= 1f) {
                    val blurred = dev.vulcanlauncher.alloy.render.ImageFx.stackBlur(crop, cutout.blurDp.toInt().coerceIn(1, 24))
                    if (blurred !== crop) crop.recycle()
                    blurred
                } else {
                    crop
                }
            }.getOrNull()
        }

    // ----- Full Library Backup / Restore Pack (.vwgtpack, excludes API Vault secrets) -----

    fun exportBackupPackBytes(): ByteArray {
        val assets = LinkedHashMap<String, ByteArray>()
        assetsDir.listFiles { f -> f.isFile }?.forEach { f ->
            runCatching { assets["assets/${f.name}"] = f.readBytes() }
        }
        fontsDir.listFiles { f -> f.isFile }?.forEach { f ->
            runCatching { assets["fonts/${f.name}"] = f.readBytes() }
        }
        val p = loadPrefs()
        val prefsJson =
            JSONObject()
                .put("offlineOnly", p.offlineOnly)
                .put("weatherCity", p.weatherCity)
                .apply {
                    if (p.hasWeatherCity) {
                        put("weatherLat", p.weatherLat)
                        put("weatherLon", p.weatherLon)
                    }
                }
                .put("refreshIntervalMin", p.refreshIntervalMin)
                .put("studioUrl", p.studioUrl)
                .put("taskerBridgeEnabled", p.taskerBridgeEnabled)
                .put("updateMode", p.updateMode.id)
                .toString(2)
        val stateJson =
            synchronized(lock) {
                val root = readStateRoot()
                if (root.length() > 0) root.toString(2) else null
            }
        val themeStore = ThemeStore(app)
        val themesJson =
            JSONObject()
                .put("current", dev.vulcanlauncher.alloy.model.ThemeCodec.encode(themeStore.current()))
                .put("saved", org.json.JSONArray(themeStore.saved().map(dev.vulcanlauncher.alloy.model.ThemeCodec::encode)))
                .toString(2)
        val lookStore = LookStore(app)
        val savedLooks = lookStore.saved()
        val looksJson =
            if (savedLooks.isNotEmpty()) {
                org.json.JSONArray(savedLooks.map(dev.vulcanlauncher.alloy.model.LookCodec::encode)).toString(2)
            } else {
                null
            }
        val backdropBytes =
            synchronized(lock) {
                if (wallpaperBackdropFile.isFile && wallpaperBackdropFile.length() in 1L..dev.vulcanlauncher.alloy.model.VWGTPACK_MAX_ENTRY_BYTES) {
                    runCatching { wallpaperBackdropFile.readBytes() }.getOrNull()
                } else {
                    null
                }
            }
        return dev.vulcanlauncher.alloy.model.WidgetBackupPack.encodePack(
            dev.vulcanlauncher.alloy.model.WidgetBackupBundle(
                presets = listPresets(),
                komponents = listKomponents(),
                activeWallpaper = loadActiveWallpaper(),
                activeDream = loadActiveDream(),
                assets = assets,
                prefsJson = prefsJson,
                stateJson = stateJson,
                themesJson = themesJson,
                looksJson = looksJson,
                wallpaperBackdrop = backdropBytes,
            ),
        )
    }

    fun importBackupPackBytes(bytes: ByteArray): CodecResult<dev.vulcanlauncher.alloy.model.WidgetBackupBundle> {
        val decoded = dev.vulcanlauncher.alloy.model.WidgetBackupPack.decodePack(bytes)
        if (decoded !is CodecResult.Ok) return decoded
        val b = decoded.value
        return try {
            for ((rel, data) in b.assets) saveAsset(rel, data)
            for (doc in b.presets) savePreset(doc)
            for (k in b.komponents) saveKomponent(k)
            b.activeWallpaper?.let { saveActiveWallpaper(it) }
            b.activeDream?.let { saveActiveDream(it) }
            b.wallpaperBackdrop?.let { saveWallpaperBackdrop(it) }
            b.themesJson?.let { raw ->
                runCatching {
                    val o = JSONObject(raw)
                    val ts = ThemeStore(app)
                    o.optString("current", "").takeIf { it.isNotEmpty() }?.let(dev.vulcanlauncher.alloy.model.ThemeCodec::decode)?.let { ts.saveCurrent(it) }
                    o.optJSONArray("saved")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotEmpty() }?.let(dev.vulcanlauncher.alloy.model.ThemeCodec::decode)?.let { ts.save(it) }
                        }
                    }
                }
            }
            b.looksJson?.let { raw ->
                runCatching {
                    val arr = org.json.JSONArray(raw)
                    val ls = LookStore(app)
                    val restored = (0 until arr.length()).mapNotNull { i -> dev.vulcanlauncher.alloy.model.LookCodec.decode(arr.optString(i)) }
                    if (restored.isNotEmpty()) {
                        val merged = (restored + ls.saved()).distinctBy { it.name }.take(24)
                        ls.writeSaved(merged)
                    }
                }
            }
            dev.vulcanlauncher.alloy.model.WidgetBackupPack.parsePrefsJson(b.prefsJson)?.let { restored ->
                val current = loadPrefs()
                savePrefs(
                    AppPrefs(
                        offlineOnly = restored.offlineOnly ?: current.offlineOnly,
                        weatherCity = restored.weatherCity,
                        weatherLat = restored.weatherLat,
                        weatherLon = restored.weatherLon,
                        refreshIntervalMin = restored.refreshIntervalMin,
                        studioUrl = restored.studioUrl ?: current.studioUrl,
                        taskerBridgeEnabled = restored.taskerBridgeEnabled,
                        updateMode = UpdateMode.parse(restored.updateModeId),
                    ),
                )
            }
            dev.vulcanlauncher.alloy.model.WidgetBackupPack.sanitizeStateJson(b.stateJson)?.let { restoredState ->
                synchronized(lock) {
                    writeStateRoot(restoredState)
                }
            }
            decoded
        } catch (e: Exception) {
            CodecResult.Error("restore_failed")
        }
    }

    fun updatePlacedWidgetSize(appWidgetId: Int, widthDp: Float, heightDp: Float) {
        synchronized(lock) {
            val cur = loadPlacedWidget(appWidgetId) ?: return
            savePlacedWidget(appWidgetId, cur.document, widthDp, heightDp, cur.scalePct, cur.fillWidth)
        }
    }

    fun updatePlacedWidgetScale(appWidgetId: Int, scalePct: Int, fillWidth: Boolean) {
        synchronized(lock) {
            val cur = loadPlacedWidget(appWidgetId) ?: return
            savePlacedWidget(appWidgetId, cur.document, cur.widthDp, cur.heightDp, scalePct, fillWidth)
        }
    }

    fun deletePlacedWidget(appWidgetId: Int) {
        synchronized(lock) {
            File(instancesDir, "$appWidgetId.json").delete()
            clearPagerPages(appWidgetId)
        }
    }

    // ----- Per-Widget Pager Page State (survives periodic RemoteViews redraws) -----

    fun loadPagerPages(appWidgetId: Int): Map<Int, Int> {
        val out = LinkedHashMap<Int, Int>(LIVE_PAGER_SLOTS)
        for (slot in 0 until LIVE_PAGER_SLOTS) {
            val key = "${appWidgetId}_$slot"
            if (pagerPrefs.contains(key)) {
                out[slot] = pagerPrefs.getInt(key, 0).coerceIn(0, VWGT_MAX_PAGER_PAGES - 1)
            }
        }
        return out
    }

    fun getPagerPage(appWidgetId: Int, slot: Int): Int =
        pagerPrefs.getInt("${appWidgetId}_$slot", 0).coerceIn(0, VWGT_MAX_PAGER_PAGES - 1)

    fun setPagerPage(appWidgetId: Int, slot: Int, pageIndex: Int) {
        if (slot !in 0 until LIVE_PAGER_SLOTS) return
        pagerPrefs.edit().putInt("${appWidgetId}_$slot", pageIndex.coerceIn(0, VWGT_MAX_PAGER_PAGES - 1)).apply()
    }

    fun clearPagerPages(appWidgetId: Int) {
        val ed = pagerPrefs.edit()
        for (slot in 0 until LIVE_PAGER_SLOTS) ed.remove("${appWidgetId}_$slot")
        ed.remove("${appWidgetId}_sig").remove("${appWidgetId}_alt")
        ed.apply()
    }

    /**
     * Which of the two identical root layouts to use. It switches whenever the auto pager setup changes, so the
     * launcher inflates new flippers: a reused flipper keeps the timer it was attached with (an hour when hidden).
     */
    fun pagerLayoutAlt(appWidgetId: Int, autoPagerSig: String): Boolean {
        val alt = pagerPrefs.getBoolean("${appWidgetId}_alt", false)
        if (pagerPrefs.getString("${appWidgetId}_sig", "") == autoPagerSig) return alt
        pagerPrefs.edit().putString("${appWidgetId}_sig", autoPagerSig).putBoolean("${appWidgetId}_alt", !alt).apply()
        return !alt
    }

    // ----- Assets & Custom Fonts -----

    fun saveAsset(relPath: String, bytes: ByteArray): String {
        val fileName = relPath.substringAfterLast('/').filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "._-" }
        if (fileName.isEmpty() || fileName == "." || fileName == "..") return ""
        val target = if (relPath.startsWith("fonts/")) File(fontsDir, fileName) else File(assetsDir, fileName)
        synchronized(lock) {
            val tmp = File(target.parentFile, "${target.name}.tmp")
            try {
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(target)) {
                    target.writeBytes(bytes)
                }
            } finally {
                if (tmp.exists()) tmp.delete()
            }
        }
        return if (relPath.startsWith("fonts/")) "fonts/$fileName" else "assets/$fileName"
    }

    fun loadAssetBitmap(sourceKey: String, maxSidePx: Int = 720, net: NetworkDataStore? = null): Bitmap? {
        if (sourceKey == "media:cover") return VulcanNotificationListener.latestCoverBitmap
        if (sourceKey.startsWith("https://")) return net?.loadCachedRemoteImage(sourceKey, maxSidePx)
        val name = sourceKey.removePrefix("assets/").substringAfterLast('/')
        if (name.isEmpty() || name == "." || name == "..") return null
        val f = File(assetsDir, name)
        if (!f.isFile) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > maxSidePx || opts.outHeight / sample > maxSidePx) sample *= 2
        val dec = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(f.absolutePath, dec) }.getOrNull()
    }

    fun loadCustomFont(fontKey: String): Typeface? {
        if (!fontKey.startsWith("fonts/")) return null
        val f = File(fontsDir, fontKey.removePrefix("fonts/").substringAfterLast('/'))
        return dev.vulcanlauncher.alloy.render.EmbeddedFontCache.loadFromFile(f)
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
            val next = (counters.optInt(key, 0).toLong() + delta.toLong()).coerceIn(0L, 99_999L).toInt()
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

    fun readTimers(nowMs: Long = System.currentTimeMillis()): Map<String, TimerSnapshot> =
        synchronized(lock) {
            val root = readStateRoot()
            val obj = root.optJSONObject("timers") ?: return emptyMap()
            val out = LinkedHashMap<String, TimerSnapshot>()
            var mutated = false
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val t = obj.optJSONObject(k) ?: continue
                val targetMs = t.optLong("targetMs", 0L)
                val remainingMs = t.optLong("remainingMs", 0L)
                val running = t.optBoolean("running", false)
                if (running && (targetMs <= 0L || targetMs <= nowMs)) {
                    // Auto-expire finished timers so the 1-second ticker stops immediately.
                    t.put("running", false).put("remainingMs", 0L).put("targetMs", 0L)
                    mutated = true
                    out[k] = TimerSnapshot(targetMs = 0L, remainingMs = 0L, running = false)
                } else {
                    out[k] = TimerSnapshot(targetMs = targetMs, remainingMs = remainingMs, running = running)
                }
            }
            if (mutated) writeStateRoot(root)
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
        val c = java.util.GregorianCalendar(java.util.TimeZone.getDefault(), Locale.US)
        return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.writeText(content, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    companion object {
        private const val MAX_EXTERNAL_VARS = 200
    }
}
