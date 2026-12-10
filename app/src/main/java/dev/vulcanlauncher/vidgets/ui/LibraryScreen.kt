package dev.vulcanlauncher.vidgets.ui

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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.data.AppPrefs
import dev.vulcanlauncher.vidgets.data.PlacedWidgetBinding
import dev.vulcanlauncher.vidgets.data.UpdateMode
import dev.vulcanlauncher.vidgets.data.VulcanNotificationListener
import dev.vulcanlauncher.vidgets.host.WidgetUpdateCoordinator
import dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer
import dev.vulcanlauncher.vidgets.formula.FormulaContext
import dev.vulcanlauncher.vidgets.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.vidgets.model.ApiBlueprint
import dev.vulcanlauncher.vidgets.model.DocumentKind
import dev.vulcanlauncher.vidgets.model.GlobalType
import dev.vulcanlauncher.vidgets.model.MarketplaceItem
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.model.withGlobalValue
import dev.vulcanlauncher.vidgets.render.CanvasRenderer
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCanvas
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobalt
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltLine
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltSoft
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsGreen
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInk
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInkMuted
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsOutline
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageBot
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageMid
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageTop
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurface
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurfaceTint
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsWell
import java.util.Locale
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

private val QUICK_SWATCHES =
    listOf("#2563EB", "#E8721C", "#121417", "#16A34A", "#DC2626", "#7C3AED", "#D97706", "#0D9488", "#FFFFFF")

