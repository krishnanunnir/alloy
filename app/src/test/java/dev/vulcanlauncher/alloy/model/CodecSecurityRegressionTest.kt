package dev.vulcanlauncher.alloy.model

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecSecurityRegressionTest {

    // --- optFiniteDouble: NaN/Infinity injection ---

    @Test
    fun optFiniteDoubleRejectsNaNString() {
        val obj = JSONObject().put("value", "NaN")
        assertEquals(42.0, optFiniteDouble(obj, "value", 42.0), 0.001)
    }

    @Test
    fun optFiniteDoubleRejectsInfinityString() {
        val obj = JSONObject().put("value", "Infinity")
        assertEquals(42.0, optFiniteDouble(obj, "value", 42.0), 0.001)
    }

    @Test
    fun optFiniteDoubleRejectsNegativeInfinityString() {
        val obj = JSONObject().put("value", "-Infinity")
        assertEquals(42.0, optFiniteDouble(obj, "value", 42.0), 0.001)
    }

    @Test
    fun optFiniteDoubleAcceptsValidNumber() {
        val obj = JSONObject().put("value", 3.14)
        assertEquals(3.14, optFiniteDouble(obj, "value", 42.0), 0.001)
    }

    @Test
    fun optFiniteDoubleReturnsFallbackForMissingKey() {
        val obj = JSONObject()
        assertEquals(42.0, optFiniteDouble(obj, "missing", 42.0), 0.001)
    }

    @Test
    fun decodeTransformNaNScaleXBypassesCoerceIn() {
        // Before fix: optDouble("sx") returns NaN, .toFloat() = Float.NaN, coerceIn returns NaN
        val transformJson = JSONObject().put("sx", "NaN")
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("root", JSONObject()
                .put("type", "overlap")
                .put("t", transformJson)
                .put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        val scaleX = doc.root.transform.scaleX
        assertTrue("scaleX should be finite, got $scaleX", scaleX.isFinite())
        assertTrue("scaleX should be in [0.05, 8], got $scaleX", scaleX in 0.05f..8f)
    }

    @Test
    fun decodeTransformInfinityPaddingBypassesCoerceIn() {
        val transformJson = JSONObject().put("pad", "Infinity")
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("root", JSONObject()
                .put("type", "overlap")
                .put("t", transformJson)
                .put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        val pad = doc.root.transform.paddingDp
        assertTrue("paddingDp should be finite, got $pad", pad.isFinite())
        assertTrue("paddingDp should be in [0, 64], got $pad", pad in 0f..64f)
    }

    // --- decodeTransform expression string caps ---

    @Test
    fun decodeTransformCapsLongExpressionStrings() {
        val longExpr = "1+".repeat(500) + "1" // ~1500 chars
        val transformJson = JSONObject()
            .put("x", longExpr)
            .put("y", longExpr)
            .put("rot", longExpr)
            .put("alpha", longExpr)
            .put("vis", longExpr)
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("root", JSONObject()
                .put("type", "overlap")
                .put("t", transformJson)
                .put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertTrue("xDp should be capped at 512", doc.root.transform.xDp.length <= MAX_TRANSFORM_EXPR_CHARS)
        assertTrue("yDp should be capped at 512", doc.root.transform.yDp.length <= MAX_TRANSFORM_EXPR_CHARS)
        assertTrue("rotationDeg should be capped at 512", doc.root.transform.rotationDeg.length <= MAX_TRANSFORM_EXPR_CHARS)
        assertTrue("opacity should be capped at 512", doc.root.transform.opacity.length <= MAX_TRANSFORM_EXPR_CHARS)
        assertTrue("visible should be capped at 512", doc.root.transform.visible.length <= MAX_TRANSFORM_EXPR_CHARS)
    }

    // --- ZIP entry count cap ---

    @Test
    fun decodeVwgtZipRejectsTooManyEntries() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("widget.json"))
            zos.write("{\"format\":\"vwgt\",\"v\":2,\"id\":\"t\",\"name\":\"T\",\"w\":320,\"h\":156,\"root\":{\"type\":\"overlap\",\"children\":[]}}".toByteArray())
            zos.closeEntry()
            for (i in 0 until MAX_ZIP_ENTRIES + 10) {
                zos.putNextEntry(ZipEntry("assets/file_$i.png"))
                zos.write(byteArrayOf(1, 2, 3))
                zos.closeEntry()
            }
        }
        val result = WidgetCodec.decodeVwgtZip(baos.toByteArray())
        assertTrue(result is CodecResult.Error)
        assertEquals("too_many_zip_entries", (result as CodecResult.Error).reason)
    }

    @Test
    fun decodePackRejectsTooManyEntries() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write("{\"format\":\"vwgtpack\",\"v\":1}".toByteArray())
            zos.closeEntry()
            for (i in 0 until MAX_ZIP_ENTRIES + 10) {
                zos.putNextEntry(ZipEntry("assets/file_$i.png"))
                zos.write(byteArrayOf(1, 2, 3))
                zos.closeEntry()
            }
        }
        val result = WidgetBackupPack.decodePack(baos.toByteArray())
        assertTrue(result is CodecResult.Error)
        assertEquals("too_many_zip_entries", (result as CodecResult.Error).reason)
    }

    // --- Duplicate ZIP entry fixes ---

    @Test
    fun encodeVwgtZipDeduplicatesAssetPaths() {
        val doc = WidgetDocument(id = "test", name = "Test", root = WidgetLayer.OverlapGroup())
        // Two assets that sanitize to the same path
        val assets = mapOf(
            "assets/photo.png" to byteArrayOf(1, 2, 3),
            "assets/photo.png" to byteArrayOf(4, 5, 6), // This won't survive as a Map key, but tests the dedup logic
        )
        // Use a list-like approach: create two entries with same sanitized path via different raw paths
        val pkg = WidgetPackage(doc, mapOf(
            "assets/image.png" to byteArrayOf(1, 2, 3),
            "assets/./image.png" to byteArrayOf(4, 5, 6), // sanitizes to same path
        ))
        val bytes = WidgetCodec.encodeVwgtZip(pkg)
        // Should not crash with "duplicate entry" error
        assertTrue(bytes.isNotEmpty())
        // Should be decodable
        val result = WidgetCodec.decodeVwgtZip(bytes)
        assertTrue(result is CodecResult.Ok)
    }

    @Test
    fun encodePackDeduplicatesPresetIds() {
        val doc1 = WidgetDocument(id = "same_id", name = "One", root = WidgetLayer.OverlapGroup())
        val doc2 = WidgetDocument(id = "same_id", name = "Two", root = WidgetLayer.OverlapGroup())
        val bundle = WidgetBackupBundle(presets = listOf(doc1, doc2))
        val bytes = WidgetBackupPack.encodePack(bundle)
        // Should not crash with "duplicate entry" error
        assertTrue(bytes.isNotEmpty())
        val result = WidgetBackupPack.decodePack(bytes)
        assertTrue(result is CodecResult.Ok)
        assertEquals(2, (result as CodecResult.Ok).value.presets.size)
    }

    @Test
    fun encodePackDeduplicatesKomponentIds() {
        val k1 = WidgetLayer.KomponentLayer(id = "same_komp", name = "K1")
        val k2 = WidgetLayer.KomponentLayer(id = "same_komp", name = "K2")
        val bundle = WidgetBackupBundle(komponents = listOf(k1, k2))
        val bytes = WidgetBackupPack.encodePack(bundle)
        assertTrue(bytes.isNotEmpty())
        val result = WidgetBackupPack.decodePack(bytes)
        assertTrue(result is CodecResult.Ok)
        assertEquals(2, (result as CodecResult.Ok).value.komponents.size)
    }

    @Test
    fun encodePackDeduplicatesAssetPaths() {
        val bundle = WidgetBackupBundle(
            assets = mapOf(
                "assets/icon.png" to byteArrayOf(1, 2, 3),
                "assets/./icon.png" to byteArrayOf(4, 5, 6),
            ),
        )
        val bytes = WidgetBackupPack.encodePack(bundle)
        assertTrue(bytes.isNotEmpty())
        val result = WidgetBackupPack.decodePack(bytes)
        assertTrue(result is CodecResult.Ok)
    }

    // --- ApiBlueprint URL validation ---

    @Test
    fun decodeApiBlueprintsRejectsNonHttpsUrl() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "bad")
            .put("url", "http://insecure.com/api"))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertTrue("Non-https API URL should be rejected", doc.apiSpecs.isEmpty())
    }

    @Test
    fun decodeApiBlueprintsRejectsPrivateIpUrl() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "bad")
            .put("url", "https://192.168.1.1/api"))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertTrue("Private IP API URL should be rejected", doc.apiSpecs.isEmpty())
    }

    @Test
    fun decodeApiBlueprintsAcceptsHttpsUrl() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "good")
            .put("url", "https://api.github.com/repos/example"))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals(1, doc.apiSpecs.size)
        assertEquals("https://api.github.com/repos/example", doc.apiSpecs[0].url)
    }

    @Test
    fun decodeApiBlueprintsAcceptsEmptyUrl() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "empty"))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals(1, doc.apiSpecs.size)
        assertEquals("", doc.apiSpecs[0].url)
    }

    @Test
    fun decodeApiBlueprintsAcceptsFormulaUrl() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "formula")
            .put("url", "gv(api_url)"))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals(1, doc.apiSpecs.size)
        assertEquals("gv(api_url)", doc.apiSpecs[0].url)
    }

    @Test
    fun decodeApiBlueprintsAcceptsHttpLanUrlWhenAllowLocalLanTrue() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "lan")
            .put("url", "http://192.168.1.50:8123/api/states")
            .put("allowLocalLan", true))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals(1, doc.apiSpecs.size)
        assertEquals("http://192.168.1.50:8123/api/states", doc.apiSpecs[0].url)
        assertTrue(doc.apiSpecs[0].allowLocalLan)
    }

    @Test
    fun decodeApiBlueprintsRejectsHttpLanUrlWhenAllowLocalLanFalse() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "lan")
            .put("url", "http://192.168.1.50:8123/api/states")
            .put("allowLocalLan", false))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertTrue("http:// URL should be rejected when allowLocalLan=false", doc.apiSpecs.isEmpty())
    }

    @Test
    fun decodeApiBlueprintsRejectsHttpUrlWithoutAllowLocalLanField() {
        val apiSpecs = JSONArray().put(JSONObject()
            .put("id", "lan")
            .put("url", "http://192.168.1.50:8123/api/states"))
        val docJson = JSONObject()
            .put("format", "vwgt")
            .put("v", 2)
            .put("id", "test")
            .put("name", "Test")
            .put("w", 320)
            .put("h", 156)
            .put("apiSpecs", apiSpecs)
            .put("root", JSONObject().put("type", "overlap").put("children", JSONArray()))
        val result = WidgetCodec.decodeAny(docJson.toString())
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertTrue("http:// URL should be rejected when allowLocalLan is absent", doc.apiSpecs.isEmpty())
    }

    // --- BreezyWeatherParser NaN/Infinity rejection ---

    @Test
    fun breezyWeatherRejectsNaNTemp() {
        val json = """{"location":"Test","currentTemp":"NaN"}"""
        val result = dev.vulcanlauncher.alloy.formula.BreezyWeatherParser.parse(json)
        assertNull("NaN currentTemp should be rejected", result)
    }

    @Test
    fun breezyWeatherRejectsInfinityWindSpeed() {
        val json = """{"location":"Test","currentTemp":298.15,"windSpeed":"Infinity"}"""
        val result = dev.vulcanlauncher.alloy.formula.BreezyWeatherParser.parse(json)
        assertNotNull(result)
        assertTrue("windKmh should be finite", result!!.weather.windKmh.isFinite())
        assertTrue("windKmh should be >= 0", result.weather.windKmh >= 0f)
    }

    // --- VulcanCardImporter caps ---

    @Test
    fun vulcanCardImporterCapsGlobals() {
        val params = JSONObject()
        for (i in 0 until 100) {
            params.put("param_$i", JSONObject()
                .put("type", "text")
                .put("label", "Param $i")
                .put("default", "value"))
        }
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("params", params)
            .put("blocks", JSONArray().put(JSONObject()
                .put("type", "clock")
                .put("label", "Test")))
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertTrue("Globals should be capped at VWGT_MAX_GLOBALS=${VWGT_MAX_GLOBALS}, got ${doc.globals.size}",
            doc.globals.size <= VWGT_MAX_GLOBALS)
    }

    @Test
    fun vulcanCardImporterCapsOptions() {
        val opts = JSONArray()
        for (i in 0 until 100) {
            opts.put("option_$i")
        }
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("params", JSONObject().put("choice_param", JSONObject()
                .put("type", "choice")
                .put("label", "Choice")
                .put("options", opts)
                .put("default", "option_0")))
            .put("blocks", JSONArray().put(JSONObject()
                .put("type", "clock")
                .put("label", "Test")))
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals(1, doc.globals.size)
        assertTrue("Options should be capped at 24, got ${doc.globals[0].options.size}",
            doc.globals[0].options.size <= 24)
    }

    @Test
    fun vulcanCardImporterCapsStringDefaults() {
        val longDefault = "x".repeat(1000)
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("params", JSONObject().put("text_param", JSONObject()
                .put("type", "text")
                .put("label", "Text")
                .put("default", longDefault)))
            .put("blocks", JSONArray().put(JSONObject()
                .put("type", "clock")
                .put("label", "Test")))
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals(1, doc.globals.size)
        assertTrue("String default should be capped at 512, got ${doc.globals[0].value.length}",
            doc.globals[0].value.length <= 512)
    }

    @Test
    fun vulcanCardImporterValidatesHexColors() {
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("colors", JSONObject()
                .put("bg", "not-a-color")
                .put("text", "#ZZZ")
                .put("accent", "12345"))
            .put("blocks", JSONArray().put(JSONObject()
                .put("type", "clock")
                .put("label", "Test")))
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        // Invalid colors should fall back to defaults
        assertEquals("#F7F5F0", doc.background.fill.color)
    }

    @Test
    fun vulcanCardImporterAcceptsValidHexColors() {
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("colors", JSONObject()
                .put("bg", "#AABBCC")
                .put("text", "#112233")
                .put("accent", "#FF8800"))
            .put("blocks", JSONArray().put(JSONObject()
                .put("type", "clock")
                .put("label", "Test")))
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals("#AABBCC", doc.background.fill.color)
    }

    @Test
    fun vulcanCardImporterAcceptsHexColorsWithoutHash() {
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("colors", JSONObject()
                .put("bg", "AABBCC"))
            .put("blocks", JSONArray().put(JSONObject()
                .put("type", "clock")
                .put("label", "Test")))
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        assertEquals("#AABBCC", doc.background.fill.color)
    }

    @Test
    fun vulcanCardImporterEnforcesLayerBudget() {
        // Create a card with many columns blocks that would exceed VWGT_MAX_LAYERS
        val blocks = JSONArray()
        for (i in 0 until 20) {
            val items = JSONArray()
            for (j in 0 until 50) {
                items.put(JSONObject()
                    .put("label", "Col $j")
                    .put("symbol", "star")
                    .put("value", "Val $j"))
            }
            blocks.put(JSONObject()
                .put("type", "columns")
                .put("items", items))
        }
        val cardJson = JSONObject()
            .put("v", 1)
            .put("id", "test")
            .put("name", "Test")
            .put("blocks", blocks)
        val result = VulcanCardImporter.importLegacyCard(cardJson)
        assertTrue(result is CodecResult.Ok)
        val doc = (result as CodecResult.Ok).value
        val layerCount = doc.root.countLayers()
        assertTrue("Layer count $layerCount should not exceed VWGT_MAX_LAYERS=$VWGT_MAX_LAYERS",
            layerCount <= VWGT_MAX_LAYERS)
    }
}
