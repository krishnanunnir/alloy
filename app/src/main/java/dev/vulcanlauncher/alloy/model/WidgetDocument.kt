package dev.vulcanlauncher.alloy.model

import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Top-level schema version for Alloy (`vwgt-2` — backward compatible with `vwgt-1`). */
const val VWGT_SCHEMA_VERSION = 2

/** Enforced compile-time & Android runtime budgets for safe, fast native rendering. */
const val VWGT_MAX_RENDER_NODES = 250
const val VWGT_MAX_DEPTH = 12
const val VWGT_MAX_PATH_OPS = 256
const val VWGT_MAX_TOTAL_PATH_OPS = 2000
const val VWGT_MAX_BLUR_LAYERS = 4
const val VWGT_MAX_BLUR_RADIUS_DP = 24f
const val VWGT_MAX_REPEAT_ITEMS = 24
const val VWGT_MAX_FONTS = 4
const val VWGT_MAX_FONT_BYTES = 1024 * 1024
const val VWGT_MAX_TOTAL_FONT_BYTES = 2 * 1024 * 1024
const val VWGT_MAX_PARTICLE_LAYERS = 2
const val VWGT_MAX_PARTICLES = 120
const val VWGT_ECO_MAX_PARTICLES = 40

/** Safe caps for shared cross-surface scene variables (SceneBus + codec). */
const val MAX_SCENE_VARS = 64
const val MAX_SCENE_VAR_KEY_CHARS = 48
const val MAX_SCENE_VAR_VALUE_CHARS = 512

enum class ScaleMode(val wire: String) {
    FIT("fit"),
    FILL("fill"),
    RESPONSIVE("responsive");

    companion object {
        fun parse(raw: String?): ScaleMode = entries.firstOrNull { it.wire == raw?.lowercase() } ?: FIT
    }
}

enum class Anchor(val wire: String, val fx: Float, val fy: Float) {
    TOP_LEFT("tl", 0f, 0f),
    TOP_CENTER("tc", 0.5f, 0f),
    TOP_RIGHT("tr", 1f, 0f),
    CENTER_LEFT("cl", 0f, 0.5f),
    CENTER("c", 0.5f, 0.5f),
    CENTER_RIGHT("cr", 1f, 0.5f),
    BOTTOM_LEFT("bl", 0f, 1f),
    BOTTOM_CENTER("bc", 0.5f, 1f),
    BOTTOM_RIGHT("br", 1f, 1f);

    companion object {
        fun parse(raw: String?): Anchor = entries.firstOrNull { it.wire == raw?.lowercase() } ?: CENTER
    }
}

sealed class SizeSpec {
    data class Fixed(val dp: Float) : SizeSpec()

    data object MatchParent : SizeSpec()

    data object WrapContent : SizeSpec()

    data class Percent(val pct: Float) : SizeSpec()

    fun toWire(): String =
        when (this) {
            is Fixed -> dp.toString()
            MatchParent -> "match"
            WrapContent -> "wrap"
            is Percent -> "${pct}%"
        }

    companion object {
        fun parse(raw: String?, fallback: SizeSpec = WrapContent): SizeSpec {
            val s = raw?.trim()?.lowercase() ?: return fallback
            if (s.isEmpty()) return fallback
            if (s == "match") return MatchParent
            if (s == "wrap") return WrapContent
            if (s.endsWith("%")) {
                val p = s.removeSuffix("%").toFloatOrNull()
                if (p != null && p.isFinite()) return Percent(p.coerceIn(1f, 200f))
            }
            val n = s.toFloatOrNull()
            if (n != null && n.isFinite()) return Fixed(n.coerceIn(0f, 2000f))
            return fallback
        }
    }
}

enum class FillMode(val wire: String) {
    NONE("none"),
    SOLID("solid"),
    LINEAR_GRADIENT("linear"),
    RADIAL_GRADIENT("radial"),
    SWEEP_GRADIENT("sweep");

    companion object {
        fun parse(raw: String?): FillMode = entries.firstOrNull { it.wire == raw?.lowercase() } ?: SOLID
    }
}

data class GradientStop(
    val color: String,
    val pos: Float = -1f, // 0f..1f, or <0 for evenly spaced
)

