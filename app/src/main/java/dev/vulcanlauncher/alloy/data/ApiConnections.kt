package dev.vulcanlauncher.alloy.data

import dev.vulcanlauncher.alloy.model.isSafeHttpsUrl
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
            id = "hn",
            name = "Hacker News Top Story",
            url = "https://hacker-news.firebaseio.com/v0/item/8863.json",
        ),
        ApiConnection(
            id = "todoist",
            name = "Todoist Active Tasks",
            url = "https://api.todoist.com/api/v1/tasks",
            headers = mapOf("Authorization" to "Bearer YOUR_TOKEN"),
        ),
        ApiConnection(
            id = "home_assistant",
            name = "Home Assistant Sensor (LAN)",
            url = "http://homeassistant.local:8123/api/states/sensor.living_room_temperature",
            headers = mapOf("Authorization" to "Bearer YOUR_LONG_LIVED_TOKEN"),
            allowLocalLan = true,
        ),
        ApiConnection(
            id = "webhook",
            name = "Webhook / n8n Trigger (POST)",
            url = "https://example.com/webhook/trigger",
            method = "POST",
            headers = mapOf("Content-Type" to "application/json"),
            body = """{"source":"alloy"}""",
        ),
    )

/**
 * Pure-JVM URL guard for named API connections:
 * - Standard connections must satisfy [isSafeHttpsUrl] (HTTPS + non-local).
 * - Connections where the user explicitly enabled [allowLocalLan] may also use `http://`
 *   and RFC1918 LAN / `.local` hosts (e.g., Home Assistant on `192.168.x.x:8123`),
 *   while still rejecting loopback (`127.0.0.1`) and link-local cloud metadata (`169.254.x.x`).
 */
private val apiDecimalIpLiteral = Regex("""^\d{1,10}$""")
private val apiHexIpLiteral = Regex("""^0[xX][0-9a-fA-F]{1,8}$""")
private val apiOctalIpLiteral = Regex("""^0[0-7]{1,11}(\.[0-7]{1,3}){0,3}$""")
private val apiNumericOrHexLabel = Regex("""^(?:0[xX][0-9a-fA-F]+|\d+)$""")

private fun isPrivateLanHostnameOrIp(host: String): Boolean {
    if (!host.contains('.') && !host.contains(':')) return true // single-label LAN host e.g. homeassistant, nas
    if (host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home") || host.endsWith(".home.arpa") || host.endsWith(".internal") || host.endsWith(".localdomain")) {
        return true
    }
    if (host.contains(':')) {
        val addr = runCatching { java.net.InetAddress.getByName(host) }.getOrNull() ?: return false
        return isPrivateLanIp(addr)
    }
    val parts = host.split('.')
    if (parts.size == 4 && parts.all { it.isNotEmpty() && it.all(Char::isDigit) }) {
        val b0 = parts[0].toIntOrNull() ?: return false
        val b1 = parts[1].toIntOrNull() ?: return false
        return b0 == 10 ||
            (b0 == 172 && b1 in 16..31) ||
            (b0 == 192 && b1 == 168) ||
            (b0 == 100 && b1 in 64..127) // CGNAT / Tailscale
    }
    return false
}

