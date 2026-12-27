package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.GlobalVar
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaAuditRegressionTest {
    private fun baseCtx(): FormulaContext {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JULY, 2, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return FormulaContext(
            nowMs = cal.timeInMillis,
            batteryPct = 77,
            apiFeeds = mapOf(
                "evil" to """{"title":"Sale ${'$'}bi(level)${'$'} {battery.pct}","nan":"NaN","inf":"Infinity"}""",
            ),
            globals = mapOf(
                "imgUrl" to "HTTPS://example.com/pic.png",
                "feedA" to "https://a.example.com/rss.xml",
                "feedB" to "https://b.example.com/rss.xml",
            ),
        )
    }

    @Test
    fun mustachePipesHandleNaNAndInfinityWithoutCrashing() {
        val ctx = baseCtx()
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ \"NaN\" | round }}", ctx))
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ \"NaN\" | percent }}", ctx))
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ \"NaN\" | c2f }}", ctx))
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ \"NaN\" | f2c }}", ctx))
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ \"NaN\" | compact }}", ctx))
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ \"NaN\" | fixed:2 }}", ctx))
        assertEquals("Infinity", FormulaEngine.evalTemplate("{{ \"Infinity\" | round }}", ctx))
        assertEquals("Infinity", FormulaEngine.evalTemplate("{{ \"Infinity\" | floor }}", ctx))
        assertEquals("Infinity", FormulaEngine.evalTemplate("{{ \"Infinity\" | dur }}", ctx))
        assertEquals("NaN", FormulaEngine.evalTemplate("{{ api.evil.nan | round }}", ctx))
        assertEquals("Infinity", FormulaEngine.evalTemplate("{{ api.evil.inf | percent }}", ctx))
    }

    @Test
    fun singlePassTemplateBlocksSecondOrderInjection() {
        val ctx = baseCtx()
        // Untrusted API text containing $...$ and {...} must NOT be re-evaluated.
        assertEquals(
            "Sale \$bi(level)\$ {battery.pct}",
            FormulaEngine.evalTemplate("{{ api.evil.title }}", ctx),
        )
        // Mustache api. shorthand with quote injection must NOT execute formulas.
        assertEquals(
            "--",
            FormulaEngine.evalTemplate("""{{ api.evil.a", "b") + bi(level) + api("x }}""", ctx),
        )
        // Dollar formula output containing {...} must NOT expand as legacy brace token.
        assertEquals(
            "{battery.pct}",
            FormulaEngine.evalTemplate("\$\"{battery.pct}\"\$", ctx),
        )
    }

    @Test
    fun evalWithDiagnosticsHandlesBothMustacheAndDollar() {
        val ctx = baseCtx()
        val res = FormulaEngine.evalWithDiagnostics("{{ \"hi\" | upper }} · \$bi(level)\$%", ctx)
        assertEquals("HI · 77%", res.value)
        assertNull(res.error)
    }

    @Test
    fun parseHexColorRejectsSignedValues() {
        assertNull(FormulaEngine.parseHexColor("#-12345"))
        assertNull(FormulaEngine.parseHexColor("#+12345"))
        assertNull(FormulaEngine.parseHexColor("#-1234567"))
        assertNull(FormulaEngine.parseHexColor("#+1234567"))
        assertEquals(0xFFFF0000.toInt(), FormulaEngine.parseHexColor("#FF0000"))
        assertEquals(0x80FF0000.toInt(), FormulaEngine.parseHexColor("#80FF0000"))
    }

    @Test
    fun forLoopCapsOutputLength() {
        val ctx = baseCtx()
        val out = FormulaEngine.evalTemplate("\$fl(0, 63, \"i+1\", \"tc(repeat, 'abcdefgh', 16)\")\$", ctx)
        assertTrue("fl output should be capped at 4096 chars, got ${out.length}", out.length <= 4096)
    }

    @Test
    fun astronomyDaysToNewMoonAfterNewMoonIsNearSynodicMonth() {
        // Reference New Moon: 2000-01-06 18:14 UTC (10962.7597 days since epoch)
        val halfDayAfterNewMoonMs = ((10962.7597 + 0.5) * 86_400_000.0).toLong()
        val snap = AstronomyCalculator.compute(halfDayAfterNewMoonMs, 12.9716, 77.5946, TimeZone.getTimeZone("UTC"))
        assertTrue(
            "0.5 days after New Moon should be ~29.0 days until NEXT New Moon, got ${snap.daysToNewMoon}",
            snap.daysToNewMoon > 28f && snap.daysToNewMoon < 29.5f,
        )
    }

    @Test
    fun astronomyHandlesMidnightWrapAcrossTimeZone() {
        // Tokyo sunrise/sunset expressed in America/Los_Angeles TZ wraps past midnight
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 5, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val snap = AstronomyCalculator.compute(cal.timeInMillis, 35.6762, 139.6503, TimeZone.getTimeZone("America/Los_Angeles"))
        assertTrue("daylightPct should be 0..100", snap.daylightPct in 0..100)
        assertTrue("isDay should be true at 14:00 JST even in LA TZ", snap.isDay)
    }

    @Test
    fun breezyWeatherParserGuardsEpochOverflowAndNegativeAqi() {
        val hugeJson = """{
            "location":"Test",
            "currentTemp":295.0,
            "sunRise":9223372036854775,
            "sunSet":9223372036854776,
            "hourly":[{"temp":295.0,"timestamp":9223372036854775}],
            "airQuality":{"aqi":42,"pm25":-5.0,"pm10":-2.0,"o3":-1.0}
        }"""
        val res = BreezyWeatherParser.parse(hugeJson, nowMs = 1_700_000_000_000L)!!
        assertEquals("06:15", res.weather.sunrise)
        assertEquals("18:30", res.weather.sunset)
        assertEquals(0f, res.airQuality!!.pm25, 0.001f)
        assertEquals(0f, res.airQuality!!.pm10, 0.001f)
        assertEquals(0f, res.airQuality!!.ozone, 0.001f)
    }

    @Test
    fun analyzerDetectsMultiArgDfSecondsAndEpochSeconds() {
        val multiArg = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                children = listOf(WidgetLayer.TextLayer(text = "\$df(\"HH:mm:ss\", \"NYC\")\$")),
            ),
        )
        assertTrue(FormulaAnalyzer.analyze(multiArg).needsSeconds)

        val epochSec = WidgetDocument(
            root = WidgetLayer.OverlapGroup(
                children = listOf(WidgetLayer.TextLayer(text = "\$df(S)\$")),
            ),
        )
        assertTrue(FormulaAnalyzer.analyze(epochSec).needsSeconds)
    }

    @Test
    fun analyzerDetectsUppercaseHttpsAndSpaceBeforeParenAndQuotedParen() {
        val doc = WidgetDocument(
            globals = listOf(
                GlobalVar("imgUrl", GlobalType.TEXT, "Image", "HTTPS://example.com/pic.png"),
                GlobalVar("feedA", GlobalType.TEXT, "A", "HTTPS://a.example.com/rss.xml"),
                GlobalVar("feedB", GlobalType.TEXT, "B", "https://b.example.com/rss.xml"),
            ),
            root = WidgetLayer.OverlapGroup(
                children = listOf(
                    WidgetLayer.TextLayer(text = "\$rss (if(bi(level)==\")\", gv(feedA), gv(feedB)), 0)\$"),
                    WidgetLayer.ImageLayer(source = "\$gv(imgUrl)\$"),
                ),
            ),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsNetwork)
        assertEquals(setOf("HTTPS://a.example.com/rss.xml", "https://b.example.com/rss.xml"), deps.rssUrls)
        assertEquals(setOf("HTTPS://example.com/pic.png"), deps.imageUrls)
        assertFalse(deps.jsonUrls.isNotEmpty())
    }
}
