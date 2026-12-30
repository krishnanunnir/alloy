package dev.vulcanlauncher.alloy.data

import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.WidgetBackupBundle
import dev.vulcanlauncher.alloy.model.WidgetBackupPack
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreTest {

    @Test
    fun restoresSavedSettings() {
        val json =
            JSONObject()
                .put("offlineOnly", true)
                .put("weatherCity", "Chicago")
                .put("weatherLat", 41.85)
                .put("weatherLon", -87.65)
                .put("refreshIntervalMin", 60)
                .put("taskerBridgeEnabled", false)
                .put("updateMode", "conservative")
                .toString()
        val p = restoreBackupPrefs(json, AppPrefs())
        assertTrue(p.offlineOnly)
        assertEquals("Chicago", p.weatherCity)
        assertEquals(41.85, p.weatherLat, 1e-9)
        assertEquals(-87.65, p.weatherLon, 1e-9)
        assertEquals(60, p.refreshIntervalMin)
        assertFalse(p.taskerBridgeEnabled)
        assertEquals(UpdateMode.CONSERVATIVE, p.updateMode)
        // Older backups have no weatherCityChosen: a city other than the default counts as chosen.
        assertTrue(p.weatherCityChosen)
    }

    @Test
    fun keepsCurrentSettingsForBadOrMissingValues() {
        val base = AppPrefs(weatherCity = "Pune", weatherLat = 18.5, weatherLon = 73.8, weatherCityChosen = true, refreshIntervalMin = 45)
        val json = JSONObject().put("weatherCity", "Nowhere").put("weatherLat", 123.0).put("weatherLon", 10.0).put("refreshIntervalMin", 5).toString()
        val p = restoreBackupPrefs(json, base)
        assertEquals("Pune", p.weatherCity)
        assertEquals(18.5, p.weatherLat, 1e-9)
        assertTrue(p.weatherCityChosen)
        assertEquals(15, p.refreshIntervalMin)
        assertEquals(base.offlineOnly, p.offlineOnly)
        assertEquals(base, restoreBackupPrefs("not json", base))
    }

    @Test
    fun mergesHabitCounters() {
        val backup =
            JSONObject()
                .put("counters", JSONObject().put("water", 6).put("../bad", 3).put("big", 1_000_000))
                .put("counterDays", JSONObject().put("water", JSONObject().put("2026-12-29", 6).put("junk", 9)))
                .toString()
        val root = JSONObject().put("counters", JSONObject().put("steps", 2)).put("timers", JSONObject())
        val merged = mergeBackupCounters(backup, root)
        val counters = merged.getJSONObject("counters")
        assertEquals(6, counters.getInt("water"))
        assertEquals(2, counters.getInt("steps"))
        assertEquals(99_999, counters.getInt("big"))
        assertFalse(counters.has("../bad"))
        val days = merged.getJSONObject("counterDays").getJSONObject("water")
        assertEquals(6, days.getInt("2026-12-29"))
        assertFalse(days.has("junk"))
        assertTrue(merged.has("timers"))
    }

    @Test
    fun packCarriesSettingsAndCounters() {
        val bundle = WidgetBackupBundle(prefsJson = """{"offlineOnly":true}""", stateJson = """{"counters":{"water":4}}""")
        val decoded = WidgetBackupPack.decodePack(WidgetBackupPack.encodePack(bundle))
        assertTrue(decoded is CodecResult.Ok)
        val b = (decoded as CodecResult.Ok).value
        assertEquals("""{"offlineOnly":true}""", b.prefsJson)
        assertEquals("""{"counters":{"water":4}}""", b.stateJson)
    }
}
