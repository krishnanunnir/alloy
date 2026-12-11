package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.AirQualitySnapshot
import dev.vulcanlauncher.alloy.formula.AmbientSensorsSnapshot
import dev.vulcanlauncher.alloy.formula.DataUsageSnapshot
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.NetworkSnapshot
import dev.vulcanlauncher.alloy.formula.WeatherSnapshot
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Shared Web <-> Android parity test suite reading docs/golden-parity.json.
 * The exact same vectors are asserted against web/index.html by scripts/test-web-parity.mjs.
 */
class GoldenParityTest {

    private fun loadGoldenJson(): JSONObject {
        val candidates =
            listOf(
                File("docs/golden-parity.json"),
                File("../docs/golden-parity.json"),
            )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not find docs/golden-parity.json from ${File(".").absolutePath}")
        return JSONObject(file.readText())
    }

    private fun buildContext(fix: JSONObject): FormulaContext {
        val globalsObj = fix.getJSONObject("globals")
        val globals = buildMap {
            for (k in globalsObj.keys()) put(k, globalsObj.getString(k))
        }
        val countersObj = fix.getJSONObject("counters")
        val counters = buildMap {
            for (k in countersObj.keys()) put(k, countersObj.getInt(k))
        }
        val apisObj = fix.getJSONObject("apis")
        val apiFeeds = buildMap {
            for (k in apisObj.keys()) put(k, apisObj.get(k).toString())
        }
        val dataUsageObj = fix.optJSONObject("dataUsage")
        val dataUsage =
            if (dataUsageObj != null) {
                DataUsageSnapshot(
                    mobileTodayBytes = dataUsageObj.optLong("mobileTodayBytes", -1L),
                    mobileMonthBytes = dataUsageObj.optLong("mobileMonthBytes", -1L),
                    wifiTodayBytes = dataUsageObj.optLong("wifiTodayBytes", -1L),
                    wifiMonthBytes = dataUsageObj.optLong("wifiMonthBytes", -1L),
                    source = dataUsageObj.optString("source", "boot"),
                )
            } else {
                DataUsageSnapshot()
            }
        val ambObj = fix.optJSONObject("ambientSensors")
        val ambientSensors =
            if (ambObj != null) {
                AmbientSensorsSnapshot(
                    lux = ambObj.optDouble("lux", Double.NaN).toFloat(),
                    pressureHpa = ambObj.optDouble("pressureHpa", Double.NaN).toFloat(),
                )
            } else {
                AmbientSensorsSnapshot()
            }
        return FormulaContext(
            batteryPct = fix.getInt("batteryPct"),
            batteryCharging = fix.getBoolean("batteryCharging"),
            batteryTempC = fix.getDouble("batteryTempC").toFloat(),
            batteryChargeEtaMin = fix.optInt("batteryChargeEtaMin", 0),
            batteryCycles = fix.optInt("batteryCycles", -1),
            batteryHealth = fix.optString("batteryHealth", ""),
            ramPct = fix.getInt("ramPct"),
            mediaTitle = fix.getString("mediaTitle"),
            mediaArtist = fix.getString("mediaArtist"),
            mediaPlaying = fix.getBoolean("mediaPlaying"),
            mediaPosMs = fix.getLong("mediaPosMs"),
            mediaDurMs = fix.getLong("mediaDurMs"),
            notifCount = fix.getInt("notifCount"),
            weather =
                WeatherSnapshot(
                    city = "Bengaluru",
                    tempC = fix.getDouble("weatherTempC").toFloat(),
                    condition = fix.getString("weatherCond"),
                    icon = "partly_cloudy",
                ),
            airQuality = AirQualitySnapshot(usAqi = fix.getInt("aqiUs"), pm25 = 12f, pm10 = 20f),
            network =
                NetworkSnapshot(
                    wifiConnected = true,
                    wifiSignalPct = fix.optInt("wifiSignalPct", 0),
                    wifiLevel = fix.optInt("wifiLevel", -1),
                    wifiRssi = fix.optInt("wifiRssi", Int.MIN_VALUE),
                    cellLevel = fix.optInt("cellLevel", -1),
                    mobileConnected = true,
                ),
            dataUsage = dataUsage,
            ambientSensors = ambientSensors,
            globals = globals,
            counters = counters,
            apiFeeds = apiFeeds,
        )
    }

