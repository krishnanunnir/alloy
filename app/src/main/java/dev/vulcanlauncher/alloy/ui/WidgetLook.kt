package dev.vulcanlauncher.alloy.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What the app draws around a widget, worked out once from its render: the colour of its shadow, the blurred
 * shape that casts it, and the blurred picture behind it on a sheet's stage. Small bitmaps, drawn scaled up.
 * Done on the CPU so it looks the same on every Android version (RenderEffect blur would need API 31).
 */
internal class WidgetLook(val glow: Color, val shadow: ImageBitmap, val backdrop: ImageBitmap, val dominant: Int)

/** The shadow mask has this much room around the widget on each side, in dp, for its blur. */
internal const val SHADOW_MARGIN_DP = 24f

private const val MASK_DP_PER_PX = 4f
private const val BACKDROP_DP_PER_PX = 8f

internal fun widgetLook(bitmap: Bitmap, widthDp: Float, heightDp: Float): WidgetLook {
    val w = max(1, (widthDp / MASK_DP_PER_PX).roundToInt())
    val h = max(1, (heightDp / MASK_DP_PER_PX).roundToInt())
    val px = IntArray(w * h)
    Bitmap.createScaledBitmap(bitmap, w, h, true).getPixels(px, 0, w, 0, 0, w, h)

    val dom = dominantColor(px)
    val sat = saturation(dom)
    val glow = Color(dom).copy(alpha = 0.24f + 0.22f * sat)

    // White silhouette with room for the blur; tinted with [glow] when drawn.
    val m = (SHADOW_MARGIN_DP / MASK_DP_PER_PX).roundToInt()
    val mw = w + 2 * m
    val mh = h + 2 * m
    val mask = IntArray(mw * mh)
    for (y in 0 until h) for (x in 0 until w) mask[(y + m) * mw + x + m] = (px[y * w + x] and 0xFF000000.toInt()) or 0xFFFFFF
    val shadow = Bitmap.createBitmap(blurArgb(mask, mw, mh, radius = 2), mw, mh, Bitmap.Config.ARGB_8888)

    val bw = max(1, (widthDp / BACKDROP_DP_PER_PX).roundToInt())
    val bh = max(1, (heightDp / BACKDROP_DP_PER_PX).roundToInt())
    val bpx = IntArray(bw * bh)
    Bitmap.createScaledBitmap(bitmap, bw, bh, true).getPixels(bpx, 0, bw, 0, 0, bw, bh)
    val backdrop = Bitmap.createBitmap(backdropArgb(bpx, bw, bh, dom), bw, bh, Bitmap.Config.ARGB_8888)

    return WidgetLook(glow, shadow.asImageBitmap(), backdrop.asImageBitmap(), dom)
}

/**
 * The stage backdrop: the widget's colours, blurred, opaque edge to edge. Detail much darker than the main colour
 * (a record, a button, the widget's own drop shadow) would blur into a dark blot, so it is left out and the blur
 * fills the gap from the colours around it; whatever stays uncovered takes the main colour [dom].
 */
internal fun backdropArgb(px: IntArray, w: Int, h: Int, dom: Int): IntArray {
    val floor = luma(dom) * 0.6f
    val kept = IntArray(px.size) { i -> if (luma(px[i]) < floor) 0 else px[i] }
    val blurred = blurArgb(kept, w, h, radius = 2)
    val dr = (dom shr 16) and 255
    val dg = (dom shr 8) and 255
    val db = dom and 255
    return IntArray(blurred.size) { i ->
        val c = blurred[i]
        val a = (c ushr 24) / 255f
        fun mix(v: Int, d: Int) = (v * a + d * (1 - a)).roundToInt().coerceIn(0, 255)
        (0xFF shl 24) or (mix((c shr 16) and 255, dr) shl 16) or (mix((c shr 8) and 255, dg) shl 8) or mix(c and 255, db)
    }
}

