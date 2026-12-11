package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.exp

/** Maximum live GPU shader layers allowed per document (compile-time & Android runtime cap). */
const val VWGT_MAX_SHADER_LAYERS = 2

/** Maximum color parameters accepted by a shader layer (`uColor0`..`uColor3`). */
const val VWGT_MAX_SHADER_COLORS = 4

/** Minimum Android API level required for `android.graphics.RuntimeShader` (AGSL). */
const val MIN_RUNTIME_SHADER_API = 33

/** Default frame rate cap for continuous shader rendering on Live Wallpaper & StandBy. */
const val SHADER_TARGET_FPS = 30

/** Frame interval in nanoseconds corresponding to [SHADER_TARGET_FPS]. */
const val SHADER_FRAME_INTERVAL_NS = 1_000_000_000L / SHADER_TARGET_FPS

/** Tolerance (2 ms) so 60 Hz vsync consistently hits 30 fps rather than dropping to 20 fps. */
private const val FRAME_PACE_TOLERANCE_NS = 2_000_000L

const val SHADER_SPEED_MIN = 0f
const val SHADER_SPEED_MAX = 4f
const val SHADER_SPEED_DEFAULT = 1f

const val SHADER_INTENSITY_MIN = 0f
const val SHADER_INTENSITY_MAX = 2f
const val SHADER_INTENSITY_DEFAULT = 1f

const val SHADER_SCALE_MIN = 0.25f
const val SHADER_SCALE_MAX = 4f
const val SHADER_SCALE_DEFAULT = 1f

/**
 * How a [WidgetLayer.ShaderLayer] should be drawn for the current host canvas & Android API level.
 */
enum class ShaderRenderMode {
    /** Unknown/unregistered shader name — skip cleanly without crashing. */
    SKIP,
    /** API 33+ with hardware-accelerated canvas — draw live AGSL `RuntimeShader`. */
    GPU_RUNTIME_SHADER,
    /** Below API 33 or software bitmap canvas (e.g. home-screen widgets) — static gradient approximation. */
    STATIC_FALLBACK,
}

/** Built-in shader descriptor in Alloy's fixed, audited shader registry (no user-supplied AGSL). */
data class BuiltinShaderDef(
    val id: String,
    val label: String,
    val defaultColors: List<String>,
    val translucentOverlay: Boolean = false,
    val fallbackFillMode: FillMode = FillMode.LINEAR_GRADIENT,
    val fallbackAngleDeg: Float = 135f,
    val fallbackAlpha: Float = 1f,
)

/**
 * Live per-frame interactive inputs fed into GPU shader uniforms (`RuntimeShader`).
 *
 * Exposed as a single self-contained holder so `VulcanWallpaperService`, `VulcanDreamService`,
 * and any external scene/event bus (such as widget-tap or music-pulse events) can feed touch
 * and audio inputs into shaders cleanly without coupling to shader internals.
 */
data class ShaderRuntimeInputs(
    val timeSec: Float = 0f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val touchX: Float = 0.5f,
    val touchY: Float = 0.5f,
    val touchAgeSec: Float = 999f,
    val audioLevel: Float = 0f,
    val audioBass: Float = 0f,
    val audioLowMid: Float = 0f,
    val audioHighMid: Float = 0f,
    val audioTreble: Float = 0f,
    val dayPhase: Float = 0.5f,
)

/**
 * Thread-safe mutable input holder owned by a live host (`VulcanWallpaperService` or `VulcanDreamService`).
 * External callers (touch handlers or a shared scene event bus) can call [recordTouch] or [recordAudioPulse]
 * and the renderer reads an immutable [ShaderRuntimeInputs] snapshot on the next frame.
 */
