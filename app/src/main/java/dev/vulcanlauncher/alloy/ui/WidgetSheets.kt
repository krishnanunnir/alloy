package dev.vulcanlauncher.alloy.ui

import android.animation.ValueAnimator
import android.appwidget.AppWidgetManager
import android.os.Build
import android.util.LruCache
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.alloy.data.PlacedWidgetBinding
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.render.RenderResult
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperLine
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloyGreen
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutlineSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val AlloyGreenSoft = Color(0xFFE4F0E6)
// Copper text on copper-soft needs this darker shade for 4.5:1 contrast.
internal val AlloyCopperText = Color(0xFFA44414)
internal val AlloyRemove = Color(0xFFA5290F)

private val QUICK_SWATCHES =
    listOf("#2563EB", "#E8721C", "#121417", "#16A34A", "#DC2626", "#7C3AED", "#D97706", "#0D9488", "#FFFFFF")

// The sunset wall a widget sits on in a preview, and the dark one for light widgets.
private val WallLight = Brush.verticalGradient(0f to Color(0xFFF8E3C8), 0.52f to Color(0xFFEDB88A), 1f to Color(0xFFC9774A))
private val WallDark = Brush.verticalGradient(listOf(Color(0xFF3A2C22), Color(0xFF15100C)))

/** Launcher grid cells for a dp size, the way widget pickers label them ("4×2"). Approximate: ~82dp per cell. */
internal fun gridLabel(doc: WidgetDocument): String {
    if (doc.kind == DocumentKind.WALLPAPER) return "Wallpaper"
    fun cells(dp: Float) = (dp / 82f).roundToInt().coerceIn(1, 6)
    return "${cells(doc.designWidthDp)}×${cells(doc.designHeightDp)}"
}

/** What a widget shows, in a couple of plain words ("clock", "weather"). */
internal fun features(doc: WidgetDocument): List<String> {
    val d = FormulaAnalyzer.analyze(doc)
    return buildList {
        if (d.needsTime) add("clock")
        if (d.needsWeather) add("weather")
        if (d.needsMedia) add("music")
        if (d.needsCalendar) add("calendar")
        if (d.needsBattery) add("battery")
        if (d.needsAqi) add("air quality")
        if (d.apiNames.isNotEmpty() || d.rssUrls.isNotEmpty() || d.jsonUrls.isNotEmpty()) add("web data")
    }.take(2)
}

/** "4×2 · Clock and weather" */
internal fun sizeLine(doc: WidgetDocument, grid: String = gridLabel(doc)): String {
    val f = features(doc).joinToString(" and ").replaceFirstChar { it.uppercase() }
    return listOf(grid, f).filter { it.isNotEmpty() }.joinToString(" · ")
}

/**
 * The cells a widget on Home sits in: the slot it was pinned through (VulcanWidget4x2 is 4×2). Its size in dp can't
 * tell, since each launcher sizes its cells differently: Pixel's 2-row slot reports ~240dp, which reads as "×3".
 * shortcut: shows the slot, not a later resize on Home; upgrade if launchers ever report cell spans.
 */
@Composable
internal fun placedGridLabel(doc: WidgetDocument, appWidgetId: Int?): String {
    val ctx = LocalContext.current
    return remember(doc, appWidgetId) {
        val info = appWidgetId?.let { AppWidgetManager.getInstance(ctx).getAppWidgetInfo(it) }
        if (Build.VERSION.SDK_INT >= 31 && info != null && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            "${info.targetCellWidth}×${info.targetCellHeight}"
        } else {
            gridLabel(doc)
        }
    }
}

/** A widget's render plus what the app draws around it. */
internal class Rendered(val result: RenderResult, val look: WidgetLook)

// One look per widget version, so the shadow colour and blurs are not redone when only the clock or data changes.
private val looks = LruCache<String, WidgetLook>(48)

