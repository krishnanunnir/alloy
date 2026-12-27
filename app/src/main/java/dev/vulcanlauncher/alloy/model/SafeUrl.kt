package dev.vulcanlauncher.alloy.model

import java.net.URI
import java.util.Locale

private val privateIpv4 = Regex("""(0|10|127)\.[\d.]+|169\.254\.[\d.]+|172\.(1[6-9]|2\d|3[01])\.[\d.]+|192\.168\.[\d.]+""")

// Additional blocked IPv4 ranges: CGNAT, 0.0.0.0/8, 192.0.0.0/24, 198.18.0.0/15, multicast, reserved.
private val blockedIpv4 = Regex(
    """100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.[\d.]+""" + // 100.64.0.0/10 (CGNAT)
        """|192\.0\.0\.[\d.]+""" + // 192.0.0.0/24
        """|198\.1[89]\.[\d.]+""" + // 198.18.0.0/15 (RFC 2544)
        """|2(2[4-9]|[3-9]\d)\.[\d.]+""" + // 224.0.0.0/4 (multicast)
        """|2(4[0-9]|5[0-5])\.[\d.]+""", // 240.0.0.0/4 (reserved)
)

// Non-dotted or mixed-radix IPv4 literals: decimal (2130706433), hex (0x7f000001 / 0x7f.0.0.1), octal (0177.0.0.1).
private val decimalIpLiteral = Regex("""^\d{1,10}$""")
private val hexIpLiteral = Regex("""^0[xX][0-9a-fA-F]{1,8}$""")
private val octalIpLiteral = Regex("""^0[0-7]{1,11}(\.[0-7]{1,3}){0,3}$""")
private val numericOrHexLabel = Regex("""^(?:0[xX][0-9a-fA-F]+|\d+)$""")

/**
 * Pure JVM SSRF URL syntax guard: HTTPS, a host, no credentials, not localhost/.local/.internal or a literal private
 * IP. Mirrored by isSafeHttpsUrl in src/engine/theme.ts. Fetchers also block hosts that resolve to private addresses.
 */
fun isSafeHttpsUrl(raw: String?): Boolean {
    val s = raw?.trim() ?: return false
    val uri = runCatching { URI(s) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true || uri.rawAuthority?.contains('\\') == true) return false
    val host = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: return false
    if (host.isEmpty() || host.contains('%') || host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) return false
    // Any IPv6 literal: private ones are many and a public one is never needed here.
    // This also blocks IPv6 ULA (fc00::/7) and IPv4-mapped IPv6 (::ffff:x.x.x.x).
    if (host.startsWith("[")) return false
    // Reject non-dotted IPv4 literal forms (decimal, hex, octal) that bypass dotted-quad regexes.
    if (decimalIpLiteral.matches(host) || hexIpLiteral.matches(host) || octalIpLiteral.matches(host)) return false
    // Reject multi-label numeric/hex IPv4 literals unless they are canonical non-blocked dotted quads.
    if (host.contains('.')) {
        val parts = host.split('.')
        if (parts.all { numericOrHexLabel.matches(it) }) {
            if (parts.size != 4) return false
            for (part in parts) {
                if (part.startsWith("0x", ignoreCase = true)) return false
                if (part.length > 1 && part.startsWith("0")) return false // octal-like: 0177.0.0.1
                val octet = part.toIntOrNull() ?: return false
                if (octet !in 0..255) return false
            }
            val ip = parts.fold(0L) { acc, p -> (acc shl 8) or p.toLong() }
            if (isBlockedIpv4Long(ip)) return false
        }
    }
    // Reject dotted quads that fall in blocked ranges.
    if (privateIpv4.matches(host) || blockedIpv4.matches(host)) return false
    return true
}

/** Check a 32-bit IPv4 address against all blocked ranges. */
private fun isBlockedIpv4Long(ip: Long): Boolean {
    val a = (ip ushr 24) and 0xFF
    val b = (ip ushr 16) and 0xFF
    return when (a) {
        0L -> true // 0.0.0.0/8
        10L -> true // 10.0.0.0/8
        127L -> true // 127.0.0.0/8
        100L -> b in 64..127 // 100.64.0.0/10 CGNAT
        169L -> b == 254L // 169.254.0.0/16 link-local
        172L -> b in 16..31 // 172.16.0.0/12
        192L -> b == 168L || (b == 0L && ((ip ushr 8) and 0xFF) == 0L) // 192.168.0.0/16, 192.0.0.0/24
        198L -> b in 18..19 // 198.18.0.0/15
        in 224L..239L -> true // 224.0.0.0/4 multicast
        in 240L..255L -> true // 240.0.0.0/4 reserved
        else -> false
    }
}
