package dev.vulcanlauncher.alloy.formula

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AllDayCalendarTest {
    private val chicago = TimeZone.getTimeZone("America/Chicago")
    private val kolkata = TimeZone.getTimeZone("Asia/Kolkata")

    private fun utcMidnight(y: Int, m: Int, d: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }.timeInMillis

    private fun local(tz: TimeZone, y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(y, m - 1, d, h, min, 0)
        }.timeInMillis

    @Test
    fun allDayEventKeepsItsDateWestOfUtc() {
        // Dec 30 all-day event, stored as Dec 30 00:00 UTC .. Dec 31 00:00 UTC.
        assertEquals(local(chicago, 2026, 12, 30), allDayUtcToLocal(utcMidnight(2026, 12, 30), chicago))
        val end = allDayUtcToLocal(utcMidnight(2026, 12, 31), chicago)
        assertEquals(local(chicago, 2026, 12, 31), end)
        // Still on at 18:30 on its own day in Chicago, which is past the UTC end.
        val evening = local(chicago, 2026, 12, 30, 18, 30)
        assertTrue(end > evening)
    }

    @Test
    fun allDayEventKeepsItsDateEastOfUtc() {
        assertEquals(local(kolkata, 2026, 12, 30), allDayUtcToLocal(utcMidnight(2026, 12, 30), kolkata))
    }

    @Test
    fun startLabelNamesTheDayForLaterEvents() {
        val now = local(chicago, 2026, 12, 30, 9) // Wednesday
        assertEquals("All day", allDayStartLabel(local(chicago, 2026, 12, 30), now, chicago, Locale.US))
        assertEquals("Tomorrow", allDayStartLabel(local(chicago, 2026, 12, 31), now, chicago, Locale.US))
        assertEquals("Fri", allDayStartLabel(local(chicago, 2027, 1, 1), now, chicago, Locale.US))
    }

    @Test
    fun startLabelCountsDaysAcrossAClockChange() {
        // US clocks go forward on Mar 14, 2027.
        val now = local(chicago, 2027, 3, 13, 22)
        assertEquals("Tomorrow", allDayStartLabel(local(chicago, 2027, 3, 14), now, chicago, Locale.US))
        assertEquals("Mon", allDayStartLabel(local(chicago, 2027, 3, 15), now, chicago, Locale.US))
    }
}
