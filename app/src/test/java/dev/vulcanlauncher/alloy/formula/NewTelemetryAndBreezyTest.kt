package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.data.BuiltinPresets
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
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

    @Test
    fun dataUsageSignalAmbientSensorsAndBatteryExtrasEvaluateAccurately() {
        val ctx =
            FormulaContext(
                batteryChargeEtaMin = 42,
                batteryCycles = 142,
                batteryHealth = "Good",
                network =
                    NetworkSnapshot(
                        wifiConnected = true,
                        wifiSignalPct = 88,
                        wifiLevel = 4,
                        wifiRssi = -56,
                        cellLevel = 3,
                        mobileConnected = true,
                    ),
                dataUsage =
                    DataUsageSnapshot(
                        mobileTodayBytes = 245_000_000L,
                        mobileMonthBytes = 4_200_000_000L,
                        wifiTodayBytes = 1_100_000_000L,
                        wifiMonthBytes = 42_800_000_000L,
                        source = "usage",
                    ),
                ambientSensors =
                    AmbientSensorsSnapshot(
                        lux = 340.4f,
                        pressureHpa = 1001.3f,
                    ),
            )

        // Data usage ($ts$)
        assertEquals("245 MB", FormulaEngine.evalTemplate("\$ts(mobile_today)\$", ctx))
        assertEquals("245 MB", FormulaEngine.evalTemplate("\$ts(mt)\$", ctx))
        assertEquals("4.2 GB", FormulaEngine.evalTemplate("\$ts(mobile_month)\$", ctx))
        assertEquals("4.2 GB", FormulaEngine.evalTemplate("\$ts(mm)\$", ctx))
        assertEquals("1.1 GB", FormulaEngine.evalTemplate("\$ts(wifi_today)\$", ctx))
        assertEquals("42.8 GB", FormulaEngine.evalTemplate("\$ts(wifi_month)\$", ctx))
        assertEquals("1.3 GB", FormulaEngine.evalTemplate("\$ts(total_today)\$", ctx))
        assertEquals("47 GB", FormulaEngine.evalTemplate("\$ts(total_month)\$", ctx))
        assertEquals("245000000", FormulaEngine.evalTemplate("\$ts(mobile_today_bytes)\$", ctx))
        assertEquals("4200000000", FormulaEngine.evalTemplate("\$ts(mm_bytes)\$", ctx))
        assertEquals("1100000000", FormulaEngine.evalTemplate("\$ts(wt_bytes)\$", ctx))
        assertEquals("42800000000", FormulaEngine.evalTemplate("\$ts(wm_bytes)\$", ctx))
        assertEquals("1345000000", FormulaEngine.evalTemplate("\$ts(tt_bytes)\$", ctx))
        assertEquals("47000000000", FormulaEngine.evalTemplate("\$ts(tm_bytes)\$", ctx))
        assertEquals("usage", FormulaEngine.evalTemplate("\$ts(source)\$", ctx))

        // Signal strength ($nc$)
        assertEquals("3", FormulaEngine.evalTemplate("\$nc(csig)\$", ctx))
        assertEquals("3", FormulaEngine.evalTemplate("\$nc(clevel)\$", ctx))
        assertEquals("4", FormulaEngine.evalTemplate("\$nc(wlevel)\$", ctx))
        assertEquals("-56", FormulaEngine.evalTemplate("\$nc(wrssi)\$", ctx))
        assertEquals("88", FormulaEngine.evalTemplate("\$nc(wsig)\$", ctx))

        // Ambient sensors ($si$)
        assertEquals("340", FormulaEngine.evalTemplate("\$si(lux)\$", ctx))
        assertEquals("1001.3", FormulaEngine.evalTemplate("\$si(pressure)\$", ctx))
        assertEquals("1001.3", FormulaEngine.evalTemplate("\$si(baro)\$", ctx))
        assertEquals("100", FormulaEngine.evalTemplate("\$si(altitude)\$", ctx))
        assertEquals("100", FormulaEngine.evalTemplate("\$si(alt)\$", ctx))

        // Battery extras ($bi$)
        assertEquals("42m", FormulaEngine.evalTemplate("\$bi(eta)\$", ctx))
        assertEquals("142", FormulaEngine.evalTemplate("\$bi(cycles)\$", ctx))
        assertEquals("142", FormulaEngine.evalTemplate("\$bi(cycle_count)\$", ctx))
        assertEquals("Good", FormulaEngine.evalTemplate("\$bi(health)\$", ctx))
    }

    @Test
    fun unavailableTelemetryReturnsDashFallbackAndHelpersAreAccurate() {
        val emptyCtx = FormulaContext()
        assertEquals("--", FormulaEngine.evalTemplate("\$ts(mobile_today)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$ts(mt_bytes)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$ts(total_month)\$", emptyCtx))
        assertEquals("boot", FormulaEngine.evalTemplate("\$ts(source)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$nc(csig)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$nc(wlevel)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$nc(wrssi)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$si(lux)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$si(pressure)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$si(altitude)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$bi(cycles)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$bi(health)\$", emptyCtx))

        // Explicit negative altitude (below sea level when pressure > 1013.25 hPa)
        val belowSea = FormulaContext(ambientSensors = AmbientSensorsSnapshot(pressureHpa = 1025.0f))
        assertTrue(FormulaEngine.evalTemplate("\$si(altitude)\$", belowSea).toInt() < 0)

        // Format bytes edge cases
        assertEquals("--", FormulaEngine.formatBytes(-1L))
        assertEquals("0 B", FormulaEngine.formatBytes(0L))
        assertEquals("512 B", FormulaEngine.formatBytes(512L))
        assertEquals("2 KB", FormulaEngine.formatBytes(1_500L))
        assertEquals("12.3 MB", FormulaEngine.formatBytes(12_340_000L))
        assertEquals("1.5 GB", FormulaEngine.formatBytes(1_540_000_000L))

        // Wi-Fi RSSI conversion helpers
        assertEquals(-1, wifiRssiToLevel(-127))
        assertEquals(0, wifiRssiToLevel(-95))
        assertEquals(1, wifiRssiToLevel(-85))
        assertEquals(2, wifiRssiToLevel(-72))
        assertEquals(3, wifiRssiToLevel(-60))
        assertEquals(4, wifiRssiToLevel(-50))
        assertEquals(0, wifiRssiToPct(-127))
        assertEquals(0, wifiRssiToPct(-100))
        assertEquals(50, wifiRssiToPct(-75))
        assertEquals(100, wifiRssiToPct(-50))

        // Barometric altitude helper
        assertEquals(0f, pressureToAltitudeMeters(1013.25f), 0.1f)
        assertTrue(pressureToAltitudeMeters(Float.NaN).isNaN())
        assertTrue(pressureToAltitudeMeters(0f).isNaN())

        // FormulaAnalyzer treats $ts(...)$ as offline system telemetry
        val doc =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children = listOf(WidgetLayer.TextLayer(text = "\$ts(mobile_today)\$")),
                    ),
            )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsSystem)
        assertFalse(deps.needsNetwork)
    }
}