class ShaderInputState(
    private val startUptimeMs: Long = 0L,
) {
    @Volatile private var baseUptimeMs: Long = startUptimeMs
    @Volatile private var touchX: Float = 0.5f
    @Volatile private var touchY: Float = 0.5f
    @Volatile private var lastTouchUptimeMs: Long = -1_000_000L
    @Volatile private var pulseLevel: Float = 0f
    @Volatile private var lastPulseUptimeMs: Long = -1_000_000L

    fun recordTouch(normX: Float, normY: Float, uptimeMs: Long) {
        touchX = normX.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        touchY = normY.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        lastTouchUptimeMs = uptimeMs
    }

    fun recordAudioPulse(level: Float, uptimeMs: Long) {
        pulseLevel = level.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        lastPulseUptimeMs = uptimeMs
    }

    fun snapshot(ctx: FormulaContext, uptimeMs: Long): ShaderRuntimeInputs {
        if (baseUptimeMs == 0L && uptimeMs > 0L) {
            baseUptimeMs = uptimeMs
        }
        val elapsedSec = ((uptimeMs - baseUptimeMs).coerceAtLeast(0L) / 1000.0).toFloat()
        val touchAgeSec =
            if (lastTouchUptimeMs <= -500_000L) 999f
            else ((uptimeMs - lastTouchUptimeMs).coerceAtLeast(0L) / 1000.0).toFloat().coerceAtMost(999f)

        val pulseAgeSec =
            if (lastPulseUptimeMs <= -500_000L) 999f
            else ((uptimeMs - lastPulseUptimeMs).coerceAtLeast(0L) / 1000.0).toFloat()
        val decayedPulse = if (pulseAgeSec < 2.5f) pulseLevel * exp(-pulseAgeSec * 2.8f) else 0f

        val bands = summarizeAudioSpectrum(ctx.audioFft)
        val audioLevel = maxOf(bands.level, decayedPulse).coerceIn(0f, 1f)

        return ShaderRuntimeInputs(
            timeSec = elapsedSec,
            tiltX = ctx.gyroX.coerceIn(-1f, 1f),
            tiltY = ctx.gyroY.coerceIn(-1f, 1f),
            touchX = touchX,
            touchY = touchY,
            touchAgeSec = touchAgeSec,
            audioLevel = audioLevel,
            audioBass = maxOf(bands.bass, decayedPulse).coerceIn(0f, 1f),
            audioLowMid = bands.lowMid,
            audioHighMid = bands.highMid,
            audioTreble = bands.treble,
            dayPhase = computeDayPhase(ctx.nowMs),
        )
    }
}

data class AudioBands(
    val level: Float = 0f,
    val bass: Float = 0f,
    val lowMid: Float = 0f,
    val highMid: Float = 0f,
    val treble: Float = 0f,
)

/** Fixed, audited library of built-in shaders. Documents reference shaders by name only. */
object ShaderRegistry {
    val ALL: List<BuiltinShaderDef> =
        listOf(
            BuiltinShaderDef(
                id = "aurora",
                label = "Aurora",
                defaultColors = listOf("#06101F", "#10B981", "#38BDF8", "#818CF8"),
                translucentOverlay = false,
                fallbackFillMode = FillMode.LINEAR_GRADIENT,
                fallbackAngleDeg = 160f,
            ),
            BuiltinShaderDef(
                id = "liquid-metal",
                label = "Liquid Metal",
                defaultColors = listOf("#0B1120", "#64748B", "#E2E8F0", "#38BDF8"),
                translucentOverlay = false,
                fallbackFillMode = FillMode.LINEAR_GRADIENT,
                fallbackAngleDeg = 135f,
            ),
            BuiltinShaderDef(
                id = "mesh-gradient",
                label = "Mesh Gradient",
                defaultColors = listOf("#1E1B4B", "#EC4899", "#38BDF8", "#F59E0B"),
                translucentOverlay = false,
                fallbackFillMode = FillMode.RADIAL_GRADIENT,
                fallbackAngleDeg = 125f,
            ),
            BuiltinShaderDef(
                id = "glass",
                label = "Refractive Glass",
                defaultColors = listOf("#FFFFFF", "#BAE6FD", "#E0E7FF", "#0F172A"),
                translucentOverlay = true,
                fallbackFillMode = FillMode.LINEAR_GRADIENT,
                fallbackAngleDeg = 140f,
                fallbackAlpha = 0.28f,
            ),
            BuiltinShaderDef(
                id = "grain",
                label = "Film Grain",
                defaultColors = listOf("#F8FAFC", "#1E293B", "#F59E0B", "#000000"),
                translucentOverlay = true,
                fallbackFillMode = FillMode.RADIAL_GRADIENT,
                fallbackAngleDeg = 180f,
                fallbackAlpha = 0.14f,
            ),
            BuiltinShaderDef(
                id = "ripple",
                label = "Touch Ripple",
                defaultColors = listOf("#081020", "#38BDF8", "#818CF8", "#F472B6"),
                translucentOverlay = false,
                fallbackFillMode = FillMode.RADIAL_GRADIENT,
                fallbackAngleDeg = 135f,
            ),
        )

