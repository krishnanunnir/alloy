package dev.vulcanlauncher.alloy.formula

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaExpansionTest {
    private fun sampleCtx(): FormulaContext {
        val cal =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.JULY, 2, 14, 30, 0)
                set(Calendar.MILLISECOND, 0)
            }
        return FormulaContext(
            nowMs = cal.timeInMillis,
            batteryPct = 78,
            batteryCharging = false,
            batteryChargeEtaMin = 0,
            batteryDischargeEtaMin = 342,
            cpuCores = 8,
            dndActive = true,
            dndMode = "Priority",
            audioOutput = "Bluetooth",
            displayWidthPx = 1080,
            displayHeightPx = 2340,
            displayDpi = 420,
            displayRefreshHz = 120f,
            location = LocationSnapshot(lat = 12.9716, lon = 77.5946),
            sceneVars = mapOf("myVar" to "hello", "Counter" to "42"),
            scene =
                SceneSnapshot(
                    lastEvent = "tap",
                    lastEventPayload = "focus:25",
                    lastEventMs = cal.timeInMillis - 5000L,
                    vars = mapOf("sceneKey" to "sceneValue"),
                ),
            globals = mapOf("accent" to "#E8721C", "myGlobal" to "globalValue"),
            weather =
                WeatherSnapshot(
                    city = "Bengaluru",
                    tempC = 24.4f,
                    pressureHpa = 1013.25f,
                    windDirDeg = 45,
                    precipMm = 2.5f,
                    condition = "Partly cloudy",
                ),
            apiFeeds =
                mapOf(
                    "hn" to """{"items":[{"title":"Post A","points":100},{"title":"Post B","points":200},{"title":"Post C","points":300}]}""",
                    "nums" to """[1,2,3,4,5]""",
                ),
        )
    }

    // ---- Astronomy ----

    @Test
    fun astronomyNewFields() {
        val ctx = sampleCtx()
        val alt = FormulaEngine.evalTemplate("\$ai(sol_alt)\$", ctx)
        assertTrue("sol_alt should be a number", alt.toDoubleOrNull() != null)

        val az = FormulaEngine.evalTemplate("\$ai(sol_az)\$", ctx)
        assertTrue("sol_az should be a number", az.toDoubleOrNull() != null)
        val azVal = az.toDouble()
        assertTrue("sol_az should be 0..360", azVal >= 0.0 && azVal <= 360.0)

        val noon = FormulaEngine.evalTemplate("\$ai(sol_noon)\$", ctx)
        assertTrue("sol_noon should match HH:mm", noon.matches(Regex("\\d{2}:\\d{2}")))

        val gam = FormulaEngine.evalTemplate("\$ai(golden_am)\$", ctx)
        assertTrue("golden_am should match HH:mm", gam.matches(Regex("\\d{2}:\\d{2}")))

        val gpm = FormulaEngine.evalTemplate("\$ai(golden_pm)\$", ctx)
        assertTrue("golden_pm should match HH:mm", gpm.matches(Regex("\\d{2}:\\d{2}")))

        val dpct = FormulaEngine.evalTemplate("\$ai(day_pct)\$", ctx)
        val dpctVal = dpct.toDoubleOrNull()
        assertTrue("day_pct should be 0..100", dpctVal != null && dpctVal >= 0.0 && dpctVal <= 100.0)

        val nf = FormulaEngine.evalTemplate("\$ai(next_full)\$", ctx)
        val nfVal = nf.toDoubleOrNull()
        assertTrue("next_full should be 0..29.53", nfVal != null && nfVal >= 0.0 && nfVal <= 29.53)

        val nn = FormulaEngine.evalTemplate("\$ai(next_new)\$", ctx)
        val nnVal = nn.toDoubleOrNull()
        assertTrue("next_new should be 0..29.53", nnVal != null && nnVal >= 0.0 && nnVal <= 29.53)
    }

    @Test
    fun astronomyBackwardsCompatible() {
        val ctx = sampleCtx()
        assertTrue(FormulaEngine.evalTemplate("\$ai(sunrise)\$", ctx).matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(FormulaEngine.evalTemplate("\$ai(sunset)\$", ctx).matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(FormulaEngine.evalTemplate("\$ai(dawn)\$", ctx).isNotEmpty())
        assertTrue(FormulaEngine.evalTemplate("\$ai(dusk)\$", ctx).isNotEmpty())
        assertTrue(FormulaEngine.evalTemplate("\$ai(daylight)\$", ctx).isNotEmpty())
        assertTrue(FormulaEngine.evalTemplate("\$ai(mphase)\$", ctx).isNotEmpty())
        assertTrue(FormulaEngine.evalTemplate("\$ai(season)\$", ctx).isNotEmpty())
    }

    // ---- Scene variables & events ----

    @Test
    fun sceneVariablesSv() {
        val ctx = sampleCtx()
        assertEquals("hello", FormulaEngine.evalTemplate("\$sv(myVar)\$", ctx))
        assertEquals("case-insensitive", "hello", FormulaEngine.evalTemplate("\$sv(MyVar)\$", ctx))
        assertEquals("42", FormulaEngine.evalTemplate("\$sv(Counter)\$", ctx))
        assertEquals("case-insensitive", "42", FormulaEngine.evalTemplate("\$sv(counter)\$", ctx))
        assertEquals("fallback", FormulaEngine.evalTemplate("\$sv(missing, fallback)\$", ctx))
        assertEquals("", FormulaEngine.evalTemplate("\$sv(missing)\$", ctx))
        assertEquals("from scene.vars", "sceneValue", FormulaEngine.evalTemplate("\$sv(sceneKey)\$", ctx))
    }

    @Test
    fun sceneEventsSc() {
        val ctx = sampleCtx()
        assertEquals("tap", FormulaEngine.evalTemplate("\$sc(event)\$", ctx))
        assertEquals("focus:25", FormulaEngine.evalTemplate("\$sc(event_payload)\$", ctx))
        val age = FormulaEngine.evalTemplate("\$sc(event_age)\$", ctx).toDoubleOrNull()
        assertTrue("event_age should be ~5s", age != null && age >= 4.0 && age <= 6.0)
        assertEquals("hello", FormulaEngine.evalTemplate("\$sc(var, myVar)\$", ctx))
    }

    @Test
    fun sceneEventAgeNoEvent() {
        val ctx = sampleCtx().copy(scene = SceneSnapshot())
        assertEquals("9999", FormulaEngine.evalTemplate("\$sc(event_age)\$", ctx))
        assertEquals("", FormulaEngine.evalTemplate("\$sc(event)\$", ctx))
    }

    @Test
    fun mustacheSceneAndState() {
        val ctx = sampleCtx()
        assertEquals("hello", FormulaEngine.evalTemplate("{{ scene.myVar }}", ctx))
        assertEquals("globalValue", FormulaEngine.evalTemplate("{{ state.myGlobal }}", ctx))
        assertEquals("sceneValue", FormulaEngine.evalTemplate("{{ scene.sceneKey }}", ctx))
    }

    // ---- Device & system telemetry ----

    @Test
    fun deviceTelemetrySi() {
        val ctx = sampleCtx()
        assertEquals("1", FormulaEngine.evalTemplate("\$si(dnd)\$", ctx))
        assertEquals("Priority", FormulaEngine.evalTemplate("\$si(dnd_mode)\$", ctx))
        assertEquals("Bluetooth", FormulaEngine.evalTemplate("\$si(audio_out)\$", ctx))
        assertEquals("1080", FormulaEngine.evalTemplate("\$si(screen_w)\$", ctx))
        assertEquals("2340", FormulaEngine.evalTemplate("\$si(screen_h)\$", ctx))
        assertEquals("420", FormulaEngine.evalTemplate("\$si(dpi)\$", ctx))
        assertEquals("120", FormulaEngine.evalTemplate("\$si(refresh)\$", ctx))
    }

    @Test
    fun systemCoresRm() {
        val ctx = sampleCtx()
        assertEquals("8", FormulaEngine.evalTemplate("\$rm(cores)\$", ctx))
    }

    @Test
    fun batteryRemainingBi() {
        val ctx = sampleCtx()
        assertEquals("342", FormulaEngine.evalTemplate("\$bi(rem_min)\$", ctx))
        assertEquals("5h 42m", FormulaEngine.evalTemplate("\$bi(rem_str)\$", ctx))

        val chargingCtx = ctx.copy(batteryCharging = true, batteryChargeEtaMin = 45, batteryDischargeEtaMin = 0)
        assertEquals("45", FormulaEngine.evalTemplate("\$bi(rem_min)\$", chargingCtx))
        assertEquals("45m", FormulaEngine.evalTemplate("\$bi(rem_str)\$", chargingCtx))

        val noEtaCtx = ctx.copy(batteryDischargeEtaMin = 0)
        assertEquals("--", FormulaEngine.evalTemplate("\$bi(rem_str)\$", noEtaCtx))
    }

    @Test
    fun weatherExtendedWi() {
        val ctx = sampleCtx()
        assertEquals("1013", FormulaEngine.evalTemplate("\$wi(pressure)\$", ctx))
        assertEquals("45", FormulaEngine.evalTemplate("\$wi(wind_dir)\$", ctx))
        assertEquals("NE", FormulaEngine.evalTemplate("\$wi(wind_cardinal)\$", ctx))
        assertEquals("2.5", FormulaEngine.evalTemplate("\$wi(precip)\$", ctx))

        val noWeatherCtx = ctx.copy(weather = null)
        assertEquals("--", FormulaEngine.evalTemplate("\$wi(pressure)\$", noWeatherCtx))

        val noWindCtx = ctx.copy(weather = ctx.weather?.copy(windDirDeg = -1))
        assertEquals("--", FormulaEngine.evalTemplate("\$wi(wind_dir)\$", noWindCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$wi(wind_cardinal)\$", noWindCtx))
    }

    @Test
    fun windCardinalDirections() {
        val base = sampleCtx()
        val cases =
            mapOf(
                0 to "N", 45 to "NE", 90 to "E", 135 to "SE",
                180 to "S", 225 to "SW", 270 to "W", 315 to "NW",
            )
        for ((deg, expected) in cases) {
            val ctx = base.copy(weather = base.weather?.copy(windDirDeg = deg))
            assertEquals("wind_dir=$deg", expected, FormulaEngine.evalTemplate("\$wi(wind_cardinal)\$", ctx))
        }
    }

    @Test
    fun windCardinal16Point() {
        val base = sampleCtx()
        val cases =
            mapOf(
                0 to "N", 22 to "NNE", 45 to "NE", 67 to "ENE",
                90 to "E", 112 to "ESE", 135 to "SE", 157 to "SSE",
                180 to "S", 202 to "SSW", 225 to "SW", 247 to "WSW",
                270 to "W", 292 to "WNW", 315 to "NW", 337 to "NNW",
            )
        for ((deg, expected) in cases) {
            val ctx = base.copy(weather = base.weather?.copy(windDirDeg = deg))
            assertEquals("wind_dir=$deg", expected, FormulaEngine.evalTemplate("\$wi(wind_cardinal)\$", ctx))
        }
    }

    // ---- Math & interpolation ----

    @Test
    fun lerpFunction() {
        val ctx = sampleCtx()
        assertEquals("15", FormulaEngine.evalTemplate("\$lerp(10, 20, 0.5)\$", ctx))
        assertEquals("10", FormulaEngine.evalTemplate("\$lerp(10, 20, 0)\$", ctx))
        assertEquals("20", FormulaEngine.evalTemplate("\$lerp(10, 20, 1)\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$lerp(0, 100, 0)\$", ctx))
    }

    @Test
    fun mapFunction() {
        val ctx = sampleCtx()
        assertEquals("50", FormulaEngine.evalTemplate("\$map(5, 0, 10, 0, 100)\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$map(0, 0, 10, 0, 100)\$", ctx))
        assertEquals("100", FormulaEngine.evalTemplate("\$map(10, 0, 10, 0, 100)\$", ctx))
        assertEquals("clamped high", "100", FormulaEngine.evalTemplate("\$map(15, 0, 10, 0, 100)\$", ctx))
        assertEquals("clamped low", "0", FormulaEngine.evalTemplate("\$map(-5, 0, 10, 0, 100)\$", ctx))
        assertEquals("inMax==inMin safe", "42", FormulaEngine.evalTemplate("\$map(5, 3, 3, 42, 99)\$", ctx))
    }

    @Test
    fun smoothstepFunction() {
        val ctx = sampleCtx()
        assertEquals("0", FormulaEngine.evalTemplate("\$smoothstep(0, 10, 0)\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$smoothstep(0, 10, 10)\$", ctx))
        assertEquals("0.5", FormulaEngine.evalTemplate("\$smoothstep(0, 10, 5)\$", ctx))
        assertEquals("clamped low", "0", FormulaEngine.evalTemplate("\$smoothstep(0, 10, -5)\$", ctx))
        assertEquals("clamped high", "1", FormulaEngine.evalTemplate("\$smoothstep(0, 10, 15)\$", ctx))
    }

    // ---- Unit conversion ----

    @Test
    fun unitConversionTemperature() {
        val ctx = sampleCtx()
        assertEquals("77", FormulaEngine.evalTemplate("\$unit(25, c, f)\$", ctx))
        assertEquals("25", FormulaEngine.evalTemplate("\$unit(77, f, c)\$", ctx))
        assertEquals("298.15", FormulaEngine.evalTemplate("\$unit(25, c, k)\$", ctx))
        assertEquals("25", FormulaEngine.evalTemplate("\$unit(298.15, k, c)\$", ctx))
    }

    @Test
    fun unitConversionSpeed() {
        val ctx = sampleCtx()
        assertEquals("62.14", FormulaEngine.evalTemplate("\$unit(100, kmh, mph)\$", ctx))
        assertEquals("27.78", FormulaEngine.evalTemplate("\$unit(100, kmh, ms)\$", ctx))
        assertEquals("100", FormulaEngine.evalTemplate("\$unit(62.1371, mph, kmh)\$", ctx))
    }

    @Test
    fun unitConversionDistance() {
        val ctx = sampleCtx()
        assertEquals("0.62", FormulaEngine.evalTemplate("\$unit(1, km, mi)\$", ctx))
        assertEquals("1000", FormulaEngine.evalTemplate("\$unit(1, km, m)\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$unit(1.609344, km, mi)\$", ctx))
    }

    @Test
    fun unitConversionPressure() {
        val ctx = sampleCtx()
        assertEquals("29.92", FormulaEngine.evalTemplate("\$unit(1013.25, hpa, inhg)\$", ctx))
        assertEquals("760", FormulaEngine.evalTemplate("\$unit(1013.25, hpa, mmhg)\$", ctx))
    }

    @Test
    fun unitConversionData() {
        val ctx = sampleCtx()
        assertEquals("1", FormulaEngine.evalTemplate("\$unit(1000, b, kb)\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$unit(1000, kb, mb)\$", ctx))
        assertEquals("1000", FormulaEngine.evalTemplate("\$unit(1, mb, kb)\$", ctx))
    }

    @Test
    fun unitConversionUnknown() {
        val ctx = sampleCtx()
        assertEquals("42", FormulaEngine.evalTemplate("\$unit(42, xyz, abc)\$", ctx))
    }

    // ---- Number formatting ----

    @Test
    fun fmtFunction() {
        val ctx = sampleCtx()
        assertEquals("42", FormulaEngine.evalTemplate("\$fmt(42.0, 0)\$", ctx))
        assertEquals("42.5", FormulaEngine.evalTemplate("\$fmt(42.5, 1)\$", ctx))
        assertEquals("42.50", FormulaEngine.evalTemplate("\$fmt(42.5, 2)\$", ctx))
        assertEquals("1,234.57", FormulaEngine.evalTemplate("\$fmt(1234.567, 2, 1)\$", ctx))
        assertEquals("1234.57", FormulaEngine.evalTemplate("\$fmt(1234.567, 2, 0)\$", ctx))
    }

    @Test
    fun compactFunction() {
        val ctx = sampleCtx()
        assertEquals("1.2k", FormulaEngine.evalTemplate("\$compact(1234)\$", ctx))
        assertEquals("3.4M", FormulaEngine.evalTemplate("\$compact(3400000)\$", ctx))
        assertEquals("1.1B", FormulaEngine.evalTemplate("\$compact(1100000000)\$", ctx))
        assertEquals("999", FormulaEngine.evalTemplate("\$compact(999)\$", ctx))
        assertEquals("1k", FormulaEngine.evalTemplate("\$compact(1000)\$", ctx))
    }

    @Test
    fun durFunction() {
        val ctx = sampleCtx()
        assertEquals("1h 24m", FormulaEngine.evalTemplate("\$dur(5040)\$", ctx))
        assertEquals("1:24:00", FormulaEngine.evalTemplate("\$dur(5040, clock)\$", ctx))
        assertEquals("5h", FormulaEngine.evalTemplate("\$dur(18000)\$", ctx))
        assertEquals("42m", FormulaEngine.evalTemplate("\$dur(2520)\$", ctx))
        assertEquals("30s", FormulaEngine.evalTemplate("\$dur(30)\$", ctx))
        assertEquals("0:30", FormulaEngine.evalTemplate("\$dur(30, clock)\$", ctx))
    }

    // ---- API aggregations ----

    @Test
    fun apiSumAvgMinMax() {
        val ctx = sampleCtx()
        assertEquals("600", FormulaEngine.evalTemplate("\$api_sum(\"hn\", \"items\", \"points\")\$", ctx))
        assertEquals("200", FormulaEngine.evalTemplate("\$api_avg(\"hn\", \"items\", \"points\")\$", ctx))
        assertEquals("100", FormulaEngine.evalTemplate("\$api_min(\"hn\", \"items\", \"points\")\$", ctx))
        assertEquals("300", FormulaEngine.evalTemplate("\$api_max(\"hn\", \"items\", \"points\")\$", ctx))
    }

    @Test
    fun apiAggregationsOnRawArray() {
        val ctx = sampleCtx()
        assertEquals("15", FormulaEngine.evalTemplate("\$api_sum(\"nums\", \"\", \"\")\$", ctx))
        assertEquals("3", FormulaEngine.evalTemplate("\$api_avg(\"nums\", \"\", \"\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_min(\"nums\", \"\", \"\")\$", ctx))
        assertEquals("5", FormulaEngine.evalTemplate("\$api_max(\"nums\", \"\", \"\")\$", ctx))
    }

    @Test
    fun apiAggregationsEmpty() {
        val ctx = sampleCtx()
        assertEquals("0", FormulaEngine.evalTemplate("\$api_sum(\"missing\", \"items\", \"points\")\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$api_avg(\"hn\", \"missing\", \"points\")\$", ctx))
    }

    @Test
    fun apiJoin() {
        val ctx = sampleCtx()
        assertEquals("Post A, Post B, Post C", FormulaEngine.evalTemplate("\$api_join(\"hn\", \"items\", \"title\")\$", ctx))
        assertEquals("Post A|Post B|Post C", FormulaEngine.evalTemplate("\$api_join(\"hn\", \"items\", \"title\", \"|\")\$", ctx))
    }

    @Test
    fun apiFind() {
        val ctx = sampleCtx()
        assertEquals("200", FormulaEngine.evalTemplate("\$api_find(\"hn\", \"items\", \"title\", \"Post B\", \"points\")\$", ctx))
        assertEquals("", FormulaEngine.evalTemplate("\$api_find(\"hn\", \"items\", \"title\", \"Nonexistent\", \"points\")\$", ctx))
    }

    @Test
    fun apiCountWhere() {
        val ctx = sampleCtx()
        assertEquals("2", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \">\", \"150\")\$", ctx))
        assertEquals("3", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \">=\", \"100\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"<\", \"150\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"=\", \"200\")\$", ctx))
        assertEquals("2", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"!=\", \"200\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"title\", \"contains\", \"Post A\")\$", ctx))
    }

    @Test
    fun apiCountWhereWordAliases() {
        val ctx = sampleCtx()
        // Word aliases matching Web core.js.
        assertEquals("2", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"gt\", \"150\")\$", ctx))
        assertEquals("3", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"gte\", \"100\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"lt\", \"150\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"lte\", \"100\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"eq\", \"200\")\$", ctx))
        assertEquals("2", FormulaEngine.evalTemplate("\$api_count_where(\"hn\", \"items\", \"points\", \"ne\", \"200\")\$", ctx))
    }

    // ---- Text functions (tc) ----

    @Test
    fun tcSlug() {
        val ctx = sampleCtx()
        assertEquals("hello-world", FormulaEngine.evalTemplate("\$tc(slug, \"Hello World!\")\$", ctx))
        assertEquals("foo-bar-baz", FormulaEngine.evalTemplate("\$tc(slug, \"Foo   Bar---Baz\")\$", ctx))
    }

    @Test
    fun tcReverse() {
        val ctx = sampleCtx()
        assertEquals("olleh", FormulaEngine.evalTemplate("\$tc(reverse, \"hello\")\$", ctx))
    }

    @Test
    fun tcRepeat() {
        val ctx = sampleCtx()
        assertEquals("ababab", FormulaEngine.evalTemplate("\$tc(repeat, \"ab\", 3)\$", ctx))
        assertEquals("", FormulaEngine.evalTemplate("\$tc(repeat, \"ab\", 0)\$", ctx))
        // Clamped to 32
        val result = FormulaEngine.evalTemplate("\$tc(repeat, \"x\", 100)\$", ctx)
        assertEquals(32, result.length)
    }

    @Test
    fun tcContainsStartsEnds() {
        val ctx = sampleCtx()
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(contains, \"hello world\", \"world\")\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$tc(contains, \"hello world\", \"foo\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(starts, \"hello world\", \"hello\")\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$tc(starts, \"hello world\", \"world\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(ends, \"hello world\", \"world\")\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$tc(ends, \"hello world\", \"hello\")\$", ctx))
    }

    @Test
    fun tcContainsStartsEndsCaseSensitive() {
        val ctx = sampleCtx()
        // Case-sensitive matching (aligned with Web core.js).
        assertEquals("0", FormulaEngine.evalTemplate("\$tc(contains, \"Hello World\", \"hello\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(contains, \"Hello World\", \"Hello\")\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$tc(starts, \"Hello World\", \"hello\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(starts, \"Hello World\", \"Hello\")\$", ctx))
        assertEquals("0", FormulaEngine.evalTemplate("\$tc(ends, \"Hello World\", \"WORLD\")\$", ctx))
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(ends, \"Hello World\", \"World\")\$", ctx))
        // Empty needle returns 1 (matches Web: \"\".includes(\"\") === true).
        assertEquals("1", FormulaEngine.evalTemplate("\$tc(contains, \"hello\", \"\")\$", ctx))
    }

    @Test
    fun tcRegRedosProtection() {
        val ctx = sampleCtx()
        // Normal regex still works
        assertEquals("hello", FormulaEngine.evalTemplate("\$tc(reg, \"hello123\", \"[0-9]+\", \"\")\$", ctx))
        // Nested quantifiers rejected (returns original)
        val malicious = "(a+)+"
        val input = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa!"
        val result = FormulaEngine.evalTemplate("\$tc(reg, \"$input\", \"$malicious\", \"X\")\$", ctx)
        assertEquals("ReDoS pattern should be rejected", input, result)
        // Pattern length limited
        val longPat = "a".repeat(200)
        val result2 = FormulaEngine.evalTemplate("\$tc(reg, \"aaa\", \"$longPat\", \"b\")\$", ctx)
        assertEquals("aaa", result2)
    }

    @Test
    fun tcRegInvalidPattern() {
        val ctx = sampleCtx()
        // Invalid regex returns original text
        assertEquals("hello", FormulaEngine.evalTemplate("\$tc(reg, \"hello\", \"[invalid\", \"x\")\$", ctx))
    }

    // ---- Color functions (ce) ----

    @Test
    fun ceLightenDarken() {
        val ctx = sampleCtx()
        val lightened = FormulaEngine.evalTemplate("\$ce(\"#808080\", lighten, 20)\$", ctx)
        assertTrue("lighten should produce valid hex", lightened.startsWith("#"))
        assertTrue("lighten should differ from original", lightened != "#808080")

        val darkened = FormulaEngine.evalTemplate("\$ce(\"#808080\", darken, 20)\$", ctx)
        assertTrue("darken should produce valid hex", darkened.startsWith("#"))
        assertTrue("darken should differ from original", darkened != "#808080")
    }

    @Test
    fun ceShiftHue() {
        val ctx = sampleCtx()
        val shifted = FormulaEngine.evalTemplate("\$ce(\"#FF0000\", shift_hue, 120)\$", ctx)
        assertTrue("shift_hue should produce valid hex", shifted.startsWith("#"))
        // Shifting red by 120 degrees should give green-ish
        assertTrue("shift_hue should change color", shifted != "#FF0000")

        val shifted2 = FormulaEngine.evalTemplate("\$ce(\"#FF0000\", hue, 120)\$", ctx)
        assertEquals("hue alias should match shift_hue", shifted, shifted2)
    }

    @Test
    fun ceHslComponents() {
        val ctx = sampleCtx()
        // Pure red: H=0, S=100%, L=50%
        assertEquals("0", FormulaEngine.evalTemplate("\$ce(\"#FF0000\", hsl_h)\$", ctx))
        assertEquals("100", FormulaEngine.evalTemplate("\$ce(\"#FF0000\", hsl_s)\$", ctx))
        assertEquals("50", FormulaEngine.evalTemplate("\$ce(\"#FF0000\", hsl_l)\$", ctx))
    }

    @Test
    fun ceBackwardsCompatible() {
        val ctx = sampleCtx()
        assertTrue(FormulaEngine.evalTemplate("\$ce(\"#E8721C\", alpha, 50)\$", ctx).startsWith("#"))
        assertTrue(FormulaEngine.evalTemplate("\$ce(\"#E8721C\", lum, 10)\$", ctx).startsWith("#"))
        assertTrue(FormulaEngine.evalTemplate("\$ce(\"#E8721C\", sat, 10)\$", ctx).startsWith("#"))
        assertTrue(FormulaEngine.evalTemplate("\$ce(\"#E8721C\", comp)\$", ctx).startsWith("#"))
        assertTrue(FormulaEngine.evalTemplate("\$ce(\"#E8721C\", contrast)\$", ctx).startsWith("#"))
        assertTrue(FormulaEngine.evalTemplate("\$ce(\"#E8721C\", invert)\$", ctx).startsWith("#"))
    }

    // ---- Mustache pipes ----

    @Test
    fun mustachePipesBasic() {
        val ctx = sampleCtx()
        assertEquals("HELLO", FormulaEngine.evalTemplate("{{ \"hello\" | upper }}", ctx))
        assertEquals("hello", FormulaEngine.evalTemplate("{{ \"HELLO\" | lower }}", ctx))
        assertEquals("Hello World", FormulaEngine.evalTemplate("{{ \"hello world\" | cap }}", ctx))
        assertEquals("  hello  ".trim(), FormulaEngine.evalTemplate("{{ \"  hello  \" | trim }}", ctx))
    }

    @Test
    fun mustachePipeAliases() {
        val ctx = sampleCtx()
        // Web-aligned pipe aliases.
        assertEquals("HELLO", FormulaEngine.evalTemplate("{{ \"hello\" | uppercase }}", ctx))
        assertEquals("hello", FormulaEngine.evalTemplate("{{ \"HELLO\" | lowercase }}", ctx))
        assertEquals("Hello World", FormulaEngine.evalTemplate("{{ \"hello world\" | capitalize }}", ctx))
        assertEquals("43", FormulaEngine.evalTemplate("{{ 42.7 | int }}", ctx))
    }

    @Test
    fun mustacheDefaultPipePreservesCase() {
        val ctx = sampleCtx()
        // The default value must preserve original case (not lowercased).
        assertEquals("HelloWorld", FormulaEngine.evalTemplate("{{ \"\" | default:HelloWorld }}", ctx))
        assertEquals("MyValue", FormulaEngine.evalTemplate("{{ \"\" | default:MyValue }}", ctx))
        assertEquals("value", FormulaEngine.evalTemplate("{{ \"value\" | default:Fallback }}", ctx))
    }

    @Test
    fun mustachePipesNumeric() {
        val ctx = sampleCtx()
        assertEquals("43", FormulaEngine.evalTemplate("{{ 42.7 | round }}", ctx))
        assertEquals("42", FormulaEngine.evalTemplate("{{ 42.7 | floor }}", ctx))
        assertEquals("43", FormulaEngine.evalTemplate("{{ 42.2 | ceil }}", ctx))
        assertEquals("42.7", FormulaEngine.evalTemplate("{{ -42.7 | abs }}", ctx))
        assertEquals("50%", FormulaEngine.evalTemplate("{{ 50 | percent }}", ctx))
    }

    @Test
    fun mustachePipesConversion() {
        val ctx = sampleCtx()
        assertEquals("77", FormulaEngine.evalTemplate("{{ 25 | c2f }}", ctx))
        assertEquals("25", FormulaEngine.evalTemplate("{{ 77 | f2c }}", ctx))
        assertEquals("62.1", FormulaEngine.evalTemplate("{{ 100 | km2mi }}", ctx))
        assertEquals("160.9", FormulaEngine.evalTemplate("{{ 100 | mi2km }}", ctx))
    }

    @Test
    fun mustachePipesFormat() {
        val ctx = sampleCtx()
        assertEquals("1.2k", FormulaEngine.evalTemplate("{{ 1234 | compact }}", ctx))
        assertEquals("42.50", FormulaEngine.evalTemplate("{{ 42.5 | fixed:2 }}", ctx))
        assertEquals("0042", FormulaEngine.evalTemplate("{{ 42 | pad:4 }}", ctx))
        assertEquals("he…", FormulaEngine.evalTemplate("{{ \"hello\" | truncate:3 }}", ctx))
        assertEquals("fallback", FormulaEngine.evalTemplate("{{ \"\" | default:fallback }}", ctx))
        assertEquals("value", FormulaEngine.evalTemplate("{{ \"value\" | default:fallback }}", ctx))
    }

    @Test
    fun mustachePipesDur() {
        val ctx = sampleCtx()
        assertEquals("1h 24m", FormulaEngine.evalTemplate("{{ 5040 | dur }}", ctx))
    }

    @Test
    fun mustachePipesChained() {
        val ctx = sampleCtx()
        assertEquals("1.2K", FormulaEngine.evalTemplate("{{ 1234 | compact | upper }}", ctx))
        assertEquals("77.0", FormulaEngine.evalTemplate("{{ 25 | c2f | fixed:1 }}", ctx))
    }

    // ---- FormulaAnalyzer ----

    @Test
    fun analyzerDetectsSv() {
        val doc = dev.vulcanlauncher.alloy.model.WidgetDocument(
            root = dev.vulcanlauncher.alloy.model.WidgetLayer.OverlapGroup(children = listOf(dev.vulcanlauncher.alloy.model.WidgetLayer.TextLayer(text = "\$sv(myVar)\$"))),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("sv() should trigger DEP_SCENE", deps.needsScene)
    }

    @Test
    fun analyzerDetectsApiAggregations() {
        val doc = dev.vulcanlauncher.alloy.model.WidgetDocument(
            root = dev.vulcanlauncher.alloy.model.WidgetLayer.OverlapGroup(children = listOf(dev.vulcanlauncher.alloy.model.WidgetLayer.TextLayer(text = "\$api_sum(\"hn\", \"items\", \"points\")\$"))),
        )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue("api_sum should trigger DEP_API", deps.needsApi)
        assertTrue("api_sum should capture api name", deps.apiNames.contains("hn"))
    }
}
