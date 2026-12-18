package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.withPreviewSamples
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetLayer
import java.io.File
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryAndLinksTest {
    @Test
    fun shortPresetLinksNameTheBuiltInWidget() {
        assertEquals("horizon", WidgetCodec.presetIdFromLink("https://alloy.vulcanlauncher.dev/#p=horizon"))
        assertEquals("vinyl_deck", WidgetCodec.presetIdFromLink("alloy://import#p=vinyl_deck"))
        assertEquals("horizon", WidgetCodec.presetIdFromLink("  https://alloy.vulcanlauncher.dev/?wid=12#p=horizon\n"))
        // Full-document links, plain text and odd ids are not preset links.
        assertNull(WidgetCodec.presetIdFromLink("https://alloy.vulcanlauncher.dev/#w=abc"))
        assertNull(WidgetCodec.presetIdFromLink("p=horizon"))
        assertNull(WidgetCodec.presetIdFromLink("alloy://import#p=../etc"))
        assertNull(WidgetCodec.presetIdFromLink(null))
    }

    @Test
    fun everyBundledGalleryWidgetDecodes() {
        val dir = File("src/main/assets/gallery")
        val ids = JSONArray(File(dir, "index.json").readText())
        // Check every shipped design, including newly added presets, and catch stale index entries.
        val files = dir.listFiles().orEmpty().filter { it.extension == "json" && it.name !in setOf("index.json", "meta.json", "looks.json") }
        assertTrue(files.isNotEmpty())
        assertEquals(files.size, ids.length())
        assertEquals(files.map { it.nameWithoutExtension }.toSet(), (0 until ids.length()).map { ids.getString(it) }.toSet())
        for (i in 0 until ids.length()) {
            val id = ids.getString(i)
            val res = WidgetCodec.decodeAny(File(dir, "$id.json").readText())
            assertTrue("$id: $res", res is CodecResult.Ok)
            val doc = (res as CodecResult.Ok).value
            assertEquals(id, doc.id)
            assertTrue("$id has no description", doc.description.isNotBlank())
            if (id == "mission_control") {
                assertEquals(DocumentKind.WALLPAPER, doc.kind)
                assertEquals(ScaleMode.FILL, doc.scaleMode)
                assertEquals(16, doc.globals.size)
                val artwork = doc.root.children.filterIsInstance<WidgetLayer.ImageLayer>()
                assertTrue(artwork.isNotEmpty() && artwork.all { it.source.startsWith("data:image/") })
            }
            if (id == "aurora_veil_wallpaper") assertEquals(DocumentKind.WALLPAPER, doc.kind)
        }
    }

    @Test
    fun previewSamplesReplaceOfflinePlaceholders() {
        val empty = FormulaContext()
        assertEquals("Offline", FormulaEngine.evalTemplate("\$wi(cond)\$", empty))
        val sample = empty.withPreviewSamples()
        assertEquals("Clear", FormulaEngine.evalTemplate("\$wi(cond)\$", sample))
        assertTrue(FormulaEngine.evalTemplate("\$mi(title)\$", sample).isNotBlank())
    }

    private fun bundledGallery() =
        File("src/main/assets/gallery").listFiles().orEmpty().filter { it.extension == "json" && it.name !in setOf("index.json", "meta.json", "looks.json") }
            .map { ((WidgetCodec.decodeAny(it.readText())) as CodecResult.Ok).value }

    @Test
    fun galleryIsSplitByKindAndFilteredByChips() {
        val gallery = bundledGallery()
        val live = gallery.filter { it.kind == DocumentKind.WALLPAPER }
        val widgets = gallery.filter { shelfFor(it) == Shelf.WIDGETS }
        assertTrue(live.isNotEmpty() && live.all { shelfFor(it) == Shelf.WALLPAPERS })
        assertEquals(gallery.size, live.size + widgets.size)
        // Wallpapers: live from the gallery plus the three still scenes; chips split them.
        assertEquals(live.size + 3, wallItems(gallery, WALL_ALL).size)
        assertEquals(live.map { WallItem.Live(it) }, wallItems(gallery, WALL_LIVE))
        assertEquals((0..2).map { WallItem.Still(it) }, wallItems(gallery, WALL_STILL))
        // Widgets: one chip per size present, narrow to wide, and each chip keeps only its size.
        val sizes = sizeChips(widgets)
        assertEquals(widgets.map(::gridLabel).toSet(), sizes.toSet())
        assertEquals(sizes, sizes.sortedWith(compareBy({ it.substringBefore('×').toInt() }, { it.substringAfter('×').toInt() })))
        for (size in sizes) assertTrue(filterBySize(widgets, size).let { it.isNotEmpty() && it.all { d -> gridLabel(d) == size } })
        assertEquals(widgets, filterBySize(widgets, null))
    }

    @Test
    fun tabsAndSegmentsOpenWhereTheUserIs() {
        assertTrue(opensOnYours(null, 2))
        assertFalse(opensOnYours(null, 0))
        assertFalse(opensOnYours(false, 5))
        assertTrue(opensOnYours(true, 0))
        assertEquals(Shelf.WALLPAPERS, shelfForPart("wallpaper"))
        assertEquals(Shelf.ICONS, shelfForPart("icons"))
        assertEquals(Shelf.WIDGETS, shelfForPart("widgets"))
        assertEquals("Aurora is on your Home screen. Two more are ready.", wallSummary("Aurora", 2))
        assertEquals("Aurora is on your Home screen.", wallSummary("Aurora", 0))
        assertEquals("One is ready to set.", wallSummary(null, 1))
        assertEquals("Two on Home, one waiting.", mineSummary(2, 1))
    }

    @Test
    fun stillWallpaperIsOnlyClaimedWhenAndroidCanTell() {
        val t = AlloyTheme()
        val scene = stillScene(t)
        assertNull(stillOnHome(null, 7, scene))
        assertNull(stillOnHome(7 to scene, -1, scene))
        assertEquals(true, stillOnHome(7 to scene, 7, scene))
        assertEquals(false, stillOnHome(7 to scene, 8, scene))
        // Same id, but the set's scene changed since Alloy set it.
        assertEquals(false, stillOnHome(7 to scene, 7, stillScene(t.copy(seed = 1))))
        assertEquals(scene, stillScene(t.copy(wallPalette = t.palette)))
    }

    @Test
    fun iconStylesApplyFinishAndPalette() {
        val t = AlloyTheme(palette = "Dusk", appColors = true)
        assertEquals(APP_COLORS, iconPaletteChips(t).first())
        assertEquals(1, iconPaletteChips(t).count { it == APP_COLORS })
        val coast = AlloyTheme(palette = "Dusk", appColors = false, iconsPalette = "Coast")
        assertEquals(listOf(APP_COLORS, "Coast", "Dusk"), iconPaletteChips(coast).take(3))
        assertEquals(1, iconPaletteChips(coast).count { it == APP_COLORS })
        val pals = withIconStyle(t, "pals", "Coast")
        assertEquals("pals", pals.finish)
        assertFalse(pals.appColors)
        assertEquals("Coast", iconPaletteOf(pals))
        assertNull(withIconStyle(t, "ink", "Dusk").iconsPalette)
        assertEquals("Ink · App colors", iconStyleLine(withIconStyle(coast, "ink", APP_COLORS)))
        assertEquals("dev.vulcanlauncher.alloy.pack.t_blue_hour", packPackage("Blue hour"))
        assertEquals("dev.vulcanlauncher.alloy.pack.t__", packPackage("夕暮れ 🌅"))
    }
}
