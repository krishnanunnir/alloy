package dev.vulcanlauncher.alloy.ui

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.vulcanlauncher.alloy.formula.withPreviewSamples
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.DEFAULT_STUDIO_BASE_URL
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import dev.vulcanlauncher.alloy.ui.theme.ProvideField
import dev.vulcanlauncher.alloy.ui.theme.ProvideWhite
import java.util.Locale

/** What is open over the workspace, besides the screens that arrive from outside (links, Home taps, pins). */
internal sealed interface Open {
    data class Gallery(val doc: WidgetDocument) : Open

    data class Mine(val docId: String, val placedId: Int?) : Open

    /** A still scene; [fromYours] edits the set's own scene rather than scene [scene] of Starters. */
    data class Still(val scene: Int, val fromYours: Boolean) : Open

    data class App(val glyph: String) : Open

    /** Looks to page through, starting at [start]; [saved] when they are the Saved for later ones. */
    data class Look(val looks: List<AlloyLook>, val start: Int, val saved: Boolean) : Open

    data object Icons : Open

    data object Colors : Open
}

/**
 * The app: Your screen with independent piece pickers and optional presets.
 * Full screens (a look, its setup, a widget, Colors, the theme editor, the scanner) and a few white sheets open over both.
 */
@Composable
fun AppShell(
    state: AlloyUiState,
    vm: AlloyViewModel,
    onOpenWebStudio: (String) -> Unit,
    onRequestCalendarPerm: () -> Unit,
    onRequestBluetoothPerm: () -> Unit = {},
    onRequestActivityPerm: () -> Unit = {},
    onRequestAudioPerm: () -> Unit = {},
    onRequestNotifPerm: () -> Unit = {},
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
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var kindName by rememberSaveable { mutableStateOf(StarterKind.LOOKS.name) }
    // A launcher filling a slot only wants widgets.
    val kind = if (configuring) StarterKind.WIDGETS else StarterKind.valueOf(kindName)
    var query by rememberSaveable { mutableStateOf("") }
    var does by rememberSaveable { mutableStateOf<String?>(null) }
    var iconChip by rememberSaveable { mutableStateOf<String?>(null) }
    val open = vm.open
    var pasteClip by rememberSaveable { mutableStateOf<String?>(null) }
    var showPaste by rememberSaveable { mutableStateOf(false) }
    var showScanner by rememberSaveable { mutableStateOf(false) }
    var showThemes by rememberSaveable { mutableStateOf(false) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    // True when the setup screen opens from Set up, so it runs by itself; a resume from Your screen waits for a tap.
    var autoRun by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var settingsPageName by rememberSaveable { mutableStateOf(SettingsPage.INDEX.name) }
    var showApiConnections by rememberSaveable { mutableStateOf(false) }
    var apiPrefillBlueprint by remember { mutableStateOf<ApiBlueprint?>(null) }

    fun openSettings(page: SettingsPage = SettingsPage.INDEX) {
        settingsPageName = page.name
        showSettings = true
    }

    // Any NEW externally opened widget/look link or Home tap dismisses open modal sheets & overlays
    // so it is never hidden behind them. remember (not rememberSaveable) so process death never
    // restores a stale high watermark that would block dismissing a fresh incoming event.
    var lastHandledIncomingSeq by remember { mutableStateOf(state.incomingEventSeq) }
    LaunchedEffect(state.incomingEventSeq) {
        if (state.incomingEventSeq > lastHandledIncomingSeq) {
            lastHandledIncomingSeq = state.incomingEventSeq
            showSettings = false
            settingsPageName = SettingsPage.INDEX.name
            showApiConnections = false
            apiPrefillBlueprint = null
            showPaste = false
            showScanner = false
            showThemes = false
            showSetup = false
            vm.open = null
            if (state.incomingDoc != null || state.incomingLook != null) {
                vm.dismissAdded()
                vm.dismissPlacedInspector()
            }
        }
    }
    LaunchedEffect(state.backupRestoredSeq) {
        if (state.backupRestoredSeq > 0L) tvm.reload()
    }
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
    val settingScene by tvm.settingScene.collectAsState()
    LaunchedEffect(settingScene, wallRecord, state.systemWallpaperId) {
        settingScene?.let { if (stillOnHome(wallRecord, state.systemWallpaperId, it) == true) tvm.wallSettled() }
    }
    val stillHome = if (settingScene == stillScene(theme)) true else stillOnHome(wallRecord, state.systemWallpaperId, stillScene(theme))
    val packInstalled by produceState(false, theme.name) { value = tvm.packInstalled(theme) }
    val picture = state.pictureRecord?.takeIf { pictureIsNewer(it.first, wallRecord?.first) }?.let { it.second to (it.first == state.systemWallpaperId) }
    val rows = remember(mine, placedIds, liveId, wallRecord, stillHome, theme, shortcuts, packInstalled, picture) {
        screenRows(
            mine, placedIds, liveId,
            still = wallRecord?.let { "${WALL_NAMES.getOrElse(theme.wall) { "" }} · ${theme.wallPalette ?: theme.palette}" to stillHome },
            iconLine = "${iconsName(theme)} icons",
            iconsDetail = if (packInstalled) "Pick “${dev.vulcanlauncher.alloy.host.IconPackProvider.packLabel(theme)}” in your launcher" else iconPaletteOf(theme).ifEmpty { "Default colors" },
            shortcutsOnHome = shortcuts,
            picture = picture,
        )
    }
    val myApps = remember(apps) { apps.distinctBy { it.glyph } }
    val chosen by tvm.iconsChosen.collectAsState()
    val hasIcons = chosen || shortcuts > 0 || packInstalled ||
        state.setup?.steps?.any { it.kind == StepKind.ICONS && it.state == StepState.DONE } == true
    val occupied = buildSet {
        if (liveId != null || stillHome == true || picture?.second == true) add("wallpaper")
        if (placedIds.isNotEmpty()) add("widgets")
        if (hasIcons) add("icons")
    }
    val yours = YourScreenInput(
        state, theme, rows, mine, placedIds, liveId, stillHome,
        pictureOn = picture?.second == true,
        iconsOnPhone = hasIcons,
        photoPreview = rememberPhotoPreview(state.pictureRecord.takeIf { picture?.second == true }),
    )

    fun openPicker(target: StarterKind?) {
        kindName = (target ?: StarterKind.LOOKS).name
        query = ""
        does = null
        iconChip = null
        pickerOpen = true
    }
    val choosePhoto = rememberPhotoPicker(vm) { pickerOpen = false }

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
            vm.prepareLiveWallpaper(doc) { intent ->
                runCatching { ctx.startActivity(intent) }
                    .onFailure { vm.showMessage("Saved. Pick Alloy in your phone's wallpaper settings to use it.") }
            }
        } else {
            vm.enableOnHome(doc, targetWidgetId, onConfiguredWidget)
        }
    }

    // A still scene becomes the current set's wallpaper, then Android's Home wallpaper.
    fun setStill(d: AlloyTheme) {
        val next = theme.copy(wall = d.wall, seed = d.seed, horizon = d.horizon, wallPalette = d.wallPalette)
        tvm.update(next)
        pickerOpen = false
        tvm.setHomeWallpaper(next) {
            report(it)
            vm.reloadAll()
        }
    }

    // Colors: a palette recolors the still on Home, the icons and the theme clock and player at once.
    // Default only gives every icon its app's own color back; the wallpaper and widgets stay as they are.
    fun chooseColors(choice: String) {
        iconChip = null
        if (choice == APP_COLORS) {
            val next = theme.withAppIconColors()
            tvm.update(next)
            vm.recolorSetup(choice)
            if (shortcuts > 0) tvm.refreshShortcuts(next) {}
            return
        }
        val next = theme.followingPalette(choice)
        tvm.update(next)
        if (stillHome == true) tvm.setHomeWallpaper(next) { vm.reloadAll() }
        vm.recolorSetup(choice)
        vm.recolorThemeWidgets(next)
        if (shortcuts > 0) tvm.refreshShortcuts(next) {}
    }

    // Setting up a look starts from the look's palette; a set the user changed is kept in the theme editor's My sets first.
    // A look that ships app colors keeps them: the icons step merges its icons, appColors included.
    fun setUp(look: AlloyLook) {
        iconChip = null
        if (!tvm.isKept()) tvm.saveSet()
        // Applied steps merge their own colors. Changing the base would recolor retained pieces.
        if (occupied.isEmpty()) tvm.update(theme.copy(name = look.name, palette = look.palette))
        vm.startSetup(look)
        autoRun = true
        showSetup = true
        vm.open = null
    }

    // A gap or "Add X" on Your screen: the tap is the consent, so that one step runs at once.
    fun addStep(i: Int) {
        vm.selectSetupStep(i)
        autoRun = true
        showSetup = true
    }

    fun openPaste() {
        pasteClip = ctx.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        showPaste = true
    }

    fun openVault(b: ApiBlueprint) {
        apiPrefillBlueprint = b
        showApiConnections = true
    }

    val setup = state.setup
    val incoming = state.incomingDoc
    val inspecting = state.inspectingPlaced
    val added = state.added
    val incomingLook = state.incomingLook?.takeIf { !configuring }
    val fullScreen = (showSetup && setup != null) || added != null || incomingLook != null || incoming != null || inspecting != null ||
        open is Open.Mine || open is Open.Gallery || open is Open.Look || open == Open.Colors || showThemes || showScanner

    val home = remember(theme.palette) { fieldOf(theme.palette) }
    ProvideField(Color(home.field), Color(home.ink)) {
        StatusBarIcons(true)
        Column(Modifier.fillMaxSize().background(if (!pickerOpen && !configuring) LocalField.current.field else Ground).then(if (fullScreen) Modifier.clearAndSetSemantics {} else Modifier)) {
            Crossfade(pickerOpen || configuring, modifier = Modifier.weight(1f), animationSpec = tween(180), label = "picker") { picking ->
                if (!picking) {
                    Box(Modifier.fillMaxSize().background(LocalField.current.field)) {
                        if (state.loaded) {
                            YourScreen(
                                yours, previewCtx, vm, tvm,
                                onSettings = { openSettings() },
                                onColors = { vm.open = Open.Colors },
                                onAddStep = ::addStep,
                                onAdd = { add(it) },
                                onRow = { r ->
                                    vm.open = when (r.kind) {
                                        RowKind.STILL -> Open.Still(theme.wall, true)
                                        // Alloy can't edit a downloaded picture, so its row opens nothing.
                                        RowKind.PICTURE -> null
                                        RowKind.ICONS -> Open.Icons
                                        else -> Open.Mine(r.id, r.placedId)
                                    }
                                },
                                onSaved = { vm.open = Open.Look(state.savedLooks, it, saved = true) },
                                onStarters = ::openPicker,
                                onScan = { showScanner = true },
                            )
                        }
                    }
                } else {
                    ProvideWhite {
                        if (state.loaded) {
                            StartersScreen(
                                StartersInput(state, theme, configuring, kind, query, does, iconChip ?: iconPaletteOf(theme), myApps, placedIds, liveId),
                                previewCtx, vm, tvm,
                                onBack = { pickerOpen = false },
                                onChoosePhoto = choosePhoto,
                                onResetIcons = {
                                    tvm.markIconsChosen(false)
                                    state.setup?.steps?.indexOfFirst { it.kind == StepKind.ICONS && it.state == StepState.DONE }
                                        ?.takeIf { it >= 0 }?.let { vm.setStep(it, StepState.SKIPPED) }
                                    pickerOpen = false
                                    report("Your launcher controls app icons. Existing shortcuts are unchanged.")
                                },
                                onQuery = { query = it },
                                onDoes = { does = it },
                                onIconPalette = { iconChip = it },
                                onLook = { looks, i -> vm.open = Open.Look(looks, i, saved = false) },
                                onPiece = { vm.open = Open.Gallery(it) },
                                onStill = { vm.open = Open.Still(it, false) },
                                onPicture = { pic ->
                                    vm.setBundledPictureWallpaper(
                                        pic,
                                        onSet = { pickerOpen = false },
                                        onFail = report,
                                    )
                                },
                                onIconStyle = { styled ->
                                    tvm.update(styled)
                                    if (shortcuts > 0) tvm.refreshShortcuts(styled) {}
                                    tvm.markIconsChosen(true)
                                    pickerOpen = false
                                    report("Selected ${iconStyleLine(styled)}")
                                },
                            )
                        }
                    }
                }
            }
        }

        // Full screens: one at a time. A look or widget arriving from a link or a Home tap wins over one opened in the app.
        when {
            incomingLook != null ->
                LookScreen(
                    listOf(incomingLook), 0, scanned = true, host = state.incomingLookHost, preselected = state.incomingLookParts, previewCtx, vm, tvm,
                    onSetUp = {
                        vm.dismissIncomingLook()
                        setUp(it)
                    },
                    onSave = {
                        vm.saveLook(it)
                        pickerOpen = false
                    },
                    onRemove = null,
                    onDismiss = vm::dismissIncomingLook,
                )
            incoming != null -> {
                val target = state.incomingTargetWidgetId
                GalleryScreen(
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
                    hasWeatherCity = state.prefs.hasWeatherCity,
                    onPrimary = {
                        // The link's widget is already on Your screen; show it there.
                        if (!configuring) pickerOpen = false
                        add(incoming, if (target != AppWidgetManager.INVALID_APPWIDGET_ID) target else state.configureWidgetId)
                    },
                    onOpenApiVault = ::openVault,
                    onSetWeatherCity = { openSettings(SettingsPage.WEATHER) },
                    onOpenAccessSettings = { openSettings(SettingsPage.ACCESS) },
                    onDismiss = vm::dismissIncoming,
                )
            }
            showSetup && setup != null ->
                SetupScreen(
                    setup, autoRun, previewCtx, vm, tvm,
                    hasWeatherCity = state.prefs.hasWeatherCity,
                    onSetWeatherCity = { openSettings(SettingsPage.WEATHER) },
                    onClose = {
                        showSetup = false
                        pickerOpen = false
                    },
                    onFinishLater = {
                        showSetup = false
                        pickerOpen = false
                        report("Saved. Finish setting up ${setup.look.name} from Your screen.")
                    },
                )
            added != null ->
                AddedScreen(
                    binding = added,
                    ctx = previewCtx,
                    vm = vm,
                    hasWeatherCity = state.prefs.hasWeatherCity,
                    onSetWeatherCity = { openSettings(SettingsPage.WEATHER) },
                    onOpenAccessSettings = { openSettings(SettingsPage.ACCESS) },
                    onGoHome = {
                        vm.dismissAdded()
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    },
                    onMakeItYours = {
                        vm.dismissAdded()
                        pickerOpen = false
                        vm.open = Open.Mine(added.document.id, added.appWidgetId)
                    },
                    onDismiss = vm::dismissAdded,
                )
            inspecting != null || open is Open.Mine -> {
                val o = open as? Open.Mine
                val placed = inspecting ?: o?.placedId?.let { id -> state.placedWidgets.firstOrNull { it.appWidgetId == id } }
                val doc = inspecting?.document ?: mine.firstOrNull { it.id == o?.docId }
                val dismiss = {
                    if (inspecting != null) vm.dismissPlacedInspector()
                    vm.open = null
                }
                if (doc == null) {
                    LaunchedEffect(Unit) { dismiss() }
                } else {
                    MyWidgetScreen(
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
                        onRemove =
                            if (!yours.canRemove(doc.id)) {
                                null
                            } else {
                                {
                                    vm.deletePreset(doc.id)
                                    dismiss()
                                }
                            },
                        onOpenApiVault = ::openVault,
                        onSetWeatherCity = { openSettings(SettingsPage.WEATHER) },
                        onOpenAccessSettings = { openSettings(SettingsPage.ACCESS) },
                        onDismiss = dismiss,
                    )
                }
            }
            open is Open.Gallery -> {
                val doc = open.doc
                GalleryScreen(
                    doc = doc,
                    ctx = previewCtx,
                    vm = vm,
                    primaryLabel = if (configuring) "Use this widget" else if (doc.kind == DocumentKind.WALLPAPER) "Set as wallpaper" else "Add to Home",
                    fromLink = false,
                    connectedApiIds = connectedApiIds,
                    hasWeatherCity = state.prefs.hasWeatherCity,
                    onPrimary = {
                        add(doc)
                        vm.open = null
                    },
                    onOpenApiVault = ::openVault,
                    onSetWeatherCity = { openSettings(SettingsPage.WEATHER) },
                    onOpenAccessSettings = { openSettings(SettingsPage.ACCESS) },
                    onDismiss = { vm.open = null },
                )
            }
            open is Open.Look -> {
                val o = open
                LookScreen(
                    o.looks, o.start, scanned = false, host = null, preselected = ThemeCodec.PARTS, previewCtx, vm, tvm,
                    onSetUp = ::setUp,
                    onSave = {
                        vm.saveLook(it)
                        if (o.saved) vm.open = null
                    },
                    occupiedParts = occupied,
                    onRemove = if (o.saved) ({ l ->
                        vm.removeSavedLook(l.name)
                        vm.open = null
                    }) else null,
                    onDismiss = { vm.open = null },
                )
            }
            open == Open.Colors -> {
                val (spec, _) = rememberHomeSpec(yours, vm)
                val clockOn = state.placedWidgets.any { it.document.name == "${theme.name} · Clock" }
                val playerOn = state.placedWidgets.any { it.document.name == "${theme.name} · Music" }
                val wall = when {
                    liveId != null -> WallNow.LIVE
                    picture?.second == true -> WallNow.PICTURE
                    stillHome == true -> WallNow.STILL
                    else -> WallNow.OTHER
                }
                ColorsScreen(
                    theme, spec,
                    line = if (colorChoice(theme) == APP_COLORS) DEFAULT_COLORS_LINE else colorsLine(wall, clockOn, playerOn),
                    ctx = previewCtx, vm = vm, tvm = tvm,
                    onPick = ::chooseColors,
                    onEditThemes = {
                        vm.open = null
                        showThemes = true
                    },
                    onDone = { vm.open = null },
                )
            }
        }

        if (showThemes) {
            ProvideWhite {
                ThemeStudio(
                    vm = vm,
                    ctx = previewCtx,
                    wallpaperIsLive = state.wallpaperIsLive,
                    onScan = { showScanner = true },
                    onClose = { showThemes = false },
                )
            }
        }

        if (showScanner) {
            ScannerScreen(
                onResult = { text ->
                    vm.importFromLink(text) { ok ->
                        if (ok) {
                            showScanner = false
                            showThemes = false
                        }
                    }
                },
                onPasteInstead = {
                    showScanner = false
                    openPaste()
                },
                onClose = { showScanner = false },
            )
        }

        // White sheets.
        when {
            open is Open.Still -> {
                val o = open as Open.Still
                StillWallpaperSheet(
                    start = if (o.fromYours) theme else theme.copy(wall = o.scene),
                    setName = theme.name,
                    tvm = tvm,
                    wallpaperIsLive = state.wallpaperIsLive,
                    onSet = ::setStill,
                    onDismiss = { vm.open = null },
                )
            }
            open is Open.App -> {
                val app = myApps.firstOrNull { it.glyph == open.glyph }
                if (app == null) LaunchedEffect(Unit) { vm.open = null } else AlloySheet({ vm.open = Open.Icons }) { AppSheetBody(theme, app, tvm, report) }
            }
            open == Open.Icons ->
                IconsSheet(
                    theme, myApps, tvm, packInstalled,
                    statusMessage = state.statusMessage,
                    onChangeStyle = {
                        vm.open = null
                        openPicker(StarterKind.ICONS)
                    },
                    onExport = {
                        try {
                            exportTree.launch(null)
                        } catch (_: ActivityNotFoundException) {
                            report("No file picker app is available on this device")
                        }
                    },
                    onApp = { vm.open = Open.App(it) },
                    onRestyle = { tvm.refreshShortcuts(theme, report) },
                    onDismiss = { vm.open = null },
                )
        }

        if (showPaste) {
            ProvideWhite {
                PasteSheet(
                    clip = pasteClip,
                    ctx = previewCtx,
                    vm = vm,
                    statusMessage = state.statusMessage,
                    onOpen = { raw ->
                        vm.importFromLink(raw.trim()) { ok ->
                            if (ok) {
                                showPaste = false
                                showThemes = false
                            }
                        }
                    },
                    onDismiss = { showPaste = false },
                )
            }
        }

        if (showSettings && !showApiConnections) {
            ProvideWhite {
                SettingsSheet(
                    state = state,
                    vm = vm,
                    initialPage = SettingsPage.valueOf(settingsPageName),
                    onRequestCalendarPerm = onRequestCalendarPerm,
                    onRequestBluetoothPerm = onRequestBluetoothPerm,
                    onRequestActivityPerm = onRequestActivityPerm,
                    onRequestAudioPerm = onRequestAudioPerm,
                    onRequestNotifPerm = onRequestNotifPerm,
                    onPickWallpaperBackdrop = onPickWallpaperBackdrop,
                    onExportBackupPack = onExportBackupPack,
                    onImportBackupPack = onImportBackupPack,
                    onOpenApiConnections = { showApiConnections = true },
                    onOpenWebStudio = { onOpenWebStudio(vm.buildWebStudioUrl(null)) },
                    onDismiss = {
                        showSettings = false
                        settingsPageName = SettingsPage.INDEX.name
                    },
                )
            }
        }

        if (showApiConnections) {
            ProvideWhite {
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
        }
    }
}
