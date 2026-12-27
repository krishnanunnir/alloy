package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.data.BuiltinPresets
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShaderLayerTest {

    @Test
    fun codecRoundTripPreservesFormulasNumericParamsAndCommaColors() {
        val rawJson =
            """
            {
              "format": "vwgt",
              "v": 2,
              "id": "shader_rt",
              "name": "Shader Round Trip",
              "kind": "wallpaper",
              "w": 360,
              "h": 780,
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  {
                    "id": "s_metal",
                    "type": "shader",
                    "name": "Chrome",
                    "shader": "Liquid_Metal",
                    "colors": "#0B1120, ${'$'}if(bi(level)<20, \"#EF4444\", \"#38BDF8\")${'$'}, #E2E8F0",
                    "speed": 1.5,
                    "intensity": "${'$'}if(mi(state)='PLAYING', 1.4, 0.8)${'$'}",
                    "scale": 2.25,
                    "radius": 24,
                    "blend": "screen",
                    "t": { "anchor": "tl", "x": "0", "y": "0", "w": "match", "h": "match" }
                  }
                ]
              }
            }
            """.trimIndent()

        val decoded = WidgetCodec.decodeAny(rawJson)
        assertTrue("Expected Ok, got $decoded", decoded is CodecResult.Ok)
        val doc = (decoded as CodecResult.Ok).value
        val layer = doc.root.findById("s_metal") as? WidgetLayer.ShaderLayer
        assertNotNull(layer)
        assertEquals("liquid-metal", layer!!.shader)
        assertEquals(3, layer.colors.size)
        assertEquals("#0B1120", layer.colors[0])
        assertEquals("\$if(bi(level)<20, \"#EF4444\", \"#38BDF8\")\$", layer.colors[1])
        assertEquals("#E2E8F0", layer.colors[2])
        assertEquals("1.5", layer.speed)
        assertEquals("\$if(mi(state)='PLAYING', 1.4, 0.8)\$", layer.intensity)
        assertEquals("2.25", layer.scale)
        assertEquals(24f, layer.cornerRadiusDp, 0.01f)
        assertEquals(BlendModeKind.SCREEN, layer.blendMode)

        val reEncoded = WidgetCodec.encodeJson(doc)
        val reDecoded = (WidgetCodec.decodeAny(reEncoded) as CodecResult.Ok).value
        val layer2 = reDecoded.root.findById("s_metal") as WidgetLayer.ShaderLayer
        assertEquals(layer.shader, layer2.shader)
        assertEquals(layer.colors, layer2.colors)
        assertEquals(layer.speed, layer2.speed)
        assertEquals(layer.intensity, layer2.intensity)
        assertEquals(layer.scale, layer2.scale)
        assertEquals(layer.cornerRadiusDp, layer2.cornerRadiusDp, 0.01f)
        assertEquals(layer.blendMode, layer2.blendMode)

        // Verify formula parameters evaluate cleanly against FormulaContext
        val lowBatCtx = FormulaContext(batteryPct = 12, mediaPlaying = true)
        assertEquals("#EF4444", FormulaEngine.evalTemplate(layer2.colors[1], lowBatCtx))
        assertEquals(1.4f, FormulaEngine.evalNumber(layer2.intensity, lowBatCtx, 1f), 0.01f)
    }

    @Test
    fun codecCapsShaderLayersAtTwo() {
        val rawJson =
            """
            {
              "format": "vwgt",
              "v": 2,
              "id": "shader_cap",
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  { "id": "s1", "type": "shader", "shader": "aurora" },
                  { "id": "s2", "type": "shader", "shader": "glass" },
                  { "id": "s3", "type": "shader", "shader": "grain" }
                ]
              }
            }
            """.trimIndent()
        val doc = (WidgetCodec.decodeAny(rawJson) as CodecResult.Ok).value
        assertEquals(VWGT_MAX_SHADER_LAYERS, doc.root.children.size)
        assertEquals("s1", doc.root.children[0].id)
        assertEquals("s2", doc.root.children[1].id)
    }

    @Test
    fun unknownShaderIsSkippedWithAnalyzerWarningAndDoesNotStartShaderLoop() {
        val rawJson =
            """
            {
              "format": "vwgt",
              "v": 2,
              "id": "shader_unknown",
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  { "id": "bad", "type": "shader", "shader": "plasma-void" }
                ]
              }
            }
            """.trimIndent()
        val doc = (WidgetCodec.decodeAny(rawJson) as CodecResult.Ok).value
        val deps = FormulaAnalyzer.analyze(doc)
        assertFalse("Unknown shader must not enable continuous shader loop", deps.hasShaders)
        assertFalse(hasKnownShaderLayer(doc.root))
        assertTrue("Expected warning for unknown shader, got: ${deps.warnings}", deps.warnings.any { it.contains("plasma-void") })
        assertEquals(ShaderRenderMode.SKIP, chooseShaderRenderMode("plasma-void", apiLevel = 35, isHardwareAccelerated = true))
        assertNull(ShaderRegistry.buildAgslSource("plasma-void"))
    }

    @Test
    fun parameterClampingAndFallbackModeSelection() {
        assertEquals(0f, clampShaderSpeed(-5f), 0.001f)
        assertEquals(4f, clampShaderSpeed(99f), 0.001f)
        assertEquals(1f, clampShaderSpeed(Float.NaN), 0.001f)

        assertEquals(0f, clampShaderIntensity(-1f), 0.001f)
        assertEquals(2f, clampShaderIntensity(10f), 0.001f)
        assertEquals(1f, clampShaderIntensity(Float.POSITIVE_INFINITY), 0.001f)

        assertEquals(0.25f, clampShaderScale(0.01f), 0.001f)
        assertEquals(4f, clampShaderScale(50f), 0.001f)
        assertEquals(1f, clampShaderScale(Float.NaN), 0.001f)

        // Fallback decision matrix
        assertEquals(ShaderRenderMode.GPU_RUNTIME_SHADER, chooseShaderRenderMode("aurora", apiLevel = 33, isHardwareAccelerated = true))
        assertEquals(ShaderRenderMode.GPU_RUNTIME_SHADER, chooseShaderRenderMode("glass", apiLevel = 36, isHardwareAccelerated = true))
        assertEquals(ShaderRenderMode.STATIC_FALLBACK, chooseShaderRenderMode("aurora", apiLevel = 32, isHardwareAccelerated = true))
        assertEquals(ShaderRenderMode.STATIC_FALLBACK, chooseShaderRenderMode("aurora", apiLevel = 35, isHardwareAccelerated = false))
        assertEquals(ShaderRenderMode.SKIP, chooseShaderRenderMode("not-real", apiLevel = 36, isHardwareAccelerated = true))
    }

    @Test
    fun splitShaderColorsHandlesFormulaCommasAndCapsAtFour() {
        val parsed = splitShaderColors("""#06101F, ${'$'}if(bi(level)<20, "#EF4444", "#10B981")${'$'}, {{ vars.a }}, #818CF8, #EXTRA""")
        assertEquals(4, parsed.size)
        assertEquals("#06101F", parsed[0])
        assertEquals("""${'$'}if(bi(level)<20, "#EF4444", "#10B981")${'$'}""", parsed[1])
        assertEquals("{{ vars.a }}", parsed[2])
        assertEquals("#818CF8", parsed[3])
    }

    @Test
    fun framePacingEnforces30FpsCap() {
        val t0 = 1_000_000_000L
        assertTrue(shouldDrawThrottledFrame(t0, 0L, SHADER_TARGET_FPS))
        // 16.6ms later (60Hz next vsync): skip
        assertFalse(shouldDrawThrottledFrame(t0 + 16_666_666L, t0, SHADER_TARGET_FPS))
        // 33.3ms later (2nd vsync at 60Hz): draw
        assertTrue(shouldDrawThrottledFrame(t0 + 33_333_333L, t0, SHADER_TARGET_FPS))
    }

    @Test
    fun shaderInputStateTracksTouchAudioPulseAndSpectrumBands() {
        val state = ShaderInputState(startUptimeMs = 10_000L)
        state.recordTouch(0.25f, 0.75f, uptimeMs = 11_000L)
        state.recordAudioPulse(0.9f, uptimeMs = 11_200L)
        val ctx = FormulaContext(gyroX = 0.4f, gyroY = -0.3f, audioFft = listOf(0.8f, 0.6f, 0.4f, 0.2f))
        val snap = state.snapshot(ctx, uptimeMs = 11_500L)
        assertEquals(1.5f, snap.timeSec, 0.01f)
        assertEquals(0.25f, snap.touchX, 0.001f)
        assertEquals(0.75f, snap.touchY, 0.001f)
        assertEquals(0.5f, snap.touchAgeSec, 0.01f)
        assertEquals(0.4f, snap.tiltX, 0.001f)
        assertEquals(-0.3f, snap.tiltY, 0.001f)
        assertTrue(snap.audioLevel > 0.35f)
        assertTrue(snap.audioBass >= 0.8f - 0.01f)
        assertTrue(snap.dayPhase in 0f..1f)
    }

    @Test
    fun allTwelveBuiltinShadersProduceValidAgslStructureAndFallbackGradients() {
        assertEquals(12, ShaderRegistry.ALL.size)
        val requiredUniforms =
            listOf(
                "uResolution", "uTime", "uSpeed", "uIntensity", "uScale",
                "uTilt", "uTouch", "uTouchAge", "uAudio", "uSpectrum",
                "uDayPhase", "uColor0", "uColor1", "uColor2", "uColor3",
            )
        for (def in ShaderRegistry.ALL) {
            val agsl = ShaderRegistry.buildAgslSource(def.id)
            assertNotNull("Missing AGSL for ${def.id}", agsl)
            val src = agsl!!
            assertTrue("${def.id} must declare half4 main(float2 fragCoord)", src.contains("half4 main(float2 fragCoord)"))
            assertFalse("${def.id} must not contain #version", src.contains("#version"))
            assertFalse("${def.id} must not contain gl_FragCoord", src.contains("gl_FragCoord"))
            for (u in requiredUniforms) {
                assertTrue("${def.id} missing uniform $u", src.contains(u))
            }
            val fallback = buildShaderFallbackFill(def.id, emptyList())
            assertTrue("${def.id} fallback needs >= 3 stops", fallback.stops.size >= 3)
        }
    }

    @Test
    fun builtinAuroraVeilWallpaperPresetUsesShaderLayersAndPassesAnalyzer() {
        val wp = BuiltinPresets.auroraVeilWallpaper()
        assertEquals(DocumentKind.WALLPAPER, wp.kind)
        val deps = FormulaAnalyzer.analyze(wp)
        assertTrue(deps.hasShaders)
        assertTrue(deps.warnings.isEmpty())
        assertTrue(hasKnownShaderLayer(wp.root))
        val encoded = WidgetCodec.encodeJson(wp)
        val decoded = WidgetCodec.decodeAny(encoded)
        assertTrue(decoded is CodecResult.Ok)
    }
}
