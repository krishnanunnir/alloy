package dev.vulcanlauncher.alloy.host

import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.SceneSnapshot
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.SCENE_RIPPLE_DEFAULT_DURATION_MS
import dev.vulcanlauncher.alloy.model.SceneConfig
import dev.vulcanlauncher.alloy.model.SceneRippleMath
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SceneBusTest {
    @Before
    fun setUp() {
        SceneBus.resetForTest()
    }

    @After
    fun tearDown() {
        SceneBus.resetForTest()
    }

    @Test
    fun tapPublishNotifiesListenersAndUpdatesSnapshot() {
        val received = ArrayList<SceneTapEvent>()
        val listener: (SceneTapEvent) -> Unit = { received += it }
        SceneBus.addTapListener(listener)

        val ev = SceneBus.publishTap(widgetId = 42, xNorm = 0.25f, yNorm = 0.75f, nowMs = 10_000L)
        assertEquals(1, received.size)
        assertEquals(ev, received[0])
        assertTrue(ev.hasPosition)

        val snap = SceneBus.snapshot()
        assertEquals(10_000L, snap.lastTapMs)
        assertEquals(42, snap.tapWidgetId)
        assertEquals(0.25f, snap.tapX, 0.0001f)
        assertEquals(0.75f, snap.tapY, 0.0001f)

        SceneBus.removeTapListener(listener)
        SceneBus.publishTap(widgetId = 43, nowMs = 11_000L)
        assertEquals(1, received.size)
        assertFalse(SceneBus.lastTapEvent!!.hasPosition)
    }

    @Test
    fun audioLevelAndWallpaperColorsDeduplicateAndClamp() {
        SceneBus.publishAudioLevel(1.5f)
        assertEquals(1f, SceneBus.audioLevel, 0.0001f)
        SceneBus.publishAudioLevel(Float.NaN)
        assertEquals(0f, SceneBus.audioLevel, 0.0001f)
        SceneBus.publishAudioLevel(0.42f)
        assertEquals(0.42f, SceneBus.audioLevel, 0.0001f)

        assertTrue(SceneBus.publishWallpaperColors("#112233", "#445566", "#778899"))
        assertFalse(SceneBus.publishWallpaperColors("#112233", "#445566", "#778899"))
        assertEquals("#112233", SceneBus.wallPrimaryHex)
        assertEquals("#445566", SceneBus.wallSecondaryHex)
        assertEquals("#778899", SceneBus.wallTertiaryHex)
        assertEquals("#112233", SceneBus.sharedAccentHex)

        assertTrue(SceneBus.publishWallpaperColors("#AABBCC", "#445566", "#778899", accentHex = "#FF00AA"))
        assertEquals("#FF00AA", SceneBus.sharedAccentHex)
    }

    @Test
    fun wallpaperEngineActiveRefCountNeverUnderflows() {
        assertFalse(SceneBus.isWallpaperActive)
        SceneBus.onWallpaperEngineDestroyed()
        assertFalse(SceneBus.isWallpaperActive)
        SceneBus.onWallpaperEngineCreated()
        SceneBus.onWallpaperEngineCreated()
        assertTrue(SceneBus.isWallpaperActive)
        SceneBus.onWallpaperEngineDestroyed()
        assertTrue(SceneBus.isWallpaperActive)
        SceneBus.onWallpaperEngineDestroyed()
        assertFalse(SceneBus.isWallpaperActive)
    }

    @Test
    fun rippleMathTimingEasingAndExpiry() {
        val t0 = 50_000L
        assertFalse(SceneRippleMath.isActive(0L, t0, 750))
        assertFalse(SceneRippleMath.isActive(t0, t0 - 1L, 750))
        assertTrue(SceneRippleMath.isActive(t0, t0, 750))
        assertTrue(SceneRippleMath.isActive(t0, t0 + 749L, 750))
        assertFalse(SceneRippleMath.isActive(t0, t0 + 750L, 750))

        val early = SceneRippleMath.evaluate(t0, 0.4f, 0.6f, t0 + 60L, 750)
        val mid = SceneRippleMath.evaluate(t0, 0.4f, 0.6f, t0 + 300L, 750)
        val late = SceneRippleMath.evaluate(t0, 0.4f, 0.6f, t0 + 700L, 750)
        val done = SceneRippleMath.evaluate(t0, 0.4f, 0.6f, t0 + 750L, 750)

        assertNotNull(early)
        assertNotNull(mid)
        assertNotNull(late)
        assertNull(done)

        assertTrue(early!!.positioned)
        assertTrue(early.radiusFraction < mid!!.radiusFraction)
        assertTrue(mid.radiusFraction < late!!.radiusFraction)
        assertTrue(early.alpha > late.alpha)

        val unpositioned = SceneRippleMath.evaluate(t0, Float.NaN, Float.NaN, t0 + 150L, 750)
        assertNotNull(unpositioned)
        assertFalse(unpositioned!!.positioned)

        assertEquals(250, SceneRippleMath.clampDurationMs(10))
        assertEquals(2000, SceneRippleMath.clampDurationMs(9999))
    }

    @Test
    fun sceneFormulasEvaluateFromLiveBusAndFallbacks() {
        val emptyCtx = FormulaContext(nowMs = 100_000L, accentHex = "#E8721C", surfaceVariantHex = "#EDEAE4", surfaceHex = "#F7F5F0")
        assertEquals("9999", FormulaEngine.evalTemplate("\$sc(tap_age)\$", emptyCtx))
        assertEquals("0", FormulaEngine.evalTemplate("\$sc(tapped)\$", emptyCtx))
        assertEquals("0", FormulaEngine.evalTemplate("\$sc(tap_has_pos)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$sc(tap_x)\$", emptyCtx))
        assertEquals("50", FormulaEngine.evalTemplate("\$sc(tap_x, 50)\$", emptyCtx))
        assertEquals("--", FormulaEngine.evalTemplate("\$sc(tap_widget)\$", emptyCtx))
        assertEquals("0", FormulaEngine.evalTemplate("\$sc(audio)\$", emptyCtx))
        assertEquals("#E8721C", FormulaEngine.evalTemplate("\$sc(wall_primary)\$", emptyCtx))
        assertEquals("#123456", FormulaEngine.evalTemplate("\$sc(wall_primary, \"#123456\")\$", emptyCtx))
        assertEquals("#EDEAE4", FormulaEngine.evalTemplate("\$sc(wall_secondary)\$", emptyCtx))
        assertEquals("#F7F5F0", FormulaEngine.evalTemplate("\$sc(wall_tertiary)\$", emptyCtx))
        assertEquals("0", FormulaEngine.evalTemplate("\$sc(wp_active)\$", emptyCtx))

        // Live values from SceneBus
        SceneBus.onWallpaperEngineCreated()
        SceneBus.publishWallpaperColors("#2563EB", "#4F46E5", "#0F172A")
        SceneBus.publishAudioLevel(0.73f)
        SceneBus.publishTap(widgetId = 9, xNorm = 0.2f, yNorm = 0.8f, nowMs = 99_500L)

        val liveCtx = FormulaContext(nowMs = 100_000L, scene = SceneBus.snapshot())
        assertEquals("0.5", FormulaEngine.evalTemplate("\$sc(tap_age)\$", liveCtx))
        assertEquals("1", FormulaEngine.evalTemplate("\$sc(tapped)\$", liveCtx))
        assertEquals("1", FormulaEngine.evalTemplate("\$sc(tap_has_pos)\$", liveCtx))
        assertEquals("20", FormulaEngine.evalTemplate("\$sc(tap_x)\$", liveCtx))
        assertEquals("80", FormulaEngine.evalTemplate("\$sc(tap_y)\$", liveCtx))
        assertEquals("9", FormulaEngine.evalTemplate("\$sc(tap_widget)\$", liveCtx))
        assertEquals("73", FormulaEngine.evalTemplate("\$sc(audio)\$", liveCtx))
        assertEquals("#2563EB", FormulaEngine.evalTemplate("\$sc(wall_primary)\$", liveCtx))
        assertEquals("#4F46E5", FormulaEngine.evalTemplate("\$sc(wall_secondary)\$", liveCtx))
        assertEquals("#0F172A", FormulaEngine.evalTemplate("\$sc(wall_tertiary)\$", liveCtx))
        assertEquals("#2563EB", FormulaEngine.evalTemplate("\$sc(accent)\$", liveCtx))
        assertEquals("1", FormulaEngine.evalTemplate("\$sc(wp_active)\$", liveCtx))
    }

    @Test
    fun formulaAnalyzerFlagsSceneAndAudioDependencies() {
        val plainDoc =
            WidgetDocument(
                root = WidgetLayer.OverlapGroup(children = listOf(WidgetLayer.TextLayer(text = "\$df(HH:mm)\$"))),
            )
        assertFalse(FormulaAnalyzer.analyze(plainDoc).needsScene)

        val colorWidget =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children = listOf(WidgetLayer.TextLayer(text = "Hi", color = "\$sc(wall_primary)\$")),
                    ),
            )
        val colorDeps = FormulaAnalyzer.analyze(colorWidget)
        assertTrue(colorDeps.needsScene)
        assertFalse(colorDeps.needsSceneTap)
        assertFalse(colorDeps.needsAudioFft)

        val tapWidget =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children = listOf(WidgetLayer.TextLayer(text = "\$sc(tap_age)\$")),
                    ),
            )
        val tapDeps = FormulaAnalyzer.analyze(tapWidget)
        assertTrue(tapDeps.needsScene)
        assertTrue(tapDeps.needsSceneTap)

        val audioWidget =
            WidgetDocument(
                root =
                    WidgetLayer.OverlapGroup(
                        children = listOf(WidgetLayer.TextLayer(text = "\$sc(audio)\$")),
                    ),
            )
        val audioDeps = FormulaAnalyzer.analyze(audioWidget)
        assertTrue(audioDeps.needsScene)
        assertTrue(audioDeps.needsAudioFft)

        val rippleWall =
            WidgetDocument(
                kind = DocumentKind.WALLPAPER,
                scene = SceneConfig(ripple = true, rippleColor = "\$bi(level)\$"),
            )
        val rippleDeps = FormulaAnalyzer.analyze(rippleWall)
        assertTrue(rippleDeps.needsScene)
        assertTrue(rippleDeps.needsBattery)
    }

    @Test
    fun widgetCodecRoundTripsOptInSceneConfig() {
        val defaultDoc = WidgetDocument(id = "plain_wp", kind = DocumentKind.WALLPAPER)
        val plainJson = WidgetCodec.encodeJson(defaultDoc)
        assertFalse("Default doc must omit scene key", plainJson.contains("\"scene\""))

        val rippleDoc =
            WidgetDocument(
                id = "ripple_wp",
                kind = DocumentKind.WALLPAPER,
                scene = SceneConfig(ripple = true, rippleColor = "\$gv(accent)\$", rippleDurationMs = 950),
            )
        val encoded = WidgetCodec.encodeJson(rippleDoc)
        assertTrue(encoded.contains("\"scene\""))

        val decoded = (WidgetCodec.decodeAny(encoded) as CodecResult.Ok).value
        assertTrue(decoded.scene.ripple)
        assertEquals("\$gv(accent)\$", decoded.scene.rippleColor)
        assertEquals(950, decoded.scene.rippleDurationMs)

        // Clamping out-of-range duration
        val rawClamped = encoded.replace("950", "99999")
        val clamped = (WidgetCodec.decodeAny(rawClamped) as CodecResult.Ok).value
        assertEquals(2000, clamped.scene.rippleDurationMs)
        assertEquals(SCENE_RIPPLE_DEFAULT_DURATION_MS, defaultDoc.scene.rippleDurationMs)
    }
}
