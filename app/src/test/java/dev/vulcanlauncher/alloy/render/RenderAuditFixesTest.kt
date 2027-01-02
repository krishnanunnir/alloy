package dev.vulcanlauncher.alloy.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderAuditFixesTest {
    @Test
    fun paddedInnerRectClampsToPositiveSizeWhenPadExceedsHalfSlot() {
        val r = paddedInnerRectBounds(0f, 0f, 24f, 24f, 16f)
        assertEquals(16f, r[0], 0f)
        assertEquals(16f, r[1], 0f)
        assertTrue("right ${r[2]} must be at least left+1", r[2] >= r[0] + 1f)
        assertTrue("bottom ${r[3]} must be at least top+1", r[3] >= r[1] + 1f)
        assertTrue("width must be positive", r[2] - r[0] >= 1f)
        assertTrue("height must be positive", r[3] - r[1] >= 1f)
    }

    @Test
    fun paddedInnerRectPreservesNormalPadding() {
        val r = paddedInnerRectBounds(10f, 20f, 110f, 80f, 4f)
        assertEquals(14f, r[0], 0f)
        assertEquals(24f, r[1], 0f)
        assertEquals(106f, r[2], 0f)
        assertEquals(76f, r[3], 0f)
    }

    @Test
    fun blurPlanCapsPixelsAndScalesRadiusProportionally() {
        val small = ImageFx.blurPlan(300, 300, 6)
        assertEquals(150, small.width)
        assertEquals(150, small.height)
        assertEquals(3, small.radius)

        val large = ImageFx.blurPlan(2160, 3840, 32)
        assertTrue("w*h=${large.width * large.height}", large.width.toLong() * large.height <= 512L * 512L)
        assertTrue("radius=${large.radius}", large.radius in 1..32)
        assertTrue("radius must scale down with resolution", large.radius < 32)

        val huge = ImageFx.blurPlan(10_000, 10_000, 8)
        assertTrue("w*h=${huge.width * huge.height}", huge.width.toLong() * huge.height <= 512L * 512L)
        assertTrue("radius=${huge.radius}", huge.radius in 1..32)

        val skinny = ImageFx.blurPlan(100_000, 1, 8)
        assertTrue("w*h=${skinny.width * skinny.height}", skinny.width.toLong() * skinny.height <= 512L * 512L)
        assertTrue("radius=${skinny.radius}", skinny.radius in 1..32)
    }

    @Test
    fun blurPlanClampsRadiusAndTinyInputs() {
        val tiny = ImageFx.blurPlan(1, 1, 100)
        assertTrue(tiny.width >= 2 && tiny.height >= 2)
        assertEquals(32, tiny.radius)
        assertTrue(tiny.width.toLong() * tiny.height <= 512L * 512L)
    }
}
