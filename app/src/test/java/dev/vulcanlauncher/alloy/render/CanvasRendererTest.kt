package dev.vulcanlauncher.alloy.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasRendererTest {
    @Test
    fun dataImageSampleSizeIsOneAtOrUnderTheCap() {
        assertEquals(1, dataImageSampleSize(0))
        assertEquals(1, dataImageSampleSize(1))
        assertEquals(1, dataImageSampleSize(1024))
        assertEquals(1, dataImageSampleSize(2048))
    }

    @Test
    fun dataImageSampleSizeSamplesDownOverTheCap() {
        assertEquals(2, dataImageSampleSize(2049))
        assertEquals(2, dataImageSampleSize(3000))
        assertEquals(2, dataImageSampleSize(4096))
        assertEquals(2, dataImageSampleSize(4097))
        assertEquals(4, dataImageSampleSize(8192))
        assertEquals(64, dataImageSampleSize(100_000))
        assertEquals(512, dataImageSampleSize(1_000_000))
    }

    @Test
    fun dataImageSampleSizeClosesTheOffByOneThatAllowedDoubleTheCap() {
        // Regression: the old loop `while (maxSide / (s * 2) > 2048) s *= 2` stopped one doubling
        // early, so a 4096px image decoded at full size (s = 1) — up to 2x the 2048px cap per side.
        for (maxSide in 2049..4096) {
            assertTrue("maxSide=$maxSide decoded at full size", dataImageSampleSize(maxSide) >= 2)
        }
    }

    @Test
    fun dataImageSampleSizeKeepsDecodedSidesAtOrUnderTheCap() {
        for (maxSide in listOf(2049, 3000, 4096, 5000, 8192, 16384, 100_000, 1_000_000)) {
            val s = dataImageSampleSize(maxSide)
            assertTrue("maxSide=$maxSide s=$s", maxSide / s <= 2048)
            // Powers of two only: BitmapFactory rounds the sample size down to a power of two.
            assertTrue("maxSide=$maxSide s=$s not a power of two", s > 0 && (s and (s - 1)) == 0)
        }
    }

    @Test
    fun dataImageSampleSizeHonorsACustomCap() {
        assertEquals(1, dataImageSampleSize(1024, cap = 1024))
        assertEquals(2, dataImageSampleSize(2048, cap = 1024))
        assertEquals(4, dataImageSampleSize(4096, cap = 1024))
        assertEquals(16, dataImageSampleSize(10_000, cap = 1024))
    }

    private fun applyTextOnPath(t: FloatArray, x: Float, y: Float): Pair<Float, Float> {
        val nx = (x + t[0]) * t[2] + t[4]
        val ny = (y + t[1]) * t[3] + t[5]
        return nx to ny
    }

    @Test
    fun textOnPathTransformMapsBoundsExactToTargetRect() {
        val t = computeTextOnPathTransform(
            boundsLeft = 10f, boundsTop = 20f, boundsW = 50f, boundsH = 100f,
            rectLeft = 30f, rectTop = 40f, rectW = 200f, rectH = 50f,
        )!!
        val (x0, y0) = applyTextOnPath(t, 10f, 20f)
        val (x1, y1) = applyTextOnPath(t, 60f, 120f)
        assertEquals(30f, x0, 1e-3f)
        assertEquals(40f, y0, 1e-3f)
        assertEquals(230f, x1, 1e-3f)
        assertEquals(90f, y1, 1e-3f)
    }

    @Test
    fun textOnPathTransformCentersHorizontalPathAndRejectsDegenerateOrNaN() {
        val horiz = computeTextOnPathTransform(
            boundsLeft = 10f, boundsTop = 50f, boundsW = 100f, boundsH = 0f,
            rectLeft = 20f, rectTop = 40f, rectW = 200f, rectH = 100f,
        )!!
        val (x0, y0) = applyTextOnPath(horiz, 10f, 50f)
        val (x1, y1) = applyTextOnPath(horiz, 110f, 50f)
        assertEquals(20f, x0, 1e-3f)
        assertEquals(90f, y0, 1e-3f)
        assertEquals(220f, x1, 1e-3f)
        assertEquals(90f, y1, 1e-3f)

        assertEquals(null, computeTextOnPathTransform(0f, 0f, 0f, 0f, 0f, 0f, 100f, 50f))
        assertEquals(null, computeTextOnPathTransform(Float.NaN, 0f, 10f, 10f, 0f, 0f, 100f, 50f))
    }

    @Test
    fun nowrapAlignOffsetKeepsWideLayoutsAnchoredInsideRect() {
        val left = dev.vulcanlauncher.alloy.model.TextAlignMode.LEFT
        val center = dev.vulcanlauncher.alloy.model.TextAlignMode.CENTER
        val right = dev.vulcanlauncher.alloy.model.TextAlignMode.RIGHT
        assertEquals(0f, nowrapAlignOffsetX(200f, 10_000f, left), 1e-3f)
        assertEquals(-4900f, nowrapAlignOffsetX(200f, 10_000f, center), 1e-3f)
        assertEquals(-9800f, nowrapAlignOffsetX(200f, 10_000f, right), 1e-3f)
        assertEquals(0f, nowrapAlignOffsetX(200f, 200f, center), 1e-3f)
        assertEquals(0f, nowrapAlignOffsetX(200f, Float.NaN, right), 1e-3f)
    }
}