private data class SheetRequest(
    val doc: WidgetDocument,
    val author: String = "Vidgets",
    val subtitle: String = "",
    val placedWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val isIncomingBridge: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: VidgetsUiState,
    vm: VidgetsViewModel,
    onImportFile: () -> Unit,
    onExportVwgt: (WidgetDocument) -> Unit,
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
    // 0 = Market (Showcase Deck / Browse Grid), 1 = Saved (Web & Imported), 2 = Enabled (Active Home + Bridge Hub)
    var activeTab by remember { mutableIntStateOf(0) }
    var marketBrowseGrid by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showApiConnections by remember { mutableStateOf(false) }
    var apiPrefillBlueprint by remember { mutableStateOf<ApiBlueprint?>(null) }
    var sheetRequest by remember { mutableStateOf<SheetRequest?>(null) }

    val marketplaceItems =
        remember(state.builtinPresets, state.communityItems) {
            val heroIds = listOf("preset_daily_command_bento", "preset_word_clock")
            val heroes = heroIds.mapNotNull { id -> state.builtinPresets.firstOrNull { it.id == id } }
            val orderedBuiltins =
                (heroes + state.builtinPresets.filterNot { it.id in heroIds }).map { doc ->
                    MarketplaceItem(
                        id = doc.id,
                        document = doc,
                        author = doc.author.ifBlank { "Vidgets Curated" },
                        description = doc.description,
                        isCommunity = false,
                    )
                }
            state.communityItems + orderedBuiltins
        }

    fun copyShareLink(doc: WidgetDocument) {
        val link = WidgetCodec.encodeShareLink(doc, state.prefs.studioUrl)
        if (link != null) {
            ctx.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText(doc.name, link))
            vm.showMessage("Share link copied for \"${doc.name}\"")
        } else {
            onExportVwgt(doc)
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(VidgetsCanvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        // Airy daylight top bar: Vidgets wordmark + Market | Saved | Enabled pill + Settings
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = if (configuring) "Enable" else "Vidgets",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = VidgetsInk,
                    maxLines = 1,
                )
            }

            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(VidgetsWell)
                        .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tabs = listOf("Market", "Saved", "Enabled")
                tabs.forEachIndexed { idx, label ->
                    val active = activeTab == idx
                    val pillBg by animateColorAsState(if (active) VidgetsSurface else Color.Transparent, label = "pillBg")
                    val textCol by animateColorAsState(if (active) VidgetsInk else VidgetsInkMuted, label = "pillTxt")
                    val countSuffix =
                        when {
                            idx == 1 && state.userPresets.isNotEmpty() -> " (${state.userPresets.size})"
                            idx == 2 && state.placedWidgets.isNotEmpty() -> " (${state.placedWidgets.size})"
                            else -> ""
                        }
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(pillBg)
                                .clickable { activeTab = idx }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$label$countSuffix",
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = textCol,
                            maxLines = 1,
                        )
                    }
                }
            }

            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Bridge & Privacy Settings", tint = VidgetsInk, modifier = Modifier.size(21.dp))
            }
        }

        when (activeTab) {
            0 ->
                MarketplaceTab(
                    items = marketplaceItems,
                    browseGrid = marketBrowseGrid,
                    onToggleBrowseMode = { marketBrowseGrid = !marketBrowseGrid },
                    loadingCommunity = state.loadingCommunity,
                    offlineOnly = state.prefs.offlineOnly,
                    ctx = state.telemetry,
                    vm = vm,
                    configuring = configuring,
                    onSyncMarketplace = { vm.refreshMarketplace(silent = false) },
                    onOpenDetail = { item ->
                        sheetRequest =
                            SheetRequest(
                                doc = item.document,
                                author = item.author,
                                subtitle = item.description,
                            )
                    },
                    onEnableNow = { item -> vm.enableOnHome(item.document, onConfiguredWidget = onConfiguredWidget) },
                    onRemixOnWeb = { item -> onOpenWebStudio(vm.buildWebStudioUrl(item.document)) },
                    onShare = { item -> copyShareLink(item.document) },
                )

            1 ->
                SavedLibraryTab(
                    state = state,
                    vm = vm,
                    configuring = configuring,
                    onOpenWebStudio = { onOpenWebStudio(vm.buildWebStudioUrl(null)) },
                    onImportFile = onImportFile,
                    onPasteLink = { showPasteDialog = true },
                    onOpenDoc = { doc ->
                        sheetRequest = SheetRequest(doc = doc, author = doc.author.ifBlank { "Saved Widget" })
                    },
                    onEnableDoc = { doc -> vm.enableOnHome(doc, onConfiguredWidget = onConfiguredWidget) },
                    onRemixDoc = { doc -> onOpenWebStudio(vm.buildWebStudioUrl(doc)) },
                )

            else ->
                EnabledBridgeTab(
                    state = state,
                    vm = vm,
                    onBrowseMarket = { activeTab = 0 },
                    onOpenWebStudio = { onOpenWebStudio(vm.buildWebStudioUrl(null)) },
                    onOpenApiVault = { showApiConnections = true },
                    onOpenSettings = { showSettings = true },
                    onRequestCalendarPerm = onRequestCalendarPerm,
                    onRequestBluetoothPerm = onRequestBluetoothPerm,
                    onRequestActivityPerm = onRequestActivityPerm,
                    onPickWallpaperBackdrop = onPickWallpaperBackdrop,
                    onExportBackupPack = onExportBackupPack,
                    onImportBackupPack = onImportBackupPack,
                    onInspectPlaced = { b ->
                        sheetRequest =
                            SheetRequest(
                                doc = b.document,
                                author = "Enabled on Home · #${b.appWidgetId}",
                                placedWidgetId = b.appWidgetId,
                            )
                    },
                    onRemixPlaced = { b -> onOpenWebStudio(vm.buildWebStudioUrl(b.document, b.appWidgetId)) },
                )
        }
    }

    // Incoming widget from deep link (`vidgets://import#w=...`), file, or share sheet
    val activeSheet =
        when {
            state.incomingDoc != null ->
                SheetRequest(
                    doc = state.incomingDoc,
                    author = state.incomingDoc.author.ifBlank { "From Web Studio" },
                    subtitle =
                        if (state.incomingTargetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            "Matches your placed Home #${state.incomingTargetWidgetId} widget."
                        } else {
                            "Previewing live with your phone's real sensors & data."
                        },
                    placedWidgetId = state.incomingTargetWidgetId,
                    isIncomingBridge = true,
                )
            state.inspectingPlaced != null ->
                SheetRequest(
                    doc = state.inspectingPlaced.document,
                    author = "Enabled on Home · #${state.inspectingPlaced.appWidgetId}",
                    placedWidgetId = state.inspectingPlaced.appWidgetId,
                )
            else -> sheetRequest
        }

    activeSheet?.let { req ->
        WidgetBridgeSheet(
            request = req,
            state = state,
            vm = vm,
            configuring = configuring,
            onDismiss = {
                if (state.incomingDoc != null) vm.dismissIncoming()
                if (state.inspectingPlaced != null) vm.dismissPlacedInspector()
                sheetRequest = null
            },
            onEnableOrUpdate = { tweaked ->
                if (tweaked.kind == DocumentKind.WALLPAPER && !configuring && req.placedWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val intent = vm.applyAsLiveWallpaper(tweaked)
                    runCatching { ctx.startActivity(intent) }
                        .onFailure { vm.showMessage("Saved live wallpaper — open system Wallpaper picker to activate") }
                } else if (req.placedWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && !configuring) {
                    vm.updatePlacedWidget(req.placedWidgetId, tweaked)
                } else {
                    val targetId = if (req.placedWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) req.placedWidgetId else state.configureWidgetId
                    vm.enableOnHome(tweaked, targetWidgetId = targetId, onConfiguredWidget = onConfiguredWidget)
                }
                sheetRequest = null
            },
            onSetAsWallpaper = { tweaked ->
                val intent = vm.applyAsLiveWallpaper(tweaked)
                runCatching { ctx.startActivity(intent) }
                    .onFailure { vm.showMessage("Saved live wallpaper — open system Wallpaper picker to activate") }
                sheetRequest = null
            },
            onSetAsStandBy = { tweaked ->
                val intent = vm.applyAsStandByDream(tweaked)
                runCatching { ctx.startActivity(intent) }
                    .onFailure { vm.showMessage("Saved StandBy clock — enable Vidgets StandBy in Display → Screen Saver") }
                sheetRequest = null
            },
            onPinAsNewCopy = { tweaked ->
                vm.enableOnHome(tweaked, targetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID, onConfiguredWidget = onConfiguredWidget)
                sheetRequest = null
            },
            onSaveOnly = { tweaked ->
                vm.saveToLibrary(tweaked)
                if (state.incomingDoc != null) vm.dismissIncoming()
                sheetRequest = null
            },
            onRemixOnWeb = { tweaked ->
                onOpenWebStudio(vm.buildWebStudioUrl(tweaked, req.placedWidgetId))
            },
            onShareLink = { tweaked -> copyShareLink(tweaked) },
            onExportVwgt = { tweaked -> onExportVwgt(tweaked) },
            onOpenApiVault = { bp ->
                apiPrefillBlueprint = bp
                showApiConnections = true
            },
        )
    }

    if (showPasteDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = VidgetsSurface,
            title = { Text("Import from Web Studio", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste vidgets://, #w= link, or JSON") },
                    minLines = 4,
                    maxLines = 8,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.importFromText(raw)
                        showPasteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                ) { Text("Preview & Enable") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showSettings) {
        SettingsSheet(
            state = state,
            vm = vm,
            onRequestCalendarPerm = onRequestCalendarPerm,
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
}

@Composable
private fun MarketplaceTab(
    items: List<MarketplaceItem>,
    browseGrid: Boolean,
    onToggleBrowseMode: () -> Unit,
    loadingCommunity: Boolean,
    offlineOnly: Boolean,
    ctx: FormulaContext,
    vm: VidgetsViewModel,
    configuring: Boolean,
    onSyncMarketplace: () -> Unit,
    onOpenDetail: (MarketplaceItem) -> Unit,
    onEnableNow: (MarketplaceItem) -> Unit,
    onRemixOnWeb: (MarketplaceItem) -> Unit,
    onShare: (MarketplaceItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Compact mode & catalog bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onToggleBrowseMode,
                    shape = RoundedCornerShape(99.dp),
                    color = VidgetsSurface,
                    border = BorderStroke(1.dp, VidgetsOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (browseGrid) Icons.Default.ViewCarousel else Icons.Default.GridView,
                            contentDescription = null,
                            tint = VidgetsInk,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (browseGrid) "Showcase Deck" else "Browse All (${items.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = VidgetsInk,
                        )
                    }
                }
            }

            if (!offlineOnly) {
                Surface(
                    onClick = onSyncMarketplace,
                    shape = RoundedCornerShape(99.dp),
                    color = VidgetsSurface,
                    border = BorderStroke(1.dp, VidgetsOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Default.CloudDownload,
                            contentDescription = "Sync community catalog",
                            tint = VidgetsCobalt,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (loadingCommunity) "Syncing..." else "Sync Feed",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = VidgetsCobalt,
                        )
                    }
                }
            }
        }

        if (!browseGrid) {
            FullStageMarketplaceDeck(
                items = items,
                ctx = ctx,
                vm = vm,
                configuring = configuring,
                onCustomize = onOpenDetail,
                onEnable = onEnableNow,
                onRemixOnWeb = onRemixOnWeb,
                onShare = onShare,
            )
        } else {
            MarketplaceBrowseGrid(
                items = items,
                ctx = ctx,
                vm = vm,
                onOpenDetail = onOpenDetail,
            )
        }
    }
}

