package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.withPreviewSamples
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ScaleMode
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetLayer
import java.io.File
import org.json.JSONArray
import org.junit.Assert.assertEquals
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
        val files = dir.listFiles().orEmpty().filter { it.extension == "json" && it.name != "index.json" }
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
}
