package dev.vulcanlauncher.alloy.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLookTest {
    private fun rgb(c: Int) = Triple((c shr 16) and 255, (c shr 8) and 255, c and 255)

    @Test
    fun dominantColourIsTheBiggestHueFamilyNotAMuddyAverage() {
        val blue = 0xFF2840C8.toInt()
        val orange = 0xFFE87A1C.toInt()
        val px = IntArray(100) { if (it < 70) blue else orange }
        val (r, g, b) = rgb(dominantColor(px))
        assertTrue("expected blue, got $r,$g,$b", b > 150 && r < 80)
    }

    @Test
    fun transparentPixelsAreIgnoredAndGreysStillGetAColour() {
        val px = IntArray(50) { if (it < 40) 0x00FF0000 else 0xFF808080.toInt() }
        assertEquals(0xFF808080.toInt(), dominantColor(px))
        assertEquals(0xFF2A211B.toInt(), dominantColor(IntArray(4)))
    }

    @Test
    fun blurSpreadsAlphaWithoutDarkeningTheColour() {
        val w = 9
        val px = IntArray(w * w)
        px[4 * w + 4] = 0xFFFFFFFF.toInt()
        val out = blurArgb(px, w, w, radius = 1, passes = 1)
        val centre = out[4 * w + 4]
        val edge = out[3 * w + 4]
        assertTrue((centre ushr 24) in 1..254)
        assertEquals(centre ushr 24, edge ushr 24)
        // Premultiplied blur: a white dot stays white as it fades out.
        assertEquals(0xFFFFFF, edge and 0xFFFFFF)
        assertEquals(0, out[0])
    }

    @Test
    fun backdropLeavesOutDarkDetailAndShadowsAndIsOpaque() {
        val w = 20
        val h = 10
        val yellow = 0xFFE8D080.toInt()
        // A yellow card with a black record on its left, a faint dark shadow row and transparent corners.
        val px = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            when {
                y == 0 -> 0x40000000
                (x == 0 || x == w - 1) && (y == 1 || y == h - 1) -> 0
                x in 2..7 && y in 2..7 -> 0xFF111111.toInt()
                else -> yellow
            }
        }
        val out = backdropArgb(px, w, h, dominantColor(px))
        for (c in out) {
            assertEquals(0xFF, c ushr 24)
            val (r, g, b) = rgb(c)
            assertTrue("dark backdrop pixel $r,$g,$b", r > 200 && g > 180 && b > 100)
        }
    }

    @Test
    fun myWidgetsSubtitleCountsInWords() {
        assertEquals("Two on Home, one waiting.", mineSummary(2, 1))
        assertEquals("One on Home.", mineSummary(1, 0))
        assertEquals("Both on Home.", mineSummary(2, 0))
        assertEquals("Three waiting to go on Home.", mineSummary(0, 3))
        assertEquals("12 on Home, 11 waiting.", mineSummary(12, 11))
        assertEquals("", mineSummary(0, 0))
    }
}