@Composable
private fun FullStageMarketplaceDeck(
    items: List<MarketplaceItem>,
    ctx: FormulaContext,
    vm: VidgetsViewModel,
    configuring: Boolean,
    onCustomize: (MarketplaceItem) -> Unit,
    onEnable: (MarketplaceItem) -> Unit,
    onRemixOnWeb: (MarketplaceItem) -> Unit,
    onShare: (MarketplaceItem) -> Unit,
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { items.size })
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    VerticalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val item = items[page]
        val doc = item.document
        val nextItem = items.getOrNull((page + 1) % items.size)
        val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
        val preview =
            remember(doc, ctx, density) {
                CanvasRenderer.renderToBitmap(
                    doc = doc,
                    ctx = ctx,
                    widthDp = doc.designWidthDp,
                    heightDp = doc.designHeightDp,
                    density = density.coerceIn(1.75f, 2.5f),
                    imageResolver = { k -> vm.loadAssetBitmap(k) },
                    fontResolver = { k -> vm.loadCustomFont(k) },
                )
            }
        val aspect = (doc.designWidthDp / doc.designHeightDp).coerceIn(0.65f, 4.2f)

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)
                    .graphicsLayer {
                        val s = 1f - 0.04f * pageOffset
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.16f * pageOffset
                    },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(VidgetsStageTop, VidgetsStageMid, VidgetsStageBot)))
                        .border(1.dp, VidgetsOutline, RoundedCornerShape(28.dp)),
            ) {
                // Top-left category / community badge + Top-right progress dots
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${(page + 1).toString().padStart(2, '0')} / ${items.size.toString().padStart(2, '0')}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = VidgetsInk,
                            letterSpacing = 0.8.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (item.isCommunity) VidgetsCobaltSoft else VidgetsSurface,
                            border = BorderStroke(1.dp, if (item.isCommunity) VidgetsCobaltLine else VidgetsOutline),
                        ) {
                            Text(
                                text = if (item.isCommunity) "COMMUNITY" else doc.category.uppercase(Locale.US),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (item.isCommunity) VidgetsCobalt else VidgetsInkMuted,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                    DeckProgressDots(current = page, total = items.size)
                }

                // Hero Widget Preview + Right Action Rail
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 12.dp, top = 52.dp, bottom = 104.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val widthFraction =
                            when {
                                aspect <= 1.15f -> 0.82f
                                aspect <= 1.8f -> 0.94f
                                else -> 0.98f
                            }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(widthFraction)
                                    .aspectRatio(aspect)
                                    .shadow(
                                        elevation = 16.dp,
                                        shape = RoundedCornerShape(24.dp),
                                        ambientColor = Color(0x22121417),
                                        spotColor = Color(0x28121417),
                                    )
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { onCustomize(item) },
                        ) {
                            Image(
                                bitmap = preview.bitmap.asImageBitmap(),
                                contentDescription = doc.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    // Vertical thumb-reachable Bridge Rail: Enable / Globals / Web / Share
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RailActionButton(
                            icon = Icons.AutoMirrored.Filled.AddToHomeScreen,
                            label = if (configuring) "Use" else "Enable",
                            primary = true,
                            onClick = { onEnable(item) },
                        )
                        RailActionButton(
                            icon = Icons.Default.Tune,
                            label = "Globals",
                            badgeCount = doc.globals.size,
                            onClick = { onCustomize(item) },
                        )
                        RailActionButton(
                            icon = Icons.Default.Language,
                            label = "Web",
                            tintOverride = VidgetsCobalt,
                            onClick = { onRemixOnWeb(item) },
                        )
                        RailActionButton(
                            icon = Icons.Default.Share,
                            label = "Share",
                            onClick = { onShare(item) },
                        )
                    }
                }

                // Floating pure-white Spec Dock
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = VidgetsSurface,
                        border = BorderStroke(1.dp, VidgetsOutline),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.name,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VidgetsInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${item.author} · ${doc.designWidthDp.toInt()}×${doc.designHeightDp.toInt()} dp · ${deps.summaryBadges().take(2).joinToString(" · ")}",
                                    fontSize = 11.5.sp,
                                    color = VidgetsInkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = { onCustomize(item) },
                                shape = RoundedCornerShape(99.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VidgetsInk, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(if (configuring) "Choose" else "Install", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (nextItem != null && items.size > 1) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage((page + 1) % items.size) }
                                    }
                                    .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = VidgetsInkMuted, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Swipe up · ${nextItem.document.name}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = VidgetsInkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketplaceBrowseGrid(
    items: List<MarketplaceItem>,
    ctx: FormulaContext,
    vm: VidgetsViewModel,
    onOpenDetail: (MarketplaceItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val categories =
        remember(items) {
            val cats = linkedSetOf("All")
            if (items.any { it.isCommunity }) cats += "Community"
            items.forEach { cats += it.document.category }
            cats.toList()
        }
    var selectedCat by remember { mutableStateOf("All") }

    val filtered =
        remember(items, selectedCat, query) {
            val q = query.trim().lowercase(Locale.US)
            items.filter { item ->
                val catOk =
                    when (selectedCat) {
                        "All" -> true
                        "Community" -> item.isCommunity
                        else -> item.document.category.equals(selectedCat, true)
                    }
                val qOk =
                    q.isEmpty() ||
                        item.document.name.lowercase(Locale.US).contains(q) ||
                        item.author.lowercase(Locale.US).contains(q) ||
                        item.document.category.lowercase(Locale.US).contains(q) ||
                        item.tags.any { it.lowercase(Locale.US).contains(q) }
                catOk && qOk
            }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search Marketplace widgets...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        )

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (cat in categories) {
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    shape = RoundedCornerShape(99.dp),
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VidgetsInk,
                            selectedLabelColor = Color.White,
                            containerColor = VidgetsSurface,
                            labelColor = VidgetsInkMuted,
                        ),
                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedCat == cat, borderColor = VidgetsOutline),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(filtered, key = { "${if (it.isCommunity) "c_" else "b_"}${it.id}" }) { item ->
                WidgetPreviewCard(
                    doc = item.document,
                    ctx = ctx,
                    vm = vm,
                    badge = "${if (item.isCommunity) "Community · " else ""}${item.author} · ${item.document.designWidthDp.toInt()}×${item.document.designHeightDp.toInt()} dp",
                    deletable = false,
                    onOpen = { onOpenDetail(item) },
                    onDelete = {},
                )
            }
        }
    }
}

