package dev.vulcanlauncher.alloy.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCodecTest {
    @Test
    fun decodeLinkAcceptsShareLinksOnly() {
        val doc = WidgetDocument(id = "link_only", name = "Link Only", root = WidgetLayer.OverlapGroup(id = "root", name = "Root"))
        val link = WidgetCodec.encodeShareLink(doc, "https://alloy.vulcanlauncher.dev/")
        assertNotNull(link)
        assertTrue(WidgetCodec.decodeLink("  $link\n") is CodecResult.Ok)
        assertTrue(WidgetCodec.decodeLink("alloy://import#" + link!!.substringAfter('#')) is CodecResult.Ok)
        // Raw JSON and ordinary text are no longer ways in.
        assertEquals("not_a_link", (WidgetCodec.decodeLink(WidgetCodec.encodeJson(doc)) as CodecResult.Error).reason)
        assertEquals("not_a_link", (WidgetCodec.decodeLink("https://example.com/") as CodecResult.Error).reason)
        assertEquals("not_a_link", (WidgetCodec.decodeLink(null) as CodecResult.Error).reason)
    }

    @Test
    fun roundTripJsonAndShareLinkAndVwgtZip() {
        val doc =
            WidgetDocument(
                id = "test_widget",
                name = "Test Bento",
                designWidthDp = 320f,
                designHeightDp = 160f,
                globals =
                    listOf(
                        GlobalVar("accent", GlobalType.COLOR, "Accent", "#E8721C"),
                        GlobalVar("show_sec", GlobalType.SWITCH, "Show seconds", "false"),
                    ),
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(
                                    name = "Pill",
                                    kind = ShapeKind.ROUND_RECT,
                                    fill = FillSpec(FillMode.LINEAR_GRADIENT, "#F7F5F0", "#EDEAE4", angleDeg = 90f),
                                    clipMode = ClipMode.CLIP_NEXT,
                                ),
                                WidgetLayer.StackGroup(
                                    name = "Body",
                                    orientation = StackOrientation.HORIZONTAL,
                                    children =
                                        listOf(
                                            WidgetLayer.ClockLayer(name = "Dial", style = ClockStyle.BRAUN),
                                            WidgetLayer.TextLayer(name = "Time", text = "\$df(HH:mm)\$", sizeSp = 28f),
                                        ),
                                ),
                            ),
                    ),
            )

        val json = WidgetCodec.encodeJson(doc)
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        assertEquals(doc.id, decoded.id)
        assertEquals(doc.name, decoded.name)
        assertEquals(2, decoded.globals.size)
        assertEquals(2, decoded.root.children.size)

        val link = WidgetCodec.encodeShareLink(doc)
        assertNotNull(link)
        val fromLink = (WidgetCodec.decodeAny(link) as CodecResult.Ok).value
        assertEquals(doc.name, fromLink.name)

        val zipBytes = WidgetCodec.encodeVwgtZip(WidgetPackage(doc, mapOf("assets/bg.png" to byteArrayOf(1, 2, 3, 4))))
        val fromZip = (WidgetCodec.decodeVwgtZip(zipBytes) as CodecResult.Ok).value
        assertEquals(doc.id, fromZip.document.id)
        assertEquals(4, fromZip.assets["assets/bg.png"]?.size)
    }

    @Test
    fun rejectsOversizedAndMalformedInputs() {
        assertTrue(WidgetCodec.decodeAny("") is CodecResult.Error)
        assertTrue(WidgetCodec.decodeAny("<div>bad</div>") is CodecResult.Error)
        assertTrue(WidgetCodec.decodeAny("{\"v\":99,\"root\":{}}") is CodecResult.Error)
        assertTrue(WidgetCodec.decodeAny("{${"a".repeat(VWGT_MAX_JSON_BYTES + 16)}}") is CodecResult.Error)
    }

    @Test
    fun importsLegacyVulcanCard1Cleanly() {
        val legacy =
            """{
              "v": 1,
              "id": "battery-ring",
              "name": "Battery Ring",
              "size": "2x2",
              "refresh": "battery",
              "params": {
                "label": { "type": "text", "label": "Label", "default": "POWER" }
              },
              "blocks": [
                {
                  "type": "ring",
                  "value": "{battery.pct}",
                  "label": "{param.label}",
                  "text": "{battery.pct}%",
                  "subtext": "{battery.temp}"
                }
              ]
            }"""
        val res = WidgetCodec.decodeAny(legacy)
        assertTrue(res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value
        assertEquals("battery-ring", doc.id)
        assertEquals("Battery Ring", doc.name)
        assertEquals(1, doc.globals.size)
        assertEquals("label", doc.globals[0].name)
        assertTrue(doc.root.countLayers() >= 4)
    }

    @Test
    fun svgPathParserHandlesStandardCommandsAndRejectsOversized() {
        val ops = parseSvgPathOps("M 4 12 L 10 18 L 20 6 Z")
        assertNotNull(ops)
        assertEquals(4, ops!!.size)
        assertTrue(parseSvgPathOps("M 0 0 " + "L 1 1 ".repeat(MAX_SVG_PATH_OPS + 5)) == null)
    }

    @Test
    fun decodesAiMarkdownFencedJsonWithFriendlyAliases() {
        val aiOutput =
            """
            Sure! Here is your Swiss minimalist clock widget:
            ```json
            {
              "v": 1,
              "name": "AI Swiss Clock",
              "width": 328,
              "height": 160,
              "bg": "1A1B1D",
              "children": [
                {
                  "type": "stack",
                  "direction": "horizontal",
                  "spacing": 12,
                  "children": [
                    { "type": "text", "text": "${'$'}df(HH:mm)${'$'}", "fontSize": 36, "color": "F7F5F0" },
                    { "type": "shape", "shape": "circle", "fill": "E8721C" }
                  ]
                }
              ]
            }
            ```
            Import this file into Alloy!
            """.trimIndent()
        val res = WidgetCodec.decodeAny(aiOutput)
        assertTrue(res is CodecResult.Ok)
        val doc = (res as CodecResult.Ok).value
        assertEquals("AI Swiss Clock", doc.name)
        assertEquals("#1A1B1D", doc.background.fill.color)
        assertEquals(1, doc.root.children.size)
        val stack = doc.root.children[0] as WidgetLayer.StackGroup
        assertEquals(StackOrientation.HORIZONTAL, stack.orientation)
        assertEquals(12f, stack.gapDp, 0.01f)
        val txt = stack.children[0] as WidgetLayer.TextLayer
        assertEquals(36f, txt.sizeSp, 0.01f)
        assertEquals("#F7F5F0", txt.color)
        val shape = stack.children[1] as WidgetLayer.ShapeLayer
        assertEquals(ShapeKind.CIRCLE, shape.kind)
        assertEquals("#E8721C", shape.fill.color)
    }

    @Test
    fun aiPromptContainsSchemaAndFormulas() {
        val p = AiWidgetPrompt.buildNewWidgetPrompt("Minimal battery widget")
        assertTrue(p.contains("Minimal battery widget"))
        assertTrue(p.contains("\"format\": \"vwgt\""))
        assertTrue(p.contains("${'$'}bi(level)${'$'}"))
        assertTrue(p.contains("calendar"))
    }

    @Test
    fun roundTripsCalendarFxBlendModesActionChainsAndKomponents() {
        val doc =
            WidgetDocument(
                id = "parity_doc",
                name = "Parity Doc",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(
                                    id = "s1",
                                    kind = ShapeKind.RHOMBUS,
                                    cornerRadiiDp = listOf(12f, 4f, 12f, 4f),
                                    blendMode = BlendModeKind.MULTIPLY,
                                    touch =
                                        TouchAction(
                                            type = TouchActionType.SET_GLOBAL,
                                            target = "mode",
                                            arg = "work",
                                            chain = listOf(TouchAction(TouchActionType.VOLUME_STEP, "mute")),
                                        ),
                                ),
                                WidgetLayer.ImageLayer(
                                    id = "im1",
                                    source = "https://example.com/art.png",
                                    blurRadiusDp = 12f,
                                    saturation = 50f,
                                    brightness = 15f,
                                    contrast = 120f,
                                    sepia = true,
                                    invert = false,
                                    blendMode = BlendModeKind.OVERLAY,
                                ),
                                WidgetLayer.CalendarLayer(
                                    id = "cal1",
                                    accentColor = "#E8721C",
                                    startOnMonday = false,
                                ),
                            ),
                    ),
            )
        val decoded = (WidgetCodec.decodeAny(WidgetCodec.encodeJson(doc)) as CodecResult.Ok).value
        val s1 = decoded.root.children[0] as WidgetLayer.ShapeLayer
        assertEquals(ShapeKind.RHOMBUS, s1.kind)
        assertEquals(listOf(12f, 4f, 12f, 4f), s1.cornerRadiiDp)
        assertEquals(BlendModeKind.MULTIPLY, s1.blendMode)
        assertEquals(TouchActionType.SET_GLOBAL, s1.touch.type)
        assertEquals(1, s1.touch.chain.size)
        assertEquals(TouchActionType.VOLUME_STEP, s1.touch.chain[0].type)

        val im1 = decoded.root.children[1] as WidgetLayer.ImageLayer
        assertEquals(12f, im1.blurRadiusDp, 0.01f)
        assertEquals(50f, im1.saturation, 0.01f)
        assertTrue(im1.sepia)
        assertEquals(BlendModeKind.OVERLAY, im1.blendMode)

        val cal1 = decoded.root.children[2] as WidgetLayer.CalendarLayer
        assertEquals("#E8721C", cal1.accentColor)
        assertEquals(false, cal1.startOnMonday)

        val komp =
            WidgetLayer.KomponentLayer(
                id = "k1",
                name = "Battery Badge",
                globals = listOf(GlobalVar("accent", GlobalType.COLOR, "Accent", "#E8721C")),
                children = listOf(WidgetLayer.TextLayer(text = "\$bi(level)\$%")),
            )
        val kompDecoded = WidgetCodec.decodeKomponentJson(WidgetCodec.encodeKomponentJson(komp))
        assertNotNull(kompDecoded)
        assertEquals("Battery Badge", kompDecoded!!.name)
        assertEquals(1, kompDecoded.children.size)
    }

    @Test
    fun allBuiltinPresetsEncodeAndDecodeCleanly() {
        val presets = dev.vulcanlauncher.alloy.data.BuiltinPresets.ALL
        assertEquals(16, presets.size)
        for (p in presets) {
            val res = WidgetCodec.decodeAny(WidgetCodec.encodeJson(p))
            assertTrue("Preset ${p.id} failed round-trip", res is CodecResult.Ok)
        }
    }

    @Test
    fun klwpWallpaperRoundTripsAndEvaluatesScrollGyroGlobalAndLoopAnimations() {
        val wp = dev.vulcanlauncher.alloy.data.BuiltinPresets.meridianHorizonWallpaper()
        assertEquals(DocumentKind.WALLPAPER, wp.kind)
        assertEquals(3, wp.screenCount)
        assertEquals(2, wp.defaultScreen)

        val decoded = WidgetCodec.decodeAny(WidgetCodec.encodeJson(wp))
        assertTrue(decoded is CodecResult.Ok)
        val ok = (decoded as CodecResult.Ok).value
        assertEquals(DocumentKind.WALLPAPER, ok.kind)
        assertEquals(3, ok.screenCount)
        assertEquals(2, ok.defaultScreen)
        val orb = ok.root.findById("wp_celestial_orb")
        assertNotNull(orb)
        assertEquals(2, orb!!.transform.animations.size)

        // BG_SCROLL parallax: at centerScreen=2 (scrollX=0.5), dx=0; at Page 1 (scrollX=0), shifts right (+115dp)
        val centerCtx = dev.vulcanlauncher.alloy.formula.FormulaContext(isWallpaper = true, screenCount = 3, screenIndex = 2, scrollX = 0.5f)
        val leftCtx = dev.vulcanlauncher.alloy.formula.FormulaContext(isWallpaper = true, screenCount = 3, screenIndex = 1, scrollX = 0.0f)
        val rightCtx = dev.vulcanlauncher.alloy.formula.FormulaContext(isWallpaper = true, screenCount = 3, screenIndex = 3, scrollX = 1.0f)
        assertEquals(0f, AnimationEvaluator.evaluate(orb.transform.animations, centerCtx).dxDp, 0.05f)
        assertEquals(115f, AnimationEvaluator.evaluate(orb.transform.animations, leftCtx).dxDp, 0.2f)
        assertEquals(-115f, AnimationEvaluator.evaluate(orb.transform.animations, rightCtx).dxDp, 0.2f)

        // GYRO tilt: gyroX = 0.5 -> +12dp (amount=24)
        val gyroCtx = centerCtx.copy(gyroX = 0.5f, gyroY = -0.25f)
        val gyroDelta = AnimationEvaluator.evaluate(orb.transform.animations, gyroCtx)
        assertEquals(12f, gyroDelta.dxDp, 0.2f)
        assertEquals(-6f, gyroDelta.dyDp, 0.2f)

        // GLOBAL_SWITCH animated drawer: hidden at false (alpha=0), visible & shifted up at true (alpha=1, dy=-26dp)
        val drawer = ok.root.findById("wp_drawer_card")!!
        val closedDelta = AnimationEvaluator.evaluate(drawer.transform.animations, centerCtx.copy(globals = mapOf("drawer_open" to "false")))
        val openDelta = AnimationEvaluator.evaluate(drawer.transform.animations, centerCtx.copy(globals = mapOf("drawer_open" to "true")))
        assertEquals(0f, closedDelta.alphaMult, 0.01f)
        assertEquals(1f, openDelta.alphaMult, 0.01f)
        assertEquals(-26f, openDelta.dyDp, 0.2f)

        // KLWP si() wallpaper formulas
        assertEquals("1", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(wp)\$", centerCtx))
        assertEquals("2", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(screen)\$", centerCtx))
        assertEquals("3", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(screenc)\$", centerCtx))
        assertEquals("50", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(scroll)\$", centerCtx))
        assertEquals("50", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(gyrox)\$", gyroCtx))
    }

    @Test
    fun advancedKlwpAnimations3dComplexKeyframesAndAudioVisualizerRoundTrip() {
        val kfList =
            listOf(
                AnimKeyframe(pos = 0f, dyDp = 0f, scaleX = 1f, scaleY = 1f, rotYDeg = 0f, alpha = 0.5f),
                AnimKeyframe(pos = 50f, dyDp = -20f, scaleX = 1.2f, scaleY = 1.2f, rotYDeg = 24f, alpha = 1f),
                AnimKeyframe(pos = 100f, dyDp = 0f, scaleX = 1f, scaleY = 1f, rotYDeg = 0f, alpha = 0.5f),
            )
        val doc =
            WidgetDocument(
                id = "adv_klwp_test",
                name = "Advanced KLWP",
                kind = DocumentKind.WALLPAPER,
                screenCount = 3,
                defaultScreen = 2,
                designWidthDp = 360f,
                designHeightDp = 780f,
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(
                                    id = "card_3d",
                                    transform =
                                        LayerTransform(
                                            animations =
                                                listOf(
                                                    AnimationSpec(trigger = AnimTrigger.BG_SCROLL, action = AnimAction.ROTATE_3D_Y, amount = 30f, centerScreen = 2),
                                                    AnimationSpec(trigger = AnimTrigger.GYRO, action = AnimAction.ROTATE_3D_X, amount = 20f),
                                                    AnimationSpec(trigger = AnimTrigger.FORMULA, action = AnimAction.COMPLEX, globalName = "\$bi(level)\$", ease = AnimEase.STRAIGHT, keyframes = kfList),
                                                ),
                                        ),
                                ),
                                WidgetLayer.VisualizerLayer(
                                    id = "viz_1",
                                    style = "mirror",
                                    bars = 22,
                                    gapDp = 3f,
                                    radiusDp = 3f,
                                ),
                            ),
                    ),
            )

        // JSON round-trip preserves 3D actions, keyframes, formula trigger, and VisualizerLayer
        val decoded = WidgetCodec.decodeAny(WidgetCodec.encodeJson(doc))
        assertTrue(decoded is CodecResult.Ok)
        val ok = (decoded as CodecResult.Ok).value
        val card = ok.root.findById("card_3d")!!
        assertEquals(3, card.transform.animations.size)
        assertEquals(AnimAction.ROTATE_3D_Y, card.transform.animations[0].action)
        assertEquals(AnimAction.ROTATE_3D_X, card.transform.animations[1].action)
        assertEquals(AnimTrigger.FORMULA, card.transform.animations[2].trigger)
        assertEquals(AnimAction.COMPLEX, card.transform.animations[2].action)
        assertEquals(3, card.transform.animations[2].keyframes.size)
        val viz = ok.root.findById("viz_1") as? WidgetLayer.VisualizerLayer
        assertNotNull(viz)
        assertEquals("mirror", viz!!.style)
        assertEquals(22, viz.bars)

        // FormulaAnalyzer detects DEP_GYRO and DEP_AUDIO_FFT
        val deps = dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(ok)
        assertTrue(deps.needsGyro)
        assertTrue(deps.needsAudioFft)
        assertTrue(deps.needsBattery)

        // Evaluate 3D scroll + gyro + formula-driven complex keyframe at 25% (batteryPct=25 -> halfway between 0 and 50)
        val ctx =
            dev.vulcanlauncher.alloy.formula.FormulaContext(
                isWallpaper = true,
                screenCount = 3,
                screenIndex = 1,
                scrollX = 0f,
                gyroY = 0.5f,
                batteryPct = 25,
                audioFft = listOf(0.25f, 0.85f, 0.4f),
            )
        val delta = AnimationEvaluator.evaluate(card.transform.animations, ctx)
        // Page 1 BG_SCROLL ROTATE_3D_Y=-30 + complex kf at 25% rotY=+12 => -18 deg
        assertEquals(-18f, delta.rotYDeg, 0.1f)
        assertEquals(10f, delta.rotXDeg, 0.1f)
        assertEquals(-10f, delta.dyDp, 0.1f)
        assertEquals(1.1f, delta.scaleX, 0.01f)
        assertEquals(0.75f, delta.alphaMult, 0.01f)

        // mi(fft, i) & mi(peak) & synthesized audio spectrum
        assertEquals("85", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$mi(fft, 1)\$", ctx))
        assertEquals("85", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$mi(peak)\$", ctx))
        val playingBins = AnimationEvaluator.synthesizeAudioSpectrum(16, 123456L, playing = true)
        val pausedBins = AnimationEvaluator.synthesizeAudioSpectrum(16, 123456L, playing = false)
        assertEquals(16, playingBins.size)
        assertTrue(playingBins.any { it > 0.2f })
        assertTrue(pausedBins.all { kotlin.math.abs(it - 0.08f) < 0.001f })
    }

    @Test
    fun roundTripsFlashlightGenericIntentAndHapticTouchActions() {
        val intentTouch =
            TouchAction(
                type = TouchActionType.LAUNCH_INTENT,
                target = "android.intent.action.DIAL",
                label = "Dial",
                haptic = true,
                intentData = "tel:5550199",
                intentPackage = "com.android.dialer",
                intentClass = ".DialtactsActivity",
                intentExtras = mapOf("source" to "alloy", "note" to "quick"),
                chain =
                    listOf(
                        TouchAction(
                            type = TouchActionType.TOGGLE_FLASHLIGHT,
                            target = "toggle",
                            haptic = true,
                        ),
                    ),
            )
        val plainTouch = TouchAction(type = TouchActionType.REFRESH)
        val doc =
            WidgetDocument(
                id = "touch_new_actions",
                name = "Touch Actions Test",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ShapeLayer(id = "btn_intent", touch = intentTouch),
                                WidgetLayer.ShapeLayer(id = "btn_plain", touch = plainTouch),
                            ),
                    ),
            )

        val json = WidgetCodec.encodeJson(doc)
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val btnIntent = decoded.root.findById("btn_intent")!!
        assertEquals(TouchActionType.LAUNCH_INTENT, btnIntent.touch.type)
        assertEquals("android.intent.action.DIAL", btnIntent.touch.target)
        assertEquals("Dial", btnIntent.touch.label)
        assertTrue(btnIntent.touch.haptic)
        assertEquals("tel:5550199", btnIntent.touch.intentData)
        assertEquals("com.android.dialer", btnIntent.touch.intentPackage)
        assertEquals(".DialtactsActivity", btnIntent.touch.intentClass)
        assertEquals(mapOf("source" to "alloy", "note" to "quick"), btnIntent.touch.intentExtras)
        assertEquals(1, btnIntent.touch.chain.size)
        assertEquals(TouchActionType.TOGGLE_FLASHLIGHT, btnIntent.touch.chain[0].type)
        assertTrue(btnIntent.touch.chain[0].haptic)

        val btnPlain = decoded.root.findById("btn_plain")!!
        assertEquals(false, btnPlain.touch.haptic)
        assertEquals("", btnPlain.touch.intentData)
        assertTrue(btnPlain.touch.intentExtras.isEmpty())

        // Wire aliases ("flashlight" and "intent") decode cleanly
        assertEquals(TouchActionType.TOGGLE_FLASHLIGHT, TouchActionType.parse("flashlight"))
        assertEquals(TouchActionType.LAUNCH_INTENT, TouchActionType.parse("intent"))

        // Formula exposure for flashlight state
        val offCtx = dev.vulcanlauncher.alloy.formula.FormulaContext(torchOn = false)
        val onCtx = dev.vulcanlauncher.alloy.formula.FormulaContext(torchOn = true)
        assertEquals("0", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(torch)\$", offCtx))
        assertEquals("0", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(flashlight)\$", offCtx))
        assertEquals("1", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(torch)\$", onCtx))
        assertEquals("1", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$si(flashlight)\$", onCtx))
        assertEquals("ON", dev.vulcanlauncher.alloy.formula.FormulaEngine.evalTemplate("\$if(si(torch), \"ON\", \"OFF\")\$", onCtx))
    }
}