/** Renders [doc] off the main thread; null until the first frame is ready. */
@Composable
internal fun rememberRender(doc: WidgetDocument, ctx: FormulaContext, vm: AlloyViewModel): Rendered? {
    val density = LocalDensity.current.density.coerceIn(1.5f, 2.5f)
    val result by produceState<Rendered?>(null, doc, ctx, density) {
        val screens = doc.screenCount.coerceAtLeast(1)
        val c =
            if (doc.kind == DocumentKind.WALLPAPER || screens > 1) {
                val idx = doc.defaultScreen.coerceIn(1, screens)
                ctx.copy(isWallpaper = doc.kind == DocumentKind.WALLPAPER, screenCount = screens, screenIndex = idx, scrollX = if (screens > 1) (idx - 1f) / (screens - 1f) else 0.5f)
            } else {
                ctx
            }
        value =
            withContext(Dispatchers.Default) {
                val r =
                    CanvasRenderer.renderToBitmap(
                        doc = doc,
                        ctx = c,
                        widthDp = doc.designWidthDp,
                        heightDp = doc.designHeightDp,
                        density = density,
                        imageResolver = { k -> vm.loadAssetBitmap(k) },
                        fontResolver = { k -> vm.loadCustomFont(k) },
                    )
                val key = "${doc.id}:${doc.hashCode()}"
                val look = looks.get(key) ?: widgetLook(r.bitmap, doc.designWidthDp, doc.designHeightDp).also { looks.put(key, it) }
                Rendered(r, look)
            }
    }
    return result
}

/** The widget at its own aspect ratio. With [onDocChange], taps run its buttons the way they would on Home. */
@Composable
internal fun WidgetPicture(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    shape: Shape? = null,
    shadow: ((WidgetLook) -> Color)? = null,
    onDocChange: ((WidgetDocument) -> Unit)? = null,
) = RenderedPicture(doc, rememberRender(doc, ctx, vm), vm, modifier, contentScale, shape, shadow, onDocChange)

/** [WidgetPicture] for a render the caller already holds. [shadow] picks the colour of the soft shadow under it. */
@Composable
internal fun RenderedPicture(
    doc: WidgetDocument,
    rendered: Rendered?,
    vm: AlloyViewModel,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    shape: Shape? = null,
    shadow: ((WidgetLook) -> Color)? = null,
    onDocChange: ((WidgetDocument) -> Unit)? = null,
) {
    val r = rendered?.result
    val tap =
        if (onDocChange != null && r != null && r.touchZones.isNotEmpty()) {
            Modifier.pointerInput(r, doc) {
                detectTapGestures { o ->
                    val x = o.x / size.width.coerceAtLeast(1) * r.widthDp
                    val y = o.y / size.height.coerceAtLeast(1) * r.heightDp
                    r.touchZones.firstOrNull { z -> x in z.rectDp.left..z.rectDp.right && y in z.rectDp.top..z.rectDp.bottom }
                        ?.let { vm.testTouchAction(doc, it.touch, onDocChange) }
                }
            }
        } else {
            Modifier
        }
    val cast =
        if (shadow != null && rendered != null) {
            Modifier.drawBehind {
                // The silhouette mask is in widget dp with a margin; stretch it over the picture and drop it a little.
                val kx = size.width / rendered.result.widthDp
                val ky = size.height / rendered.result.heightDp
                drawImage(
                    rendered.look.shadow,
                    dstOffset = IntOffset((-SHADOW_MARGIN_DP * kx).roundToInt(), (-SHADOW_MARGIN_DP * ky + 14.dp.toPx()).roundToInt()),
                    dstSize = IntSize(((rendered.result.widthDp + 2 * SHADOW_MARGIN_DP) * kx).roundToInt(), ((rendered.result.heightDp + 2 * SHADOW_MARGIN_DP) * ky).roundToInt()),
                    colorFilter = ColorFilter.tint(shadow(rendered.look), BlendMode.SrcIn),
                )
            }
        } else {
            Modifier
        }
    Box(modifier.then(cast).then(if (shape != null) Modifier.clip(shape) else Modifier).then(tap)) {
        if (r != null) Image(r.bitmap.asImageBitmap(), contentDescription = doc.name, contentScale = contentScale, modifier = Modifier.fillMaxSize())
    }
}

