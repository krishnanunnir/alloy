package dev.vulcanlauncher.alloy.render

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.UnderlineSpan
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import java.util.Locale

sealed class BbSpanStyle {
    data object Bold : BbSpanStyle()

    data object Italic : BbSpanStyle()

    data object Underline : BbSpanStyle()

    data object Strike : BbSpanStyle()

    data object Sup : BbSpanStyle()

    data object Sub : BbSpanStyle()

    data class Color(val argb: Int) : BbSpanStyle()

    data class Scale(val factor: Float) : BbSpanStyle()

    data class Background(val argb: Int) : BbSpanStyle()

    data class InlineIcon(val name: String, val argb: Int?) : BbSpanStyle()
}

data class BbSpanRange(val start: Int, val end: Int, val style: BbSpanStyle)

data class ParsedBbText(val plainText: String, val spans: List<BbSpanRange>)

/**
 * Pure-JVM parser for KWGT-compatible inline BBCode markup inside Text layers:
 * `[b]bold[/b]`, `[i]italic[/i]`, `[u]underline[/u]`, `[s]strike[/s]`,
 * `[c=#E8721C]colored[/c]`, `[size=1.4]larger[/size]`, `[sup]2[/sup]`, `[sub]2[/sub]`,
 * `[bg=#RRGGBB]highlighted[/bg]`, `[icon=sun]`, `[icon=heart:#E8721C]`.
 */
fun parseBbCodeMarkup(input: String): ParsedBbText {
    // Cap expanded input so huge formula-expanded templates stay bounded in linear time.
    val src = if (input.length > 4096) input.substring(0, 4096) else input
    if (!src.contains('[')) return ParsedBbText(src, emptyList())
    val out = StringBuilder(src.length)
    val spans = ArrayList<BbSpanRange>()
    val stack = ArrayDeque<Pair<String, Pair<Int, BbSpanStyle>>>()

    fun addSpan(start: Int, style: BbSpanStyle) {
        if (out.length <= start) return
        spans += BbSpanRange(start, out.length, style)
        // Web draws [sup]/[sub] at 0.68x (core.js parseBbCode); match it so fitWidth and wrapping agree.
        if (style == BbSpanStyle.Sup || style == BbSpanStyle.Sub) spans += BbSpanRange(start, out.length, BbSpanStyle.Scale(0.68f))
    }

    var i = 0
    while (i < src.length) {
        if (src[i] == '[') {
            val close = src.indexOf(']', i + 1)
            if (close > i + 1 && close - i <= 40) {
                val rawTag = src.substring(i + 1, close).trim()
                val lower = rawTag.lowercase(Locale.US)
                if (lower.startsWith("/")) {
                    val closingName = lower.removePrefix("/")
                    val matchIdx = stack.indexOfLast { it.first == closingName }
                    if (matchIdx >= 0) {
                        val popped = stack.removeAt(matchIdx)
                        addSpan(popped.second.first, popped.second.second)
                        i = close + 1
                        continue
                    }
                } else {
                    // Self-closing inline icon: [icon=sun] or [icon=heart:#E8721C]
                    if (lower.startsWith("icon=")) {
                        val spec = rawTag.substring(5).trim()
                        val colonIdx = spec.indexOf(':')
                        val iconName = if (colonIdx >= 0) spec.substring(0, colonIdx).trim() else spec
                        val colorStr = if (colonIdx >= 0) spec.substring(colonIdx + 1).trim() else ""
                        val iconColor = if (colorStr.isNotEmpty()) FormulaEngine.parseHexColor(colorStr) else null
                        if (iconName.isNotEmpty() && iconName.length <= 32 && iconName.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                            val idx = out.length
                            out.append('\uFFFC')
                            spans += BbSpanRange(idx, idx + 1, BbSpanStyle.InlineIcon(iconName, iconColor))
                            i = close + 1
                            continue
                        }
                    }
                    val parsed: Pair<String, BbSpanStyle>? =
                        when {
                            lower == "b" -> "b" to BbSpanStyle.Bold
                            lower == "i" -> "i" to BbSpanStyle.Italic
                            lower == "u" -> "u" to BbSpanStyle.Underline
                            lower == "s" -> "s" to BbSpanStyle.Strike
                            lower == "sup" -> "sup" to BbSpanStyle.Sup
                            lower == "sub" -> "sub" to BbSpanStyle.Sub
                            lower.startsWith("c=") -> {
                                val col = FormulaEngine.parseHexColor(rawTag.substring(2).trim())
                                col?.let { "c" to BbSpanStyle.Color(it) }
                            }
                            lower.startsWith("bg=") -> {
                                val col = FormulaEngine.parseHexColor(rawTag.substring(3).trim())
                                col?.let { "bg" to BbSpanStyle.Background(it) }
                            }
                            lower.startsWith("size=") -> {
                                // Match web core.js parseBbCode: reject out-of-range sizes instead of clamping.
                                val f = rawTag.substring(5).trim().toFloatOrNull()
                                if (f != null && f.isFinite() && f > 0.2f && f < 4f) "size" to BbSpanStyle.Scale(f) else null
                            }
                            else -> null
                        }
                    if (parsed != null) {
                        // Bound open-tag depth so unmatched closes scan a constant-size stack.
                        if (stack.size < 32) stack.addLast(parsed.first to (out.length to parsed.second))
                        i = close + 1
                        continue
                    }
                }
            }
        }
        out.append(src[i])
        i++
    }
    // Close any unclosed tags gracefully at end of string
    while (stack.isNotEmpty()) {
        val popped = stack.removeLast()
        addSpan(popped.second.first, popped.second.second)
    }
    return ParsedBbText(out.toString(), spans)
}

/** Converts parsed BBCode markup to an Android [CharSequence] for `StaticLayout`. */
fun bbCodeToCharSequence(input: String): CharSequence {
    if (!input.contains('[')) return input
    val parsed = parseBbCodeMarkup(input)
    if (parsed.spans.isEmpty()) return parsed.plainText
    val ssb = SpannableStringBuilder(parsed.plainText)
    for (r in parsed.spans) {
        val span: Any =
            when (val st = r.style) {
                BbSpanStyle.Bold -> StyleSpan(Typeface.BOLD)
                BbSpanStyle.Italic -> StyleSpan(Typeface.ITALIC)
                BbSpanStyle.Underline -> UnderlineSpan()
                BbSpanStyle.Strike -> StrikethroughSpan()
                BbSpanStyle.Sup -> SuperscriptSpan()
                BbSpanStyle.Sub -> SubscriptSpan()
                is BbSpanStyle.Color -> ForegroundColorSpan(st.argb)
                is BbSpanStyle.Scale -> RelativeSizeSpan(st.factor)
                is BbSpanStyle.Background -> BackgroundColorSpan(st.argb)
                is BbSpanStyle.InlineIcon -> BackgroundColorSpan(st.argb ?: 0x33FFFFFF)
            }
        ssb.setSpan(span, r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return ssb
}
