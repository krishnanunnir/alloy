package dev.vulcanlauncher.alloy.model

import java.security.MessageDigest
import java.util.Base64
import java.util.Locale
import kotlin.math.roundToInt

/** Result of decoding a single base64-encoded font entry with size enforcement. */
sealed class FontDecodeResult {
    data class Ok(val bytes: ByteArray, val normalizedBase64: String) : FontDecodeResult()

    data object TooLarge : FontDecodeResult()

    data object Invalid : FontDecodeResult()
}

/** OpenType/TrueType SFNT inspection result (pure JVM, zero Android dependencies). */
data class SfntFontInfo(
    val format: String, // "ttf" | "otf" | "ttc"
    val wghtMin: Float? = null,
    val wghtMax: Float? = null,
    val hasItalAxis: Boolean = false,
    val italMax: Float = 1f,
    val slntMin: Float? = null,
    val slntMax: Float? = null,
) {
    val hasWghtAxis: Boolean get() = wghtMin != null && wghtMax != null && wghtMax >= wghtMin

    fun buildVariationPlan(weight: Int, italic: Boolean): FontVariationPlan {
        val parts = ArrayList<String>(2)
        var appliedWeight: Int? = null
        var appliedItalic = false

        if (hasWghtAxis) {
            val clamped = weight.toFloat().coerceIn(wghtMin!!, wghtMax!!)
            val wInt = clamped.roundToInt()
            parts += "'wght' $wInt"
            appliedWeight = wInt.coerceIn(100, 900)
        }

        if (italic) {
            if (hasItalAxis) {
                parts += "'ital' ${formatAxisValue(italMax.coerceIn(0f, 1f))}"
                appliedItalic = true
            } else if (slntMin != null && slntMax != null && slntMin < 0f) {
                val targetSlnt = (-10f).coerceIn(slntMin, slntMax)
                if (targetSlnt < 0f) {
                    parts += "'slnt' ${formatAxisValue(targetSlnt)}"
                    appliedItalic = true
                }
            }
        }

        return FontVariationPlan(
            variationSettings = parts.takeIf { it.isNotEmpty() }?.joinToString(", "),
            appliedWeight = appliedWeight,
            appliedItalic = appliedItalic,
        )
    }

    private fun formatAxisValue(v: Float): String {
        val rounded = (v * 100f).roundToInt() / 100f
        return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
    }
}

data class FontVariationPlan(
    val variationSettings: String?,
    val appliedWeight: Int?,
    val appliedItalic: Boolean,
)

/** Sanitizes a custom font family name (strips quotes/control chars, max 64 chars). */
fun sanitizeFontFamily(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val stripped = raw.trim().replace("\"", "").replace("'", "")
    return sanitizeInline(stripped, 64)
}

/**
 * Strips an optional `data:<mime>;base64,` prefix and whitespace from an embedded font value.
 * Explicitly rejects remote `http://` / `https://` URLs.
 */
fun normalizeFontBase64(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) return null
    val payload =
        if (trimmed.startsWith("data:", true)) {
            val marker = trimmed.indexOf(";base64,", ignoreCase = true)
            if (marker < 0) return null
            trimmed.substring(marker + 8)
        } else {
            trimmed
        }
    val sb = StringBuilder(payload.length)
    for (ch in payload) {
        if (!ch.isWhitespace()) sb.append(ch)
    }
    return sb.toString().takeIf { it.isNotEmpty() }
}

fun estimateDecodedBase64Bytes(cleanB64: String): Int {
    val len = cleanB64.length
    if (len == 0) return 0
    val pad =
        when {
            cleanB64.endsWith("==") -> 2
            cleanB64.endsWith("=") -> 1
            else -> 0
        }
    return ((len.toLong() * 3L) / 4L - pad).coerceAtLeast(0L).toInt()
}

fun decodeFontBase64Strict(raw: String?, maxBytes: Int = VWGT_MAX_FONT_BYTES): FontDecodeResult {
    val clean = normalizeFontBase64(raw) ?: return FontDecodeResult.Invalid
    if (estimateDecodedBase64Bytes(clean) > maxBytes) return FontDecodeResult.TooLarge
    val bytes = runCatching { Base64.getDecoder().decode(clean) }.getOrNull() ?: return FontDecodeResult.Invalid
    if (bytes.isEmpty()) return FontDecodeResult.Invalid
    if (bytes.size > maxBytes) return FontDecodeResult.TooLarge
    return FontDecodeResult.Ok(bytes, clean)
}

fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    val hex = CharArray(digest.size * 2)
    val chars = "0123456789abcdef"
    for (i in digest.indices) {
        val v = digest[i].toInt() and 0xFF
        hex[i * 2] = chars[v ushr 4]
        hex[i * 2 + 1] = chars[v and 0x0F]
    }
    return String(hex)
}

/**
 * Pure-JVM SFNT (TTF/OTF/TTC) header & `fvar` variable axis inspector.
 * Rejects WOFF/WOFF2 and corrupt binaries before Android's native Typeface.Builder ever sees them.
 */
object FontInspector {
    private const val TAG_TTF = 0x00010000
    private const val TAG_TRUE = 0x74727565 // 'true'
    private const val TAG_OTTO = 0x4F54544F // 'OTTO'
    private const val TAG_TTCF = 0x74746366 // 'ttcf'
    private const val TAG_FVAR = 0x66766172 // 'fvar'
    private const val TAG_WGHT = 0x77676874 // 'wght'
    private const val TAG_ITAL = 0x6974616C // 'ital'
    private const val TAG_SLNT = 0x736C6E74 // 'slnt'

    fun inspect(bytes: ByteArray): SfntFontInfo? {
        if (bytes.size < 12) return null
        val topMagic = readInt32(bytes, 0)
        val format: String
        val sfntOffset: Int
        when (topMagic) {
            TAG_TTF, TAG_TRUE -> {
                format = "ttf"
                sfntOffset = 0
            }
            TAG_OTTO -> {
                format = "otf"
                sfntOffset = 0
            }
            TAG_TTCF -> {
                if (bytes.size < 16) return null
                val numFonts = readUInt32(bytes, 8)
                if (numFonts <= 0L) return null
                val firstOff = readUInt32(bytes, 12)
                if (firstOff < 16L || firstOff + 12L > bytes.size.toLong()) return null
                val innerMagic = readInt32(bytes, firstOff.toInt())
                if (innerMagic != TAG_TTF && innerMagic != TAG_TRUE && innerMagic != TAG_OTTO) return null
                format = "ttc"
                sfntOffset = firstOff.toInt()
            }
            else -> return null
        }

        val numTables = readUInt16(bytes, sfntOffset + 4)
        val tableDirStart = sfntOffset + 12
        val maxTables = minOf(numTables, 256)
        var fvarOffset = -1
        var fvarLength = 0
        for (i in 0 until maxTables) {
            val recOff = tableDirStart + i * 16
            if (recOff + 16 > bytes.size) break
            val tag = readInt32(bytes, recOff)
            if (tag == TAG_FVAR) {
                val off = readUInt32(bytes, recOff + 8)
                val len = readUInt32(bytes, recOff + 12)
                if (off >= 0L && len >= 16L && off + len <= bytes.size.toLong()) {
                    fvarOffset = off.toInt()
                    fvarLength = len.toInt()
                }
                break
            }
        }

        if (fvarOffset < 0) return SfntFontInfo(format = format)

        val majorVersion = readUInt16(bytes, fvarOffset)
        val axesArrayOffset = readUInt16(bytes, fvarOffset + 4)
        val axisCount = minOf(readUInt16(bytes, fvarOffset + 8), 64)
        val axisSize = readUInt16(bytes, fvarOffset + 10)
        if (majorVersion != 1 || axisSize < 20 || axesArrayOffset < 16) {
            return SfntFontInfo(format = format)
        }

        var wghtMin: Float? = null
        var wghtMax: Float? = null
        var hasItal = false
        var italMax = 1f
        var slntMin: Float? = null
        var slntMax: Float? = null

        val fvarEnd = fvarOffset + fvarLength
        for (i in 0 until axisCount) {
            val axOff = fvarOffset + axesArrayOffset + i * axisSize
            if (axOff + 20 > fvarEnd || axOff + 20 > bytes.size) break
            val axTag = readInt32(bytes, axOff)
            val minVal = readFixed1616(bytes, axOff + 4)
            val maxVal = readFixed1616(bytes, axOff + 12)
            when (axTag) {
                TAG_WGHT -> {
                    if (minVal.isFinite() && maxVal.isFinite() && maxVal >= minVal) {
                        wghtMin = minVal
                        wghtMax = maxVal
                    }
                }
                TAG_ITAL -> {
                    if (minVal.isFinite() && maxVal.isFinite() && maxVal > 0f) {
                        hasItal = true
                        italMax = maxVal
                    }
                }
                TAG_SLNT -> {
                    if (minVal.isFinite() && maxVal.isFinite() && maxVal >= minVal) {
                        slntMin = minVal
                        slntMax = maxVal
                    }
                }
            }
        }

        return SfntFontInfo(
            format = format,
            wghtMin = wghtMin,
            wghtMax = wghtMax,
            hasItalAxis = hasItal,
            italMax = italMax,
            slntMin = slntMin,
            slntMax = slntMax,
        )
    }

