package dev.vulcanlauncher.alloy.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.model.BuiltinShaderDef
import dev.vulcanlauncher.alloy.model.FillMode
import dev.vulcanlauncher.alloy.model.SHADER_INTENSITY_DEFAULT
import dev.vulcanlauncher.alloy.model.SHADER_SCALE_DEFAULT
import dev.vulcanlauncher.alloy.model.SHADER_SPEED_DEFAULT
import dev.vulcanlauncher.alloy.model.ShaderRegistry
import dev.vulcanlauncher.alloy.model.ShaderRenderMode
import dev.vulcanlauncher.alloy.model.ShaderRuntimeInputs
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.buildShaderFallbackFill
import dev.vulcanlauncher.alloy.model.chooseShaderRenderMode
import dev.vulcanlauncher.alloy.model.clampShaderIntensity
import dev.vulcanlauncher.alloy.model.clampShaderScale
import dev.vulcanlauncher.alloy.model.clampShaderSpeed
import dev.vulcanlauncher.alloy.model.computeDayPhase
import dev.vulcanlauncher.alloy.model.resolveShaderColorSpecs
import dev.vulcanlauncher.alloy.model.summarizeAudioSpectrum
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders built-in live GPU [WidgetLayer.ShaderLayer] layers using Android 13+ AGSL (`RuntimeShader`),
 * with once-per-shader compilation caching and automatic static gradient fallback on API < 33,
 * software canvases (home-screen widget bitmaps), or shader compile errors.
 */
object ShaderLayers {
    private const val MAX_COMPILED_SHADERS = 16
    private const val MAX_FAILED_NAMES = 64

