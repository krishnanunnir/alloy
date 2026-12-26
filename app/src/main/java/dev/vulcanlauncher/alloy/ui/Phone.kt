package dev.vulcanlauncher.alloy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.EaseOutExpo

internal val LOOK_GLYPHS = listOf("instagram", "spotify", "gmail", "github", "google_phone", "google_messages", "firefox", "telegram")

// Live wallpapers that draw their own clock or text up top: widgets start below it (fraction of phone height, per the approved mock). Mirrors WALL_CONTENT_TOP in src/studio/components/LookMode.tsx.
private val WALL_CONTENT_TOP = mapOf("solstice_wallpaper" to 0.33f, "strata_wallpaper" to 0.37f, "aurora_veil_wallpaper" to 0.48f)

/** What a phone's wallpaper is. */
internal sealed interface PhoneWall {
    data class Live(val doc: WidgetDocument) : PhoneWall

    data class Still(val theme: AlloyTheme) : PhoneWall

    /** A downloaded picture Alloy doesn't keep a copy of: a wash of its look's palette stands in. */
    data class Picture(val palette: String) : PhoneWall

    data object None : PhoneWall
}

/** One piece on a phone; [present] false draws a dashed gap when [onAdd] or the phone shows gaps. */
internal class PhonePiece(val present: Boolean, val label: String, val onAdd: (() -> Unit)?)

internal class PhoneWidget(val doc: WidgetDocument?, val piece: PhonePiece)

/** Everything a phone shows, from real state or from a look. */
internal data class PhoneSpec(
    val wall: PhoneWall,
    val wallPiece: PhonePiece,
    val top: Float,
    val widgets: List<PhoneWidget>,
    val icons: AlloyTheme?,
    val iconsPiece: PhonePiece?,
    /** Draw missing pieces as gaps; false leaves them out (setup's empty phone). */
    val gaps: Boolean,
)

internal fun wallTop(look: AlloyLook?): Float =
    (look?.wallpaper as? LookWallpaper.Preset)?.let { WALL_CONTENT_TOP[it.id] } ?: 0.15f

/** A look's phone with every piece in place (Starters, a look's pager). */
internal fun lookSpec(look: AlloyLook, r: ResolvedLook): PhoneSpec {
    val all = PhonePiece(true, "", null)
    val wall = r.wallpaper?.let { PhoneWall.Live(it) }
        ?: when (look.wallpaper) {
            is LookWallpaper.Still -> PhoneWall.Still(r.theme)
            is LookWallpaper.Picture -> PhoneWall.Picture(look.palette)
            else -> PhoneWall.None
        }
    return PhoneSpec(wall, all, wallTop(look), r.widgets.map { PhoneWidget(it, all) }, r.theme.takeIf { look.icons != null }, all.takeIf { look.icons != null }, gaps = false)
}

/**
 * A phone [width] wide (inner coordinates 360×780, as in the mock), drawn from [spec]. A piece that turns present
 * lands: widgets and icons drop in, the wallpaper wipes up. Only fades with Remove animations.
 */
@Composable
internal fun Phone(spec: PhoneSpec, width: Dp, ctx: FormulaContext, vm: AlloyViewModel, tvm: ThemeViewModel, modifier: Modifier = Modifier, description: String? = null) {
    val ink = LocalContentColor.current
    val u = width / 360f
    val shape = RoundedCornerShape(width * 0.125f)
    val inner = RoundedCornerShape(width * 0.11f)
    Box(
        modifier.width(width).aspectRatio(360f / 780f).clip(shape).background(ink).padding(width * 0.017f).clip(inner)
            .background(lerp(LocalField.current.field, Color.White, 0.5f))
            .semantics(mergeDescendants = false) {
                isTraversalGroup = true
                if (description != null) contentDescription = description
            },
    ) {
        // Wallpaper.
        Landing(spec.wallPiece.present, wipe = true, Modifier.fillMaxSize()) {
            when (val w = spec.wall) {
                is PhoneWall.Live -> WidgetPicture(w.doc, ctx, vm, Modifier.fillMaxSize().clearAndSetSemantics {}, contentScale = ContentScale.Crop)
                is PhoneWall.Still -> {
                    val px = with(LocalDensity.current) { width.roundToPx() }.coerceIn(80, 720)
                    StillPicture(w.theme, tvm, px, px * 13 / 6, Modifier.fillMaxSize())
                }
                is PhoneWall.Picture -> {
                    val colors = paletteDots(w.palette, 4).takeIf { it.size >= 2 } ?: listOf(Color.White, Color.LightGray)
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)).background(Color.White.copy(alpha = 0.25f)))
                }
                PhoneWall.None -> {}
            }
        }
        if (!spec.wallPiece.present && spec.gaps && spec.wall != PhoneWall.None) {
            Gap(spec.wallPiece.label, width * 0.08f, 46.dp * (u.value).coerceIn(0.5f, 1f), Modifier.fillMaxSize().padding(u * 12), spec.wallPiece.onAdd)
        }

        // Widgets, from the top: full-width ones on their own row, 2-cell ones in pairs.
        val rows = remember(spec.widgets) { widgetRows(spec.widgets) }
        val (top, side) = remember(rows, spec.top, spec.icons) { fitWidgets(rows.map(::rowHeight), spec.top * 780f, if (spec.icons != null) 640f else 750f) }
        Column(Modifier.fillMaxWidth().padding(start = u * side, end = u * side, top = u * top), verticalArrangement = Arrangement.spacedBy(u * 18)) {
            for (row in rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u * 18)) {
                    for (w in row) {
                        val m = if (row.size == 1 && !isHalf(w)) Modifier.fillMaxWidth() else Modifier.weight(1f)
                        val aspect = w.doc?.let(::docAspect) ?: if (isHalf(w)) 1f else 318f / 150f
                        Box(m.aspectRatio(aspect.coerceIn(0.5f, 6f))) {
                            if (w.doc != null) {
                                Landing(w.piece.present, wipe = false, Modifier.fillMaxSize()) {
                                    WidgetPicture(w.doc, ctx, vm, Modifier.fillMaxSize().clearAndSetSemantics {})
                                }
                            }
                            if (!w.piece.present && spec.gaps) Gap(w.piece.label, u * 30, u * 46, Modifier.fillMaxSize(), w.piece.onAdd)
                        }
                    }
                    if (row.size == 1 && isHalf(row[0])) Box(Modifier.weight(1f))
                }
            }
        }

        // The icon row.
        val icons = spec.icons
        val ip = spec.iconsPiece
        if (icons != null && ip != null) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = u * 25, end = u * 25, bottom = u * 50).height(u * 66)) {
                Landing(ip.present, wipe = false, Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LOOK_GLYPHS.take(4).forEach { ThemedIcon(icons, it, tvm, u * 66) }
                    }
                }
                if (!ip.present && spec.gaps) Gap(ip.label, u * 22, u * 40, Modifier.fillMaxSize(), ip.onAdd)
            }
        }
    }
}