private val Saturate = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.3f) })

// Light from above on the stage, darker at its foot (mock: .amb::after).
private val StageSheen = Brush.verticalGradient(0f to Color(0x33FCF9F2), 0.45f to Color(0x00FCF9F2), 1f to Color(0x291D1814))
private val StageShadow = Color(0x6B0F0A1E)

/** The widget's own picture, enlarged and blurred, filling this area: the backdrop of a stage or thumbnail. */
private fun DrawScope.drawBackdrop(rendered: Rendered, widthFactor: Float) {
    // Cover the area whatever the widget's shape, so a 4×1 strip still reaches the stage's top and bottom.
    val aspect = rendered.result.widthDp / rendered.result.heightDp.coerceAtLeast(1f)
    val bw = maxOf(size.width, size.height * aspect) * widthFactor
    val bh = bw / aspect
    drawImage(
        rendered.look.backdrop,
        dstOffset = IntOffset(((size.width - bw) / 2).roundToInt(), ((size.height - bh) / 2).roundToInt()),
        dstSize = IntSize(bw.roundToInt(), bh.roundToInt()),
        colorFilter = Saturate,
    )
}

/**
 * A widget on its stage: its own picture blurred behind it, sized to fit, with optional controls laid over it.
 * [dark] lays the slag wall over that backdrop, to check the widget against a dark wallpaper.
 * In a sheet, the picture rises in as the sheet opens and sinks back as it closes.
 */
@Composable
internal fun Stage(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    height: Dp,
    dark: Boolean = false,
    topRoom: Dp = 20.dp,
    onDocChange: ((WidgetDocument) -> Unit)? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val r = rememberRender(doc, ctx, vm)
    val reduce = rememberReducedMotion()
    val p by animateFloatAsState(if (LocalSheetEntered.current) 1f else 0f, tween(250, easing = LinearOutSlowInEasing), label = "lift")
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .drawBehind {
                    drawRect(AlloySurfaceTint)
                    if (r != null) drawBackdrop(r, 1.95f)
                    if (dark) drawRect(WallDark, alpha = 0.88f)
                    drawRect(StageSheen)
                }
                .border(1.dp, AlloyInk.copy(alpha = 0.06f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = topRoom, bottom = 20.dp), contentAlignment = Alignment.Center) {
            RenderedPicture(
                doc,
                r,
                vm,
                Modifier
                    .aspectRatio(doc.designWidthDp / doc.designHeightDp.coerceAtLeast(1f))
                    .graphicsLayer {
                        alpha = p
                        if (!reduce) {
                            val s = 0.84f + 0.16f * p
                            scaleX = s
                            scaleY = s
                            translationY = (1f - p) * 48.dp.toPx()
                        }
                    },
                shadow = { StageShadow },
                onDocChange = onDocChange,
            )
        }
        overlay()
    }
}

/** True while a sheet is open; false as it starts to close. Lets the stage play its lift both ways. */
internal val LocalSheetEntered = compositionLocalOf { true }

/** The system "Remove animations" setting: motion becomes plain fades. */
@Composable
internal fun rememberReducedMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

