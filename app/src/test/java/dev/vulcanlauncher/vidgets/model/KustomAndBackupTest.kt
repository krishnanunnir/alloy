package dev.vulcanlauncher.vidgets.model

import dev.vulcanlauncher.vidgets.data.BuiltinPresets
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KustomAndBackupTest {
    @Test
    fun kustomKwgtZipArchiveImportsIntoNativeVwgt2() {
        val presetJson =
            """
            {
              "preset_info": {
                "title": "Minimal Clock Card",
                "author": "CommunityMaker",
                "width": 720,
                "height": 360
              },
              "preset_root": {
                "background_color": "#FF121417",
                "globals": {
                  "accent": { "index": "accent", "title": "Accent", "type": "COLOR", "value": "#FF2563EB" },
                  "compact": { "index": "compact", "title": "Compact Mode", "type": "SWITCH", "value": "1" }
                },
                "viewgroup_items": [
                  {
                    "internal_type": "ShapeModule",
                    "internal_title": "Card Bg",
                    "shape_type": "RECT",
                    "shape_width": 680,
                    "shape_height": 320,
                    "shape_corners": 40,
                    "paint_color": "#FF1E2430",
                    "fx_gradient": "HORIZONTAL",
                    "fx_gradient_color": "#FF0F172A"
                  },
                  {
                    "internal_type": "TextModule",
                    "internal_title": "Clock",
                    "position_anchor": "TOPLEFT",
                    "position_offset_x": 40,
                    "position_offset_y": 32,
                    "text_expression": "${'$'}df(HH:mm)${'$'}",
                    "text_size": 72,
                    "paint_color": "#FFFFFFFF",
                    "internal_events": [
                      { "action": "SWITCH_GLOBAL", "switch_name": "compact" }
                    ]
                  },
                  {
                    "internal_type": "ProgressModule",
                    "internal_title": "Battery Bar",
                    "progress_style": "LINEAR",
                    "progress_progress": "BATTERY",
                    "progress_size": 400,
                    "progress_height": 14,
                    "color_fgcolor": "#FF2563EB"
                  },
                  {
                    "internal_type": "BitmapModule",
                    "internal_title": "Cover",
                    "bitmap_width": 120,
                    "bitmap_height": 120,
                    "bitmap_bitmap": "kfile://org.kustom.provider/bitmaps/art.png"
                  }
                ]
              }
            }
            """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("preset.json"))
            zos.write(presetJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("bitmaps/art.png"))
            zos.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
            zos.closeEntry()
            // Zip-slip entry must be ignored safely
            zos.putNextEntry(ZipEntry("../evil.txt"))
            zos.write("nope".toByteArray())
            zos.closeEntry()
        }

        val res = WidgetCodec.decodeVwgtZip(baos.toByteArray())
        assertTrue("Expected Ok result, got $res", res is CodecResult.Ok)
        val pkg = (res as CodecResult.Ok).value
        assertEquals("Minimal Clock Card", pkg.document.name)
        assertEquals(DocumentKind.WIDGET, pkg.document.kind)
        assertEquals(2, pkg.document.globals.size)
        assertEquals(4, pkg.document.root.children.size)

        val shape = pkg.document.root.children[0] as WidgetLayer.ShapeLayer
        assertEquals(FillMode.LINEAR_GRADIENT, shape.fill.mode)

        val text = pkg.document.root.children[1] as WidgetLayer.TextLayer
        assertEquals("\$df(HH:mm)\$", text.text)
        assertEquals(TouchActionType.TOGGLE_GLOBAL, text.touch.type)
        assertEquals("compact", text.touch.target)

        val img = pkg.document.root.children[3] as WidgetLayer.ImageLayer
        assertEquals("assets/art.png", img.source)
        assertTrue(pkg.assets.containsKey("assets/art.png"))
        assertTrue(pkg.assets.keys.none { it.contains("..") })
    }

    @Test
    fun kustomKlwpMultiScreenImportsAsWallpaperWithAnimations() {
        val klwpJson =
            """
            {
              "preset_info": { "title": "Aurora Wall", "width": 720, "height": 1560, "xscreens": 3, "type": "KLWP" },
              "preset_root": {
                "background_color": "#FF0B1020",
                "viewgroup_items": [
                  {
                    "internal_type": "TextModule",
                    "internal_title": "Hero",
                    "text_expression": "Hello",
                    "internal_animations": [
                      { "type": "BG_SCROLL", "action": "SCROLL", "amount": 200, "angle": 180, "center": 2 },
                      { "type": "GYRO", "action": "SCROLL", "amount": 30 }
                    ]
                  }
                ]
              }
            }
            """.trimIndent()
        val decoded = WidgetCodec.decodeAny(klwpJson)
        assertTrue(decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        assertEquals(DocumentKind.WALLPAPER, doc.kind)
        assertEquals(3, doc.screenCount)
        assertEquals(2, doc.defaultScreen)
        val hero = doc.root.children.first()
        assertEquals(2, hero.transform.animations.size)
        assertEquals(AnimTrigger.BG_SCROLL, hero.transform.animations[0].trigger)
        assertEquals(AnimTrigger.GYRO, hero.transform.animations[1].trigger)
    }

    @Test
    fun backupPackRoundTripsPresetsWallpaperDreamAndAssets() {
        val bundle =
            WidgetBackupBundle(
                presets = listOf(BuiltinPresets.smartStackHub(), BuiltinPresets.braunClock()),
                activeWallpaper = BuiltinPresets.meridianHorizonWallpaper(),
                activeDream = BuiltinPresets.editorialWordClock(),
                assets = mapOf("assets/icon.png" to byteArrayOf(1, 2, 3, 4), "fonts/custom.ttf" to byteArrayOf(5, 6, 7)),
                prefsJson = """{"offlineOnly":true,"weatherCity":"Tokyo"}""",
            )
        val bytes = WidgetBackupPack.encodePack(bundle)
        assertTrue(bytes.size > 100)

        val decoded = WidgetBackupPack.decodePack(bytes)
        assertTrue(decoded is CodecResult.Ok)
        val out = (decoded as CodecResult.Ok).value
        assertEquals(2, out.presets.size)
        assertNotNull(out.activeWallpaper)
        assertNotNull(out.activeDream)
        assertEquals(2, out.assets.size)
        assertTrue(out.prefsJson!!.contains("Tokyo"))
    }
}