    // Bounded, thread-safe LRU caches: evict eldest on insert beyond capacity.
    private val compiledCache =
        object : LinkedHashMap<String, Any>(MAX_COMPILED_SHADERS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Any>?): Boolean =
                size > MAX_COMPILED_SHADERS
        }
    private val compiledCacheLock = Any()

    private val uniformUsageCache =
        object : LinkedHashMap<String, Set<String>>(MAX_COMPILED_SHADERS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Set<String>>?): Boolean =
                size > MAX_COMPILED_SHADERS
        }

    private val failedNames =
        object : LinkedHashMap<String, Boolean>(MAX_FAILED_NAMES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean =
                size > MAX_FAILED_NAMES
        }
    private val failedNamesLock = Any()

    private fun isFailed(name: String): Boolean = synchronized(failedNamesLock) { failedNames.containsKey(name) }

    private fun markFailed(name: String) {
        synchronized(failedNamesLock) { failedNames[name] = true }
        synchronized(compiledCacheLock) { compiledCache.remove(name) }
    }

    private fun getCompiled(name: String): Any? = synchronized(compiledCacheLock) { compiledCache[name] }

    private fun putCompiled(name: String, shader: Any) {
        synchronized(compiledCacheLock) { compiledCache[name] = shader }
    }

    fun drawShaderLayer(
        canvas: Canvas,
        layer: WidgetLayer.ShaderLayer,
        rect: RectF,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float,
    ) {
        val w = rect.width()
        val h = rect.height()
        if (!w.isFinite() || !h.isFinite() || w < 1f || h < 1f) return

        val def = ShaderRegistry.find(layer.shader) ?: return
        val mode = chooseShaderRenderMode(def.id, Build.VERSION.SDK_INT, canvas.isHardwareAccelerated)
        if (mode == ShaderRenderMode.SKIP) return

        val colorSpecs = resolveShaderColorSpecs(def.id, layer.colors)
        val resolvedColors =
            IntArray(4) { idx ->
                val fallback = parseHexOrBlack(def.defaultColors.getOrElse(idx) { "#0B1120" })
                FormulaEngine.evalColorInt(colorSpecs[idx], ctx, fallback)
            }
        val speed = clampShaderSpeed(FormulaEngine.evalNumber(layer.speed, ctx, SHADER_SPEED_DEFAULT))
        val intensity = clampShaderIntensity(FormulaEngine.evalNumber(layer.intensity, ctx, SHADER_INTENSITY_DEFAULT))
        val scale = clampShaderScale(FormulaEngine.evalNumber(layer.scale, ctx, SHADER_SCALE_DEFAULT))

        if (mode == ShaderRenderMode.GPU_RUNTIME_SHADER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val drewGpu =
                drawWithRuntimeShaderApi33(
                    canvas = canvas,
                    layer = layer,
                    def = def,
                    rect = rect,
                    ctx = ctx,
                    dp = dp,
                    alpha = alpha,
                    colors = resolvedColors,
                    speed = speed,
                    intensity = intensity,
                    scale = scale,
                )
            if (drewGpu) return
        }

        drawStaticFallback(
            canvas = canvas,
            layer = layer,
            def = def,
            rect = rect,
            dp = dp,
            alpha = alpha,
            colors = resolvedColors,
            intensity = intensity,
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun getOrCompileShader(shaderId: String): RuntimeShader? {
        if (isFailed(shaderId)) return null
        (getCompiled(shaderId) as? RuntimeShader)?.let { return it }
        val agsl = ShaderRegistry.buildAgslSource(shaderId) ?: return null
        return runCatching {
            RuntimeShader(agsl).also { putCompiled(shaderId, it) }
        }.getOrElse {
            markFailed(shaderId)
            null
        }
    }

    /**
     * Uniform names actually referenced by the shader body (beyond the shared header declaration).
     * SkSL eliminates unreferenced uniforms, and `setFloatUniform` throws for eliminated ones.
     */
    private fun usedUniformsFor(shaderId: String): Set<String> =
        synchronized(compiledCacheLock) {
            uniformUsageCache[shaderId]?.let { return it }
            val src = ShaderRegistry.buildAgslSource(shaderId)
            val used =
                if (src == null) {
                    emptySet()
                } else {
                    Regex("uniform\\s+\\w+\\s+(\\w+);")
                        .findAll(src)
                        .map { it.groupValues[1] }
                        .filter { name -> Regex("\\b${Regex.escape(name)}\\b").findAll(src).count() > 1 }
                        .toSet()
                }
            uniformUsageCache[shaderId] = used
            used
        }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun drawWithRuntimeShaderApi33(
        canvas: Canvas,
        layer: WidgetLayer.ShaderLayer,
        def: BuiltinShaderDef,
        rect: RectF,
        ctx: FormulaContext,
        dp: Float,
        alpha: Float,
        colors: IntArray,
        speed: Float,
        intensity: Float,
        scale: Float,
    ): Boolean {
        val shader = getOrCompileShader(def.id) ?: return false
        val used = usedUniformsFor(def.id)
        val inputs = resolveInputs(ctx)
        val w = rect.width().coerceAtLeast(1f)
        val h = rect.height().coerceAtLeast(1f)
        return runCatching {
            synchronized(shader) {
                setFloatUniformIfPresent(shader, used, "uResolution", w, h)
                setFloatUniformIfPresent(shader, used, "uTime", inputs.timeSec)
                setFloatUniformIfPresent(shader, used, "uSpeed", speed)
                setFloatUniformIfPresent(shader, used, "uIntensity", intensity)
                setFloatUniformIfPresent(shader, used, "uScale", scale)
                setFloatUniformIfPresent(shader, used, "uTilt", inputs.tiltX, inputs.tiltY)
                setFloatUniformIfPresent(shader, used, "uTouch", inputs.touchX, inputs.touchY)
                setFloatUniformIfPresent(shader, used, "uTouchAge", inputs.touchAgeSec)
                setFloatUniformIfPresent(shader, used, "uAudio", inputs.audioLevel)
                setFloatUniformIfPresent(shader, used, "uSpectrum", inputs.audioBass, inputs.audioLowMid, inputs.audioHighMid, inputs.audioTreble)
                setFloatUniformIfPresent(shader, used, "uDayPhase", inputs.dayPhase)
                setColorVec4IfPresent(shader, used, "uColor0", colors[0])
                setColorVec4IfPresent(shader, used, "uColor1", colors[1])
                setColorVec4IfPresent(shader, used, "uColor2", colors[2])
                setColorVec4IfPresent(shader, used, "uColor3", colors[3])

                val paint =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.shader = shader
                        this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
                        ImageFx.applyBlendMode(this, layer.blendMode)
                    }

                val localRect = RectF(0f, 0f, w, h)
                val rad = (layer.cornerRadiusDp * dp).coerceAtLeast(0f)
                val save = canvas.save()
                try {
                    canvas.translate(rect.left, rect.top)
                    if (rad > 0.5f) {
                        val clip = Path().apply { addRoundRect(localRect, rad, rad, Path.Direction.CW) }
                        canvas.clipPath(clip)
                    }
                    canvas.drawRect(localRect, paint)
                } finally {
                    canvas.restoreToCount(save)
                }
            }
            true
        }.getOrElse {
            markFailed(def.id)
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setFloatUniformIfPresent(shader: RuntimeShader, used: Set<String>, name: String, vararg v: Float) {
        if (name !in used) return
        try {
            when (v.size) {
                1 -> shader.setFloatUniform(name, v[0])
                2 -> shader.setFloatUniform(name, v[0], v[1])
                3 -> shader.setFloatUniform(name, v[0], v[1], v[2])
                4 -> shader.setFloatUniform(name, v[0], v[1], v[2], v[3])
            }
        } catch (_: IllegalArgumentException) {
            // SkSL may still eliminate a uniform on some Skia builds; skip just this uniform.
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setColorVec4IfPresent(shader: RuntimeShader, used: Set<String>, name: String, argb: Int) {
        setFloatUniformIfPresent(
            shader,
            used,
            name,
            Color.red(argb) / 255f,
            Color.green(argb) / 255f,
            Color.blue(argb) / 255f,
            Color.alpha(argb) / 255f,
        )
    }

    private fun resolveInputs(ctx: FormulaContext): ShaderRuntimeInputs {
        ctx.shaderInputs?.let { return it }
        val bands = summarizeAudioSpectrum(ctx.audioFft)
        return ShaderRuntimeInputs(
            timeSec = ((ctx.nowMs % 3_600_000L) / 1000.0).toFloat(),
            tiltX = ctx.gyroX.coerceIn(-1f, 1f),
            tiltY = ctx.gyroY.coerceIn(-1f, 1f),
            touchX = 0.5f,
            touchY = 0.5f,
            touchAgeSec = 999f,
            audioLevel = bands.level,
            audioBass = bands.bass,
            audioLowMid = bands.lowMid,
            audioHighMid = bands.highMid,
            audioTreble = bands.treble,
            dayPhase = computeDayPhase(ctx.nowMs),
        )
    }

    private fun drawStaticFallback(
        canvas: Canvas,
        layer: WidgetLayer.ShaderLayer,
        def: BuiltinShaderDef,
        rect: RectF,
        dp: Float,
        alpha: Float,
        colors: IntArray,
        intensity: Float,
    ) {
        val fill = buildShaderFallbackFill(def.id, emptyList())
        val effectiveAlpha =
            if (def.translucentOverlay) {
                (alpha * def.fallbackAlpha * intensity.coerceIn(0.25f, 1.5f)).coerceIn(0.04f, 0.75f)
            } else {
                alpha.coerceIn(0f, 1f)
            }
        val gradColors =
            if (def.translucentOverlay) {
                intArrayOf(
                    scaleAlpha(colors[1], effectiveAlpha),
                    scaleAlpha(colors[0], effectiveAlpha),
                    scaleAlpha(colors[2], effectiveAlpha),
                )
            } else {
                intArrayOf(
                    scaleAlpha(colors[0], effectiveAlpha),
                    scaleAlpha(colors[1], effectiveAlpha),
                    scaleAlpha(colors[2], effectiveAlpha),
                    scaleAlpha(colors[3], effectiveAlpha),
                )
            }
        val positions =
            if (def.translucentOverlay) floatArrayOf(0f, 0.5f, 1f)
            else floatArrayOf(0f, 0.38f, 0.72f, 1f)

        val gradShader: Shader =
            when (fill.mode) {
                FillMode.RADIAL_GRADIENT -> {
                    val r = max(rect.width(), rect.height()) * 0.65f
                    RadialGradient(rect.centerX(), rect.centerY(), r.coerceAtLeast(1f), gradColors, positions, Shader.TileMode.CLAMP)
                }
                else -> {
                    val l = fill.linearGradientLine(rect.left, rect.top, rect.width(), rect.height())
                    LinearGradient(l[0], l[1], l[2], l[3], gradColors, positions, Shader.TileMode.CLAMP)
                }
            }

        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = gradShader
                ImageFx.applyBlendMode(this, layer.blendMode)
            }
        val rad = (layer.cornerRadiusDp * dp).coerceAtLeast(0f)
        if (rad > 0.5f) {
            canvas.drawRoundRect(rect, rad, rad, paint)
        } else {
            canvas.drawRect(rect, paint)
        }
    }

    private fun scaleAlpha(argb: Int, mult: Float): Int {
        val baseA = (argb ushr 24) and 0xFF
        val outA = (baseA * mult).roundToInt().coerceIn(0, 255)
        return (outA shl 24) or (argb and 0x00FFFFFF)
    }

    private fun parseHexOrBlack(hex: String): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(Color.BLACK)
}
