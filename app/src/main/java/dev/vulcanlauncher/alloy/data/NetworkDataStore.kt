package dev.vulcanlauncher.alloy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dev.vulcanlauncher.alloy.formula.AirQualitySnapshot
import dev.vulcanlauncher.alloy.formula.ForecastDay
import dev.vulcanlauncher.alloy.formula.ForecastHour
import dev.vulcanlauncher.alloy.formula.RssEntry
import dev.vulcanlauncher.alloy.formula.WeatherSnapshot
import dev.vulcanlauncher.alloy.formula.wmoWeatherInfo
import dev.vulcanlauncher.alloy.model.LookCodec
import dev.vulcanlauncher.alloy.model.isSafeHttpsUrl
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

const val NET_MAX_RESPONSE_BYTES = 256 * 1024
const val NET_TIMEOUT_MS = 8_000
const val NET_TOTAL_TIMEOUT_MS = 20_000

private fun JSONObject.optFiniteFloat(key: String, fallback: Float): Float {
    if (!has(key) || isNull(key)) return fallback
    val v = optDouble(key, fallback.toDouble()).toFloat()
    return if (v.isFinite()) v else fallback
}

private fun JSONArray.optFiniteFloat(index: Int, fallback: Float): Float {
    if (index < 0 || index >= length()) return fallback
    val v = optDouble(index, fallback.toDouble()).toFloat()
    return if (v.isFinite()) v else fallback
}

data class GeocodedCity(val name: String, val admin: String, val country: String, val lat: Double, val lon: Double)

/**
 * Privacy-first optional HTTPS network data store:
 * - Zero calls ever occur when `offlineOnly == true`, and none in the background unless a widget uses network formulas.
 * - Look files and picture wallpapers are fetched only when the person opens a `#look=` link or sets such a look up.
 * - Open-Meteo weather & geocoding (free, zero API keys, zero account).
 * - RSS/Atom feeds & HTTP JSON endpoints with strict HTTPS + SSRF guard + disk cache + stale-offline fallback.
 */
