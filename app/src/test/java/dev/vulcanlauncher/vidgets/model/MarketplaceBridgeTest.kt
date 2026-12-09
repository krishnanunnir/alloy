package dev.vulcanlauncher.vidgets.model

import java.io.File
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceBridgeTest {
    private val sampleDoc =
        WidgetDocument(
            id = "bridge_sample",
            name = "Bridge Sample Clock",
            category = "Clocks",
            designWidthDp = 336f,
            designHeightDp = 168f,
            globals = listOf(GlobalVar("accent", GlobalType.COLOR, "Accent", "#2563EB")),
            root =
                WidgetLayer.OverlapGroup(
                    id = "root",
                    name = "Root",
                    children =
                        listOf(
                            WidgetLayer.TextLayer(name = "Time", text = "\$df(HH:mm)\$", sizeSp = 40f),
                        ),
                ),
        )

    @Test
    fun deepLinkAndCustomStudioBaseRoundTrip() {
        val deepLink = WidgetCodec.encodeDeepLink(sampleDoc)
        assertNotNull(deepLink)
        assertTrue(deepLink!!.startsWith("vidgets://import#w="))

        val decodedDeep = (WidgetCodec.decodeAny(deepLink) as CodecResult.Ok).value
        assertEquals(sampleDoc.name, decodedDeep.name)
        assertEquals(1, decodedDeep.globals.size)

        val customStudio = WidgetCodec.encodeShareLink(sampleDoc, "https://studio.example.com/builder/")
        assertNotNull(customStudio)
        assertTrue(customStudio!!.startsWith("https://studio.example.com/builder/#w="))
        val decodedCustom = (WidgetCodec.decodeAny(customStudio) as CodecResult.Ok).value
        assertEquals(sampleDoc.id, decodedCustom.id)
    }

    @Test
    fun legacyPlainBase64ShareLinkStillDecodes() {
        val rawJson = WidgetCodec.encodeJson(sampleDoc, pretty = false)
        val plainB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(rawJson.toByteArray(Charsets.UTF_8))
        val legacyLink = "https://vulcanlauncher.dev/widgets/#w=$plainB64"
        val decoded = (WidgetCodec.decodeAny(legacyLink) as CodecResult.Ok).value
        assertEquals(sampleDoc.name, decoded.name)
    }

    @Test
    fun marketplaceCatalogParsesEmbeddedAndShareLinkAndDeduplicates() {
        val shareLink = WidgetCodec.encodeShareLink(sampleDoc)!!
        val raw =
            """{
              "schema": "vidgets-catalog-1",
              "widgets": [
                {
                  "id": "entry_one",
                  "name": "Catalog One",
                  "author": "@alice",
                  "category": "Clocks",
                  "description": "Clean clock from link",
                  "tags": ["clock", "minimal"],
                  "shareLink": "$shareLink"
                },
                {
                  "id": "entry_one",
                  "name": "Duplicate Should Skip",
                  "shareLink": "$shareLink"
                },
                {
                  "id": "bad_entry",
                  "shareLink": "not-valid-at-all"
                }
              ]
            }"""

        val items = MarketplaceCatalog.parse(raw)
        assertEquals(1, items.size)
        assertEquals("entry_one", items[0].id)
        assertEquals("Catalog One", items[0].document.name)
        assertEquals("@alice", items[0].author)
        assertTrue(items[0].isCommunity)
        assertEquals(listOf("clock", "minimal"), items[0].tags)
    }

    @Test
    fun bundledWebCatalogJsonParsesCleanly() {
        val candidates = listOf(File("web/catalog.json"), File("../web/catalog.json"))
        val file = candidates.firstOrNull { it.isFile }
        assertNotNull("Expected web/catalog.json to exist", file)
        val items = MarketplaceCatalog.parse(file!!.readText(Charsets.UTF_8))
        assertTrue("Expected at least 2 valid widgets in web/catalog.json", items.size >= 2)
        assertTrue(items.all { it.document.root.children.isNotEmpty() })
    }
}
