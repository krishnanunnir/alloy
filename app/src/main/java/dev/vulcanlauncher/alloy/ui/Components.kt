package dev.vulcanlauncher.alloy.ui

import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.outlined.Delete
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.BoxWithConstraints
import android.os.Build
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Dock
import dev.vulcanlauncher.alloy.ui.theme.EaseOutExpo
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.Ink
import dev.vulcanlauncher.alloy.ui.theme.Line
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import dev.vulcanlauncher.alloy.ui.theme.Muted
import dev.vulcanlauncher.alloy.ui.theme.ProvideWhite
import dev.vulcanlauncher.alloy.ui.theme.Soft
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** The current text color, quieter: secondary lines on a field or on white. */
@Composable
internal fun quiet(): Color = LocalContentColor.current.copy(alpha = 0.74f)

/** Content never runs wider than this on a tablet or in landscape. */
internal val MaxContent = 560.dp

internal fun Modifier.capWidth(): Modifier = this.widthIn(max = MaxContent).fillMaxWidth()

// ---------- Buttons ----------

/** The one primary action: a 60dp ink pill with field-colored text. */
@Composable
internal fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val ink = LocalContentColor.current
    val text = if (ink == Ink) Ground else LocalField.current.field
    Row(
        modifier.heightIn(min = 60.dp).clip(CircleShape).background(if (enabled) ink else ink.copy(alpha = 0.35f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = text, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, style = AlloyType.Button, color = text, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A secondary action: a 2.5dp outline in the current ink. [wheel] adds a palette's color wheel before the label. */
@Composable
internal fun SecondaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, wheel: String? = null, icon: ImageVector? = null) {
    val ink = LocalContentColor.current
    Row(
        modifier.heightIn(min = 60.dp).clip(CircleShape).border(2.5.dp, ink, CircleShape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (wheel != null) {
            PaletteWheel(wheel, 26.dp)
            Spacer(Modifier.width(10.dp))
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = AlloyType.Button, color = ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A quiet text action with a 48dp touch target. */
@Composable
internal fun TextAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalContentColor.current, icon: ImageVector? = null) {
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, style = AlloyType.Action, color = color, maxLines = 1, softWrap = false)
    }
}

/** A small 44dp pill for a row's own action; its touch target is 48dp. */
@Composable
internal fun MiniButton(label: String, onClick: () -> Unit, primary: Boolean = true) {
    val ink = LocalContentColor.current
    Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.height(44.dp).clip(CircleShape).then(if (primary) Modifier.background(ink) else Modifier.border(2.dp, ink, CircleShape)).padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = AlloyType.Action, color = if (!primary) ink else if (ink == Ink) Ground else LocalField.current.field, maxLines = 1) }
    }
}

/** A round 48dp icon button. */
@Composable
internal fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Box(modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun BackAction(onBack: () -> Unit, modifier: Modifier = Modifier) = IconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack, modifier)

@Composable
internal fun CloseAction(onClose: () -> Unit, modifier: Modifier = Modifier) = IconAction(Icons.Outlined.Close, "Close", onClose, modifier)

// ---------- Palettes ----------

/** A palette's first four colors as quadrants of a circle. */
@Composable
internal fun PaletteWheel(name: String, size: Dp, modifier: Modifier = Modifier) {
    // Default (app colors) draws four real app colors, so it doesn't read as a palette.
    val colors = remember(name) {
        if (name == APP_COLORS) DEFAULT_SWATCH_APPS.map { hex(ThemeCodec.defaultAppColor(it)) } else paletteDots(name, 4).ifEmpty { listOf(Soft) }
    }
    Canvas(modifier.size(size).clip(CircleShape)) {
        colors.forEachIndexed { i, c -> drawArc(c, 270f + i * (360f / colors.size), 360f / colors.size, useCenter = true) }
    }
}

