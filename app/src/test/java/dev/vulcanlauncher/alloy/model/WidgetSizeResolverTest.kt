package dev.vulcanlauncher.alloy.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSizeResolverTest {
    @Test
    fun resolveCurrentSizeUsesOrientationBoundsWithoutOptionSizes() {
        val portrait =
            WidgetSizeResolver.resolveCurrentSize(
                minW = 280,
                maxW = 540,
                minH = 180,
                maxH = 260,
                optionSizes = emptyList(),
                isLandscape = false,
                fallbackW = 336f,
                fallbackH = 168f,
            )
        assertEquals(WidgetSizeDp(280f, 260f), portrait)

        val landscape =
            WidgetSizeResolver.resolveCurrentSize(
                minW = 280,
                maxW = 540,
                minH = 180,
                maxH = 260,
                optionSizes = emptyList(),
                isLandscape = true,
                fallbackW = 336f,
                fallbackH = 168f,
            )
        assertEquals(WidgetSizeDp(540f, 180f), landscape)
    }

    @Test
    fun resolveCurrentSizePicksOrientationMatchFromOptionSizes() {
        val sizes = listOf(WidgetSizeDp(320f, 220f), WidgetSizeDp(560f, 170f))
        val portrait =
            WidgetSizeResolver.resolveCurrentSize(
                minW = 0,
                maxW = 0,
                minH = 0,
                maxH = 0,
                optionSizes = sizes,
                isLandscape = false,
                fallbackW = 336f,
                fallbackH = 168f,
            )
        assertEquals(WidgetSizeDp(320f, 220f), portrait)

        val landscape =
            WidgetSizeResolver.resolveCurrentSize(
                minW = 0,
                maxW = 0,
                minH = 0,
                maxH = 0,
                optionSizes = sizes,
                isLandscape = true,
                fallbackW = 336f,
                fallbackH = 168f,
            )
        assertEquals(WidgetSizeDp(560f, 170f), landscape)
    }

    @Test
    fun resolveSynthesizedBoundsVariantsProducesPortraitAndLandscapeOnTablets() {
        val variants =
            WidgetSizeResolver.resolveSynthesizedBoundsVariants(
                minW = 300,
                maxW = 620,
                minH = 200,
                maxH = 280,
            )
        assertEquals(listOf(WidgetSizeDp(300f, 280f), WidgetSizeDp(620f, 200f)), variants)

        // Identical bounds collapse to empty so caller uses a single RemoteViews.
        val same =
            WidgetSizeResolver.resolveSynthesizedBoundsVariants(
                minW = 340,
                maxW = 340,
                minH = 170,
                maxH = 170,
            )
        assertTrue(same.isEmpty())
    }

    @Test
    fun clampSizeAllowsWideTabletWidgetsUpTo1200Dp() {
        assertEquals(WidgetSizeDp(1100f, 480f), WidgetSizeResolver.clampSize(1100f, 480f))
        assertEquals(WidgetSizeDp(1200f, 1200f), WidgetSizeResolver.clampSize(1600f, 1500f))
        assertEquals(WidgetSizeDp(48f, 40f), WidgetSizeResolver.clampSize(10f, 10f))
    }

    @Test
    fun computeViewportScalesUpUniformlyOnLargeTabletCells() {
        val vp =
            WidgetSizeResolver.computeViewport(
                scaleMode = ScaleMode.FIT,
                designWidthDp = 336f,
                designHeightDp = 168f,
                widthDp = 672f,
                heightDp = 336f,
                userScale = 1f,
                fillWidth = false,
            )
        assertEquals(2.0f, vp.scaleX, 0.001f)
        assertEquals(2.0f, vp.scaleY, 0.001f)
        assertEquals(0f, vp.offsetX, 0.001f)
        assertEquals(0f, vp.offsetY, 0.001f)
    }

    @Test
    fun computeViewportFillWidthNeverClipsVerticallyOnShortWideCells() {
        // 4x1 widget (336x92) in a wide/short slot (420x74): fills full 420dp width without exceeding 74dp height.
        val vp =
            WidgetSizeResolver.computeViewport(
                scaleMode = ScaleMode.FIT,
                designWidthDp = 336f,
                designHeightDp = 92f,
                widthDp = 420f,
                heightDp = 74f,
                userScale = 1f,
                fillWidth = true,
            )
        assertEquals(420f, vp.logicalW * vp.scaleX, 0.01f)
        assertEquals(74f, vp.logicalH * vp.scaleY, 0.01f)
        assertEquals(0f, vp.offsetX, 0.01f)
        assertEquals(0f, vp.offsetY, 0.01f)
    }

    @Test
    fun computeViewportSupportsUserScaleUpTo200Pct() {
        val vp =
            WidgetSizeResolver.computeViewport(
                scaleMode = ScaleMode.FIT,
                designWidthDp = 336f,
                designHeightDp = 168f,
                widthDp = 336f,
                heightDp = 168f,
                userScale = 2.0f,
                fillWidth = false,
            )
        assertEquals(2.0f, vp.scaleX, 0.001f)
        assertEquals(2.0f, vp.scaleY, 0.001f)

        val clamped =
            WidgetSizeResolver.computeViewport(
                scaleMode = ScaleMode.FIT,
                designWidthDp = 336f,
                designHeightDp = 168f,
                widthDp = 336f,
                heightDp = 168f,
                userScale = 3.5f,
                fillWidth = false,
            )
        assertEquals(2.0f, clamped.scaleX, 0.001f)
    }
}
