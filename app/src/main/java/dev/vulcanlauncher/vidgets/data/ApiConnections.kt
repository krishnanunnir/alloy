package dev.vulcanlauncher.vidgets.data

import java.net.URI
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * User-configured named 3rd-party REST API connection stored strictly locally on-device.
 * Auth headers & tokens NEVER travel inside exported `.vwgt`, `.json`, or `#w=` widget files.
 */
data class ApiConnection(
    val id: String,
    val name: String,
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val body: String = "",
    val allowLocalLan: Boolean = false,
)

data class ApiTestResult(
    val ok: Boolean,
    val statusCode: Int,
    val rawBody: String = "",
    val samplePaths: List<Pair<String, String>> = emptyList(),
    val error: String? = null,
)

val BUILTIN_API_TEMPLATES: List<ApiConnection> =
    listOf(
        ApiConnection(
            id = "crypto",
            name = "CoinGecko BTC & ETH",
            url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true",
        ),
        ApiConnection(
            id = "github",
            name = "GitHub Repo Stats",
            url = "https://api.github.com/repos/krishnanunnir/vulcan-launcher",
            headers = mapOf("Accept" to "application/vnd.github+json"),
        ),
        ApiConnection(
            id = "todoist",
            name = "Todoist Active Tasks",
            url = "https://api.todoist.com/rest/v2/tasks",
            headers = mapOf("Authorization" to "Bearer YOUR_TOKEN"),
        ),
        ApiConnection(
            id = "homeassistant",
            name = "Home Assistant Sensor (LAN)",
            url = "http://192.168.1.50:8123/api/states/sensor.living_room_temperature",
            headers = mapOf("Authorization" to "Bearer YOUR_LONG_LIVED_TOKEN"),
            allowLocalLan = true,
        ),
        ApiConnection(
            id = "webhook",
            name = "Webhook / n8n Trigger (POST)",
            url = "https://example.com/webhook/trigger",
            method = "POST",
            headers = mapOf("Content-Type" to "application/json"),
            body = """{"source":"vidgets"}""",
        ),
    )

/**
 * Pure-JVM URL guard for named API connections:
 * - Standard connections must satisfy [isSafeHttpsUrl] (HTTPS + non-local).
 * - Connections where the user explicitly enabled [allowLocalLan] may also use `http://`
 *   and RFC1918 LAN / `.local` hosts (e.g., Home Assistant on `192.168.x.x:8123`),
 *   while still rejecting loopback (`127.0.0.1`) and link-local cloud metadata (`169.254.x.x`).
 */
fun isAllowedApiUrl(raw: String?, allowLocalLan: Boolean): Boolean {
    if (!allowLocalLan) return isSafeHttpsUrl(raw)
    val s = raw?.trim() ?: return false
    val uri = runCatching { URI(s) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
    if (scheme != "https" && scheme != "http") return false
    if (uri.userInfo != null) return false
    val host = uri.host?.lowercase(Locale.US) ?: return false
    if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0" || host.startsWith("169.254.")) {
        return false
    }
    return true
}

/**
 * Pure-JVM flattener that walks any JSON object or array and returns clickable `(path, previewValue)`
 * suggestions for the in-app API Tester so users never have to guess `$api("id", "path")$` paths.
 */
fun extractJsonPaths(rawJson: String, maxPaths: Int = 24): List<Pair<String, String>> {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) return emptyList()
    val root: Any =
        runCatching {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        }.getOrNull() ?: return emptyList()

    val out = ArrayList<Pair<String, String>>(maxPaths)
    fun walk(node: Any?, prefix: String, depth: Int) {
        if (out.size >= maxPaths || depth > 5 || node == null || node == JSONObject.NULL) return
        when (node) {
            is JSONObject -> {
                val ks = node.keys()
                while (ks.hasNext() && out.size < maxPaths) {
                    val k = ks.next()
                    val next = if (prefix.isEmpty()) k else "$prefix.$k"
                    walk(node.opt(k), next, depth + 1)
                }
            }
            is JSONArray -> {
                if (prefix.isNotEmpty() && out.size < maxPaths) {
                    out += "$prefix (count)" to "${node.length()} items"
                }
                val limit = minOf(node.length(), 3)
                for (i in 0 until limit) {
                    if (out.size >= maxPaths) break
                    val next = if (prefix.isEmpty()) "$i" else "$prefix.$i"
                    walk(node.opt(i), next, depth + 1)
                }
            }
            else -> {
                if (prefix.isNotEmpty()) {
                    out += prefix to node.toString().take(48)
                }
            }
        }
    }
    walk(root, "", 0)
    return out
}

fun encodeApiConnections(list: List<ApiConnection>): String {
    val arr = JSONArray()
    for (c in list) {
        val hObj = JSONObject()
        c.headers.forEach { (k, v) -> if (k.isNotBlank()) hObj.put(k.trim(), v) }
        arr.put(
            JSONObject()
                .put("id", c.id)
                .put("name", c.name)
                .put("url", c.url)
                .put("method", c.method)
                .put("headers", hObj)
                .put("body", c.body)
                .put("lan", c.allowLocalLan),
        )
    }
    return arr.toString()
}

fun decodeApiConnections(raw: String): List<ApiConnection> {
    val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
    val out = ArrayList<ApiConnection>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id").trim().lowercase(Locale.US)
        if (id.isEmpty()) continue
        val hdrs = LinkedHashMap<String, String>()
        o.optJSONObject("headers")?.let { ho ->
            val ks = ho.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                hdrs[k] = ho.optString(k)
            }
        }
        out +=
            ApiConnection(
                id = id,
                name = o.optString("name", id),
                url = o.optString("url", ""),
                method = o.optString("method", "GET").uppercase(Locale.US),
                headers = hdrs,
                body = o.optString("body", ""),
                allowLocalLan = o.optBoolean("lan", false),
            )
    }
    return out
}