@Composable
private fun SavedLibraryTab(
    state: VidgetsUiState,
    vm: VidgetsViewModel,
    configuring: Boolean,
    onOpenWebStudio: () -> Unit,
    onImportFile: () -> Unit,
    onPasteLink: () -> Unit,
    onOpenDoc: (WidgetDocument) -> Unit,
    onEnableDoc: (WidgetDocument) -> Unit,
    onRemixDoc: (WidgetDocument) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Web Studio Bridge Banner
        item(key = "web_studio_bridge_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = VidgetsSurface,
                border = BorderStroke(1.dp, VidgetsCobaltLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(VidgetsCobaltSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = VidgetsCobalt, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Make Widgets on the Web", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                            Text(
                                "Design visually with mouse & AI on Web Studio, then scan QR or tap Send to Phone.",
                                fontSize = 12.sp,
                                color = VidgetsInkMuted,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GridActionPill(Icons.Default.Language, "Open Web Studio", primary = true, onClick = onOpenWebStudio)
                        GridActionPill(Icons.Default.Link, "Paste Link", onClick = onPasteLink)
                        GridActionPill(Icons.Default.FileOpen, "Import File", onClick = onImportFile)
                    }
                }
            }
        }

        if (state.userPresets.isEmpty()) {
            item(key = "saved_empty") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = VidgetsSurface,
                    border = BorderStroke(1.dp, VidgetsOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = VidgetsInkMuted, modifier = Modifier.size(28.dp))
                        Text("No saved widgets yet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                        Text(
                            "Widgets you customize from Marketplace or send from Web Studio appear here ready to enable on Home.",
                            fontSize = 12.5.sp,
                            color = VidgetsInkMuted,
                        )
                    }
                }
            }
        } else {
            items(state.userPresets, key = { it.id }) { doc ->
                WidgetPreviewCard(
                    doc = doc,
                    ctx = state.telemetry,
                    vm = vm,
                    badge = "Saved · ${doc.designWidthDp.toInt()}×${doc.designHeightDp.toInt()} dp",
                    deletable = true,
                    actionLabel = if (configuring) "Use" else "Enable",
                    onPrimaryAction = { onEnableDoc(doc) },
                    onSecondaryAction = { onRemixDoc(doc) },
                    secondaryLabel = "Web",
                    onOpen = { onOpenDoc(doc) },
                    onDelete = { vm.deletePreset(doc.id) },
                )
            }
        }
    }
}

