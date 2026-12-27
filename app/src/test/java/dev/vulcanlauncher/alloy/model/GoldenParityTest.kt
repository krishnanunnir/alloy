package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.AirQualitySnapshot
import dev.vulcanlauncher.alloy.formula.AmbientSensorsSnapshot
import dev.vulcanlauncher.alloy.formula.DataUsageSnapshot
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.NetworkSnapshot
import dev.vulcanlauncher.alloy.formula.SceneSnapshot
import dev.vulcanlauncher.alloy.formula.WeatherSnapshot
import dev.vulcanlauncher.alloy.render.calendarGrid
import dev.vulcanlauncher.alloy.render.clockHandGeometry
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Shared Web <-> Android parity test suite reading docs/golden-parity.json.
 * The exact same vectors are asserted against web/studio.html by scripts/test-web-parity.mjs.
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
        val nowMs = System.currentTimeMillis()
        val scObj = fix.optJSONObject("scene")
        val scene =
            if (scObj != null) {
                val ageSec = scObj.optDouble("tapAgeSec", Double.NaN)
                val lastTapMs = if (ageSec.isFinite() && ageSec >= 0.0) nowMs - kotlin.math.round(ageSec * 1000.0).toLong() else 0L
                SceneSnapshot(
                    lastTapMs = lastTapMs,
                    tapWidgetId = scObj.optInt("tapWidgetId", -1),
                    tapX = scObj.optDouble("tapX", Double.NaN).toFloat(),
                    tapY = scObj.optDouble("tapY", Double.NaN).toFloat(),
                    audioLevel = scObj.optDouble("audioLevel", 0.0).toFloat(),
                    wallPrimaryHex = scObj.optString("wallPrimaryHex", ""),
                    wallSecondaryHex = scObj.optString("wallSecondaryHex", ""),
                    wallTertiaryHex = scObj.optString("wallTertiaryHex", ""),
                    accentHex = scObj.optString("accentHex", ""),
                    wallpaperActive = scObj.optBoolean("wallpaperActive", false),
                )
            } else {
                SceneSnapshot()
            }
        return FormulaContext(
            nowMs = nowMs,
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
            scene = scene,
            globals = globals,
            counters = counters,
            apiFeeds = apiFeeds,
        )
    }

    @Test
    fun calendarGridMatchesWebTwin() {
        val vectors = loadGoldenJson().getJSONArray("calendarGridVectors")
        for (i in 0 until vectors.length()) {
            val v = vectors.getJSONObject(i)
            val g = calendarGrid(v.getDouble("w").toFloat(), v.getDouble("h").toFloat(), v.getInt("lead"), v.getInt("days"), v.getBoolean("header"))
            assertEquals("rows[$i]", v.getInt("rows"), g.rows)
            assertEquals("headerH[$i]", v.getDouble("headerH").toFloat(), g.headerH, 0.01f)
            assertEquals("rowH[$i]", v.getDouble("rowH").toFloat(), g.rowH, 0.01f)
            assertEquals("dayText[$i]", v.getDouble("dayText").toFloat(), g.dayText, 0.01f)
        }
    }

    @Test
    fun clockHandGeometryMatchesWebTwin() {
        val vectors = loadGoldenJson().getJSONArray("clockHandVectors")
        for (i in 0 until vectors.length()) {
            val v = vectors.getJSONObject(i)
            val g =
                clockHandGeometry(
                    v.getDouble("side").toFloat(), v.getDouble("dp").toFloat(), v.getDouble("width").toFloat(),
                    v.getDouble("hourLen").toFloat(), v.getDouble("minLen").toFloat(), v.getDouble("secLen").toFloat(),
                )
            val e = v.getJSONObject("expect")
            val actual =
                mapOf(
                    "hourLen" to g.hourLen, "minuteLen" to g.minuteLen, "secondLen" to g.secondLen, "secondTail" to g.secondTail,
                    "hourW" to g.hourW, "minuteW" to g.minuteW, "secondW" to g.secondW, "dotR" to g.dotR,
                )
            for ((k, value) in actual) assertEquals("$k[$i]", e.getDouble(k).toFloat(), value, 0.01f)
        }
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
    fun canonicalShaderWallpaperRoundTripsAndAnalyzes() {
        val root = loadGoldenJson()
        val raw = root.getJSONObject("canonicalShaderWallpaper").toString()
        val decodedRes = WidgetCodec.decodeAny(raw)
        assertTrue("Shader wallpaper decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val doc = (decodedRes as CodecResult.Ok).value
        assertEquals(DocumentKind.WALLPAPER, doc.kind)
        assertEquals(2, doc.root.children.size)

        val aurora = doc.root.children[0] as WidgetLayer.ShaderLayer
        assertEquals("aurora", aurora.shader)
        assertEquals(4, aurora.colors.size)
        assertTrue(aurora.colors[1].contains("bi(level)"))
        assertEquals("\$if(mi(state)='PLAYING', 1.5, 0.85)\$", aurora.speed)
        assertEquals("1.1", aurora.intensity)
        assertEquals("1.2", aurora.scale)

        val glass = doc.root.children[1] as WidgetLayer.ShaderLayer
        assertEquals("glass", glass.shader)
        assertEquals(28f, glass.cornerRadiusDp, 0.01f)
        assertEquals(BlendModeKind.SCREEN, glass.blendMode)

        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc)
        assertTrue(deps.hasShaders)
        assertTrue(deps.needsBattery)
        assertTrue(deps.needsMedia)
        assertTrue(deps.warnings.isEmpty())

        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        assertEquals(doc.root.children.size, reDecoded.root.children.size)
        assertEquals(aurora.colors, (reDecoded.root.children[0] as WidgetLayer.ShaderLayer).colors)
        assertEquals(glass.blendMode, (reDecoded.root.children[1] as WidgetLayer.ShaderLayer).blendMode)
    }

    @Test
    fun canonicalHtmlParityWidgetRoundTripsAllNewKeys() {
        val root = loadGoldenJson()
        val raw = root.getJSONObject("canonicalHtmlParityWidget").toString()
        val decodedRes = WidgetCodec.decodeAny(raw)
        assertTrue("HTML parity widget decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val doc = (decodedRes as CodecResult.Ok).value

        val shape = doc.root.children.first { it.id == "sh_outline" } as WidgetLayer.ShapeLayer
        assertEquals(2f, shape.outline.widthDp, 0.01f)
        assertEquals("#2563EB", shape.outline.color)
        assertEquals(4f, shape.outline.dashDp, 0.01f)
        assertEquals(4f, shape.outlineOffsetDp, 0.01f)

        val text = doc.root.children.first { it.id == "tx_decorated" } as WidgetLayer.TextLayer
        assertFalse(text.ellipsis)
        assertEquals("pre-wrap", text.whiteSpace)
        assertEquals("underline line-through", text.decoration?.line)
        assertEquals("#DC2626", text.decoration?.color)
        assertEquals("wavy", text.decoration?.style)
        assertEquals(1.5f, text.decoration?.thicknessDp ?: 0f, 0.01f)

        val img = doc.root.children.first { it.id == "im_tiled" } as WidgetLayer.ImageLayer
        assertTrue(img.source.startsWith("data:image/png;base64,"))
        assertEquals(ImageScaleMode.NONE, img.scaleMode)
        assertEquals(listOf(12f, 4f, 12f, 4f), img.cornerRadiiDp)
        assertEquals(0.25f, img.posX, 0.001f)
        assertEquals(0.75f, img.posY, 0.001f)
        assertEquals("repeat-x", img.repeat)
        assertEquals(24f, img.tileWidthDp, 0.01f)
        assertEquals(16f, img.tileHeightDp, 0.01f)

        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        assertEquals(shape.outline, (reDecoded.root.children[0] as WidgetLayer.ShapeLayer).outline)
        assertEquals(shape.outlineOffsetDp, (reDecoded.root.children[0] as WidgetLayer.ShapeLayer).outlineOffsetDp, 0.01f)
        assertEquals(text.decoration, (reDecoded.root.children[1] as WidgetLayer.TextLayer).decoration)
        assertEquals(text.whiteSpace, (reDecoded.root.children[1] as WidgetLayer.TextLayer).whiteSpace)
        assertEquals(text.ellipsis, (reDecoded.root.children[1] as WidgetLayer.TextLayer).ellipsis)
        val reImg = reDecoded.root.children[2] as WidgetLayer.ImageLayer
        assertEquals(img.source, reImg.source)
        assertEquals(img.repeat, reImg.repeat)
        assertEquals(img.tileWidthDp, reImg.tileWidthDp, 0.01f)
        assertEquals(img.cornerRadiiDp, reImg.cornerRadiiDp)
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

    @Test
    fun canonicalExpansionWidgetRoundTripsAllWaves() {
        val root = loadGoldenJson()
        val raw = root.getJSONObject("canonicalExpansionWidget").toString()
        val decodedRes = WidgetCodec.decodeAny(raw)
        assertTrue("Expansion widget decode failed: $decodedRes", decodedRes is CodecResult.Ok)
        val doc = (decodedRes as CodecResult.Ok).value

        assertEquals(45, doc.scene.targetFps)
        assertEquals("eco", doc.scene.batteryMode)
        assertEquals(1, doc.globals.size)
        assertEquals("scene", doc.globals[0].scope)
        assertFalse(doc.globals[0].persist)
        assertEquals("event:spark", doc.flows[0].on)
        assertEquals(TouchActionType.MATH_SCENE_VAR, doc.flows[0].action.type)

        val ptc = doc.root.findById("ptc_stars") as WidgetLayer.ParticleLayer
        assertEquals("stars", ptc.emitter)
        assertEquals(64, ptc.count)
        assertEquals("attract", ptc.touchReact)
        assertTrue(ptc.bounce)
        assertTrue(ptc.audioReact)
        assertEquals(BlendModeKind.ADD, ptc.blendMode)
        assertEquals(TouchActionType.EMIT_EVENT, ptc.touch.type)
        assertEquals("spark", ptc.touch.target)
        assertEquals("bi(level)>20", ptc.touch.condition)

        val rings = doc.root.findById("pr_rings") as WidgetLayer.ProgressLayer
        assertEquals(ProgressKind.ACTIVITY_RINGS, rings.kind)
        assertEquals(listOf("\$hc(pct)\$", "\$bi(level)\$"), rings.values)
        assertEquals(listOf("100", "100"), rings.maxValues)
        assertEquals(listOf("#F43F5E", "#10B981"), rings.colors)
        assertEquals(5f, rings.ringGapDp, 0.01f)
        assertEquals(48f, rings.transform.minWidthDp, 0.01f)
        assertEquals(160f, rings.transform.maxWidthDp, 0.01f)
        assertEquals(1f, rings.transform.aspectRatio, 0.01f)
        assertEquals(2, rings.transform.animations.size)
        assertEquals(AnimEase.CUBIC_BEZIER, rings.transform.animations[0].ease)
        assertEquals(listOf(0.2f, 0.8f, 0.2f, 1f), rings.transform.animations[0].bezier)
        assertEquals(3, rings.transform.animations[0].repeatCount)
        assertTrue(rings.transform.animations[0].alternate)
        assertEquals(AnimTrigger.EVENT, rings.transform.animations[1].trigger)
        assertEquals(AnimEase.SPRING, rings.transform.animations[1].ease)
        assertEquals(220f, rings.transform.animations[1].springStiffness, 0.01f)
        assertEquals(16f, rings.transform.animations[1].springDamping, 0.01f)

        val donut = doc.root.findById("ch_donut") as WidgetLayer.ChartLayer
        assertEquals(ChartKind.DONUT, donut.kind)
        assertEquals(0.62f, donut.donutRatio, 0.01f)
        assertEquals(25f, donut.thresholdValue, 0.01f)
        assertTrue(donut.showMarkers)
        assertTrue(donut.showGrid)

        val hero = doc.root.findById("tx_hero") as WidgetLayer.TextLayer
        assertEquals(115f, hero.fontAxes["wdth"] ?: 0f, 0.01f)
        assertEquals(650f, hero.fontAxes["wght"] ?: 0f, 0.01f)
        assertEquals(2.5f, hero.wordSpacingDp, 0.01f)
        assertEquals(2, hero.shadows.size)
        assertEquals("M 0 20 L 200 20", hero.pathData)
        assertEquals(10f, hero.pathOffsetPct, 0.01f)
        assertEquals(0.25f, hero.transform.originX, 0.01f)
        assertEquals(0.75f, hero.transform.originY, 0.01f)
        assertEquals("12", hero.transform.rotXDeg)
        assertEquals("-8", hero.transform.rotYDeg)
        assertEquals(800f, hero.transform.perspectiveDp, 0.01f)

        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        val rePtc = reDecoded.root.findById("ptc_stars") as WidgetLayer.ParticleLayer
        assertEquals("attract", rePtc.touchReact)
        assertEquals(TouchActionType.EMIT_EVENT, rePtc.touch.type)
        assertEquals("bi(level)>20", rePtc.touch.condition)
    }
}
