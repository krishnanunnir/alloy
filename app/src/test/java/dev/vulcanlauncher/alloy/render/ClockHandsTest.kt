package dev.vulcanlauncher.alloy.render

import kotlin.math.ceil
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockHandsTest {
    /** Mirrors the evenPx sizing inside CanvasRenderer.renderClockHandBitmaps. */
    private fun evenPx(v: Float, minVal: Int): Int {
        val n = ceil(v.toDouble()).toInt().coerceAtLeast(minVal)
        return if (n % 2 == 0) n else n + 1
    }

    @Test
    fun fitScaleIsOneWhenGeometryFitsTheCap() {
        assertEquals(1f, clockHandBitmapFitScale(100, 100), 0.0001f)
        assertEquals(1f, clockHandBitmapFitScale(512, 512), 0.0001f)
        assertEquals(1f, clockHandBitmapFitScale(512, 100), 0.0001f)
        assertEquals(1f, clockHandBitmapFitScale(100, 512), 0.0001f)
        // Degenerate sizes never divide by zero.
        assertEquals(1f, clockHandBitmapFitScale(0, 0), 0.0001f)
    }

    @Test
    fun fitScaleShrinksWhicheverSideExceedsTheCap() {
        assertEquals(0.5f, clockHandBitmapFitScale(100, 1024), 0.0001f)
        assertEquals(0.25f, clockHandBitmapFitScale(100, 2048), 0.0001f)
        assertEquals(0.5f, clockHandBitmapFitScale(1024, 100), 0.0001f)
        // Both sides over: the tighter constraint wins.
        assertEquals(0.25f, clockHandBitmapFitScale(1024, 2048), 0.0001f)
        // Custom cap.
        assertEquals(0.5f, clockHandBitmapFitScale(100, 1024, cap = 512), 0.0001f)
        assertEquals(0.25f, clockHandBitmapFitScale(100, 1024, cap = 256), 0.0001f)
    }

    @Test
    fun scaledGeometryNeverExceedsTheCap() {
        for (w in listOf(8, 100, 512, 1024, 4096)) {
            for (h in listOf(16, 300, 512, 1484, 8192)) {
                val s = clockHandBitmapFitScale(w, h)
                assertTrue("w=$w h=$h s=$s", w * s <= 512.001f)
                assertTrue("w=$w h=$h s=$s", h * s <= 512.001f)
            }
        }
    }

    @Test
    fun highDensityClockHandTipFitsAfterScaling() {
        // A 2000px clock (high-density large widget): uncapped hand bitmaps would need ~1484px,
        // far over the 512px cap. The fit scale must pull the tip inside the capped bitmap.
        val g = clockHandGeometry(side = 2000f, dp = 3f)
        val hands =
            listOf(
                Triple(g.hourLen, 0f, g.hourW),
                Triple(g.minuteLen, 0f, g.minuteW),
                Triple(g.secondLen, g.secondTail, g.secondW),
            )
        for ((len, tail, w) in hands) {
            val reach = max(max(len, tail), w * 0.5f) + w
            val neededW = evenPx(max(w, g.dotR * 2f) + 4f, 8)
            val neededH = evenPx(reach * 2f + 4f, 16)
            assertTrue("expected an over-cap hand for the large clock", neededH > 512)
            val s = clockHandBitmapFitScale(neededW, neededH)
            assertTrue("large clock must scale down", s < 1f)
            // Pivot sits at the capped bitmap centre (256, 256); tip and tail must stay inside.
            assertTrue("tip clipped: len=$len s=$s", len * s <= 256.001f)
            assertTrue("tail clipped: tail=$tail s=$s", 256f + tail * s <= 512.001f)
            assertTrue("width clipped: w=$w s=$s", w * s <= 256.001f)
        }
    }

    @Test
    fun smallClockHandsNeedNoScaling() {
        // A normal 144px clock: geometry fits the cap, so hands render at full size.
        val g = clockHandGeometry(side = 144f, dp = 3f)
        val reach = max(g.minuteLen, g.minuteW * 0.5f) + g.minuteW
        val neededW = evenPx(max(g.minuteW, g.dotR * 2f) + 4f, 8)
        val neededH = evenPx(reach * 2f + 4f, 16)
        assertTrue(neededH <= 512)
        assertEquals(1f, clockHandBitmapFitScale(neededW, neededH), 0.0001f)
    }

    @Test
    fun geometryGuardsNaNAndInfiniteInputs() {
        val g =
            clockHandGeometry(
                side = Float.NaN,
                dp = Float.POSITIVE_INFINITY,
                widthMul = Float.NaN,
                hourLenPct = Float.NaN,
                minuteLenPct = Float.POSITIVE_INFINITY,
                secondLenPct = Float.NEGATIVE_INFINITY,
            )
        assertTrue(g.hourLen.isFinite() && g.minuteLen.isFinite() && g.secondLen.isFinite())
        assertTrue(g.secondTail.isFinite() && g.hourW.isFinite() && g.minuteW.isFinite())
        assertTrue(g.secondW.isFinite() && g.dotR.isFinite())

        val fallback =
            clockHandGeometry(
                side = 100f,
                dp = 2f,
                widthMul = Float.NaN,
                hourLenPct = Float.NaN,
                minuteLenPct = Float.NaN,
                secondLenPct = Float.NaN,
            )
        val normal = clockHandGeometry(side = 100f, dp = 2f)
        assertEquals(normal, fallback)
    }
}