@Composable
private fun EnabledBridgeTab(
    state: VidgetsUiState,
    vm: VidgetsViewModel,
    onBrowseMarket: () -> Unit,
    onOpenWebStudio: () -> Unit,
    onOpenApiVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestCalendarPerm: () -> Unit,
    onRequestBluetoothPerm: () -> Unit,
    onRequestActivityPerm: () -> Unit,
    onPickWallpaperBackdrop: () -> Unit,
    onExportBackupPack: () -> Unit,
    onImportBackupPack: () -> Unit,
    onInspectPlaced: (PlacedWidgetBinding) -> Unit,
    onRemixPlaced: (PlacedWidgetBinding) -> Unit,
) {
    val ctx = LocalContext.current
    val hasCalendar = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    val hasBluetooth = dev.vulcanlauncher.vidgets.data.DeviceExtraTelemetry.hasBluetoothPermission(ctx)
    val hasUsage = dev.vulcanlauncher.vidgets.data.DeviceExtraTelemetry.hasUsageAccess(ctx)
    val hasSteps = dev.vulcanlauncher.vidgets.data.DeviceExtraTelemetry.hasActivityRecognition(ctx)
    val hasNotif = VulcanNotificationListener.isConnected
    val hasExactClock = WidgetUpdateCoordinator.canScheduleExactClockTicks(ctx)
    val connectedApiIds = remember(state.apiConnections) { state.apiConnections.map { it.id.lowercase(Locale.US) }.toSet() }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Android Bridge Health & Capabilities Card
        item(key = "bridge_status_hub") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = VidgetsSurface,
                border = BorderStroke(1.dp, VidgetsOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Android Bridge", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                            Text(
                                "Local sensors, API tokens & Home screen runtime",
                                fontSize = 11.5.sp,
                                color = VidgetsInkMuted,
                            )
                        }
                        Surface(
                            onClick = { vm.refreshNetworkDataNow() },
                            shape = RoundedCornerShape(99.dp),
                            color = VidgetsCobaltSoft,
                            border = BorderStroke(1.dp, VidgetsCobaltLine),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = VidgetsCobalt, modifier = Modifier.size(14.dp))
                                Text("Refresh", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = VidgetsCobalt)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BridgeStatusPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (hasExactClock) "Clock Sync OK" else "Fix Clock Sync",
                            active = hasExactClock,
                            onClick = {
                                if (!hasExactClock && Build.VERSION.SDK_INT >= 31) {
                                    val i =
                                        Intent(
                                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${ctx.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { ctx.startActivity(i) }
                                } else {
                                    onOpenSettings()
                                }
                            },
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.Api,
                            label = "API Vault (${state.apiConnections.size})",
                            active = state.apiConnections.isNotEmpty(),
                            onClick = onOpenApiVault,
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.Shield,
                            label = if (state.prefs.offlineOnly) "Offline Shield ON" else "Online Sync",
                            active = state.prefs.offlineOnly,
                            onClick = { vm.updatePrefs(state.prefs.copy(offlineOnly = !state.prefs.offlineOnly)) },
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (hasCalendar) "Calendar OK" else "Enable Calendar",
                            active = hasCalendar,
                            onClick = { if (!hasCalendar) onRequestCalendarPerm() else onOpenSettings() },
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (hasNotif) "Media OK" else "Enable Media",
                            active = hasNotif,
                            onClick = {
                                if (!hasNotif) {
                                    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } else {
                                    onOpenSettings()
                                }
                            },
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (hasBluetooth) "Bluetooth OK" else "Enable Bluetooth",
                            active = hasBluetooth,
                            onClick = { if (!hasBluetooth) onRequestBluetoothPerm() else onOpenSettings() },
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (hasUsage) "Screen Time OK" else "Screen Time",
                            active = hasUsage,
                            onClick = {
                                if (!hasUsage) {
                                    runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                } else {
                                    onOpenSettings()
                                }
                            },
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.CheckCircle,
                            label = if (hasSteps) "Steps OK" else "Enable Steps",
                            active = hasSteps,
                            onClick = { if (!hasSteps) onRequestActivityPerm() else onOpenSettings() },
                        )
                    }

                    HorizontalDivider(color = VidgetsOutline)

                    // LAN Live Hot-Reload + Transparent Backdrop + Full Library Backup
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.lanSync.running) "Live Sync Active · ${state.lanSync.url}" else "Desktop LAN Live Sync",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.lanSync.running) VidgetsCobalt else VidgetsInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text =
                                    if (state.lanSync.running) {
                                        "Token: ${state.lanSync.token} · Pushes: ${state.lanSync.pushCount}"
                                    } else {
                                        "Push Web Studio edits directly to Home over Wi-Fi"
                                    },
                                fontSize = 11.sp,
                                color = VidgetsInkMuted,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (state.lanSync.running) {
                                TextButton(
                                    onClick = {
                                        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                            ClipData.newPlainText("Vidgets Live Sync", "${state.lanSync.url} | ${state.lanSync.token}"),
                                        )
                                        vm.showMessage("Copied URL & token")
                                    },
                                ) { Text("Copy", fontSize = 11.5.sp) }
                            }
                            Switch(
                                checked = state.lanSync.running,
                                onCheckedChange = { vm.toggleLanHotReload() },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BridgeStatusPill(
                            icon = Icons.Default.FileOpen,
                            label = if (state.hasWallpaperBackdrop) "Glass Cutout Ready" else "Calibrate Glass Cutout",
                            active = state.hasWallpaperBackdrop,
                            onClick = onPickWallpaperBackdrop,
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.CloudDownload,
                            label = "Backup .vwgtpack",
                            active = false,
                            onClick = onExportBackupPack,
                        )
                        BridgeStatusPill(
                            icon = Icons.Default.FileOpen,
                            label = "Restore Backup",
                            active = false,
                            onClick = onImportBackupPack,
                        )
                        if (Build.VERSION.SDK_INT >= 35) {
                            BridgeStatusPill(
                                icon = Icons.Default.Refresh,
                                label = "Update Picker Previews",
                                active = false,
                                onClick = { vm.refreshPickerPreviewsNow() },
                            )
                        }
                    }
                }
            }
        }

        if (state.placedWidgets.isEmpty()) {
            item(key = "enabled_empty") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = VidgetsSurface,
                    border = BorderStroke(1.dp, VidgetsOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("No Vidgets enabled on Home yet", fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                        Text(
                            "Pick any widget from the Marketplace and tap Enable to pin it straight to your Home screen — or build one in Web Studio.",
                            fontSize = 12.5.sp,
                            color = VidgetsInkMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onBrowseMarket,
                                shape = RoundedCornerShape(99.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                            ) { Text("Browse Marketplace", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) }
                            OutlinedButton(onClick = onOpenWebStudio, shape = RoundedCornerShape(99.dp)) {
                                Text("Web Studio", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        } else {
            items(state.placedWidgets, key = { it.appWidgetId }) { b ->
                val deps = remember(b.document) { FormulaAnalyzer.analyze(b.document) }
                val missingApis = remember(deps, connectedApiIds) { deps.apiNames.filterNot { it in connectedApiIds } }
                WidgetPreviewCard(
                    doc = b.document,
                    ctx = state.telemetry,
                    vm = vm,
                    badge = "Home #${b.appWidgetId} · ${b.widthDp.toInt()}×${b.heightDp.toInt()} dp",
                    warningBanner =
                        if (missingApis.isNotEmpty()) {
                            "Missing local API: ${missingApis.joinToString(", ")} — tap API Vault to connect"
                        } else {
                            null
                        },
                    onWarningClick = onOpenApiVault,
                    deletable = false,
                    actionLabel = "Globals",
                    onPrimaryAction = { onInspectPlaced(b) },
                    secondaryLabel = "Web",
                    onSecondaryAction = { onRemixPlaced(b) },
                    onOpen = { onInspectPlaced(b) },
                    onDelete = {},
                )
            }
        }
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
        color = if (active) VidgetsCobaltSoft else VidgetsSurfaceTint,
        border = BorderStroke(1.dp, if (active) VidgetsCobaltLine else VidgetsOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (active) VidgetsCobalt else VidgetsInkMuted,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (active) VidgetsCobalt else VidgetsInk,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DeckProgressDots(current: Int, total: Int) {
    val window = minOf(total, 6)
    val start = (current - window / 2).coerceIn(0, (total - window).coerceAtLeast(0))
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in start until (start + window)) {
            val active = i == current
            val w by animateDpAsState(if (active) 20.dp else 6.dp, label = "dotW")
            Box(
                modifier =
                    Modifier
                        .height(6.dp)
                        .width(w)
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (active) VidgetsCobalt else Color(0xFFC5CBD6)),
            )
        }
    }
}

@Composable
private fun RailActionButton(
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    badgeCount: Int = 0,
    tintOverride: Color? = null,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(16.dp),
                color = if (primary) VidgetsCobalt else VidgetsSurface,
                border = if (primary) null else BorderStroke(1.dp, VidgetsOutline),
                shadowElevation = if (primary) 4.dp else 2.dp,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tintOverride ?: if (primary) Color.White else VidgetsInk,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (badgeCount > 0) {
                Box(
                    modifier =
                        Modifier
                            .offset(x = 5.dp, y = (-5).dp)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(VidgetsCobalt)
                            .border(1.5.dp, VidgetsSurface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$badgeCount", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                }
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = VidgetsInkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun GridActionPill(
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (primary) VidgetsCobalt else VidgetsSurface,
        border = if (primary) null else BorderStroke(1.dp, VidgetsOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint ?: if (primary) Color.White else VidgetsInk,
                modifier = Modifier.size(16.dp),
            )
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (primary) Color.White else VidgetsInk,
            )
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: VidgetsViewModel,
    badge: String,
    deletable: Boolean,
    warningBanner: String? = null,
    onWarningClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val density = LocalDensity.current.density
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    val preview =
        remember(doc, ctx, density) {
            CanvasRenderer.renderToBitmap(
                doc = doc,
                ctx = ctx,
                widthDp = doc.designWidthDp,
                heightDp = doc.designHeightDp,
                density = density.coerceIn(1.5f, 2.25f),
                imageResolver = { k -> vm.loadAssetBitmap(k) },
                fontResolver = { k -> vm.loadCustomFont(k) },
            )
        }
    val aspect = (doc.designWidthDp / doc.designHeightDp).coerceIn(0.6f, 4.2f)

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = VidgetsSurface,
        border = BorderStroke(1.dp, VidgetsOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(VidgetsStageTop, VidgetsStageMid)))
                        .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = preview.bitmap.asImageBitmap(),
                    contentDescription = doc.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(if (aspect <= 1.2f) 0.54f else 1f).aspectRatio(aspect),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = VidgetsInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "$badge · ${deps.summaryBadges().take(2).joinToString(" · ")}",
                        fontSize = 11.5.sp,
                        color = VidgetsInkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (secondaryLabel != null && onSecondaryAction != null) {
                    Surface(
                        onClick = onSecondaryAction,
                        shape = RoundedCornerShape(99.dp),
                        color = VidgetsSurfaceTint,
                        border = BorderStroke(1.dp, VidgetsOutline),
                    ) {
                        Text(
                            secondaryLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = VidgetsInk,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        )
                    }
                }
                if (actionLabel != null && onPrimaryAction != null) {
                    Surface(
                        onClick = onPrimaryAction,
                        shape = RoundedCornerShape(99.dp),
                        color = VidgetsCobalt,
                    ) {
                        Text(
                            actionLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
                if (deletable) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = VidgetsInkMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (warningBanner != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    onClick = { onWarningClick?.invoke() },
                    shape = RoundedCornerShape(12.dp),
                    color = VidgetsCobaltSoft,
                    border = BorderStroke(1.dp, VidgetsCobaltLine),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = warningBanner,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = VidgetsCobalt,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetBridgeSheet(
    request: SheetRequest,
    state: VidgetsUiState,
    vm: VidgetsViewModel,
    configuring: Boolean,
    onDismiss: () -> Unit,
    onEnableOrUpdate: (WidgetDocument) -> Unit,
    onSetAsWallpaper: (WidgetDocument) -> Unit,
    onSetAsStandBy: (WidgetDocument) -> Unit = {},
    onPinAsNewCopy: (WidgetDocument) -> Unit,
    onSaveOnly: (WidgetDocument) -> Unit,
    onRemixOnWeb: (WidgetDocument) -> Unit,
    onShareLink: (WidgetDocument) -> Unit,
    onExportVwgt: (WidgetDocument) -> Unit,
    onOpenApiVault: (ApiBlueprint?) -> Unit,
) {
    var doc by remember(request.doc) { mutableStateOf(request.doc) }
    var darkBackdrop by remember { mutableStateOf(false) }
    val isWallpaper = doc.kind == DocumentKind.WALLPAPER
    val screenCount = doc.screenCount.coerceAtLeast(1)
    var previewScrollX by remember(request.doc.id, screenCount) {
        mutableStateOf(
            if (screenCount > 1) ((doc.defaultScreen - 1).coerceIn(0, screenCount - 1)).toFloat() / (screenCount - 1).toFloat()
            else 0.5f,
        )
    }
    val density = LocalDensity.current.density
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    val connectedApiIds = remember(state.apiConnections) { state.apiConnections.map { it.id.lowercase(Locale.US) }.toSet() }
    val missingApis = remember(deps, connectedApiIds) { deps.apiNames.filterNot { it in connectedApiIds } }
    val matchedExistingApis = remember(deps, connectedApiIds) { deps.apiNames.filter { it in connectedApiIds } }

    val previewCtx =
        remember(state.telemetry, isWallpaper, screenCount, previewScrollX) {
            if (isWallpaper || screenCount > 1) {
                val idx = (1 + kotlin.math.round(previewScrollX * (screenCount - 1)).toInt()).coerceIn(1, screenCount)
                state.telemetry.copy(
                    isWallpaper = isWallpaper,
                    screenCount = screenCount,
                    screenIndex = idx,
                    scrollX = previewScrollX,
                )
            } else {
                state.telemetry
            }
        }
    val preview =
        remember(doc, previewCtx, density) {
            CanvasRenderer.renderToBitmap(
                doc = doc,
                ctx = previewCtx,
                widthDp = doc.designWidthDp,
                heightDp = doc.designHeightDp,
                density = density.coerceIn(1.5f, 2.5f),
                imageResolver = { k -> vm.loadAssetBitmap(k) },
                fontResolver = { k -> vm.loadCustomFont(k) },
            )
        }
    val aspect = (doc.designWidthDp / doc.designHeightDp).coerceIn(0.42f, 4.2f)
    val isPlacedUpdate = request.placedWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && !configuring
    val placedBinding =
        remember(state.placedWidgets, request.placedWidgetId) {
            state.placedWidgets.firstOrNull { it.appWidgetId == request.placedWidgetId }
        }
    var scalePct by remember(placedBinding?.appWidgetId, placedBinding?.scalePct) {
        mutableStateOf(placedBinding?.scalePct ?: 100)
    }
    var fillWidth by remember(placedBinding?.appWidgetId, placedBinding?.fillWidth) {
        mutableStateOf(placedBinding?.fillWidth ?: false)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = VidgetsSurface) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (request.isIncomingBridge) {
                        Text("RECEIVED FROM WEB BRIDGE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = VidgetsCobalt, letterSpacing = 0.8.sp)
                    }
                    Text(doc.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = VidgetsInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${request.author} · ${doc.designWidthDp.toInt()}×${doc.designHeightDp.toInt()} dp · ${deps.summaryBadges().joinToString(" · ")}",
                        fontSize = 11.5.sp,
                        color = VidgetsInkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = { darkBackdrop = !darkBackdrop },
                    shape = RoundedCornerShape(99.dp),
                    color = VidgetsSurfaceTint,
                    border = BorderStroke(1.dp, VidgetsOutline),
                ) {
                    Text(
                        text = if (darkBackdrop) "Light BG" else "Dark BG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VidgetsInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            // Live Interactive Preview Stage (tap hotspots directly!)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (darkBackdrop) {
                                Brush.linearGradient(listOf(Color(0xFF141821), Color(0xFF1E2432)))
                            } else {
                                Brush.linearGradient(listOf(VidgetsStageTop, VidgetsStageMid))
                            },
                        )
                        .border(1.dp, VidgetsOutline, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(if (isWallpaper) 0.46f else if (aspect <= 1.15f) 0.54f else 0.94f)
                            .aspectRatio(aspect)
                            .pointerInput(preview.touchZones, doc) {
                                detectTapGestures { offset ->
                                    val xDp = (offset.x / size.width.coerceAtLeast(1)) * preview.widthDp
                                    val yDp = (offset.y / size.height.coerceAtLeast(1)) * preview.heightDp
                                    val hit =
                                        preview.touchZones.firstOrNull { z ->
                                            val r = z.rectDp
                                            xDp in r.left..r.right && yDp in r.top..r.bottom
                                        }
                                    if (hit != null) {
                                        vm.testTouchAction(doc, hit.touch) { updated -> doc = updated }
                                    }
                                }
                            },
                ) {
                    Image(
                        bitmap = preview.bitmap.asImageBitmap(),
                        contentDescription = doc.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (isWallpaper || screenCount > 1) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VidgetsSurfaceTint,
                    border = BorderStroke(1.dp, VidgetsOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("KLWP Page Parallax Preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                            Text("Page ${previewCtx.screenIndex} / $screenCount · ${(previewScrollX * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = VidgetsCobalt)
                        }
                        Slider(
                            value = previewScrollX,
                            onValueChange = { previewScrollX = it },
                            valueRange = 0f..1f,
                        )
                    }
                }
            }

            if (preview.touchZones.isNotEmpty()) {
                Text(
                    "Interactive preview · tap buttons on the widget above to test before enabling.",
                    fontSize = 11.sp,
                    color = VidgetsInkMuted,
                )
            }

            // Missing API Vault warning with 1-tap pre-filled connect (uses ApiBlueprint if present!)
            if (missingApis.isNotEmpty()) {
                val firstMissing = missingApis.first()
                val blueprint =
                    doc.apiSpecs.firstOrNull { it.id.equals(firstMissing, true) }
                        ?: ApiBlueprint(id = firstMissing, name = firstMissing)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VidgetsCobaltSoft,
                    border = BorderStroke(1.dp, VidgetsCobaltLine),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Local API Required", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = VidgetsCobalt)
                            Text(
                                "Connect ${missingApis.joinToString(", ")} in your encrypted on-device API Vault (keys never leave your phone).",
                                fontSize = 11.5.sp,
                                color = VidgetsInk,
                            )
                        }
                        Button(
                            onClick = { onOpenApiVault(blueprint) },
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) { Text("Connect", fontSize = 11.5.sp) }
                    }
                }
            }

            // Explicit consent notice when an incoming/community widget accesses already-saved local APIs
            if (request.isIncomingBridge && matchedExistingApis.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VidgetsSurfaceTint,
                    border = BorderStroke(1.dp, VidgetsOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "API Access Notice: Enabling this widget lets it read or trigger your saved API connection(s): ${matchedExistingApis.joinToString(", ")}.",
                        fontSize = 11.5.sp,
                        color = VidgetsInkMuted,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Quick Globals personalization (on-device tweaks without needing a layer editor)
            if (doc.globals.isNotEmpty()) {
                HorizontalDivider(color = VidgetsOutline)
                Text("Personalize", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                for (g in doc.globals) {
                    when (g.type) {
                        GlobalType.COLOR -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(g.label.ifBlank { g.name }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (hex in QUICK_SWATCHES) {
                                        val selected = g.value.equals(hex, true)
                                        val swatchColor = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrElse { VidgetsCobalt }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(
                                                        width = if (selected) 3.dp else 1.dp,
                                                        color = if (selected) VidgetsCobalt else VidgetsOutline,
                                                        shape = CircleShape,
                                                    )
                                                    .clickable { doc = doc.withGlobalValue(g.name, hex) },
                                        )
                                    }
                                }
                            }
                        }

                        GlobalType.SWITCH -> {
                            val checked = g.value.equals("true", true) || g.value == "1"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(g.label.ifBlank { g.name }, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { on -> doc = doc.withGlobalValue(g.name, if (on) "true" else "false") },
                                )
                            }
                        }

                        GlobalType.LIST, GlobalType.TIMEZONE -> {
                            val opts: List<String> = g.options.ifEmpty { WORLD_TIMEZONES.take(10).map { it.code } }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(g.label.ifBlank { g.name }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    for (opt in opts) {
                                        val label = opt.substringAfterLast('/').replace('_', ' ')
                                        FilterChip(
                                            selected = g.value.equals(opt, true),
                                            onClick = { doc = doc.withGlobalValue(g.name, opt) },
                                            label = { Text(label, fontSize = 12.sp) },
                                            shape = RoundedCornerShape(99.dp),
                                        )
                                    }
                                }
                            }
                        }

                        GlobalType.NUMBER -> {
                            val curNum = g.value.toFloatOrNull() ?: g.min
                            val lo = g.min
                            val hi = if (g.max > g.min) g.max else g.min + 100f
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(g.label.ifBlank { g.name }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                                    Text(
                                        if (curNum % 1f == 0f) curNum.toInt().toString() else String.format(Locale.US, "%.1f", curNum),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = VidgetsCobalt,
                                    )
                                }
                                Slider(
                                    value = curNum.coerceIn(lo, hi),
                                    onValueChange = { nv ->
                                        val formatted = if (g.step >= 1f) nv.toInt().toString() else String.format(Locale.US, "%.1f", nv)
                                        doc = doc.withGlobalValue(g.name, formatted)
                                    },
                                    valueRange = lo..hi,
                                )
                            }
                        }

                        else -> {
                            OutlinedTextField(
                                value = g.value,
                                onValueChange = { doc = doc.withGlobalValue(g.name, it) },
                                label = { Text(g.label.ifBlank { g.name }) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // KWGT-style per-instance Scale & Fill-Width control for placed Home widgets
            if (isPlacedUpdate && placedBinding != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VidgetsSurfaceTint,
                    border = BorderStroke(1.dp, VidgetsOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Home Screen Scale", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                            Text("${scalePct}%", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = VidgetsCobalt)
                        }
                        Slider(
                            value = scalePct.toFloat(),
                            onValueChange = { scalePct = (it / 5f).toInt() * 5 },
                            onValueChangeFinished = {
                                vm.updatePlacedWidgetScale(placedBinding.appWidgetId, scalePct, fillWidth)
                            },
                            valueRange = 50f..150f,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fill cell width", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                                Text("Match widget width to launcher grid edge-to-edge", fontSize = 11.sp, color = VidgetsInkMuted)
                            }
                            Switch(
                                checked = fillWidth,
                                onCheckedChange = {
                                    fillWidth = it
                                    vm.updatePlacedWidgetScale(placedBinding.appWidgetId, scalePct, it)
                                },
                            )
                        }
                        if (state.hasWallpaperBackdrop) {
                            var bd by remember(placedBinding.appWidgetId) { mutableStateOf(placedBinding.backdrop) }
                            HorizontalDivider(color = VidgetsOutline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Transparent Glass Cutout", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                                    Text("Align wallpaper slice & optional frost behind widget", fontSize = 11.sp, color = VidgetsInkMuted)
                                }
                                Switch(
                                    checked = bd.enabled,
                                    onCheckedChange = { on ->
                                        bd = bd.copy(enabled = on)
                                        vm.updatePlacedWidgetBackdrop(placedBinding.appWidgetId, bd)
                                    },
                                )
                            }
                            if (bd.enabled) {
                                Text("Vertical slice position: ${(bd.yPct * 100).toInt()}%", fontSize = 11.5.sp, color = VidgetsInkMuted)
                                Slider(
                                    value = bd.yPct,
                                    onValueChange = { bd = bd.copy(yPct = it) },
                                    onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placedBinding.appWidgetId, bd) },
                                    valueRange = 0f..0.75f,
                                )
                                Text("Frosted blur: ${bd.blurDp.toInt()} dp", fontSize = 11.5.sp, color = VidgetsInkMuted)
                                Slider(
                                    value = bd.blurDp,
                                    onValueChange = { bd = bd.copy(blurDp = it) },
                                    onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placedBinding.appWidgetId, bd) },
                                    valueRange = 0f..24f,
                                )
                            }
                        }
                    }
                }
            }

            // Primary Enable CTA + Web Studio Remix / Save / Export
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onRemixOnWeb(doc) },
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit on Web", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { onEnableOrUpdate(doc) },
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                    modifier = Modifier.weight(1.25f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text =
                            when {
                                configuring -> "Apply to Slot"
                                isPlacedUpdate -> "Update Home"
                                isWallpaper -> "Set Live Wallpaper"
                                else -> "Enable on Home"
                            },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isPlacedUpdate) {
                    TextButton(onClick = { onPinAsNewCopy(doc) }) { Text("Pin as New Copy", fontSize = 12.sp) }
                } else {
                    TextButton(onClick = { onSaveOnly(doc) }) { Text("Save to Library", fontSize = 12.sp) }
                }
                if (!isWallpaper) {
                    TextButton(onClick = { onSetAsWallpaper(doc) }) { Text("Set as Wallpaper", fontSize = 12.sp) }
                }
                TextButton(onClick = { onSetAsStandBy(doc) }) { Text("Set as StandBy", fontSize = 12.sp) }
                TextButton(onClick = { onShareLink(doc) }) { Text("Copy Share Link", fontSize = 12.sp) }
                TextButton(onClick = { onExportVwgt(doc) }) { Text("Export .vwgt", fontSize = 12.sp) }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    state: VidgetsUiState,
    vm: VidgetsViewModel,
    onRequestCalendarPerm: () -> Unit,
    onOpenApiConnections: () -> Unit,
    onOpenWebStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var cityQuery by remember { mutableStateOf("") }
    var studioUrl by remember(state.prefs.studioUrl) { mutableStateOf(state.prefs.studioUrl) }
    var marketplaceUrl by remember(state.prefs.marketplaceUrl) { mutableStateOf(state.prefs.marketplaceUrl) }
    val hasCalendar = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    val hasNotif = VulcanNotificationListener.isConnected
    val hasExactClock = WidgetUpdateCoordinator.canScheduleExactClockTicks(ctx)
    val pm = ctx.getSystemService(PowerManager::class.java)
    val ignoringBattery = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = VidgetsSurface) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Bridge & Privacy Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = VidgetsInk)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline-only mode", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                    Text("Blocks all weather, feed, API, and remote marketplace calls.", fontSize = 12.sp, color = VidgetsInkMuted)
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
                    Text("Tasker / MacroDroid bridge", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                    Text("Accept external ACTION_SET_VAR broadcasts for \$br(tasker, key)\$.", fontSize = 12.sp, color = VidgetsInkMuted)
                }
                Switch(
                    checked = state.prefs.taskerBridgeEnabled,
                    onCheckedChange = { vm.updatePrefs(state.prefs.copy(taskerBridgeEnabled = it)) },
                )
            }

            HorizontalDivider(color = VidgetsOutline)

            // Local API Vault
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("3rd-Party API Vault", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                    Text(
                        "${state.apiConnections.size} local connection(s) · GitHub, Home Assistant, webhooks",
                        fontSize = 12.sp,
                        color = VidgetsInkMuted,
                    )
                }
                Button(
                    onClick = onOpenApiConnections,
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                ) { Text("Manage", fontSize = 12.sp) }
            }

            HorizontalDivider(color = VidgetsOutline)

            // Web Studio & Marketplace Endpoints
            Text("Web Studio & Marketplace Bridge", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
            OutlinedTextField(
                value = studioUrl,
                onValueChange = { studioUrl = it },
                label = { Text("Web Studio URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = marketplaceUrl,
                onValueChange = { marketplaceUrl = it },
                label = { Text("Community Catalog JSON URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl, marketplaceUrl = marketplaceUrl))
                        vm.showMessage("Bridge URLs saved")
                    },
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsInk),
                ) { Text("Save URLs", fontSize = 12.sp) }
                OutlinedButton(onClick = onOpenWebStudio, shape = RoundedCornerShape(99.dp)) {
                    Text("Launch Studio", fontSize = 12.sp)
                }
                TextButton(
                    onClick = {
                        studioUrl = AppPrefs.DEFAULT_STUDIO_URL
                        marketplaceUrl = AppPrefs.DEFAULT_MARKETPLACE_URL
                        vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl, marketplaceUrl = marketplaceUrl))
                    },
                ) { Text("Reset", fontSize = 12.sp) }
            }

            HorizontalDivider(color = VidgetsOutline)

            // Weather location
            Text("Weather City: ${state.prefs.weatherCity}", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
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
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                ) { Text("Find") }
            }
            for (c in state.citySearchResults.take(4)) {
                Surface(
                    onClick = {
                        vm.updatePrefs(state.prefs.copy(weatherCity = c.name, weatherLat = c.lat, weatherLon = c.lon))
                        cityQuery = ""
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = VidgetsSurfaceTint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "${c.name}${if (c.admin.isNotEmpty()) ", ${c.admin}" else ""} (${c.country})",
                        modifier = Modifier.padding(10.dp),
                        fontSize = 13.sp,
                        color = VidgetsInk,
                    )
                }
            }

            HorizontalDivider(color = VidgetsOutline)

            // KWGT-style Update Mode selector
            Text("Widget Update Engine", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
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
                color = VidgetsInkMuted,
            )

            HorizontalDivider(color = VidgetsOutline)

            // Device Permissions
            Text("Device Sensors & Bridge Permissions", fontWeight = FontWeight.SemiBold, color = VidgetsInk)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Calendar events", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                    Text(if (hasCalendar) "Granted" else "Needed for calendar & next-event widgets", fontSize = 11.5.sp, color = if (hasCalendar) VidgetsGreen else VidgetsInkMuted)
                }
                if (!hasCalendar) OutlinedButton(onClick = onRequestCalendarPerm) { Text("Grant") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Media & Notifications", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                    Text(if (hasNotif) "Enabled" else "Needed for Now Playing art & media controls", fontSize = 11.5.sp, color = if (hasNotif) VidgetsGreen else VidgetsInkMuted)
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
                    Text("Minute-accurate clock sync", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                    Text(
                        if (hasExactClock) "Allowed (exact :00 ticks while screen is on, 0 sleep wakeups)"
                        else "Grant Alarms & reminders so Android 14+ never freezes widget clocks",
                        fontSize = 11.5.sp,
                        color = if (hasExactClock) VidgetsGreen else VidgetsInkMuted,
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
                    Text("Unrestricted background updates", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = VidgetsInk)
                    Text(if (ignoringBattery) "Allowed (no persistent notification)" else "Prevents OEMs from pausing clocks", fontSize = 11.5.sp, color = VidgetsInkMuted)
                }
                if (!ignoringBattery) {
                    OutlinedButton(
                        onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                    ) { Text("Settings") }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
