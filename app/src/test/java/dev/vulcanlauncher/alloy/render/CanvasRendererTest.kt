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
}
