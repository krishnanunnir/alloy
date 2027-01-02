package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.SceneSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LayoutAnimVizModelTest {

    // ========== matchesWhenSizeQuery tests ==========

    @Test
    fun matchesWhenSizeQuery_emptyString_alwaysTrue() {
        assertTrue(matchesWhenSizeQuery("", 200f, 100f))
        assertTrue(matchesWhenSizeQuery("  ", 200f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_compactKeyword() {
        assertTrue(matchesWhenSizeQuery("compact", 200f, 100f))
        assertTrue(matchesWhenSizeQuery("compact", 209f, 100f))
        assertFalse(matchesWhenSizeQuery("compact", 210f, 100f))
        assertFalse(matchesWhenSizeQuery("compact", 500f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_wideKeyword() {
        assertFalse(matchesWhenSizeQuery("wide", 200f, 100f))
        assertTrue(matchesWhenSizeQuery("wide", 210f, 100f))
        assertTrue(matchesWhenSizeQuery("wide", 250f, 100f))
        // wide excludes large (>=260w && >=220h)
        assertFalse(matchesWhenSizeQuery("wide", 300f, 300f))
        assertTrue(matchesWhenSizeQuery("wide", 300f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_tallKeyword() {
        assertTrue(matchesWhenSizeQuery("tall", 200f, 220f))
        assertTrue(matchesWhenSizeQuery("tall", 200f, 300f))
        assertFalse(matchesWhenSizeQuery("tall", 300f, 219f))
        assertFalse(matchesWhenSizeQuery("tall", 200f, 200f))
    }

    @Test
    fun matchesWhenSizeQuery_largeKeyword() {
        assertTrue(matchesWhenSizeQuery("large", 260f, 220f))
        assertTrue(matchesWhenSizeQuery("large", 500f, 500f))
        assertTrue(matchesWhenSizeQuery("large", 300f, 300f))
        assertFalse(matchesWhenSizeQuery("large", 259f, 220f))
        assertFalse(matchesWhenSizeQuery("large", 260f, 219f))
        assertFalse(matchesWhenSizeQuery("large", 400f, 100f))
        assertFalse(matchesWhenSizeQuery("large", 100f, 400f))
    }

    @Test
    fun matchesWhenSizeQuery_negation() {
        assertTrue(matchesWhenSizeQuery("!compact", 300f, 100f))
        assertFalse(matchesWhenSizeQuery("!compact", 200f, 100f))
        assertTrue(matchesWhenSizeQuery("!wide", 200f, 100f))
        assertFalse(matchesWhenSizeQuery("!wide", 250f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_numericWidthGte() {
        assertTrue(matchesWhenSizeQuery("w>=280", 280f, 100f))
        assertTrue(matchesWhenSizeQuery("w>=280", 300f, 100f))
        assertFalse(matchesWhenSizeQuery("w>=280", 279f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_numericWidthGt() {
        assertFalse(matchesWhenSizeQuery("w>200", 200f, 100f))
        assertTrue(matchesWhenSizeQuery("w>200", 201f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_numericWidthLte() {
        assertTrue(matchesWhenSizeQuery("w<=180", 180f, 100f))
        assertTrue(matchesWhenSizeQuery("w<=180", 150f, 100f))
        assertFalse(matchesWhenSizeQuery("w<=180", 181f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_numericWidthLt() {
        assertTrue(matchesWhenSizeQuery("w<160", 159f, 100f))
        assertFalse(matchesWhenSizeQuery("w<160", 160f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_numericHeight() {
        assertTrue(matchesWhenSizeQuery("h>=150", 200f, 150f))
        assertTrue(matchesWhenSizeQuery("h>=150", 200f, 200f))
        assertFalse(matchesWhenSizeQuery("h>=150", 200f, 149f))
        assertTrue(matchesWhenSizeQuery("h<100", 200f, 99f))
        assertFalse(matchesWhenSizeQuery("h<100", 200f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_aspectRatio() {
        // aspect = width / height
        assertTrue(matchesWhenSizeQuery("aspect>=1.5", 300f, 200f)) // 1.5
        assertTrue(matchesWhenSizeQuery("aspect>=1.5", 400f, 200f)) // 2.0
        assertFalse(matchesWhenSizeQuery("aspect>=1.5", 200f, 200f)) // 1.0
        assertTrue(matchesWhenSizeQuery("ar<1.0", 100f, 200f)) // 0.5
        assertFalse(matchesWhenSizeQuery("ar<1.0", 200f, 200f)) // 1.0
        assertTrue(matchesWhenSizeQuery("ar<1.0", 199f, 200f)) // 0.995
    }

    @Test
    fun matchesWhenSizeQuery_andOperator() {
        assertTrue(matchesWhenSizeQuery("w>=280&h>=150", 300f, 200f))
        assertFalse(matchesWhenSizeQuery("w>=280&h>=150", 300f, 100f))
        assertFalse(matchesWhenSizeQuery("w>=280&h>=150", 200f, 200f))
        assertTrue(matchesWhenSizeQuery("compact&w<200", 150f, 100f))
        assertFalse(matchesWhenSizeQuery("compact&w<200", 250f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_orOperator() {
        assertTrue(matchesWhenSizeQuery("w>=400,h>=300", 500f, 100f))
        assertTrue(matchesWhenSizeQuery("w>=400,h>=300", 100f, 400f))
        assertFalse(matchesWhenSizeQuery("w>=400,h>=300", 200f, 200f))
        assertTrue(matchesWhenSizeQuery("compact,wide", 200f, 100f)) // compact matches
        assertTrue(matchesWhenSizeQuery("compact,wide", 300f, 100f)) // wide matches
    }

    @Test
    fun matchesWhenSizeQuery_combinedAndOr() {
        // (w>=280 & h>=150) OR (w<160)
        assertTrue(matchesWhenSizeQuery("w>=280&h>=150,w<160", 300f, 200f))
        assertTrue(matchesWhenSizeQuery("w>=280&h>=150,w<160", 100f, 100f))
        assertFalse(matchesWhenSizeQuery("w>=280&h>=150,w<160", 200f, 100f))
    }

    @Test
    fun matchesWhenSizeQuery_negationWithNumeric() {
        assertTrue(matchesWhenSizeQuery("!w>=280", 200f, 100f))
        assertFalse(matchesWhenSizeQuery("!w>=280", 300f, 100f))
    }

    // ========== solveCubicBezier tests ==========

    @Test
    fun solveCubicBezier_endpoints() {
        assertEquals(0f, AnimationEvaluator.solveCubicBezier(0f, 0.25f, 0.1f, 0.25f, 1f), 1e-4f)
        assertEquals(1f, AnimationEvaluator.solveCubicBezier(1f, 0.25f, 0.1f, 0.25f, 1f), 1e-4f)
    }

    @Test
    fun solveCubicBezier_linearWhenControlPointsMatch() {
        // When x1==y1 and x2==y2, the curve is linear
        assertEquals(0.5f, AnimationEvaluator.solveCubicBezier(0.5f, 0.5f, 0.5f, 0.5f, 0.5f), 1e-4f)
        assertEquals(0.25f, AnimationEvaluator.solveCubicBezier(0.25f, 0.3f, 0.3f, 0.7f, 0.7f), 1e-4f)
    }

    @Test
    fun solveCubicBezier_easeInOut() {
        // Classic ease-in-out: (0.42, 0, 0.58, 1)
        val mid = AnimationEvaluator.solveCubicBezier(0.5f, 0.42f, 0f, 0.58f, 1f)
        assertEquals(0.5f, mid, 0.05f) // Should be near 0.5 at midpoint
        // Monotonicity: y should increase as x increases
        var prev = 0f
        for (i in 1..10) {
            val x = i / 10f
            val y = AnimationEvaluator.solveCubicBezier(x, 0.42f, 0f, 0.58f, 1f)
            assertTrue("y($x)=$y should be >= prev=$prev", y >= prev - 1e-4f)
            prev = y
        }
    }

    @Test
    fun solveCubicBezier_monotonicity() {
        var prev = -1f
        for (i in 0..20) {
            val x = i / 20f
            val y = AnimationEvaluator.solveCubicBezier(x, 0.25f, 0.1f, 0.25f, 1f)
            assertTrue("y($x)=$y should be >= prev=$prev", y >= prev - 1e-4f)
            assertTrue("y($x)=$y should be in [0,1]", y >= 0f && y <= 1f)
            prev = y
        }
    }

    @Test
    fun solveCubicBezier_clampsInput() {
        assertEquals(0f, AnimationEvaluator.solveCubicBezier(-0.5f, 0.25f, 0.1f, 0.25f, 1f), 1e-4f)
        assertEquals(1f, AnimationEvaluator.solveCubicBezier(1.5f, 0.25f, 0.1f, 0.25f, 1f), 1e-4f)
    }

    // ========== evalSpring tests ==========

    @Test
    fun evalSpring_endpoints() {
        assertEquals(0f, AnimationEvaluator.evalSpring(0f, 180f, 18f), 1e-4f)
        assertEquals(1f, AnimationEvaluator.evalSpring(1f, 180f, 18f), 1e-4f)
        assertEquals(0f, AnimationEvaluator.evalSpring(-0.5f, 180f, 18f), 1e-4f)
        assertEquals(1f, AnimationEvaluator.evalSpring(1.5f, 180f, 18f), 1e-4f)
    }

    @Test
    fun evalSpring_underdampedOvershoots() {
        // Low damping = underdamped = overshoots past 1.0
        val stiffness = 180f
        val damping = 5f // zeta = 5 / (2 * sqrt(180)) ≈ 0.186 < 1
        var maxVal = 0f
        for (i in 0..100) {
            val t = i / 100f
            val v = AnimationEvaluator.evalSpring(t, stiffness, damping)
            if (v > maxVal) maxVal = v
        }
        assertTrue("Underdamped spring should overshoot past 1.0, got max=$maxVal", maxVal > 1.0f)
    }

    @Test
    fun evalSpring_criticallyDampedNoOvershoot() {
        // zeta = 1: damping = 2 * sqrt(stiffness)
        val stiffness = 100f
        val damping = 2f * kotlin.math.sqrt(100f) // = 20, zeta = 1
        for (i in 0..100) {
            val t = i / 100f
            val v = AnimationEvaluator.evalSpring(t, stiffness, damping)
            assertTrue("Critically damped should not exceed 1.0, got $v at t=$t", v <= 1.01f)
        }
    }

    @Test
    fun evalSpring_overdampedNoOvershoot() {
        // High damping = overdamped = slow approach without overshoot
        val stiffness = 100f
        val damping = 50f // zeta = 50 / (2 * 10) = 2.5 > 1
        for (i in 0..100) {
            val t = i / 100f
            val v = AnimationEvaluator.evalSpring(t, stiffness, damping)
            assertTrue("Overdamped should not exceed 1.0, got $v at t=$t", v <= 1.01f)
        }
    }

    @Test
    fun evalSpring_monotonicForHighDamping() {
        val stiffness = 100f
        val damping = 50f
        var prev = -1f
        for (i in 0..50) {
            val t = i / 50f
            val v = AnimationEvaluator.evalSpring(t, stiffness, damping)
            assertTrue("Overdamped spring should be monotonic, got $v < $prev at t=$t", v >= prev - 1e-4f)
            prev = v
        }
    }

    // ========== applyEase with spec tests ==========

    @Test
    fun applyEase_cubicBezierDispatch() {
        val spec = AnimationSpec(
            ease = AnimEase.CUBIC_BEZIER,
            bezier = listOf(0.42f, 0f, 0.58f, 1f),
        )
        val result = AnimationEvaluator.applyEase(0.5f, spec)
        assertTrue("Cubic bezier result should be in [0,1], got $result", result >= 0f && result <= 1f)
        // Endpoints
        assertEquals(0f, AnimationEvaluator.applyEase(0f, spec), 1e-4f)
        assertEquals(1f, AnimationEvaluator.applyEase(1f, spec), 1e-4f)
    }

    @Test
    fun applyEase_cubicBezierEmptyFallsBack() {
        val spec = AnimationSpec(ease = AnimEase.CUBIC_BEZIER, bezier = emptyList())
        // Should fall back to NORMAL ease
        val result = AnimationEvaluator.applyEase(0.5f, spec)
        val expected = AnimationEvaluator.applyEase(0.5f, AnimEase.NORMAL)
        assertEquals(expected, result, 1e-4f)
    }

    @Test
    fun applyEase_springDispatch() {
        val spec = AnimationSpec(
            ease = AnimEase.SPRING,
            springStiffness = 180f,
            springDamping = 18f,
        )
        val result = AnimationEvaluator.applyEase(0.5f, spec)
        assertTrue("Spring result should be in valid range, got $result", result >= 0f)
        assertEquals(0f, AnimationEvaluator.applyEase(0f, spec), 1e-4f)
        assertEquals(1f, AnimationEvaluator.applyEase(1f, spec), 1e-4f)
    }

    @Test
    fun applyEase_backwardsCompatible() {
        // Old applyEase(t, ease) should still work
        assertEquals(0.5f, AnimationEvaluator.applyEase(0.5f, AnimEase.STRAIGHT), 1e-4f)
        assertEquals(0f, AnimationEvaluator.applyEase(0f, AnimEase.NORMAL), 1e-4f)
        assertEquals(1f, AnimationEvaluator.applyEase(1f, AnimEase.NORMAL), 1e-4f)
    }

    // ========== AnimationEvaluator AUDIO trigger tests ==========

    @Test
    fun evaluate_audioTrigger_peak() {
        val ctx = FormulaContext(
            audioFft = listOf(0.1f, 0.5f, 0.8f, 0.3f, 0.2f, 0.9f, 0.4f, 0.1f),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.AUDIO,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "peak",
            ease = AnimEase.STRAIGHT,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // peak should be the max value in the FFT (0.9)
        assertTrue("Audio peak should produce non-zero delta", delta.dxDp > 0f || delta.dyDp > 0f)
    }

    @Test
    fun evaluate_audioTrigger_bass() {
        val ctx = FormulaContext(
            audioFft = listOf(0.8f, 0.7f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f, 0.1f),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.AUDIO,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "bass",
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertTrue("Audio bass should produce non-zero delta", delta.dxDp > 0f)
    }

    @Test
    fun evaluate_audioTrigger_fallbackToSceneAudioLevel() {
        val ctx = FormulaContext(
            audioFft = emptyList(),
            scene = SceneSnapshot(audioLevel = 0.7f),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.AUDIO,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "unknown_band",
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertTrue("Audio fallback should use scene.audioLevel", delta.dxDp > 0f)
    }

    @Test
    fun evaluate_audioTrigger_emptyFftAndNoScene() {
        val ctx = FormulaContext(audioFft = emptyList(), scene = SceneSnapshot(audioLevel = 0f))
        val spec = AnimationSpec(
            trigger = AnimTrigger.AUDIO,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "bass",
            ease = AnimEase.STRAIGHT,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertEquals(0f, delta.dxDp, 1e-4f)
        assertEquals(0f, delta.dyDp, 1e-4f)
    }

    // ========== AnimationEvaluator TIME trigger tests ==========

    @Test
    fun evaluate_timeTrigger_second() {
        val nowMs = 30_000L // 30 seconds into the minute
        val ctx = FormulaContext(nowMs = nowMs)
        val spec = AnimationSpec(
            trigger = AnimTrigger.TIME,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "second",
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // 30000 % 60000 = 30000, / 60000 = 0.5
        assertEquals(50f, delta.dxDp, 1f)
    }

    @Test
    fun evaluate_timeTrigger_minute() {
        val nowMs = 1_800_000L // 30 minutes into the hour
        val ctx = FormulaContext(nowMs = nowMs)
        val spec = AnimationSpec(
            trigger = AnimTrigger.TIME,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "minute",
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // 1800000 % 3600000 = 1800000, / 3600000 = 0.5
        assertEquals(50f, delta.dxDp, 1f)
    }

    @Test
    fun evaluate_timeTrigger_hour() {
        val nowMs = java.util.Calendar.getInstance().apply {
            clear()
            set(2027, java.util.Calendar.JANUARY, 1, 6, 0, 0) // 6 hours into local 12-hour cycle
        }.timeInMillis
        val ctx = FormulaContext(nowMs = nowMs)
        val spec = AnimationSpec(
            trigger = AnimTrigger.TIME,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "hour",
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // 06:00 local is halfway through the 12-hour cycle (0.5 * 100 = 50)
        assertEquals(50f, delta.dxDp, 1f)
    }

    @Test
    fun evaluate_timeTrigger_day() {
        val ctx = FormulaContext(nowMs = System.currentTimeMillis())
        val spec = AnimationSpec(
            trigger = AnimTrigger.TIME,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "day",
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // day phase should be in [0, 1], so dx should be in [0, 100]
        assertTrue("Day phase delta should be in [0, 100], got ${delta.dxDp}", delta.dxDp >= 0f && delta.dxDp <= 100f)
    }

    // ========== AnimationEvaluator EVENT trigger tests ==========

    @Test
    fun evaluate_eventTrigger_matchingEvent() {
        val eventMs = 1000L
        val nowMs = 1300L // 300ms after event
        val ctx = FormulaContext(
            nowMs = nowMs,
            scene = SceneSnapshot(lastEvent = "my_event", lastEventMs = eventMs),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.EVENT,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "my_event",
            durationMs = 600,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // elapsed = 300ms, dur = 600ms, progress = 0.5
        assertEquals(50f, delta.dxDp, 1f)
    }

    @Test
    fun evaluate_eventTrigger_nonMatchingEvent() {
        val ctx = FormulaContext(
            nowMs = 1300L,
            scene = SceneSnapshot(lastEvent = "other_event", lastEventMs = 1000L),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.EVENT,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "my_event",
            durationMs = 600,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertEquals(0f, delta.dxDp, 1e-4f)
    }

    @Test
    fun evaluate_eventTrigger_expiredEvent() {
        val ctx = FormulaContext(
            nowMs = 2000L, // 1000ms after event, duration is 600ms
            scene = SceneSnapshot(lastEvent = "my_event", lastEventMs = 1000L),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.EVENT,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "my_event",
            durationMs = 600,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertEquals(0f, delta.dxDp, 1e-4f)
    }

    @Test
    fun evaluate_eventTrigger_caseInsensitive() {
        val ctx = FormulaContext(
            nowMs = 1300L,
            scene = SceneSnapshot(lastEvent = "My_Event", lastEventMs = 1000L),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.EVENT,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "my_event",
            durationMs = 600,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertEquals(50f, delta.dxDp, 1f)
    }

    @Test
    fun evaluate_eventTrigger_noLastEventMs() {
        val ctx = FormulaContext(
            nowMs = 1300L,
            scene = SceneSnapshot(lastEvent = "my_event", lastEventMs = 0L),
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.EVENT,
            action = AnimAction.SCROLL,
            amount = 100f,
            globalName = "my_event",
            durationMs = 600,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        assertEquals(0f, delta.dxDp, 1e-4f)
    }

    // ========== repeatCount / alternate tests ==========

    @Test
    fun evaluate_loopWithRepeatCount_stopsAfterRepeats() {
        val dur = 1000L
        val spec = AnimationSpec(
            trigger = AnimTrigger.LOOP,
            action = AnimAction.SCROLL,
            amount = 100f,
            durationMs = dur.toInt(),
            repeatCount = 2, // 3 total iterations (0, 1, 2)
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        // At t=0 (start of first iteration)
        val ctx0 = FormulaContext(nowMs = 0L)
        val delta0 = AnimationEvaluator.evaluate(listOf(spec), ctx0)
        assertEquals(0f, delta0.dxDp, 1f)

        // At t=500 (middle of first iteration)
        val ctx1 = FormulaContext(nowMs = 500L)
        val delta1 = AnimationEvaluator.evaluate(listOf(spec), ctx1)
        assertEquals(50f, delta1.dxDp, 1f)

        // At t=2500 (middle of third iteration, index 2)
        val ctx2 = FormulaContext(nowMs = 2500L)
        val delta2 = AnimationEvaluator.evaluate(listOf(spec), ctx2)
        assertEquals(50f, delta2.dxDp, 1f)

        // At t=3500 (past the end of all repeats)
        val ctx3 = FormulaContext(nowMs = 3500L)
        val delta3 = AnimationEvaluator.evaluate(listOf(spec), ctx3)
        // Should clamp to the last frame of the last iteration
        assertTrue("After repeats exhausted, delta should be clamped", delta3.dxDp >= 0f)
    }

    @Test
    fun evaluate_loopWithAlternate_reversesDirection() {
        val dur = 1000L
        val spec = AnimationSpec(
            trigger = AnimTrigger.LOOP,
            action = AnimAction.SCROLL,
            amount = 100f,
            durationMs = dur.toInt(),
            repeatCount = 4,
            alternate = true,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        // First iteration (cycle 0): forward, at t=250 -> 0.25
        val ctx0 = FormulaContext(nowMs = 250L)
        val delta0 = AnimationEvaluator.evaluate(listOf(spec), ctx0)
        assertEquals(25f, delta0.dxDp, 1f)

        // Second iteration (cycle 1): reversed, at t=1250 -> phase=0.25, reversed -> 0.75
        val ctx1 = FormulaContext(nowMs = 1250L)
        val delta1 = AnimationEvaluator.evaluate(listOf(spec), ctx1)
        assertEquals(75f, delta1.dxDp, 1f)

        // Third iteration (cycle 2): forward again, at t=2250 -> 0.25
        val ctx2 = FormulaContext(nowMs = 2250L)
        val delta2 = AnimationEvaluator.evaluate(listOf(spec), ctx2)
        assertEquals(25f, delta2.dxDp, 1f)
    }

    @Test
    fun evaluate_loopReturnWithAlternate() {
        val dur = 1000L
        val spec = AnimationSpec(
            trigger = AnimTrigger.LOOP_RETURN,
            action = AnimAction.SCROLL,
            amount = 100f,
            durationMs = dur.toInt(),
            repeatCount = 2,
            alternate = true,
            ease = AnimEase.STRAIGHT,
            angleDeg = 0f,
        )
        // LOOP_RETURN uses cosine easing internally
        val ctx = FormulaContext(nowMs = 500L)
        val delta = AnimationEvaluator.evaluate(listOf(spec), ctx)
        // At phase=0.5, cos(π) = -1, so (1-(-1))*0.5 = 1.0
        assertEquals(100f, delta.dxDp, 1f)
    }

    // ========== Keyframe color and pathTrim interpolation tests ==========

    @Test
    fun evaluateKeyframes_colorInterpolation() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, color = "#FF0000"), // Red
            AnimKeyframe(pos = 100f, color = "#0000FF"), // Blue
        )
        // At 0%
        val delta0 = AnimationEvaluator.evaluateKeyframes(keyframes, 0f)
        assertNotNull(delta0.tintColor)
        assertEquals(0xFFFF0000.toInt(), delta0.tintColor)

        // At 100%
        val delta1 = AnimationEvaluator.evaluateKeyframes(keyframes, 1f)
        assertNotNull(delta1.tintColor)
        assertEquals(0xFF0000FF.toInt(), delta1.tintColor)

        // At 50% - should be purple-ish (128, 0, 128)
        val deltaMid = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        assertNotNull(deltaMid.tintColor)
        val c = deltaMid.tintColor!!
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        assertTrue("R should be around 128, got $r", abs(r - 128) <= 2)
        assertTrue("G should be around 0, got $g", abs(g) <= 2)
        assertTrue("B should be around 128, got $b", abs(b - 128) <= 2)
    }

    @Test
    fun evaluateKeyframes_colorInterpolationWithAlpha() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, color = "#80FF0000"), // Semi-transparent red
            AnimKeyframe(pos = 100f, color = "#80FF00FF"), // Semi-transparent magenta
        )
        val deltaMid = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        assertNotNull(deltaMid.tintColor)
        val c = deltaMid.tintColor!!
        val a = (c ushr 24) and 0xFF
        assertTrue("Alpha should be around 128, got $a", abs(a - 128) <= 2)
    }

    @Test
    fun evaluateKeyframes_noColorWhenNotParseable() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, color = "not_a_color"),
            AnimKeyframe(pos = 100f, color = "also_not"),
        )
        val delta = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        assertNull(delta.tintColor)
    }

    @Test
    fun evaluateKeyframes_singleColorSource() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, color = "#FF0000"),
            AnimKeyframe(pos = 100f, color = ""), // No color
        )
        val delta = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        // Should use the one parseable color
        assertNotNull(delta.tintColor)
        assertEquals(0xFFFF0000.toInt(), delta.tintColor)
    }

    @Test
    fun evaluateKeyframes_pathTrimInterpolation() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, pathTrim = 0f),
            AnimKeyframe(pos = 100f, pathTrim = 1f),
        )
        val delta0 = AnimationEvaluator.evaluateKeyframes(keyframes, 0f)
        assertEquals(0f, delta0.pathTrim, 1e-4f)

        val delta1 = AnimationEvaluator.evaluateKeyframes(keyframes, 1f)
        assertEquals(1f, delta1.pathTrim, 1e-4f)

        val deltaMid = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        assertEquals(0.5f, deltaMid.pathTrim, 1e-4f)
    }

    @Test
    fun evaluateKeyframes_pathTrimNegativeMeansUnset() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, pathTrim = -1f),
            AnimKeyframe(pos = 100f, pathTrim = -1f),
        )
        val delta = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        assertEquals(-1f, delta.pathTrim, 1e-4f)
    }

    @Test
    fun evaluateKeyframes_pathTrimPartialSet() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, pathTrim = 0.3f),
            AnimKeyframe(pos = 100f, pathTrim = -1f),
        )
        val delta = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        // Only one stop has a valid trim, use that one
        assertEquals(0.3f, delta.pathTrim, 1e-4f)
    }

    @Test
    fun evaluateKeyframes_combinedColorAndTrim() {
        val keyframes = listOf(
            AnimKeyframe(pos = 0f, color = "#000000", pathTrim = 0f, dxDp = 0f),
            AnimKeyframe(pos = 100f, color = "#FFFFFF", pathTrim = 1f, dxDp = 100f),
        )
        val delta = AnimationEvaluator.evaluateKeyframes(keyframes, 0.5f)
        assertNotNull(delta.tintColor)
        assertEquals(0.5f, delta.pathTrim, 1e-4f)
        assertEquals(50f, delta.dxDp, 1f)
    }

    // ========== AnimDelta.isIdentity tests ==========

    @Test
    fun animDelta_isIdentity_withDefaults() {
        assertTrue(AnimDelta().isIdentity)
    }

    @Test
    fun animDelta_isIdentity_withTintColor() {
        assertFalse(AnimDelta(tintColor = 0xFF0000FF.toInt()).isIdentity)
    }

    @Test
    fun animDelta_isIdentity_withPathTrim() {
        assertFalse(AnimDelta(pathTrim = 0.5f).isIdentity)
        assertTrue(AnimDelta(pathTrim = -1f).isIdentity)
    }

    // ========== hasContinuousAnimations / hasEventAnimations tests ==========

    @Test
    fun hasContinuousAnimations_detectsLoop() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.LOOP)),
            ),
        )
        assertTrue(AnimationEvaluator.hasContinuousAnimations(layer))
    }

    @Test
    fun hasContinuousAnimations_detectsAudio() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.AUDIO)),
            ),
        )
        assertTrue(AnimationEvaluator.hasContinuousAnimations(layer))
    }

    @Test
    fun hasContinuousAnimations_detectsTimeSecond() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.TIME, globalName = "second")),
            ),
        )
        assertTrue(AnimationEvaluator.hasContinuousAnimations(layer))
    }

    @Test
    fun hasContinuousAnimations_ignoresTimeMinute() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.TIME, globalName = "minute")),
            ),
        )
        assertFalse(AnimationEvaluator.hasContinuousAnimations(layer))
    }

    @Test
    fun hasContinuousAnimations_ignoresOneShotTriggers() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.UNLOCK)),
            ),
        )
        assertFalse(AnimationEvaluator.hasContinuousAnimations(layer))
    }

    @Test
    fun hasEventAnimations_detectsEvent() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.EVENT)),
            ),
        )
        assertTrue(AnimationEvaluator.hasEventAnimations(layer))
    }

    @Test
    fun hasEventAnimations_ignoresOtherTriggers() {
        val layer = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.LOOP)),
            ),
        )
        assertFalse(AnimationEvaluator.hasEventAnimations(layer))
    }

    @Test
    fun hasEventAnimations_recursiveInChildren() {
        val child = WidgetLayer.TextLayer(
            transform = LayerTransform(
                animations = listOf(AnimationSpec(trigger = AnimTrigger.EVENT)),
            ),
        )
        val parent = WidgetLayer.StackGroup(children = listOf(child))
        assertTrue(AnimationEvaluator.hasEventAnimations(parent))
    }

    // ========== Enum parse tests ==========

    @Test
    fun animTrigger_parse_newTriggers() {
        assertEquals(AnimTrigger.AUDIO, AnimTrigger.parse("audio"))
        assertEquals(AnimTrigger.AUDIO, AnimTrigger.parse("fft"))
        assertEquals(AnimTrigger.AUDIO, AnimTrigger.parse("spectrum"))
        assertEquals(AnimTrigger.TIME, AnimTrigger.parse("time"))
        assertEquals(AnimTrigger.TIME, AnimTrigger.parse("clock"))
        assertEquals(AnimTrigger.EVENT, AnimTrigger.parse("event"))
        assertEquals(AnimTrigger.EVENT, AnimTrigger.parse("scene_event"))
    }

    @Test
    fun animEase_parse_newEases() {
        assertEquals(AnimEase.CUBIC_BEZIER, AnimEase.parse("cubic"))
        assertEquals(AnimEase.SPRING, AnimEase.parse("spring"))
    }

    @Test
    fun chartKind_parse_newKinds() {
        assertEquals(ChartKind.PIE, ChartKind.parse("pie"))
        assertEquals(ChartKind.DONUT, ChartKind.parse("donut"))
        assertEquals(ChartKind.RADAR, ChartKind.parse("radar"))
        assertEquals(ChartKind.STACKED_BARS, ChartKind.parse("stacked_bars"))
        assertEquals(ChartKind.SPARKLINE, ChartKind.parse("sparkline"))
    }

    @Test
    fun progressKind_parse_newKinds() {
        assertEquals(ProgressKind.ACTIVITY_RINGS, ProgressKind.parse("activity_rings"))
        assertEquals(ProgressKind.ACTIVITY_RINGS, ProgressKind.parse("rings"))
        assertEquals(ProgressKind.GAUGE, ProgressKind.parse("gauge"))
    }

    // ========== WidgetCodec round-trip tests ==========

    @Test
    fun codec_roundTrip_layerTransform_responsiveFields() {
        val original = LayerTransform(
            minWidthDp = 100f,
            maxWidthDp = 500f,
            minHeightDp = 50f,
            maxHeightDp = 300f,
            aspectRatio = 1.5f,
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(transform = original),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0]
        val t = layer.transform
        assertEquals(100f, t.minWidthDp, 1e-4f)
        assertEquals(500f, t.maxWidthDp, 1e-4f)
        assertEquals(50f, t.minHeightDp, 1e-4f)
        assertEquals(300f, t.maxHeightDp, 1e-4f)
        assertEquals(1.5f, t.aspectRatio, 1e-4f)
    }

    @Test
    fun codec_roundTrip_layerTransform_defaultsOmitted() {
        val original = LayerTransform() // All defaults
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(WidgetLayer.TextLayer(transform = original)),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        val obj = org.json.JSONObject(json)
        val root = obj.getJSONObject("root")
        val children = root.getJSONArray("children")
        val textLayer = children.getJSONObject(0)
        val transform = textLayer.getJSONObject("t")
        assertFalse(transform.has("minW"))
        assertFalse(transform.has("maxW"))
        assertFalse(transform.has("minH"))
        assertFalse(transform.has("maxH"))
        assertFalse(transform.has("ar"))
    }

    @Test
    fun codec_roundTrip_stackGroup_extensions() {
        val original = WidgetLayer.StackGroup(
            wrap = true,
            crossGapDp = 8f,
            columns = 3,
            autoFitMinDp = 120f,
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.StackGroup
        assertTrue(layer.wrap)
        assertEquals(8f, layer.crossGapDp, 1e-4f)
        assertEquals(3, layer.columns)
        assertEquals(120f, layer.autoFitMinDp, 1e-4f)
    }

    @Test
    fun codec_roundTrip_stackGroup_capsColumns() {
        val original = WidgetLayer.StackGroup(columns = 99) // Over cap
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.StackGroup
        assertEquals(12, layer.columns) // Capped at 12
    }

    @Test
    fun codec_roundTrip_repeatLayer_extensions() {
        val original = WidgetLayer.RepeatLayer(
            filterExpr = "\$item.price > 100\$",
            sortBy = "price",
            sortDir = "desc",
            columns = 2,
            emptyText = "No items found",
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.RepeatLayer
        assertEquals("\$item.price > 100\$", layer.filterExpr)
        assertEquals("price", layer.sortBy)
        assertEquals("desc", layer.sortDir)
        assertEquals(2, layer.columns)
        assertEquals("No items found", layer.emptyText)
    }

    @Test
    fun codec_roundTrip_repeatLayer_capsColumns() {
        val original = WidgetLayer.RepeatLayer(columns = 99)
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.RepeatLayer
        assertEquals(6, layer.columns) // Capped at 6
    }

    @Test
    fun codec_roundTrip_chartLayer_extensions() {
        val original = WidgetLayer.ChartLayer(
            kind = ChartKind.DONUT,
            colors = listOf("#FF0000", "#00FF00", "#0000FF"),
            labels = listOf("A", "B", "C"),
            thresholdValue = 75f,
            thresholdColor = "#FF00FF",
            showMarkers = true,
            showLabels = true,
            showGrid = true,
            minVal = 0f,
            maxVal = 100f,
            donutRatio = 0.7f,
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ChartLayer
        assertEquals(ChartKind.DONUT, layer.kind)
        assertEquals(3, layer.colors.size)
        assertEquals("#FF0000", layer.colors[0])
        assertEquals(3, layer.labels.size)
        assertEquals("A", layer.labels[0])
        assertEquals(75f, layer.thresholdValue, 1e-4f)
        assertEquals("#FF00FF", layer.thresholdColor)
        assertTrue(layer.showMarkers)
        assertTrue(layer.showLabels)
        assertTrue(layer.showGrid)
        assertEquals(0f, layer.minVal, 1e-4f)
        assertEquals(100f, layer.maxVal, 1e-4f)
        assertEquals(0.7f, layer.donutRatio, 1e-4f)
    }

    @Test
    fun codec_roundTrip_chartLayer_capsColors() {
        val original = WidgetLayer.ChartLayer(
            colors = (1..20).map { "#%06X".format(it) },
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ChartLayer
        assertEquals(12, layer.colors.size) // Capped at 12
    }

    @Test
    fun codec_roundTrip_chartLayer_capsLabels() {
        val original = WidgetLayer.ChartLayer(
            labels = (1..20).map { "Label$it" },
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ChartLayer
        assertEquals(16, layer.labels.size) // Capped at 16
    }

    @Test
    fun codec_roundTrip_chartLayer_donutRatioClamped() {
        val original = WidgetLayer.ChartLayer(donutRatio = 0.01f) // Below min
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ChartLayer
        assertEquals(0.15f, layer.donutRatio, 1e-4f) // Clamped to min
    }

    @Test
    fun codec_roundTrip_progressLayer_extensions() {
        val original = WidgetLayer.ProgressLayer(
            kind = ProgressKind.ACTIVITY_RINGS,
            values = listOf("75", "50", "25"),
            colors = listOf("#FF0000", "#00FF00", "#0000FF"),
            maxValues = listOf("100", "100", "100"),
            ringGapDp = 8f,
            showTicks = true,
            needleColor = "#FF00FF",
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ProgressLayer
        assertEquals(ProgressKind.ACTIVITY_RINGS, layer.kind)
        assertEquals(3, layer.values.size)
        assertEquals("75", layer.values[0])
        assertEquals(3, layer.colors.size)
        assertEquals("#FF0000", layer.colors[0])
        assertEquals(3, layer.maxValues.size)
        assertEquals("100", layer.maxValues[0])
        assertEquals(8f, layer.ringGapDp, 1e-4f)
        assertTrue(layer.showTicks)
        assertEquals("#FF00FF", layer.needleColor)
    }

    @Test
    fun codec_roundTrip_progressLayer_capsValues() {
        val original = WidgetLayer.ProgressLayer(
            values = (1..10).map { "$it" },
            colors = (1..10).map { "#%06X".format(it) },
            maxValues = (1..10).map { "${it * 10}" },
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ProgressLayer
        assertEquals(5, layer.values.size) // Capped at 5
        assertEquals(5, layer.colors.size) // Capped at 5
        assertEquals(5, layer.maxValues.size) // Capped at 5
    }

    @Test
    fun codec_roundTrip_animationSpec_extensions() {
        val original = AnimationSpec(
            trigger = AnimTrigger.AUDIO,
            ease = AnimEase.CUBIC_BEZIER,
            bezier = listOf(0.25f, 0.1f, 0.25f, 1f),
            springStiffness = 200f,
            springDamping = 15f,
            repeatCount = 5,
            alternate = true,
            globalName = "bass",
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(animations = listOf(original)),
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0]
        val spec = layer.transform.animations[0]
        assertEquals(AnimTrigger.AUDIO, spec.trigger)
        assertEquals(AnimEase.CUBIC_BEZIER, spec.ease)
        assertEquals(4, spec.bezier.size)
        assertEquals(0.25f, spec.bezier[0], 1e-4f)
        assertEquals(200f, spec.springStiffness, 1e-4f)
        assertEquals(15f, spec.springDamping, 1e-4f)
        assertEquals(5, spec.repeatCount)
        assertTrue(spec.alternate)
        assertEquals("bass", spec.globalName)
    }

    @Test
    fun codec_roundTrip_animationSpec_defaultsOmitted() {
        val original = AnimationSpec() // All defaults
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(animations = listOf(original)),
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        val obj = org.json.JSONObject(json)
        val root = obj.getJSONObject("root")
        val children = root.getJSONArray("children")
        val textLayer = children.getJSONObject(0)
        val transform = textLayer.getJSONObject("t")
        val anims = transform.getJSONArray("anims")
        val anim = anims.getJSONObject(0)
        assertFalse(anim.has("bezier"))
        assertFalse(anim.has("stiff"))
        assertFalse(anim.has("damp"))
        assertFalse(anim.has("rep"))
        assertFalse(anim.has("alt"))
    }

    @Test
    fun codec_roundTrip_animationSpec_capsRepeatCount() {
        val original = AnimationSpec(repeatCount = 99999)
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(animations = listOf(original)),
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0]
        val spec = layer.transform.animations[0]
        assertEquals(1000, spec.repeatCount) // Capped at 1000
    }

    @Test
    fun codec_roundTrip_keyframe_extensions() {
        val original = AnimKeyframe(
            pos = 50f,
            color = "#FF8800",
            pathTrim = 0.75f,
        )
        val spec = AnimationSpec(
            trigger = AnimTrigger.LOOP,
            action = AnimAction.COMPLEX,
            keyframes = listOf(original),
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(animations = listOf(spec)),
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        val layer = (decoded as CodecResult.Ok).value.root.children[0]
        val kf = layer.transform.animations[0].keyframes[0]
        assertEquals(50f, kf.pos, 1e-4f)
        assertEquals("#FF8800", kf.color)
        assertEquals(0.75f, kf.pathTrim, 1e-4f)
    }

    @Test
    fun codec_roundTrip_keyframe_defaultsOmitted() {
        val original = AnimKeyframe(pos = 50f) // color="", pathTrim=-1f
        val spec = AnimationSpec(
            trigger = AnimTrigger.LOOP,
            action = AnimAction.COMPLEX,
            keyframes = listOf(original),
        )
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(animations = listOf(spec)),
                    ),
                ),
            ),
        )
        val json = WidgetCodec.encodeJson(doc)
        // Parse the JSON and check the keyframe object specifically (not the whole doc,
        // since "c" appears as the anchor wire value and "trim" could be a substring).
        val obj = org.json.JSONObject(json)
        val root = obj.getJSONObject("root")
        val children = root.getJSONArray("children")
        val textLayer = children.getJSONObject(0)
        val transform = textLayer.getJSONObject("t")
        val anims = transform.getJSONArray("anims")
        val anim = anims.getJSONObject(0)
        val kf = anim.getJSONArray("kf").getJSONObject(0)
        assertFalse(kf.has("c"))
        assertFalse(kf.has("trim"))
    }

    @Test
    fun codec_roundTrip_newChartKinds() {
        for (kind in listOf(ChartKind.PIE, ChartKind.DONUT, ChartKind.RADAR, ChartKind.STACKED_BARS, ChartKind.SPARKLINE)) {
            val original = WidgetLayer.ChartLayer(kind = kind)
            val doc = WidgetDocument(
                root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
            )
            val json = WidgetCodec.encodeJson(doc)
            val decoded = WidgetCodec.decodeAny(json)
            assertTrue(decoded is CodecResult.Ok)
            val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ChartLayer
            assertEquals(kind, layer.kind)
        }
    }

    @Test
    fun codec_roundTrip_newProgressKinds() {
        for (kind in listOf(ProgressKind.ACTIVITY_RINGS, ProgressKind.GAUGE)) {
            val original = WidgetLayer.ProgressLayer(kind = kind)
            val doc = WidgetDocument(
                root = WidgetLayer.OverlapGroup(id = "root", children = listOf(original)),
            )
            val json = WidgetCodec.encodeJson(doc)
            val decoded = WidgetCodec.decodeAny(json)
            assertTrue(decoded is CodecResult.Ok)
            val layer = (decoded as CodecResult.Ok).value.root.children[0] as WidgetLayer.ProgressLayer
            assertEquals(kind, layer.kind)
        }
    }

    @Test
    fun codec_roundTrip_newAnimTriggers() {
        for (trigger in listOf(AnimTrigger.AUDIO, AnimTrigger.TIME, AnimTrigger.EVENT)) {
            val spec = AnimationSpec(trigger = trigger)
            val doc = WidgetDocument(
                root = WidgetLayer.OverlapGroup(
                    id = "root",
                    children = listOf(
                        WidgetLayer.TextLayer(
                            transform = LayerTransform(animations = listOf(spec)),
                        ),
                    ),
                ),
            )
            val json = WidgetCodec.encodeJson(doc)
            val decoded = WidgetCodec.decodeAny(json)
            assertTrue(decoded is CodecResult.Ok)
            val layer = (decoded as CodecResult.Ok).value.root.children[0]
            assertEquals(trigger, layer.transform.animations[0].trigger)
        }
    }

    @Test
    fun codec_roundTrip_newAnimEases() {
        for (ease in listOf(AnimEase.CUBIC_BEZIER, AnimEase.SPRING)) {
            val spec = AnimationSpec(ease = ease)
            val doc = WidgetDocument(
                root = WidgetLayer.OverlapGroup(
                    id = "root",
                    children = listOf(
                        WidgetLayer.TextLayer(
                            transform = LayerTransform(animations = listOf(spec)),
                        ),
                    ),
                ),
            )
            val json = WidgetCodec.encodeJson(doc)
            val decoded = WidgetCodec.decodeAny(json)
            assertTrue(decoded is CodecResult.Ok)
            val layer = (decoded as CodecResult.Ok).value.root.children[0]
            assertEquals(ease, layer.transform.animations[0].ease)
        }
    }

    // ========== FormulaAnalyzer dependency detection tests ==========

    @Test
    fun formulaAnalyzer_detectsAudioTrigger() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(
                            animations = listOf(AnimationSpec(trigger = AnimTrigger.AUDIO)),
                        ),
                    ),
                ),
            ),
        )
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsAudioFft)
    }

    @Test
    fun formulaAnalyzer_detectsEventTrigger() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(
                            animations = listOf(AnimationSpec(trigger = AnimTrigger.EVENT)),
                        ),
                    ),
                ),
            ),
        )
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsScene)
    }

    @Test
    fun formulaAnalyzer_detectsTimeTrigger() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.TextLayer(
                        transform = LayerTransform(
                            animations = listOf(AnimationSpec(trigger = AnimTrigger.TIME)),
                        ),
                    ),
                ),
            ),
        )
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsTime)
    }

    @Test
    fun formulaAnalyzer_scansProgressLayerValues() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.ProgressLayer(
                        values = listOf("\$bi(level)\$", "50", "25"),
                    ),
                ),
            ),
        )
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsBattery)
    }

    @Test
    fun formulaAnalyzer_scansChartLayerColors() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.ChartLayer(
                        colors = listOf("\$bp(accent)\$", "#00FF00"),
                    ),
                ),
            ),
        )
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        // bp( references palette which needs media
        assertTrue(deps.needsMedia)
    }

    @Test
    fun formulaAnalyzer_scansRepeatLayerFilter() {
        val doc = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                id = "root",
                children = listOf(
                    WidgetLayer.RepeatLayer(
                        filterExpr = "\$wi(temp) > 20\$",
                    ),
                ),
            ),
        )
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsWeather)
    }
}
