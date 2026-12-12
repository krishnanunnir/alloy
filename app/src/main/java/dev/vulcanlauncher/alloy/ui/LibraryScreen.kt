package dev.vulcanlauncher.alloy.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.data.AppPrefs
import dev.vulcanlauncher.alloy.data.PlacedWidgetBinding
import dev.vulcanlauncher.alloy.data.UpdateMode
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.host.WidgetUpdateCoordinator
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.ui.theme.AlloyCanvas
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperLine
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloyGreen
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloyStageBot
import dev.vulcanlauncher.alloy.ui.theme.AlloyStageMid
import dev.vulcanlauncher.alloy.ui.theme.AlloyStageTop
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
import dev.vulcanlauncher.alloy.ui.theme.AlloyWell
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.CornerRadius
import dev.vulcanlauncher.alloy.formula.withPreviewSamples
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutlineSoft

/** Which list is showing. Stored by name so it survives rotation. */
private const val TAB_GALLERY = "gallery"
private const val TAB_MINE = "mine"

/** One of the user's widgets as My widgets lists it: the saved doc and where it is in use. */
private data class MyWidget(val doc: WidgetDocument, val placed: PlacedWidgetBinding?, val liveWallpaper: Boolean)

/** What the open sheet shows. */
private sealed interface Open {
    data class Gallery(val doc: WidgetDocument) : Open

    data class Mine(val docId: String, val placedId: Int?) : Open
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: AlloyUiState,
    vm: AlloyViewModel,
    onOpenWebStudio: (String) -> Unit,
    onRequestCalendarPerm: () -> Unit,
    onRequestBluetoothPerm: () -> Unit = {},
    onRequestActivityPerm: () -> Unit = {},
    onPickWallpaperBackdrop: () -> Unit = {},
    onExportBackupPack: () -> Unit = {},
    onImportBackupPack: () -> Unit = {},
    onConfiguredWidget: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    val configuring = state.configureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    var tab by rememberSaveable { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Open?>(null) }
    var pasteClip by remember { mutableStateOf<String?>(null) }
    var showPaste by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showApiConnections by remember { mutableStateOf(false) }
    var apiPrefillBlueprint by remember { mutableStateOf<ApiBlueprint?>(null) }

    // Previews never show "Offline": empty weather, music and web feeds get sample data.
    val previewCtx = remember(state.telemetry) { state.telemetry.withPreviewSamples() }
    val connectedApiIds = remember(state.apiConnections) { state.apiConnections.map { it.id.lowercase(Locale.US) }.toSet() }

    fun isLive(doc: WidgetDocument) = doc.kind == DocumentKind.WALLPAPER && state.wallpaperIsLive && state.activeWallpaper?.id == doc.id

    // Everything the user has, once each: saved widgets, plus any placed one saved before this list existed.
    val mine =
        remember(state.userPresets, state.placedWidgets, state.activeWallpaper, state.wallpaperIsLive) {
            val docs = state.userPresets + state.placedWidgets.map { it.document }.filter { p -> state.userPresets.none { it.id == p.id } }.distinctBy { it.id }
            docs.map { d -> MyWidget(d, state.placedWidgets.firstOrNull { it.document.id == d.id }, isLive(d)) }
        }
    val onHomeIds = remember(mine) { mine.filter { it.placed != null || it.liveWallpaper }.map { it.doc.id }.toSet() }

    // First launch opens on the Gallery; once the user has a widget, the app opens on My widgets.
    LaunchedEffect(state.loaded) {
        if (state.loaded && tab == null) tab = if (mine.isEmpty()) TAB_GALLERY else TAB_MINE
    }

