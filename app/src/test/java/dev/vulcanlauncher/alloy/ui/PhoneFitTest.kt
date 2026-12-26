package dev.vulcanlauncher.alloy.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneFitTest {
    @Test
    fun `widgets that fit stay where the look puts them`() = assertEquals(117f to 21f, fitWidgets(listOf(150f, 150f), 117f, 640f))

    @Test
    fun `too many widgets move up, then narrow, and never reach the icons`() {
        val (top, side) = fitWidgets(listOf(200f, 180f, 120f), 117f, 640f)
        assertEquals(640f, top + 500f + 36f, 0.01f)
        assertEquals(21f, side, 0.01f)
        val (top2, side2) = fitWidgets(listOf(300f, 300f, 200f), 117f, 640f)
        assertTrue(top2 >= 50f && side2 > 21f)
    }
}
