package dev.vulcanlauncher.alloy.model

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomFontTest {
    private fun minimalTtfBytes(extraPayloadBytes: Int = 0): ByteArray {
        val buf = ByteBuffer.allocate(12 + extraPayloadBytes).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(0x00010000) // sfntVersion (TrueType)
        buf.putShort(0) // numTables
        buf.putShort(0) // searchRange
        buf.putShort(0) // entrySelector
        buf.putShort(0) // rangeShift
        return buf.array()
    }

    @Test
    fun codecRoundTripsEmbeddedFontsAndPreservesLegacyDocsWithoutFonts() {
        val ttfB64 = Base64.getEncoder().encodeToString(minimalTtfBytes(32))
        val docWithFont =
            WidgetDocument(
                id = "font_roundtrip",
                name = "Editorial Font Card",
                fonts = mapOf("Fraunces Display" to "data:font/ttf;base64,$ttfB64"),
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.TextLayer(
                                    id = "tx_1",
                                    text = "10:09",
                                    fontFamily = "Fraunces Display",
                                    weight = 700,
                                    italic = true,
                                    sizeSp = 40f,
                                ),
                            ),
                    ),
            )

        val encoded = WidgetCodec.encodeJson(docWithFont)
        assertTrue(encoded.contains("\"fonts\""))
        val decodedRes = WidgetCodec.decodeAny(encoded)
        assertTrue("Expected Ok, got $decodedRes", decodedRes is CodecResult.Ok)
        val decoded = (decodedRes as CodecResult.Ok).value
        assertEquals(1, decoded.fonts.size)
        assertEquals(ttfB64, decoded.fonts["Fraunces Display"])
        val tx = decoded.root.children.first() as WidgetLayer.TextLayer
        assertEquals("Fraunces Display", tx.fontFamily)
        assertEquals(700, tx.weight)
        assertTrue(tx.italic)

        // Legacy doc without fonts must NOT emit a "fonts" key and decodes cleanly with empty fonts
        val legacyDoc = WidgetDocument(id = "legacy_no_fonts", name = "Plain")
        val legacyJson = WidgetCodec.encodeJson(legacyDoc)
        assertFalse(legacyJson.contains("\"fonts\""))
        val decodedLegacy = (WidgetCodec.decodeAny(legacyJson) as CodecResult.Ok).value
        assertTrue(decodedLegacy.fonts.isEmpty())

        // .vwgt ZIP & .vwgtpack backup round-trip preserve embedded fonts
        val vwgtZip = WidgetCodec.encodeVwgtZip(WidgetPackage(decoded))
        val fromZip = (WidgetCodec.decodeVwgtZip(vwgtZip) as CodecResult.Ok).value
        assertEquals(ttfB64, fromZip.document.fonts["Fraunces Display"])

        val packBytes = WidgetBackupPack.encodePack(WidgetBackupBundle(presets = listOf(decoded)))
        val fromPack = (WidgetBackupPack.decodePack(packBytes) as CodecResult.Ok).value
        assertEquals(ttfB64, fromPack.presets.first().fonts["Fraunces Display"])
    }

    @Test
    fun fontsDoNotCountAgainstDocument256KbBudgetWhileNonFontNodesStillEnforceCap() {
        // 400 KB raw font (~533 KB base64) easily exceeds the 256 KB document JSON cap,
        // yet MUST decode cleanly because fonts have their own separate budget.
        val largeFontB64 = Base64.getEncoder().encodeToString(minimalTtfBytes(400 * 1024))
        val doc =
            WidgetDocument(
                id = "big_font_doc",
                name = "Variable Font Widget",
                fonts = mapOf("InterVar" to largeFontB64),
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children = listOf(WidgetLayer.TextLayer(text = "Hello", fontFamily = "InterVar")),
                    ),
            )
        val encoded = WidgetCodec.encodeJson(doc)
        assertTrue("Expected total JSON > 256 KB", encoded.toByteArray(Charsets.UTF_8).size > VWGT_MAX_JSON_BYTES)
        val decodedRes = WidgetCodec.decodeAny(encoded)
        assertTrue("Document with 400 KB embedded font should decode cleanly, got $decodedRes", decodedRes is CodecResult.Ok)
        assertEquals(largeFontB64, (decodedRes as CodecResult.Ok).value.fonts["InterVar"])

        // Meanwhile, > 256 KB of non-font JSON must STILL be rejected even if a "fonts" map is present!
        val hugePad = "x".repeat(VWGT_MAX_JSON_BYTES + 2048)
        val bloatedJson =
            """{"format":"vwgt","v":2,"id":"bloat","name":"$hugePad","fonts":{"Small":"${Base64.getEncoder().encodeToString(minimalTtfBytes())}"},"root":{"id":"root","type":"overlap","children":[]}}"""
        val bloatedRes = WidgetCodec.decodeAny(bloatedJson)
        assertTrue("Expected document_too_large, got $bloatedRes", bloatedRes is CodecResult.Error && bloatedRes.reason == "document_too_large")
    }

    @Test
    fun enforcesFontCountPerFontSizeAndTotalSizeHardCaps() {
        val tinyB64 = Base64.getEncoder().encodeToString(minimalTtfBytes(16))

        // 1. Exceeds VWGT_MAX_FONTS (4)
        val tooManyEntries = (1..(VWGT_MAX_FONTS + 1)).joinToString(",") { "\"Font$it\":\"$tinyB64\"" }
        val tooManyJson = """{"format":"vwgt","v":2,"fonts":{$tooManyEntries},"root":{"id":"root","type":"overlap","children":[]}}"""
        val tooManyRes = WidgetCodec.decodeAny(tooManyJson)
        assertEquals(CodecResult.Error("too_many_fonts"), tooManyRes)

        // 2. Single font exceeds VWGT_MAX_FONT_BYTES (1 MB)
        val oversizedB64 = Base64.getEncoder().encodeToString(ByteArray(VWGT_MAX_FONT_BYTES + 64))
        val tooBigSingleJson = """{"format":"vwgt","v":2,"fonts":{"Huge":"$oversizedB64"},"root":{"id":"root","type":"overlap","children":[]}}"""
        val tooBigSingleRes = WidgetCodec.decodeAny(tooBigSingleJson)
        assertEquals(CodecResult.Error("font_too_large"), tooBigSingleRes)

        // 3. Total fonts exceed VWGT_MAX_TOTAL_FONT_BYTES (2 MB): 3 x 800 KB = 2.4 MB
        val medB64 = Base64.getEncoder().encodeToString(ByteArray(800 * 1024))
        val tooBigTotalJson = """{"format":"vwgt","v":2,"fonts":{"F1":"$medB64","F2":"$medB64","F3":"$medB64"},"root":{"id":"root","type":"overlap","children":[]}}"""
        val tooBigTotalRes = WidgetCodec.decodeAny(tooBigTotalJson)
        assertEquals(CodecResult.Error("fonts_total_too_large"), tooBigTotalRes)
    }

    @Test
    fun ignoresRemoteFontUrlsAndInvalidBase64WithoutCrashing() {
        val validB64 = Base64.getEncoder().encodeToString(minimalTtfBytes(8))
        val json =
            """{
              "format":"vwgt","v":2,
              "fonts":{
                "Remote":"https://fonts.gstatic.com/s/inter/v18/inter.ttf",
                "BrokenB64":"!!!not-valid-base64!!!",
                "Valid":"$validB64"
              },
              "root":{"id":"root","type":"overlap","children":[{"type":"text","text":"Hi","font":"Remote"}]}
            }"""
        val res = WidgetCodec.decodeAny(json)
        assertTrue("Expected Ok, got $res", res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value
        assertEquals(1, doc.fonts.size)
        assertEquals(validB64, doc.fonts["Valid"])
        assertFalse(doc.fonts.containsKey("Remote"))
        assertFalse(doc.fonts.containsKey("BrokenB64"))
    }

    @Test
    fun kustomZipImportCarriesBundledFontsIntoDocumentAndMapsTextAndGlobals() {
        val displayFontBytes = minimalTtfBytes(48)
        val monoFontBytes = minimalTtfBytes(64)
        val presetJson =
            """
            {
              "preset_info": { "title": "Typography Card", "width": 720, "height": 360 },
              "preset_root": {
                "background_color": "#FF121417",
                "globals": {
                  "titlefont": { "index": "titlefont", "title": "Title Font", "type": "FONT", "value": "kfile://org.kustom.provider/fonts/Display Serif.ttf" }
                },
                "viewgroup_items": [
                  {
                    "internal_type": "TextModule",
                    "internal_title": "Clock",
                    "text_expression": "${'$'}df(HH:mm)${'$'}",
                    "text_family": "kfile://org.kustom.provider/fonts/Display Serif.ttf",
                    "text_size": 72,
                    "paint_color": "#FFFFFFFF"
                  },
                  {
                    "internal_type": "TextModule",
                    "internal_title": "Meta",
                    "text_expression": "${'$'}bi(level)${'$'}%",
                    "text_family": "fonts/JetMono.otf",
                    "text_size": 24,
                    "paint_color": "#FF94A3B8"
                  },
                  {
                    "internal_type": "TextModule",
                    "internal_title": "GlobalStyled",
                    "text_expression": "Hello",
                    "internal_formulas": { "text_family": "${'$'}gv(titlefont)${'$'}" },
                    "text_size": 24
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
            zos.putNextEntry(ZipEntry("fonts/Display Serif.ttf"))
            zos.write(displayFontBytes)
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("fonts/JetMono.otf"))
            zos.write(monoFontBytes)
            zos.closeEntry()
        }

        val res = WidgetCodec.decodeVwgtZip(baos.toByteArray())
        assertTrue("Expected Ok, got $res", res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value.document

        assertEquals(2, doc.fonts.size)
        assertEquals(Base64.getEncoder().encodeToString(displayFontBytes), doc.fonts["Display Serif"])
        assertEquals(Base64.getEncoder().encodeToString(monoFontBytes), doc.fonts["JetMono"])

        val clock = doc.root.children[0] as WidgetLayer.TextLayer
        val meta = doc.root.children[1] as WidgetLayer.TextLayer
        val globalStyled = doc.root.children[2] as WidgetLayer.TextLayer
        assertEquals("Display Serif", clock.fontFamily)
        assertEquals("JetMono", meta.fontFamily)
        assertEquals("\$gv(titlefont)\$", globalStyled.fontFamily)
        assertEquals("Display Serif", doc.globals.first { it.name == "titlefont" }.value)
    }
}
