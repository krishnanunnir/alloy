package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.ThemeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldLogicTest {
    @Test
    fun everyPaletteAndUnknownNameReadsWell() {
        val names = ThemeCodec.palettes.keys + listOf("App colors", "Not a palette", null)
        for (n in names) {
            val f = fieldOf(n)
            assertTrue("$n ink on field ${contrast(f.ink, f.field)}", contrast(f.ink, f.field) >= 7.0)
            assertTrue("$n field on ink", contrast(f.field, f.ink) >= 4.5)
            assertTrue("$n field should be light", isLight(f.field))
        }
    }

    @Test
    fun mockPalettesKeepTheirHandPickedField() {
        assertEquals(0xFFFF9CC4.toInt(), fieldOf("Candy Shop").field)
        assertEquals(0xFF0C2A45.toInt(), fieldOf("Coast").ink)
    }

    @Test
    fun derivedFieldKeepsTheLeadsHue() {
        val f = fieldFromLead(0xFF16499E.toInt()) // Blueprint blue
        assertTrue((f.field and 0xFF) > ((f.field shr 16) and 0xFF))
        assertTrue((f.ink and 0xFF) > ((f.ink shr 16) and 0xFF))
        val dark = fieldFromLead(0xFF000000.toInt())
        assertTrue(contrast(dark.ink, dark.field) >= 7.0)
    }

    @Test
    fun colorsLineSaysWhatChanges() {
        assertEquals("Changes your wallpaper and icons. Widgets keep their own colors.", colorsLine(WallNow.STILL, false, false))
        assertEquals(
            "Changes your icons. This live wallpaper and the widgets keep their own colors.",
            colorsLine(WallNow.LIVE, false, false),
        )
        assertEquals(
            "Changes your wallpaper, icons, and the look's clock. Other widgets keep their own colors.",
            colorsLine(WallNow.STILL, true, false),
        )
        assertEquals(
            "Changes your icons, and the look's clock and music player. Your picture wallpaper and other widgets keep their own colors.",
            colorsLine(WallNow.PICTURE, true, true),
        )
        assertEquals("Changes your icons. Your wallpaper and the widgets keep their own colors.", colorsLine(WallNow.OTHER, false, false))
    }
}
