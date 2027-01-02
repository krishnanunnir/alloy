package dev.vulcanlauncher.alloy

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AnimAction
import dev.vulcanlauncher.alloy.model.AnimEase
import dev.vulcanlauncher.alloy.model.AnimTrigger
import dev.vulcanlauncher.alloy.model.AnimationEvaluator
import dev.vulcanlauncher.alloy.model.AnimationSpec
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertTrue
import org.junit.Test

class Round3AuditFixesTest {
    @Test
    fun overdampedSpringStartsNearZeroAndApproachesMonotonically() {
        val spec = AnimationSpec(
            trigger = AnimTrigger.GLOBAL_SWITCH,
            action = AnimAction.FADE_IN,
            ease = AnimEase.SPRING,
            springStiffness = 180f,
            springDamping = 60f,
        )
        val p0 = AnimationEvaluator.applyEase(0f, spec)
        val pEarly = AnimationEvaluator.applyEase(0.1f, spec)
        val pMid = AnimationEvaluator.applyEase(0.5f, spec)
        val pEnd = AnimationEvaluator.applyEase(1f, spec)
        assertTrue("t=0 should be near 0, got $p0", p0 <= 0.01f)
        assertTrue("t=0.1 should not snap to 1.0, got $pEarly", pEarly < 0.85f)
        assertTrue("monotonically increasing: $pEarly <= $pMid <= $pEnd", pEarly <= pMid && pMid <= pEnd)
        assertTrue("t=1 should be near 1, got $pEnd", pEnd >= 0.8f)
    }

    @Test
    fun timeHourAnimationUsesLocalTimezoneInsteadOfUtc() {
        val orig = TimeZone.getDefault()
        try {
            // Pick a timezone with a non-zero offset (UTC+05:30).
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val cal = Calendar.getInstance().apply {
                clear()
                set(2027, Calendar.JANUARY, 2, 0, 30, 0) // 00:30 local => ~0.0417 of 12h
            }
            val spec = AnimationSpec(
                trigger = AnimTrigger.TIME,
                action = AnimAction.SCROLL,
                globalName = "hour",
                ease = AnimEase.STRAIGHT,
                amount = 100f,
                angleDeg = 0f,
            )
            val delta = AnimationEvaluator.evaluate(listOf(spec), FormulaContext(nowMs = cal.timeInMillis))
            // 00:30 local is 30 / 720 = 4.17% of 12 hours, whereas UTC would be 19:00 = 58.3%.
            assertTrue("expected ~4.17dx for 00:30 local, got ${delta.dxDp}", delta.dxDp in 3f..6f)
        } finally {
            TimeZone.setDefault(orig)
        }
    }
}