    private fun readUInt16(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

    private fun readInt32(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readUInt32(b: ByteArray, off: Int): Long = readInt32(b, off).toLong() and 0xFFFFFFFFL

    private fun readFixed1616(b: ByteArray, off: Int): Float = readInt32(b, off) / 65536f
}

/**
 * Thread-safe bounded LRU cache for embedded font decoding and typeface creation.
 * Generic over [T] (`android.graphics.Typeface` on Android) so caching, variation dispatch,
 * and negative-caching of corrupt fonts are unit-tested directly on pure JVM.
 */
class FontTypefaceCache<T : Any>(
    private val maxTypefaceEntries: Int = 64,
    private val maxDecodedEntries: Int = 32,
    private val typefaceBuilder: (bytes: ByteArray, sha256: String, info: SfntFontInfo, weight: Int, italic: Boolean) -> T?,
) {
    private sealed class DecodedSlot {
        data class Valid(val bytes: ByteArray, val sha256: String, val info: SfntFontInfo) : DecodedSlot()

        data object Invalid : DecodedSlot()
    }

    private sealed class TypefaceSlot<out T : Any> {
        data class Ready<T : Any>(val value: T) : TypefaceSlot<T>()

        data object Failed : TypefaceSlot<Nothing>()
    }

    private val lock = Any()

    private val decodedCache =
        object : LinkedHashMap<String, DecodedSlot>(maxDecodedEntries, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DecodedSlot>?): Boolean =
                size > maxDecodedEntries
        }

    private val typefaceCache =
        object : LinkedHashMap<String, TypefaceSlot<T>>(maxTypefaceEntries, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TypefaceSlot<T>>?): Boolean =
                size > maxTypefaceEntries
        }

    fun resolve(rawBase64: String, weight: Int, italic: Boolean): T? {
        val safeWeight = weight.coerceIn(100, 900)
        val decoded = getOrDecode(rawBase64)
        if (decoded !is DecodedSlot.Valid) return null

        val variantKey = "${decoded.sha256}:$safeWeight:${if (italic) 1 else 0}"
        synchronized(lock) {
            when (val cached = typefaceCache[variantKey]) {
                is TypefaceSlot.Ready -> return cached.value
                TypefaceSlot.Failed -> return null
                null -> Unit
            }
        }

        val built =
            runCatching {
                typefaceBuilder(decoded.bytes, decoded.sha256, decoded.info, safeWeight, italic)
            }.getOrNull()

        synchronized(lock) {
            typefaceCache[variantKey] = if (built != null) TypefaceSlot.Ready(built) else TypefaceSlot.Failed
        }
        return built
    }

    fun clear() {
        synchronized(lock) {
            decodedCache.clear()
            typefaceCache.clear()
        }
    }

    private fun getOrDecode(rawBase64: String): DecodedSlot {
        synchronized(lock) {
            decodedCache[rawBase64]?.let { return it }
        }
        val slot =
            when (val res = decodeFontBase64Strict(rawBase64, VWGT_MAX_FONT_BYTES)) {
                is FontDecodeResult.Ok -> {
                    val info = FontInspector.inspect(res.bytes)
                    if (info != null) {
                        DecodedSlot.Valid(res.bytes, sha256Hex(res.bytes), info)
                    } else {
                        DecodedSlot.Invalid
                    }
                }
                FontDecodeResult.TooLarge, FontDecodeResult.Invalid -> DecodedSlot.Invalid
            }
        synchronized(lock) {
            decodedCache[rawBase64] = slot
        }
        return slot
    }
}

/** Case-insensitive lookup helper for resolving a TextLayer family name against `WidgetDocument.fonts`. */
fun lookupEmbeddedFont(fonts: Map<String, String>, family: String): String? {
    if (fonts.isEmpty() || family.isBlank()) return null
    fonts[family]?.let { return it }
    val target = family.trim().lowercase(Locale.US)
    for ((k, v) in fonts) {
        if (k.trim().lowercase(Locale.US) == target) return v
    }
    return null
}
