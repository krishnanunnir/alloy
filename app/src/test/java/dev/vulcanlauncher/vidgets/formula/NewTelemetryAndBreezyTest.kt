package dev.vulcanlauncher.vidgets.formula

import dev.vulcanlauncher.vidgets.data.BuiltinPresets
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.CodecResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewTelemetryAndBreezyTest {
    @Test
    fun breezyWeatherParsesGadgetbridgeKelvinPayloadAndAqi() {
        val json =
            """
            {
              "timestamp": 1733814000,
              "location": "Bengaluru",
              "currentTemp": 298.15,
              "feelsLikeTemp": 299.65,
              "currentConditionCode": 500,
              "currentCondition": "Light Rain",
              "humidity": 78,
              "windSpeed": 14.5,
              "uvIndex": 4.2,
              "precipProbability": 65,
              "sunRise": 1733791800,
              "sunSet": 1733833200,
              "airQuality": { "aqi": 42, "pm25": 9.8, "pm10": 18.2, "o3": 34.0 },
              "forecasts": [
                { "minTemp": 291.15, "maxTemp": 300.15, "conditionCode": 800, "precipProbability": 10 },
                { "minTemp": 290.15, "maxTemp": 297.15, "conditionCode": 200, "precipProbability": 80 }
              ],
              "hourly": [
                { "timestamp": 1733817600, "temp": 299.15, "conditionCode": 801, "precipProbability": 20 }
              ]
            }
            """.trimIndent()

        val res = BreezyWeatherParser.parse(json, nowMs = 1733814000_000L)
        assertNotNull(res)
        val w = res!!.weather
        assertEquals("Bengaluru", w.city)
        assertEquals(25.0f, w.tempC, 0.1f)
        assertEquals(26.5f, w.feelsLikeC, 0.1f)
        assertEquals(63, w.weatherCode)
        assertEquals("rain", w.icon)
        assertEquals(78, w.humidityPct)
        assertEquals(2, w.daily.size)
        assertEquals("Today", w.daily[0].dayName)
        assertEquals(27.0f, w.daily[0].maxC, 0.1f)
        assertEquals(95, w.daily[1].weatherCode)
        assertEquals(1, w.hourly.size)
        assertEquals(26.0f, w.hourly[0].tempC, 0.1f)

        val aqi = res.airQuality
        assertNotNull(aqi)
        assertEquals(42, aqi!!.usAqi)
        assertEquals("Good", aqi.label)
    }

    @Test
    fun breezyWeatherRejectsMalformedOrOversizedPayloads() {
        assertNull(BreezyWeatherParser.parse(""))
        assertNull(BreezyWeatherParser.parse("{not-json"))
        assertNull(BreezyWeatherParser.parse("""{"location":"Nowhere"}"""))
        assertNull(BreezyWeatherParser.parse("a".repeat(300 * 1024)))
    }

    @Test
    fun bluetoothUsageAndHealthFormulasEvaluateAccurately() {
        val ctx =
            FormulaContext(
                bluetoothDevices =
                    listOf(
                        BluetoothDeviceSnapshot("Pixel Buds Pro", "AA:BB", 85, "earbuds", true),
                        BluetoothDeviceSnapshot("Galaxy Watch", "CC:DD", 62, "watch", true),
                    ),
                screenTime =
                    ScreenTimeSnapshot(
                        totalMinutes = 134,
                        pickups = 28,
                        topApps =
                            listOf(
                                AppUsageSnapshot("com.android.chrome", "Chrome", 48, 36),
                                AppUsageSnapshot("com.whatsapp", "Messages", 31, 23),
                            ),
                    ),
                health =
                    HealthSnapshot(
                        stepsToday = 7420,
                        stepGoal = 10_000,
                        heartRateBpm = 68,
                        sleepMinutes = 445,
                        activeCalories = 296,
                        stepsWeek = listOf(5400, 7800, 6200, 9100, 8400, 10200, 7420),
                    ),
            )

        assertEquals("2", FormulaEngine.evalTemplate("\$bt(count)\$", ctx))
        assertEquals("Pixel Buds Pro", FormulaEngine.evalTemplate("\$bt(name, 0)\$", ctx))
        assertEquals("85", FormulaEngine.evalTemplate("\$bt(bat, 0)\$", ctx))
        assertEquals("watch", FormulaEngine.evalTemplate("\$bt(type, 1)\$", ctx))
        assertEquals("Pixel Buds Pro 85%", FormulaEngine.evalTemplate("\$bt(summary)\$", ctx))

        assertEquals("2h 14m", FormulaEngine.evalTemplate("\$ut(total)\$", ctx))
        assertEquals("134", FormulaEngine.evalTemplate("\$ut(mins)\$", ctx))
        assertEquals("2.2", FormulaEngine.evalTemplate("\$ut(hours)\$", ctx))
        assertEquals("28", FormulaEngine.evalTemplate("\$ut(pickups)\$", ctx))
        assertEquals("Chrome", FormulaEngine.evalTemplate("\$ut(app, 0)\$", ctx))
        assertEquals("48m", FormulaEngine.evalTemplate("\$ut(app_time, 0)\$", ctx))
        assertEquals("36", FormulaEngine.evalTemplate("\$ut(app_pct, 0)\$", ctx))

        assertEquals("7420", FormulaEngine.evalTemplate("\$hc(steps)\$", ctx))
        assertEquals("10000", FormulaEngine.evalTemplate("\$hc(goal)\$", ctx))
        assertEquals("74", FormulaEngine.evalTemplate("\$hc(pct)\$", ctx))
        assertEquals("68", FormulaEngine.evalTemplate("\$hc(hr)\$", ctx))
        assertEquals("7h 25m", FormulaEngine.evalTemplate("\$hc(sleep)\$", ctx))
        assertEquals("296", FormulaEngine.evalTemplate("\$hc(cal)\$", ctx))
    }

    @Test
    fun smartStackPresetAnalyzesAsOfflineLocalTelemetryAndRoundTrips() {
        val doc = BuiltinPresets.smartStackHub()
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsHealth)
        assertTrue(deps.needsUsage)
        assertTrue(deps.needsBluetooth)
        assertFalse(deps.needsNetwork)
        assertTrue(deps.summaryBadges().contains("Offline"))

        val json = WidgetCodec.encodeJson(doc)
        val decoded = WidgetCodec.decodeAny(json)
        assertTrue(decoded is CodecResult.Ok)
        assertEquals(doc.name, (decoded as CodecResult.Ok).value.name)
    }
}
