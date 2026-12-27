package dev.vulcanlauncher.alloy.render

import dev.vulcanlauncher.alloy.host.effectiveSceneFps
import dev.vulcanlauncher.alloy.host.sceneHeavyEffectsEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Pure-JVM tests for the Wave 2B native Skia rendering helpers (no Android framework calls):
 * font variation settings formatting, superellipse sampling, auto-fit text sizing math,
 * boolean-op normalization, and wallpaper/dream effective FPS + battery-mode gating.
 */
class CanvasGraphicsExpansionTest {

    // --- Font variation settings (TextLayer.fontAxes) ---

    @Test
    fun fontVariationSettingsNullWhenNoAxes() {
        assertNull(buildFontVariationSettings(emptyMap(), 400))
    }

    @Test
    fun fontVariationSettingsMergesWeightWhenWghtMissing() {
        val s = buildFontVariationSettings(linkedMapOf("wdth" to 115f, "slnt" to -8f), 700)
        assertEquals("'wght' 700, 'wdth' 115, 'slnt' -8", s)
    }

    @Test
    fun fontVariationSettingsKeepsExplicitWght() {
        val s = buildFontVariationSettings(linkedMapOf("wght" to 300f), 700)
        assertEquals("'wght' 300", s)
    }

    @Test
    fun fontVariationSettingsClampsWeightInto100s() {
        val s = buildFontVariationSettings(linkedMapOf("wdth" to 100f), 1000)
        assertEquals("'wght' 900, 'wdth' 100", s)
    }

    @Test
    fun fontVariationSettingsDropsInvalidAxes() {
        val s =
            buildFontVariationSettings(
                linkedMapOf("" to 1f, "toolongtag" to 2f, "wdth" to Float.NaN, "slnt" to -8f),
                400,
            )
        assertEquals("'wght' 400, 'slnt' -8", s)
    }

    @Test
    fun formatAxisValueOmitsTrailingZeroDecimal() {
        assertEquals("700", formatAxisValue(700f))
        assertEquals("-8", formatAxisValue(-8f))
        assertEquals("0", formatAxisValue(0f))
        assertEquals("115.5", formatAxisValue(115.5f))
    }

    // --- Superellipse sampling (ShapeLayer.superellipseExp) ---

    @Test
    fun superellipsePointCountMatchesSamples() {
        assertEquals(128, superellipsePoints(10f, 20f, 4f, 64).size)
    }

    @Test
    fun superellipseStartsAtTopCenter() {
        val pts = superellipsePoints(10f, 20f, 4f, 64)
        assertEquals(0f, pts[0], 1e-4f)
        assertEquals(-20f, pts[1], 1e-3f)
    }

    @Test
    fun superellipseN2IsAnEllipse() {
        val pts = superellipsePoints(10f, 20f, 2f, 64)
        for (i in pts.indices step 2) {
            val x = pts[i] / 10f
            val y = pts[i + 1] / 20f
            assertEquals(1f, x * x + y * y, 1e-3f)
        }
    }

    @Test
    fun superellipseSatisfiesEquationForN4() {
        val pts = superellipsePoints(10f, 20f, 4f, 64)
        for (i in pts.indices step 2) {
            val x = abs(pts[i] / 10f)
            val y = abs(pts[i + 1] / 20f)
            assertEquals(1f, x * x * x * x + y * y * y * y, 1e-3f)
        }
    }

    @Test
    fun superellipseClampsExpInto1To12() {
        // n = 99 clamps to 12: |x/a|^12 + |y/b|^12 == 1
        val pts = superellipsePoints(10f, 10f, 99f, 64)
        for (i in pts.indices step 2) {
            val x = abs(pts[i] / 10f).toDouble()
            val y = abs(pts[i + 1] / 10f).toDouble()
            assertEquals(1.0, Math.pow(x, 12.0) + Math.pow(y, 12.0), 1e-2)
        }
        // n = 0 clamps to 1: |x/a| + |y/b| == 1 (a diamond)
        val diamond = superellipsePoints(10f, 10f, 0f, 64)
        for (i in diamond.indices step 2) {
            assertEquals(1f, abs(diamond[i] / 10f) + abs(diamond[i + 1] / 10f), 1e-3f)
        }
    }

    @Test
    fun superellipseNaNExpFallsBackToDefaultWithoutNaNCoords() {
        // A NaN exponent must never emit NaN path coords (native Skia crashes on them);
        // it falls back to the default n=4 superellipse instead.
        val pts = superellipsePoints(10f, 20f, Float.NaN, 64)
        for (p in pts) {
            assertTrue("NaN exponent produced a non-finite coord", p.isFinite())
        }
        val reference = superellipsePoints(10f, 20f, 4f, 64)
        for (i in pts.indices) {
            assertEquals(reference[i], pts[i], 1e-4f)
        }
        val inf = superellipsePoints(10f, 20f, Float.POSITIVE_INFINITY, 64)
        for (p in inf) {
            assertTrue("infinite exponent produced a non-finite coord", p.isFinite())
        }
    }

