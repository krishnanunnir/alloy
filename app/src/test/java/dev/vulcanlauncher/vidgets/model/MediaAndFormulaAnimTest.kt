package dev.vulcanlauncher.vidgets.model

import dev.vulcanlauncher.vidgets.data.MediaSnapshot
import dev.vulcanlauncher.vidgets.formula.FormulaContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAndFormulaAnimTest {
    @Test
    fun mediaSnapshotInterpolatesLivePositionWhilePlaying() {
        val snap =
            MediaSnapshot(
                title = "Sailor Song",
                artist = "Gigi Perez",
                playing = true,
                positionMs = 10_000L,
                durationMs = 200_000L,
                playbackSpeed = 1f,
                lastPositionUpdateElapsedMs = 1_000L,
            )
        assertEquals(15_000L, snap.currentPositionMs(6_000L))
        // Clamped to durationMs
        assertEquals(200_000L, snap.currentPositionMs(500_000L))
        // Paused snapshot holds position steady
        val paused = snap.copy(playing = false)
        assertEquals(10_000L, paused.currentPositionMs(60_000L))
    }

    @Test
    fun formulaAnimationsCollectAndInterpolateSmoothly() {
        val expr = "\$mi(state)='PLAYING'\$"
        val playIcon =
            WidgetLayer.ShapeLayer(
                id = "play_icon",
                name = "Play Icon",
                transform =
                    LayerTransform(
                        animations =
                            listOf(
                                AnimationSpec(
                                    trigger = AnimTrigger.FORMULA,
                                    action = AnimAction.FADE_OUT,
                                    amount = 100f,
                                    durationMs = 240,
                                    ease = AnimEase.STRAIGHT,
                                    globalName = expr,
                                ),
                                AnimationSpec(
                                    trigger = AnimTrigger.FORMULA,
                                    action = AnimAction.SCALE_OUT,
                                    amount = 40f,
                                    durationMs = 240,
                                    ease = AnimEase.STRAIGHT,
                                    globalName = expr,
                                ),
                            ),
                    ),
            )
        val root = WidgetLayer.OverlapGroup(id = "root", name = "Root", children = listOf(playIcon))
        val collected = AnimationEvaluator.collectAnimatedFormulas(root)
        assertEquals(240, collected[expr])

        // Instant fallback when formulaAnimProgress map is empty
        val playingCtx = FormulaContext(mediaTitle = "Track", mediaPlaying = true)
        val playingDelta = AnimationEvaluator.evaluate(playIcon.transform.animations, playingCtx)
        assertEquals(0f, playingDelta.alphaMult, 0.001f)
        assertEquals(0.6f, playingDelta.scaleX, 0.001f)

        // Smooth midpoint interpolation when wallpaper supplies formulaAnimProgress
        val midCtx = playingCtx.copy(formulaAnimProgress = mapOf(expr to 0.5f))
        val midDelta = AnimationEvaluator.evaluate(playIcon.transform.animations, midCtx)
        assertEquals(0.5f, midDelta.alphaMult, 0.001f)
        assertEquals(0.8f, midDelta.scaleX, 0.001f)
        assertTrue(AnimationEvaluator.evalFormulaTarget(expr, playingCtx) > 0.99f)
        assertTrue(AnimationEvaluator.evalFormulaTarget(expr, playingCtx.copy(mediaPlaying = false)) < 0.01f)
    }
}