class NetworkDataStore(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "net_cache").apply { mkdirs() }
    private val imgCacheDir = File(cacheDir, "images").apply { mkdirs() }
    private val weatherFile = File(cacheDir, "weather.json")
    private val aqiFile = File(cacheDir, "aqi.json")
    private val rssIndexFile = File(cacheDir, "rss_cache.json")
    private val jsonIndexFile = File(cacheDir, "json_cache.json")
    private val apiIndexFile = File(cacheDir, "api_cache.json")
    private val cacheLock = Any()

    private fun writeAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(text, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun readCachedAirQuality(): AirQualitySnapshot? =
        synchronized(cacheLock) {
            if (!aqiFile.isFile) return null
            val o = runCatching { JSONObject(aqiFile.readText(Charsets.UTF_8)) }.getOrNull() ?: return null
            AirQualitySnapshot(
                usAqi = o.optInt("usAqi", 0),
                euAqi = o.optInt("euAqi", 0),
                pm25 = o.optFiniteFloat("pm25", 0f),
                pm10 = o.optFiniteFloat("pm10", 0f),
                ozone = o.optFiniteFloat("ozone", 0f),
                label = o.optString("label", "Good"),
                updatedMs = o.optLong("updatedMs", 0L),
            )
        }

    fun fetchAirQualityNow(prefs: AppPrefs): AirQualitySnapshot? {
        if (prefs.offlineOnly || !prefs.hasWeatherCity) return readCachedAirQuality()
        val url =
            "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=${prefs.weatherLat}&longitude=${prefs.weatherLon}" +
                "&current=us_aqi,european_aqi,pm2_5,pm10,ozone"
        val body = httpGetSafe(url) ?: return readCachedAirQuality()
        val snap = parseOpenMeteoAqi(body, System.currentTimeMillis()) ?: return readCachedAirQuality()
        synchronized(cacheLock) {
            runCatching {
                val j =
                    JSONObject()
                        .put("usAqi", snap.usAqi)
                        .put("euAqi", snap.euAqi)
                        .put("pm25", snap.pm25.toDouble())
                        .put("pm10", snap.pm10.toDouble())
                        .put("ozone", snap.ozone.toDouble())
                        .put("label", snap.label)
                        .put("updatedMs", snap.updatedMs)
                writeAtomic(aqiFile, j.toString())
            }
        }
        return snap
    }

    fun loadCachedRemoteImage(url: String, maxSidePx: Int = 720): Bitmap? {
        if (!isSafeHttpsUrl(url)) return null
        val f = File(imgCacheDir, "${sha256Short(url)}.img")
        if (!f.isFile) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outWidth / sample > maxSidePx || opts.outHeight / sample > maxSidePx) sample *= 2
        return runCatching { BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull()
    }

    fun fetchRemoteImage(url: String, offlineOnly: Boolean): Boolean {
        if (offlineOnly || !isSafeHttpsUrl(url)) return false
        val bytes = httpGetBytesSafe(url, maxBytes = 2 * 1024 * 1024) ?: return false
        // Validate the decoded image bounds before caching: reject zero/negative or absurdly large dimensions.
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth !in 1..16384 || opts.outHeight !in 1..16384) return false
        val f = File(imgCacheDir, "${sha256Short(url)}.img")
        return synchronized(cacheLock) {
            runCatching {
                val tmp = File(f.parentFile, "${f.name}.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(f)) {
                    f.writeBytes(bytes)
                    tmp.delete()
                }
            }.isSuccess
        }
    }

    /**
     * A look file a person opened or scanned (`#look=`): UTF-8 JSON of at most [LookCodec.MAX_JSON] bytes, or null.
     * Never called in the background.
     */
    fun fetchLookFile(url: String, offlineOnly: Boolean): String? {
        if (offlineOnly) return null
        val bytes = httpGetBytesSafe(url, LookCodec.MAX_JSON) ?: return null
        return runCatching { bytes.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
    }

    /**
     * A look's picture wallpaper, fetched only while the person sets that look up: at most
     * [LookCodec.MAX_PICTURE_BYTES], matching [sha256], and decodable (sampled to at most 4096 px a side).
     */
    fun fetchPicture(url: String, sha256: String, offlineOnly: Boolean): Pair<ByteArray, Bitmap>? {
        if (offlineOnly) return null
        val bytes = httpGetBytesSafe(url, LookCodec.MAX_PICTURE_BYTES) ?: return null
        if (!LookCodec.pictureMatches(bytes, sha256)) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth !in 1..16384 || opts.outHeight !in 1..16384) return null
        if (opts.outWidth.toLong() * opts.outHeight.toLong() > 64_000_000L) return null
        var sample = 1
        while (opts.outWidth / sample > 4096 || opts.outHeight / sample > 4096) sample *= 2
        val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) }.getOrNull() ?: return null
        return bytes to bmp
    }

    private fun sha256Short(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .take(12).joinToString("") { "%02x".format(it) }

    private fun httpGetBytesSafe(rawUrl: String, maxBytes: Int): ByteArray? {
        if (!isSafeHttpsUrl(rawUrl)) return null
        return runCatching {
            val url = URL(rawUrl)
            val addrs = InetAddress.getAllByName(url.host)
            if (addrs.isEmpty() || addrs.any { isDisallowedIp(it) }) return null
            val pinnedIps = addrs.filter { !isDisallowedIp(it) }
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = NET_TIMEOUT_MS
                readTimeout = NET_TIMEOUT_MS
                setRequestProperty("User-Agent", "Alloy/0.1 (Android; OpenSource)")
                if (this is HttpsURLConnection) {
                    val base = sslSocketFactory
                    sslSocketFactory = PinnedSSLSocketFactory(base, pinnedIps, url.host, NET_TIMEOUT_MS)
                }
            }
            val deadlineNs = System.nanoTime() + NET_TOTAL_TIMEOUT_MS * 1_000_000L
            try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        if (System.nanoTime() > deadlineNs) return null
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) return null
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun readCachedWeather(): WeatherSnapshot? =
        synchronized(cacheLock) {
            if (!weatherFile.isFile) return null
            val raw = runCatching { weatherFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            parseCachedWeather(obj)
        }

    /** Saves weather pushed locally by Breezy Weather / Gadgetbridge (works 100% offline). */
    fun saveExternalWeather(snap: WeatherSnapshot) {
        synchronized(cacheLock) {
            runCatching { writeAtomic(weatherFile, serializeWeather(snap).toString()) }
        }
    }

    /** Saves air quality pushed locally by Breezy Weather / Gadgetbridge (works 100% offline). */
    fun saveExternalAirQuality(snap: AirQualitySnapshot) {
        synchronized(cacheLock) {
            runCatching {
                val j =
                    JSONObject()
                        .put("usAqi", snap.usAqi)
                        .put("euAqi", snap.euAqi)
                        .put("pm25", snap.pm25.toDouble())
                        .put("pm10", snap.pm10.toDouble())
                        .put("ozone", snap.ozone.toDouble())
                        .put("label", snap.label)
                        .put("updatedMs", snap.updatedMs)
                writeAtomic(aqiFile, j.toString())
            }
        }
    }

    /** Clears cached weather & air-quality snapshots (e.g., when weather city is changed or cleared). */
    fun clearWeatherCache() {
        synchronized(cacheLock) {
            weatherFile.delete()
            aqiFile.delete()
        }
    }

    /** Removes cached body for a deleted API connection so widgets stop displaying stale data. */
    fun removeCachedApi(id: String) {
        synchronized(cacheLock) {
            if (!apiIndexFile.isFile) return
            val obj = runCatching { JSONObject(apiIndexFile.readText(Charsets.UTF_8)) }.getOrNull() ?: return
            obj.remove(id.trim().lowercase(Locale.US))
            runCatching { writeAtomic(apiIndexFile, obj.toString()) }
        }
    }

    fun fetchWeatherNow(prefs: AppPrefs): WeatherSnapshot? {
        if (prefs.offlineOnly || !prefs.hasWeatherCity) return readCachedWeather()
        val url =
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${prefs.weatherLat}&longitude=${prefs.weatherLon}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,wind_direction_10m,surface_pressure,precipitation" +
                "&hourly=temperature_2m,precipitation_probability,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max,sunrise,sunset" +
                "&timezone=auto&forecast_days=7"
        val body = httpGetSafe(url) ?: return readCachedWeather()
        val snap = parseOpenMeteoResponse(body, prefs.weatherCity, System.currentTimeMillis()) ?: return readCachedWeather()
        synchronized(cacheLock) {
            runCatching { writeAtomic(weatherFile, serializeWeather(snap).toString()) }
        }
        return snap
    }

    fun searchCities(query: String, offlineOnly: Boolean): List<GeocodedCity> {
        if (offlineOnly || query.trim().length < 2) return emptyList()
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGetSafe("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=en&format=json") ?: return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<GeocodedCity>()
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            val name = r.optString("name").trim()
            if (name.isEmpty()) continue
            out +=
                GeocodedCity(
                    name = name,
                    admin = r.optString("admin1").trim(),
                    country = r.optString("country").trim(),
                    lat = r.optDouble("latitude", 0.0),
                    lon = r.optDouble("longitude", 0.0),
                )
        }
        return out
    }

    fun readAllCachedRss(): Map<String, List<RssEntry>> =
        synchronized(cacheLock) {
            if (!rssIndexFile.isFile) return emptyMap()
            val obj = runCatching { JSONObject(rssIndexFile.readText(Charsets.UTF_8)) }.getOrNull() ?: return emptyMap()
            val out = LinkedHashMap<String, List<RssEntry>>()
            val ks = obj.keys()
            while (ks.hasNext()) {
                val u = ks.next()
                val arr = obj.optJSONArray(u) ?: continue
                val list = ArrayList<RssEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list += RssEntry(o.optString("title"), o.optString("desc"), o.optString("date"), o.optString("link"))
                }
                out[u] = list
            }
            out
        }

    fun fetchRssFeed(url: String, offlineOnly: Boolean): List<RssEntry> {
        if (offlineOnly || !isSafeHttpsUrl(url)) return readAllCachedRss()[url].orEmpty()
        val body = httpGetSafe(url) ?: return readAllCachedRss()[url].orEmpty()
        val entries = parseRssOrAtomXml(body)
        if (entries.isNotEmpty()) {
            synchronized(cacheLock) {
                val root = runCatching { JSONObject(rssIndexFile.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
                val arr = JSONArray()
                for (e in entries) {
                    arr.put(JSONObject().put("title", e.title).put("desc", e.description).put("date", e.date).put("link", e.link))
                }
                root.put(url, arr)
                runCatching { writeAtomic(rssIndexFile, root.toString()) }
            }
        }
        return entries
    }

    fun readAllCachedJson(): Map<String, String> =
        synchronized(cacheLock) {
            if (!jsonIndexFile.isFile) return emptyMap()
            val obj = runCatching { JSONObject(jsonIndexFile.readText(Charsets.UTF_8)) }.getOrNull() ?: return emptyMap()
            val out = LinkedHashMap<String, String>()
            val ks = obj.keys()
            while (ks.hasNext()) {
                val u = ks.next()
                out[u] = obj.optString(u)
            }
            out
        }

    fun fetchJsonFeed(url: String, offlineOnly: Boolean): String? {
        if (offlineOnly || !isSafeHttpsUrl(url)) return readAllCachedJson()[url]
        val body = httpGetSafe(url) ?: return readAllCachedJson()[url]
        synchronized(cacheLock) {
            val root = runCatching { JSONObject(jsonIndexFile.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
            root.put(url, body)
            runCatching { writeAtomic(jsonIndexFile, root.toString()) }
        }
        return body
    }

    /** Reads cached named 3rd-party API responses as `connId -> (rawBody, updatedMs)`. */
    fun readAllCachedApis(): Map<String, Pair<String, Long>> =
        synchronized(cacheLock) {
            if (!apiIndexFile.isFile) return emptyMap()
            val obj = runCatching { JSONObject(apiIndexFile.readText(Charsets.UTF_8)) }.getOrNull() ?: return emptyMap()
            val out = LinkedHashMap<String, Pair<String, Long>>()
            val ks = obj.keys()
            while (ks.hasNext()) {
                val id = ks.next()
                val entry = obj.optJSONObject(id) ?: continue
                out[id] = entry.optString("body") to entry.optLong("ts", 0L)
            }
            out
        }

    /** Executes a named 3rd-party REST API call (GET/POST/PUT/PATCH/DELETE + custom headers + optional LAN opt-in + safe redirects). */
    fun fetchApiConnection(
        conn: ApiConnection,
        offlineOnly: Boolean,
        bodyOverride: String? = null,
        saveToCache: Boolean = true,
    ): ApiTestResult {
        if (offlineOnly) return ApiTestResult(false, 0, error = "Offline-only mode is ON")
        var currentUrl = conn.url.trim()
        var currentMethod = conn.method.uppercase(Locale.US).takeIf { it in setOf("GET", "POST", "PUT", "PATCH", "DELETE") } ?: "GET"
        var payload: String? = bodyOverride?.ifEmpty { null } ?: conn.body.ifEmpty { null }
        val originUrl = runCatching { URL(currentUrl) }.getOrNull()

        return runCatching {
            val deadlineNs = System.nanoTime() + NET_TOTAL_TIMEOUT_MS * 1_000_000L
            for (hop in 0..3) {
                if (!isAllowedApiUrl(currentUrl, conn.allowLocalLan)) {
                    return ApiTestResult(
                        false,
                        0,
                        error = if (conn.allowLocalLan) "HTTP is only allowed for private LAN / .local hosts (use HTTPS for public URLs)" else "Requires HTTPS public URL (or enable Local LAN)",
                    )
                }
                val url = URL(currentUrl)
                val addrs = InetAddress.getAllByName(url.host)
                if (addrs.isEmpty()) return ApiTestResult(false, 0, error = "Host could not be resolved")
                if (!conn.allowLocalLan && addrs.any { isDisallowedIp(it) }) {
                    return ApiTestResult(false, 0, error = "Blocked private IP (enable Local LAN if self-hosted)")
                }
                if (conn.allowLocalLan && addrs.any { isDisallowedLanIp(it) }) {
                    return ApiTestResult(false, 0, error = "Loopback/link-local addresses are blocked")
                }
                if (url.protocol.equals("http", true) && addrs.any { !isPrivateLanIp(it) }) {
                    return ApiTestResult(false, 0, error = "Cleartext HTTP is restricted to private LAN IPs (use HTTPS for public hosts)")
                }
                // Pin the connection to validated IPs to prevent DNS rebinding (TOCTOU).
                val pinnedIps = if (!conn.allowLocalLan) addrs.filter { !isDisallowedIp(it) } else addrs.filter { !isDisallowedLanIp(it) }
                val sameOrigin =
                    originUrl != null &&
                        url.protocol.equals(originUrl.protocol, true) &&
                        url.host.equals(originUrl.host, true) &&
                        (if (url.port == -1) url.defaultPort else url.port) == (if (originUrl.port == -1) originUrl.defaultPort else originUrl.port)

                // For plain HTTP LAN connections, connect directly to the pinned IP and preserve Host header.
                val connectUrl =
                    if (url.protocol.equals("http", true) && pinnedIps.isNotEmpty()) {
                        val ip = pinnedIps.first().hostAddress?.let { if (it.contains(':')) "[$it]" else it } ?: url.host
                        URL(url.protocol, ip, url.port, url.file)
                    } else {
                        url
                    }

                val http =
                    (connectUrl.openConnection() as HttpURLConnection).apply {
                        requestMethod = currentMethod
                        instanceFollowRedirects = false
                        connectTimeout = NET_TIMEOUT_MS
                        readTimeout = NET_TIMEOUT_MS
                        setRequestProperty("User-Agent", "Alloy/0.4 (Android; OpenSource)")
                        setRequestProperty("Accept", "application/json, text/plain, */*")
                        if (connectUrl !== url) {
                            val hostHdr = if (url.port != -1 && url.port != url.defaultPort) "${url.host}:${url.port}" else url.host
                            setRequestProperty("Host", hostHdr)
                        }
                        if (pinnedIps.isNotEmpty() && this is HttpsURLConnection) {
                            val base = sslSocketFactory
                            sslSocketFactory = PinnedSSLSocketFactory(base, pinnedIps, url.host, NET_TIMEOUT_MS)
                        }
                        // Only send secret auth headers to the original origin (preserve on same-origin trailing-slash redirects, never leak cross-origin).
                        if (hop == 0 || sameOrigin) {
                            for ((k, v) in conn.headers) {
                                if (k.isNotBlank()) setRequestProperty(k.trim(), v)
                            }
                        }
                        if (payload != null && currentMethod != "GET") {
                            doOutput = true
                            if (conn.headers.keys.none { it.equals("Content-Type", true) }) {
                                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                            }
                        }
                    }
                try {
                    if (payload != null && currentMethod != "GET") {
                        http.outputStream.use { it.write(payload!!.toByteArray(Charsets.UTF_8)) }
                    }
                    val code = http.responseCode
                    if (code in setOf(301, 302, 303, 307, 308) && hop < 3) {
                        val loc = http.getHeaderField("Location")?.trim().orEmpty()
                        if (loc.isNotEmpty()) {
                            val nextUrl = URL(url, loc)
                            // Refuse TLS downgrade redirects (https -> http) even for Local LAN connections.
                            if (url.protocol.equals("https", true) && nextUrl.protocol.equals("http", true)) {
                                return ApiTestResult(false, code, error = "Refused HTTPS-to-HTTP redirect")
                            }
                            val nextSameOrigin =
                                originUrl != null &&
                                    nextUrl.protocol.equals(originUrl.protocol, true) &&
                                    nextUrl.host.equals(originUrl.host, true) &&
                                    (if (nextUrl.port == -1) nextUrl.defaultPort else nextUrl.port) == (if (originUrl.port == -1) originUrl.defaultPort else originUrl.port)
                            currentUrl = nextUrl.toString()
                            if (code == 303 || (code in 301..302 && currentMethod == "POST") || !nextSameOrigin) {
                                currentMethod = "GET"
                                payload = null
                            }
                            continue
                        }
                    }
                    val stream = if (code in 200..299) http.inputStream else http.errorStream
                    var truncated = false
                    val raw =
                        stream?.use { input ->
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (true) {
                                if (System.nanoTime() > deadlineNs) {
                                    return ApiTestResult(false, 0, error = "Request timed out")
                                }
                                val n = input.read(buf)
                                if (n <= 0) break
                                total += n
                                if (total > NET_MAX_RESPONSE_BYTES) {
                                    truncated = true
                                    break
                                }
                                out.write(buf, 0, n)
                            }
                            out.toString(Charsets.UTF_8.name())
                        }.orEmpty()
                    if (truncated) {
                        return ApiTestResult(false, code, error = "Response exceeded ${NET_MAX_RESPONSE_BYTES / 1024} KB limit")
                    }
                    if (code in 200..299) {
                        val cacheable =
                            saveToCache &&
                                (currentMethod == "GET" || (code != 204 && raw.isNotEmpty()))
                        // 202 Accepted means "not ready yet" (GitHub stats answer `{}` while computing): keep the last good copy.
                        if (code != 202 && cacheable) synchronized(cacheLock) {
                            val root = runCatching { JSONObject(apiIndexFile.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
                            root.put(conn.id.lowercase(Locale.US), JSONObject().put("body", raw).put("ts", System.currentTimeMillis()))
                            runCatching { writeAtomic(apiIndexFile, root.toString()) }
                        }
                        return ApiTestResult(true, code, raw, extractJsonPaths(raw))
                    } else {
                        return ApiTestResult(false, code, raw.take(300), error = "HTTP $code")
                    }
                } finally {
                    http.disconnect()
                }
            }
            ApiTestResult(false, 0, error = "Too many redirects")
        }.getOrElse { e ->
            ApiTestResult(false, 0, error = e.message ?: "Request failed")
        }
    }

    private fun httpGetSafe(rawUrl: String): String? {
        if (!isSafeHttpsUrl(rawUrl)) return null
        return runCatching {
            val url = URL(rawUrl)
            // Resolve DNS once, block private/loopback/link-local addresses (SSRF guard),
            // and pin the connection to a validated IP to prevent DNS rebinding (TOCTOU).
            val addrs = InetAddress.getAllByName(url.host)
            if (addrs.isEmpty() || addrs.any { isDisallowedIp(it) }) return null
            val pinnedIps = addrs.filter { !isDisallowedIp(it) }

            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = NET_TIMEOUT_MS
                readTimeout = NET_TIMEOUT_MS
                setRequestProperty("User-Agent", "Alloy/0.1 (Android; OpenSource)")
                if (this is HttpsURLConnection) {
                    val base = sslSocketFactory
                    sslSocketFactory = PinnedSSLSocketFactory(base, pinnedIps, url.host, NET_TIMEOUT_MS)
                }
            }
            val deadlineNs = System.nanoTime() + NET_TOTAL_TIMEOUT_MS * 1_000_000L
            try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        if (System.nanoTime() > deadlineNs) return null
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > NET_MAX_RESPONSE_BYTES) return null
                        out.write(buf, 0, n)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}

/**
 * Hardened SSRF IP guard covering all non-public IPv4 and IPv6 ranges.
 * Internal so JVM unit tests can exercise it directly.
 */
internal fun isDisallowedIp(addr: InetAddress): Boolean {
    val bytes = addr.address
    if (bytes.size == 4) return isDisallowedIpv4(bytes)
    if (bytes.size == 16) return isDisallowedIpv6(bytes)
    return true
}

private fun isDisallowedIpv4(b: ByteArray): Boolean {
    val b0 = b[0].toInt() and 0xFF
    val b1 = b[1].toInt() and 0xFF
    val b2 = b[2].toInt() and 0xFF
    return when {
        b0 == 0 -> true // 0.0.0.0/8 "this" network
        b0 == 10 -> true // 10.0.0.0/8 private
        b0 == 100 && b1 >= 64 && b1 <= 127 -> true // 100.64.0.0/10 CGNAT
        b0 == 127 -> true // 127.0.0.0/8 loopback
        b0 == 169 && b1 == 254 -> true // 169.254.0.0/16 link-local
        b0 == 172 && b1 >= 16 && b1 <= 31 -> true // 172.16.0.0/12 private
        b0 == 192 && b1 == 0 && b2 == 0 -> true // 192.0.0.0/24 IETF protocol assignments
        b0 == 192 && b1 == 168 -> true // 192.168.0.0/16 private
        b0 == 198 && (b1 == 18 || b1 == 19) -> true // 198.18.0.0/15 benchmark
        b0 >= 224 && b0 <= 239 -> true // 224.0.0.0/4 multicast
        b0 >= 240 -> true // 240.0.0.0/4 reserved
        else -> false
    }
}

private fun isDisallowedIpv6(b: ByteArray): Boolean {
    // :: (unspecified) — all zeros
    if (b.all { it == 0.toByte() }) return true
    // ::1 (loopback) — all zeros except last byte
    if (b.copyOfRange(0, 15).all { it == 0.toByte() } && b[15] == 1.toByte()) return true
    val b0 = b[0].toInt() and 0xFF
    val b1 = b[1].toInt() and 0xFF
    val b2 = b[2].toInt() and 0xFF
    val b3 = b[3].toInt() and 0xFF
    // ff00::/8 multicast
    if (b0 == 0xFF) return true
    // fe80::/10 link-local
    if (b0 == 0xFE && (b1 and 0xC0) == 0x80) return true
    // fc00::/7 ULA
    if ((b0 and 0xFE) == 0xFC) return true
    // fec0::/10 deprecated site-local
    if (b0 == 0xFE && (b1 and 0xC0) == 0xC0) return true
    // ::ffff:0:0/96 IPv4-mapped — check embedded IPv4 address
    if (b.copyOfRange(0, 10).all { it == 0.toByte() } && b[10] == 0xFF.toByte() && b[11] == 0xFF.toByte()) {
        return isDisallowedIpv4(b.copyOfRange(12, 16))
    }
    // ::/96 deprecated IPv4-compatible IPv6 — check embedded IPv4 address
    if (b.copyOfRange(0, 12).all { it == 0.toByte() }) {
        return isDisallowedIpv4(b.copyOfRange(12, 16))
    }
    // 64:ff9b::/96 NAT64 well-known prefix — check embedded IPv4 address
    if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && b.copyOfRange(4, 12).all { it == 0.toByte() }) {
        return isDisallowedIpv4(b.copyOfRange(12, 16))
    }
    // 64:ff9b:1::/48 NAT64 local-use prefix (RFC 8215)
    if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && b[4] == 0.toByte() && b[5] == 1.toByte()) {
        return true
    }
    // 2002::/16 6to4 — check embedded IPv4 address in bytes 2..5
    if (b0 == 0x20 && b1 == 0x02) {
        return isDisallowedIpv4(b.copyOfRange(2, 6))
    }
    // 2001:0000::/32 Teredo tunneling
    if (b0 == 0x20 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) {
        return true
    }
    return false
}

/**
 * Guard for user-opted-in Local LAN connections: allows RFC1918/ULA private hosts while still
 * blocking loopback, link-local (cloud metadata `169.254.169.254`), unspecified, multicast,
 * and embedded IPv4-mapped/compatible/NAT64/6to4 equivalents.
 */
internal fun isDisallowedLanIp(addr: InetAddress): Boolean {
    if (addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress || addr.isMulticastAddress) {
        return true
    }
    val b = addr.address
    if (b.size == 4) {
        return isDisallowedLanIpv4(b)
    }
    if (b.size == 16) {
        val b0 = b[0].toInt() and 0xFF
        val b1 = b[1].toInt() and 0xFF
        val b2 = b[2].toInt() and 0xFF
        val b3 = b[3].toInt() and 0xFF
        // ::ffff:0:0/96 IPv4-mapped or ::/96 IPv4-compatible
        if (b.copyOfRange(0, 10).all { it == 0.toByte() } && b[10] == 0xFF.toByte() && b[11] == 0xFF.toByte()) {
            return isDisallowedLanIpv4(b.copyOfRange(12, 16))
        }
        if (b.copyOfRange(0, 12).all { it == 0.toByte() }) {
            return isDisallowedLanIpv4(b.copyOfRange(12, 16))
        }
        // 64:ff9b::/96 NAT64 well-known prefix
        if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && b.copyOfRange(4, 12).all { it == 0.toByte() }) {
            return isDisallowedLanIpv4(b.copyOfRange(12, 16))
        }
        // 64:ff9b:1::/48 NAT64 local-use prefix (RFC 8215)
        if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && b[4] == 0.toByte() && b[5] == 1.toByte()) {
            return true
        }
        // 2002::/16 6to4
        if (b0 == 0x20 && b1 == 0x02) {
            return isDisallowedLanIpv4(b.copyOfRange(2, 6))
        }
        // 2001:0000::/32 Teredo
        if (b0 == 0x20 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) return true
    }
    return false
}

private fun isDisallowedLanIpv4(b: ByteArray): Boolean {
    val b0 = b[0].toInt() and 0xFF
    val b1 = b[1].toInt() and 0xFF
    return b0 == 0 || b0 == 127 || (b0 == 169 && b1 == 254) || b0 >= 224
}

/** True only for RFC1918, CGNAT/Tailscale (100.64.0.0/10), or IPv6 ULA (fc00::/7) private LAN addresses. */
internal fun isPrivateLanIp(addr: InetAddress): Boolean {
    if (isDisallowedLanIp(addr)) return false
    val b = addr.address
    if (b.size == 4) {
        val b0 = b[0].toInt() and 0xFF
        val b1 = b[1].toInt() and 0xFF
        return b0 == 10 || (b0 == 172 && b1 in 16..31) || (b0 == 192 && b1 == 168) || (b0 == 100 && b1 in 64..127)
    }
    if (b.size == 16) {
        val b0 = b[0].toInt() and 0xFF
        if ((b0 and 0xFE) == 0xFC) return true // fc00::/7 ULA
        // IPv4-mapped ::ffff:x.x.x.x
        if (b.copyOfRange(0, 10).all { it == 0.toByte() } && b[10] == 0xFF.toByte() && b[11] == 0xFF.toByte()) {
            val v4 = b.copyOfRange(12, 16)
            val a0 = v4[0].toInt() and 0xFF
            val a1 = v4[1].toInt() and 0xFF
            return a0 == 10 || (a0 == 172 && a1 in 16..31) || (a0 == 192 && a1 == 168) || (a0 == 100 && a1 in 64..127)
        }
    }
    return false
}

/**
 * An [SSLSocketFactory] that pins the TCP connection to pre-validated IP addresses, eliminating
 * DNS rebinding (TOCTOU) attacks. The TCP socket connects directly to one of [pinnedIps] (trying
 * each in order until one succeeds), while the SSL layer is created via
 * [baseFactory.createSocket(socket, originalHost, port, true)] so SNI and TLS hostname
 * verification still use [originalHost].
 */
internal class PinnedSSLSocketFactory(
    private val baseFactory: SSLSocketFactory,
    private val pinnedIps: List<InetAddress>,
    private val originalHost: String,
    private val connectTimeoutMs: Int,
) : SSLSocketFactory() {
    override fun getDefaultCipherSuites(): Array<String> = baseFactory.defaultCipherSuites
    override fun getSupportedCipherSuites(): Array<String> = baseFactory.supportedCipherSuites

    override fun createSocket(): Socket =
        throw UnsupportedOperationException("Unconnected sockets are not supported by PinnedSSLSocketFactory")

    override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket {
        // Capture the read timeout from the abandoned socket so it is preserved on the new one.
        val readTimeout = s?.soTimeout ?: 0
        // Close the abandoned socket so its file descriptor is not leaked.
        runCatching { s?.close() }
        val raw = connectPinned(readTimeout, port)
        return try {
            baseFactory.createSocket(raw, originalHost, port, autoClose)
        } catch (t: Throwable) {
            runCatching { raw.close() }
            throw t
        }
    }

    override fun createSocket(host: String?, port: Int): Socket =
        createSocket(null, host, port, true)

    override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
        createSocket(null, host, port, true)

    override fun createSocket(host: InetAddress?, port: Int): Socket =
        createSocket(null, host?.hostAddress, port, true)

    override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
        createSocket(null, address?.hostAddress, port, true)

    /**
     * Tries connecting to each pinned IP in order, creating a fresh Socket per attempt.
     * Returns the first connected socket, or throws the last IOException if all fail.
     */
    private fun connectPinned(readTimeout: Int, port: Int = 443): Socket {
        var lastError: java.io.IOException? = null
        for (ip in pinnedIps) {
            val raw = Socket()
            try {
                raw.soTimeout = readTimeout
                raw.connect(InetSocketAddress(ip, port), connectTimeoutMs)
                return raw
            } catch (e: java.io.IOException) {
                lastError = e
                runCatching { raw.close() }
            }
        }
        throw lastError ?: java.io.IOException("No pinned IPs available")
    }
}

/** Pure JVM parser for Open-Meteo `/v1/air-quality` responses. */
fun parseOpenMeteoAqi(rawJson: String, nowMs: Long): AirQualitySnapshot? {
    val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
    val cur = root.optJSONObject("current") ?: return null
    val hasUs = cur.has("us_aqi") && !cur.isNull("us_aqi")
    val hasEu = cur.has("european_aqi") && !cur.isNull("european_aqi")
    if (!hasUs && !hasEu) return null
    val us = cur.optInt("us_aqi", 0)
    val eu = cur.optInt("european_aqi", 0)
    val pm25 = cur.optFiniteFloat("pm2_5", 0f)
    val pm10 = cur.optFiniteFloat("pm10", 0f)
    val o3 = cur.optFiniteFloat("ozone", 0f)
    val label =
        when {
            us <= 50 -> "Good"
            us <= 100 -> "Moderate"
            us <= 150 -> "Sensitive"
            us <= 200 -> "Unhealthy"
            us <= 300 -> "Very Unhealthy"
            else -> "Hazardous"
        }
    return AirQualitySnapshot(us, eu, pm25, pm10, o3, label, nowMs)
}

/** Pure JVM parser for Open-Meteo `/v1/forecast` responses. */
fun parseOpenMeteoResponse(rawJson: String, city: String, nowMs: Long): WeatherSnapshot? {
    val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
    val cur = root.optJSONObject("current") ?: return null
    val tempC = cur.optFiniteFloat("temperature_2m", 20f)
    val feelsC = cur.optFiniteFloat("apparent_temperature", tempC)
    val hum = cur.optInt("relative_humidity_2m", 50)
    val wind = cur.optFiniteFloat("wind_speed_10m", 0f)
    val windDir = if (cur.has("wind_direction_10m") && !cur.isNull("wind_direction_10m")) cur.optInt("wind_direction_10m", -1) else -1
    val pressure = cur.optFiniteFloat("surface_pressure", Float.NaN)
    val precip = if (cur.has("precipitation") && !cur.isNull("precipitation")) cur.optFiniteFloat("precipitation", 0f).coerceAtLeast(0f) else 0f
    val isDay = cur.optInt("is_day", 1) == 1
    val code = cur.optInt("weather_code", 0)
    val (cond, icon) = wmoWeatherInfo(code, isDay)

    val dailyList = ArrayList<ForecastDay>()
    val daily = root.optJSONObject("daily")
    var todayRain = 0
    var todayUv = 0f
    var sunrise = ""
    var sunset = ""
    if (daily != null) {
        val dates = daily.optJSONArray("time")
        val codes = daily.optJSONArray("weather_code")
        val maxes = daily.optJSONArray("temperature_2m_max")
        val mins = daily.optJSONArray("temperature_2m_min")
        val rains = daily.optJSONArray("precipitation_probability_max")
        val uvs = daily.optJSONArray("uv_index_max")
        val rises = daily.optJSONArray("sunrise")
        val sets = daily.optJSONArray("sunset")
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val n = dates?.length() ?: 0
        for (i in 0 until minOf(n, 7)) {
            val dStr = dates!!.optString(i)
            val dayName = runCatching { dayFmt.format(inFmt.parse(dStr)!!) }.getOrElse { dStr.takeLast(2) }
            val dc = codes?.optInt(i, 0) ?: 0
            val (dCond, dIcon) = wmoWeatherInfo(dc, true)
            val rain = rains?.optInt(i, 0) ?: 0
            val sr = rises?.optString(i).orEmpty().substringAfter('T').take(5)
            val ss = sets?.optString(i).orEmpty().substringAfter('T').take(5)
            if (i == 0) {
                todayRain = rain
                todayUv = uvs?.optFiniteFloat(0, 0f) ?: 0f
                sunrise = sr
                sunset = ss
            }
            dailyList +=
                ForecastDay(
                    dayName = dayName,
                    minC = mins?.optFiniteFloat(i, 15f) ?: 15f,
                    maxC = maxes?.optFiniteFloat(i, 25f) ?: 25f,
                    weatherCode = dc,
                    condition = dCond,
                    icon = dIcon,
                    rainPct = rain,
                    sunrise = sr,
                    sunset = ss,
                )
        }
    }

    val hourlyList = ArrayList<ForecastHour>()
    val hourly = root.optJSONObject("hourly")
    if (hourly != null) {
        val times = hourly.optJSONArray("time")
        val temps = hourly.optJSONArray("temperature_2m")
        val rains = hourly.optJSONArray("precipitation_probability")
        val codes = hourly.optJSONArray("weather_code")
        val n = times?.length() ?: 0
        // Slice starting from the current local hour reported by Open-Meteo (`current.time`),
        // rather than always starting from midnight (00:00).
        val curHourPrefix = cur.optString("time", "").take(13) // e.g. "2026-12-10T09"
        var startIdx = 0
        if (curHourPrefix.length == 13 && times != null) {
            for (idx in 0 until n) {
                val ts = times.optString(idx)
                if (ts.length >= 13 && ts.substring(0, 13) >= curHourPrefix) {
                    startIdx = idx
                    break
                }
            }
        }
        val endIdx = minOf(n, startIdx + 24)
        for (i in startIdx until endIdx) {
            val hr = times!!.optString(i).substringAfter('T').take(5)
            val hInt = hr.substringBefore(':').toIntOrNull() ?: 12
            val hc = codes?.optInt(i, 0) ?: 0
            val (_, hIcon) = wmoWeatherInfo(hc, hInt in 6..18)
            hourlyList +=
                ForecastHour(
                    hourLabel = hr,
                    tempC = temps?.optFiniteFloat(i, tempC) ?: tempC,
                    rainPct = rains?.optInt(i, 0) ?: 0,
                    weatherCode = hc,
                    icon = hIcon,
                )
        }
    }

    return WeatherSnapshot(
        city = city,
        tempC = tempC,
        feelsLikeC = feelsC,
        weatherCode = code,
        condition = cond,
        icon = icon,
        humidityPct = hum,
        windKmh = wind,
        uvIndex = todayUv,
        rainPct = todayRain,
        isDay = isDay,
        sunrise = sunrise,
        sunset = sunset,
        pressureHpa = pressure,
        windDirDeg = windDir,
        precipMm = precip,
        updatedMs = nowMs,
        daily = dailyList,
        hourly = hourlyList,
    )
}

/** Pure JVM RSS 2.0 & Atom feed parser using `XmlPullParser`. */
fun parseRssOrAtomXml(xml: String, maxItems: Int = 12): List<RssEntry> {
    val out = ArrayList<RssEntry>()
    runCatching {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val p = factory.newPullParser()
        p.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
        var inEntry = false
        var tag = ""
        var title = ""
        var desc = ""
        var date = ""
        var link = ""
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT && out.size < maxItems) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val name = p.name.lowercase(Locale.US)
                    if (name == "item" || name == "entry") {
                        inEntry = true
                        title = ""
                        desc = ""
                        date = ""
                        link = ""
                    } else if (inEntry) {
                        tag = name
                        if (name == "link") {
                            val href = p.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) link = href.trim()
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val txt = p.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            when (tag) {
                                "title" -> if (title.isEmpty()) title = txt.replace(Regex("<[^>]+>"), "").take(120)
                                "description", "summary" -> if (desc.isEmpty()) desc = txt.replace(Regex("<[^>]+>"), "").take(180)
                                "pubdate", "updated", "published" -> if (date.isEmpty()) date = txt.take(24)
                                "link" -> if (link.isEmpty()) link = txt.take(256)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = p.name.lowercase(Locale.US)
                    if (name == "item" || name == "entry") {
                        if (title.isNotEmpty()) out += RssEntry(title, desc, date, link)
                        inEntry = false
                    }
                    tag = ""
                }
            }
            ev = p.next()
        }
    }
    return out
}