/** A bottom sheet in the app's style. [content] gets `close`, which slides the sheet away before dismissing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlloySheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val close: () -> Unit = {
        entered = false
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AlloySurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(36.dp, 4.dp).clip(CircleShape).background(AlloyOutline)) },
        // The sheet pads by the real navigation bar itself (below), so 3-button navigation never covers its last row.
        contentWindowInsets = { WindowInsets(0) },
    ) {
        ClearSheetNavBar()
        CompositionLocalProvider(LocalSheetEntered provides entered) {
            ProvideTextStyle(LocalTextStyle.current.copy(letterSpacing = 0.sp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                ) { content(close) }
            }
        }
    }
}

/**
 * A bottom sheet lives in its own window, and Android lays a translucent light bar behind 3-button navigation in it
 * (navigation bar contrast). That bar sat on top of the scrim and the sheet; turning it off lets both run to the
 * bottom edge. Call from inside the sheet's content.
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

@Composable
private fun SheetHeader(title: String, subtitle: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AlloyType.SheetTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(subtitle, style = AlloyType.Meta, modifier = Modifier.padding(top = 6.dp))
        }
        Surface(onClick = onClose, shape = CircleShape, color = AlloySurfaceTint, modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = AlloyInk, modifier = Modifier.size(18.dp)) }
        }
    }
}

private val CopperFace = Brush.verticalGradient(listOf(Color(0xFFC95D21), Color(0xFFA84413)))
// The face's top colour lit by rgba(255,214,170,.5): the 1dp cast edge along the top.
private val CopperEdge = Color(0xFFE4995F)
private val CopperShadow = Color(0xFFA84413)

/** Cast-copper finish for primary buttons: vertical gradient, lighter top edge, warm shadow (neutral below API 28). */
internal fun Modifier.copperFinish(shape: Shape = CircleShape): Modifier =
    shadow(10.dp, shape, ambientColor = CopperShadow, spotColor = CopperShadow)
        .clip(shape)
        .drawBehind {
            drawRect(CopperEdge)
            translate(top = 1.dp.toPx()) { drawRect(CopperFace) }
        }

@Composable
internal fun CopperButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(56.dp).copperFinish().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, style = AlloyType.Button, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Missing-token warning, with one tap to the API vault prefilled from the widget's blueprint. */
@Composable
private fun NeedsToken(doc: WidgetDocument, missing: List<String>, onOpenApiVault: (ApiBlueprint) -> Unit) {
    if (missing.isEmpty()) return
    val first = missing.first()
    val blueprint = doc.apiSpecs.firstOrNull { it.id.equals(first, true) } ?: ApiBlueprint(id = first, name = first)
    Surface(shape = RoundedCornerShape(16.dp), color = AlloyCopperSoft, border = BorderStroke(1.dp, AlloyCopperLine), modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Needs a token", style = AlloyType.Pill, color = AlloyCopperText)
                Text("Connect ${missing.joinToString(", ")} to fill this widget. Tokens stay on this phone.", style = AlloyType.Small, color = AlloyInk, modifier = Modifier.padding(top = 2.dp))
            }
            Button(
                onClick = { onOpenApiVault(blueprint) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) { Text("Connect", style = AlloyType.Pill) }
        }
    }
}

private fun missingApis(doc: WidgetDocument, connectedApiIds: Set<String>) = FormulaAnalyzer.analyze(doc).apiNames.filterNot { it in connectedApiIds }

/** A widget you could add: picture, one sentence, one button. Also used for a scanned or opened link. */
@Composable
internal fun GallerySheet(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    primaryLabel: String,
    fromLink: Boolean,
    connectedApiIds: Set<String>,
    onPrimary: () -> Unit,
    onOpenApiVault: (ApiBlueprint) -> Unit,
    onDismiss: () -> Unit,
) {
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    AlloySheet(onDismiss) { close ->
        SheetHeader(doc.name, sizeLine(doc), close)
        Spacer(Modifier.height(16.dp))
        Stage(doc, ctx, vm, if (doc.kind == DocumentKind.WALLPAPER) 340.dp else 224.dp)
        if (doc.description.isNotBlank()) {
            Text(doc.description, style = AlloyType.Body, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp))
        }
        NeedsToken(doc, remember(deps, connectedApiIds) { deps.apiNames.filterNot { it in connectedApiIds } }, onOpenApiVault)
        // A widget from someone else must say before it is added that it will read the user's saved connections.
        val shared = remember(deps, connectedApiIds) { deps.apiNames.filter { it in connectedApiIds } }
        if (fromLink && shared.isNotEmpty()) {
            Text(
                "Adding this widget lets it use your saved connection(s): ${shared.joinToString(", ")}.",
                style = AlloyType.Small,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp),
            )
        }
        CopperButton(primaryLabel, if (doc.kind == DocumentKind.WALLPAPER) null else Icons.Outlined.Add, onPrimary, Modifier.padding(top = 18.dp))
    }
}