/** One palette to pick: a 52dp wheel, ringed when on, and its name. [ring] is the color behind the ring's gap. */
@Composable
internal fun PaletteSwatch(name: String, selected: Boolean, ring: Color, onClick: () -> Unit) {
    val ink = LocalContentColor.current
    Column(
        Modifier.width(68.dp).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).then(if (selected) Modifier.border(3.dp, ink, CircleShape) else Modifier).padding(6.dp)
                .then(if (selected) Modifier.border(3.dp, ring, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) { PaletteWheel(name, 52.dp) }
        Text(name.ifEmpty { "Default" }, style = AlloyType.Label, color = if (selected) ink else quiet(), maxLines = 2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Default, then every palette Alloy has (or [names]) in one scrolling row. */
@Composable
internal fun PaletteRow(selected: String?, ring: Color, modifier: Modifier = Modifier, names: List<String> = remember { listOf(APP_COLORS) + ThemeCodec.palettes.keys }, onPick: (String) -> Unit) {
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)) {
        items(names, key = { it }) { n -> PaletteSwatch(n, n == selected, ring) { onPick(n) } }
    }
}

// ---------- Choices ----------

/** A 40dp chip on soft ground; ink when on. */
@Composable
internal fun Chip(label: String, selected: Boolean, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            Modifier.height(40.dp).clip(CircleShape).background(if (selected) Ink else Soft).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(8.dp))
            }
            Text(label, style = AlloyType.Action, color = if (selected) Ground else Ink, maxLines = 1)
        }
    }
}

@Composable
internal fun ChipRow(modifier: Modifier = Modifier, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), content = content)
}

/** Text tabs: muted, the selected one in ink with a 4dp bar under it. */
@Composable
internal fun TextTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val ink = LocalContentColor.current
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val c by animateColorAsState(if (on) ink else quiet(), tween(180), label = "tab")
            Box(
                Modifier.heightIn(min = 48.dp).selectable(on, role = Role.Tab) { onSelect(i) }.drawBehind {
                    if (on) drawRoundRect(ink, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 10.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 4.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()))
                },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = AlloyType.Tab, color = c, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp)) }
        }
    }
}

/** A row of equal segments, for two or three choices (12 h / 24 h). */
@Composable
internal fun Segments(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(CircleShape).background(Soft).padding(4.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (on) Ink else Color.Transparent).selectable(on, role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = AlloyType.Action, color = if (on) Ground else Ink, maxLines = 1) }
        }
    }
}

// ---------- Rows and headings ----------

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = AlloyType.Heading2, modifier = modifier.padding(top = 28.dp, bottom = 6.dp).semantics { heading() })
}


/** Lets a [ListRow] be swiped to show Delete. The caller keeps which row is [open]; tapping Delete is the confirmation. */
internal class SwipeDelete(val open: Boolean, val onOpen: (Boolean) -> Unit, val onDelete: () -> Unit)

/**
 * A list row: a 76×60 thumbnail, a bold name, a small line, and an optional state or action at the end, [inset] from
 * both sides. With [delete], a swipe toward the end brings a full-height Delete block in from the row's edge; the words
 * take the width that is left and the end action makes way.
 */
