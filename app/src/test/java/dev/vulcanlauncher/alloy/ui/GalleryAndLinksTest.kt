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
        val files = dir.listFiles().orEmpty().filter { it.extension == "json" && it.name !in setOf("index.json", "meta.json", "looks.json", "pictures.json") }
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
        File("src/main/assets/gallery").listFiles().orEmpty().filter { it.extension == "json" && it.name !in setOf("index.json", "meta.json", "looks.json", "pictures.json") }
            .map { ((WidgetCodec.decodeAny(it.readText())) as CodecResult.Ok).value }

    @Test
    fun everyBundledPictureWallpaperExistsAndMatchesALook() {
        val dir = File("src/main/assets/gallery")
        val pictures = JSONArray(File(dir, "pictures.json").readText())
        val looks = JSONArray(File(dir, "looks.json").readText())
        val lookShas =
            (0 until looks.length()).mapNotNull { i ->
                looks.getJSONObject(i).getJSONObject("look").optJSONObject("wallpaper")?.optString("sha256")?.takeIf { it.isNotEmpty() }
            }.toSet()
        assertTrue(pictures.length() >= 14)
        for (i in 0 until pictures.length()) {
            val o = pictures.getJSONObject(i)
            val file = File(dir, o.getString("file"))
            assertTrue("Missing bundled wallpaper ${file.path}", file.isFile && file.length() > 1024)
            assertTrue("SHA not in looks.json for ${o.getString("id")}", o.getString("sha256") in lookShas)
        }
    }

    @Test
    fun wallpapersAreLiveFromTheGalleryPlusStillScenes() {
        val gallery = bundledGallery()
        val live = gallery.filter { it.kind == DocumentKind.WALLPAPER }
        assertTrue(live.isNotEmpty())
        val walls = wallItems(gallery)
        assertEquals(live.size + 3, walls.size)
        assertEquals(live.map { WallItem.Live(it) }, walls.filterIsInstance<WallItem.Live>())
        assertEquals((0..2).map { WallItem.Still(it) }, walls.filterIsInstance<WallItem.Still>())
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
        assertEquals("Ink · Default colors", iconStyleLine(withIconStyle(coast, "ink", APP_COLORS)))
        assertEquals("dev.vulcanlauncher.alloy.pack.t_blue_hour", packPackage("Blue hour"))
        assertEquals("dev.vulcanlauncher.alloy.pack.t__", packPackage("夕暮れ 🌅"))
    }
}
