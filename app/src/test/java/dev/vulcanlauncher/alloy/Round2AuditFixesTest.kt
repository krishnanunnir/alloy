package dev.vulcanlauncher.alloy

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.KustomPresetImporter
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.render.parseBbCodeMarkup
import dev.vulcanlauncher.alloy.render.safeProgressFraction
import java.util.Calendar
import kotlin.math.roundToInt
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Round2AuditFixesTest {
    @Test
    fun progressFractionIsSafeForMaxFloatInputs() {
        val ctx = FormulaContext()
        val min = FormulaEngine.evalNumber("3.4028235e38", ctx, 0f)
        val max = FormulaEngine.evalNumber("0", ctx, 100f).let { if (!it.isFinite() || it <= min) min + 100f else it }
        val cur = FormulaEngine.evalNumber("3.4028235e38", ctx, 50f)
        val frac = runCatching { safeProgressFraction(min, max, cur) }.getOrThrow()
        assertTrue("frac must be finite, got $frac", frac.isFinite())
        assertTrue("frac must be in 0..1, got $frac", frac in 0f..1f)
        // Must not throw IllegalArgumentException from roundToInt on NaN.
        val filled = (frac * 12).roundToInt()
        assertEquals(0, filled)

        assertEquals(0f, safeProgressFraction(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE), 0f)
        assertEquals(0f, safeProgressFraction(Float.NaN, 100f, 50f), 0f)
        assertEquals(0f, safeProgressFraction(0f, 0f, 50f), 0f)
        assertEquals(0.5f, safeProgressFraction(0f, 100f, 50f), 0f)
    }

    @Test
    fun richTextMarkupLargeNestedInputFinishesFast() {
        val input = "x" + "[b]".repeat(200) + "[/i]".repeat(5_000)
        val start = System.nanoTime()
        val parsed = parseBbCodeMarkup(input)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
        assertTrue("parse took ${elapsedMs}ms", elapsedMs < 100.0)
        assertTrue(parsed.plainText.isNotEmpty())
    }

    @Test
    fun tcRegBlocksWrappedNestedQuantifiersButAllowsSafePatterns() {
        val ctx = FormulaContext()
        val input = "a".repeat(30) + "!"
        assertEquals(
            input,
            FormulaEngine.evalTemplate("\$tc(reg, \"$input\", \"(?:(a+))+$\", \"x\")\$", ctx),
        )
        assertEquals(
            input,
            FormulaEngine.evalTemplate("\$tc(reg, \"$input\", \"(?:(a|aa))+$\", \"x\")\$", ctx),
        )
        assertEquals(
            "X",
            FormulaEngine.evalTemplate("\$tc(reg, \"catdog\", \"(cat|dog)+\", \"X\")\$", ctx),
        )
        assertEquals(
            "X",
            FormulaEngine.evalTemplate("\$tc(reg, \"abc123\", \".*[0-9]+\", \"X\")\$", ctx),
        )
    }

    @Test
    fun countdownParsesIsoTimestampWithTimeSuffix() {
        val now = Calendar.getInstance().apply {
            clear()
            set(2027, Calendar.DECEMBER, 30, 12, 0, 0)
        }.timeInMillis
        val ctx = FormulaContext(nowMs = now)
        assertEquals("1", FormulaEngine.evalTemplate("\$countdown(\"2027-12-31T00:00:00\")\$", ctx))
    }

    @Test
    fun kustomImporterClampsHugeAnimationValues() {
        val preset = JSONObject(
            """
            {
              "preset_info": { "title": "K", "width": 720, "height": 360 },
              "preset_root": {
                "viewgroup_items": [
                  {
                    "internal_type": "TextModule",
                    "text_expression": "Hi",
                    "internal_animations": [
                      { "type": "BG_SCROLL", "action": "SCROLL", "amount": 1e308, "angle": 1e308, "speed": 1e308, "duration": 1e308, "delay": 1e308 }
                    ]
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        val result = KustomPresetImporter.importPresetJson(preset)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok<*>).value as WidgetDocument
        val text = (doc.root as WidgetLayer.OverlapGroup).children.first() as WidgetLayer.TextLayer
        val anim = text.transform.animations.single()
        assertTrue("amount must be finite, got ${anim.amount}", anim.amount.isFinite())
        assertTrue("amount must be bounded, got ${anim.amount}", anim.amount in -10_000f..10_000f)
        assertTrue("angle must be finite, got ${anim.angleDeg}", anim.angleDeg.isFinite())
        assertTrue("angle must be bounded, got ${anim.angleDeg}", anim.angleDeg in -3600f..3600f)
        assertTrue("speed must be finite, got ${anim.speed}", anim.speed.isFinite())
        assertTrue("duration must be bounded, got ${anim.durationMs}", anim.durationMs in 80..20_000)
        assertTrue("delay must be bounded, got ${anim.delayMs}", anim.delayMs in 0..10_000)
    }
}
