package dev.vulcanlauncher.alloy.render

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.PorterDuff
import dev.vulcanlauncher.alloy.model.BlendModeKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin software StackBlur & ColorMatrix image FX that work identically on ALL Android
 * API levels (26–36) inside offscreen widget bitmaps (zero RenderScript dependency).
 */
object ImageFx {
    fun toPorterDuff(mode: BlendModeKind): PorterDuff.Mode? =
        when (mode) {
            BlendModeKind.NORMAL -> null
            BlendModeKind.MULTIPLY -> PorterDuff.Mode.MULTIPLY
            BlendModeKind.SCREEN -> PorterDuff.Mode.SCREEN
            BlendModeKind.OVERLAY -> PorterDuff.Mode.OVERLAY
            BlendModeKind.DARKEN -> PorterDuff.Mode.DARKEN
            BlendModeKind.LIGHTEN -> PorterDuff.Mode.LIGHTEN
            BlendModeKind.SOFT_LIGHT -> PorterDuff.Mode.OVERLAY
            BlendModeKind.COLOR_DODGE -> PorterDuff.Mode.ADD
            BlendModeKind.DST_IN -> PorterDuff.Mode.DST_IN
            BlendModeKind.DST_OUT -> PorterDuff.Mode.DST_OUT
        }

    fun buildColorMatrix(
        saturationPct: Float,
        brightness: Float,
        contrastPct: Float,
        grayscale: Boolean,
        sepia: Boolean,
        invert: Boolean,
    ): ColorMatrix? {
        val hasSat = grayscale || abs(saturationPct - 100f) > 0.5f
        val hasBright = abs(brightness) > 0.5f
        val hasContrast = abs(contrastPct - 100f) > 0.5f
        if (!hasSat && !hasBright && !hasContrast && !sepia && !invert) return null

        val out = ColorMatrix()
        if (hasSat) {
            out.postConcat(ColorMatrix().apply { setSaturation(if (grayscale) 0f else (saturationPct / 100f).coerceIn(0f, 3f)) })
        }
        if (hasContrast || hasBright) {
            val c = (contrastPct / 100f).coerceIn(0.1f, 3f)
            val t = (-0.5f * c + 0.5f) * 255f + brightness.coerceIn(-200f, 200f)
            out.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        if (sepia) {
            out.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 0f,
                        0.349f, 0.686f, 0.168f, 0f, 0f,
                        0.272f, 0.534f, 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        if (invert) {
            out.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        return out
    }

    // Cache the dv lookup table per radius (1..32) to eliminate ~1.1 MB/call allocation churn.
    private val dvCache = java.util.concurrent.ConcurrentHashMap<Int, IntArray>()

    private fun dvTable(radius: Int): IntArray {
        val div = radius + radius + 1
        var divsum = (div + 1) shr 1
        divsum *= divsum
        return dvCache.getOrPut(radius) { IntArray(256 * divsum) { it / divsum } }
    }

    /** Fast downscaled O(N) StackBlur for frosted glass & blurred album-art backgrounds. */
    fun stackBlur(src: Bitmap, radiusIn: Int): Bitmap {
        val radius = radiusIn.coerceIn(1, 32)
        // Downscale large bitmaps slightly before blurring for blazing speed (< 8 ms).
        val scale = if (max(src.width, src.height) > 260) 0.5f else 1f
        val w = (src.width * scale).toInt().coerceAtLeast(2)
        val h = (src.height * scale).toInt().coerceAtLeast(2)
        val working =
            if (scale < 1f || src.config != Bitmap.Config.ARGB_8888) {
                Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
            } else {
                src.copy(Bitmap.Config.ARGB_8888, true)
            }
        // Bitmap.copy() can return null (e.g. OOM); fall back to src so callers never see a null bitmap.
        if (working == null) return src
        val pix = IntArray(w * h)
        working.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1
        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        val vmin = IntArray(max(w, h))
        val dv = dvTable(radius)
        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1

        var yw = 0
        var yi = 0
        for (y in 0 until h) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0
            for (i in -radius..radius) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
            }
            var stackpointer = radius
            for (x in 0 until w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]
                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum
                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + radius + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
                rsum += rinsum
                gsum += ginsum
                bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0
            var yp = -radius * w
            for (i in -radius..radius) {
                yi = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi]
                sir[1] = g[yi]
                sir[2] = b[yi]
                val rbs = r1 - abs(i)
                rsum += r[yi] * rbs
                gsum += g[yi] * rbs
                bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = radius
            for (y in 0 until h) {
                pix[yi] = (0xff000000.toInt() and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum
                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
                rsum += rinsum
                gsum += ginsum
                bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]
                yi += w
            }
        }
        working.setPixels(pix, 0, w, 0, 0, w, h)
        return working
    }
}