    private val BY_ID: Map<String, BuiltinShaderDef> = ALL.associateBy { it.id }

    val NAMES: Set<String> = BY_ID.keys

    fun normalizeName(raw: String?): String =
        raw.orEmpty()
            .trim()
            .lowercase(Locale.US)
            .replace('_', '-')
            .replace(' ', '-')
            .filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }
            .take(32)

    fun find(rawName: String?): BuiltinShaderDef? = BY_ID[normalizeName(rawName)]

    fun isKnown(rawName: String?): Boolean = find(rawName) != null

    /**
     * Builds the complete AGSL source string (Android 13 / API 33+ `RuntimeShader`) for a known built-in shader.
     * Returns null for unknown names.
     */
    fun buildAgslSource(rawName: String?): String? {
        val def = find(rawName) ?: return null
        val body = SHADER_BODIES[def.id] ?: return null
        return AGSL_HEADER + body + AGSL_FOOTER
    }

    private const val AGSL_HEADER =
        """uniform float2 uResolution;
uniform float uTime;
uniform float uSpeed;
uniform float uIntensity;
uniform float uScale;
uniform float2 uTilt;
uniform float2 uTouch;
uniform float uTouchAge;
uniform float uAudio;
uniform float4 uSpectrum;
uniform float uDayPhase;
uniform float4 uColor0;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;

"""

    private const val AGSL_FOOTER =
        """
half4 main(float2 fragCoord) {
    return half4(shade(fragCoord));
}
"""

    // Shared pure-float/vec shader bodies (valid in both Android AGSL and WebGL GLSL ES 1.00).
    // No #version, no gl_FragCoord, constant-bound loops only, premultiplied alpha output.
    private val SHADER_BODIES: Map<String, String> =
        mapOf(
            "aurora" to
                """
float hash21(vec2 p) {
    p = fract(p * vec2(234.34, 435.345));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}
float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}
vec4 shade(vec2 fragCoord) {
    vec2 res = max(uResolution, vec2(1.0, 1.0));
    vec2 uv = fragCoord / res;
    float t = uTime * uSpeed * 0.45;
    float dayWarm = sin(uDayPhase * 6.2831853 - 1.5707963) * 0.5 + 0.5;
    vec3 sky = mix(uColor0.rgb * 0.72, uColor0.rgb * 1.18, uv.y * 0.8 + dayWarm * 0.25);

    vec2 p = vec2((uv.x - 0.5) * uScale * 2.2 + uTilt.x * 0.35, uv.y);
    vec3 glow = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float shift = t * (0.65 + fi * 0.22) + fi * 2.1;
        float wave = sin(p.x * (1.8 + fi * 0.7) + shift + vnoise(vec2(p.x * 1.6 + fi, t * 0.35)) * 2.4);
        float bandY = 0.28 + fi * 0.14 + wave * (0.09 + uAudio * 0.04) + uTilt.y * 0.08;
        float dist = abs(uv.y - bandY);
        float curtain = exp(-dist * (9.5 - fi * 1.4)) * smoothstep(0.95, 0.08, uv.y);
        float shimmer = 0.65 + 0.35 * vnoise(vec2(p.x * 5.0 + shift, uv.y * 3.0 - t * 0.8));
        float bandVal = curtain * shimmer * (0.85 + uSpectrum.x * 0.45 + uSpectrum.y * 0.3);
        vec3 bandCol = i == 0 ? uColor1.rgb : (i == 1 ? uColor2.rgb : uColor3.rgb);
        glow += bandCol * bandVal;
    }

    float touchDist = distance(uv, uTouch);
    float touchGlow = exp(-touchDist * 5.0) * exp(-uTouchAge * 1.6) * 0.55;
    glow += uColor2.rgb * touchGlow;

    vec2 starUv = uv * vec2(42.0, 72.0);
    vec2 starGrid = floor(starUv);
    float starDot = smoothstep(0.14, 0.0, distance(fract(starUv), vec2(0.5)));
    float starSeed = hash21(starGrid);
    float star = step(0.992, starSeed) * starDot * (0.55 + 0.45 * sin(uTime * 2.5 + starSeed * 40.0)) * smoothstep(0.65, 0.05, uv.y);

    vec3 col = sky + glow * (0.62 * uIntensity) + vec3(0.9, 0.95, 1.0) * star * 0.45;
    col = clamp(col, 0.0, 1.0);
    return vec4(col, 1.0);
}
""",
            "liquid-metal" to
                """
float lmHash(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 19.19);
    return fract(p.x * p.y);
}
float lmNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(lmHash(i), lmHash(i + vec2(1.0, 0.0)), u.x),
        mix(lmHash(i + vec2(0.0, 1.0)), lmHash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}
float lmHeight(vec2 p, float t, vec2 touchUv, float touchAge, float audio) {
    vec2 q = vec2(lmNoise(p + vec2(t * 0.35, -t * 0.25)), lmNoise(p + vec2(-t * 0.28 + 4.1, t * 0.31)));
    vec2 r = p + q * 1.85;
    float h = lmNoise(r * 1.35 + vec2(t * 0.2, t * 0.15)) * 0.6 + lmNoise(r * 2.7 - vec2(t * 0.3, 0.0)) * 0.3;
    float td = length(p - touchUv);
    float pulse = sin(td * 16.0 - touchAge * 10.0) * exp(-td * 2.6) * exp(-touchAge * 1.7) * 0.32;
    return h + pulse + sin(p.x * 5.0 + t * 2.5) * audio * 0.05;
}
vec4 shade(vec2 fragCoord) {
    vec2 res = max(uResolution, vec2(1.0, 1.0));
    vec2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5) * (2.6 * uScale);
    vec2 touchP = vec2((uTouch.x - 0.5) * aspect, uTouch.y - 0.5) * (2.6 * uScale);
    float t = uTime * uSpeed * 0.7;

    float eps = 0.035;
    float h0 = lmHeight(p, t, touchP, uTouchAge, uAudio);
    float hx = lmHeight(p + vec2(eps, 0.0), t, touchP, uTouchAge, uAudio);
    float hy = lmHeight(p + vec2(0.0, eps), t, touchP, uTouchAge, uAudio);
    vec3 nrm = normalize(vec3((h0 - hx) * (4.2 * uIntensity), (h0 - hy) * (4.2 * uIntensity), 0.38));

    vec3 lightDir = normalize(vec3(0.45 + uTilt.x * 0.85, -0.35 + uTilt.y * 0.85, 0.82));
    vec3 viewDir = vec3(0.0, 0.0, 1.0);
    vec3 halfVec = normalize(lightDir + viewDir);
    float diff = clamp(dot(nrm, lightDir), 0.0, 1.0);
    float spec = pow(max(dot(nrm, halfVec), 0.0001), 22.0);
    float fresnel = pow(max(1.0 - max(nrm.z, 0.0), 0.0001), 2.4);

    float dayShift = 0.85 + 0.15 * sin(uDayPhase * 6.2831853);
    vec3 col = mix(uColor0.rgb, uColor1.rgb, smoothstep(0.15, 0.85, diff * 0.75 + h0 * 0.45));
    col = mix(col, uColor2.rgb, clamp(spec * 1.15 * uIntensity, 0.0, 1.0));
    col += uColor3.rgb * fresnel * (0.45 + uSpectrum.z * 0.35) * uIntensity * dayShift;
    return vec4(clamp(col, 0.0, 1.0), 1.0);
}
""",
            "mesh-gradient" to
                """
vec4 shade(vec2 fragCoord) {
    vec2 res = max(uResolution, vec2(1.0, 1.0));
    vec2 uv = fragCoord / res;
    float t = uTime * uSpeed * 0.38;
    float dayAngle = uDayPhase * 6.2831853;

    vec2 wUv = uv;
    wUv.x += sin(uv.y * 3.1 * uScale + t + dayAngle * 0.25) * 0.06 * uIntensity;
    wUv.y += cos(uv.x * 2.9 * uScale - t * 0.85) * 0.06 * uIntensity;

    vec2 p0 = vec2(0.24 + 0.20 * sin(t * 0.8 + 0.2) + uTilt.x * 0.12, 0.24 + 0.18 * cos(t * 0.65) + uTilt.y * 0.12);
    vec2 p1 = vec2(0.76 + 0.18 * cos(t * 0.7 + 1.4) - uTilt.x * 0.10, 0.28 + 0.20 * sin(t * 0.85 + 0.8) + uTilt.y * 0.10);
    vec2 p2 = vec2(0.28 + 0.20 * cos(t * 0.6 + 2.6) + uTilt.x * 0.08, 0.76 + 0.18 * sin(t * 0.75 + 1.9) - uTilt.y * 0.10);
    vec2 p3 = vec2(0.74 + 0.18 * sin(t * 0.72 + 3.8) - uTilt.x * 0.12, 0.74 + 0.20 * cos(t * 0.62 + 2.5) - uTilt.y * 0.12);

    float sharpness = 2.4 * uScale;
    float w0 = exp(-dot(wUv - p0, wUv - p0) * (sharpness - uSpectrum.x * 0.45));
    float w1 = exp(-dot(wUv - p1, wUv - p1) * (sharpness - uSpectrum.y * 0.45));
    float w2 = exp(-dot(wUv - p2, wUv - p2) * (sharpness - uSpectrum.z * 0.45));
    float w3 = exp(-dot(wUv - p3, wUv - p3) * (sharpness - uSpectrum.w * 0.45));
    float sumW = max(w0 + w1 + w2 + w3, 0.0001);

    vec3 col = (uColor0.rgb * w0 + uColor1.rgb * w1 + uColor2.rgb * w2 + uColor3.rgb * w3) / sumW;

    float td = distance(uv, uTouch);
    float touchLift = exp(-td * 4.5) * exp(-uTouchAge * 1.4) * 0.22 * uIntensity;
    col = mix(col, uColor2.rgb * 1.15, clamp(touchLift + uAudio * 0.08, 0.0, 0.55));
    return vec4(clamp(col, 0.0, 1.0), 1.0);
}
""",
            "glass" to
                """
float glHash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}
vec4 shade(vec2 fragCoord) {
    vec2 res = max(uResolution, vec2(1.0, 1.0));
    vec2 uv = fragCoord / res;
    float t = uTime * uSpeed * 0.5;

    float edgeX = min(uv.x, 1.0 - uv.x);
    float edgeY = min(uv.y, 1.0 - uv.y);
    float edge = min(edgeX, edgeY);
    float rim = smoothstep(0.14, 0.0, edge);

    float diag = uv.x * 0.72 + uv.y * 0.55 - 0.55 + uTilt.x * 0.38 + uTilt.y * 0.26;
    float sweep = exp(-pow(max(abs(diag - sin(t * 0.6) * 0.14), 0.0001), 1.6) * (9.0 * uScale));
    float caustic = sin((uv.x * 7.5 + uv.y * 5.0) * uScale + t * 1.4 + uTilt.x * 2.0) * 0.5 + 0.5;
    float causticBand = pow(max(caustic, 0.0001), 4.0) * 0.22;

    float frost = (glHash(floor(fragCoord * 0.65)) - 0.5) * 0.09;
    float td = distance(uv, uTouch);
    float touchSheen = exp(-td * 5.5) * exp(-uTouchAge * 1.8) * 0.35;

    float dayTint = sin(uDayPhase * 6.2831853) * 0.5 + 0.5;
    vec3 tint = mix(uColor1.rgb, uColor2.rgb, clamp(uv.x * 0.65 + dayTint * 0.35, 0.0, 1.0));
    vec3 col = mix(uColor3.rgb, tint, 0.62) + uColor0.rgb * (sweep * 0.52 + causticBand + rim * 0.48 + touchSheen + uAudio * 0.12) + frost;
    float a = clamp((0.20 + rim * 0.24 + sweep * 0.22 + causticBand * 0.35 + touchSheen * 0.25) * uIntensity, 0.06, 0.82);
    col = clamp(col, 0.0, 1.0);
    return vec4(col * a, a);
}
""",
            "grain" to
                """
float grHash(vec2 p) {
    p = fract(p * vec2(443.897, 441.423));
    p += dot(p, p + 19.19);
    return fract(p.x * p.y);
}
vec4 shade(vec2 fragCoord) {
    vec2 res = max(uResolution, vec2(1.0, 1.0));
    vec2 uv = fragCoord / res;
    float frame = floor(uTime * max(uSpeed, 0.1) * 24.0);
    vec2 cell = floor(fragCoord / max(uScale * 0.85, 0.35));
    float n1 = grHash(cell + vec2(frame * 17.3, frame * 9.1));
    float n2 = grHash(cell * 0.5 + vec2(-frame * 11.7, frame * 23.4));
    float grain = (n1 * 0.68 + n2 * 0.32);

    vec2 centered = (uv - 0.5) * 2.0 + uTilt * 0.15;
    float vig = smoothstep(0.35, 1.38, length(centered));
    float warm = sin(uDayPhase * 6.2831853) * 0.5 + 0.5;
    vec3 hiCol = mix(uColor0.rgb, uColor2.rgb, warm * 0.35 + uAudio * 0.2);
    vec3 col = mix(uColor1.rgb, hiCol, grain);

    float td = distance(uv, uTouch);
    float touchBurst = exp(-td * 4.5) * exp(-uTouchAge * 2.0) * 0.16;
    float a = clamp((0.12 + vig * 0.24 + abs(grain - 0.5) * 0.28 + touchBurst) * uIntensity, 0.03, 0.72);
    col = clamp(col, 0.0, 1.0);
    return vec4(col * a, a);
}
""",
            "ripple" to
                """
vec4 shade(vec2 fragCoord) {
    vec2 res = max(uResolution, vec2(1.0, 1.0));
    vec2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);
    vec2 tp = vec2((uTouch.x - 0.5) * aspect, uTouch.y - 0.5);
    float t = uTime * uSpeed;

    float dTouch = length(p - tp);
    float radius = uTouchAge * 0.52 * max(uSpeed, 0.35);
    float ringDiff = (dTouch - radius) * 5.2;
    float packet = exp(-(ringDiff * ringDiff)) * exp(-uTouchAge * 0.85);
    float touchWave = sin((dTouch * 28.0 * uScale) - uTouchAge * 12.0) * packet;

    vec2 ambCenter = vec2(uTilt.x * 0.14, uTilt.y * 0.14);
    float dAmb = length(p - ambCenter);
    float ambWave = sin(dAmb * (16.0 * uScale) - t * 2.4) * exp(-dAmb * 1.45) * (0.42 + uAudio * 0.55 + uSpectrum.x * 0.35);

    float w = (touchWave * 1.25 + ambWave * 0.72) * uIntensity;
    float crest = smoothstep(0.05, 0.85, w);
    float trough = smoothstep(-0.05, -0.85, w);
    float dayMix = 0.5 + 0.5 * sin(uDayPhase * 6.2831853);

    vec3 baseCol = mix(uColor0.rgb, uColor0.rgb * 1.25 + uColor2.rgb * 0.12, dayMix * 0.5 + (1.0 - uv.y) * 0.35);
    vec3 col = baseCol;
    col = mix(col, uColor1.rgb, clamp(crest * 0.85, 0.0, 1.0));
    col += uColor3.rgb * pow(max(crest, 0.0001), 3.0) * 0.65;
    col = mix(col, uColor2.rgb * 0.55, clamp(trough * 0.55, 0.0, 0.65));
    return vec4(clamp(col, 0.0, 1.0), 1.0);
}
""",
        )
}

