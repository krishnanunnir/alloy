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
import kotlinx.coroutines.launch

private val QUICK_SWATCHES =
    listOf("#2563EB", "#E8721C", "#121417", "#16A34A", "#DC2626", "#7C3AED", "#D97706", "#0D9488", "#FFFFFF")

private data class SheetRequest(
    val doc: WidgetDocument,
    val placedWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val isIncomingBridge: Boolean = false,
    val canDelete: Boolean = false,
)

/** Launcher grid cells for a dp size, the way widget pickers label them ("4×2"). Approximate: ~82dp per cell. */
private fun gridLabel(doc: WidgetDocument, wDp: Float = doc.designWidthDp, hDp: Float = doc.designHeightDp): String {
    if (doc.kind == DocumentKind.WALLPAPER) return "Wallpaper"
    fun cells(dp: Float) = (dp / 82f).roundToInt().coerceIn(1, 6)
    return "${cells(wDp)}×${cells(hDp)}"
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
    var showPasteDialog by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showApiConnections by remember { mutableStateOf(false) }
    var apiPrefillBlueprint by remember { mutableStateOf<ApiBlueprint?>(null) }
    var sheetRequest by remember { mutableStateOf<SheetRequest?>(null) }

    fun copyShareLink(doc: WidgetDocument) {
        val link = WidgetCodec.encodeShareLink(doc, state.prefs.studioUrl)
        if (link != null) {
            ctx.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText(doc.name, link))
            vm.showMessage("Link copied for \"${doc.name}\"")
        } else {
            vm.showMessage("\"${doc.name}\" is too large to share as a link")
        }
    }

    // One tap when a widget link is already on the clipboard; otherwise a field to paste into.
    fun pasteLink() {
        val clip =
            ctx.getSystemService(ClipboardManager::class.java)
                ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        if (clip != null && WidgetCodec.decodeLink(clip) is CodecResult.Ok) vm.importFromLink(clip) else showPasteDialog = true
    }

    // A widget is listed once: as placed if it is on Home, otherwise as saved.
    val placedIds = remember(state.placedWidgets) { state.placedWidgets.map { it.document.id }.toSet() }
    val saved = if (configuring) state.userPresets else state.userPresets.filterNot { it.id in placedIds }
    val placed = if (configuring) emptyList() else state.placedWidgets
    val connectedApiIds = remember(state.apiConnections) { state.apiConnections.map { it.id.lowercase(Locale.US) }.toSet() }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(AlloyCanvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
      // Material's default text style tracks letters out by 0.5sp; the home screen sets type solid.
      ProvideTextStyle(LocalTextStyle.current.copy(letterSpacing = 0.sp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // The adaptive icon's layers, cropped to their 72/108 safe zone.
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize().scale(1.5f))
            }
            Text(
                text = if (configuring) "Choose a widget" else "Alloy",
                fontSize = 32.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = AlloyInk,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = { showSettings = true },
                shape = CircleShape,
                color = AlloySurface,
                border = BorderStroke(1.dp, AlloyOutline),
                modifier = Modifier.padding(end = 4.dp).size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = AlloyInk, modifier = Modifier.size(22.dp))
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "ways_in") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WayInTile(
                        icon = Icons.Default.QrCodeScanner,
                        title = "Scan QR",
                        caption = "From the web studio",
                        primary = true,
                        onClick = { showScanner = true },
                        modifier = Modifier.weight(1f),
                    )
                    WayInTile(
                        icon = Icons.Default.Link,
                        title = "Paste link",
                        caption = "Copied from anywhere",
                        primary = false,
                        onClick = { pasteLink() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (placed.isEmpty() && saved.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = AlloySurface,
                        border = BorderStroke(1.dp, AlloyOutline),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("No widgets yet", fontSize = 20.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = AlloyInk)
                            Text(
                                "Widgets are made and picked on the web, on any screen. Each one has a QR code and a link — scan it or paste it here and it lands on your Home screen.",
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = AlloyInkMuted,
                            )
                            OutlinedButton(onClick = { onOpenWebStudio(vm.buildWebStudioUrl(null)) }, shape = RoundedCornerShape(99.dp)) {
                                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open the web studio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                item(key = "eyebrow") {
                    Text(
                        text = "YOUR WIDGETS · ${placed.size + saved.size}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.7.sp,
                        color = AlloyInkMuted,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
                    )
                }
                items(placed, key = { "home_${it.appWidgetId}" }) { b ->
                    val missing = remember(b.document, connectedApiIds) { FormulaAnalyzer.analyze(b.document).apiNames.filterNot { it in connectedApiIds } }
                    WidgetRow(
                        doc = b.document,
                        ctx = state.telemetry,
                        vm = vm,
                        onHome = true,
                        detail = if (missing.isEmpty()) gridLabel(b.document, b.widthDp, b.heightDp) else "needs ${missing.joinToString(", ")} token",
                        onOpen = { sheetRequest = SheetRequest(doc = b.document, placedWidgetId = b.appWidgetId) },
                    )
                }
                items(saved, key = { "saved_${it.id}" }) { doc ->
                    WidgetRow(
                        doc = doc,
                        ctx = state.telemetry,
                        vm = vm,
                        onHome = false,
                        detail = gridLabel(doc),
                        actionLabel = if (configuring) "Use" else "Add",
                        onAction = { vm.enableOnHome(doc, onConfiguredWidget = onConfiguredWidget) },
                        onOpen = { sheetRequest = SheetRequest(doc = doc, canDelete = true) },
                    )
                }
            }
        }
      }
    }

    // Incoming widget from a link or a scanned QR code
    val activeSheet =
        when {
            state.incomingDoc != null ->
                SheetRequest(
                    doc = state.incomingDoc,
                    placedWidgetId = state.incomingTargetWidgetId,
                    isIncomingBridge = true,
                )
            state.inspectingPlaced != null ->
                SheetRequest(
                    doc = state.inspectingPlaced.document,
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
                    .onFailure { vm.showMessage("Saved StandBy clock — enable Alloy StandBy in Display → Screen Saver") }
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
            onDelete = {
                vm.deletePreset(req.doc.id)
                sheetRequest = null
            },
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
            containerColor = AlloySurface,
            title = { Text("Paste a widget link", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("alloy:// or https:// link") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = { if (vm.importFromLink(raw)) showPasteDialog = false },
                    enabled = raw.isNotBlank(),
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") } },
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
                pasteLink()
            },
            onClose = { showScanner = false },
        )
    }
}

