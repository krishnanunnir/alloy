package dev.vulcanlauncher.alloy.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlParityTest {
    private val monoMeasure: (String) -> Float = { s -> s.length * 8f }

    @Test
    fun whiteSpaceNormalizationMatchesCssRules() {
        assertEquals("hello world", TextLayoutSupport.normalizeWhiteSpace("  hello   \t world  ", "normal"))
        assertEquals("hello world line2", TextLayoutSupport.normalizeWhiteSpace("hello\n  world\nline2", "nowrap"))
        assertEquals("  keep   spaces\n\tindented", TextLayoutSupport.normalizeWhiteSpace("  keep   spaces\r\n\tindented", "pre"))
        assertEquals("  keep   spaces\n  line 2", TextLayoutSupport.normalizeWhiteSpace("  keep   spaces\n  line 2", "pre-wrap"))
        assertEquals("a b\nc d", TextLayoutSupport.normalizeWhiteSpace("  a   b \n c   d ", "pre-line"))
        assertEquals("pre-wrap", TextLayoutSupport.sanitizeWhiteSpace("break-spaces"))
        assertEquals("normal", TextLayoutSupport.sanitizeWhiteSpace("bogus"))
    }

    @Test
    fun lineClampingAndEllipsisMatchWebStudioParity() {
        // nowrap forces single line with ellipsis
        assertEquals(1, TextLayoutSupport.effectiveMaxLines(4, "nowrap"))
        assertEquals(
            listOf("Hello wor\u2026"),
            TextLayoutSupport.wrapAndClampLines("Hello world this is long", 80f, 3, "nowrap", ellipsis = true, monoMeasure),
        )
        // multi-line line-clamp with ellipsis
        assertEquals(
            listOf("alpha beta", "gamma delt\u2026"),
            TextLayoutSupport.wrapAndClampLines("alpha beta gamma delta epsilon", 88f, 2, "normal", ellipsis = true, monoMeasure),
        )
        // multi-line line-clamp with ellipsis=false clips without adding ellipsis character
        assertEquals(
            listOf("alpha beta", "gamma delta"),
            TextLayoutSupport.wrapAndClampLines("alpha beta gamma delta epsilon", 88f, 2, "normal", ellipsis = false, monoMeasure),
        )
        // pre preserves spaces and does not soft-wrap
        assertEquals(
            listOf("  keep   spaces", "line2"),
            TextLayoutSupport.wrapAndClampLines("  keep   spaces\nline2", 200f, 3, "pre", ellipsis = true, monoMeasure),
        )
        // explicit paragraph truncation appends ellipsis on last line
        assertEquals(
            listOf("first\u2026"),
            TextLayoutSupport.wrapAndClampLines("first\nsecond", 200f, 1, "normal", ellipsis = true, monoMeasure),
        )
    }

    @Test
    fun imagePlacementHandlesSizePositionAndTiles() {
        val coverCenter = TextLayoutSupport.computeImagePlacement(200f, 100f, 100f, 100f, ImageScaleMode.COVER, 0.5f, 0.5f)
        assertEquals(200f, coverCenter.drawW, 0.01f)
        assertEquals(200f, coverCenter.drawH, 0.01f)
        assertEquals(0f, coverCenter.offsetX, 0.01f)
        assertEquals(-50f, coverCenter.offsetY, 0.01f)

        val containRightBottom = TextLayoutSupport.computeImagePlacement(200f, 100f, 50f, 50f, ImageScaleMode.CONTAIN, 1f, 1f)
        assertEquals(100f, containRightBottom.drawW, 0.01f)
        assertEquals(100f, containRightBottom.drawH, 0.01f)
        assertEquals(100f, containRightBottom.offsetX, 0.01f)
        assertEquals(0f, containRightBottom.offsetY, 0.01f)

        val explicitTile = TextLayoutSupport.computeImagePlacement(200f, 100f, 80f, 40f, ImageScaleMode.NONE, 0f, 0.5f, tileW = 32f, tileH = 0f)
        assertEquals(32f, explicitTile.drawW, 0.01f)
        assertEquals(16f, explicitTile.drawH, 0.01f)
        assertEquals(0f, explicitTile.offsetX, 0.01f)
        assertEquals(42f, explicitTile.offsetY, 0.01f)
    }

    @Test
    fun safeDataImageUriAllowsBoundedRasterAndRejectsSvgOrOversized() {
        val png = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ip1sAAAAASUVORK5CYII="
        val webp = "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA="
        assertTrue(TextLayoutSupport.isSafeDataImageUri(png))
        assertTrue(TextLayoutSupport.isSafeDataImageUri(webp))
        assertFalse(TextLayoutSupport.isSafeDataImageUri("data:image/svg+xml;base64,PHN2Zz48L3N2Zz4="))
        assertFalse(TextLayoutSupport.isSafeDataImageUri("data:text/html;base64,PHNjcmlwdD4="))
        assertFalse(TextLayoutSupport.isSafeDataImageUri("data:image/png;base64," + "A".repeat(TextLayoutSupport.MAX_DATA_IMAGE_URI_CHARS + 10)))
    }

    @Test
    fun codecClampsAndSanitizesNewParityFieldsAndPreservesLongBakedDataUri() {
        val longB64 = "data:image/png;base64," + "AAAA".repeat(120) // > 256 chars
        val json = """
            {
              "format": "vwgt",
              "v": 2,
              "id": "parity_codec_test",
              "name": "Parity Codec",
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  {
                    "id": "sh1",
                    "type": "shape",
                    "outline": { "w": 50, "color": "#2563EB", "dash": 3, "gap": 2 },
                    "outlineOffset": 200
                  },
                  {
                    "id": "tx1",
                    "type": "text",
                    "text": "Hello",
                    "ellipsis": false,
                    "ws": "break-spaces",
                    "decoration": { "line": "underline bogus overline", "color": "DC2626", "style": "double", "w": 2.5 }
                  },
                  {
                    "id": "tx2",
                    "type": "text",
                    "text": "Default"
                  },
                  {
                    "id": "im_baked",
                    "type": "image",
                    "source": "$longB64",
                    "scale": "auto",
                    "posX": 1.8,
                    "posY": -0.5,
                    "repeat": "repeat-y",
                    "tileW": 40,
                    "tileH": 20
                  },
                  {
                    "id": "im_bad",
                    "type": "image",
                    "source": "data:image/svg+xml;base64,PHN2Zz48L3N2Zz4="
                  }
                ]
              }
            }
        """.trimIndent()

        val res = WidgetCodec.decodeAny(json)
        assertTrue("Expected decode ok, got $res", res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value

        val sh1 = doc.root.children[0] as WidgetLayer.ShapeLayer
        assertEquals(32f, sh1.outline.widthDp, 0.01f)
        assertEquals(64f, sh1.outlineOffsetDp, 0.01f)

        val tx1 = doc.root.children[1] as WidgetLayer.TextLayer
        assertFalse(tx1.ellipsis)
        assertEquals("pre-wrap", tx1.whiteSpace)
        assertEquals("underline overline", tx1.decoration?.line)
        assertEquals("#DC2626", tx1.decoration?.color)
        assertEquals("double", tx1.decoration?.style)
        assertEquals(2.5f, tx1.decoration?.thicknessDp ?: 0f, 0.01f)

        val tx2 = doc.root.children[2] as WidgetLayer.TextLayer
        assertTrue(tx2.ellipsis)
        assertEquals("normal", tx2.whiteSpace)
        assertNull(tx2.decoration)

        val imBaked = doc.root.children[3] as WidgetLayer.ImageLayer
        assertEquals(longB64, imBaked.source)
        assertEquals(ImageScaleMode.NONE, imBaked.scaleMode)
        assertEquals(1f, imBaked.posX, 0.001f)
        assertEquals(0f, imBaked.posY, 0.001f)
        assertEquals("repeat-y", imBaked.repeat)
        assertEquals(40f, imBaked.tileWidthDp, 0.01f)
        assertEquals(20f, imBaked.tileHeightDp, 0.01f)

        val imBad = doc.root.children[4] as WidgetLayer.ImageLayer
        assertEquals("", imBad.source)

        // Default values must stay omitted when re-encoding default text layer
        val reEncoded = WidgetCodec.encodeJson(doc)
        assertFalse(reEncoded.contains("\"ws\":\"normal\""))
        assertFalse(reEncoded.contains("\"repeat\":\"no-repeat\""))
    }
}
