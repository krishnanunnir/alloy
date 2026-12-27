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

    @Test
    fun dockFitFontScaleNeverGoesNegativeOrZero() {
        // Narrow widths below 156dp must never produce a negative or zero font scale.
        assertEquals(0.5f, dockFitFontScale(100f, 1.0f, tight = true), 0.001f)
        assertEquals(0.5f, dockFitFontScale(0f, 1.0f, tight = true), 0.001f)
        assertEquals(0.5f, dockFitFontScale(155f, 1.0f, tight = true), 0.001f)
        assertEquals(0.5f, dockFitFontScale(156f, 1.0f, tight = true), 0.001f)
    }

    @Test
    fun dockFitFontScaleClampsToSystemFontScale() {
        // Wide enough: the fit matches the formula but never exceeds the system font scale.
        assertEquals(1.0f, dockFitFontScale(308f, 1.0f, tight = true), 0.001f)
        assertEquals(1.3f, dockFitFontScale(500f, 1.3f, tight = true), 0.001f)
        // Not tight: always the system font scale.
        assertEquals(1.0f, dockFitFontScale(100f, 1.0f, tight = false), 0.001f)
        assertEquals(2.0f, dockFitFontScale(100f, 2.0f, tight = false), 0.001f)
    }

    @Test
    fun dockFitFontScaleScalesDownOnNarrowScreens() {
        // At 230dp with 1.0 font scale: (230 - 156) / 152 = 0.487, coerced to 0.5 minimum.
        assertEquals(0.5f, dockFitFontScale(230f, 1.0f, tight = true), 0.001f)
        // At 300dp with 1.0 font scale: (300 - 156) / 152 = 0.947.
        assertEquals(0.947f, dockFitFontScale(300f, 1.0f, tight = true), 0.01f)
        // At 400dp with 1.3 font scale: (400 - 156) / 152 = 1.605, coerced to 1.3 max.
        assertEquals(1.3f, dockFitFontScale(400f, 1.3f, tight = true), 0.001f)
    }

    @Test
    fun dockFitFontScaleHandlesSystemFontScaleBelowHalf() {
        // A system font scale below 0.5 used to crash: coerceIn(0.5f, 0.3f) throws
        // IllegalArgumentException because min > max. The floor must never exceed the system scale.
        assertEquals(0.3f, dockFitFontScale(100f, 0.3f, tight = true), 0.001f)
        assertEquals(0.3f, dockFitFontScale(230f, 0.3f, tight = true), 0.001f)
        assertEquals(0.3f, dockFitFontScale(500f, 0.3f, tight = true), 0.001f)
        assertEquals(0.3f, dockFitFontScale(100f, 0.3f, tight = false), 0.001f)
        // Sub-0.5 scales still clamp between the (lowered) floor and the system scale.
        assertEquals(0.4f, dockFitFontScale(100f, 0.4f, tight = true), 0.001f)
        assertEquals(0.4f, dockFitFontScale(500f, 0.4f, tight = true), 0.001f)
        // Normal scales are unaffected: floor 0.5, ceiling the system scale.
        assertEquals(0.5f, dockFitFontScale(100f, 0.85f, tight = true), 0.001f)
        assertEquals(0.85f, dockFitFontScale(500f, 0.85f, tight = true), 0.001f)
    }
}