/** After a confirmed pin: where the widget went and the two next steps. */
@Composable
internal fun AddedSheet(
    binding: PlacedWidgetBinding,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    onGoHome: () -> Unit,
    onMakeItYours: () -> Unit,
    onDismiss: () -> Unit,
) {
    val doc = binding.document
    AlloySheet(onDismiss) {
        Stage(doc, ctx, vm, 200.dp) {
            Surface(shape = CircleShape, color = AlloySurface, shadowElevation = 3.dp, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Row(Modifier.height(30.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = AlloyGreen, modifier = Modifier.size(16.dp))
                    Text("On Home", style = AlloyType.Status)
                }
            }
            Sparks()
        }
        Text("${doc.name} is on your Home screen", style = AlloyType.AddedTitle, modifier = Modifier.padding(top = 18.dp))
        Text("It is in My widgets now. Change it there any time.", style = AlloyType.Body, modifier = Modifier.padding(top = 8.dp))
        CopperButton("Go to Home", Icons.Outlined.Home, onGoHome, Modifier.padding(top = 18.dp))
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(48.dp).clip(CircleShape).clickable(onClick = onMakeItYours), contentAlignment = Alignment.Center) {
            Text("Make it yours", style = AlloyType.ButtonSmall, color = AlloyInk)
        }
    }
}

// The four-point spark from the app icon, in a 24-unit box centred on 0 (mock: #spark).
private val SparkPath =
    Path().apply {
        moveTo(0f, -11f)
        cubicTo(0.7f, -5f, 5f, -0.7f, 11f, 0f)
        cubicTo(5f, 0.7f, 0.7f, 5f, 0f, 11f)
        cubicTo(-0.7f, 5f, -5f, 0.7f, -11f, 0f)
        cubicTo(-5f, -0.7f, -0.7f, -5f, 0f, -11f)
        close()
    }
private val SparkColor = Color(0xFFFFD98F)
private val SparkGlow = Brush.radialGradient(listOf(Color(0x99F0A030), Color(0x00F0A030)), center = Offset.Zero, radius = 12f)

/** The Added moment: two sparks draw in once and fade, with one light haptic tick. Only plain fades with reduced motion. */
@Composable
private fun BoxScope.Sparks() {
    val reduce = rememberReducedMotion()
    val view = LocalView.current
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (!reduce) grow.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        delay(if (reduce) 900 else 450)
        fade.animateTo(0f, tween(900))
    }
    Canvas(Modifier.matchParentSize().graphicsLayer { alpha = fade.value }) {
        fun spark(right: Dp, top: Dp, side: Dp, lag: Float) {
            val p = ((grow.value - lag) / (1f - lag)).coerceIn(0f, 1f)
            if (p <= 0f) return
            val c = Offset(size.width - (right + side / 2).toPx(), (top + side / 2).toPx())
            val s = side.toPx() / 24f * p
            translate(c.x, c.y) {
                scale(s * 2.2f, Offset.Zero) { drawCircle(SparkGlow, radius = 12f, center = Offset.Zero) }
                rotate(-60f * (1f - p), Offset.Zero) { scale(s, Offset.Zero) { drawPath(SparkPath, SparkColor) } }
            }
        }
        spark(30.dp, 22.dp, 26.dp, 0f)
        spark(62.dp, 54.dp, 11.dp, 0.3f)
    }
}

/**
 * One of the user's widgets: its state, the things they can change (applied at once), and the rarer actions.
 * [placed] is the Home instance this sheet edits, if any.
 */