@Composable
private fun WayInTile(
    icon: ImageVector,
    title: String,
    caption: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fg = if (primary) Color.White else AlloyInk
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (primary) AlloyCopper else AlloySurface,
        border = if (primary) null else BorderStroke(1.dp, AlloyOutline),
        modifier = modifier.height(144.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, contentDescription = null, tint = if (primary) Color.White else AlloyCopper, modifier = Modifier.size(30.dp))
            Column {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = fg)
                Text(caption, fontSize = 14.sp, color = if (primary) Color.White else AlloyInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun WidgetRow(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    onHome: Boolean,
    detail: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    onOpen: () -> Unit,
) {
    val density = LocalDensity.current.density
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
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = AlloySurface,
        border = BorderStroke(1.dp, AlloyOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(width = 108.dp, height = 74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(AlloyStageTop, AlloyStageBot)))
                        .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = preview.bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(doc.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text =
                        buildAnnotatedString {
                            if (onHome) {
                                withStyle(SpanStyle(color = AlloyGreen, fontWeight = FontWeight.SemiBold)) { append("● On Home") }
                            } else {
                                append("Not placed")
                            }
                            append(" · $detail")
                        },
                    fontSize = 14.sp,
                    color = AlloyInkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionLabel != null) {
                Surface(onClick = onAction, shape = RoundedCornerShape(99.dp), color = AlloyInk, modifier = Modifier.padding(end = 4.dp)) {
                    Text(
                        actionLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    )
                }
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
@Composable
private fun SheetPill(label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(99.dp), color = AlloySurface, border = BorderStroke(1.dp, AlloyOutline)) {
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk, modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetBridgeSheet(
    request: SheetRequest,
    state: AlloyUiState,
    vm: AlloyViewModel,
    configuring: Boolean,
    onDismiss: () -> Unit,
    onEnableOrUpdate: (WidgetDocument) -> Unit,
    onSetAsWallpaper: (WidgetDocument) -> Unit,
    onSetAsStandBy: (WidgetDocument) -> Unit = {},
    onPinAsNewCopy: (WidgetDocument) -> Unit,
    onSaveOnly: (WidgetDocument) -> Unit,
    onRemixOnWeb: (WidgetDocument) -> Unit,
    onShareLink: (WidgetDocument) -> Unit,
    onDelete: () -> Unit,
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

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AlloySurface) {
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
                    Text(doc.name, fontSize = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = AlloyInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        (listOf(gridLabel(doc, placedBinding?.widthDp ?: doc.designWidthDp, placedBinding?.heightDp ?: doc.designHeightDp)) + deps.summaryBadges())
                            .joinToString(" · "),
                        fontSize = 13.sp,
                        color = AlloyInkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = { darkBackdrop = !darkBackdrop },
                    shape = RoundedCornerShape(99.dp),
                    color = AlloySurfaceTint,
                    border = BorderStroke(1.dp, AlloyOutline),
                ) {
                    Text(
                        text = if (darkBackdrop) "Light BG" else "Dark BG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AlloyInk,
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
                                Brush.linearGradient(listOf(Color(0xFF2A211B), Color(0xFF17110D)))
                            } else {
                                Brush.linearGradient(listOf(AlloyStageTop, AlloyStageMid))
                            },
                        )
                        .border(1.dp, AlloyOutline, RoundedCornerShape(20.dp))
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
                    color = AlloySurfaceTint,
                    border = BorderStroke(1.dp, AlloyOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Page preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk)
                            Text("Page ${previewCtx.screenIndex} / $screenCount · ${(previewScrollX * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AlloyCopper)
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
                    "Tap the widget above to try its buttons.",
                    fontSize = 11.sp,
                    color = AlloyInkMuted,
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
                    color = AlloyCopperSoft,
                    border = BorderStroke(1.dp, AlloyCopperLine),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Needs a token", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AlloyCopper)
                            Text(
                                "Connect ${missingApis.joinToString(", ")} to fill this widget. Tokens stay on this phone.",
                                fontSize = 11.5.sp,
                                color = AlloyInk,
                            )
                        }
                        Button(
                            onClick = { onOpenApiVault(blueprint) },
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) { Text("Connect", fontSize = 11.5.sp) }
                    }
                }
            }

            // Explicit consent notice when an incoming/community widget accesses already-saved local APIs
            if (request.isIncomingBridge && matchedExistingApis.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AlloySurfaceTint,
                    border = BorderStroke(1.dp, AlloyOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Adding this widget lets it use your saved connection(s): ${matchedExistingApis.joinToString(", ")}.",
                        fontSize = 11.5.sp,
                        color = AlloyInkMuted,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Quick Globals personalization (on-device tweaks without needing a layer editor)
            if (doc.globals.isNotEmpty()) {
                HorizontalDivider(color = AlloyOutline)
                Text("Customize", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AlloyInk)
                for (g in doc.globals) {
                    when (g.type) {
                        GlobalType.COLOR -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(g.label.ifBlank { g.name }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (hex in QUICK_SWATCHES) {
                                        val selected = g.value.equals(hex, true)
                                        val swatchColor = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrElse { AlloyCopper }
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(
                                                        width = if (selected) 3.dp else 1.dp,
                                                        color = if (selected) AlloyCopper else AlloyOutline,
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
                                Text(g.label.ifBlank { g.name }, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { on -> doc = doc.withGlobalValue(g.name, if (on) "true" else "false") },
                                )
                            }
                        }

                        GlobalType.LIST, GlobalType.TIMEZONE -> {
                            val opts: List<String> = g.options.ifEmpty { WORLD_TIMEZONES.take(10).map { it.code } }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(g.label.ifBlank { g.name }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk)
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
                                    Text(g.label.ifBlank { g.name }, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk)
                                    Text(
                                        if (curNum % 1f == 0f) curNum.toInt().toString() else String.format(Locale.US, "%.1f", curNum),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AlloyCopper,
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
                    color = AlloySurfaceTint,
                    border = BorderStroke(1.dp, AlloyOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Home Screen Scale", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AlloyInk)
                            Text("${scalePct}%", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AlloyCopper)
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
                                Text("Fill cell width", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                                Text("Match widget width to launcher grid edge-to-edge", fontSize = 11.sp, color = AlloyInkMuted)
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
                            HorizontalDivider(color = AlloyOutline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Transparent Glass Cutout", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = AlloyInk)
                                    Text("Align wallpaper slice & optional frost behind widget", fontSize = 11.sp, color = AlloyInkMuted)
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
                                Text("Vertical slice position: ${(bd.yPct * 100).toInt()}%", fontSize = 11.5.sp, color = AlloyInkMuted)
                                Slider(
                                    value = bd.yPct,
                                    onValueChange = { bd = bd.copy(yPct = it) },
                                    onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placedBinding.appWidgetId, bd) },
                                    valueRange = 0f..0.75f,
                                )
                                Text("Frosted blur: ${bd.blurDp.toInt()} dp", fontSize = 11.5.sp, color = AlloyInkMuted)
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

            // One copper action, then everything else about this widget as quiet pills that wrap instead of clipping.
            Button(
                onClick = { onEnableOrUpdate(doc) },
                shape = RoundedCornerShape(99.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text =
                        when {
                            configuring -> "Use this widget"
                            isPlacedUpdate -> "Update on Home"
                            isWallpaper -> "Set as wallpaper"
                            else -> "Add to Home"
                        },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isPlacedUpdate) {
                    SheetPill("Add another copy") { onPinAsNewCopy(doc) }
                } else if (request.isIncomingBridge) {
                    SheetPill("Just save") { onSaveOnly(doc) }
                }
                SheetPill("Edit on web") { onRemixOnWeb(doc) }
                SheetPill("Copy link") { onShareLink(doc) }
                if (!isWallpaper) SheetPill("Use as wallpaper") { onSetAsWallpaper(doc) }
                SheetPill("Use as screen saver") { onSetAsStandBy(doc) }
            }
            if (request.canDelete) {
                TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Delete widget", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC4321D))
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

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