private fun serializeWeather(w: WeatherSnapshot): JSONObject =
    JSONObject()
        .put("city", w.city)
        .put("tempC", w.tempC.toDouble())
        .put("feelsC", w.feelsLikeC.toDouble())
        .put("code", w.weatherCode)
        .put("cond", w.condition)
        .put("icon", w.icon)
        .put("hum", w.humidityPct)
        .put("wind", w.windKmh.toDouble())
        .put("uv", w.uvIndex.toDouble())
        .put("rain", w.rainPct)
        .put("isDay", w.isDay)
        .put("sunrise", w.sunrise)
        .put("sunset", w.sunset)
        .apply {
            if (w.pressureHpa.isFinite()) put("pressure", w.pressureHpa.toDouble())
            if (w.windDirDeg in 0..360) put("windDir", w.windDirDeg)
            if (w.precipMm > 0f) put("precip", w.precipMm.toDouble())
        }
        .put("updatedMs", w.updatedMs)
        .put(
            "daily",
            JSONArray().apply {
                for (d in w.daily) {
                    put(
                        JSONObject()
                            .put("day", d.dayName)
                            .put("min", d.minC.toDouble())
                            .put("max", d.maxC.toDouble())
                            .put("code", d.weatherCode)
                            .put("cond", d.condition)
                            .put("icon", d.icon)
                            .put("rain", d.rainPct),
                    )
                }
            },
        )
        .put(
            "hourly",
            JSONArray().apply {
                for (h in w.hourly) {
                    put(
                        JSONObject()
                            .put("hour", h.hourLabel)
                            .put("temp", h.tempC.toDouble())
                            .put("rain", h.rainPct)
                            .put("code", h.weatherCode)
                            .put("icon", h.icon),
                    )
                }
            },
        )

