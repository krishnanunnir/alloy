package dev.vulcanlauncher.alloy.ui

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.withPreviewSamples
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.DEFAULT_STUDIO_BASE_URL
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyCanvas
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper
import dev.vulcanlauncher.alloy.ui.theme.AlloyGreen
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.AlloyWell
import java.util.Locale
import kotlin.math.roundToInt

/** What the open sheet shows. */
private sealed interface Open {
    data class Gallery(val doc: WidgetDocument) : Open

    data class Mine(val docId: String, val placedId: Int?) : Open

    /** A still scene; [fromYours] edits the set's own scene rather than scene [scene] of Starters. */
    data class Still(val scene: Int, val fromYours: Boolean) : Open

    data class App(val glyph: String) : Open

    /** A look's sheet; [saved] when it was opened from Saved for later. */
    data class Look(val look: AlloyLook, val saved: Boolean) : Open

    data object Icons : Open

    data object Palette : Open
}

/**
 * The app's home: Your screen (what's on the phone) and Starters (built-in looks and pieces), with Scan in the dock.
 * Sheets for a piece, a look, its setup steps, the palette and icons open over both.
 */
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
    val shortcuts by tvm.shortcutsOnHome.collectAsState()
    val configuring = state.configureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    var tabName by rememberSaveable { mutableStateOf<String?>(null) }
    var kindName by rememberSaveable { mutableStateOf(StarterKind.LOOKS.name) }
    // A launcher filling a slot only wants widgets.
    val kind = if (configuring) StarterKind.WIDGETS else StarterKind.valueOf(kindName)
    var query by rememberSaveable { mutableStateOf("") }
    var does by rememberSaveable { mutableStateOf<String?>(null) }
    var iconChip by rememberSaveable { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Open?>(null) }
    var pasteClip by remember { mutableStateOf<String?>(null) }
    var showPaste by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showThemes by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    // True when the setup screen opens from Set up, so it runs by itself; a resume from Your screen waits for a tap.
    var autoRun by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showApiConnections by rememberSaveable { mutableStateOf(false) }
    var apiPrefillBlueprint by remember { mutableStateOf<ApiBlueprint?>(null) }
    val report: (String) -> Unit = vm::showMessage
    val exportTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) tvm.exportIcons(theme, uri, report) }

    // Previews never show "Offline": empty weather, music and web feeds get sample data.
    val previewCtx = remember(state.telemetry) { state.telemetry.withPreviewSamples() }
    val connectedApiIds = remember(state.apiConnections) { state.apiConnections.map { it.id.lowercase(Locale.US) }.toSet() }

    // Everything the user has, once each: saved widgets, plus any placed one saved before this list existed.
    val mine = remember(state.userPresets, state.placedWidgets) {
        state.userPresets + state.placedWidgets.map { it.document }.filter { p -> state.userPresets.none { it.id == p.id } }.distinctBy { it.id }
    }
    val placedIds = remember(state.placedWidgets) { state.placedWidgets.associate { it.document.id to it.appWidgetId } }
    val liveId = state.activeWallpaper?.id?.takeIf { state.wallpaperIsLive }
    val stillHome = stillOnHome(wallRecord, state.systemWallpaperId, stillScene(theme))
    val packInstalled by produceState(false, theme.name) { value = tvm.packInstalled(theme) }
    val rows = remember(mine, placedIds, liveId, wallRecord, stillHome, theme, shortcuts, packInstalled, state.pictureRecord, state.systemWallpaperId) {
        screenRows(
            mine, placedIds, liveId,
            still = wallRecord?.let { "${WALL_NAMES.getOrElse(theme.wall) { "" }} · ${theme.wallPalette ?: theme.palette}" to stillHome },
            iconLine = "${iconsName(theme)} icons",
            iconsDetail = if (packInstalled) "Pick “Alloy · ${theme.name}” in your launcher" else iconPaletteOf(theme).ifEmpty { "App colors" },
            shortcutsOnHome = shortcuts,
            picture = state.pictureRecord?.takeIf { pictureIsNewer(it.first, wallRecord?.first) }?.let { it.second to (it.first == state.systemWallpaperId) },
        )
    }
    val myApps = remember(apps) { apps.distinctBy { it.glyph } }
    val lookNames = remember(state.looks) { state.looks.associate { it.first to it.second.name } }
    fun lookOf(id: String) = state.meta[id]?.second?.let(lookNames::get)
    fun doesOf(id: String) = state.meta[id]?.first.orEmpty()

    // Open on Your screen once anything is set up, else on Starters; after that, where the user left it.
    LaunchedEffect(state.loaded) {
        if (state.loaded && tabName == null) {
            tabName = (if (opensOnYourScreen(mine.size, wallRecord != null || state.pictureRecord != null, state.savedLooks.size, state.setup)) Tab.SCREEN else Tab.STARTERS).name
        }
    }
    val tab = if (configuring) Tab.STARTERS else tabName?.let(Tab::valueOf) ?: Tab.STARTERS

    fun copyShareLink(doc: WidgetDocument) {
        val link = WidgetCodec.encodeShareLink(doc, DEFAULT_STUDIO_BASE_URL + "open")
        if (link != null) {
            ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(doc.name, link))
            vm.showMessage("Link copied for \"${doc.name}\"")
        } else {
            vm.showMessage("\"${doc.name}\" is too large to share as a link")
        }
    }

    // One path for every "Add to Home": a wallpaper opens the system picker, a launcher-configure slot is filled, else a pin request.
    fun add(doc: WidgetDocument, targetWidgetId: Int = state.configureWidgetId) {
        if (doc.kind == DocumentKind.WALLPAPER && !configuring) {
            runCatching { ctx.startActivity(vm.applyAsLiveWallpaper(doc)) }
                .onFailure { vm.showMessage("Saved. Pick Alloy in your phone's wallpaper settings to use it.") }
        } else {
            vm.enableOnHome(doc, targetWidgetId, onConfiguredWidget)
        }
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

    // The palette pill: the still on Home, the icons and the theme clock and player follow the new palette at once.
    fun recolor(p: String) {
        val next = theme.followingPalette(p)
        tvm.update(next)
        if (stillHome == true) tvm.setHomeWallpaper(next) { vm.reloadAll() }
        vm.recolorThemeWidgets(next)
        if (shortcuts > 0) tvm.refreshShortcuts(next) {}
        report("Now in $p. Built-in widgets keep their fixed colors.")
    }

    // Setting up a look starts from the look's palette; a set the user changed is kept in the theme editor's My sets first.
    fun setUp(look: AlloyLook) {
        if (!tvm.isKept()) tvm.saveSet()
        tvm.update(theme.copy(name = look.name, palette = look.palette))
        vm.startSetup(look)
        autoRun = true
        showSetup = true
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
            val pad = PaddingValues(
                start = 16.dp + bars.calculateStartPadding(dir),
                end = 16.dp + bars.calculateEndPadding(dir),
                top = bars.calculateTopPadding(),
                // Clears the floating dock and the navigation bar under it.
                bottom = bars.calculateBottomPadding() + 112.dp,
            )
            // Each tab keeps its own list (and scroll); switching is a short cross-fade.
            Crossfade(tab, animationSpec = tween(180), label = "tab") { t ->
                LazyVerticalGrid(columns = GridCells.Fixed(4), contentPadding = pad, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.fillMaxSize()) {
                    item(key = "top", span = { GridItemSpan(maxLineSpan) }) {
                        TopBar(theme.palette.takeIf { t == Tab.SCREEN && !configuring }, onPalette = { open = Open.Palette }) { showSettings = true }
                    }
                    if (!state.loaded) return@LazyVerticalGrid
                    if (t == Tab.SCREEN) {
                        yourScreen(
                            state, rows, previewCtx, vm, tvm, theme,
                            onFinish = {
                                autoRun = false
                                showSetup = true
                            },
                            onRow = { r ->
                                open = when (r.kind) {
                                    RowKind.STILL -> Open.Still(theme.wall, true)
                                    // Alloy can't edit a downloaded picture, so its row opens nothing.
                                    RowKind.PICTURE -> null
                                    RowKind.ICONS -> Open.Icons
                                    else -> Open.Mine(r.id, r.placedId)
                                }
                            },
                            onLook = { open = Open.Look(it, saved = true) },
                            onStarters = { tabName = Tab.STARTERS.name },
                            mine = mine,
                            placedIds = placedIds,
                        )
                    } else {
                        item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                Text(if (configuring) "Choose a widget" else "Starters", style = AlloyType.PageTitle, modifier = Modifier.padding(start = 2.dp, top = 14.dp))
                                SearchField(query) { query = it }
                                if (!configuring) {
                                    ChipRow {
                                        items(StarterKind.entries, key = { it.name }) { k ->
                                            FilterChip(k.label, kind == k) {
                                                kindName = k.name
                                                does = null
                                            }
                                        }
                                    }
                                }
                                when (kind) {
                                    StarterKind.WALLPAPERS, StarterKind.WIDGETS -> {
                                        val chips = remember(state.gallery, state.meta, kind) {
                                            doesChips(state.gallery.filter { (it.kind == DocumentKind.WALLPAPER) == (kind == StarterKind.WALLPAPERS) }.map { doesOf(it.id) })
                                        }
                                        ChipRow {
                                            item("all") { SmallChip("All", does == null) { does = null } }
                                            items(chips, key = { it }) { d -> SmallChip(cap(d), does == d) { does = d } }
                                        }
                                    }
                                    StarterKind.ICONS -> ChipRow {
                                        val sel = iconChip ?: iconPaletteOf(theme)
                                        items(iconPaletteChips(theme), key = { "p_$it" }) { p ->
                                            FilterChip(p.ifEmpty { "Default" }, sel == p, if (p == APP_COLORS) emptyList() else paletteDots(p)) { iconChip = p }
                                        }
                                    }
                                    StarterKind.LOOKS -> {}
                                }
                            }
                        }
                        starters(
                            kind, query, does, state, theme, previewCtx, vm, tvm, myApps, placedIds, liveId,
                            iconPalette = iconChip ?: iconPaletteOf(theme),
                            lookOf = ::lookOf,
                            doesOf = ::doesOf,
                            onLook = { open = Open.Look(it, saved = false) },
                            onPiece = { open = Open.Gallery(it) },
                            onStill = { open = Open.Still(it, false) },
                            onIconStyle = { styled ->
                                tvm.update(styled)
                                if (shortcuts > 0) tvm.refreshShortcuts(styled) {}
                                report("Your icons are now ${iconStyleLine(styled)}")
                            },
                        )
                    }
                }
            }
            Dock(
                tab = tab,
                onTab = { tabName = it.name },
                onScan = { showScanner = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    val setup = state.setup
    if (showSetup && setup != null) {
        SetupScreen(
            setup, autoRun, previewCtx, vm, tvm,
            onClose = {
                showSetup = false
                tabName = Tab.SCREEN.name
            },
            onFinishLater = {
                showSetup = false
                tabName = Tab.SCREEN.name
                report("Saved. Finish setting up ${setup.look.name} from Your screen.")
            },
        )
    }

    // Sheets: one at a time. A look or widget arriving from a link or a Home tap wins over one opened in the list.
    val incoming = state.incomingDoc
    val inspecting = state.inspectingPlaced
    val added = state.added
    val incomingLook = state.incomingLook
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
                    tabName = Tab.SCREEN.name
                    open = Open.Mine(added.document.id, added.appWidgetId)
                },
                onDismiss = vm::dismissAdded,
            )
        incomingLook != null && !configuring ->
            LookSheet(
                incomingLook, scanned = true, host = state.incomingLookHost, preselected = state.incomingLookParts, previewCtx, vm, tvm,
                onSetUp = ::setUp,
                onSave = {
                    vm.saveLook(it)
                    tabName = Tab.SCREEN.name
                },
                onRemove = null,
                onDismiss = vm::dismissIncomingLook,
            )
        incoming != null -> {
            val target = state.incomingTargetWidgetId
            GallerySheet(
                doc = incoming,
                ctx = previewCtx,
                vm = vm,
                primaryLabel = when {
                    configuring -> "Use this widget"
                    target != AppWidgetManager.INVALID_APPWIDGET_ID -> "Update on Home"
                    incoming.kind == DocumentKind.WALLPAPER -> "Set as wallpaper"
                    else -> "Add to Home"
                },
                fromLink = true,
                connectedApiIds = connectedApiIds,
                onPrimary = {
                    // The link's widget is already on Your screen; show it there.
                    if (!configuring) tabName = Tab.SCREEN.name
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
            val doc = inspecting?.document ?: mine.firstOrNull { it.id == o?.docId }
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
                        if (doc.id in placedIds || doc.id == liveId) {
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
        open is Open.Look -> {
            val o = open as Open.Look
            LookSheet(
                o.look, scanned = false, host = null, preselected = ThemeCodec.PARTS, previewCtx, vm, tvm,
                onSetUp = ::setUp,
                onSave = {
                    vm.saveLook(it)
                    if (o.saved) open = null
                },
                onRemove = if (o.saved) ({ vm.removeSavedLook(o.look.name) }) else null,
                onDismiss = { open = null },
            )
        }
        open == Open.Icons ->
            IconsSheet(
                theme, myApps, tvm, packInstalled,
                onChangeStyle = {
                    open = null
                    tabName = Tab.STARTERS.name
                    kindName = StarterKind.ICONS.name
                },
                onExport = { exportTree.launch(null) },
                onApp = { open = Open.App(it) },
                onRestyle = { tvm.refreshShortcuts(theme, report) },
                onDismiss = { open = null },
            )
        open == Open.Palette ->
            AlloySheet({ open = null }) { close ->
                Text("Palette", style = AlloyType.SheetTitle)
                Text(
                    "Recolors your still wallpaper, icons and the theme clock and player at once. Built-in widgets keep their fixed colors.",
                    style = AlloyType.Body,
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                )
                Tones(theme.palette) { recolor(it) }
                TextButton({
                    close()
                    showThemes = true
                }, Modifier.padding(top = 14.dp)) { Text("Edit wallpaper scenes, clocks and icons ›", style = AlloyType.Pill, color = AlloyCopperText) }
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
            onOpenApiConnections = { showApiConnections = true },
            onOpenWebStudio = { onOpenWebStudio(vm.buildWebStudioUrl(null)) },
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

// ---------- Your screen (A1) ----------

private fun LazyGridScope.yourScreen(
    state: AlloyUiState,
    rows: List<ScreenRow>,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    theme: AlloyTheme,
    onFinish: () -> Unit,
    onRow: (ScreenRow) -> Unit,
    onLook: (AlloyLook) -> Unit,
    onStarters: () -> Unit,
    mine: List<WidgetDocument>,
    placedIds: Map<String, Int>,
) {
    val setup = state.setup
    item(key = "y_head", span = { GridItemSpan(maxLineSpan) }) {
        Column {
            Text("Your screen", style = AlloyType.PageTitle, modifier = Modifier.padding(start = 2.dp, top = 14.dp))
            val widgets = mine.filter { it.kind != DocumentKind.WALLPAPER }
            val sub = setup?.let(::setupLine) ?: mineSummary(widgets.count { it.id in placedIds }, widgets.count { it.id !in placedIds })
            if (sub.isNotEmpty()) Text(sub, style = AlloyType.Body, modifier = Modifier.padding(start = 2.dp, top = 6.dp))
        }
    }
    if (setup != null && !setup.finished) {
        item(key = "y_setup", span = { GridItemSpan(maxLineSpan) }) {
            val r = remember(setup.look) { vm.resolve(setup.look) }
            Row(Card.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LookPreview(setup.look, r, 72.dp, ctx, vm, tvm)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(piecesLeft(setup.pending), style = AlloyType.WidgetName)
                    Text(waitingLine(setup.steps[setup.current], setup.look, r), style = AlloyType.Small, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
                    MiniButton("Finish setup", primary = true, onClick = onFinish)
                }
            }
        }
    }
    item(key = "y_rows", span = { GridItemSpan(maxLineSpan) }) {
        Column {
            Sect("On your phone")
            Column(Card) {
                rows.forEachIndexed { i, r ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(AlloySurfaceTint))
                    ScreenRowView(r, mine.firstOrNull { it.id == r.id }, theme, ctx, vm, tvm) { onRow(r) }
                }
            }
            if (rows.size == 1 && state.savedLooks.isEmpty() && setup == null) {
                Text("Nothing from Alloy is on your Home screen yet. Pick a look to set it up in a few taps.", style = AlloyType.Body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
                CopperButton("See starters", null, onStarters, Modifier.padding(top = 14.dp))
            }
        }
    }
    if (state.savedLooks.isNotEmpty()) {
        item(key = "y_saved", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Sect("Saved for later · ${state.savedLooks.size}")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.savedLooks, key = { it.name }) { l ->
                        val r = remember(l) { vm.resolve(l) }
                        Column(Modifier.width(112.dp).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { onLook(l) }) {
                            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(StageWash).border(1.dp, AlloyOutline, RoundedCornerShape(18.dp)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                LookPreview(l, r, 56.dp, ctx, vm, tvm)
                            }
                            Text(l.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

private val Card = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AlloySurface).border(1.dp, AlloyOutline, RoundedCornerShape(20.dp))

@Composable
private fun Sect(label: String) {
    Text(label.uppercase(Locale.US), style = AlloyType.Spec, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))
}

/** One row of Your screen: thumbnail, name, kind, and the state Alloy can check. */
@Composable
private fun ScreenRowView(r: ScreenRow, doc: WidgetDocument?, theme: AlloyTheme, ctx: FormulaContext, vm: AlloyViewModel, tvm: ThemeViewModel, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(AlloySurfaceTint), contentAlignment = Alignment.Center) {
            when (r.kind) {
                RowKind.LIVE_WALLPAPER -> doc?.let { WidgetPicture(it, ctx, vm, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                RowKind.STILL -> StillPicture(theme, tvm, 132, 132, Modifier.fillMaxSize())
                RowKind.PICTURE -> {}
                RowKind.WIDGET -> doc?.let { WidgetPicture(it, ctx, vm, Modifier.padding(3.dp).fillMaxWidth().aspectRatio(docAspect(it))) }
                RowKind.ICONS -> Box(Modifier.padding(5.dp)) { IconGrid(theme, previewGlyphs(emptyList()).take(4), 2, tvm, 2.dp) }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(r.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(r.detail, style = AlloyType.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (r.status != null) StatusLine(r.status, r.on)
    }
}

/** Your icons: the set's style on 8 apps, export, each app's own color, and themed shortcuts. */
@Composable
private fun IconsSheet(
    t: AlloyTheme,
    apps: List<ThemedApp>,
    tvm: ThemeViewModel,
    packInstalled: Boolean,
    onChangeStyle: () -> Unit,
    onExport: () -> Unit,
    onApp: (String) -> Unit,
    onRestyle: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlloySheet(onDismiss) {
        Text("Your icons", style = AlloyType.SheetTitle)
        Text(iconStyleLine(t), style = AlloyType.Meta, modifier = Modifier.padding(top = 4.dp))
        Text(
            if (packInstalled) "Pick Alloy in your launcher's icon pack settings once — changes here update live in Vulcan." else "Alloy styles its Home shortcuts and the icon export with this style. Alloy can't see which icon pack your launcher uses.",
            style = AlloyType.Small,
            modifier = Modifier.padding(top = 8.dp),
        )
        Box(Modifier.padding(top = 14.dp)) { IconGrid(t, previewGlyphs(apps), 8, tvm, 5.dp) }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniButton("Change style", primary = true, onClick = onChangeStyle)
            MiniButton("Export pack", primary = false, onClick = onExport)
        }
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Your apps", style = AlloyType.Label, modifier = Modifier.weight(1f))
            val edited = apps.count { it.glyph in t.overrides }
            if (edited > 0) Text("$edited EDITED", style = AlloyType.Spec)
        }
        if (apps.isEmpty()) {
            Text("Alloy has no matching icons for your apps yet.", style = AlloyType.Body)
        } else {
            for (row in apps.chunked(4)) {
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { a -> Box(Modifier.weight(1f)) { AppCell(t, a, tvm) { onApp(a.glyph) } } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(AlloyCopper))
                Text("Own color · tap an app to change it", style = AlloyType.Small, modifier = Modifier.padding(start = 7.dp))
            }
        }
        TextButton(onRestyle, Modifier.padding(top = 6.dp)) { Text("Restyle shortcuts on Home", style = AlloyType.Pill, color = AlloyCopperText) }
    }
}

// ---------- Starters (A2/A3) ----------

private fun LazyGridScope.starters(
    kind: StarterKind,
    query: String,
    does: String?,
    state: AlloyUiState,
    theme: AlloyTheme,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    apps: List<ThemedApp>,
    placedIds: Map<String, Int>,
    liveId: String?,
    iconPalette: String,
    lookOf: (String) -> String?,
    doesOf: (String) -> List<String>,
    onLook: (AlloyLook) -> Unit,
    onPiece: (WidgetDocument) -> Unit,
    onStill: (Int) -> Unit,
    onIconStyle: (AlloyTheme) -> Unit,
) {
    when (kind) {
        StarterKind.LOOKS -> {
            val docs = state.gallery.associateBy { it.id }
            // A look is found by its name, its palette and what its pieces are and do.
            val looks = filterStarters(state.looks.map { it.second }, query, null, { emptyList() }) { l ->
                val ids = l.widgets.mapNotNull { (it as? dev.vulcanlauncher.alloy.model.LookWidget.Preset)?.id } +
                    listOfNotNull((l.wallpaper as? dev.vulcanlauncher.alloy.model.LookWallpaper.Preset)?.id)
                searchText(l.name, l.palette, l.icons?.finish, *ids.flatMap { id -> listOfNotNull(docs[id]?.name, docs[id]?.let(::gridLabel)) + doesOf(id) }.toTypedArray())
            }
            items(looks, key = { "l_${it.name}" }, span = { GridItemSpan(2) }) { l ->
                val r = remember(l) { vm.resolve(l) }
                LookCard(l, r, ctx, vm, tvm) { onLook(l) }
            }
            if (looks.isEmpty()) noMatch(query)
        }
        StarterKind.WALLPAPERS -> {
            val all = wallItems(state.gallery)
            val list = filterStarters(all, query, does, { if (it is WallItem.Live) doesOf(it.doc.id) else emptyList() }) {
                when (it) {
                    is WallItem.Live -> searchText(it.doc.name, "live wallpaper", lookOf(it.doc.id), *doesOf(it.doc.id).toTypedArray())
                    is WallItem.Still -> searchText(WALL_NAMES[it.scene], "still wallpaper", theme.palette)
                }
            }
            items(list, key = { if (it is WallItem.Live) "wl_${it.doc.id}" else "ws_${(it as WallItem.Still).scene}" }, span = { GridItemSpan(2) }) { w ->
                when (w) {
                    is WallItem.Live ->
                        WallTile(w.doc.name, live = true, status = "Live now".takeIf { w.doc.id == liveId }, spec = lookOf(w.doc.id), onClick = { onPiece(w.doc) }) { m ->
                            WidgetPicture(w.doc, ctx, vm, m, contentScale = ContentScale.Crop)
                        }
                    is WallItem.Still ->
                        WallTile(WALL_NAMES[w.scene], live = false, status = null, spec = "Still", onClick = { onStill(w.scene) }) { m ->
                            StillPicture(theme.copy(wall = w.scene), tvm, 360, 560, m)
                        }
                }
            }
            if (list.isEmpty()) noMatch(query)
        }
        StarterKind.WIDGETS -> {
            val widgets = state.gallery.filter { it.kind != DocumentKind.WALLPAPER }
            val list = filterStarters(widgets, query, does, { doesOf(it.id) }) { d -> searchText(d.name, gridLabel(d), lookOf(d.id), *doesOf(d.id).toTypedArray()) }
            items(list, key = { "g_${it.id}" }, span = { GridItemSpan(gallerySpan(it)) }) { doc ->
                WidgetTile(doc, ctx, vm, onClick = { onPiece(doc) }) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(doc.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (doc.id in placedIds) StatusLine("On Home", true, Modifier.padding(top = 6.dp))
                        }
                        val spec = listOfNotNull(gridLabel(doc), lookOf(doc.id).takeIf { gallerySpan(doc) > 2 }).joinToString(" · ")
                        Text(spec.uppercase(Locale.US), style = AlloyType.Spec, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (list.isEmpty()) noMatch(query)
        }
        StarterKind.ICONS -> {
            val usedBy = state.looks.groupBy({ it.second.icons?.finish }, { it.second.name })
            val list = ThemeCodec.finishes.filter { f -> matches(query, searchText(f, "icons", *usedBy[f].orEmpty().toTypedArray())) }
            items(list, key = { "f_$it" }, span = { GridItemSpan(2) }) { f ->
                val styled = withIconStyle(theme, f, iconPalette)
                IconStyleCard(styled, f, previewGlyphs(apps), inUse = theme.finish == f && theme.iconStyle == null && iconPaletteOf(theme) == iconPalette, from = usedBy[f]?.firstOrNull(), tvm = tvm) { onIconStyle(styled) }
            }
            if (list.isEmpty()) noMatch(query)
        }
    }
}

private fun LazyGridScope.noMatch(query: String) {
    item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
        Text(if (query.isBlank()) "Nothing here yet." else "Nothing matches “${query.trim()}”.", style = AlloyType.Body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
    }
}

/** One search over names, what pieces do, sizes ("4x2") and looks. */
@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).height(46.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).border(1.dp, AlloyOutline, RoundedCornerShape(14.dp)).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SearchIcon, contentDescription = null, tint = AlloyInkMuted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(start = 9.dp)) {
            if (value.isEmpty()) Text("Search looks and pieces", style = AlloyType.Body)
            BasicTextField(
                value, onChange,
                singleLine = true,
                textStyle = AlloyType.Body.copy(color = AlloyInk),
                cursorBrush = SolidColor(AlloyCopper),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search looks and pieces" },
            )
        }
        if (value.isNotEmpty()) TextButton({ onChange("") }) { Text("Clear", style = AlloyType.Pill, color = AlloyInkMuted) }
    }
}

/** The second, quieter chip row ("does"): sand when on. */
@Composable
private fun SmallChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(32.dp).clip(CircleShape).background(if (on) AlloyWell else Color.Transparent).border(1.dp, if (on) AlloyWell else AlloyOutline, CircleShape)
            .selectable(on, role = Role.RadioButton, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = AlloyType.Action, color = if (on) AlloyInk else AlloyInkMuted) }
}

/** Grid columns a widget takes in Starters: its Home width in cells, up to the full row; wallpapers take half. */
private fun gallerySpan(doc: WidgetDocument): Int =
    if (doc.kind == DocumentKind.WALLPAPER) 2 else (doc.designWidthDp / 84f).roundToInt().coerceIn(1, 4)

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

/** Logo, then (on Your screen) the palette pill, then Settings. */
@Composable
private fun TopBar(palette: String?, onPalette: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        // The adaptive icon's layers, cropped to their 72/108 safe zone.
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).semantics { contentDescription = "Alloy" }) {
            Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
        }
        Spacer(Modifier.weight(1f))
        if (palette != null) {
            Surface(onClick = onPalette, shape = CircleShape, color = AlloySurface.copy(alpha = 0.8f), border = BorderStroke(1.dp, AlloyOutline), modifier = Modifier.height(44.dp).semantics { contentDescription = "Palette, $palette" }) {
                Row(Modifier.padding(start = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                        paletteDots(palette).forEach { c -> Box(Modifier.size(16.dp).clip(CircleShape).background(AlloySurface).padding(1.5.dp).clip(CircleShape).background(c)) }
                    }
                    Text(palette, style = AlloyType.Pill, color = AlloyInk, modifier = Modifier.padding(start = 8.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        Surface(onClick = onSettings, shape = CircleShape, color = AlloySurface.copy(alpha = 0.7f), border = BorderStroke(1.dp, AlloyOutline), modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = AlloyInk, modifier = Modifier.size(20.dp)) }
        }
    }
}

/** A widget in Starters at its Home size, casting a shadow in its own colour, with [caption] under it. */
@Composable
private fun WidgetTile(doc: WidgetDocument, ctx: FormulaContext, vm: AlloyViewModel, onClick: () -> Unit, caption: @Composable () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    // No clip here: the shadow spills past the tile. A press scales it a little instead of a ripple.
    Column(Modifier.graphicsLayer { scaleX = s; scaleY = s }.clickable(press, indication = null, role = Role.Button, onClick = onClick)) {
        WidgetPicture(doc, ctx, vm, Modifier.fillMaxWidth().aspectRatio(docAspect(doc)), shadow = { it.glow })
        Box(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp)) { caption() }
    }
}

/** The floating bottom bar: Your screen and Starters, then a round Scan. Pads by the real navigation bar (gesture or 3-button). */
@Composable
private fun Dock(tab: Tab, onTab: (Tab) -> Unit, onScan: () -> Unit, modifier: Modifier = Modifier) {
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
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = AlloySurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, AlloyOutline),
            shadowElevation = 12.dp,
            modifier = Modifier.weight(1f),
        ) {
            BoxWithConstraints(Modifier.padding(5.dp)) {
                val tabW = maxWidth / Tab.entries.size
                // The highlight slides from tab to tab.
                val x by animateDpAsState(tabW * tab.ordinal, if (reduce) snap() else tween(260, easing = FastOutSlowInEasing), label = "tab")
                Box(Modifier.offset(x = x).size(tabW, 54.dp).clip(RoundedCornerShape(17.dp)).background(AlloyWell))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (t in Tab.entries) DockTab(if (t == Tab.SCREEN) HomeIcon else StartersIcon, t.label, t == tab, Modifier.weight(1f)) { onTab(t) }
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
        modifier.height(54.dp).clip(RoundedCornerShape(17.dp)).selectable(selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = AlloyType.Tab, color = tint, modifier = Modifier.padding(top = 4.dp))
    }
}
