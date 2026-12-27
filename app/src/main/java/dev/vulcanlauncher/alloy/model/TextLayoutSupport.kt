package dev.vulcanlauncher.alloy.model

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-JVM helpers for HTML/CSS text layout (`white-space`, `line-clamp`, `text-overflow: ellipsis`,
 * `text-decoration`), background/image placement (`background-size`, `background-position`,
 * `background-repeat`), and safe inline `data:image/` URI validation.
 *
 * Mirrored 1:1 in `web/studio.html` and unit-tested on JVM without Robolectric.
 */
object TextLayoutSupport {
    const val MAX_DATA_IMAGE_URI_CHARS = 240_000

    private val VALID_WHITE_SPACE = setOf("normal", "nowrap", "pre", "pre-wrap", "pre-line")
    private val VALID_DECORATION_LINES = setOf("underline", "line-through", "overline")
    private val VALID_DECORATION_STYLES = setOf("solid", "dashed", "dotted", "double", "wavy")
    private val VALID_BG_REPEATS = setOf("no-repeat", "repeat", "repeat-x", "repeat-y")
    private val SAFE_DATA_IMAGE_PREFIX = Regex("^data:image/(?:png|webp|jpeg|jpg);base64,[A-Za-z0-9+/=\\r\\n]+$")

    fun sanitizeWhiteSpace(raw: String?): String {
        val s = raw?.trim()?.lowercase(Locale.US).orEmpty()
        if (s == "break-spaces") return "pre-wrap"
        return if (s in VALID_WHITE_SPACE) s else "normal"
    }

    fun sanitizeDecorationLine(raw: String?): String {
        val tokens =
            raw.orEmpty()
                .lowercase(Locale.US)
                .split(Regex("[\\s,]+"))
                .filter { it in VALID_DECORATION_LINES }
                .distinct()
        return tokens.joinToString(" ")
    }

    fun sanitizeDecorationStyle(raw: String?): String {
        val s = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return if (s in VALID_DECORATION_STYLES) s else "solid"
    }

    fun sanitizeBgRepeat(raw: String?): String {
        val s = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return if (s in VALID_BG_REPEATS) s else "no-repeat"
    }

    /** Returns true if [raw] is a safe, bounded inline raster data URI (`png`/`webp`/`jpeg`). */
    fun isSafeDataImageUri(raw: String): Boolean {
        if (raw.length > MAX_DATA_IMAGE_URI_CHARS) return false
        if (!raw.startsWith("data:image/")) return false
        return SAFE_DATA_IMAGE_PREFIX.matches(raw)
    }

    fun effectiveMaxLines(maxLines: Int, whiteSpace: String): Int {
        val ws = sanitizeWhiteSpace(whiteSpace)
        return if (ws == "nowrap") 1 else maxLines.coerceIn(1, 12)
    }

    fun shouldWrapLines(whiteSpace: String): Boolean {
        val ws = sanitizeWhiteSpace(whiteSpace)
        return ws != "nowrap" && ws != "pre"
    }

    /** Applies CSS `white-space` collapsing rules to raw text while preserving explicit newlines when required. */
    fun normalizeWhiteSpace(raw: String, whiteSpace: String): String {
        if (raw.isEmpty()) return raw
        return when (sanitizeWhiteSpace(whiteSpace)) {
            "pre", "pre-wrap" -> raw.replace("\r\n", "\n").replace('\r', '\n')
            "pre-line" ->
                raw.replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .split('\n')
                    .joinToString("\n") { line -> line.replace(Regex("[ \\t]+"), " ").trim() }
            "nowrap" -> raw.replace(Regex("[\\r\\n\\t ]+"), " ").trim()
            else ->
                raw.replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .split('\n')
                    .joinToString("\n") { line -> line.replace(Regex("[ \\t]+"), " ").trim() }
        }
    }