private fun parseCachedWeather(o: JSONObject): WeatherSnapshot {
    val daily = ArrayList<ForecastDay>()
    o.optJSONArray("daily")?.let { arr ->
        for (i in 0 until arr.length()) {
            val d = arr.optJSONObject(i) ?: continue
            daily +=
                ForecastDay(
                    dayName = d.optString("day"),
                    minC = d.optFiniteFloat("min", 15f),
                    maxC = d.optFiniteFloat("max", 25f),
                    weatherCode = d.optInt("code", 0),
                    condition = d.optString("cond"),
                    icon = d.optString("icon", "sun"),
                    rainPct = d.optInt("rain", 0),
                )
        }
    }
    val hourly = ArrayList<ForecastHour>()
    o.optJSONArray("hourly")?.let { arr ->
        for (i in 0 until arr.length()) {
            val h = arr.optJSONObject(i) ?: continue
            hourly +=
                ForecastHour(
                    hourLabel = h.optString("hour"),
                    tempC = h.optFiniteFloat("temp", 20f),
                    rainPct = h.optInt("rain", 0),
                    weatherCode = h.optInt("code", 0),
                    icon = h.optString("icon", "sun"),
                )
        }
    }
    return WeatherSnapshot(
        city = o.optString("city"),
        tempC = o.optFiniteFloat("tempC", 20f),
        feelsLikeC = o.optFiniteFloat("feelsC", 20f),
        weatherCode = o.optInt("code", 0),
        condition = o.optString("cond", "Clear"),
        icon = o.optString("icon", "sun"),
        humidityPct = o.optInt("hum", 50),
        windKmh = o.optFiniteFloat("wind", 0f),
        uvIndex = o.optFiniteFloat("uv", 0f),
        rainPct = o.optInt("rain", 0),
        isDay = o.optBoolean("isDay", true),
        sunrise = o.optString("sunrise"),
        sunset = o.optString("sunset"),
        pressureHpa = o.optFiniteFloat("pressure", Float.NaN),
        windDirDeg = o.optInt("windDir", -1),
        precipMm = o.optFiniteFloat("precip", 0f).coerceAtLeast(0f),
        updatedMs = o.optLong("updatedMs", 0L),
        daily = daily,
        hourly = hourly,
    )
}