data class FillSpec(
    val mode: FillMode = FillMode.SOLID,
    val color: String = "#1A1B1D",
    val endColor: String = "#E8721C",
    val midColor: String = "",
    val angleDeg: Float = 135f,
    val stops: List<GradientStop> = emptyList(),
    val texture: String = "", // "", "grain", "dots", "grid", "hatch"
    val textureAlpha: Float = 0.08f,
    // Fractions of the filled box: linear [x0, y0, x1, y1] (overrides angleDeg), radial [cx, cy, r of the larger side].
    val geo: List<Float> = emptyList(),
) {
    /** Linear gradient line [x0, y0, x1, y1] in the box; mirrors makeFillStyle in core.js. */
    fun linearGradientLine(left: Float, top: Float, w: Float, h: Float): FloatArray {
        if (geo.size == 4) return floatArrayOf(left + geo[0] * w, top + geo[1] * h, left + geo[2] * w, top + geo[3] * h)
        // CSS gradient line: through the centre, just long enough that the far corners land on 0% and 100%.
        val rad = Math.toRadians(angleDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val half = (abs(w * c) + abs(h * s)) / 2f
        val cx = left + w / 2f
        val cy = top + h / 2f
        return floatArrayOf(cx - c * half, cy - s * half, cx + c * half, cy + s * half)
    }

    /** Radial gradient circle [cx, cy, r] in the box. */
    fun radialGradientCircle(left: Float, top: Float, w: Float, h: Float): FloatArray {
        val g = geo.takeIf { it.size == 3 } ?: listOf(0.5f, 0.5f, 0.6f)
        return floatArrayOf(left + g[0] * w, top + g[1] * h, (g[2] * maxOf(w, h)).coerceAtLeast(1f))
    }
}

data class StrokeSpec(
    val widthDp: Float = 0f,
    val color: String = "#00000000",
    val dashDp: Float = 0f,
    val gapDp: Float = 0f,
    val fill: FillSpec? = null,
)

data class SideBorders(
    val top: StrokeSpec? = null,
    val right: StrokeSpec? = null,
    val bottom: StrokeSpec? = null,
    val left: StrokeSpec? = null,
) {
    fun isEmpty(): Boolean =
        (top == null || top.widthDp <= 0f) &&
            (right == null || right.widthDp <= 0f) &&
            (bottom == null || bottom.widthDp <= 0f) &&
            (left == null || left.widthDp <= 0f)
}

data class ShadowSpec(
    val radiusDp: Float = 0f,
    val dxDp: Float = 0f,
    val dyDp: Float = 2f,
    val color: String = "#33000000",
    val inset: Boolean = false,
)

data class TextDecorationSpec(
    val line: String = "", // space-separated: "underline", "line-through", "overline"
    val color: String = "", // "" = inherit text color
    val style: String = "solid", // "solid", "dashed", "dotted", "double", "wavy"
    val thicknessDp: Float = 0f, // 0f = auto (~7.5% of fontSize)
) {
    fun isEmpty(): Boolean = line.isBlank()
}

enum class ClipMode(val wire: String) {
    NORMAL("normal"),
    CLIP_NEXT("clip_next"),
    CLIP_ALL("clip_all"),
    CLEAR("clear");

    companion object {
        fun parse(raw: String?): ClipMode = entries.firstOrNull { it.wire == raw?.lowercase() } ?: NORMAL
    }
}

enum class BlendModeKind(val wire: String) {
    NORMAL("normal"),
    MULTIPLY("multiply"),
    SCREEN("screen"),
    OVERLAY("overlay"),
    DARKEN("darken"),
    LIGHTEN("lighten"),
    SOFT_LIGHT("soft_light"),
    COLOR_DODGE("color_dodge"),
    DST_IN("dst_in"),
    DST_OUT("dst_out"),
    ADD("add"),
    XOR("xor"),
    SRC_IN("src_in"),
    SRC_ATOP("src_atop"),
    DIFFERENCE("difference"),
    EXCLUSION("exclusion");

    companion object {
        fun parse(raw: String?): BlendModeKind = entries.firstOrNull { it.wire == raw?.lowercase() } ?: NORMAL
    }
}

enum class GlobalType(val wire: String) {
    COLOR("color"),
    TEXT("text"),
    NUMBER("number"),
    SWITCH("switch"),
    LIST("list"),
    TIMEZONE("tz"),
    FONT("font"),
    IMAGE("image");

    companion object {
        fun parse(raw: String?): GlobalType = entries.firstOrNull { it.wire == raw?.lowercase() } ?: TEXT
    }
}

data class GlobalVar(
    val name: String,
    val type: GlobalType,
    val label: String = name,
    val value: String = "",
    val options: List<String> = emptyList(),
    val min: Float = 0f,
    val max: Float = 100f,
    val step: Float = 1f,
    /** "widget" (per-widget document state) or "scene" (shared cross-surface SceneBus var). */
    val scope: String = "widget",
    /** Scene-scoped vars persist across process deaths via SceneBus SharedPreferences when true. */
    val persist: Boolean = true,
)

enum class TouchActionType(val wire: String) {
    NONE("none"),
    LAUNCH_APP("launch_app"),
    TOGGLE_GLOBAL("toggle_global"),
    CYCLE_GLOBAL("cycle_global"),
    SET_GLOBAL("set_global"),
    COUNTER_STEP("counter_step"),
    COUNTER_RESET("counter_reset"),
    TIMER_TOGGLE("timer_toggle"),
    TIMER_RESET("timer_reset"),
    MEDIA("media"),
    VOLUME_STEP("volume_step"),
    REFRESH("refresh"),
    COPY_TEXT("copy"),
    OPEN_URL("open_url"),
    OPEN_CLOCK("open_clock"),
    OPEN_CALENDAR("open_calendar"),
    SEND_BROADCAST("broadcast"),
    API_CALL("api_call"),
    TOGGLE_FLASHLIGHT("toggle_flashlight"),
    LAUNCH_INTENT("launch_intent"),
    PAGER("pager"),
    OPEN_EDITOR("open_editor"),
    SET_SCENE_VAR("set_scene_var"),
    TOGGLE_SCENE_VAR("toggle_scene_var"),
    CYCLE_SCENE_VAR("cycle_scene_var"),
    MATH_GLOBAL("math_global"),
    MATH_SCENE_VAR("math_scene_var"),
    EMIT_EVENT("emit_event");

    companion object {
        fun parse(raw: String?): TouchActionType =
            when (raw?.lowercase()) {
                "flashlight" -> TOGGLE_FLASHLIGHT
                "intent" -> LAUNCH_INTENT
                else -> entries.firstOrNull { it.wire == raw?.lowercase() } ?: NONE
            }
    }
}

data class TouchAction(
    val type: TouchActionType = TouchActionType.NONE,
    val target: String = "",
    val arg: String = "",
    val label: String = "",
    val chain: List<TouchAction> = emptyList(),
    val haptic: Boolean = false,
    val intentData: String = "",
    val intentPackage: String = "",
    val intentClass: String = "",
    val intentExtras: Map<String, String> = emptyMap(),
    /** Optional formula guard: when non-blank the step runs only if evalBool(condition) is true. */
    val condition: String = "",
)

data class LayerTransform(
    val anchor: Anchor = Anchor.CENTER,
    val xDp: String = "0",
    val yDp: String = "0",
    val width: SizeSpec = SizeSpec.WrapContent,
    val height: SizeSpec = SizeSpec.WrapContent,
    val rotationDeg: String = "0",
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val opacity: String = "100",
    val paddingDp: Float = 0f,
    val visible: String = "1",
    val whenSize: String = "", // "", "compact", "wide", "tall", "large", or numeric queries like "w>=280&h<500"
    val flexGrow: Float = 0f,
    val animations: List<AnimationSpec> = emptyList(),
    val originX: Float = 0.5f,
    val originY: Float = 0.5f,
    val rotXDeg: String = "0",
    val rotYDeg: String = "0",
    val perspectiveDp: Float = 600f,
    val minWidthDp: Float = 0f,
    val maxWidthDp: Float = 0f,
    val minHeightDp: Float = 0f,
    val maxHeightDp: Float = 0f,
    val aspectRatio: Float = 0f,
)

/**
 * Pure-JVM helper that evaluates a `whenSize` query string against a container size.
 * Supports keyword forms ("compact"/"small", "wide"/"medium", "tall", "large", "!negation") AND numeric
 * container queries ("w>=280", "w>200", "w<=180", "w<160", "h>=150", "h<100", "aspect>=1.5", "ar<1.0").
 * OR separators: `,`, `|`, and whitespace. AND: `&`. Negation: `!`.
 * Keyword thresholds match Web core.js matchesWhenSize exactly.
 */
fun matchesWhenSizeQuery(whenSize: String, widthDp: Float, heightDp: Float): Boolean {
    val q = whenSize.trim().lowercase()
    if (q.isEmpty()) return true
    val isLarge = widthDp >= 260f && heightDp >= 220f
    // Collapse whitespace inside numeric queries so `w >= 280` stays one token, then split
    // on `,`, `|`, and whitespace as OR separators.
    val collapsed = Regex("""\b(w|h|aspect|ar)\s*(>=|<=|>|<|=)\s*([0-9.]+)""")
        .replace(q) { m -> "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}" }
    val orGroups = collapsed.split(Regex("""[,|\s]+""")).filter { it.isNotEmpty() }
    if (orGroups.isEmpty()) return true
    for (group in orGroups) {
        val andParts = group.split("&").map { it.trim() }.filter { it.isNotEmpty() }
        if (andParts.isEmpty()) continue
        if (andParts.all { matchSingleSizeQuery(it, widthDp, heightDp, isLarge) }) return true
    }
    return false
}

private fun matchSingleSizeQuery(query: String, widthDp: Float, heightDp: Float, isLarge: Boolean): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    // Negation
    if (q.startsWith("!")) {
        return !matchSingleSizeQuery(q.substring(1), widthDp, heightDp, isLarge)
    }
    // Keyword forms (legacy thresholds matching Web core.js)
    when (q) {
        "compact", "small" -> return widthDp < 210f
        "wide", "medium" -> return widthDp >= 210f && !isLarge
        "tall" -> return heightDp >= 220f
        "large" -> return isLarge
    }
    // Numeric container queries: w>=280, w>200, w<=180, w<160, h>=150, h<100, aspect>=1.5, ar<1.0
    val numMatch = Regex("""^(w|h|aspect|ar)\s*(>=|<=|>|<|=)\s*([0-9.]+)$""").matchEntire(q)
    if (numMatch != null) {
        val dim = numMatch.groupValues[1]
        val op = numMatch.groupValues[2]
        val value = numMatch.groupValues[3].toFloatOrNull() ?: return false
        val actual = when (dim) {
            "w" -> widthDp
            "h" -> heightDp
            "aspect", "ar" -> if (heightDp > 0f) widthDp / heightDp else 0f
            else -> return false
        }
        return when (op) {
            ">=" -> actual >= value
            "<=" -> actual <= value
            ">" -> actual > value
            "<" -> actual < value
            "=" -> actual == value
            else -> false
        }
    }
    return false
}