    /** Truncates a single [line] with a trailing ellipsis (`…`) so its measured width fits within [maxWidthPx]. */
    fun truncateWithEllipsis(line: String, maxWidthPx: Float, measure: (String) -> Float): String {
        if (maxWidthPx <= 0f || line.isEmpty()) return ""
        val ell = "\u2026"
        if (measure(line) <= maxWidthPx) return line
        val ellW = measure(ell)
        if (ellW >= maxWidthPx) return ell
        var lo = 0
        var hi = line.length
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            val cand = line.substring(0, mid).trimEnd() + ell
            if (measure(cand) <= maxWidthPx) lo = mid else hi = mid - 1
        }
        return line.substring(0, lo).trimEnd() + ell
    }

    /**
     * Pure-JVM CSS line wrapper, line-clamper, and ellipsis truncator matching Android `StaticLayout`
     * and the Web Studio canvas preview.
     */
    fun wrapAndClampLines(
        raw: String,
        maxWidthPx: Float,
        maxLines: Int,
        whiteSpace: String = "normal",
        ellipsis: Boolean = true,
        measure: (String) -> Float,
    ): List<String> {
        val ws = sanitizeWhiteSpace(whiteSpace)
        val normalized = normalizeWhiteSpace(raw, ws)
        if (normalized.isEmpty()) return emptyList()
        val limit = effectiveMaxLines(maxLines, ws)
        val wrap = shouldWrapLines(ws)
        val safeW = maxWidthPx.coerceAtLeast(1f)

        val paragraphs = normalized.split('\n')
        val out = ArrayList<String>(min(limit, paragraphs.size + 2))
        var overflowed = false

        for (pIdx in paragraphs.indices) {
            val para = paragraphs[pIdx]
            if (!wrap) {
                if (out.size < limit) {
                    val line = if (ellipsis && measure(para) > safeW) truncateWithEllipsis(para, safeW, measure) else para
                    out += line
                } else {
                    overflowed = true
                    break
                }
                continue
            }
            if (para.isEmpty()) {
                if (out.size < limit) out += ""
                else {
                    overflowed = true
                    break
                }
                continue
            }
            // Tokenize preserving leading/multiple spaces when ws == "pre-wrap"
            val tokens =
                if (ws == "pre-wrap") {
                    Regex("\\S+|\\s+").findAll(para).map { it.value }.toList()
                } else {
                    para.split(' ')
                }
            var current = ""
            for (tIdx in tokens.indices) {
                val tok = tokens[tIdx]
                val candidate =
                    if (current.isEmpty()) tok
                    else if (ws == "pre-wrap") current + tok
                    else "$current $tok"
                if (measure(candidate) <= safeW || current.isEmpty()) {
                    current = candidate
                } else {
                    if (out.size + 1 < limit) {
                        out += current
                        current = if (ws == "pre-wrap") tok else tok.trimStart()
                    } else {
                        // Last allowed line: keep remaining text so ellipsis can truncate cleanly
                        val rem =
                            if (ws == "pre-wrap") current + tokens.subList(tIdx, tokens.size).joinToString("")
                            else current + " " + tokens.subList(tIdx, tokens.size).joinToString(" ")
                        out += if (ellipsis) truncateWithEllipsis(rem, safeW, measure) else current
                        current = ""
                        overflowed = true
                        break
                    }
                }
            }
            if (overflowed) break
            if (current.isNotEmpty()) {
                val isLastAllowed = out.size + 1 >= limit
                val hasMoreParas = pIdx < paragraphs.lastIndex
                if (isLastAllowed && hasMoreParas) {
                    out += if (ellipsis) truncateWithEllipsis("$current\u2026", safeW, measure) else current
                    overflowed = true
                    break
                }
                val finalLine =
                    if (ellipsis && measure(current) > safeW) truncateWithEllipsis(current, safeW, measure)
                    else current
                out += finalLine
            }
        }
        return out.take(limit)
    }

    /** Computed image destination rectangle inside a `(0, 0, boxW, boxH)` box. */
    data class ImagePlacement(
        val offsetX: Float,
        val offsetY: Float,
        val drawW: Float,
        val drawH: Float,
    )

    /**
     * Computes CSS `background-size` / `object-fit` + `background-position` / `object-position`
     * destination coordinates inside a container of `[boxW] × [boxH]`.
     */
    fun computeImagePlacement(
        boxW: Float,
        boxH: Float,
        imgW: Float,
        imgH: Float,
        scaleMode: ImageScaleMode,
        posX: Float = 0.5f,
        posY: Float = 0.5f,
        tileW: Float = 0f,
        tileH: Float = 0f,
    ): ImagePlacement {
        val safeBoxW = boxW.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        val safeBoxH = boxH.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
        val bw = max(1f, imgW.takeIf { it.isFinite() } ?: 1f)
        val bh = max(1f, imgH.takeIf { it.isFinite() } ?: 1f)
        val px = posX.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        val py = posY.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        val safeTileW = tileW.takeIf { it.isFinite() } ?: 0f
        val safeTileH = tileH.takeIf { it.isFinite() } ?: 0f

        val drawW: Float
        val drawH: Float
        when {
            safeTileW > 0f && safeTileH > 0f -> {
                drawW = safeTileW
                drawH = safeTileH
            }
            safeTileW > 0f -> {
                drawW = safeTileW
                drawH = safeTileW * (bh / bw)
            }
            safeTileH > 0f -> {
                drawH = safeTileH
                drawW = safeTileH * (bw / bh)
            }
            scaleMode == ImageScaleMode.FILL -> {
                drawW = safeBoxW
                drawH = safeBoxH
            }
            scaleMode == ImageScaleMode.CONTAIN -> {
                val s = min(safeBoxW / bw, safeBoxH / bh)
                drawW = bw * s
                drawH = bh * s
            }
            scaleMode == ImageScaleMode.NONE -> {
                drawW = bw
                drawH = bh
            }
            else -> { // COVER
                val s = max(safeBoxW / bw, safeBoxH / bh)
                drawW = bw * s
                drawH = bh * s
            }
        }
        return ImagePlacement(
            offsetX = (safeBoxW - drawW) * px,
            offsetY = (safeBoxH - drawH) * py,
            drawW = drawW,
            drawH = drawH,
        )
    }
}
