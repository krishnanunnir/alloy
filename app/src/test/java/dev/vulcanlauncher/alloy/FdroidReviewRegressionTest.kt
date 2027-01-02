package dev.vulcanlauncher.alloy

import dev.vulcanlauncher.alloy.data.AppPrefs
import dev.vulcanlauncher.alloy.data.UpdateMode
import dev.vulcanlauncher.alloy.data.computePrefsChangeFetchPlan
import dev.vulcanlauncher.alloy.formula.AstronomyCalculator
import dev.vulcanlauncher.alloy.formula.CalendarSupport
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.LocationSnapshot
import dev.vulcanlauncher.alloy.model.WidgetBackupBundle
import dev.vulcanlauncher.alloy.model.WidgetBackupPack
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FdroidReviewRegressionTest {
    @Test
    fun defaultPrefsHasNoSilentBengaluruCity() {
        val prefs = AppPrefs()
        assertEquals("", prefs.weatherCity)
        assertFalse(prefs.hasWeatherCity)
        assertFalse(LocationSnapshot().isConfigured)

        val ctx = FormulaContext()
        assertEquals("", FormulaEngine.evalTemplate("\$li(city)\$", ctx))
        assertEquals("", FormulaEngine.evalTemplate("\$li(lat)\$", ctx))
        assertEquals("", FormulaEngine.evalTemplate("\$li(lon)\$", ctx))
    }

    @Test
    fun unconfiguredSunTimesEstimateFromDeviceTimeZoneInChicago() {
        val chicago = TimeZone.getTimeZone("America/Chicago")
        val dec29Noon =
            Calendar.getInstance(chicago).apply {
                clear()
                set(2026, Calendar.DECEMBER, 29, 12, 0, 0)
            }.timeInMillis

        val snap = AstronomyCalculator.compute(dec29Noon, Double.NaN, Double.NaN, chicago)
        val riseHour = snap.sunrise.substringBefore(':').toInt()
        val setHour = snap.sunset.substringBefore(':').toInt()
        assertTrue("Expected morning sunrise in Chicago, got ${snap.sunrise}", riseHour in 6..8)
        assertTrue("Expected afternoon sunset in Chicago, got ${snap.sunset}", setHour in 16..18)
        assertTrue("Expected midday to be daytime in Chicago", snap.isDay)
    }

    @Test
    fun formulaAnalyzerDetectsAstronomyDependency() {
        val doc =
            WidgetDocument(
                id = "horizon_test",
                name = "Horizon",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children = listOf(WidgetLayer.TextLayer(id = "t1", text = "↑ \$ai(sunrise)\$")),
                    ),
            )
        val deps = FormulaAnalyzer.analyze(doc)
        assertTrue(deps.needsAstronomy)
        assertFalse(deps.needsWeather)
    }

    @Test
    fun backupPackRoundTripsPrefsAndHabitCountersState() {
        val prefsJson =
            """
            {
              "offlineOnly": true,
              "weatherCity": "Chicago",
              "weatherLat": 41.8781,
              "weatherLon": -87.6298,
              "refreshIntervalMin": 60,
              "studioUrl": "https://alloy.vulcanlauncher.dev/",
              "taskerBridgeEnabled": false,
              "updateMode": "conservative"
            }
            """.trimIndent()
        val stateJson =
            """
            {
              "counters": { "water": 6, "Invalid Key!": 12, "huge": 500000 },
              "counterDays": {
                "water": { "2026-12-28": 5, "2026-12-29": 6, "bad-date": 99 }
              },
              "timers": {
                "focus": { "targetMs": 0, "remainingMs": 900000, "running": false }
              }
            }
            """.trimIndent()

        val bytes =
            WidgetBackupPack.encodePack(
                WidgetBackupBundle(prefsJson = prefsJson, stateJson = stateJson),
            )
        val decoded = WidgetBackupPack.decodePack(bytes)
        assertTrue(decoded is dev.vulcanlauncher.alloy.model.CodecResult.Ok)
        val bundle = (decoded as dev.vulcanlauncher.alloy.model.CodecResult.Ok).value

        val parsedPrefs = WidgetBackupPack.parsePrefsJson(bundle.prefsJson)
        assertNotNull(parsedPrefs)
        assertTrue(parsedPrefs!!.offlineOnly == true)
        assertEquals("Chicago", parsedPrefs.weatherCity)
        assertEquals(41.8781, parsedPrefs.weatherLat, 0.0001)
        assertEquals(-87.6298, parsedPrefs.weatherLon, 0.0001)
        assertEquals(60, parsedPrefs.refreshIntervalMin)
        assertEquals(false, parsedPrefs.taskerBridgeEnabled)
        assertEquals("conservative", parsedPrefs.updateModeId)

        val sanitizedState = WidgetBackupPack.sanitizeStateJson(bundle.stateJson)
        assertNotNull(sanitizedState)
        val counters = sanitizedState!!.getJSONObject("counters")
        assertEquals(6, counters.getInt("water"))
        assertEquals(99_999, counters.getInt("huge"))
        val waterDays = sanitizedState.getJSONObject("counterDays").getJSONObject("water")
        assertEquals(6, waterDays.getInt("2026-12-29"))
        assertFalse(waterDays.has("bad-date"))
        val focusTimer = sanitizedState.getJSONObject("timers").getJSONObject("focus")
        assertEquals(900_000L, focusTimer.getLong("remainingMs"))
    }

    @Test
    fun allDayCalendarEventSurvivesPast1800InChicagoAndShowsDayForFutureEvents() {
        val utc = TimeZone.getTimeZone("UTC")
        val chicago = TimeZone.getTimeZone("America/Chicago")

        // Android CalendarContract stores all-day event on 2026-12-29 as UTC midnight -> next UTC midnight.
        val dec29Utc = Calendar.getInstance(utc).apply { clear(); set(2026, Calendar.DECEMBER, 29, 0, 0, 0) }.timeInMillis
        val dec30Utc = Calendar.getInstance(utc).apply { clear(); set(2026, Calendar.DECEMBER, 30, 0, 0, 0) }.timeInMillis
        val dec31Utc = Calendar.getInstance(utc).apply { clear(); set(2026, Calendar.DECEMBER, 31, 0, 0, 0) }.timeInMillis
        val jan01Utc = Calendar.getInstance(utc).apply { clear(); set(2027, Calendar.JANUARY, 1, 0, 0, 0) }.timeInMillis

        // 2026-12-29 18:30 CST (past 2026-12-30T00:00:00Z, when the old check wrongly dropped it).
        val chicagoEvening =
            Calendar.getInstance(chicago).apply {
                clear()
                set(2026, Calendar.DECEMBER, 29, 18, 30, 0)
            }.timeInMillis

        val todayEv =
            CalendarSupport.normalizeEvent(
                titleRaw = "Winter Break",
                rawBeginMs = dec29Utc,
                rawEndMs = dec30Utc,
                allDay = true,
                locationRaw = "",
                nowMs = chicagoEvening,
                tz = chicago,
            )
        assertNotNull("All-day event must still be visible at 18:30 CST", todayEv)
        assertTrue(CalendarSupport.isEventToday(todayEv!!, chicagoEvening, chicago))
        assertEquals("All day", CalendarSupport.formatAllDayStartLabel(todayEv, chicagoEvening, chicago, Locale.US))

        // At 00:05 CST on Dec 30, Dec 29's all-day event has ended.
        val chicagoNextDay =
            Calendar.getInstance(chicago).apply {
                clear()
                set(2026, Calendar.DECEMBER, 30, 0, 5, 0)
            }.timeInMillis
        assertNull(
            CalendarSupport.normalizeEvent(
                titleRaw = "Winter Break",
                rawBeginMs = dec29Utc,
                rawEndMs = dec30Utc,
                allDay = true,
                locationRaw = "",
                nowMs = chicagoNextDay,
                tz = chicago,
            ),
        )

        // Two days away (Thu Dec 31 from Tue Dec 29) must include the day name.
        val twoDaysAway =
            CalendarSupport.normalizeEvent(
                titleRaw = "New Year's Eve",
                rawBeginMs = dec31Utc,
                rawEndMs = jan01Utc,
                allDay = true,
                locationRaw = "",
                nowMs = chicagoEvening,
                tz = chicago,
            )
        assertNotNull(twoDaysAway)
        assertFalse(CalendarSupport.isEventToday(twoDaysAway!!, chicagoEvening, chicago))
        assertEquals("Thu · All day", CalendarSupport.formatAllDayStartLabel(twoDaysAway, chicagoEvening, chicago, Locale.US))

        // FormulaEngine $ci(start, i)$ uses the same formatting (respecting local TZ).
        val defaultTz = TimeZone.getDefault()
        val nowLocal = Calendar.getInstance(defaultTz).apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayLocalStart = Calendar.getInstance(defaultTz).apply {
            timeInMillis = nowLocal
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val tomorrowLocalStart = Calendar.getInstance(defaultTz).apply {
            timeInMillis = todayLocalStart; add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val inTwoDaysLocalStart = Calendar.getInstance(defaultTz).apply {
            timeInMillis = todayLocalStart; add(Calendar.DAY_OF_YEAR, 2)
        }.timeInMillis
        val inThreeDaysLocalStart = Calendar.getInstance(defaultTz).apply {
            timeInMillis = todayLocalStart; add(Calendar.DAY_OF_YEAR, 3)
        }.timeInMillis
        val ctx =
            FormulaContext(
                nowMs = nowLocal,
                calendarEvents =
                    listOf(
                        dev.vulcanlauncher.alloy.formula.CalendarEventSnapshot("Today All Day", todayLocalStart, tomorrowLocalStart, allDay = true),
                        dev.vulcanlauncher.alloy.formula.CalendarEventSnapshot("Future All Day", inTwoDaysLocalStart, inThreeDaysLocalStart, allDay = true),
                    ),
            )
        assertEquals("All day", FormulaEngine.evalTemplate("\$ci(start, 0)\$", ctx))
        val futureStart = FormulaEngine.evalTemplate("\$ci(start, 1)\$", ctx)
        assertTrue("Expected weekday prefix on future all-day event, got '$futureStart'", futureStart.endsWith(" · All day") && futureStart.length > " · All day".length)
    }

    @Test
    fun updatePrefsDoesNotContactOpenMeteoWithoutWeatherWidgetOrCityChange() {
        val chicagoPrefs = AppPrefs(weatherCity = "Chicago", weatherLat = 41.88, weatherLon = -87.63)

        // Changing update mode never triggers Open-Meteo, with or without a weather widget.
        val modeChangeNoWidget =
            computePrefsChangeFetchPlan(
                previous = chicagoPrefs,
                next = chicagoPrefs.copy(updateMode = UpdateMode.CONSERVATIVE),
                activeNeedsWeather = false,
                activeNeedsAqi = false,
            )
        assertFalse(modeChangeNoWidget.fetchWeather)
        assertFalse(modeChangeNoWidget.fetchAirQuality)

        val modeChangeWithWidget =
            computePrefsChangeFetchPlan(
                previous = chicagoPrefs,
                next = chicagoPrefs.copy(updateMode = UpdateMode.RELIABLE),
                activeNeedsWeather = true,
                activeNeedsAqi = true,
            )
        assertFalse(modeChangeWithWidget.fetchWeather)
        assertFalse(modeChangeWithWidget.fetchAirQuality)

        // Going back online with no weather widget never triggers Open-Meteo.
        val onlineNoWidget =
            computePrefsChangeFetchPlan(
                previous = chicagoPrefs.copy(offlineOnly = true),
                next = chicagoPrefs.copy(offlineOnly = false),
                activeNeedsWeather = false,
                activeNeedsAqi = false,
            )
        assertFalse(onlineNoWidget.fetchWeather)

        // Going back online WITH an active weather widget and configured city DOES fetch weather.
        val onlineWithWidget =
            computePrefsChangeFetchPlan(
                previous = chicagoPrefs.copy(offlineOnly = true),
                next = chicagoPrefs.copy(offlineOnly = false),
                activeNeedsWeather = true,
                activeNeedsAqi = false,
            )
        assertTrue(onlineWithWidget.fetchWeather)
        assertFalse(onlineWithWidget.fetchAirQuality)

        // Going back online with NO city configured never triggers Open-Meteo.
        val onlineNoCity =
            computePrefsChangeFetchPlan(
                previous = AppPrefs(offlineOnly = true),
                next = AppPrefs(offlineOnly = false),
                activeNeedsWeather = true,
                activeNeedsAqi = true,
            )
        assertFalse(onlineNoCity.fetchWeather)
        assertFalse(onlineNoCity.fetchAirQuality)

        // Choosing a city while previewing a weather widget fetches immediately, but not when idle.
        val pickCityIdle =
            computePrefsChangeFetchPlan(
                previous = AppPrefs(),
                next = chicagoPrefs,
                activeNeedsWeather = false,
                activeNeedsAqi = false,
                viewingNeedsWeather = false,
            )
        assertFalse(pickCityIdle.fetchWeather)

        val pickCityViewingWeather =
            computePrefsChangeFetchPlan(
                previous = AppPrefs(),
                next = chicagoPrefs,
                activeNeedsWeather = false,
                activeNeedsAqi = false,
                viewingNeedsWeather = true,
            )
        assertTrue(pickCityViewingWeather.fetchWeather)
    }

    @Test
    fun lanHttpStrictPrivateHostGuardAndStudioUrlValidation() {
        // Cleartext HTTP with allowLocalLan=true is strictly limited to private LAN / .local hosts.
        assertTrue(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("http://192.168.1.50:8123/api/states", allowLocalLan = true))
        assertTrue(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("http://10.0.0.5:8080/status", allowLocalLan = true))
        assertTrue(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("http://homeassistant.local:8123/api", allowLocalLan = true))
        assertTrue(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("http://nas:9000/api", allowLocalLan = true))
        assertTrue(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("https://api.example.com/v1", allowLocalLan = true))
        assertFalse(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("http://api.example.com/v1", allowLocalLan = true))
        assertFalse(dev.vulcanlauncher.alloy.data.isAllowedApiUrl("http://8.8.8.8/api", allowLocalLan = true))

        // Studio URL validation blocks localhost subdomain/userinfo spoofing.
        assertTrue(WidgetBackupPack.isValidStudioUrl("https://alloy.vulcanlauncher.dev/"))
        assertTrue(WidgetBackupPack.isValidStudioUrl("http://localhost:5173/"))
        assertTrue(WidgetBackupPack.isValidStudioUrl("http://127.0.0.1:4173/"))
        assertFalse(WidgetBackupPack.isValidStudioUrl("http://localhost.evil.com/"))
        assertFalse(WidgetBackupPack.isValidStudioUrl("http://localhost@evil.com/"))
        assertFalse(WidgetBackupPack.isValidStudioUrl("http://example.com/"))
    }

    @Test
    fun emptyBackupJsonDoesNotWipeSettingsOrHabits() {
        assertNull(WidgetBackupPack.parsePrefsJson("{}"))
        assertNull(WidgetBackupPack.sanitizeStateJson("{}"))
    }

    @Test
    fun timedFutureCalendarEventIncludesDayAndPlainTextDoesNotTriggerAnalyzer() {
        val chicago = TimeZone.getTimeZone("America/Chicago")
        val tueNoon = Calendar.getInstance(chicago).apply { clear(); set(2026, Calendar.DECEMBER, 29, 12, 0, 0) }.timeInMillis
        val thu0930 = Calendar.getInstance(chicago).apply { clear(); set(2026, Calendar.DECEMBER, 31, 9, 30, 0) }.timeInMillis
        val thu1030 = Calendar.getInstance(chicago).apply { clear(); set(2026, Calendar.DECEMBER, 31, 10, 30, 0) }.timeInMillis
        val futureTimed = dev.vulcanlauncher.alloy.formula.CalendarEventSnapshot("Dentist", thu0930, thu1030, allDay = false)
        assertEquals("Thu 09:30", CalendarSupport.formatEventStartLabel(futureTimed, tueNoon, chicago, Locale.US))

        // Plain prose labels and URLs must not falsely trigger weather or API dependencies.
        val plainDoc =
            WidgetDocument(
                id = "plain_label",
                name = "Note",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.TextLayer(id = "t1", text = "Weather. Check api.open-meteo.com"),
                            ),
                    ),
            )
        val deps = FormulaAnalyzer.analyze(plainDoc)
        assertFalse(deps.needsWeather)
        assertFalse(deps.needsApi)
        assertTrue(deps.apiNames.isEmpty())
    }

    @Test
    fun cyclicBraceGlobalsAndQuestionMarkRedosAreBoundedAndPolarDayNightWorks() {
        val cyclicCtx = FormulaContext(globals = mapOf("a" to "{param.b}", "b" to "{param.a}"))
        val out = FormulaEngine.evalTemplate("{param.a}", cyclicCtx)
        assertTrue(out.isNotEmpty())

        // Question-mark ReDoS pattern must be rejected instead of hanging.
        val redos = FormulaEngine.evalTemplate("\$tc(reg, \"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa!\", \"(a?a?)+$\", \"x\")\$", FormulaContext())
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa!", redos)

        // Polar day (Tromsø June) vs Polar night (Tromsø Dec)
        val oslo = TimeZone.getTimeZone("Europe/Oslo")
        val jun21 = Calendar.getInstance(oslo).apply { clear(); set(2026, Calendar.JUNE, 21, 23, 0, 0) }.timeInMillis
        val dec21 = Calendar.getInstance(oslo).apply { clear(); set(2026, Calendar.DECEMBER, 21, 12, 0, 0) }.timeInMillis
        val polarDay = AstronomyCalculator.compute(jun21, 69.65, 18.96, oslo)
        val polarNight = AstronomyCalculator.compute(dec21, 69.65, 18.96, oslo)
        assertTrue(polarDay.isDay)
        assertEquals(100, polarDay.daylightPct)
        assertFalse(polarNight.isDay)
        assertEquals(0, polarNight.daylightPct)

        // Southern hemisphere timezone fallback (America/Lima)
        val (limaLat, _) = AstronomyCalculator.estimateCoordsForTimeZone(TimeZone.getTimeZone("America/Lima"))
        assertTrue("Expected southern latitude for Lima, got $limaLat", limaLat < 0.0)
    }

    @Test
    fun breezyParserReadsCurrentHumidityAndPrependsTodayWhenTodayMinMaxPresent() {
        val json =
            """
            {
              "timestamp": 1733814000,
              "location": "Chicago",
              "currentTemp": 275.15,
              "currentConditionCode": 800,
              "currentHumidity": 64,
              "todayMinTemp": 270.15,
              "todayMaxTemp": 278.15,
              "forecasts": [
                { "minTemp": 269.15, "maxTemp": 276.15, "conditionCode": 600, "precipProbability": 40 }
              ]
            }
            """.trimIndent()
        val parsed = dev.vulcanlauncher.alloy.formula.BreezyWeatherParser.parse(json, 1733814000_000L)
        assertNotNull(parsed)
        assertEquals(64, parsed!!.weather.humidityPct)
        assertEquals(2, parsed.weather.daily.size)
        assertEquals("Today", parsed.weather.daily[0].dayName)
        assertEquals(5.0f, parsed.weather.daily[0].maxC, 0.1f)
        assertTrue(parsed.weather.daily[1].dayName != "Today")
    }
}
