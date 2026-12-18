package dev.vulcanlauncher.alloy.model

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
        assertTrue(deepLink!!.startsWith("alloy://import#w="))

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
        val legacyLink = "https://alloy.vulcanlauncher.dev/#w=$plainB64"
        val decoded = (WidgetCodec.decodeAny(legacyLink) as CodecResult.Ok).value
        assertEquals(sampleDoc.name, decoded.name)
    }
}
