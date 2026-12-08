package dev.vulcanlauncher.vidgets.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.findById
import dev.vulcanlauncher.vidgets.render.CanvasRenderer
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCanvas
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobalt
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInk
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInkMuted
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsOutline
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageBot
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageMid
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageTop
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurface
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurfaceTint
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsWell
import kotlin.math.hypot

private data class PendingFormulaEdit(val label: String, val initial: String, val onApply: (String) -> Unit)

/** Full-Stage Snap KWGT-Parity Studio Editor: luminous preview stage (drag + snap guides + corner resize) above a 4-tab Inspector sheet (Items | Canvas | Globals | Data). */
@Composable
fun EditorScreen(
    state: EditorUiState,
    vm: EditorViewModel,
    onPickImage: () -> Unit,
    onPickFont: () -> Unit,
    onExportVwgt: () -> Unit,
    onConfiguredWidget: (Int) -> Unit,
) {
    val doc = state.editingDoc ?: return
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    var activeTab by remember { mutableIntStateOf(0) }
    var showAddLayer by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showAiTweak by remember { mutableStateOf(false) }
    var pendingFormula by remember { mutableStateOf<PendingFormulaEdit?>(null) }
    var canvasBoxSize by remember { mutableStateOf(IntSize(1, 1)) }

    val renderResult =
        remember(
            doc,
            state.telemetry,
            state.editingWidthDp,
            state.editingHeightDp,
            state.selectedLayerId,
            state.showGrid,
            state.showTouchZones,
            state.testTouchMode,
            state.snapGuideX,
            state.snapGuideY,
            density,
        ) {
            CanvasRenderer.renderToBitmap(
                doc = doc,
                ctx = state.telemetry,
                widthDp = state.editingWidthDp,
                heightDp = state.editingHeightDp,
                density = density.coerceIn(1.5f, 3f),
                imageResolver = { k -> vm.loadAssetBitmap(k) },
                fontResolver = { k -> vm.loadCustomFont(k) },
                selectedLayerId = if (state.testTouchMode) null else state.selectedLayerId,
                showGrid = state.showGrid && !state.testTouchMode,
                showTouchZones = state.showTouchZones,
                snapGuideX = state.snapGuideX && !state.testTouchMode,
                snapGuideY = state.snapGuideY && !state.testTouchMode,
            )
        }

    val stageBgModifier =
        when (state.backdrop) {
            BackdropMode.LIGHT ->
                Modifier.background(Brush.linearGradient(listOf(VidgetsStageTop, VidgetsStageMid, VidgetsStageBot)))
            BackdropMode.WALLPAPER ->
                Modifier.background(Brush.linearGradient(listOf(Color(0xFF28344B), Color(0xFF47576E), Color(0xFF232B3A))))
            BackdropMode.DARK -> Modifier.background(Color(0xFF14161B))
            BackdropMode.CHECKER -> Modifier.background(Color(0xFFDDE2EC))
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(VidgetsCanvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        // Clean studio top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = { vm.closeEditor() }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = VidgetsInk)
            }
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showRename = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    doc.name,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = VidgetsInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${state.editingWidthDp.toInt()}×${state.editingHeightDp.toInt()} dp",
                    fontSize = 11.sp,
                    color = VidgetsInkMuted,
                    maxLines = 1,
                )
            }
            IconButton(onClick = { vm.undo() }, enabled = state.canUndo, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    modifier = Modifier.size(18.dp),
                    tint = if (state.canUndo) VidgetsInk else Color(0xFFB8C0CC),
                )
            }
            IconButton(onClick = { vm.redo() }, enabled = state.canRedo, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    modifier = Modifier.size(18.dp),
                    tint = if (state.canRedo) VidgetsInk else Color(0xFFB8C0CC),
                )
            }

            // Play / Test live button
            val playBg by animateColorAsState(if (state.testTouchMode) VidgetsCobalt else VidgetsWell, label = "playBg")
            val playFg by animateColorAsState(if (state.testTouchMode) Color.White else VidgetsInk, label = "playFg")
            Surface(
                onClick = { vm.toggleTestTouchMode() },
                shape = RoundedCornerShape(99.dp),
                color = playBg,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        if (state.testTouchMode) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = "Test touch actions live",
                        tint = playFg,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(if (state.testTouchMode) "Test" else "Play", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = playFg)
                }
            }

            Button(
                onClick = { vm.saveAndApply(onConfiguredWidget) },
                shape = RoundedCornerShape(99.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VidgetsInk, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Save", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // UPPER HALF: Open Luminous Daylight Stage (direct drag + magnetic center snap + corner resize)
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(0.41f)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .then(stageBgModifier)
                    .border(1.dp, VidgetsOutline, RoundedCornerShape(24.dp))
                    .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val aspect = (state.editingWidthDp / state.editingHeightDp).coerceIn(0.45f, 4.5f)
            Image(
                bitmap = renderResult.bitmap.asImageBitmap(),
                contentDescription = doc.name,
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .aspectRatio(aspect)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(doc.background.cornerRadiusDp.coerceIn(6f, 26f).dp),
                            ambientColor = Color(0x1C121417),
                            spotColor = Color(0x22121417),
                        )
                        .onSizeChanged { canvasBoxSize = it }
                        .pointerInput(renderResult, state.testTouchMode) {
                            detectTapGestures { offset ->
                                val w = canvasBoxSize.width.coerceAtLeast(1).toFloat()
                                val h = canvasBoxSize.height.coerceAtLeast(1).toFloat()
                                val tapDpX = (offset.x / w) * renderResult.widthDp
                                val tapDpY = (offset.y / h) * renderResult.heightDp
                                if (state.testTouchMode) {
                                    val touchHit = renderResult.touchZones.firstOrNull { it.rectDp.contains(tapDpX, tapDpY) }
                                    vm.testTouchActionInEditor(touchHit?.touch ?: doc.rootTouch)
                                } else {
                                    val hit = renderResult.layerRects.lastOrNull { it.rectDp.contains(tapDpX, tapDpY) }
                                    vm.selectLayer(hit?.layerId ?: "root")
                                }
                            }
                        }
                        .pointerInput(state.selectedLayerId, state.testTouchMode, renderResult) {
                            var resizing = false
                            var startRectW = 80f
                            var startRectH = 40f
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    if (state.testTouchMode) return@detectDragGestures
                                    val w = canvasBoxSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasBoxSize.height.coerceAtLeast(1).toFloat()
                                    val startDpX = (startOffset.x / w) * renderResult.widthDp
                                    val startDpY = (startOffset.y / h) * renderResult.heightDp
                                    val selRect = renderResult.layerRects.lastOrNull { it.layerId == state.selectedLayerId }?.rectDp
                                    if (selRect != null) {
                                        val distCorner = hypot((startDpX - selRect.right).toDouble(), (startDpY - selRect.bottom).toDouble()).toFloat()
                                        resizing = distCorner <= 22f
                                        startRectW = selRect.width()
                                        startRectH = selRect.height()
                                    } else {
                                        resizing = false
                                    }
                                    vm.beginCanvasGesture()
                                },
                                onDragEnd = {
                                    resizing = false
                                    vm.endCanvasGesture()
                                },
                                onDragCancel = {
                                    resizing = false
                                    vm.endCanvasGesture()
                                },
                            ) { change, dragAmount ->
                                if (state.testTouchMode) return@detectDragGestures
                                change.consume()
                                val w = canvasBoxSize.width.coerceAtLeast(1).toFloat()
                                val h = canvasBoxSize.height.coerceAtLeast(1).toFloat()
                                val dxDp = (dragAmount.x / w) * renderResult.widthDp
                                val dyDp = (dragAmount.y / h) * renderResult.heightDp
                                if (resizing) {
                                    vm.resizeSelectedByDp(dxDp, dyDp, startRectW, startRectH)
                                    startRectW = (startRectW + dxDp).coerceAtLeast(24f)
                                    startRectH = (startRectH + dyDp).coerceAtLeast(20f)
                                } else {
                                    vm.dragSelectedByDp(dxDp, dyDp)
                                }
                            }
                        },
            )

            // Compact floating stage utility pill (top-right)
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = VidgetsSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, VidgetsOutline),
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { vm.cycleBackdrop() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Wallpaper, contentDescription = "Backdrop: ${state.backdrop.label}", modifier = Modifier.size(16.dp), tint = VidgetsInk)
                    }
                    IconButton(onClick = { vm.toggleGrid() }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = "Snap grid",
                            modifier = Modifier.size(16.dp),
                            tint = if (state.showGrid) VidgetsCobalt else VidgetsInk,
                        )
                    }
                    IconButton(onClick = { vm.toggleTouchZones() }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.TouchApp,
                            contentDescription = "Touch zones",
                            modifier = Modifier.size(16.dp),
                            tint = if (state.showTouchZones) VidgetsCobalt else VidgetsInk,
                        )
                    }
                }
            }

            // Selected layer / live Test Mode status pill (bottom-left)
            val selLayer = doc.root.findById(state.selectedLayerId)
            val statusBg by animateColorAsState(if (state.testTouchMode) VidgetsCobalt else VidgetsInk.copy(alpha = 0.9f), label = "statusBg")
            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .clip(RoundedCornerShape(99.dp))
                        .background(statusBg)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (state.testTouchMode) Icons.Default.PlayArrow else Icons.Default.Layers,
                    contentDescription = null,
                    tint = if (state.testTouchMode) Color.White else Color(0xFF93C5FD),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (state.testTouchMode) "TEST MODE · Tap widget buttons" else (selLayer?.name ?: "Root"),
                    fontSize = 11.sp,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // LOWER HALF: Slide-up Pure White Rounded Studio Sheet (KWGT-parity 4-tab workbench)
        Surface(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = VidgetsSurface,
            border = BorderStroke(1.dp, VidgetsOutline),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth().weight(0.59f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sheet grip
                Box(
                    modifier =
                        Modifier
                            .padding(top = 10.dp, bottom = 8.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0xFFD5DAE3))
                            .align(Alignment.CenterHorizontally),
                )

                // 4 Cohesive Cobalt Pill Tabs (Items | Canvas | Globals | Data)
                val tabs = listOf("Items", "Canvas", "Globals", "Data")
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = activeTab == idx
                        val bg by animateColorAsState(if (active) VidgetsCobalt else VidgetsSurfaceTint, label = "tabBg")
                        val fg by animateColorAsState(if (active) Color.White else VidgetsInkMuted, label = "tabFg")
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .clickable { activeTab = idx }
                                    .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when (activeTab) {
                        0 ->
                            ItemsInspectorTab(
                                doc = doc,
                                selectedLayerId = state.selectedLayerId,
                                installedApps = state.installedApps,
                                customFonts = state.customFonts,
                                onSelectLayer = { vm.selectLayer(it) },
                                onOpenAddLayer = { showAddLayer = true },
                                onDuplicate = { vm.duplicateSelected() },
                                onDelete = { vm.deleteSelected() },
                                onMoveOrder = { vm.moveSelectedOrder(it) },
                                onNudge = { dx, dy -> vm.nudgeSelected(dx, dy) },
                                onSaveAsKomponent = { vm.saveSelectedAsKomponent() },
                                onUpdateLayer = { vm.updateSelectedLayer(it) },
                                onOpenFormula = { l, cur, cb -> pendingFormula = PendingFormulaEdit(l, cur, cb) },
                                onPickImage = onPickImage,
                                onPickFont = onPickFont,
                            )
                        1 ->
                            BackgroundInspectorTab(
                                doc = doc,
                                installedApps = state.installedApps,
                                onSetSize = { w, h -> vm.setPreviewSize(w, h) },
                                onMutate = { vm.mutateDoc(transform = it) },
                                onOpenFormula = { l, cur, cb -> pendingFormula = PendingFormulaEdit(l, cur, cb) },
                            )
                        2 ->
                            GlobalsInspectorTab(
                                doc = doc,
                                onUpdateGlobal = { n, v -> vm.updateGlobalValue(n, v) },
                                onAddGlobal = { vm.addGlobal(it) },
                                onRemoveGlobal = { vm.removeGlobal(it) },
                            )
                        3 ->
                            DataInspectorTab(
                                doc = doc,
                                ctx = state.telemetry,
                                offlineOnly = state.prefs.offlineOnly,
                                onRefreshNow = { vm.refreshNetworkDataNow() },
                                onOpenAiTweak = { showAiTweak = true },
                                onCopyShareLink = {
                                    val link = WidgetCodec.encodeShareLink(doc)
                                    if (link != null) {
                                        ctx.getSystemService(ClipboardManager::class.java)
                                            ?.setPrimaryClip(ClipData.newPlainText(doc.name, link))
                                        vm.showMessage("Share link copied")
                                    } else {
                                        vm.showMessage("Widget too large for URL — use Export .vwgt")
                                    }
                                },
                                onExportVwgt = onExportVwgt,
                            )
                    }
                }
            }
        }
    }

    if (showAddLayer) {
        AddLayerSheet(
            savedKomponents = state.savedKomponents,
            onDismiss = { showAddLayer = false },
        ) { layer -> vm.addLayer(layer) }
    }

    pendingFormula?.let { pf ->
        FormulaEditorSheet(
            title = pf.label,
            initialValue = pf.initial,
            globals = doc.globals,
            ctx = state.telemetry,
            onDismiss = { pendingFormula = null },
            onApply = { next ->
                pf.onApply(next)
                pendingFormula = null
            },
        )
    }

    if (showAiTweak) {
        AiBuilderSheet(
            currentDoc = doc,
            onDismiss = { showAiTweak = false },
            onImportFile = {},
            onImported = { updated ->
                vm.mutateDoc { updated.copy(id = doc.id) }
                vm.showMessage("Applied AI update to \"${updated.name}\"")
            },
            onToast = { vm.showMessage(it) },
        )
    }

    if (showRename) {
        var nameInput by remember { mutableStateOf(doc.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = VidgetsSurface,
            title = { Text("Rename Widget", fontWeight = FontWeight.SemiBold) },
            text = { OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, singleLine = true) },
            confirmButton = {
                Button(
                    onClick = {
                        vm.mutateDoc { it.copy(name = nameInput.trim().ifEmpty { it.name }) }
                        showRename = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel") } },
        )
    }
}
