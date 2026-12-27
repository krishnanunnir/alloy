package dev.vulcanlauncher.alloy.host

import android.content.Context
import dev.vulcanlauncher.alloy.formula.SceneSnapshot
import dev.vulcanlauncher.alloy.model.GlobalVar
import dev.vulcanlauncher.alloy.model.MAX_SCENE_VAR_KEY_CHARS
import dev.vulcanlauncher.alloy.model.MAX_SCENE_VARS
import dev.vulcanlauncher.alloy.model.MAX_SCENE_VAR_VALUE_CHARS
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.ConcurrentHashMap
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

/** A named cross-surface event emitted by a widget, flow, or the live wallpaper (`emit_event`). */
data class SceneNamedEvent(
    val name: String,
    val payload: String = "",
    val timestampMs: Long,
    val source: String = "widget",
)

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

    private val eventListeners = CopyOnWriteArraySet<(SceneNamedEvent) -> Unit>()
    private val varListeners = CopyOnWriteArraySet<(String, String) -> Unit>()
    private val sceneVars = ConcurrentHashMap<String, String>()
    private val nonPersistentKeys = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var persistenceReady = false

    @Volatile
    private var prefs: android.content.SharedPreferences? = null

    @Volatile
    private var lastEventName: String = ""

    @Volatile
    private var lastEventPayload: String = ""

    @Volatile
    private var lastEventMs: Long = 0L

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

    fun addEventListener(listener: (SceneNamedEvent) -> Unit) {
        eventListeners.add(listener)
    }

    fun removeEventListener(listener: (SceneNamedEvent) -> Unit) {
        eventListeners.remove(listener)
    }

    fun addVarListener(listener: (String, String) -> Unit) {
        varListeners.add(listener)
    }

    fun removeVarListener(listener: (String, String) -> Unit) {
        varListeners.remove(listener)
    }

    /** Sanitizes a scene-var key: trimmed, non-blank, at most [MAX_SCENE_VAR_KEY_CHARS] chars. */
    private fun sanitizeVarKey(raw: String): String? {
        val key = raw.trim().take(MAX_SCENE_VAR_KEY_CHARS)
        return if (key.isEmpty()) null else key
    }

    /**
     * Loads persisted scene vars from SharedPreferences once. Idempotent; safe to call with a
     * null Context (pure-JVM tests) — state stays in memory only. Never clobbers live values.
     */
    @Synchronized
    fun initPersistence(context: Context?) {
        if (persistenceReady) return
        persistenceReady = true
        if (context == null) return
        val p = runCatching { context.getSharedPreferences(PREFS_SCENE_VARS, Context.MODE_PRIVATE) }.getOrNull() ?: return
        prefs = p
        runCatching {
            for ((rawKey, rawVal) in p.all) {
                val key = sanitizeVarKey(rawKey) ?: continue
                val value = (rawVal as? String) ?: continue
                if (sceneVars.containsKey(key)) continue
                if (sceneVars.size >= MAX_SCENE_VARS) break
                sceneVars[key] = value.take(MAX_SCENE_VAR_VALUE_CHARS)
            }
        }
    }

    fun getVar(name: String, default: String = ""): String {
        val key = sanitizeVarKey(name) ?: return default
        return sceneVars[key] ?: default
    }

    /** Sets a shared scene var; returns true if the value changed. Notifies [varListeners]. */
    fun setVar(name: String, value: String, context: Context? = null): Boolean {
        if (context != null) initPersistence(context)
        val key = sanitizeVarKey(name) ?: return false
        val cleanValue = value.take(MAX_SCENE_VAR_VALUE_CHARS)
        synchronized(sceneVars) {
            val prev = sceneVars[key]
            if (prev == cleanValue) return false
            if (prev == null && sceneVars.size >= MAX_SCENE_VARS) return false
            sceneVars[key] = cleanValue
        }
        val p = prefs
        if (p != null && key.lowercase() !in nonPersistentKeys) runCatching { p.edit().putString(key, cleanValue).apply() }
        for (listener in varListeners) {
            runCatching { listener(key, cleanValue) }
        }
        return true
    }

    /**
     * Toggles a scene var, aligning with Web core.js: if the current value is "1"/"0" the toggle
     * flips between "0"/"1"; otherwise it flips between "true"/"false" (treating "true"/"1"/"on"/"yes"
     * as truthy, so the default toggle flips ""/"false" -> "true" -> "false").
     */
    fun toggleVar(name: String, context: Context? = null): String {
        val current = getVar(name)
        val next =
            if (current == "1" || current == "0") {
                if (current == "1") "0" else "1"
            } else {
                val truthy =
                    current.equals("true", ignoreCase = true) ||
                        current == "1" ||
                        current.equals("on", ignoreCase = true) ||
                        current.equals("yes", ignoreCase = true)
                if (truthy) "false" else "true"
            }
        setVar(name, next, context)
        return next
    }

    /** Advances a scene var to the next option (wrapping); returns the new value. */
    fun cycleVar(name: String, options: List<String>, context: Context? = null): String {
        if (options.isEmpty()) return getVar(name)
        val current = getVar(name)
        val idx = options.indexOfFirst { it.equals(current, ignoreCase = true) }
        val next = options[(idx + 1) % options.size]
        setVar(name, next, context)
        return next
    }

    /** Applies a math expression (see [applyMathExpression]) to a scene var; returns the new value. */
    fun mathVar(name: String, expr: String, context: Context? = null): String {
        val next = applyMathExpression(getVar(name), expr)
        setVar(name, next, context)
        return next
    }

    /**
     * Seeds scene-scoped document globals that have no live value yet, without clobbering persisted ones.
     * Also tracks which keys are non-persistent (scope == "scene" && !persist) so [setVar] skips
     * writing them to SharedPreferences.
     */
    fun seedSceneVarDefaults(globals: List<GlobalVar>, context: Context? = null) {
        if (context != null) initPersistence(context)
        for (g in globals) {
            if (!g.scope.equals("scene", ignoreCase = true)) continue
            val key = sanitizeVarKey(g.name) ?: continue
            val lower = key.lowercase()
            if (g.persist) {
                nonPersistentKeys.remove(lower)
            } else {
                nonPersistentKeys.add(lower)
            }
            if (g.value.isEmpty()) continue
            if (sceneVars.containsKey(key)) continue
            setVar(key, g.value, context)
        }
    }

    /** Publishes a named event, updates `lastEvent*`, and notifies [eventListeners]. */
    fun publishEvent(
        name: String,
        payload: String = "",
        source: String = "widget",
        nowMs: Long = clockMs(),
    ): SceneNamedEvent {
        val ev =
            SceneNamedEvent(
                name = name.trim().take(64),
                payload = payload.take(MAX_SCENE_VAR_VALUE_CHARS),
                timestampMs = nowMs,
                source = source,
            )
        lastEventName = ev.name
        lastEventPayload = ev.payload
        lastEventMs = nowMs
        for (listener in eventListeners) {
            runCatching { listener(ev) }
        }
        return ev
    }

    /**
     * Shared math semantics for `MATH_GLOBAL` and `MATH_SCENE_VAR`. [expr] is one of:
     * `+N`, `-N`, `*N`, `/N`, `%N`, or `op:val[:min[:max]]` with op in
     * add, sub, mul, div, mod, set (or the symbolic forms) and optional min/max clamps.
     * Unparseable input leaves [current] unchanged; integers format without a trailing ".0".
     */
    fun applyMathExpression(current: String, expr: String): String {
        val e = expr.trim()
        if (e.isEmpty()) return current
        val cur = current.trim().toDoubleOrNull() ?: 0.0

        fun parseOperand(raw: String): Double? = raw.trim().toDoubleOrNull()?.takeIf { it.isFinite() }

        val result: Double =
            when {
                e.startsWith("+") -> cur + (parseOperand(e.substring(1)) ?: return current)
                e.startsWith("-") -> cur - (parseOperand(e.substring(1)) ?: return current)
                e.startsWith("*") -> cur * (parseOperand(e.substring(1)) ?: return current)
                e.startsWith("/") -> {
                    val d = parseOperand(e.substring(1)) ?: return current
                    if (d == 0.0) return current
                    cur / d
                }
                e.startsWith("%") -> {
                    val d = parseOperand(e.substring(1)) ?: return current
                    if (d == 0.0) return current
                    cur % d
                }
                e.contains(":") -> {
                    val parts = e.split(":")
                    val op = parts[0].trim().lowercase()
                    val operandValue = parseOperand(parts.getOrNull(1) ?: "") ?: return current
                    val min = parts.getOrNull(2)?.let(::parseOperand)
                    val max = parts.getOrNull(3)?.let(::parseOperand)
                    var r =
                        when (op) {
                            "add", "+" -> cur + operandValue
                            "sub", "-" -> cur - operandValue
                            "mul", "*" -> cur * operandValue
                            "div", "/" -> if (operandValue == 0.0) return current else cur / operandValue
                            "mod", "%" -> if (operandValue == 0.0) return current else cur % operandValue
                            "set", "=" -> operandValue
                            else -> return current
                        }
                    if (min != null) r = maxOf(r, min)
                    if (max != null) r = minOf(r, max)
                    r
                }
                else -> return current
            }
        return formatMathNumber(result)
    }

    private fun formatMathNumber(v: Double): String {
        if (!v.isFinite()) return "0"
        if (v == Math.floor(v) && Math.abs(v) < 1e15) return v.toLong().toString()
        return BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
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
            lastEvent = lastEventName,
            lastEventPayload = lastEventPayload,
            lastEventMs = lastEventMs,
            vars = HashMap(sceneVars),
        )
    }

    /** Resets all in-memory state (for unit tests). */
    internal fun resetForTest() {
        tapListeners.clear()
        eventListeners.clear()
        varListeners.clear()
        sceneVars.clear()
        nonPersistentKeys.clear()
        activeWallpaperEngines.set(0)
        clockMs = System::currentTimeMillis
        lastTapEvent = null
        audioLevel = 0f
        wallPrimaryHex = ""
        wallSecondaryHex = ""
        wallTertiaryHex = ""
        sharedAccentHex = ""
        lastEventName = ""
        lastEventPayload = ""
        lastEventMs = 0L
        persistenceReady = false
        prefs = null
    }

    private const val PREFS_SCENE_VARS = "alloy_scene_vars"
}