enum class StackOrientation(val wire: String) {
    VERTICAL("v"),
    HORIZONTAL("h");

    companion object {
        fun parse(raw: String?): StackOrientation =
            if (raw?.lowercase() == "h" || raw?.lowercase() == "horizontal") HORIZONTAL else VERTICAL
    }
}

enum class CrossAlign(val wire: String) {
    START("start"),
    CENTER("center"),
    END("end");

    companion object {
        fun parse(raw: String?): CrossAlign = entries.firstOrNull { it.wire == raw?.lowercase() } ?: CENTER
    }
}

enum class StackDistribute(val wire: String) {
    PACKED("packed"),
    SPACE_BETWEEN("between"),
    EQUAL("equal");

    companion object {
        fun parse(raw: String?): StackDistribute = entries.firstOrNull { it.wire == raw?.lowercase() } ?: PACKED
    }
}

enum class TextAlignMode(val wire: String) {
    LEFT("left"),
    CENTER("center"),
    RIGHT("right");

    companion object {
        fun parse(raw: String?): TextAlignMode = entries.firstOrNull { it.wire == raw?.lowercase() } ?: LEFT
    }
}

enum class TextCaseMode(val wire: String) {
    NONE("none"),
    UPPER("upper"),
    LOWER("lower"),
    CAPITALIZE("cap");

    companion object {
        fun parse(raw: String?): TextCaseMode = entries.firstOrNull { it.wire == raw?.lowercase() } ?: NONE
    }
}

enum class ShapeKind(val wire: String) {
    RECT("rect"),
    ROUND_RECT("round_rect"),
    CIRCLE("circle"),
    OVAL("oval"),
    ARC("arc"),
    PIE("pie"),
    TRIANGLE("triangle"),
    POLYGON("polygon"),
    STAR("star"),
    SQUIRCLE("squircle"),
    RHOMBUS("rhombus"),
    CAPSULE("capsule"),
    LINE("line");

