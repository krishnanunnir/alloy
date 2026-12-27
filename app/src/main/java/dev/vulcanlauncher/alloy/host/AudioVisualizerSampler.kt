package dev.vulcanlauncher.alloy.host

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import dev.vulcanlauncher.alloy.model.AnimationEvaluator
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

/**
 * Real-time Android audio FFT sampler backed by `android.media.audiofx.Visualizer(0)` (global output mix).
 *
 * Privacy & reliability guarantees:
 * - Only attaches when the live wallpaper is visible AND explicitly declares a `VisualizerLayer` or `mi(fft|peak)`.
 * - Releases hardware capture immediately on `stop()` / `onVisibilityChanged(false)` / `onDestroy()`.
 * - Requires `RECORD_AUDIO` only for real hardware FFT; if permission isn't granted (or hardware Visualizer is
 *   unavailable, e.g. emulators), gracefully falls back to [AnimationEvaluator.synthesizeAudioSpectrum] while
 *   music is playing so bars still animate cleanly.
 */
class AudioVisualizerSampler(private val context: Context) {
    private var visualizer: Visualizer? = null
    @Volatile private var rawBins: FloatArray = FloatArray(32)
    @Volatile private var smoothedBins: FloatArray = FloatArray(32)
    @Volatile private var hardwareActive: Boolean = false
    @Volatile private var lastHardwareSignalMs: Long = 0L

    val hasLiveSignal: Boolean
        get() = hardwareActive && (System.currentTimeMillis() - lastHardwareSignalMs < 1200L)

    /** True while bars are still decaying smoothly toward the resting floor after playback pauses. */
    val isSettling: Boolean
        get() = smoothedBins.any { it > 0.095f }

    fun start() {
        if (visualizer != null) return
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        var local: Visualizer? = null
        runCatching {
            val v = Visualizer(0)
            local = v
            val range = Visualizer.getCaptureSizeRange()
            val captureSize = range.getOrElse(1) { 1024 }.coerceIn(256, 1024)
            v.captureSize = captureSize
            v.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(vis: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit

                    override fun onFftDataCapture(vis: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                        if (fft == null || fft.size < 8) return
                        processFft(fft)
                    }
                },
                (Visualizer.getMaxCaptureRate() / 2).coerceIn(10_000, 25_000),
                false,
                true,
            )
            v.enabled = true
            visualizer = v
            hardwareActive = true
        }.onFailure {
            // Release the locally-created Visualizer if setup threw before assignment.
            runCatching { local?.enabled = false }
            runCatching { local?.release() }
            stop()
        }
    }

    fun stop() {
        hardwareActive = false
        SceneBus.publishAudioLevel(0f)
        val v = visualizer ?: return
        visualizer = null
        runCatching { v.enabled = false }
        runCatching { v.release() }
    }

    private fun processFft(fft: ByteArray) {
        val nFreq = fft.size / 2
        if (nFreq <= 4) return
        val out = FloatArray(32)
        var maxEnergy = 0f
        for (bin in 0 until 32) {
            // Logarithmic frequency grouping from bass (index 1) up to ~12kHz
            val t0 = bin / 32.0
            val t1 = (bin + 1) / 32.0
            val lo = (1 + ((nFreq - 2) * t0.pow(1.75)).toInt()).coerceIn(1, nFreq - 1)
            val hi = (1 + ((nFreq - 2) * t1.pow(1.75)).toInt()).coerceIn(lo, nFreq - 1)
            var sum = 0f
            var count = 0
            for (k in lo..hi) {
                val re = fft[k * 2].toFloat()
                val im = fft[k * 2 + 1].toFloat()
                val mag = hypot(re, im)
                sum += mag
                count++
            }
            val avg = if (count > 0) sum / count else 0f
            // Log-compress amplitude into 0..1
            val norm = (ln(1f + avg * 0.45f) / 4.2f).coerceIn(0f, 1f)
            out[bin] = norm
            if (norm > maxEnergy) maxEnergy = norm
        }
        rawBins = out
        if (maxEnergy > 0.04f) {
            lastHardwareSignalMs = System.currentTimeMillis()
        }
    }

    /** Returns [count] smoothed spectrum bins in 0f..1f for rendering on the current frame. */
    fun sampleBins(count: Int, nowMs: Long, mediaPlaying: Boolean): List<Float> {
        val n = count.coerceIn(4, 48)
        val sm = smoothedBins
        val targetBins: FloatArray =
            if (mediaPlaying && hasLiveSignal) {
                rawBins
            } else if (mediaPlaying) {
                val synth = AnimationEvaluator.synthesizeAudioSpectrum(sm.size, nowMs, true)
                FloatArray(sm.size) { i -> synth[i] }
            } else {
                FloatArray(sm.size) { 0.08f }
            }
        var peak = 0.08f
        for (i in sm.indices) {
            val target = targetBins[i]
            // Fast attack, smooth decay (classic equalizer feel on both play & pause transitions)
            val factor = if (target > sm[i]) 0.55f else 0.16f
            val next = (sm[i] + (target - sm[i]) * factor).coerceIn(0.08f, 1f)
            val settled = if (!mediaPlaying && next < 0.086f) 0.08f else next
            sm[i] = settled
            if (settled > peak) peak = settled
        }
        SceneBus.publishAudioLevel(((peak - 0.08f) / 0.92f).coerceIn(0f, 1f))
        return List(n) { idx ->
            val srcIdx = ((idx.toFloat() / (n - 1).coerceAtLeast(1)) * (sm.size - 1)).toInt().coerceIn(0, sm.lastIndex)
            sm[srcIdx]
        }
    }
}