@Composable
internal fun ListRow(
    title: String,
    detail: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    inset: Dp = 0.dp,
    delete: SwipeDelete? = null,
    thumb: (@Composable BoxScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    // How far open: 0 closed, 1 with the whole block showing.
    val shown = remember { Animatable(if (delete?.open == true) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val settle = tween<Float>(240, easing = EaseOutExpo)
    LaunchedEffect(delete?.open) { shown.animateTo(if (delete?.open == true) 1f else 0f, settle) }
    val width = with(LocalDensity.current) { DELETE_WIDTH.toPx() }
    // rememberUpdatedState so a density/font-scale change never leaves a stale swipe width in the drag lambda.
    val currentWidth by rememberUpdatedState(width)
    val swipe = if (delete == null) Modifier else Modifier
        .draggable(
            rememberDraggableState { d -> scope.launch { shown.snapTo((shown.value + d / currentWidth).coerceIn(0f, 1f)) } },
            Orientation.Horizontal,
            reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
            onDragStopped = { v ->
                val show = if (abs(v) > 600f) v > 0 else shown.value > 0.5f
                delete.onOpen(show)
                shown.animateTo(if (show) 1f else 0f, settle)
            },
        )
        .semantics { customActions = listOf(CustomAccessibilityAction("Delete") { delete.onDelete(); true }) }
    val f = shown.value
    Box(modifier.fillMaxWidth().then(swipe)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 84.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(start = inset + (DELETE_WIDTH + 14.dp - inset).coerceAtLeast(0.dp) * f, end = inset, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (thumb != null) {
                Box(Modifier.size(76.dp, 60.dp).clip(RoundedCornerShape(14.dp)).background(LocalContentColor.current.copy(alpha = 0.08f)), contentAlignment = Alignment.Center, content = thumb)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = AlloyType.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!detail.isNullOrEmpty()) Text(detail, style = AlloyType.RowSmall, color = quiet(), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            if (trailing != null && f < 1f) {
                Row(
                    Modifier.graphicsLayer { alpha = 1f - f }.layout { m, c ->
                        val p = m.measure(c)
                        layout((p.width * (1f - f)).roundToInt(), p.height) { p.placeRelative(0, 0) }
                    }.padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = trailing,
                )
            }
        }
        if (delete != null && f > 0f) {
            Box(Modifier.matchParentSize()) { DeleteBlock(title, delete.onDelete, Modifier.fillMaxHeight().width(DELETE_WIDTH * f)) }
        }
    }
}

private val DELETE_WIDTH = 98.dp

/** Delete, in the look's ink: flat and square, like the plates in Starters. [modifier] sets how much of it shows. */
@Composable
private fun DeleteBlock(name: String, onDelete: () -> Unit, modifier: Modifier) {
    val field = LocalField.current
    Box(modifier.clipToBounds().background(field.ink).clickable(role = Role.Button, onClickLabel = "Delete $name", onClick = onDelete)) {
        Column(
            Modifier.fillMaxHeight().wrapContentWidth(Alignment.Start, unbounded = true).width(DELETE_WIDTH),
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, tint = field.field, modifier = Modifier.size(22.dp))
            Text("Delete", style = AlloyType.Label, color = field.field, maxLines = 1)
        }
    }
}

/** A state Android lets Alloy check ("Live now", "On Home", "Not placed"): green on white, ink on a field. */
@Composable
internal fun StateText(label: String, on: Boolean, onField: Boolean, modifier: Modifier = Modifier) {
    val color = when {
        !on -> quiet()
        onField -> LocalContentColor.current
        else -> dev.vulcanlauncher.alloy.ui.theme.Good
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (on) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, style = AlloyType.State, color = color, maxLines = 1)
    }
}

/** A look's or the user's name as the screen's title: wraps, never clips; long names step down a size. */
@Composable
internal fun ScreenTitle(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    val style = if (small || text.length > 22) AlloyType.TitleSmall else AlloyType.Title
    // "Blue hour · Clock" breaks after its dot, never before it.
    Text(text.replace(" · ", "\u00A0· "), style = style, modifier = modifier.semantics { heading() })
}

// ---------- Dashed gap ----------

/** A missing piece on a phone: a dashed ink outline on soft white, with its label where there is room or a plus. */
@Composable
internal fun Gap(
    label: String,
    radius: Dp,
    plus: Dp,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    labelCenterY: Dp? = null,
    showLabel: Boolean = true,
) {
    val ink = LocalContentColor.current
    val display = if (label.startsWith("Add ")) "+ " + label.removePrefix("Add ").replaceFirstChar { it.uppercase() } else label
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Color.White.copy(alpha = 0.62f))
            .drawBehind {
                val w = 3.dp.toPx() * (radius.value / 30f).coerceIn(0.4f, 1f)
                drawRoundRect(ink, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 2.2f))), cornerRadius = CornerRadius(radius.toPx()))
            }
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = label },
    ) {
        if (showLabel) {
            val withText = maxWidth >= 64.dp && maxHeight >= 26.dp * fontScale
            val content: @Composable () -> Unit = {
                if (withText) {
                    Text(
                        display,
                        style = AlloyType.Label,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                            .clearAndSetSemantics {},
                    )
                } else {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = ink, modifier = Modifier.size(plus))
                }
            }
            if (labelCenterY != null) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = (labelCenterY - 14.dp * fontScale).coerceAtLeast(0.dp))) { content() }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
            }
        }
    }
}

// ---------- Full screens and sheets ----------

/** Keeps scrolled content from showing behind the clock and status icons. */
@Composable
internal fun StatusBarCover(color: Color) = Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(color))