    @Test
    fun allGoldenFormulaVectorsMatch() {
        val root = loadGoldenJson()
        val ctx = buildContext(root.getJSONObject("fixture"))
        val vectors = root.getJSONArray("formulaVectors")
        assertTrue("Expected at least 20 golden vectors", vectors.length() >= 20)
        for (i in 0 until vectors.length()) {
            val vec = vectors.getJSONObject(i)
            val name = vec.getString("name")
            val expr = vec.getString("expr")
            val expected = vec.getString("expected")
            val actual = FormulaEngine.evalTemplate(expr, ctx)
            assertEquals("Golden formula mismatch [$name]: $expr", expected, actual)
        }
    }

    @Test
    fun canonicalWidgetRoundTripsAndShareUrlGzipWorks() {
        val root = loadGoldenJson()
        val widgetJson = root.getJSONObject("canonicalWidget").toString()
        val res = WidgetCodec.decodeAny(widgetJson)
        assertTrue("Decode failed: $res", res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value
        assertEquals("golden_api_widget", doc.id)
        assertEquals(1, doc.apiSpecs.size)
        assertEquals("github", doc.apiSpecs.first().id)
        assertEquals(listOf("Authorization"), doc.apiSpecs.first().headerNames)

        val children = doc.root.children
        val title = children.first { it.id == "t_title" } as WidgetLayer.TextLayer
        assertNotNull(title.shadow)
        assertEquals(6f, title.shadow!!.radiusDp, 0.01f)
        val prog = children.first { it.id == "p_seg" } as WidgetLayer.ProgressLayer
        assertEquals(ProgressKind.SEGMENTED_BAR, prog.kind)
        val chart = children.first { it.id == "ch_temp" } as WidgetLayer.ChartLayer
        assertEquals("weather.hourly_temp", chart.source)

        val encoded = WidgetCodec.encodeJson(doc)
        val decodedRes = WidgetCodec.decodeAny(encoded)
        assertTrue("Re-decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val decoded = (decodedRes as CodecResult.Ok).value
        assertEquals(doc.id, decoded.id)
        assertEquals(doc.apiSpecs, decoded.apiSpecs)
        assertEquals(doc.root.children.size, decoded.root.children.size)

        val shareUrl = WidgetCodec.encodeShareLink(doc)
        assertNotNull("Expected compressed share link", shareUrl)
        assertTrue(shareUrl!!.startsWith("https://alloy.vulcanlauncher.dev/#w="))
        val fromShareRes = WidgetCodec.decodeAny(shareUrl)
        assertTrue("Share decode failed: $fromShareRes", fromShareRes is CodecResult.Ok)
        val fromShare = (fromShareRes as CodecResult.Ok).value
        assertEquals(doc.id, fromShare.id)
        assertEquals(doc.apiSpecs.first().url, fromShare.apiSpecs.first().url)
    }

    @Test
    fun webCatalogWidgetsDecodeCleanlyInAndroidCodec() {
        val candidates = listOf(File("web/catalog.json"), File("../web/catalog.json"))
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not find web/catalog.json")
        val items = MarketplaceCatalog.parse(file.readText())
        assertTrue("Catalog should have widgets", items.isNotEmpty())
        for (entry in items) {
            assertTrue("Widget ${entry.id} has empty name", entry.document.name.isNotBlank())
            assertTrue("Widget ${entry.id} has no layers", entry.document.root.children.isNotEmpty())
        }
    }

    @Test
    fun canonicalVwgt2WidgetRoundTripsAllNewPrimitivesAndProperties() {
        val root = loadGoldenJson()
        val raw = root.getJSONObject("canonicalWidgetV2").toString()
        val decodedRes = WidgetCodec.decodeAny(raw)
        assertTrue("vwgt-2 decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val doc = (decodedRes as CodecResult.Ok).value
        assertEquals(2, doc.version)
        assertEquals("grain", doc.background.fill.texture)
        assertEquals(3, doc.background.fill.stops.size)

        val glass = doc.root.children.first { it.id == "sh_glass" } as WidgetLayer.ShapeLayer
        assertEquals(12f, glass.blurBehindDp, 0.01f)
        assertEquals("wide,large", glass.transform.whenSize)
        assertEquals(1f, glass.transform.flexGrow, 0.01f)
        assertEquals(3f, glass.sideBorders?.left?.widthDp ?: 0f, 0.01f)
        assertEquals(2, glass.shadows.size)
        assertTrue(glass.shadows[1].inset)

        val gradTx = doc.root.children.first { it.id == "tx_grad" } as WidgetLayer.TextLayer
        assertEquals(3, gradTx.textFill?.stops?.size)

        val pathLayer = doc.root.children.first { it.id == "pt_star" } as WidgetLayer.PathLayer
        assertEquals("evenodd", pathLayer.fillRule)
        assertEquals(24f, pathLayer.viewBoxW, 0.01f)

        val repeatLayer = doc.root.children.first { it.id == "rp_tags" } as WidgetLayer.RepeatLayer
        assertEquals("api.github.tags", repeatLayer.source)
        assertEquals("tag", repeatLayer.itemVar)
        assertEquals(3, repeatLayer.limit)
        assertEquals(1, repeatLayer.children.size)

        val heatmap = doc.root.children.first { it.id == "hm_habit" } as WidgetLayer.HeatmapLayer
        assertEquals(12, heatmap.cols)
        assertEquals(7, heatmap.rows)

        val qr = doc.root.children.first { it.id == "qr_link" } as WidgetLayer.QrLayer
        assertEquals("https://vulcanlauncher.dev", qr.value)

        // Full encode -> re-decode round-trip
        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        assertEquals(doc.root.children.size, reDecoded.root.children.size)
        assertEquals("grain", reDecoded.background.fill.texture)
        assertEquals(3, (reDecoded.root.children.first { it.id == "tx_grad" } as WidgetLayer.TextLayer).textFill?.stops?.size)
        assertEquals("api.github.tags", (reDecoded.root.children.first { it.id == "rp_tags" } as WidgetLayer.RepeatLayer).source)
        assertEquals("https://vulcanlauncher.dev", (reDecoded.root.children.first { it.id == "qr_link" } as WidgetLayer.QrLayer).value)

        // Verify pure-Kotlin QR encoder produces valid Version 2 (25x25) matrix with 3 finder patterns
        val matrix = dev.vulcanlauncher.alloy.render.QrEncoder.encode(qr.value)
        assertEquals(25, matrix.size)
        assertTrue(matrix[0][0] && matrix[3][3] && matrix[6][6]) // top-left finder
        assertTrue(matrix[0][24] && matrix[3][21]) // top-right finder
        assertTrue(matrix[24][0] && matrix[21][3]) // bottom-left finder
        assertTrue(matrix[25 - 8][8]) // fixed dark module
    }

    @Test
    fun canonicalFontWidgetRoundTripsEmbeddedFont() {
        val root = loadGoldenJson()
        val raw = root.getJSONObject("canonicalFontWidget").toString()
        val decodedRes = WidgetCodec.decodeAny(raw)
        assertTrue("Font widget decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val doc = (decodedRes as CodecResult.Ok).value
        assertEquals("AAEAAAAAAAAAAAAA", doc.fonts["AlloyDisplay"])
        val tx = doc.root.children.first { it.id == "tx_custom" } as WidgetLayer.TextLayer
        assertEquals("AlloyDisplay", tx.fontFamily)
        assertEquals(700, tx.weight)
        assertTrue(tx.italic)

        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        assertEquals(doc.fonts, reDecoded.fonts)
    }

    @Test
    fun canonicalPagerWidgetRoundTripsManualTransitionAndPagerTouch() {
        val root = loadGoldenJson()
        val raw = root.getJSONObject("canonicalPagerWidget").toString()
        val decodedRes = WidgetCodec.decodeAny(raw)
        assertTrue("Pager widget decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val doc = (decodedRes as CodecResult.Ok).value

        val flipPager = doc.root.findById("pg_flip") as WidgetLayer.OverlapGroup
        assertTrue(flipPager.pager)
        assertEquals(0, flipPager.pagerIntervalMs)
        assertEquals(PagerTransition.FLIP, flipPager.pagerTransition)
        assertEquals(TouchActionType.PAGER, flipPager.touch.type)
        assertEquals("next", flipPager.touch.target)
        assertTrue(flipPager.touch.haptic)

        val slidePager = doc.root.findById("pg_slide") as WidgetLayer.OverlapGroup
        assertTrue(slidePager.pager)
        assertEquals(5_000, slidePager.pagerIntervalMs)
        assertEquals(PagerTransition.SLIDE, slidePager.pagerTransition)

        assertEquals(TouchActionType.PAGER, doc.rootTouch.type)
        assertEquals("0", doc.rootTouch.target)
        assertEquals("1", doc.rootTouch.arg)

        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        val reFlip = reDecoded.root.findById("pg_flip") as WidgetLayer.OverlapGroup
        assertEquals(0, reFlip.pagerIntervalMs)
        assertEquals(PagerTransition.FLIP, reFlip.pagerTransition)
        assertEquals(TouchActionType.PAGER, reFlip.touch.type)
        val reSlide = reDecoded.root.findById("pg_slide") as WidgetLayer.OverlapGroup
        assertEquals(5_000, reSlide.pagerIntervalMs)
        assertEquals(PagerTransition.SLIDE, reSlide.pagerTransition)
    }
}