    companion object {
        fun parse(raw: String?): ShapeKind = entries.firstOrNull { it.wire == raw?.lowercase() } ?: ROUND_RECT
    }
}

enum class ProgressKind(val wire: String) {
    LINEAR("linear"),
    RING("ring"),
    ARC("arc"),
    SEGMENTED_BAR("seg_bar"),
    SEGMENTED_RING("seg_ring"),
    DOTS("dots"),
    ACTIVITY_RINGS("activity_rings"),
    GAUGE("gauge");

    companion object {
        fun parse(raw: String?): ProgressKind =
            when (raw?.lowercase()) {
                "segmented", "bar_seg" -> SEGMENTED_BAR
                "bar" -> LINEAR
                "rings" -> ACTIVITY_RINGS
                else -> entries.firstOrNull { it.wire == raw?.lowercase() } ?: RING
            }
    }
}

enum class ClockStyle(val wire: String) {
    BRAUN("braun"),
    SWISS("swiss"),
    MINIMAL("minimal"),
    DOTS("dots");

    companion object {
        fun parse(raw: String?): ClockStyle = entries.firstOrNull { it.wire == raw?.lowercase() } ?: BRAUN
    }
}

enum class ClockHandShape(val wire: String) {
    ROUND("round"),
    SQUARE("square"),
    TAPER("taper");

    companion object {
        fun parse(raw: String?): ClockHandShape = entries.firstOrNull { it.wire == raw?.lowercase() } ?: ROUND
    }
}

enum class ChartKind(val wire: String) {
    LINE("line"),
    AREA("area"),
    BARS("bars"),
    STEP("step"),
    PIE("pie"),
    DONUT("donut"),
    RADAR("radar"),
    STACKED_BARS("stacked_bars"),
    SPARKLINE("sparkline");

    companion object {
        fun parse(raw: String?): ChartKind = entries.firstOrNull { it.wire == raw?.lowercase() } ?: AREA
    }
}

enum class ImageScaleMode(val wire: String) {
    COVER("cover"),
    CONTAIN("contain"),
    FILL("fill"),
    NONE("none");

    companion object {
        fun parse(raw: String?): ImageScaleMode =
            when (raw?.lowercase()) {
                "auto", "none" -> NONE
                else -> entries.firstOrNull { it.wire == raw?.lowercase() } ?: COVER
            }
    }
}

enum class PagerTransition(val wire: String) {
    FADE("fade"),
    SLIDE("slide"),
    FLIP("flip");

    companion object {
        fun parse(raw: String?): PagerTransition =
            when (raw?.trim()?.lowercase()) {
                "slide", "push" -> SLIDE
                "flip", "card", "turn" -> FLIP
                else -> FADE
            }
    }
}

enum class ImageMask(val wire: String) {
    NONE("none"),
    ROUND_RECT("round_rect"),
    CIRCLE("circle"),
    SQUIRCLE("squircle");

    companion object {
        fun parse(raw: String?): ImageMask = entries.firstOrNull { it.wire == raw?.lowercase() } ?: ROUND_RECT
    }
}

/** 10 composable KWGT-style widget layers. */
sealed class WidgetLayer {
    abstract val id: String
    abstract val name: String
    abstract val transform: LayerTransform
    abstract val touch: TouchAction
    abstract val locked: Boolean

    fun withBase(
        name: String = this.name,
        transform: LayerTransform = this.transform,
        touch: TouchAction = this.touch,
        locked: Boolean = this.locked,
    ): WidgetLayer =
        when (this) {
            is OverlapGroup -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is StackGroup -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is TextLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ShapeLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ProgressLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ClockLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ChartLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is IconLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ImageLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is KomponentLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is CalendarLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is PathLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is RepeatLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is HeatmapLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is QrLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is VisualizerLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ShaderLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
            is ParticleLayer -> copy(name = name, transform = transform, touch = touch, locked = locked)
        }

    data class OverlapGroup(
        override val id: String = newLayerId("ov"),
        override val name: String = "Overlap Group",
        override val transform: LayerTransform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val clipToBounds: Boolean = false,
        val clipRadiusDp: Float = 0f,
        val pager: Boolean = false,
        val pagerIntervalMs: Int = VWGT_DEFAULT_PAGER_INTERVAL_MS,
        val pagerTransition: PagerTransition = PagerTransition.FADE,
        val children: List<WidgetLayer> = emptyList(),
    ) : WidgetLayer()

    data class StackGroup(
        override val id: String = newLayerId("st"),
        override val name: String = "Stack Group",
        override val transform: LayerTransform = LayerTransform(),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val orientation: StackOrientation = StackOrientation.VERTICAL,
        val align: CrossAlign = CrossAlign.START,
        val distribute: StackDistribute = StackDistribute.PACKED,
        val gapDp: Float = 6f,
        val children: List<WidgetLayer> = emptyList(),
        val wrap: Boolean = false,
        val crossGapDp: Float = 0f,
        val columns: Int = 0,
        val autoFitMinDp: Float = 0f,
    ) : WidgetLayer()