/** Clamps shader speed into the safe runtime range `0f..4f`. */
fun clampShaderSpeed(raw: Float): Float =
    if (raw.isFinite()) raw.coerceIn(SHADER_SPEED_MIN, SHADER_SPEED_MAX) else SHADER_SPEED_DEFAULT

/** Clamps shader intensity into the safe runtime range `0f..2f`. */
fun clampShaderIntensity(raw: Float): Float =
    if (raw.isFinite()) raw.coerceIn(SHADER_INTENSITY_MIN, SHADER_INTENSITY_MAX) else SHADER_INTENSITY_DEFAULT

/** Clamps shader spatial scale into the safe runtime range `0.25f..4f`. */
fun clampShaderScale(raw: Float): Float =
    if (raw.isFinite()) raw.coerceIn(SHADER_SCALE_MIN, SHADER_SCALE_MAX) else SHADER_SCALE_DEFAULT

/**
 * Decides how to render a shader layer for a given [shaderName], Android [apiLevel], and canvas acceleration flag.
 * Pure JVM helper for deterministic unit testing.
 */
fun chooseShaderRenderMode(
    shaderName: String?,
    apiLevel: Int,
    isHardwareAccelerated: Boolean,
): ShaderRenderMode {
    if (!ShaderRegistry.isKnown(shaderName)) return ShaderRenderMode.SKIP
    return if (apiLevel >= MIN_RUNTIME_SHADER_API && isHardwareAccelerated) {
        ShaderRenderMode.GPU_RUNTIME_SHADER
    } else {
        ShaderRenderMode.STATIC_FALLBACK
    }
}