fun isAllowedApiUrl(raw: String?, allowLocalLan: Boolean): Boolean {
    if (!allowLocalLan) return isSafeHttpsUrl(raw)
    val s = raw?.trim() ?: return false
    val uri = runCatching { URI(s) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
    if (scheme != "https" && scheme != "http") return false
    if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true || uri.rawAuthority?.contains('\\') == true) return false
    val host = uri.host?.lowercase(Locale.US)?.removeSurrounding("[", "]")?.trimEnd('.') ?: return false
    if (host.isEmpty() || host.contains('%') || host == "localhost" || host.endsWith(".localhost")) return false
    // Reject non-dotted decimal/hex/octal IPv4 literals (e.g. 2130706433, 0x7f000001, 0177.0.0.1).
    if (apiDecimalIpLiteral.matches(host) || apiHexIpLiteral.matches(host) || apiOctalIpLiteral.matches(host)) {
        return false
    }
    // Reject multi-label numeric/hex/shorthand IPv4 literals unless canonical non-loopback/non-link-local dotted quads.
    if (host.contains('.')) {
        val parts = host.split('.')
        if (parts.all { apiNumericOrHexLabel.matches(it) }) {
            if (parts.size != 4) return false
            for (part in parts) {
                if (part.startsWith("0x", ignoreCase = true)) return false
                if (part.length > 1 && part.startsWith("0")) return false
                val octet = part.toIntOrNull() ?: return false
                if (octet !in 0..255) return false
            }
            val b0 = parts[0].toInt()
            val b1 = parts[1].toInt()
            if (b0 == 0 || b0 == 127 || (b0 == 169 && b1 == 254) || b0 >= 224) return false
        }
    }
    // Check IPv6 literals without performing DNS resolution.
    if (host.contains(':')) {
        val addr = runCatching { java.net.InetAddress.getByName(host) }.getOrNull() ?: return false
        if (isDisallowedLanIp(addr)) return false
    }
    // Cleartext HTTP is strictly limited to private LAN / .local hosts; public hosts always require HTTPS.
    if (scheme == "http" && !isPrivateLanHostnameOrIp(host)) return false
    return true
}

/**
 * Pure-JVM flattener that walks any JSON object or array and returns clickable `(path, previewValue)`
 * suggestions for the in-app API Tester so users never have to guess `$api("id", "path")$` paths.
 */
fun extractJsonPaths(rawJson: String, maxPaths: Int = 200): List<Pair<String, String>> {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) return emptyList()
    val root: Any =
        runCatching {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        }.getOrNull() ?: return emptyList()

    val primary = ArrayList<Pair<String, String>>(maxPaths)
    val urlsAndDeep = ArrayList<Pair<String, String>>(maxPaths)
    fun record(path: String, value: String, depth: Int) {
        if (primary.size + urlsAndDeep.size >= maxPaths) return
        val isUrl = value.startsWith("http://") || value.startsWith("https://")
        if (depth <= 2 && !isUrl) primary += path to value else urlsAndDeep += path to value
    }
    fun walk(node: Any?, prefix: String, depth: Int) {
        if (primary.size + urlsAndDeep.size >= maxPaths || depth > 5 || node == null || node == JSONObject.NULL) return
        when (node) {
            is JSONObject -> {
                val primitives = ArrayList<Pair<String, Any>>()
                val nested = ArrayList<Pair<String, Any>>()
                val ks = node.keys()
                while (ks.hasNext()) {
                    val k = ks.next()
                    val v = node.opt(k) ?: continue
                    if (v == JSONObject.NULL) continue
                    if (v is JSONObject || v is JSONArray) nested += k to v else primitives += k to v
                }
                for ((k, v) in primitives) {
                    if (primary.size + urlsAndDeep.size >= maxPaths) break
                    val next = if (prefix.isEmpty()) k else "$prefix.$k"
                    record(next, v.toString().take(64), depth + 1)
                }
                for ((k, v) in nested) {
                    if (primary.size + urlsAndDeep.size >= maxPaths) break
                    val next = if (prefix.isEmpty()) k else "$prefix.$k"
                    walk(v, next, depth + 1)
                }
            }
            is JSONArray -> {
                if (prefix.isNotEmpty()) {
                    record("$prefix (count)", "${node.length()} items", depth + 1)
                }
                val limit = minOf(node.length(), 3)
                for (i in 0 until limit) {
                    if (primary.size + urlsAndDeep.size >= maxPaths) break
                    val next = if (prefix.isEmpty()) "$i" else "$prefix.$i"
                    walk(node.opt(i), next, depth + 1)
                }
            }
            else -> {
                if (prefix.isNotEmpty()) record(prefix, node.toString().take(64), depth)
            }
        }
    }
    walk(root, "", 0)
    return (primary + urlsAndDeep).take(maxPaths)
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
