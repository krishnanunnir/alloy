package dev.vulcanlauncher.alloy.render

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.ColorMatrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import dev.vulcanlauncher.alloy.model.BlendModeKind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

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
            BlendModeKind.ADD -> PorterDuff.Mode.ADD
            BlendModeKind.XOR -> PorterDuff.Mode.XOR
            BlendModeKind.SRC_IN -> PorterDuff.Mode.SRC_IN
            BlendModeKind.SRC_ATOP -> PorterDuff.Mode.SRC_ATOP
            BlendModeKind.DIFFERENCE -> PorterDuff.Mode.XOR
            BlendModeKind.EXCLUSION -> PorterDuff.Mode.SCREEN
        }

    /**
     * Applies a blend mode to [paint] using the native `android.graphics.BlendMode` on API 29+
     * (exact DIFFERENCE, EXCLUSION, SOFT_LIGHT, COLOR_DODGE, PLUS, XOR, SRC_IN, SRC_ATOP, etc.),
     * falling back to `PorterDuffXfermode(toPorterDuff(mode))` on API 26–28.
     */
    fun applyBlendMode(paint: Paint, mode: BlendModeKind) {
        if (mode == BlendModeKind.NORMAL) {
            paint.xfermode = null
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val nativeMode =
                when (mode) {
                    BlendModeKind.NORMAL -> BlendMode.SRC_OVER
                    BlendModeKind.MULTIPLY -> BlendMode.MULTIPLY
                    BlendModeKind.SCREEN -> BlendMode.SCREEN
                    BlendModeKind.OVERLAY -> BlendMode.OVERLAY
                    BlendModeKind.DARKEN -> BlendMode.DARKEN
                    BlendModeKind.LIGHTEN -> BlendMode.LIGHTEN
                    BlendModeKind.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
                    BlendModeKind.COLOR_DODGE -> BlendMode.COLOR_DODGE
                    BlendModeKind.DST_IN -> BlendMode.DST_IN
                    BlendModeKind.DST_OUT -> BlendMode.DST_OUT
                    BlendModeKind.ADD -> BlendMode.PLUS
                    BlendModeKind.XOR -> BlendMode.XOR
                    BlendModeKind.SRC_IN -> BlendMode.SRC_IN
                    BlendModeKind.SRC_ATOP -> BlendMode.SRC_ATOP
                    BlendModeKind.DIFFERENCE -> BlendMode.DIFFERENCE
                    BlendModeKind.EXCLUSION -> BlendMode.EXCLUSION
                }
            paint.blendMode = nativeMode
        } else {
            paint.xfermode = toPorterDuff(mode)?.let { PorterDuffXfermode(it) }
        }
    }

    fun buildColorMatrix(
        saturationPct: Float,
        brightness: Float,
        contrastPct: Float,
        grayscale: Boolean,
        sepia: Boolean,
        invert: Boolean,
        hueRotateDeg: Float = 0f,
        customMatrix: List<Float> = emptyList(),
    ): ColorMatrix? {
        val hasSat = abs(saturationPct - 100f) > 0.5f
        val hasBright = abs(brightness) > 0.5f
        val hasContrast = abs(contrastPct - 100f) > 0.5f
        val hasHue = hueRotateDeg.isFinite() && abs(hueRotateDeg) > 0.5f
        val hasCustom = customMatrix.size == 20 && customMatrix.all { it.isFinite() }
        if (!grayscale && !hasSat && !hasBright && !hasContrast && !sepia && !invert && !hasHue && !hasCustom) return null

        // Match the web CSS filter chain order: grayscale -> sepia(80%) -> invert -> saturate
        // -> brightness (multiplicative) -> contrast -> hue-rotate -> custom.
        val out = ColorMatrix()
        if (grayscale) {
            out.postConcat(ColorMatrix().apply { setSaturation(0f) })
        }
        if (sepia) {
            // CSS sepia(80%) is 80% of the full sepia matrix mixed with 20% identity.
            val a = 0.8f
            val n = 1f - a
            out.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        n + a * 0.393f, a * 0.769f, a * 0.189f, 0f, 0f,
                        a * 0.349f, n + a * 0.686f, a * 0.168f, 0f, 0f,
                        a * 0.272f, a * 0.534f, n + a * 0.131f, 0f, 0f,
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
        if (hasSat && !grayscale) {
            out.postConcat(ColorMatrix().apply { setSaturation((saturationPct / 100f).coerceIn(0f, 3f)) })
        }
        if (hasContrast || hasBright) {
            val b = ((100f + brightness) / 100f).coerceIn(0f, 3f)
            val c = (contrastPct / 100f).coerceIn(0.1f, 3f)
            val s = c * b
            val t = (-0.5f * c + 0.5f) * 255f
            out.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        s, 0f, 0f, 0f, t,
                        0f, s, 0f, 0f, t,
                        0f, 0f, s, 0f, t,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        if (hasHue) {
            out.postConcat(ColorMatrix(hueRotationMatrix(hueRotateDeg)))
        }
        if (hasCustom) {
            out.postConcat(ColorMatrix(customMatrix.toFloatArray()))
        }
        return out
    }

    /**
     * Standard luminance-preserving 3D RGB hue rotation matrix (20 floats for Android ColorMatrix).
     * Based on the SVG feColorMatrix hueRotate specification. Pure JVM — returns a raw FloatArray.
     */
    internal fun hueRotationMatrix(degrees: Float): FloatArray {
        if (!degrees.isFinite()) {
            return floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }
        val rad = Math.toRadians(degrees.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        // Luminance weights (Rec. 709)
        val lr = 0.213f
        val lg = 0.715f
        val lb = 0.072f
        // Matrix rows for hue rotation around the luminance axis
        val m00 = lr + cosA * (1f - lr) + sinA * -lr
        val m01 = lg + cosA * -lg + sinA * -lg
        val m02 = lb + cosA * -lb + sinA * (1f - lb)
        val m10 = lr + cosA * -lr + sinA * 0.143f
        val m11 = lg + cosA * (1f - lg) + sinA * 0.140f
        val m12 = lb + cosA * -lb + sinA * -0.283f
        val m20 = lr + cosA * -lr + sinA * -(1f - lr)
        val m21 = lg + cosA * -lg + sinA * lg
        val m22 = lb + cosA * (1f - lb) + sinA * lb
        return floatArrayOf(
            m00, m01, m02, 0f, 0f,
            m10, m11, m12, 0f, 0f,
            m20, m21, m22, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    // Cache the dv lookup table per radius (1..32) to eliminate ~1.1 MB/call allocation churn.
    private val dvCache = java.util.concurrent.ConcurrentHashMap<Int, IntArray>()

    private fun dvTable(radius: Int): IntArray {
        val div = radius + radius + 1
        var divsum = (div + 1) shr 1
        divsum *= divsum
        return dvCache.getOrPut(radius) { IntArray(256 * divsum) { it / divsum } }
    }

    internal data class BlurPlan(val width: Int, val height: Int, val radius: Int)

    /**
     * Chooses the working bitmap size and matching blur radius for [stackBlur]. Caps the working
     * pixel count at 512x512 (and a 1024px max side for extreme aspect ratios) and scales the
     * radius by the same factor so blur strength stays consistent instead of doubling.
     */
    internal fun blurPlan(srcWidth: Int, srcHeight: Int, radiusIn: Int): BlurPlan {
        val sw = srcWidth.coerceAtLeast(1)
        val sh = srcHeight.coerceAtLeast(1)
        val radius = radiusIn.coerceIn(1, 32)
        val maxPixels = 512.0 * 512.0
        val areaScale = kotlin.math.sqrt(maxPixels / (sw.toDouble() * sh.toDouble())).toFloat()
        val sideScale = 1024f / max(sw, sh).toFloat()
        val baseScale = if (max(sw, sh) > 260) 0.5f else 1f
        val scale = min(baseScale, min(areaScale, sideScale)).coerceAtMost(1f)
        val w = (sw * scale).toInt().coerceAtLeast(2)
        val h = (sh * scale).toInt().coerceAtLeast(2)
        val r = (radius * scale).roundToInt().coerceIn(1, 32)
        return BlurPlan(w, h, r)
    }

    /** Fast downscaled O(N) StackBlur for frosted glass & blurred album-art backgrounds. */
    fun stackBlur(src: Bitmap, radiusIn: Int): Bitmap {
        if (src.isRecycled || src.width <= 0 || src.height <= 0) return src
        var intermediate: Bitmap? = null
        return try {
            val plan = blurPlan(src.width, src.height, radiusIn)
            val w = plan.width
            val h = plan.height
            val radius = plan.radius
            val working =
                if (w != src.width || h != src.height || src.config != Bitmap.Config.ARGB_8888) {
                    val scaled = Bitmap.createScaledBitmap(src, w, h, true)
                    if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable && scaled !== src) {
                        intermediate = scaled
                        scaled
                    } else {
                        val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
                        if (scaled !== src) scaled.recycle()
                        if (copy != null) intermediate = copy
                        copy
                    }
                } else {
                    src.copy(Bitmap.Config.ARGB_8888, true)?.also { intermediate = it }
                }
            // Bitmap.copy() can return null (e.g. OOM); fall back to src so callers never see a null bitmap.
            if (working == null) {
                intermediate?.recycle()
                intermediate = null
                return src
            }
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
            intermediate = null
            working
        } catch (e: Throwable) {
            // Includes OutOfMemoryError: recycle any temp and fall back to the source bitmap.
            intermediate?.recycle()
            src
        }
    }
}
