package dev.vulcanlauncher.alloy.host

import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.IconOverride
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconPackProviderTest {
    @Test
    fun glyphIdValidationRejectsTraversalAndEmpty() {
        assertTrue(IconPackProvider.isValidGlyphId("instagram"))
        assertTrue(IconPackProvider.isValidGlyphId("themed_icon_calendar_26"))
        assertFalse(IconPackProvider.isValidGlyphId(""))
        assertFalse(IconPackProvider.isValidGlyphId("../secret"))
        assertFalse(IconPackProvider.isValidGlyphId("foo/bar"))
        assertFalse(IconPackProvider.isValidGlyphId("UpperCase"))
        assertFalse(IconPackProvider.isValidGlyphId("a".repeat(129)))
    }

    @Test
    fun iconSizeIsClamped() {
        assertEquals(192, IconPackProvider.clampIconSize(null))
        assertEquals(64, IconPackProvider.clampIconSize(10))
        assertEquals(256, IconPackProvider.clampIconSize(1024))
        assertEquals(144, IconPackProvider.clampIconSize(144))
    }

    @Test
    fun revisionChangesOnlyOnIconFields() {
        val base = AlloyTheme()
        // Non-icon fields keep the same revision.
        assertEquals(
            IconPackProvider.iconRevision(base),
            IconPackProvider.iconRevision(base.copy(wall = 2, seed = 999, widget = 2, clockHidden = true)),
        )
        // Icon-affecting fields produce distinct revisions.
        assertNotEquals(IconPackProvider.iconRevision(base), IconPackProvider.iconRevision(base.copy(finish = "glaze")))
        assertNotEquals(IconPackProvider.iconRevision(base), IconPackProvider.iconRevision(base.copy(palette = "Coast")))
        assertNotEquals(IconPackProvider.iconRevision(base), IconPackProvider.iconRevision(base.copy(iconsRadius = 10)))
        assertNotEquals(
            IconPackProvider.iconRevision(base),
            IconPackProvider.iconRevision(base.copy(overrides = mapOf("gmail" to IconOverride(color = "#ff0000")))),
        )
        // Override map order doesn't change the revision.
        val a = base.copy(overrides = linkedMapOf("gmail" to IconOverride(color = "#ff0000"), "spotify" to IconOverride(color = "#00ff00")))
        val b = base.copy(overrides = linkedMapOf("spotify" to IconOverride(color = "#00ff00"), "gmail" to IconOverride(color = "#ff0000")))
        assertEquals(IconPackProvider.iconRevision(a), IconPackProvider.iconRevision(b))
    }

    @Test
    fun packLabelUsesFinishTitleCase() {
        assertEquals("Alloy · Porcelain", IconPackProvider.packLabel(AlloyTheme(finish = "porcelain")))
        assertEquals("Alloy · Sticker", IconPackProvider.packLabel(AlloyTheme(finish = "sticker")))
    }
}
