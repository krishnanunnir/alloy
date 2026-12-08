package dev.vulcanlauncher.widgets.formula

import dev.vulcanlauncher.widgets.model.WidgetDocument
import dev.vulcanlauncher.widgets.model.WidgetLayer
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaEngineTest {
    private fun sampleCtx(): FormulaContext {
        val cal =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.JULY, 2, 14, 30, 0)
                set(Calendar.MILLISECOND, 0)
            }
        return FormulaContext(
            nowMs = cal.timeInMillis,
            batteryPct = 78,
            batteryCharging = true,
            batteryTempC = 30.0f,
            ramUsedGb = 5.4f,
            ramTotalGb = 12.0f,
            ramPct = 45,
            storageFreeGb = 64.5f,
            storageTotalGb = 256.0f,
            storagePct = 75,
            mediaTitle = "Midnight City",
            mediaArtist = "M83",
            mediaPlaying = true,
            notifCount = 4,
            counters = mapOf("water" to 5),
            counterStreaks = mapOf("water" to 12),
            paletteColors = mapOf("vibrant" to "#E8721C", "dominant" to "#20242A"),
            weather =
                WeatherSnapshot(
                    city = "Bengaluru",
                    tempC = 24.4f,
                    condition = "Partly cloudy",
                    icon = "partly_cloudy",
                    humidityPct = 62,
                    rainPct = 20,
                    daily =
                        listOf(
                            ForecastDay("Thu", 19f, 27f, 2, "Partly cloudy", "partly_cloudy", 20),
                            ForecastDay("Fri", 18f, 25f, 61, "Rain", "rain", 75),
                        ),
                ),
            rssFeeds =
                mapOf(
                    "https://example.com/feed.xml" to
                        listOf(
                            RssEntry("Vulcan Widgets launches", "Open source KWGT alternative", "Today", "https://example.com/1"),
                        ),
                ),
            jsonFeeds = mapOf("https://api.example.com/data.json" to """{"btc":{"usd":95120},"tags":["a","b"]}"""),
            globals = mapOf("accent" to "#E8721C", "goal" to "8", "city" to "Asia/Tokyo"),
        )
    }

    @Test
    fun arithmeticComparisonsAndLazyIf() {
        val ctx = sampleCtx()
        assertEquals("14", FormulaEngine.evalTemplate("\$2 + 3 * 4\$", ctx))
        assertEquals("20", FormulaEngine.evalTemplate("\$(2 + 3) * 4\$", ctx))
        assertEquals("2", FormulaEngine.evalTemplate("\$17 % 5\$", ctx))
        assertEquals("OK", FormulaEngine.evalTemplate("\$if(bi(level) > 50, \"OK\", \"LOW\")\$", ctx))
        assertEquals(
            "CHARGING",
            FormulaEngine.evalTemplate("\$if(bi(level) < 20, \"LOW\", bi(charging), \"CHARGING\", \"OK\")\$", ctx),
        )
        assertEquals("42", FormulaEngine.evalTemplate("\$clamp(120, 0, 42)\$", ctx))
        assertEquals("05", FormulaEngine.evalTemplate("\$pad(st(counter, water), 2, \"0\")\$", ctx))
    }

    @Test
    fun kwgtNamespacesAndWeatherRssJson() {
        val ctx = sampleCtx()
        assertEquals("78% · 30.0°C", FormulaEngine.evalTemplate("\$bi(level)\$% · \$bi(temp)\$°C", ctx))
        assertEquals("86.0", FormulaEngine.evalTemplate("\$bi(tempf)\$", ctx))
        assertEquals("5.4 / 12.0 GB", FormulaEngine.evalTemplate("\$rm(memused)\$ / \$rm(memtot)\$ GB", ctx))
        assertEquals("Midnight City — M83", FormulaEngine.evalTemplate("\$mi(title)\$ — \$mi(artist)\$", ctx))
        assertEquals("24° · Partly cloudy", FormulaEngine.evalTemplate("\$wi(temp)\$° · \$wi(cond)\$", ctx))
        assertEquals("Fri 25°/18°", FormulaEngine.evalTemplate("\$wf(1, day)\$ \$wf(1, max)\$°/\$wf(1, min)\$°", ctx))
        assertEquals("Vulcan Widgets launches", FormulaEngine.evalTemplate("\$rss(\"https://example.com/feed.xml\", 0, title)\$", ctx))
        assertEquals("95120", FormulaEngine.evalTemplate("\$wg(\"https://api.example.com/data.json\", \"btc.usd\")\$", ctx))
        assertEquals("b", FormulaEngine.evalTemplate("\$wg(\"https://api.example.com/data.json\", \"tags.1\")\$", ctx))
    }

    @Test
    fun colorAndPaletteFunctions() {
        val ctx = sampleCtx()
        assertEquals("#E8721C", FormulaEngine.evalTemplate("\$bp(vibrant)\$", ctx))
        assertEquals("#80E8721C", FormulaEngine.evalTemplate("\$alpha(gv(accent), 50)\$", ctx))
        assertEquals("#1A1B1D", FormulaEngine.evalTemplate("\$contrast(\"#FFFFFF\")\$", ctx))
        assertEquals("#F7F5F0", FormulaEngine.evalTemplate("\$contrast(\"#101214\")\$", ctx))
        val mixed = FormulaEngine.evalTemplate("\$mix(\"#000000\", \"#FFFFFF\", 50)\$", ctx)
        assertEquals("#808080", mixed)
    }

    @Test
    fun legacyBraceTokenCompatibility() {
        val ctx = sampleCtx()
        assertEquals("78%", FormulaEngine.evalTemplate("{battery.pct}%", ctx))
        assertEquals("5", FormulaEngine.evalTemplate("{counter.water.value}", ctx))
        assertEquals("63", FormulaEngine.evalTemplate("{counter.water.pct:@goal}", ctx))
        assertEquals("TYO", FormulaEngine.evalTemplate("{tz.@city.code}", ctx))
    }

    @Test
    fun diagnosticsReportSyntaxErrorsCleanly() {
        val ctx = sampleCtx()
        val ok = FormulaEngine.evalWithDiagnostics("\$bi(level) + 2\$", ctx)
        assertNull(ok.error)
        assertEquals("80", ok.value)

        val err = FormulaEngine.evalWithDiagnostics("\$bi(level\$", ctx)
        assertTrue(err.error != null)
    }

    @Test
    fun analyzerDetectsExactDependencies() {
        val offlineDoc =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children =
                            listOf(
                                WidgetLayer.TextLayer(text = "\$bi(level)\$%"),
                            ),
                    ),
            )
        val offlineDeps = FormulaAnalyzer.analyze(offlineDoc)
        assertTrue(offlineDeps.needsBattery)
        assertFalse(offlineDeps.needsNetwork)
        assertFalse(offlineDeps.needsWeather)

        val netDoc =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children =
                            listOf(
                                WidgetLayer.TextLayer(text = "\$wi(temp)\$°"),
                                WidgetLayer.TextLayer(text = "\$rss(\"https://hnrss.org/frontpage\", 0, title)\$"),
                            ),
                    ),
            )
        val netDeps = FormulaAnalyzer.analyze(netDoc)
        assertTrue(netDeps.needsWeather)
        assertTrue(netDeps.needsNetwork)
        assertEquals(setOf("https://hnrss.org/frontpage"), netDeps.rssUrls)
    }
}