/**
 * Returns true if enough time has elapsed since [lastDrawNanos] to emit the next frame at [targetFps].
 * Pure JVM helper shared by WallpaperService and DreamService.
 */
fun shouldDrawThrottledFrame(
    nowNanos: Long,
    lastDrawNanos: Long,
    targetFps: Int = SHADER_TARGET_FPS,
): Boolean {
    if (lastDrawNanos <= 0L) return true
    val safeFps = targetFps.coerceIn(1, 120)
    val minIntervalNs = (1_000_000_000L / safeFps) - FRAME_PACE_TOLERANCE_NS
    return (nowNanos - lastDrawNanos) >= minIntervalNs
}

/**
 * Splits a comma-separated list of shader colors while respecting formulas containing commas
 * (`$if(bi(level)<20, "#EF4444", "#38BDF8")$, #818CF8`), parentheses, `{{ ... }}`, and quotes.
 */
fun splitShaderColors(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<String>(VWGT_MAX_SHADER_COLORS)
    val cur = StringBuilder()
    var inDollar = false
    var parenDepth = 0
    var braceDepth = 0
    var quoteChar = '\u0000'
    for (ch in raw) {
        if (quoteChar != '\u0000') {
            cur.append(ch)
            if (ch == quoteChar) quoteChar = '\u0000'
            continue
        }
        when (ch) {
            '"', '\'' -> {
                quoteChar = ch
                cur.append(ch)
            }
            '$' -> {
                inDollar = !inDollar
                cur.append(ch)
            }
            '(' -> {
                parenDepth++
                cur.append(ch)
            }
            ')' -> {
                if (parenDepth > 0) parenDepth--
                cur.append(ch)
            }
            '{' -> {
                braceDepth++
                cur.append(ch)
            }
            '}' -> {
                if (braceDepth > 0) braceDepth--
                cur.append(ch)
            }
            ',' -> {
                if (!inDollar && parenDepth == 0 && braceDepth == 0) {
                    val token = cur.toString().trim()
                    if (token.isNotEmpty()) out += token
                    cur.setLength(0)
                    if (out.size >= VWGT_MAX_SHADER_COLORS) break
                } else {
                    cur.append(ch)
                }
            }
            else -> cur.append(ch)
        }
    }
    if (out.size < VWGT_MAX_SHADER_COLORS) {
        val tail = cur.toString().trim()
        if (tail.isNotEmpty()) out += tail
    }
    return out.take(VWGT_MAX_SHADER_COLORS)
}