@Composable
internal fun MyWidgetSheet(
    initial: WidgetDocument,
    placed: PlacedWidgetBinding?,
    state: AlloyUiState,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    configuring: Boolean,
    connectedApiIds: Set<String>,
    onAdd: (WidgetDocument) -> Unit,
    onEditOnWeb: (WidgetDocument) -> Unit,
    onCopyLink: (WidgetDocument) -> Unit,
    onRemove: (() -> Unit)?,
    onOpenApiVault: (ApiBlueprint) -> Unit,
    onDismiss: () -> Unit,
) {
    var doc by remember(initial.id, placed?.appWidgetId) { mutableStateOf(initial) }
    var dark by remember { mutableStateOf(false) }
    val isWallpaper = doc.kind == DocumentKind.WALLPAPER
    val isLiveWallpaper = isWallpaper && state.wallpaperIsLive && state.activeWallpaper?.id == doc.id
    // Changes show on Home at once; the short wait keeps slider drags from writing every frame.
    LaunchedEffect(doc) {
        if (doc != initial) {
            delay(350)
            vm.saveTweaks(doc, placed?.appWidgetId ?: android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID)
        }
    }
    AlloySheet(onDismiss) { close ->
        SheetHeader(doc.name, sizeLine(doc, placedGridLabel(doc, placed?.appWidgetId)), close)
        Spacer(Modifier.height(16.dp))
        Stage(doc, ctx, vm, if (isWallpaper) 300.dp else 224.dp, dark = dark, topRoom = 54.dp, onDocChange = { doc = it }) {
            Row(Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(AlloySurface.copy(alpha = 0.9f)).padding(3.dp)) {
                for ((label, isDark) in listOf("Light" to false, "Dark" to true)) {
                    Text(
                        label,
                        style = AlloyType.Tab,
                        color = if (dark == isDark) Color.White else AlloyInkMuted,
                        modifier = Modifier.clip(CircleShape).background(if (dark == isDark) AlloyInk else Color.Transparent).clickable { dark = isDark }.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
        when {
            configuring -> CopperButton("Use this widget", null, { onAdd(doc) }, Modifier.padding(top = 16.dp))
            placed != null || isLiveWallpaper ->
                Row(
                    Modifier.padding(top = 14.dp).fillMaxWidth().height(48.dp).clip(CircleShape).background(AlloyGreenSoft).padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = AlloyGreen, modifier = Modifier.size(18.dp))
                    Text(if (isWallpaper) "Your live wallpaper" else "On your Home screen", style = AlloyType.Callout, color = AlloyGreen, modifier = Modifier.weight(1f))
                    Text(
                        if (isWallpaper) "Set again" else "Add again",
                        style = AlloyType.Pill,
                        color = AlloyInk,
                        modifier = Modifier.clip(CircleShape).clickable { onAdd(doc) }.padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                }
            else -> CopperButton(if (isWallpaper) "Set as wallpaper" else "Add to Home", if (isWallpaper) null else Icons.Outlined.Add, { onAdd(doc) }, Modifier.padding(top = 16.dp))
        }
        NeedsToken(doc, remember(doc, connectedApiIds) { missingApis(doc, connectedApiIds) }, onOpenApiVault)
        if (doc.globals.isNotEmpty() || placed != null) {
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().border(1.dp, AlloyOutline, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlobalControls(doc) { doc = it }
                if (placed != null) {
                    if (doc.globals.isNotEmpty()) HorizontalDivider(color = AlloyOutlineSoft)
                    PlacedControls(placed, state.hasWallpaperBackdrop, vm)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            MoreAction(Icons.Outlined.Language, "Edit on web", AlloyInk) { onEditOnWeb(doc) }
            MoreAction(Icons.Outlined.ContentCopy, "Copy link", AlloyInk) { onCopyLink(doc) }
            if (onRemove != null) MoreAction(Icons.Outlined.Delete, "Remove", AlloyRemove, onRemove)
        }
    }
}

@Composable
private fun MoreAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.height(48.dp).clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (color == AlloyInk) AlloyInkMuted else color, modifier = Modifier.size(17.dp))
        Text(label, style = AlloyType.Action, color = color)
    }
}

/** The widget's Quick Globals: colours, switches, lists, numbers and text. */
@Composable
private fun GlobalControls(doc: WidgetDocument, onChange: (WidgetDocument) -> Unit) {
    for (g in doc.globals) {
        val label = g.label.ifBlank { g.name }
        when (g.type) {
            GlobalType.COLOR ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, style = AlloyType.Label)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        for (hex in QUICK_SWATCHES) {
                            val selected = g.value.equals(hex, true)
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrElse { AlloyCopper })
                                    .border(if (selected) 3.dp else 1.dp, if (selected) AlloyInk else AlloyOutline, CircleShape)
                                    .clickable { onChange(doc.withGlobalValue(g.name, hex)) },
                            )
                        }
                    }
                }
            GlobalType.SWITCH ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = AlloyType.Label, modifier = Modifier.weight(1f))
                    val on = g.value.equals("true", true) || g.value == "1"
                    Switch(checked = on, onCheckedChange = { onChange(doc.withGlobalValue(g.name, if (it) "true" else "false")) })
                }
            GlobalType.LIST, GlobalType.TIMEZONE -> {
                val opts = g.options.ifEmpty { WORLD_TIMEZONES.take(10).map { it.code } }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, style = AlloyType.Label)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (opt in opts) {
                            FilterChip(
                                selected = g.value.equals(opt, true),
                                onClick = { onChange(doc.withGlobalValue(g.name, opt)) },
                                label = { Text(opt.substringAfterLast('/').replace('_', ' '), style = AlloyType.Small.copy(color = Color.Unspecified)) },
                                shape = CircleShape,
                            )
                        }
                    }
                }
            }
            GlobalType.NUMBER -> {
                val cur = g.value.toFloatOrNull() ?: g.min
                val hi = if (g.max > g.min) g.max else g.min + 100f
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        Text(label, style = AlloyType.Label, modifier = Modifier.weight(1f))
                        Text(if (cur % 1f == 0f) cur.toInt().toString() else String.format(Locale.US, "%.1f", cur), style = AlloyType.Pill, color = AlloyInkMuted)
                    }
                    Slider(
                        value = cur.coerceIn(g.min, hi),
                        onValueChange = { v -> onChange(doc.withGlobalValue(g.name, if (g.step >= 1f) v.toInt().toString() else String.format(Locale.US, "%.1f", v))) },
                        valueRange = g.min..hi,
                    )
                }
            }
            else ->
                OutlinedTextField(
                    value = g.value,
                    onValueChange = { onChange(doc.withGlobalValue(g.name, it)) },
                    label = { Text(label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
        }
    }
}