private fun luma(c: Int): Float = 0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)

private fun saturation(c: Int): Float {
    val r = (c shr 16) and 255
    val g = (c shr 8) and 255
    val b = c and 255
    val hi = maxOf(r, g, b)
    return if (hi == 0) 0f else (hi - minOf(r, g, b)) / hi.toFloat()
}

/**
 * The widget's main colour as opaque ARGB: the hue family that covers the most of its opaque area (weighted by
 * how saturated it is), averaged. Mostly-grey widgets get their average grey. Fully transparent gives slag.
 */
internal fun dominantColor(px: IntArray): Int {
    // 12 hue bins plus one for greys: weight, then summed r, g, b.
    val weight = DoubleArray(13)
    val sum = Array(13) { DoubleArray(3) }
    for (c in px) {
        if ((c ushr 24) < 128) continue
        val r = (c shr 16) and 255
        val g = (c shr 8) and 255
        val b = c and 255
        val hi = maxOf(r, g, b)
        val lo = minOf(r, g, b)
        val s = if (hi == 0) 0.0 else (hi - lo) / hi.toDouble()
        val bin =
            if (s < 0.18 || hi < 30) {
                12
            } else {
                val d = (hi - lo).toDouble()
                val hue =
                    when (hi) {
                        r -> ((g - b) / d).mod(6.0)
                        g -> (b - r) / d + 2
                        else -> (r - g) / d + 4
                    } * 60
                (hue / 30).toInt().coerceIn(0, 11)
            }
        // Greys count less, so a little colour on a neutral card still wins.
        val wt = if (bin == 12) 0.35 else 0.35 + s
        weight[bin] += wt
        sum[bin][0] += r * wt
        sum[bin][1] += g * wt
        sum[bin][2] += b * wt
    }
    val best = weight.indices.maxBy { weight[it] }
    val total = weight[best]
    if (total <= 0.0) return 0xFF2A211B.toInt()
    val (r, g, b) = sum[best].map { (it / total).roundToInt().coerceIn(0, 255) }
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/** Three-pass box blur (close to a Gaussian) in premultiplied colour, so transparent edges don't go dark. */
internal fun blurArgb(px: IntArray, w: Int, h: Int, radius: Int, passes: Int = 3): IntArray {
    val n = px.size
    val ch = Array(4) { FloatArray(n) }
    for (i in 0 until n) {
        val c = px[i]
        val a = (c ushr 24) / 255f
        ch[0][i] = a
        ch[1][i] = ((c shr 16) and 255) * a
        ch[2][i] = ((c shr 8) and 255) * a
        ch[3][i] = (c and 255) * a
    }
    val tmp = FloatArray(n)
    for (c in ch) {
        repeat(passes) {
            boxLine(c, tmp, w, h, radius, horizontal = true)
            boxLine(tmp, c, w, h, radius, horizontal = false)
        }
    }
    return IntArray(n) { i ->
        val a = ch[0][i]
        if (a < 1f / 255f) {
            0
        } else {
            fun v(x: Float) = (x / a).roundToInt().coerceIn(0, 255)
            ((a * 255).roundToInt().coerceIn(0, 255) shl 24) or (v(ch[1][i]) shl 16) or (v(ch[2][i]) shl 8) or v(ch[3][i])
        }
    }
}

private fun boxLine(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val len = if (horizontal) w else h
    val lines = if (horizontal) h else w
    val stride = if (horizontal) 1 else w
    val div = 2f * r + 1
    for (l in 0 until lines) {
        val base = if (horizontal) l * w else l
        var sum = 0f
        for (k in 0..minOf(r, len - 1)) sum += src[base + k * stride]
        for (i in 0 until len) {
            dst[base + i * stride] = sum / div
            if (i + r + 1 < len) sum += src[base + (i + r + 1) * stride]
            if (i - r >= 0) sum -= src[base + (i - r) * stride]
        }
    }
}
