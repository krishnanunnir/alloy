package dev.vulcanlauncher.alloy.ui

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.data.PlacedWidgetBinding
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.DEFAULT_STUDIO_BASE_URL
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyCanvas
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperLine
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloyGreen
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.ThemeWidgets
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper

/** One of the user's widgets or live wallpapers: the saved doc and where it is in use. */
private data class MyWidget(val doc: WidgetDocument, val placed: PlacedWidgetBinding?, val liveWallpaper: Boolean)

/** What the open sheet shows. */
private sealed interface Open {
    data class Gallery(val doc: WidgetDocument) : Open

    data class Mine(val docId: String, val placedId: Int?) : Open

    /** A still scene of the current set; [fromYours] edits the set's own scene rather than scene [scene] of the starters. */
    data class Still(val scene: Int, val fromYours: Boolean) : Open

    data class App(val glyph: String) : Open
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
    val tvm: ThemeViewModel = viewModel()
    val theme by tvm.theme.collectAsState()
    val apps by tvm.apps.collectAsState()
    val wallRecord by tvm.wallRecord.collectAsState()
    val configuring = state.configureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    var tabName by rememberSaveable { mutableStateOf(Shelf.WIDGETS.name) }
    // A launcher filling a slot only wants widgets.
    val shelf = if (configuring) Shelf.WIDGETS else Shelf.valueOf(tabName)
    // The segment the user picked on each tab; a tab they haven't touched follows opensOnYours.
    var picked by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var wallFilter by rememberSaveable { mutableStateOf(WALL_ALL) }
    var sizeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var iconChip by rememberSaveable { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Open?>(null) }
    var pasteClip by remember { mutableStateOf<String?>(null) }
    var showPaste by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showThemes by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showApiConnections by rememberSaveable { mutableStateOf(false) }
    var apiPrefillBlueprint by remember { mutableStateOf<ApiBlueprint?>(null) }
    val report: (String) -> Unit = vm::showMessage
    val exportTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) tvm.exportIcons(theme, uri, report) }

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
    val myWalls = remember(mine) { mine.filter { shelfFor(it.doc) == Shelf.WALLPAPERS }.sortedByDescending { it.liveWallpaper } }
    val myWidgets = remember(mine) { mine.filter { shelfFor(it.doc) == Shelf.WIDGETS } }
    val widgetGallery = remember(state.gallery) { state.gallery.filter { shelfFor(it) == Shelf.WIDGETS } }
    val myApps = remember(apps) { apps.distinctBy { it.glyph } }
    val stillHome = stillOnHome(wallRecord, state.systemWallpaperId, stillScene(theme))

    fun yoursCount(s: Shelf) =
        when (s) {
            Shelf.WALLPAPERS -> myWalls.size + 1 // the set's still wallpaper is always the user's
            Shelf.WIDGETS -> myWidgets.size
            Shelf.ICONS -> myApps.size
        }

    fun show(s: Shelf, yours: Boolean) {
        tabName = s.name
        picked = picked + (s.name to yours)
    }

    fun copyShareLink(doc: WidgetDocument) {
        val link = WidgetCodec.encodeShareLink(doc, DEFAULT_STUDIO_BASE_URL + "open")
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

    // A still scene becomes the current set's wallpaper, then Android's Home wallpaper.
    fun setStill(d: AlloyTheme) {
        val next = theme.copy(wall = d.wall, seed = d.seed, horizon = d.horizon, wallPalette = d.wallPalette)
        tvm.update(next)
        tvm.setHomeWallpaper(next) {
            report(it)
            vm.reloadAll()
        }
    }

    // Theme parts land in the current set; widgets also go to the user's widgets, and the set is kept in My sets.
    // A v2 look's built-in or edited pieces go to the user's widgets like a scanned one; a live wallpaper opens its own sheet.
    fun addThemeParts(received: AlloyTheme, parts: List<String>) {
        val wallDoc = state.incomingWallpaper
        val pieces = state.incomingPieces
        val themeParts = parts.filter {
            when (it) {
                "wallpaper" -> wallDoc == null
                "widgets" -> !(received.clockHidden && received.musicHidden)
                else -> true
            }
        }
        val kept = state.incomingFitsTheme
        if (themeParts.isNotEmpty()) {
            if (!tvm.isKept()) tvm.saveSet()
            val next = ThemeCodec.mergeParts(theme, received, themeParts)
            tvm.update(next)
            if (kept) tvm.saveSet(received)
            if ("widgets" in themeParts) {
                if (!next.clockHidden) vm.saveToLibrary(ThemeWidgets.clock(next), quiet = true)
                if (!next.musicHidden) vm.saveToLibrary(ThemeWidgets.music(next), quiet = true)
            }
        }
        if ("widgets" in parts) pieces.forEach { vm.saveToLibrary(it, quiet = true) }
        vm.dismissIncomingTheme()
        report("Added from “${received.name}”." + if (kept) " The whole set is in Themes › My sets." else "")
        showThemes = false
        show(shelfForPart(parts.first()), true)
        if ("wallpaper" in parts && wallDoc != null) vm.offer(wallDoc)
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
            Crossfade(shelf, animationSpec = tween(180), label = "tab") { s ->
                val count = yoursCount(s)
                val yours = opensOnYours(picked[s.name], count)
                LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = pad, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.fillMaxSize()) {
                    item(key = "top", span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            TopBar(configuring, theme, onThemes = { showThemes = true }) { showSettings = true }
                            Text(if (configuring) "Choose a widget" else s.label, style = AlloyType.PageTitle, modifier = Modifier.padding(start = 2.dp, top = 20.dp))
                            val sub =
                                when {
                                    !state.loaded -> ""
                                    !yours -> when (s) {
                                        Shelf.WALLPAPERS -> "Live ones move and update. Still ones are set once, after Alloy asks."
                                        Shelf.WIDGETS -> "Tap one to put it on your Home screen."
                                        Shelf.ICONS -> "One style for all your apps. Tap a style to use it."
                                    }
                                    s == Shelf.WALLPAPERS -> {
                                        val live = myWalls.firstOrNull { it.liveWallpaper }?.doc?.name
                                        val onHome = live ?: WALL_NAMES.getOrNull(theme.wall)?.takeIf { stillHome == true }
                                        wallSummary(onHome, count - if (onHome != null) 1 else 0)
                                    }
                                    s == Shelf.WIDGETS -> mineSummary(myWidgets.count { it.doc.id in onHomeIds }, myWidgets.count { it.doc.id !in onHomeIds })
                                    else -> ""
                                }
                            if (sub.isNotEmpty()) Text(sub, style = AlloyType.Body, modifier = Modifier.padding(start = 2.dp, top = 10.dp))
                            if (state.loaded) Segment(yours, count) { show(s, it) }
                            if (state.loaded && !yours) {
                                when (s) {
                                    Shelf.WALLPAPERS -> ChipRow {
                                        val live = state.gallery.count { it.kind == DocumentKind.WALLPAPER }
                                        for ((key, label) in listOf(WALL_ALL to "All ${live + WALL_NAMES.size}", WALL_LIVE to "Live $live", WALL_STILL to "Still ${WALL_NAMES.size}")) {
                                            item(key) { FilterChip(label, wallFilter == key) { wallFilter = key } }
                                        }
                                    }
                                    Shelf.WIDGETS -> ChipRow {
                                        item("all") { FilterChip("All ${widgetGallery.size}", sizeFilter == null) { sizeFilter = null } }
                                        items(sizeChips(widgetGallery), key = { it }) { size -> FilterChip(size, sizeFilter == size) { sizeFilter = size } }
                                    }
                                    Shelf.ICONS -> ChipRow {
                                        val sel = iconChip ?: iconPaletteOf(theme)
                                        items(iconPaletteChips(theme), key = { "p_$it" }) { p ->
                                            FilterChip(p.ifEmpty { "Default" }, sel == p, if (p == APP_COLORS) emptyList() else paletteDots(p)) { iconChip = p }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (!state.loaded) {
                        // Nothing yet: the first load fills the shelves.
                    } else if (s == Shelf.WALLPAPERS && !yours) {
                        items(wallItems(state.gallery, wallFilter), key = { if (it is WallItem.Live) "wl_${it.doc.id}" else "ws_${(it as WallItem.Still).scene}" }, span = { GridItemSpan(2) }) { w ->
                            when (w) {
                                is WallItem.Live ->
                                    WallTile(w.doc.name, live = true, status = "Live now".takeIf { isLive(w.doc) }, onClick = { open = Open.Gallery(w.doc) }) { m ->
                                        WidgetPicture(w.doc, previewCtx, vm, m, contentScale = ContentScale.Crop)
                                    }
                                is WallItem.Still ->
                                    WallTile(WALL_NAMES[w.scene], live = false, status = null, onClick = { open = Open.Still(w.scene, false) }) { m ->
                                        StillPicture(theme.copy(wall = w.scene), tvm, 360, 560, m)
                                    }
                            }
                        }
                    } else if (s == Shelf.WALLPAPERS) {
                        items(myWalls, key = { "yw_${it.doc.id}" }, span = { GridItemSpan(maxLineSpan) }) { w ->
                            YoursRow(
                                name = w.doc.name,
                                spec = "Live",
                                status = if (w.liveWallpaper) "Live now" else "Not set",
                                statusOn = w.liveWallpaper,
                                action = if (w.liveWallpaper) "Edit" else "Set",
                                onOpen = { open = Open.Mine(w.doc.id, null) },
                                onAction = { if (w.liveWallpaper) open = Open.Mine(w.doc.id, null) else add(w.doc) },
                            ) { m -> WidgetPicture(w.doc, previewCtx, vm, m, contentScale = ContentScale.Crop) }
                        }
                        item(key = "yw_still", span = { GridItemSpan(maxLineSpan) }) {
                            YoursRow(
                                name = "${WALL_NAMES.getOrElse(theme.wall) { "" }} · ${theme.wallPalette ?: theme.palette}",
                                spec = "Still · From ${theme.name}",
                                status = stillHome?.let { if (it) "On Home" else "Not set" },
                                statusOn = stillHome == true,
                                action = if (stillHome == true) "Edit" else "Set",
                                onOpen = { open = Open.Still(theme.wall, true) },
                                onAction = { open = Open.Still(theme.wall, true) },
                            ) { m -> StillPicture(theme, tvm, 180, 280, m) }
                        }
                        item(key = "goto", span = { GridItemSpan(maxLineSpan) }) { GotoGallery { show(s, false) } }
                    } else if (s == Shelf.WIDGETS && !yours) {
                        items(filterBySize(widgetGallery, sizeFilter), key = { "g_${it.id}" }, span = { GridItemSpan(gallerySpan(it)) }) { doc ->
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
                    } else if (s == Shelf.WIDGETS && myWidgets.isEmpty()) {
                        item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Widgets you add show up here.", style = AlloyType.Body, textAlign = TextAlign.Center)
                                CopperButton("See starters", null, { show(s, false) }, Modifier.padding(top = 16.dp).width(220.dp))
                            }
                        }
                    } else if (s == Shelf.WIDGETS) {
                        items(myWidgets, key = { "m_${it.doc.id}" }, span = { GridItemSpan(gallerySpan(it.doc)) }) { w ->
                            MineTile(w, previewCtx, vm, configuring, onAdd = { add(w.doc) }) { open = Open.Mine(w.doc.id, w.placed?.appWidgetId) }
                        }
                        item(key = "goto", span = { GridItemSpan(maxLineSpan) }) { GotoGallery { show(s, false) } }
                    } else if (!yours) {
                        val palette = iconChip ?: iconPaletteOf(theme)
                        items(ThemeCodec.finishes, key = { "f_$it" }, span = { GridItemSpan(2) }) { f ->
                            val styled = withIconStyle(theme, f, palette)
                            IconStyleCard(styled, f, previewGlyphs(myApps), inUse = theme.finish == f && iconPaletteOf(theme) == palette, tvm = tvm) {
                                tvm.update(styled)
                                report("Your icons are now ${iconStyleLine(styled)}")
                            }
                        }
                    } else {
                        item(key = "pack", span = { GridItemSpan(maxLineSpan) }) {
                            PackCard(theme, myApps, tvm, onChangeStyle = { show(s, false) }, onExport = { exportTree.launch(null) })
                        }
                        item(key = "apps_head", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Your apps", style = AlloyType.Label, modifier = Modifier.weight(1f))
                                val edited = myApps.count { it.glyph in theme.overrides }
                                if (edited > 0) Text("$edited EDITED", style = AlloyType.Spec)
                            }
                        }
                        if (myApps.isEmpty()) {
                            item(key = "no_apps", span = { GridItemSpan(maxLineSpan) }) { Text("Alloy has no matching icons for your apps yet.", style = AlloyType.Body) }
                        } else {
                            items(myApps, key = { "a_${it.glyph}" }) { a -> AppCell(theme, a, tvm) { open = Open.App(a.glyph) } }
                        }
                        item(key = "apps_foot", span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                if (myApps.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(AlloyCopper))
                                        Text("Own color · tap an app to change it", style = AlloyType.Small, modifier = Modifier.padding(start = 7.dp))
                                    }
                                }
                                TextButton({ tvm.refreshShortcuts(theme, report) }, Modifier.padding(top = 6.dp)) {
                                    Text("Restyle shortcuts on Home", style = AlloyType.Pill, color = AlloyCopperText)
                                }
                            }
                        }
                    }
                }
            }
            Dock(
                shelf = shelf,
                showTabs = !configuring,
                onTab = { tabName = it.name },
                onScan = { showScanner = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // Sheets: one at a time. A theme or widget arriving from a link or a Home tap wins over one opened in the list.
    val incoming = state.incomingDoc
    val inspecting = state.inspectingPlaced
    val added = state.added
    val incomingTheme = state.incomingTheme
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
                    show(shelfFor(added.document), true)
                    open = Open.Mine(added.document.id, added.appWidgetId)
                },
                onDismiss = vm::dismissAdded,
            )
        incomingTheme != null && !configuring ->
            ThemePartsSheet(incomingTheme, state.incomingThemeParts, state.incomingOffered, state.incomingWallpaper, state.incomingPieces, tvm, vm, previewCtx, onAdd = { addThemeParts(incomingTheme, it) }, onDismiss = vm::dismissIncomingTheme)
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
                onPrimary = {
                    // The link's widget is already in the user's list; show it where it was filed.
                    if (!configuring) show(shelfFor(incoming), true)
                    add(incoming, if (target != AppWidgetManager.INVALID_APPWIDGET_ID) target else state.configureWidgetId)
                },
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
        open is Open.Still -> {
            val o = open as Open.Still
            StillWallpaperSheet(
                start = if (o.fromYours) theme else theme.copy(wall = o.scene),
                setName = theme.name,
                tvm = tvm,
                wallpaperIsLive = state.wallpaperIsLive,
                onSet = ::setStill,
                onDismiss = { open = null },
            )
        }
        open is Open.App -> {
            val app = myApps.firstOrNull { it.glyph == (open as Open.App).glyph }
            if (app == null) {
                LaunchedEffect(Unit) { open = null }
            } else {
                AlloySheet({ open = null }) { AppSheetBody(theme, app, tvm, report) }
            }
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

    if (showSettings && !showApiConnections) {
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
                showApiConnections = true
            },
            onOpenWebStudio = {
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

    if (showThemes) {
        ThemeStudio(
            vm = vm,
            ctx = previewCtx,
            wallpaperIsLive = state.wallpaperIsLive,
            onScan = { showScanner = true },
            onClose = { showThemes = false },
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

/** The dashed "Want another one? See starters" row under a tab's Yours. */
@Composable
private fun GotoGallery(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                drawRoundRect(AlloyOutline, cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Want another one?", style = AlloyType.Meta, modifier = Modifier.weight(1f))
        Text("See starters", style = AlloyType.Pill, color = AlloyCopperText)
    }
}

/** Icons › Yours: the set's style on 8 of the user's apps, and what to do with it. */
@Composable
private fun PackCard(t: AlloyTheme, apps: List<ThemedApp>, tvm: ThemeViewModel, onChangeStyle: () -> Unit, onExport: () -> Unit) {
    // Only an installed pack built for this set can be picked in a launcher; Alloy can't see which pack a launcher uses.
    val installed by produceState(false, t.name) { value = tvm.packInstalled(t) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AlloySurface).border(1.dp, AlloyOutline, RoundedCornerShape(22.dp)).padding(14.dp)) {
        Text(iconStyleLine(t), style = AlloyType.WidgetName)
        Text(
            if (installed) "Pick “Alloy · ${t.name}” in your launcher's icon settings to use it."
            else "Export saves these icons as PNGs with the theme recipe. Shortcuts add themed icons to Home.",
            style = AlloyType.Small,
            modifier = Modifier.padding(top = 4.dp),
        )
        Box(Modifier.padding(top = 12.dp)) { IconGrid(t, previewGlyphs(apps), 8, tvm, 5.dp) }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniButton("Change style", primary = true, onClick = onChangeStyle)
            MiniButton("Export pack", primary = false, onClick = onExport)
        }
    }
}

/** Grid columns a widget takes on the shelf: its Home width in cells, up to the full row; wallpapers take half. */
private fun gallerySpan(doc: WidgetDocument): Int =
    if (doc.kind == DocumentKind.WALLPAPER) 2 else (doc.designWidthDp / 84f).roundToInt().coerceIn(1, 4)

/** Widgets › Yours subtitle: "Two on Home, one waiting." */
internal fun mineSummary(onHome: Int, waiting: Int): String =
    when {
        onHome == 0 && waiting == 0 -> ""
        onHome == 0 -> "${countWord(waiting)} waiting to go on Home."
        waiting == 0 -> when (onHome) {
            1 -> "One on Home."
            2 -> "Both on Home."
            else -> "All ${countWord(onHome).lowercase(Locale.US)} on Home."
        }
        else -> "${countWord(onHome)} on Home, ${countWord(waiting).lowercase(Locale.US)} waiting."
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
private fun TopBar(configuring: Boolean, theme: AlloyTheme, onThemes: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        // The adaptive icon's layers, cropped to their 72/108 safe zone.
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).semantics { contentDescription = "Alloy" }) {
            Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
        }
        Spacer(Modifier.weight(1f))
        if (!configuring) {
            // Themes: the current set's palette as three overlapping dots.
            Surface(onClick = onThemes, shape = CircleShape, color = AlloySurface.copy(alpha = 0.7f), border = BorderStroke(1.dp, AlloyOutline), modifier = Modifier.height(44.dp)) {
                Row(Modifier.padding(start = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                        paletteDots(theme.palette).forEach { c -> Box(Modifier.size(16.dp).clip(CircleShape).background(AlloySurface).padding(1.5.dp).clip(CircleShape).background(c)) }
                    }
                    Text("Themes", style = AlloyType.Pill, color = AlloyInk, modifier = Modifier.padding(start = 8.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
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

/** One of the user's widgets on the shelf: name, then On Home in green, or Not placed with an Add pill. */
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
                    else -> Text(if (isWallpaper) "Not in use" else "Not placed", style = AlloyType.Small, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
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

/** The floating bottom bar: Wallpapers, Widgets, Icons, then a round Scan. Pads by the real navigation bar (gesture or 3-button). */
@Composable
private fun Dock(shelf: Shelf, showTabs: Boolean, onTab: (Shelf) -> Unit, onScan: () -> Unit, modifier: Modifier = Modifier) {
    val reduce = rememberReducedMotion()
    Row(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to AlloyCanvas.copy(alpha = 0f), 0.46f to AlloyCanvas))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
        if (showTabs) {
            Surface(
                shape = CircleShape,
                color = AlloySurface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, AlloyOutline),
                shadowElevation = 12.dp,
                modifier = Modifier.weight(1f),
            ) {
                BoxWithConstraints(Modifier.padding(6.dp)) {
                    val tabW = maxWidth / Shelf.entries.size
                    // The highlight slides from tab to tab.
                    val x by animateDpAsState(tabW * shelf.ordinal, if (reduce) snap() else tween(260, easing = FastOutSlowInEasing), label = "tab")
                    Box(Modifier.offset(x = x).size(tabW, 52.dp).clip(CircleShape).background(AlloySurfaceTint))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        for (s in Shelf.entries) DockTab(s.icon(), s.label, s == shelf, Modifier.weight(1f)) { onTab(s) }
                    }
                }
            }
        }
        Column(
            Modifier.size(64.dp).copperFinish().clickable(role = Role.Button, onClick = onScan),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(ScanIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
            Text("Scan", style = AlloyType.Tab, color = Color.White, modifier = Modifier.padding(top = 3.dp))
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