    fun copyShareLink(doc: WidgetDocument) {
        val link = WidgetCodec.encodeShareLink(doc, state.prefs.studioUrl)
        if (link != null) {
            ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(doc.name, link))
            vm.showMessage("Link copied for \"${doc.name}\"")
        } else {
            vm.showMessage("\"${doc.name}\" is too large to share as a link")
        }
    }

    fun setWallpaper(doc: WidgetDocument) {
        runCatching { ctx.startActivity(vm.applyAsLiveWallpaper(doc)) }
            .onFailure { vm.showMessage("Saved. Pick Alloy in your phone's wallpaper settings to use it.") }
    }

    // One path for every "Add to Home": a wallpaper opens the system picker, a launcher-configure slot is filled, else a pin request.
    fun add(doc: WidgetDocument, targetWidgetId: Int = state.configureWidgetId) {
        if (doc.kind == DocumentKind.WALLPAPER && !configuring) setWallpaper(doc) else vm.enableOnHome(doc, targetWidgetId, onConfiguredWidget)
    }

    fun openPaste() {
        pasteClip = ctx.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        showPaste = true
    }

    val statusTop = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    Box(
        Modifier.fillMaxSize().drawWithContent {
            drawRect(AlloyCanvas)
            warmWash()
            drawContent()
            // Keeps the status bar icons readable over scrolled content, with the same wash so the top reads as one.
            clipRect(bottom = statusTop) {
                drawRect(AlloyCanvas.copy(alpha = 0.94f))
                warmWash()
            }
        },
    ) {
        ProvideTextStyle(LocalTextStyle.current.copy(letterSpacing = 0.sp)) {
            val bars = WindowInsets.systemBars.asPaddingValues()
            val dir = LocalLayoutDirection.current
            val pad =
                PaddingValues(
                    start = 16.dp + bars.calculateStartPadding(dir),
                    end = 16.dp + bars.calculateEndPadding(dir),
                    top = bars.calculateTopPadding(),
                    // Clears the floating dock and the navigation bar under it.
                    bottom = bars.calculateBottomPadding() + 112.dp,
                )
            // Each tab keeps its own grid (and scroll); switching is a short cross-fade.
            Crossfade(tab, animationSpec = tween(180), label = "tab") { t ->
                val showGallery = t == TAB_GALLERY
                LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = pad, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(26.dp), modifier = Modifier.fillMaxSize()) {
                    item(key = "top", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(bottom = 0.dp)) {
                            TopBar(configuring) { showSettings = true }
                            Text(
                                if (configuring) "Choose a widget" else if (showGallery) "Gallery" else "My widgets",
                                style = AlloyType.PageTitle,
                                modifier = Modifier.padding(start = 2.dp, top = 20.dp),
                            )
                            val sub =
                                when {
                                    t == null -> ""
                                    showGallery -> "Tap a widget to put it on your Home screen."
                                    else -> mineSummary(mine.count { it.doc.id in onHomeIds }, mine.count { it.doc.id !in onHomeIds })
                                }
                            if (sub.isNotEmpty()) Text(sub, style = AlloyType.Body, modifier = Modifier.padding(start = 2.dp, top = 10.dp))
                        }
                    }
                    if (t == null) {
                        // Nothing yet: the first load picks the tab.
                    } else if (showGallery) {
                        items(state.gallery, key = { "g_${it.id}" }, span = { GridItemSpan(gallerySpan(it)) }) { doc ->
                            WidgetTile(doc, previewCtx, vm, onClick = { open = Open.Gallery(doc) }) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(Modifier.weight(1f).padding(end = 6.dp)) {
                                        Text(doc.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (doc.id in onHomeIds) OnHome(Modifier.padding(top = 6.dp))
                                    }
                                    Text(gridLabel(doc).uppercase(Locale.US), style = AlloyType.Spec, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    } else if (mine.isEmpty()) {
                        item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Widgets you add show up here.", style = AlloyType.Body, textAlign = TextAlign.Center)
                                CopperButton("Open the Gallery", null, { tab = TAB_GALLERY }, Modifier.padding(top = 16.dp).width(220.dp))
                            }
                        }
                    } else {
                        items(mine, key = { "m_${it.doc.id}" }, span = { GridItemSpan(gallerySpan(it.doc)) }) { w ->
                            MineTile(w, previewCtx, vm, configuring, onAdd = { add(w.doc) }) { open = Open.Mine(w.doc.id, w.placed?.appWidgetId) }
                        }
                        item(key = "goto", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .drawBehind {
                                        drawRoundRect(AlloyOutline, cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                                    }
                                    .clickable { tab = TAB_GALLERY }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Want another one?", style = AlloyType.Meta, modifier = Modifier.weight(1f))
                                Text("Open the Gallery", style = AlloyType.Pill, color = AlloyCopperText)
                            }
                        }
                    }
                }
            }
            Dock(
                tab = tab,
                onTab = { tab = it },
                onScan = { showScanner = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // Sheets: one at a time. A widget arriving from a link or a Home tap wins over one opened in the list.
    val incoming = state.incomingDoc
    val inspecting = state.inspectingPlaced
    val added = state.added
    when {
        added != null ->
            AddedSheet(
                binding = added,
                ctx = previewCtx,
                vm = vm,
                onGoHome = {
                    vm.dismissAdded()
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
                onMakeItYours = {
                    vm.dismissAdded()
                    tab = TAB_MINE
                    open = Open.Mine(added.document.id, added.appWidgetId)
                },
                onDismiss = vm::dismissAdded,
            )
        incoming != null -> {
            val target = state.incomingTargetWidgetId
            GallerySheet(
                doc = incoming,
                ctx = previewCtx,
                vm = vm,
                primaryLabel =
                    when {
                        configuring -> "Use this widget"
                        target != AppWidgetManager.INVALID_APPWIDGET_ID -> "Update on Home"
                        incoming.kind == DocumentKind.WALLPAPER -> "Set as wallpaper"
                        else -> "Add to Home"
                    },
                fromLink = true,
                connectedApiIds = connectedApiIds,
                onPrimary = { add(incoming, if (target != AppWidgetManager.INVALID_APPWIDGET_ID) target else state.configureWidgetId) },
                onOpenApiVault = {
                    apiPrefillBlueprint = it
                    showApiConnections = true
                },
                onDismiss = vm::dismissIncoming,
            )
        }
        inspecting != null || open is Open.Mine -> {
            val o = open as? Open.Mine
            val placed = inspecting ?: o?.placedId?.let { id -> state.placedWidgets.firstOrNull { it.appWidgetId == id } }
            val doc = inspecting?.document ?: mine.firstOrNull { it.doc.id == o?.docId }?.doc
            val dismiss = {
                if (inspecting != null) vm.dismissPlacedInspector()
                open = null
            }
            if (doc == null) {
                LaunchedEffect(Unit) { dismiss() }
            } else {
                MyWidgetSheet(
                    initial = doc,
                    placed = placed,
                    state = state,
                    ctx = previewCtx,
                    vm = vm,
                    configuring = configuring,
                    connectedApiIds = connectedApiIds,
                    onAdd = { d ->
                        add(d)
                        dismiss()
                    },
                    onEditOnWeb = { d -> onOpenWebStudio(vm.buildWebStudioUrl(d, placed?.appWidgetId ?: AppWidgetManager.INVALID_APPWIDGET_ID)) },
                    onCopyLink = ::copyShareLink,
                    // Removing a widget that is on Home would leave that copy with nothing to edit it from.
                    onRemove =
                        if (doc.id in onHomeIds) {
                            null
                        } else {
                            {
                                vm.deletePreset(doc.id)
                                dismiss()
                            }
                        },
                    onOpenApiVault = {
                        apiPrefillBlueprint = it
                        showApiConnections = true
                    },
                    onDismiss = dismiss,
                )
            }
        }
        open is Open.Gallery -> {
            val doc = (open as Open.Gallery).doc
            GallerySheet(
                doc = doc,
                ctx = previewCtx,
                vm = vm,
                primaryLabel = if (configuring) "Use this widget" else if (doc.kind == DocumentKind.WALLPAPER) "Set as wallpaper" else "Add to Home",
                fromLink = false,
                connectedApiIds = connectedApiIds,
                onPrimary = {
                    add(doc)
                    open = null
                },
                onOpenApiVault = {
                    apiPrefillBlueprint = it
                    showApiConnections = true
                },
                onDismiss = { open = null },
            )
        }
    }

    if (showPaste) {
        PasteSheet(
            clip = pasteClip,
            ctx = previewCtx,
            vm = vm,
            onOpen = { raw -> if (vm.importFromLink(raw.trim())) showPaste = false },
            onDismiss = { showPaste = false },
        )
    }

    if (showSettings) {
        SettingsSheet(
            state = state,
            vm = vm,
            onRequestCalendarPerm = onRequestCalendarPerm,
            onRequestBluetoothPerm = onRequestBluetoothPerm,
            onRequestActivityPerm = onRequestActivityPerm,
            onPickWallpaperBackdrop = onPickWallpaperBackdrop,
            onExportBackupPack = onExportBackupPack,
            onImportBackupPack = onImportBackupPack,
            onOpenApiConnections = {
                showSettings = false
                showApiConnections = true
            },
            onOpenWebStudio = {
                showSettings = false
                onOpenWebStudio(vm.buildWebStudioUrl(null))
            },
            onDismiss = { showSettings = false },
        )
    }

    if (showApiConnections) {
        ApiConnectionsSheet(
            state = state,
            vm = vm,
            prefillBlueprint = apiPrefillBlueprint,
            onDismiss = {
                showApiConnections = false
                apiPrefillBlueprint = null
            },
        )
    }

    if (showScanner) {
        ScannerScreen(
            onResult = { text -> if (vm.importFromLink(text)) showScanner = false },
            onPasteInstead = {
                showScanner = false
                openPaste()
            },
            onClose = { showScanner = false },
        )
    }
}

/** Grid columns a widget takes on the shelf: its Home width in cells, up to the full row; wallpapers take half. */
private fun gallerySpan(doc: WidgetDocument): Int =
    if (doc.kind == DocumentKind.WALLPAPER) 2 else (doc.designWidthDp / 84f).roundToInt().coerceIn(1, 4)

private val NUMBER_WORDS = listOf("None", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

private fun count(n: Int) = NUMBER_WORDS.getOrNull(n) ?: n.toString()

/** My widgets' subtitle: "Two on Home, one waiting." */
internal fun mineSummary(onHome: Int, waiting: Int): String =
    when {
        onHome == 0 && waiting == 0 -> ""
        onHome == 0 -> "${count(waiting)} waiting to go on Home."
        waiting == 0 -> when (onHome) {
            1 -> "One on Home."
            2 -> "Both on Home."
            else -> "All ${count(onHome).lowercase(Locale.US)} on Home."
        }
        else -> "${count(onHome)} on Home, ${count(waiting).lowercase(Locale.US)} waiting."
    }

private val Wash = Color(0xFFF4DFC0)

/** Soft warm light from the top right of the page (mock: radial 130% × 46% at 85% −6%). */
private fun DrawScope.warmWash() {
    val (width, height) = size
    if (width <= 0f || height <= 0f) return
    val center = Offset(width * 0.85f, -0.06f * height)
    val rx = width * 1.3f
    // A circle squashed vertically gives the ellipse.
    scale(1f, height * 0.46f / rx, center) {
        drawCircle(Brush.radialGradient(0f to Wash, 0.62f to Wash.copy(alpha = 0f), center = center, radius = rx), radius = rx, center = center)
    }
}

@Composable
private fun TopBar(configuring: Boolean, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        // The adaptive icon's layers, cropped to their 72/108 safe zone.
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).semantics { contentDescription = "Alloy" }) {
            Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
        }
        Spacer(Modifier.weight(1f))
        if (!configuring) {
            Surface(onClick = onSettings, shape = CircleShape, color = AlloySurface.copy(alpha = 0.7f), border = BorderStroke(1.dp, AlloyOutline), modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = AlloyInk, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

/** A widget on the shelf at its Home size, casting a shadow in its own colour, with [caption] under it. */
@Composable
private fun WidgetTile(doc: WidgetDocument, ctx: FormulaContext, vm: AlloyViewModel, onClick: () -> Unit, caption: @Composable () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    // No clip here: the shadow spills past the tile. A press scales it a little instead of a ripple.
    Column(Modifier.graphicsLayer { scaleX = s; scaleY = s }.clickable(press, indication = null, role = Role.Button, onClick = onClick)) {
        val aspect = doc.designWidthDp / doc.designHeightDp.coerceAtLeast(1f)
        WidgetPicture(
            doc,
            ctx,
            vm,
            Modifier.fillMaxWidth().aspectRatio(aspect),
            shape = if (doc.kind == DocumentKind.WALLPAPER) RoundedCornerShape(18.dp) else null,
            shadow = { it.glow },
        )
        Box(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp)) { caption() }
    }
}

@Composable
private fun OnHome(modifier: Modifier = Modifier, label: String = "On Home") {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(AlloyGreen))
        Text(label, style = AlloyType.Status, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
    }
}

/** One of the user's widgets on the shelf: name, then On Home in green, or Not on Home with an Add pill. */
@Composable
private fun MineTile(w: MyWidget, ctx: FormulaContext, vm: AlloyViewModel, configuring: Boolean, onAdd: () -> Unit, onOpen: () -> Unit) {
    val doc = w.doc
    val isWallpaper = doc.kind == DocumentKind.WALLPAPER
    WidgetTile(doc, ctx, vm, onClick = onOpen) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = 6.dp)) {
                Text(doc.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                when {
                    w.liveWallpaper -> OnHome(Modifier.padding(top = 6.dp), "Live wallpaper")
                    w.placed != null -> OnHome(Modifier.padding(top = 6.dp))
                    else -> Text(if (isWallpaper) "Not in use" else "Not on Home", style = AlloyType.Small, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (configuring || (w.placed == null && !w.liveWallpaper)) {
                Surface(onClick = onAdd, shape = CircleShape, color = AlloyCopperSoft, border = BorderStroke(1.dp, AlloyCopperLine)) {
                    Box(Modifier.height(32.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text(if (configuring) "Use" else if (isWallpaper) "Set" else "Add", style = AlloyType.Pill, color = AlloyCopperText)
                    }
                }
            } else {
                val size = placedGridLabel(doc, w.placed?.appWidgetId)
                Text(size.uppercase(Locale.US), style = AlloyType.Spec, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** The floating bottom bar: Gallery, Scan, My widgets. Pads by the real navigation bar (gesture or 3-button). */
@Composable
private fun Dock(tab: String?, onTab: (String) -> Unit, onScan: () -> Unit, modifier: Modifier = Modifier) {
    val reduce = rememberReducedMotion()
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to AlloyCanvas.copy(alpha = 0f), 0.46f to AlloyCanvas))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 14.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = AlloySurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, AlloyOutline),
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            BoxWithConstraints(Modifier.padding(6.dp)) {
                val tabW = (maxWidth - 96.dp - 8.dp) / 2
                // The highlight slides under the Scan button from one tab to the other.
                val x by animateDpAsState(if (tab == TAB_MINE) tabW + 104.dp else 0.dp, if (reduce) snap() else tween(260, easing = FastOutSlowInEasing), label = "tab")
                if (tab != null) Box(Modifier.offset(x = x).size(tabW, 52.dp).clip(CircleShape).background(AlloySurfaceTint))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DockTab(Icons.Outlined.GridView, "Gallery", tab == TAB_GALLERY, Modifier.weight(1f)) { onTab(TAB_GALLERY) }
                    Row(
                        Modifier.size(96.dp, 52.dp).copperFinish().clickable(role = Role.Button, onClick = onScan),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Scan", style = AlloyType.ButtonSmall, color = Color.White)
                    }
                    DockTab(Icons.Outlined.Widgets, "My widgets", tab == TAB_MINE, Modifier.weight(1f)) { onTab(TAB_MINE) }
                }
            }
        }
    }
}

@Composable
private fun DockTab(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (selected) AlloyInk else AlloyInkMuted, label = "tabTint")
    Column(
        modifier.height(52.dp).clip(CircleShape).selectable(selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = AlloyType.Tab, color = tint, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun BridgeStatusPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) AlloyCopperSoft else AlloySurfaceTint,
        border = BorderStroke(1.dp, if (active) AlloyCopperLine else AlloyOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (active) AlloyCopper else AlloyInkMuted,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (active) AlloyCopper else AlloyInk,
                maxLines = 1,
            )
        }
    }
}

/**
 * Unified Bridge Sheet for Marketplace installs, Incoming Web Studio deep-links, Saved widgets,
 * and Placed Home widgets:
 * - Interactive live preview (tap hotspots directly to test toggles, counters, timers & APIs)
 * - Capability & local API Vault check
 * - Instant Quick Globals customization (colors, switches, timezones, text)
 * - 1-tap Enable on Home, Save, Remix on Web Studio, Share Link, or Export `.vwgt`
 */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    state: AlloyUiState,
    vm: AlloyViewModel,
    onRequestCalendarPerm: () -> Unit,
    onRequestBluetoothPerm: () -> Unit,
    onRequestActivityPerm: () -> Unit,
    onPickWallpaperBackdrop: () -> Unit,
    onExportBackupPack: () -> Unit,
    onImportBackupPack: () -> Unit,
    onOpenApiConnections: () -> Unit,
    onOpenWebStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var cityQuery by remember { mutableStateOf("") }
    var studioUrl by remember(state.prefs.studioUrl) { mutableStateOf(state.prefs.studioUrl) }
    val hasCalendar = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    val hasNotif = VulcanNotificationListener.isConnected
    val hasExactClock = WidgetUpdateCoordinator.canScheduleExactClockTicks(ctx)
    val pm = ctx.getSystemService(PowerManager::class.java)
    val ignoringBattery = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AlloySurface) {
        ClearSheetNavBar()
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Settings", fontSize = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = AlloyInk)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline-only mode", fontWeight = FontWeight.SemiBold, color = AlloyInk)
                    Text("Blocks every network call: weather, feeds and connected services.", fontSize = 12.sp, color = AlloyInkMuted)
                }
                Switch(
                    checked = state.prefs.offlineOnly,
                    onCheckedChange = { vm.updatePrefs(state.prefs.copy(offlineOnly = it)) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tasker / MacroDroid", fontWeight = FontWeight.SemiBold, color = AlloyInk)
                    Text("Accept external ACTION_SET_VAR broadcasts for \$br(tasker, key)\$.", fontSize = 12.sp, color = AlloyInkMuted)
                }
                Switch(
                    checked = state.prefs.taskerBridgeEnabled,
                    onCheckedChange = { vm.updatePrefs(state.prefs.copy(taskerBridgeEnabled = it)) },
                )
            }

            HorizontalDivider(color = AlloyOutline)

            // Local API Vault
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Connected services", fontWeight = FontWeight.SemiBold, color = AlloyInk)
                    Text(
                        "${state.apiConnections.size} connected · tokens for GitHub, Home Assistant, webhooks",
                        fontSize = 12.sp,
                        color = AlloyInkMuted,
                    )
                }
                Button(
                    onClick = onOpenApiConnections,
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                ) { Text("Manage", fontSize = 12.sp) }
            }

            HorizontalDivider(color = AlloyOutline)

            Text("Web studio", fontWeight = FontWeight.SemiBold, color = AlloyInk)
            OutlinedTextField(
                value = studioUrl,
                onValueChange = { studioUrl = it },
                label = { Text("Web studio address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl))
                        vm.showMessage("Web studio address saved")
                    },
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlloyInk),
                ) { Text("Save", fontSize = 12.sp) }
                OutlinedButton(onClick = onOpenWebStudio, shape = RoundedCornerShape(99.dp)) {
                    Text("Open", fontSize = 12.sp)
                }
                TextButton(
                    onClick = {
                        studioUrl = AppPrefs.DEFAULT_STUDIO_URL
                        vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl))
                    },
                ) { Text("Reset", fontSize = 12.sp) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.lanSync.running) "Live sync on · ${state.lanSync.url}" else "Live sync from desktop",
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.lanSync.running) AlloyCopper else AlloyInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            if (state.lanSync.running) {
                                "Token: ${state.lanSync.token} · Pushes: ${state.lanSync.pushCount}"
                            } else {
                                "Push web studio edits straight to Home over Wi-Fi"
                            },
                        fontSize = 12.sp,
                        color = AlloyInkMuted,
                    )
                }
                if (state.lanSync.running) {
                    TextButton(
                        onClick = {
                            ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                ClipData.newPlainText("Alloy Live Sync", "${state.lanSync.url} | ${state.lanSync.token}"),
                            )
                            vm.showMessage("Copied URL & token")
                        },
                    ) { Text("Copy", fontSize = 12.sp) }
                }
                Switch(checked = state.lanSync.running, onCheckedChange = { vm.toggleLanHotReload() })
            }

            HorizontalDivider(color = AlloyOutline)

            Text("Backup & tools", fontWeight = FontWeight.SemiBold, color = AlloyInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BridgeStatusPill(Icons.Default.CloudDownload, "Back up widgets", active = false, onClick = onExportBackupPack)
                BridgeStatusPill(Icons.Default.FileOpen, "Restore backup", active = false, onClick = onImportBackupPack)
                BridgeStatusPill(Icons.Default.Refresh, "Refresh data now", active = false, onClick = { vm.refreshNetworkDataNow() })
                BridgeStatusPill(
                    icon = Icons.Default.FileOpen,
                    label = if (state.hasWallpaperBackdrop) "Glass backdrop set" else "Set glass backdrop",
                    active = state.hasWallpaperBackdrop,
                    onClick = onPickWallpaperBackdrop,
                )
                if (Build.VERSION.SDK_INT >= 35) {
                    BridgeStatusPill(Icons.Default.Refresh, "Update picker previews", active = false, onClick = { vm.refreshPickerPreviewsNow() })
                }
            }

            HorizontalDivider(color = AlloyOutline)

            // Weather location
            Text("Weather City: ${state.prefs.weatherCity}", fontWeight = FontWeight.SemiBold, color = AlloyInk)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityQuery,
                    onValueChange = { cityQuery = it },
                    label = { Text("Search city (Open-Meteo)") },
                    singleLine = true,
                    enabled = !state.prefs.offlineOnly,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { vm.searchCities(cityQuery) },
                    enabled = !state.prefs.offlineOnly && cityQuery.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                ) { Text("Find") }
            }
            for (c in state.citySearchResults.take(4)) {
                Surface(
                    onClick = {
                        vm.updatePrefs(state.prefs.copy(weatherCity = c.name, weatherLat = c.lat, weatherLon = c.lon))
                        cityQuery = ""
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = AlloySurfaceTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "${c.name}${if (c.admin.isNotEmpty()) ", ${c.admin}" else ""} (${c.country})",
                        modifier = Modifier.padding(10.dp),
                        fontSize = 13.sp,
                        color = AlloyInk,
                    )
                }
            }

            HorizontalDivider(color = AlloyOutline)

            // KWGT-style Update Mode selector
            Text("How widgets update", fontWeight = FontWeight.SemiBold, color = AlloyInk)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (mode in UpdateMode.entries) {
                    FilterChip(
                        selected = state.prefs.updateMode == mode,
                        onClick = { vm.updatePrefs(state.prefs.copy(updateMode = mode)) },
                        label = { Text(mode.label, fontSize = 12.sp) },
                        shape = RoundedCornerShape(99.dp),
                    )
                }
            }
            Text(
                state.prefs.updateMode.summary,
                fontSize = 11.5.sp,
                color = AlloyInkMuted,
            )

            HorizontalDivider(color = AlloyOutline)

            // Device Permissions
            Text("Permissions", fontWeight = FontWeight.SemiBold, color = AlloyInk)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Calendar events", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                    Text(if (hasCalendar) "Granted" else "Needed for calendar & next-event widgets", fontSize = 11.5.sp, color = if (hasCalendar) AlloyGreen else AlloyInkMuted)
                }
                if (!hasCalendar) OutlinedButton(onClick = onRequestCalendarPerm) { Text("Grant") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Media & Notifications", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                    Text(if (hasNotif) "Enabled" else "Needed for Now Playing art & media controls", fontSize = 11.5.sp, color = if (hasNotif) AlloyGreen else AlloyInkMuted)
                }
                if (!hasNotif) {
                    OutlinedButton(
                        onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                    ) { Text("Enable") }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Minute-accurate clock sync", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                    Text(
                        if (hasExactClock) "Allowed (exact :00 ticks while screen is on, 0 sleep wakeups)"
                        else "Grant Alarms & reminders so Android 14+ never freezes widget clocks",
                        fontSize = 11.5.sp,
                        color = if (hasExactClock) AlloyGreen else AlloyInkMuted,
                    )
                }
                if (!hasExactClock && Build.VERSION.SDK_INT >= 31) {
                    OutlinedButton(
                        onClick = {
                            val i =
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${ctx.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { ctx.startActivity(i) }
                        },
                    ) { Text("Allow") }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Unrestricted background updates", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                    Text(if (ignoringBattery) "Allowed (no persistent notification)" else "Prevents OEMs from pausing clocks", fontSize = 11.5.sp, color = AlloyInkMuted)
                }
                if (!ignoringBattery) {
                    OutlinedButton(
                        onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                    ) { Text("Settings") }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val hasBluetooth = dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.hasBluetoothPermission(ctx)
                val hasUsage = dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.hasUsageAccess(ctx)
                val hasSteps = dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.hasActivityRecognition(ctx)
                BridgeStatusPill(Icons.Default.CheckCircle, if (hasBluetooth) "Bluetooth on" else "Allow Bluetooth", hasBluetooth) {
                    if (!hasBluetooth) onRequestBluetoothPerm()
                }
                BridgeStatusPill(Icons.Default.CheckCircle, if (hasUsage) "Screen time on" else "Allow screen time", hasUsage) {
                    if (!hasUsage) runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                BridgeStatusPill(Icons.Default.CheckCircle, if (hasSteps) "Steps on" else "Allow steps", hasSteps) {
                    if (!hasSteps) onRequestActivityPerm()
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
