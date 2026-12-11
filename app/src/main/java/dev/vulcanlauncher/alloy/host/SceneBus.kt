package dev.vulcanlauncher.alloy.host

import dev.vulcanlauncher.alloy.formula.SceneSnapshot
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/** Event published whenever an Alloy widget (or surface) is tapped in this process. */
data class SceneTapEvent(
    val widgetId: Int,
    val timestampMs: Long,
    val xNorm: Float = Float.NaN,
    val yNorm: Float = Float.NaN,
    val source: String = "widget",
) {
    val hasPosition: Boolean
        get() = xNorm.isFinite() && yNorm.isFinite()
}

/**
 * Tiny in-process shared scene holder connecting Alloy's home-screen widgets, live wallpaper,
 * StandBy dream, and shader layers — zero IPC, zero persistence, zero extra threads.
 *
 * When the process is killed by Android, state resets cleanly to defaults and repopulates as soon
 * as the wallpaper engine or next widget interaction runs.
 */
object SceneBus {
    private val tapListeners = CopyOnWriteArraySet<(SceneTapEvent) -> Unit>()
    private val activeWallpaperEngines = AtomicInteger(0)

    @Volatile
    internal var clockMs: () -> Long = System::currentTimeMillis

    @Volatile
    var lastTapEvent: SceneTapEvent? = null
        private set

    @Volatile
    var audioLevel: Float = 0f
        private set

    @Volatile
    var wallPrimaryHex: String = ""
        private set

    @Volatile
    var wallSecondaryHex: String = ""
        private set

    @Volatile
    var wallTertiaryHex: String = ""
        private set

    @Volatile
    var sharedAccentHex: String = ""
        private set

    val isWallpaperActive: Boolean
        get() = activeWallpaperEngines.get() > 0

    fun onWallpaperEngineCreated() {
        activeWallpaperEngines.incrementAndGet()
    }

    fun onWallpaperEngineDestroyed() {
        activeWallpaperEngines.updateAndGet { cur -> if (cur > 0) cur - 1 else 0 }
    }

    fun addTapListener(listener: (SceneTapEvent) -> Unit) {
        tapListeners.add(listener)
    }

    fun removeTapListener(listener: (SceneTapEvent) -> Unit) {
        tapListeners.remove(listener)
    }

    /** Publishes a tap event and notifies subscribed surfaces (such as the live wallpaper). */
    fun publishTap(
        widgetId: Int,
        xNorm: Float = Float.NaN,
        yNorm: Float = Float.NaN,
        source: String = "widget",
        nowMs: Long = clockMs(),
    ): SceneTapEvent {
        val cleanX = if (xNorm.isFinite()) xNorm.coerceIn(0f, 1f) else Float.NaN
        val cleanY = if (yNorm.isFinite()) yNorm.coerceIn(0f, 1f) else Float.NaN
        val ev = SceneTapEvent(widgetId = widgetId, timestampMs = nowMs, xNorm = cleanX, yNorm = cleanY, source = source)
        lastTapEvent = ev
        for (listener in tapListeners) {
            runCatching { listener(ev) }
        }
        return ev
    }

    /** Publishes the current normalized live audio level (`0f..1f`) from [AudioVisualizerSampler]. */
    fun publishAudioLevel(level: Float) {
        audioLevel = if (level.isFinite()) level.coerceIn(0f, 1f) else 0f
    }

    /**
     * Publishes the Alloy wallpaper's computed colors (and shared accent) as `#RRGGBB` strings.
     * Returns `true` if any stored color changed so callers can refresh scene-aware widgets only on change.
     */
    fun publishWallpaperColors(
        primaryHex: String,
        secondaryHex: String = "",
        tertiaryHex: String = "",
        accentHex: String = "",
    ): Boolean {
        val p = primaryHex.trim()
        val s = secondaryHex.trim()
        val t = tertiaryHex.trim()
        val a = accentHex.trim().ifEmpty { p }
        val changed =
            p != wallPrimaryHex ||
                s != wallSecondaryHex ||
                t != wallTertiaryHex ||
                a != sharedAccentHex
        if (changed) {
            wallPrimaryHex = p
            wallSecondaryHex = s
            wallTertiaryHex = t
            sharedAccentHex = a
        }
        return changed
    }

    fun snapshot(): SceneSnapshot {
        val tap = lastTapEvent
        return SceneSnapshot(
            lastTapMs = tap?.timestampMs ?: 0L,
            tapWidgetId = tap?.widgetId ?: -1,
            tapX = tap?.xNorm ?: Float.NaN,
            tapY = tap?.yNorm ?: Float.NaN,
            audioLevel = audioLevel,
            wallPrimaryHex = wallPrimaryHex,
            wallSecondaryHex = wallSecondaryHex,
            wallTertiaryHex = wallTertiaryHex,
            accentHex = sharedAccentHex,
            wallpaperActive = isWallpaperActive,
        )
    }

    /** Resets all in-memory state (for unit tests). */
    internal fun resetForTest() {
        tapListeners.clear()
        activeWallpaperEngines.set(0)
        clockMs = System::currentTimeMillis
        lastTapEvent = null
        audioLevel = 0f
        wallPrimaryHex = ""
        wallSecondaryHex = ""
        wallTertiaryHex = ""
        sharedAccentHex = ""
    }
}