/** Per-instance Home controls: scale, fill width and the transparent wallpaper cutout. */
@Composable
private fun PlacedControls(placed: PlacedWidgetBinding, hasWallpaperBackdrop: Boolean, vm: AlloyViewModel) {
    var scalePct by remember(placed.appWidgetId, placed.scalePct) { mutableStateOf(placed.scalePct) }
    var fillWidth by remember(placed.appWidgetId, placed.fillWidth) { mutableStateOf(placed.fillWidth) }
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text("Size on Home", style = AlloyType.Label, modifier = Modifier.weight(1f))
            Text("$scalePct%", style = AlloyType.Pill, color = AlloyInkMuted)
        }
        Slider(
            value = scalePct.toFloat(),
            onValueChange = { scalePct = (it / 5f).toInt() * 5 },
            onValueChangeFinished = { vm.updatePlacedWidgetScale(placed.appWidgetId, scalePct, fillWidth) },
            valueRange = 50f..150f,
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Fill cell width", style = AlloyType.Label)
            Text("Stretch to the edges of its grid cells", style = AlloyType.Small)
        }
        Switch(checked = fillWidth, onCheckedChange = {
            fillWidth = it
            vm.updatePlacedWidgetScale(placed.appWidgetId, scalePct, it)
        })
    }
    if (hasWallpaperBackdrop) {
        var bd by remember(placed.appWidgetId) { mutableStateOf(placed.backdrop) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Glass cutout", style = AlloyType.Label)
                Text("Show a slice of your wallpaper behind it", style = AlloyType.Small)
            }
            Switch(checked = bd.enabled, onCheckedChange = { on ->
                bd = bd.copy(enabled = on)
                vm.updatePlacedWidgetBackdrop(placed.appWidgetId, bd)
            })
        }
        if (bd.enabled) {
            Text("Slice position: ${(bd.yPct * 100).toInt()}%", style = AlloyType.Small)
            Slider(value = bd.yPct, onValueChange = { bd = bd.copy(yPct = it) }, onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placed.appWidgetId, bd) }, valueRange = 0f..0.75f)
            Text("Frost: ${bd.blurDp.toInt()} dp", style = AlloyType.Small)
            Slider(value = bd.blurDp, onValueChange = { bd = bd.copy(blurDp = it) }, onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placed.appWidgetId, bd) }, valueRange = 0f..24f)
        }
    }
}

