package dev.vulcanlauncher.alloy.model

import java.net.URI
import java.util.Locale

private val privateIpv4 = Regex("""(0|10|127)\.[\d.]+|169\.254\.[\d.]+|172\.(1[6-9]|2\d|3[01])\.[\d.]+|192\.168\.[\d.]+""")

/**
 * Pure JVM SSRF URL syntax guard: HTTPS, a host, no credentials, not localhost/.local/.internal or a literal private
 * IP. Mirrored by isSafeHttpsUrl in src/engine/theme.ts. Fetchers also block hosts that resolve to private addresses.
 */
fun isSafeHttpsUrl(raw: String?): Boolean {
    val s = raw?.trim() ?: return false
    val uri = runCatching { URI(s) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) return false
    val host = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: return false
    if (host.isEmpty() || host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) return false
    // Any IPv6 literal: private ones are many and a public one is never needed here.
    return !host.startsWith("[") && !privateIpv4.matches(host)
}
