package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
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
                            RssEntry("Alloy launches", "Open source KWGT alternative", "Today", "https://example.com/1"),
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
        assertEquals("Alloy launches", FormulaEngine.evalTemplate("\$rss(\"https://example.com/feed.xml\", 0, title)\$", ctx))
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

        val aqiAndImgDoc =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children =
                            listOf(
                                WidgetLayer.TextLayer(text = "AQI \$aq(aqi)\$"),
                                WidgetLayer.ImageLayer(source = "https://example.com/photo.jpg"),
                                WidgetLayer.CalendarLayer(),
                            ),
                    ),
            )
        val aqiDeps = FormulaAnalyzer.analyze(aqiAndImgDoc)
        assertTrue(aqiDeps.needsAqi)
        assertTrue(aqiDeps.needsCalendar)
        assertTrue(aqiDeps.needsNetwork)
        assertEquals(setOf("https://example.com/photo.jpg"), aqiDeps.imageUrls)
    }

    @Test
    fun kwgtLoopsLocalVarsAndFormulaGlobals() {
        val ctx =
            sampleCtx().copy(
                globals =
                    mapOf(
                        "accent" to "#E8721C",
                        "dyn_color" to "\$if(bi(level) > 50, \"#2D7A36\", \"#D93025\")\$",
                    ),
            )
        assertEquals("1 · 2 · 3 · 4 · 5", FormulaEngine.evalTemplate("\$fl(1, 5, \"i+1\", \"i\", \" · \")\$", ctx))
        assertEquals("2,4,6", FormulaEngine.evalTemplate("\$fl(2, 6, \"i+2\", \"i\", \",\")\$", ctx))
        assertEquals("#2D7A36", FormulaEngine.evalTemplate("\$gv(dyn_color)\$", ctx))
        assertEquals("156", FormulaEngine.evalTemplate("\$lv(x, bi(level))\$\$lv(x) + lv(x)\$", ctx))
    }

    @Test
    fun dateMathRelativeTimeAstronomyAqiConnectivityAndTasker() {
        val ctx =
            sampleCtx().copy(
                airQuality = AirQualitySnapshot(usAqi = 42, euAqi = 30, pm25 = 9.8f, pm10 = 18.2f, ozone = 44f, label = "Good"),
                location = LocationSnapshot(lat = 12.9716, lon = 77.5946, city = "Bengaluru", country = "India"),
                network = NetworkSnapshot(wifiConnected = true, wifiSsid = "Home5G", mobileType = "5G", btEnabled = true),
                externalVars = mapOf("tasker:status" to "Deep Work"),
            )
        // 2026-07-02 + 1 day -> 2026-07-03
        assertEquals("2026-07-03", FormulaEngine.evalTemplate("\$df(\"yyyy-MM-dd\", \"a1d\")\$", ctx))
        assertEquals("2026-06-02", FormulaEngine.evalTemplate("\$df(\"yyyy-MM-dd\", \"r1M\")\$", ctx))
        assertEquals("31", FormulaEngine.evalTemplate("\$df(\"o\")\$", ctx))
        assertEquals("in 3h", FormulaEngine.evalTemplate("\$tf(\"a3h\")\$", ctx))
        assertEquals("3:0", FormulaEngine.evalTemplate("\$tf(\"a3h\", \"h:m\")\$", ctx))

        // Offline NOAA astronomy
        val sunrise = FormulaEngine.evalTemplate("\$ai(sunrise)\$", ctx)
        val sunset = FormulaEngine.evalTemplate("\$ai(sunset)\$", ctx)
        assertTrue("Expected HH:mm sunrise, got $sunrise", Regex("\\d{2}:\\d{2}").matches(sunrise))
        assertTrue("Expected HH:mm sunset, got $sunset", Regex("\\d{2}:\\d{2}").matches(sunset))
        assertEquals("Summer", FormulaEngine.evalTemplate("\$ai(season)\$", ctx))
        assertTrue(FormulaEngine.evalTemplate("\$ai(mphase)\$", ctx).isNotBlank())

        // AQI, Connectivity, Location, Tasker broadcast bridge
        assertEquals("42 · Good · 9.8", FormulaEngine.evalTemplate("\$aq(aqi)\$ · \$aq(label)\$ · \$aq(pm25)\$", ctx))
        assertEquals("CONNECTED · 5G · 1", FormulaEngine.evalTemplate("\$nc(wifi)\$ · \$nc(dtypes)\$ · \$nc(bt)\$", ctx))
        assertEquals("Bengaluru", FormulaEngine.evalTemplate("\$li(city)\$", ctx))
        assertEquals("Deep Work", FormulaEngine.evalTemplate("\$br(tasker, status)\$", ctx))
    }

    @Test
    fun textConverterMathAndColorEditorFunctions() {
        val ctx = sampleCtx()
        assertEquals("forty two", FormulaEngine.evalTemplate("\$tc(n2w, 42)\$", ctx))
        assertEquals("1st", FormulaEngine.evalTemplate("\$tc(ord, 1)\$", ctx))
        assertEquals("2nd", FormulaEngine.evalTemplate("\$tc(ord, 2)\$", ctx))
        assertEquals("3rd", FormulaEngine.evalTemplate("\$tc(ord, 3)\$", ctx))
        assertEquals("11th", FormulaEngine.evalTemplate("\$tc(ord, 11)\$", ctx))
        assertEquals("21st", FormulaEngine.evalTemplate("\$tc(ord, 21)\$", ctx))
        assertEquals("b", FormulaEngine.evalTemplate("\$tc(split, \"a,b,c\", \",\", 1)\$", ctx))
        assertEquals("item #", FormulaEngine.evalTemplate("\$tc(reg, \"item 99\", \"[0-9]+\", \"#\")\$", ctx))
        assertEquals("3", FormulaEngine.evalTemplate("\$tc(count, \"banana\", \"a\")\$", ctx))

        assertEquals("1", FormulaEngine.evalTemplate("\$mu(round, mu(sin, 90))\$", ctx))
        assertEquals("255", FormulaEngine.evalTemplate("\$mu(h2d, \"FF\")\$", ctx))
        assertEquals("FF", FormulaEngine.evalTemplate("\$mu(d2h, 255)\$", ctx))

        val lighter = FormulaEngine.evalTemplate("\$ce(\"#404040\", lum, 20)\$", ctx)
        assertTrue(lighter.startsWith("#"))
        assertTrue(lighter != "#404040")
        val comp = FormulaEngine.evalTemplate("\$ce(\"#FF0000\", comp)\$", ctx)
        assertEquals("#00FFFF", comp)
    }

    @Test
    fun namedThirdPartyApiFormulasAndDependencyDetection() {
        val ctx =
            sampleCtx().copy(
                apiFeeds =
                    mapOf(
                        "crypto" to """{"bitcoin":{"usd":95120}}""",
                        "todoist" to """[{"content":"Ship Alloy"},{"content":"Buy coffee"}]""",
                    ),
                apiUpdatedMs = mapOf("crypto" to sampleCtx().nowMs - 5 * 60_000L),
            )
        assertEquals("95120", FormulaEngine.evalTemplate("\$api(\"crypto\", \"bitcoin.usd\")\$", ctx))
        assertEquals("Ship Alloy", FormulaEngine.evalTemplate("\$api(\"todoist\", \"0.content\")\$", ctx))
        assertEquals("2", FormulaEngine.evalTemplate("\$api_len(\"todoist\", \"\")\$", ctx))
        assertEquals("5m ago", FormulaEngine.evalTemplate("\$api_age(\"crypto\")\$", ctx))
        assertEquals("N/A", FormulaEngine.evalTemplate("\$api(\"missing\", \"x\", \"N/A\")\$", ctx))

        val doc =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children =
                            listOf(
                                WidgetLayer.TextLayer(text = "BTC \$api(\"crypto\", \"bitcoin.usd\")\$ · \$api_len(\"todoist\", \"\")\$ tasks"),
                            ),
                    ),
            )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsApi)
        assertTrue(deps.needsNetwork)
        assertEquals(setOf("crypto", "todoist"), deps.apiNames)
    }

    @Test
    fun kwgtTelemetryAndSpacedMustacheDependencyDetection() {
        val ctx =
            sampleCtx().copy(
                batteryCharging = true,
                batteryWatts = 24.5f,
                batteryCurrentMa = 5800,
                batteryChargeEtaMin = 75,
                darkMode = true,
                wifiConnected = true,
            )
        assertEquals("24.5", FormulaEngine.evalTemplate("\$bi(watts)\$", ctx))
        assertEquals("1h 15m", FormulaEngine.evalTemplate("\$bi(eta)\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$bi(fast)\$", ctx))
        assertEquals("24.5W", FormulaEngine.evalTemplate("{battery.watts}", ctx))
        assertEquals("1h 15m", FormulaEngine.evalTemplate("{battery.eta}", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("{sys.dark}", ctx))
        assertEquals("Wi-Fi", FormulaEngine.evalTemplate("{net.type}", ctx))

        val doc =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children =
                            listOf(
                                WidgetLayer.TextLayer(text = "{{ time.24 }}:{{ time.sec }}"),
                                WidgetLayer.TextLayer(text = "{{ weather.temp }} · {{ aqi.value }} · {{ battery.watts }}"),
                            ),
                    ),
            )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsTime)
        assertTrue(deps.needsSeconds)
        assertTrue(deps.needsWeather)
        assertTrue(deps.needsAqi)
        assertTrue(deps.needsBattery)
    }

    @Test
    fun numericDateTokensAndNumHelperAvoidStringConcatenation() {
        val ctx = sampleCtx() // 2026-07-02 14:30:00 UTC
        assertEquals("14.5", FormulaEngine.evalTemplate("\$df(H, UTC) + df(m, UTC) / 60\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$if(df(H, UTC) >= 12 && df(H, UTC) < 18, 1, 0)\$", ctx))
        assertEquals("42.5", FormulaEngine.evalTemplate("\$num(\"40\") + num(\"2.5\")\$", ctx))
        assertEquals("14:30", FormulaEngine.evalTemplate("\$df(\"HH:mm\", UTC)\$", ctx))
        // Numeric strings (like tc(split) clock parts) add numerically, matching JS core.js & KWGT
        assertEquals("353", FormulaEngine.evalTemplate("\$tc(split, \"05:53\", \":\", 0)*60 + tc(split, \"05:53\", \":\", 1)\$", ctx))
        assertEquals("10°", FormulaEngine.evalTemplate("\$10 + \"°\"\$", ctx))
    }
}