/** Keep the preview fixed while the controls scroll. A narrow window keeps its single scroll surface. */
@Composable
internal fun LookPanes(
    toolbar: @Composable () -> Unit,
    title: @Composable () -> Unit,
    preview: @Composable (Dp) -> Unit,
    content: @Composable (split: Boolean, titleAbove: Boolean) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val scale = LocalDensity.current.fontScale
        if (maxWidth < 600.dp || maxHeight < 480.dp || maxWidth < 440.dp * scale) {
            content(false, false)
            return@BoxWithConstraints
        }
        val titleAbove = maxHeight > maxWidth && maxHeight >= 760.dp * scale
        Column(Modifier.widthIn(max = 1120.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding().padding(horizontal = 16.dp)) {
            toolbar()
            if (titleAbove) {
                Spacer(Modifier.height(28.dp))
                title()
            }
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                BoxWithConstraints(
                    Modifier.weight(0.42f).fillMaxHeight().padding(horizontal = 12.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    preview(minOf(maxWidth, maxHeight * (360f / 780f), 300.dp))
                }
                Box(Modifier.weight(0.58f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    content(true, titleAbove)
                }
            }
        }
    }
}

/** The widest phone up to [max] that leaves [rest] of the height between the system bars for what goes with it, more with large text. */
@Composable
internal fun phoneWidth(max: Dp, rest: Dp): Dp {
    val d = LocalDensity.current
    val bars = WindowInsets.systemBars
    // Not screenHeightDp: Android 15 and later count the system bars in it, older versions don't.
    val height = with(d) { (LocalWindowInfo.current.containerSize.height - bars.getTop(d) - bars.getBottom(d)).toDp() }
    return ((height - rest * (1f + (d.fontScale - 1f) * 0.5f)) * (360f / 780f)).coerceIn(minOf(124.dp, max), max)
}

/**
 * A full screen over the app, with predictive back: the screen shrinks a little as the gesture pulls, then [onBack].
 * Touches and TalkBack stop at it; the caller hides what is under it from TalkBack.
 */
@Composable
internal fun FullScreen(onBack: () -> Unit, background: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    var progress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { events ->
        try {
            events.collect { progress = it.progress }
            onBack()
        } catch (e: CancellationException) {
            throw e
        } finally {
            progress = 0f
        }
    }
    Box(
        modifier.fillMaxSize()
            .graphicsLayer {
                val s = 1f - 0.08f * progress
                scaleX = s
                scaleY = s
                shape = RoundedCornerShape(32.dp * progress)
                clip = progress > 0f
            }
            .background(background)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        content = content,
    )
}

/** Sets the status & navigation bar icons dark (on a light field or white) or light (on dark surfaces/camera) while shown. */
@Composable
internal fun StatusBarIcons(dark: Boolean) {
    val view = LocalView.current
    androidx.compose.runtime.DisposableEffect(dark) {
        val window = (view.context as? android.app.Activity)?.window
        val c = window?.let { WindowCompat.getInsetsController(it, view) }
        val beforeStatus = c?.isAppearanceLightStatusBars
        val beforeNav = c?.isAppearanceLightNavigationBars
        c?.isAppearanceLightStatusBars = dark
        c?.isAppearanceLightNavigationBars = dark
        onDispose {
            if (beforeStatus != null) c.isAppearanceLightStatusBars = beforeStatus
            if (beforeNav != null) c.isAppearanceLightNavigationBars = beforeNav
        }
    }
}

/** A white bottom sheet. [content] gets `close`, which slides the sheet away before dismissing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlloySheet(
    onDismiss: () -> Unit,
    statusMessage: String? = null,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        containerColor = Ground,
        contentColor = Ink,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(40.dp, 4.dp).clip(CircleShape).background(Line)) },
        // The sheet pads by the real navigation bar itself (below), so 3-button navigation never covers its last row.
        contentWindowInsets = { WindowInsets(0) },
    ) {
        ClearSheetNavBar()
        ProvideWhite {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(start = 22.dp, end = 22.dp, bottom = 28.dp)) {
                if (!statusMessage.isNullOrBlank()) {
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(Dock).padding(horizontal = 14.dp, vertical = 10.dp),
                    ) { Text(statusMessage, style = AlloyType.Small, color = Color.White) }
                }
                content(close)
            }
        }
    }
}

/**
 * A bottom sheet lives in its own window, and Android lays a translucent light bar behind 3-button navigation in it
 * (navigation bar contrast). Turning it off lets the sheet run to the bottom edge. Call from inside the sheet.
 */
@Composable
internal fun ClearSheetNavBar() {
    val view = LocalView.current
    SideEffect {
        if (Build.VERSION.SDK_INT >= 29) {
            var p = view.parent
            while (p != null && p !is DialogWindowProvider) p = p.parent
            (p as? DialogWindowProvider)?.window?.isNavigationBarContrastEnforced = false
        }
    }
}

/** The white tray that sits under a field: rounded top, 26dp padding. */
@Composable
internal fun Tray(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ProvideWhite {
        Column(modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Ground).navigationBarsPadding().padding(top = 26.dp, bottom = 28.dp), content = content)
    }
}

internal val MutedText = Muted
internal val LineColor = Line