    // --- Auto-fit text sizing (TextLayer.minSizeSp/maxSizeSp/fitWidth) ---

    @Test
    fun autoFitReturnsMaxWhenEverythingFits() {
        val r = autoFitTextSizeSp({ sp -> sp * 2f }, boxWidthPx = 1000f, minSp = 6f, maxSp = 20f, startSp = 12f)
        assertEquals(20f, r, 1e-4f)
    }

    @Test
    fun autoFitShrinksToLargestFittingSize() {
        // 10px of width per sp, 100px box -> largest fitting size is exactly 10sp.
        val r = autoFitTextSizeSp({ sp -> sp * 10f }, boxWidthPx = 100f, minSp = 6f, maxSp = 20f, startSp = 16f)
        assertEquals(10f, r, 0.05f)
        assertTrue("fitted size must fit", r * 10f <= 100f)
    }

    @Test
    fun autoFitGrowsTowardMaxWhenStartAlreadyFits() {
        // 4px per sp, 100px box, range [10,30] -> largest fitting size is exactly 25sp.
        val r = autoFitTextSizeSp({ sp -> sp * 4f }, boxWidthPx = 100f, minSp = 6f, maxSp = 30f, startSp = 10f)
        assertEquals(25f, r, 0.05f)
    }

    @Test
    fun autoFitFallsBackToMinWhenNothingFits() {
        val r = autoFitTextSizeSp({ sp -> sp * 100f }, boxWidthPx = 10f, minSp = 6f, maxSp = 20f, startSp = 16f)
        assertEquals(6f, r, 1e-4f)
    }

    @Test
    fun autoFitClampsStartIntoRangeAndHandlesNonPositiveBox() {
        val r = autoFitTextSizeSp({ sp -> sp }, boxWidthPx = 0f, minSp = 6f, maxSp = 20f, startSp = 99f)
        assertEquals(20f, r, 1e-4f)
        val r2 = autoFitTextSizeSp({ sp -> sp }, boxWidthPx = 0f, minSp = 6f, maxSp = 20f, startSp = 1f)
        assertEquals(6f, r2, 1e-4f)
    }

    // --- Boolean path op normalization (PathLayer.booleanOp) ---

    @Test
    fun normalizeBooleanOpMapsKnownOps() {
        assertEquals("union", normalizeBooleanOp("union"))
        assertEquals("difference", normalizeBooleanOp(" DIFFERENCE "))
        assertEquals("difference", normalizeBooleanOp("subtract"))
        assertEquals("intersect", normalizeBooleanOp("intersect"))
        assertEquals("xor", normalizeBooleanOp("Xor"))
        assertEquals("", normalizeBooleanOp(""))
        assertEquals("", normalizeBooleanOp("bogus"))
    }

    // --- Wallpaper/Dream effective FPS (SceneConfig.targetFps + batteryMode) ---

    @Test
    fun ecoCapsFpsAt15RegardlessOfPowerSave() {
        assertEquals(15, effectiveSceneFps(60, "eco", false))
        assertEquals(15, effectiveSceneFps(30, "eco", true))
        assertEquals(10, effectiveSceneFps(10, "eco", false))
    }

    @Test
    fun autoDropsTo15UnderBatterySaver() {
        assertEquals(15, effectiveSceneFps(60, "auto", true))
        assertEquals(15, effectiveSceneFps(20, "auto", true))
        assertEquals(45, effectiveSceneFps(45, "auto", false))
    }

    @Test
    fun fullRespectsTargetFpsUpTo60WhenNotInBatterySaver() {
        assertEquals(60, effectiveSceneFps(60, "full", false))
        assertEquals(60, effectiveSceneFps(75, "full", false))
        assertEquals(10, effectiveSceneFps(5, "full", false))
        assertEquals(15, effectiveSceneFps(60, "full", true))
    }

    @Test
    fun unknownBatteryModeBehavesLikeAuto() {
        assertEquals(15, effectiveSceneFps(60, "bogus", true))
        assertEquals(30, effectiveSceneFps(30, "bogus", false))
    }

    // --- Heavy continuous effects gating (shaders/gyro) ---

    @Test
    fun ecoAlwaysDisablesHeavyEffects() {
        assertFalse(sceneHeavyEffectsEnabled("eco", false))
        assertFalse(sceneHeavyEffectsEnabled("eco", true))
    }

    @Test
    fun autoAndFullDisableHeavyEffectsOnlyInBatterySaver() {
        assertTrue(sceneHeavyEffectsEnabled("auto", false))
        assertFalse(sceneHeavyEffectsEnabled("auto", true))
        assertTrue(sceneHeavyEffectsEnabled("full", false))
        assertFalse(sceneHeavyEffectsEnabled("full", true))
    }
}