/** Paste a link: offers the widget already on the clipboard in one tap, else a field. */
@Composable
internal fun PasteSheet(
    clip: String?,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val clipTheme = remember(clip) { clip?.let { dev.vulcanlauncher.alloy.model.ThemeCodec.parseLink(it) } }
    val clipDoc = remember(clip) { if (clipTheme == null) vm.peekLink(clip) else null }
    var raw by remember { mutableStateOf("") }
    AlloySheet(onDismiss) { close ->
        SheetHeader("Paste an Alloy link", "", close)
        if (clip != null && clipTheme != null) {
            Text("Theme on your clipboard · ${clipTheme.palette}", style = AlloyType.Small, modifier = Modifier.padding(top = 18.dp))
            CopperButton("Preview ${clipTheme.name}", null, { onOpen(clip) }, Modifier.padding(top = 12.dp))
        }
        if (clip != null && clipDoc != null) {
            Column(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AlloyCopperSoft).border(1.dp, AlloyCopperLine, RoundedCornerShape(20.dp)).padding(12.dp)) {
                Text("Found on your clipboard", style = AlloyType.Small, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Thumb(clipDoc, ctx, vm)
                    Column {
                        Text(clipDoc.name, style = AlloyType.WidgetName)
                        Text(sizeLine(clipDoc), style = AlloyType.Meta, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            CopperButton("Open ${clipDoc.name}", null, { onOpen(clip) }, Modifier.padding(top = 16.dp))
            Text("Or paste a different one", style = AlloyType.Meta, modifier = Modifier.padding(start = 4.dp, top = 16.dp))
        }
        OutlinedTextField(
            value = raw,
            onValueChange = { raw = it },
            placeholder = { Text("alloy:// or https:// link", style = AlloyType.Meta.copy(fontFamily = FontFamily.Monospace)) },
            textStyle = AlloyType.Meta.copy(fontFamily = FontFamily.Monospace, color = AlloyInk),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            trailingIcon = {
                Text(
                    "Open",
                    style = AlloyType.Pill,
                    color = if (raw.isBlank()) AlloyInkMuted else AlloyInk,
                    modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(12.dp)).background(AlloySurfaceTint).clickable(enabled = raw.isNotBlank()) { onOpen(raw) }.padding(horizontal = 14.dp, vertical = 11.dp),
                )
            },
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        )
    }
}

/** A widget's small picture on its own blurred colour; wallpapers are cropped to fill. */
@Composable
internal fun Thumb(doc: WidgetDocument, ctx: FormulaContext, vm: AlloyViewModel) {
    val r = rememberRender(doc, ctx, vm)
    val wall = doc.kind == DocumentKind.WALLPAPER
    Box(
        Modifier.size(84.dp, 56.dp).clip(RoundedCornerShape(13.dp)).drawBehind {
            drawRect(AlloySurfaceTint)
            if (r != null) drawBackdrop(r, 2f)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (wall) {
            RenderedPicture(doc, r, vm, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            RenderedPicture(doc, r, vm, Modifier.size(66.dp, 42.dp))
        }
    }
}