private fun isHalf(w: PhoneWidget) = w.doc?.let { cellSpan(it) <= 2 } ?: false

/** A row's height in the phone's 360-wide units. */
private fun rowHeight(row: List<PhoneWidget>): Float {
    val half = isHalf(row[0])
    return row.maxOf { w -> (if (half) 150f else 318f) / (w.doc?.let(::docAspect) ?: (318f / 150f)).coerceIn(0.5f, 6f) }
}

/** Where widgets start and their side margin so [heights] end above [floor]: move them up first, then narrow them. */
internal fun fitWidgets(heights: List<Float>, top: Float, floor: Float): Pair<Float, Float> {
    val need = heights.sum() + 18f * (heights.size - 1).coerceAtLeast(0)
    if (top + need <= floor) return top to 21f
    val scale = ((floor - 50f) / need).coerceAtMost(1f)
    return (floor - need * scale).coerceAtLeast(50f) to 21f + 318f * (1f - scale) / 2f
}

private fun widgetRows(ws: List<PhoneWidget>): List<List<PhoneWidget>> {
    val rows = mutableListOf<MutableList<PhoneWidget>>()
    for (w in ws) {
        val last = rows.lastOrNull()
        if (isHalf(w) && last != null && last.size == 1 && isHalf(last[0])) last += w else rows += mutableListOf(w)
    }
    return rows
}

/** Shows [content] once [present]; the moment it turns present it lands (or, for a wallpaper, wipes up from the bottom). */
@Composable
private fun Landing(present: Boolean, wipe: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val reduce = rememberReducedMotion()
    val p = remember { Animatable(if (present) 1f else 0f) }
    LaunchedEffect(present) {
        if (present) p.animateTo(1f, tween(if (reduce) 250 else if (wipe) 900 else 700, easing = EaseOutExpo)) else p.snapTo(0f)
    }
    if (!present && p.value == 0f) return
    Box(
        modifier
            .graphicsLayer {
                val v = p.value
                alpha = if (wipe && !reduce) 1f else v
                if (!reduce && !wipe) {
                    val s = 1.35f - 0.35f * v
                    scaleX = s
                    scaleY = s
                    translationY = -24.dp.toPx() * (1f - v)
                }
            }
            .then(
                if (wipe && !reduce) {
                    Modifier.drawWithContent { clipRect(top = size.height * (1f - p.value)) { this@drawWithContent.drawContent() } }
                } else {
                    Modifier
                },
            ),
    ) { content() }
}

/** A piece's small picture for a list row's 76×60 thumbnail. */
@Composable
internal fun PieceThumb(kind: RowKind, doc: WidgetDocument?, theme: AlloyTheme, ctx: FormulaContext, vm: AlloyViewModel, tvm: ThemeViewModel) {
    when (kind) {
        RowKind.LIVE_WALLPAPER -> doc?.let { WidgetPicture(it, ctx, vm, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        RowKind.STILL -> StillPicture(theme, tvm, 228, 180, Modifier.fillMaxSize())
        RowKind.PICTURE -> Box(Modifier.fillMaxSize().background(Brush.linearGradient(paletteDots(theme.palette, 4).ifEmpty { listOf(Color.White, Color.LightGray) })))
        RowKind.WIDGET -> doc?.let { WidgetPicture(it, ctx, vm, Modifier.padding(6.dp).fillMaxSize()) }
        RowKind.ICONS -> Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LOOK_GLYPHS.take(2).forEach { ThemedIcon(theme, it, tvm, 28.dp) }
        }
    }
}