    data class TextLayer(
        override val id: String = newLayerId("tx"),
        override val name: String = "Text",
        override val transform: LayerTransform = LayerTransform(),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val text: String = "\$df(HH:mm)\$",
        val fontFamily: String = "sans",
        val weight: Int = 400,
        val italic: Boolean = false,
        val sizeSp: Float = 16f,
        val color: String = "#1A1B1D",
        val align: TextAlignMode = TextAlignMode.LEFT,
        val letterSpacing: Float = 0f,
        val lineHeightMult: Float = 1.15f,
        val maxLines: Int = 1,
        val caseMode: TextCaseMode = TextCaseMode.NONE,
        val fitWidth: Boolean = false,
        val stroke: StrokeSpec = StrokeSpec(),
        val shadow: ShadowSpec = ShadowSpec(),
        val arcRadiusDp: Float = 0f,
        val arcStartDeg: Float = -90f,
        val textFill: FillSpec? = null,
        val liveTimer: String = "",
        val liveTimerFormat: String = "",
        val ellipsis: Boolean = true,
        val whiteSpace: String = "normal", // "normal", "nowrap", "pre", "pre-wrap", "pre-line"
        val decoration: TextDecorationSpec? = null,
        val fontAxes: Map<String, Float> = emptyMap(),
        val wordSpacingDp: Float = 0f,
        val shadows: List<ShadowSpec> = emptyList(),
        val textImage: String = "",
        val pathData: String = "",
        val pathOffsetPct: Float = 0f,
        val minSizeSp: Float = 0f,
        val maxSizeSp: Float = 0f,
    ) : WidgetLayer()