/**
 * Resolves the 4 color strings for [shaderName], filling missing entries from [BuiltinShaderDef.defaultColors].
 */
fun resolveShaderColorSpecs(shaderName: String?, provided: List<String>): List<String> {
    val defaults = ShaderRegistry.find(shaderName)?.defaultColors
        ?: listOf("#0B1120", "#38BDF8", "#818CF8", "#F472B6")
    return List(VWGT_MAX_SHADER_COLORS) { idx ->
        provided.getOrNull(idx)?.trim().takeIf { !it.isNullOrEmpty() } ?: defaults.getOrElse(idx) { defaults.last() }
    }
}

/**
 * Builds a static [FillSpec] gradient approximation for a [WidgetLayer.ShaderLayer] (used on API < 33,
 * software widget bitmaps, or if GPU shader compilation fails).
 */
fun buildShaderFallbackFill(shaderName: String?, providedColors: List<String>): FillSpec {
    val def = ShaderRegistry.find(shaderName)
    val specs = resolveShaderColorSpecs(shaderName, providedColors)
    val mode = def?.fallbackFillMode ?: FillMode.LINEAR_GRADIENT
    val angle = def?.fallbackAngleDeg ?: 135f
    val stops =
        if (def?.translucentOverlay == true) {
            listOf(
                GradientStop(specs[1], 0f),
                GradientStop(specs[0], 0.5f),
                GradientStop(specs[2], 1f),
            )
        } else {
            listOf(
                GradientStop(specs[0], 0f),
                GradientStop(specs[1], 0.38f),
                GradientStop(specs[2], 0.72f),
                GradientStop(specs[3], 1f),
            )
        }
    return FillSpec(
        mode = mode,
        color = stops.first().color,
        endColor = stops.last().color,
        midColor = specs[1],
        angleDeg = angle,
        stops = stops,
    )
}

