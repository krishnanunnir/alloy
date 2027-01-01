package dev.vulcanlauncher.alloy.formula

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private const val DAY_MS = 86_400_000L

/**
 * Pure-JVM helpers for normalizing Android `CalendarContract.Instances` rows and formatting all-day labels.
 *
 * Android stores `ALL_DAY = 1` event `BEGIN`/`END` timestamps as UTC midnight (e.g. `2026-12-30T00:00:00Z`),
 * which in western time zones like Chicago (`UTC-6`) equals `18:00` local time on the previous day.
 * Converting all-day dates from UTC to local midnight keeps them visible until local midnight and ensures
 * multi-day / upcoming all-day events sort and label accurately in the user's time zone.
 */
object CalendarSupport {
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun utcDateToLocalMidnight(utcMs: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        val utcCal = java.util.GregorianCalendar(UTC, Locale.US).apply { timeInMillis = utcMs }
        val local = java.util.GregorianCalendar(tz, Locale.US)
        local.clear()
        local.set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0,
        )
        local.set(Calendar.MILLISECOND, 0)
        return local.timeInMillis
    }

    fun normalizeEvent(
        titleRaw: String,
        rawBeginMs: Long,
        rawEndMs: Long,
        allDay: Boolean,
        locationRaw: String,
        nowMs: Long,
        tz: TimeZone = TimeZone.getDefault(),
        horizonDays: Int = 7,
    ): CalendarEventSnapshot? {
        val title = titleRaw.trim()
        if (title.isEmpty()) return null
        val begin: Long
        val end: Long
        if (allDay) {
            begin = utcDateToLocalMidnight(rawBeginMs, tz)
            val convertedEnd = utcDateToLocalMidnight(rawEndMs, tz)
            end =
                if (convertedEnd > begin) {
                    convertedEnd
                } else {
                    Calendar.getInstance(tz).apply {
                        timeInMillis = begin
                        add(Calendar.DAY_OF_YEAR, 1)
                    }.timeInMillis
                }
        } else {
            begin = rawBeginMs
            end = rawEndMs
        }
        if (end <= nowMs) return null
        if (begin > nowMs + horizonDays.toLong() * DAY_MS) return null
        return CalendarEventSnapshot(
            title = title.take(64),
            beginMs = begin,
            endMs = end,
            allDay = allDay,
            location = locationRaw.trim().take(48),
        )
    }

    fun isEventToday(
        ev: CalendarEventSnapshot,
        nowMs: Long,
        tz: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        val startOfToday = startOfDayMs(nowMs, tz)
        val endOfToday = endOfDayMs(nowMs, tz)
        return ev.endMs > nowMs && ev.beginMs <= endOfToday && ev.endMs > startOfToday
    }

    /**
     * Formats the start label for an all-day event:
     * - Today (or currently active multi-day all-day event): `"All day"`
     * - 1..6 days away: `"Thu · All day"`
     * - 7+ days away (or other): `"Jan 8 · All day"`
     */
    fun formatAllDayStartLabel(
        ev: CalendarEventSnapshot,
        nowMs: Long,
        tz: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US,
    ): String {
        val startOfToday = startOfDayMs(nowMs, tz)
        val endOfToday = endOfDayMs(nowMs, tz)
        if (ev.beginMs <= endOfToday && ev.endMs > startOfToday) {
            return "All day"
        }
        val startOfEventDay = startOfDayMs(ev.beginMs, tz)
        val daysAhead = ((startOfEventDay - startOfToday) / DAY_MS.toDouble()).roundToInt()
        val pattern = if (daysAhead in 1..6) "EEE" else "MMM d"
        val df = SimpleDateFormat(pattern, locale).apply { timeZone = tz }
        return "${df.format(Date(startOfEventDay))} · All day"
    }

    /**
     * Formats the start label for any calendar event:
     * - Today's all-day event: `"All day"`
     * - Future all-day event: `"Thu · All day"` (1..6 days) / `"Jan 8 · All day"` (7+ days)
     * - Today's timed event: `"HH:mm"`
     * - Future timed event: `"Thu HH:mm"` (1..6 days) / `"Jan 8 HH:mm"` (7+ days)
     */
    fun formatEventStartLabel(
        ev: CalendarEventSnapshot,
        nowMs: Long,
        tz: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US,
    ): String {
        if (ev.allDay) return formatAllDayStartLabel(ev, nowMs, tz, locale)
        val startOfToday = startOfDayMs(nowMs, tz)
        val endOfToday = endOfDayMs(nowMs, tz)
        val tf = SimpleDateFormat("HH:mm", locale).apply { timeZone = tz }
        val timeStr = tf.format(Date(ev.beginMs))
        if (ev.beginMs <= endOfToday && ev.endMs > startOfToday) {
            return timeStr
        }
        val startOfEventDay = startOfDayMs(ev.beginMs, tz)
        val daysAhead = ((startOfEventDay - startOfToday) / DAY_MS.toDouble()).roundToInt()
        val dayPattern = if (daysAhead in 1..6) "EEE" else "MMM d"
        val df = SimpleDateFormat(dayPattern, locale).apply { timeZone = tz }
        return "${df.format(Date(startOfEventDay))} $timeStr"
    }

    private fun startOfDayMs(ms: Long, tz: TimeZone): Long =
        java.util.GregorianCalendar(tz, Locale.US).apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun endOfDayMs(ms: Long, tz: TimeZone): Long =
        java.util.GregorianCalendar(tz, Locale.US).apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
}
