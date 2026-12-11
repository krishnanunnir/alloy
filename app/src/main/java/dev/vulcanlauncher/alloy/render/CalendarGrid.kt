package dev.vulcanlauncher.alloy.render

import kotlin.math.min

/**
 * Month-grid geometry for the calendar primitive. core.js `calendarGrid` is the 1:1 web twin,
 * so Studio and the widget lay out the same rows and text sizes. Units are whatever the caller
 * passes (px on Android, dp on web); text scales with the cell instead of a fixed size.
 */
internal data class CalendarGrid(
    val rows: Int,
    val headerH: Float,
    val dowH: Float,
    val rowH: Float,
    val colW: Float,
    /** Day numbers and the header; weekday letters use [dowText]. */
    val dayText: Float,
    val dowText: Float,
)

internal fun calendarGrid(width: Float, height: Float, leadBlanks: Int, daysInMonth: Int, showHeader: Boolean): CalendarGrid {
    val rows = ((leadBlanks + daysInMonth + 6) / 7).coerceIn(4, 6)
    val headerUnits = if (showHeader) 1.1f else 0f
    val rowH = height / (rows + 0.75f + headerUnits)
    val colW = width / 7f
    val dayText = min(rowH * 0.5f, colW * 0.42f)
    return CalendarGrid(rows, rowH * headerUnits, rowH * 0.75f, rowH, colW, dayText, dayText * 0.8f)
}