    data class ShapeLayer(
        override val id: String = newLayerId("sh"),
        override val name: String = "Shape",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(80f), height = SizeSpec.Fixed(80f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val kind: ShapeKind = ShapeKind.ROUND_RECT,
        val cornerRadiusDp: Float = 16f,
        val cornerRadiiDp: List<Float> = emptyList(),
        val startAngleDeg: String = "-90",
        val sweepAngleDeg: String = "270",
        val sides: Int = 6,
        val fill: FillSpec = FillSpec(FillMode.SOLID, "#EDEAE4"),
        val stroke: StrokeSpec = StrokeSpec(),
        val sideBorders: SideBorders? = null,
        val shadow: ShadowSpec = ShadowSpec(),
        val shadows: List<ShadowSpec> = emptyList(),
        val blurBehindDp: Float = 0f,
        val outline: StrokeSpec = StrokeSpec(),
        val outlineOffsetDp: Float = 0f,
        val clipMode: ClipMode = ClipMode.NORMAL,
        val blendMode: BlendModeKind = BlendModeKind.NORMAL,
        val fills: List<FillSpec> = emptyList(),
        val innerRatio: Float = 0.45f,
        val superellipseExp: Float = 4f,
        val glowRadiusDp: Float = 0f,
        val glowColor: String = "",
    ) : WidgetLayer()

    data class ProgressLayer(
        override val id: String = newLayerId("pr"),
        override val name: String = "Progress",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(120f), height = SizeSpec.Fixed(120f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val kind: ProgressKind = ProgressKind.RING,
        val value: String = "\$bi(level)\$",
        val min: String = "0",
        val max: String = "100",
        val startAngleDeg: Float = -90f,
        val sweepAngleDeg: Float = 360f,
        val thicknessDp: Float = 8f,
        val roundedCap: Boolean = true,
        val segments: Int = 12,
        val gapDp: Float = 4f,
        val trackColor: String = "#261A1B1D",
        val fillColor: String = "#E8721C",
        val endFillColor: String = "",
        val dotSeries: String = "",
        val dotLabels: List<String> = emptyList(),
        val values: List<String> = emptyList(),
        val colors: List<String> = emptyList(),
        val maxValues: List<String> = emptyList(),
        val ringGapDp: Float = 4f,
        val showTicks: Boolean = false,
        val needleColor: String = "",
    ) : WidgetLayer()

    data class ClockLayer(
        override val id: String = newLayerId("ck"),
        override val name: String = "Analog Clock",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(136f), height = SizeSpec.Fixed(136f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val style: ClockStyle = ClockStyle.BRAUN,
        val timezone: String = "",
        val brandLabel: String = "VULCAN",
        val showDate: Boolean = true,
        val showSeconds: Boolean = false,
        val live: Boolean = false,
        val dialColor: String = "#00000000",
        val tickColor: String = "#1A1B1D",
        val handColor: String = "#1A1B1D",
        val accentColor: String = "#E8721C",
        val handShape: ClockHandShape = ClockHandShape.ROUND,
        /** Multiplier on the default hand widths. */
        val handWidth: Float = 1f,
        /** Hand lengths in % of the dial radius. */
        val hourLenPct: Float = 52f,
        val minuteLenPct: Float = 76f,
        val secondLenPct: Float = 80f,
    ) : WidgetLayer()

    data class ChartLayer(
        override val id: String = newLayerId("ch"),
        override val name: String = "Chart",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(48f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val kind: ChartKind = ChartKind.AREA,
        val source: String = "battery.history",
        val strokeColor: String = "#1A1B1D",
        val accentColor: String = "#E8721C",
        val smooth: Boolean = true,
        val minLabel: String = "",
        val maxLabel: String = "",
        val colors: List<String> = emptyList(),
        val labels: List<String> = emptyList(),
        val thresholdValue: Float = Float.NaN,
        val thresholdColor: String = "#EF4444",
        val showMarkers: Boolean = false,
        val showLabels: Boolean = false,
        val showGrid: Boolean = false,
        val minVal: Float = Float.NaN,
        val maxVal: Float = Float.NaN,
        val donutRatio: Float = 0.58f,
    ) : WidgetLayer()

    data class IconLayer(
        override val id: String = newLayerId("ic"),
        override val name: String = "Icon",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(24f), height = SizeSpec.Fixed(24f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val icon: String = "sun",
        val color: String = "#1A1B1D",
        val strokeWidthDp: Float = 1.9f,
    ) : WidgetLayer()

    data class ImageLayer(
        override val id: String = newLayerId("im"),
        override val name: String = "Image",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(64f), height = SizeSpec.Fixed(64f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val source: String = "\$mi(cover)\$",
        val scaleMode: ImageScaleMode = ImageScaleMode.COVER,
        val mask: ImageMask = ImageMask.ROUND_RECT,
        val cornerRadiusDp: Float = 14f,
        val cornerRadiiDp: List<Float> = emptyList(),
        val posX: Float = 0.5f,
        val posY: Float = 0.5f,
        val repeat: String = "no-repeat", // "no-repeat", "repeat", "repeat-x", "repeat-y"
        val tileWidthDp: Float = 0f,
        val tileHeightDp: Float = 0f,
        val tintColor: String = "",
        val grayscale: Boolean = false,
        val blurRadiusDp: Float = 0f,
        val saturation: Float = 100f,
        val brightness: Float = 0f,
        val contrast: Float = 100f,
        val sepia: Boolean = false,
        val invert: Boolean = false,
        val blendMode: BlendModeKind = BlendModeKind.NORMAL,
        val hueRotateDeg: Float = 0f,
        val colorMatrix: List<Float> = emptyList(),
        val glowRadiusDp: Float = 0f,
        val glowColor: String = "",
    ) : WidgetLayer()

    data class KomponentLayer(
        override val id: String = newLayerId("kp"),
        override val name: String = "Komponent",
        override val transform: LayerTransform = LayerTransform(),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val globals: List<GlobalVar> = emptyList(),
        val children: List<WidgetLayer> = emptyList(),
    ) : WidgetLayer()

    /** First-class monthly calendar grid (replaces 42 nested StackGroups in KWGT!). */
    data class CalendarLayer(
        override val id: String = newLayerId("cal"),
        override val name: String = "Monthly Calendar",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(180f)),
        override val touch: TouchAction = TouchAction(TouchActionType.OPEN_CALENDAR, label = "Open Calendar"),
        override val locked: Boolean = false,
        val startOnMonday: Boolean = true,
        val showHeader: Boolean = true,
        val headerFormat: String = "MMMM yyyy",
        val textColor: String = "#1A1B1D",
        val mutedColor: String = "#8862666D",
        val accentColor: String = "#E8721C",
        val todayTextColor: String = "#FFFFFF",
        val weekendColor: String = "#62666D",
    ) : WidgetLayer()

    /** Universal arbitrary SVG path / boolean cutout / clip-path vector layer (`vwgt-2`). */
    data class PathLayer(
        override val id: String = newLayerId("pt"),
        override val name: String = "Vector Path",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(48f), height = SizeSpec.Fixed(48f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val pathData: String = "",
        val viewBoxW: Float = 24f,
        val viewBoxH: Float = 24f,
        val fillRule: String = "nonzero", // "nonzero" | "evenodd"
        val fill: FillSpec = FillSpec(FillMode.SOLID, "#2563EB"),
        val stroke: StrokeSpec = StrokeSpec(),
        val shadow: ShadowSpec = ShadowSpec(),
        val clipMode: ClipMode = ClipMode.NORMAL,
        val blendMode: BlendModeKind = BlendModeKind.NORMAL,
        val booleanOp: String = "", // "", "union", "difference", "intersect", "xor"
        val booleanPaths: List<String> = emptyList(),
        val trimStart: String = "0",
        val trimEnd: String = "1",
        val glowRadiusDp: Float = 0f,
        val glowColor: String = "",
    ) : WidgetLayer()

    /** Dynamic repeating list over live API arrays, calendar events, weather daily, or RSS (`vwgt-2`). */
    data class RepeatLayer(
        override val id: String = newLayerId("rp"),
        override val name: String = "Repeat List",
        override val transform: LayerTransform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.WrapContent),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val source: String = "", // e.g. "api.hn.items", "calendar.events", "weather.daily", "rss.<url>"
        val itemVar: String = "item",
        val limit: Int = 5,
        val orientation: StackOrientation = StackOrientation.VERTICAL,
        val align: CrossAlign = CrossAlign.START,
        val gapDp: Float = 6f,
        val scrollable: Boolean = false,
        val children: List<WidgetLayer> = emptyList(),
        val filterExpr: String = "",
        val sortBy: String = "",
        val sortDir: String = "asc",
        val columns: Int = 1,
        val emptyText: String = "",
    ) : WidgetLayer()

    /** Native GitHub-style 7xN activity heatmap (`vwgt-2`). */
    data class HeatmapLayer(
        override val id: String = newLayerId("hm"),
        override val name: String = "Heatmap",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.Fixed(72f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val source: String = "habit", // counter key or "api.<id>.<path>"
        val cols: Int = 12,
        val rows: Int = 7,
        val gapDp: Float = 3f,
        val radiusDp: Float = 3f,
        val emptyColor: String = "#E5EAF2",
        val accentColor: String = "#15803D",
    ) : WidgetLayer()

    /** Native QR code layer (Wi-Fi share, links, contact cards — zero external deps, `vwgt-2`). */
    data class QrLayer(
        override val id: String = newLayerId("qr"),
        override val name: String = "QR Code",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(96f), height = SizeSpec.Fixed(96f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val value: String = "https://vulcanlauncher.dev",
        val fgColor: String = "#14171D",
        val bgColor: String = "#FFFFFF",
        val quietZone: Int = 2,
    ) : WidgetLayer()

    /** Real-time audio FFT music visualizer layer (`bars`, `mirror`, `wave`, `radial` — KLWP-style). */
    data class VisualizerLayer(
        override val id: String = newLayerId("vz"),
        override val name: String = "Audio Visualizer",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.Fixed(220f), height = SizeSpec.Fixed(56f)),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val style: String = "bars", // bars | mirror | wave | radial
        val bars: Int = 18,
        val gapDp: Float = 3f,
        val radiusDp: Float = 3f,
        val minHeightPct: Float = 0.08f,
        val fill: FillSpec = FillSpec(mode = FillMode.LINEAR_GRADIENT, color = "#38BDF8", endColor = "#818CF8", angleDeg = 90f),
    ) : WidgetLayer()

    /** Built-in live GPU shader layer (`aurora`, `liquid-metal`, `mesh-gradient`, `glass`, `grain`, `ripple`). */
    data class ShaderLayer(
        override val id: String = newLayerId("shd"),
        override val name: String = "GPU Shader",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val shader: String = "aurora",
        val colors: List<String> = emptyList(),
        val speed: String = "1",
        val intensity: String = "1",
        val scale: String = "1",
        val cornerRadiusDp: Float = 0f,
        val blendMode: BlendModeKind = BlendModeKind.NORMAL,
    ) : WidgetLayer()

    /** Native CPU particle engine layer (`rain`, `snow`, `stars`, `embers`, `bubbles`, `confetti`, `fireflies`, `flow_field`, `custom`). */
    data class ParticleLayer(
        override val id: String = newLayerId("ptc"),
        override val name: String = "Particles",
        override val transform: LayerTransform =
            LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
        override val touch: TouchAction = TouchAction(),
        override val locked: Boolean = false,
        val emitter: String = "snow", // rain | snow | stars | embers | bubbles | confetti | fireflies | flow_field | custom
        val count: Int = 48,
        val speed: String = "1",
        val gravityX: Float = 0f,
        val gravityY: Float = 0f,
        val spreadDeg: Float = 360f,
        val sizeMinDp: Float = 2f,
        val sizeMaxDp: Float = 6f,
        val shape: String = "circle", // circle | line | star | square | ring
        val colors: List<String> = emptyList(),
        val turbulence: Float = 0.4f,
        val gyroReact: Boolean = true,
        val touchReact: String = "repel", // none | attract | repel | burst
        val audioReact: Boolean = false,
        val bounce: Boolean = false,
        val fadeEdges: Boolean = true,
        val seed: Int = 1337,
        val blendMode: BlendModeKind = BlendModeKind.NORMAL,
    ) : WidgetLayer()
}

data class WidgetBackground(
    val fill: FillSpec = FillSpec(FillMode.SOLID, "#F7F5F0"),
    val cornerRadiusDp: Float = 24f,
    val stroke: StrokeSpec = StrokeSpec(1f, "#221A1B1D"),
    val paddingDp: Float = 16f,
)

/**
 * Non-secret blueprint of a 3rd-party REST API used by a widget (travels cleanly from Web Studio to Android
 * so the on-device API Vault can pre-fill URL/method/body/LAN flag; secret auth values NEVER travel).
 */
data class ApiBlueprint(
    val id: String,
    val name: String = "",
    val url: String = "",
    val method: String = "GET",
    val body: String = "",
    val allowLocalLan: Boolean = false,
    val headerNames: List<String> = emptyList(),
)

/**
 * A flow: when [on] (a formula) evaluates to a new value and [condition] holds, run [action], a touch chain
 * limited to [FLOW_ACTIONS]. Flows run on the widget's own updates, so they never add wakeups.
 */
data class FlowSpec(
    val id: String,
    val on: String,
    val condition: String = "",
    val action: TouchAction,
)

/** What a flow may do without a tap. Opening apps or URLs is left to taps: Android blocks background launches. */
val FLOW_ACTIONS =
    setOf(
        TouchActionType.TOGGLE_GLOBAL, TouchActionType.CYCLE_GLOBAL, TouchActionType.SET_GLOBAL,
        TouchActionType.COUNTER_STEP, TouchActionType.COUNTER_RESET, TouchActionType.TIMER_TOGGLE,
        TouchActionType.TIMER_RESET, TouchActionType.MEDIA, TouchActionType.API_CALL,
        TouchActionType.REFRESH, TouchActionType.SEND_BROADCAST,
        TouchActionType.SET_SCENE_VAR, TouchActionType.TOGGLE_SCENE_VAR, TouchActionType.CYCLE_SCENE_VAR,
        TouchActionType.MATH_GLOBAL, TouchActionType.MATH_SCENE_VAR, TouchActionType.EMIT_EVENT,
    )

data class WidgetDocument(
    val version: Int = VWGT_SCHEMA_VERSION,
    val id: String = newLayerId("vw"),
    val name: String = "Untitled Widget",
    val author: String = "",
    val description: String = "",
    val category: String = "Custom",
    val kind: DocumentKind = DocumentKind.WIDGET,
    val screenCount: Int = 1,
    val defaultScreen: Int = 1,
    val designWidthDp: Float = 320f,
    val designHeightDp: Float = 156f,
    val scaleMode: ScaleMode = ScaleMode.FIT,
    val background: WidgetBackground = WidgetBackground(),
    val globals: List<GlobalVar> = emptyList(),
    val apiSpecs: List<ApiBlueprint> = emptyList(),
    val flows: List<FlowSpec> = emptyList(),
    val fonts: Map<String, String> = emptyMap(),
    val scene: SceneConfig = SceneConfig(),
    val root: WidgetLayer.OverlapGroup =
        WidgetLayer.OverlapGroup(
            id = "root",
            name = "Root",
            transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
        ),
    val rootTouch: TouchAction = TouchAction(TouchActionType.OPEN_EDITOR),
)

fun newLayerId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

/** Depth-first search for a layer by [id]. */
fun WidgetLayer.findById(id: String): WidgetLayer? {
    if (this.id == id) return this
    return childrenOf().firstNotNullOfOrNull { it.findById(id) }
}

fun WidgetLayer.childrenOf(): List<WidgetLayer> =
    when (this) {
        is WidgetLayer.OverlapGroup -> children
        is WidgetLayer.StackGroup -> children
        is WidgetLayer.KomponentLayer -> children
        is WidgetLayer.RepeatLayer -> children
        else -> emptyList()
    }

fun WidgetLayer.withChildren(next: List<WidgetLayer>): WidgetLayer =
    when (this) {
        is WidgetLayer.OverlapGroup -> copy(children = next)
        is WidgetLayer.StackGroup -> copy(children = next)
        is WidgetLayer.KomponentLayer -> copy(children = next)
        is WidgetLayer.RepeatLayer -> copy(children = next)
        else -> this
    }

fun WidgetLayer.isContainer(): Boolean =
    this is WidgetLayer.OverlapGroup || this is WidgetLayer.StackGroup || this is WidgetLayer.KomponentLayer || this is WidgetLayer.RepeatLayer

/** Returns a new tree with the layer matching [id] replaced by [transformFn]. */
fun WidgetLayer.replaceById(id: String, transformFn: (WidgetLayer) -> WidgetLayer): WidgetLayer {
    if (this.id == id) return transformFn(this)
    if (!isContainer()) return this
    val kids = childrenOf()
    var changed = false
    val mapped =
        kids.map { child ->
            val updated = child.replaceById(id, transformFn)
            if (updated !== child) changed = true
            updated
        }
    return if (changed) withChildren(mapped) else this
}

/** Removes the layer matching [id] anywhere below this container. */
fun WidgetLayer.removeById(id: String): WidgetLayer {
    if (!isContainer()) return this
    val kids = childrenOf()
    val filtered = kids.filterNot { it.id == id }.map { it.removeById(id) }
    return withChildren(filtered)
}

/** Appends [child] inside the container matching [parentId] (or this container if not found). */
fun WidgetLayer.addChildTo(parentId: String, child: WidgetLayer): WidgetLayer {
    if (this.id == parentId && isContainer()) return withChildren(childrenOf() + child)
    if (!isContainer()) return this
    return withChildren(childrenOf().map { it.addChildTo(parentId, child) })
}

/** Moves [layerId] by [delta] (-1 up / +1 down) within its parent container's child list. */
fun WidgetLayer.moveChild(layerId: String, delta: Int): WidgetLayer {
    if (!isContainer()) return this
    val kids = childrenOf()
    val idx = kids.indexOfFirst { it.id == layerId }
    if (idx >= 0) {
        val target = (idx + delta).coerceIn(0, kids.lastIndex)
        if (target == idx) return this
        val mut = kids.toMutableList()
        val item = mut.removeAt(idx)
        mut.add(target, item)
        return withChildren(mut)
    }
    return withChildren(kids.map { it.moveChild(layerId, delta) })
}

/** Deep-clones a layer subtree with fresh IDs. */
fun WidgetLayer.deepCloneWithNewIds(): WidgetLayer {
    val clonedKids = childrenOf().map { it.deepCloneWithNewIds() }
    return when (this) {
        is WidgetLayer.OverlapGroup -> copy(id = newLayerId("ov"), name = "$name Copy", children = clonedKids)
        is WidgetLayer.StackGroup -> copy(id = newLayerId("st"), name = "$name Copy", children = clonedKids)
        is WidgetLayer.TextLayer -> copy(id = newLayerId("tx"), name = "$name Copy")
        is WidgetLayer.ShapeLayer -> copy(id = newLayerId("sh"), name = "$name Copy")
        is WidgetLayer.ProgressLayer -> copy(id = newLayerId("pr"), name = "$name Copy")
        is WidgetLayer.ClockLayer -> copy(id = newLayerId("ck"), name = "$name Copy")
        is WidgetLayer.ChartLayer -> copy(id = newLayerId("ch"), name = "$name Copy")
        is WidgetLayer.IconLayer -> copy(id = newLayerId("ic"), name = "$name Copy")
        is WidgetLayer.ImageLayer -> copy(id = newLayerId("im"), name = "$name Copy")
        is WidgetLayer.KomponentLayer -> copy(id = newLayerId("kp"), name = "$name Copy", children = clonedKids)
        is WidgetLayer.CalendarLayer -> copy(id = newLayerId("cal"), name = "$name Copy")
        is WidgetLayer.PathLayer -> copy(id = newLayerId("pt"), name = "$name Copy")
        is WidgetLayer.RepeatLayer -> copy(id = newLayerId("rp"), name = "$name Copy", children = clonedKids)
        is WidgetLayer.HeatmapLayer -> copy(id = newLayerId("hm"), name = "$name Copy")
        is WidgetLayer.QrLayer -> copy(id = newLayerId("qr"), name = "$name Copy")
        is WidgetLayer.VisualizerLayer -> copy(id = newLayerId("vz"), name = "$name Copy")
        is WidgetLayer.ShaderLayer -> copy(id = newLayerId("shd"), name = "$name Copy")
        is WidgetLayer.ParticleLayer -> copy(id = newLayerId("ptc"), name = "$name Copy")
    }
}

data class FlattenedLayer(val layer: WidgetLayer, val depth: Int, val parentId: String?)

/** Flattens the layer tree with indentation depth for the Editor's Items list. */
fun WidgetLayer.flattenTree(depth: Int = 0, parentId: String? = null, out: MutableList<FlattenedLayer> = ArrayList()): List<FlattenedLayer> {
    out += FlattenedLayer(this, depth, parentId)
    for (child in childrenOf()) {
        child.flattenTree(depth + 1, id, out)
    }
    return out
}

/** Finds the parent container ID of [targetId], or null if root/not found. */
fun WidgetLayer.findParentId(targetId: String): String? {
    for (child in childrenOf()) {
        if (child.id == targetId) return id
        val deeper = child.findParentId(targetId)
        if (deeper != null) return deeper
    }
    return null
}

/** Counts total layers in this subtree (used for hostile-input caps). */
fun WidgetLayer.countLayers(): Int = 1 + childrenOf().sumOf { it.countLayers() }

/** Updates a document's global value by [name]. */
fun WidgetDocument.withGlobalValue(name: String, newValue: String): WidgetDocument =
    copy(globals = globals.map { g -> if (g.name.equals(name, ignoreCase = true)) g.copy(value = newValue) else g })