/** Summarizes a 0..1 audio FFT spectrum into overall level + 4 frequency bands. */
fun summarizeAudioSpectrum(fft: List<Float>): AudioBands {
    if (fft.isEmpty()) return AudioBands()
    val n = fft.size
    fun avgRange(from: Int, to: Int): Float {
        val lo = from.coerceIn(0, n - 1)
        val hi = to.coerceIn(lo + 1, n)
        var sum = 0f
        var cnt = 0
        for (i in lo until hi) {
            val v = fft[i]
            if (v.isFinite()) {
                sum += v.coerceIn(0f, 1f)
                cnt++
            }
        }
        return if (cnt > 0) sum / cnt else 0f
    }
    val q1 = (n / 4).coerceAtLeast(1)
    val q2 = (n / 2).coerceAtLeast(q1)
    val q3 = ((n * 3) / 4).coerceAtLeast(q2)
    val bass = avgRange(0, q1)
    val lowMid = avgRange(q1, q2)
    val highMid = avgRange(q2, q3)
    val treble = avgRange(q3, n)
    var peak = 0f
    for (v in fft) {
        if (v.isFinite() && v > peak) peak = v
    }
    val level = ((bass * 0.4f + lowMid * 0.3f + highMid * 0.2f + treble * 0.1f) * 0.5f + peak.coerceIn(0f, 1f) * 0.5f).coerceIn(0f, 1f)
    return AudioBands(level = level, bass = bass, lowMid = lowMid, highMid = highMid, treble = treble)
}

/** Computes normalized local time-of-day in `0f..1f` (`0.0` = 00:00, `0.5` = 12:00). */
fun computeDayPhase(nowMs: Long): Float {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val secOfDay = cal.get(Calendar.HOUR_OF_DAY) * 3600 + cal.get(Calendar.MINUTE) * 60 + cal.get(Calendar.SECOND)
    return (secOfDay / 86400f).coerceIn(0f, 1f)
}

/** Returns true if [layer] or any descendant is a known built-in [WidgetLayer.ShaderLayer]. */
fun hasKnownShaderLayer(layer: WidgetLayer): Boolean {
    if (layer is WidgetLayer.ShaderLayer && ShaderRegistry.isKnown(layer.shader)) return true
    return layer.childrenOf().any { hasKnownShaderLayer(it) }
}
