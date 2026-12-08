package dev.vulcanlauncher.vidgets.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.findById
import dev.vulcanlauncher.vidgets.render.CanvasRenderer
import dev.vulcanlauncher.vidgets.ui.theme.VulcanOrange
import dev.vulcanlauncher.vidgets.ui.theme.VulcanStage

private data class PendingFormulaEdit(val label: String, val initial: String, val onApply: (String) -> Unit)

/** KWGT-style split WYSIWYG Visual Widget Editor: Interactive Canvas top, 4-tab Inspector bottom. */
@OptIn(ExperimentalMaterial3Api::class)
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
        remember(doc, state.telemetry, state.editingWidthDp, state.editingHeightDp, state.selectedLayerId, state.showGrid, state.showTouchZones, state.testTouchMode, density) {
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
            )
        }

    val stageBgModifier =
        when (state.backdrop) {
            BackdropMode.WALLPAPER ->
                Modifier.background(Brush.linearGradient(listOf(Color(0xFF28344B), Color(0xFF47576E), Color(0xFF232B3A))))
            BackdropMode.LIGHT -> Modifier.background(VulcanStage)
            BackdropMode.DARK -> Modifier.background(Color(0xFF141518))
            BackdropMode.CHECKER -> Modifier.background(Color(0xFFDAD6CE))
        }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { vm.closeEditor() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            doc.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.pointerInput(Unit) { detectTapGestures { showRename = true } },
                        )
                        Text(
                            "${state.editingWidthDp.toInt()}×${state.editingHeightDp.toInt()} dp",
                            fontSize = 11.sp,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { vm.undo() }, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { vm.redo() }, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    Button(
                        onClick = { vm.saveAndApply(onConfiguredWidget) },
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", fontSize = 13.sp)
                    }
                },
            )
        },
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad)) {
            // UPPER HALF: Live Interactive WYSIWYG Stage
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(0.44f)
                        .then(stageBgModifier)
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
                            .pointerInput(state.selectedLayerId, state.testTouchMode, renderResult.widthDp, renderResult.heightDp) {
                                detectDragGestures { change, dragAmount ->
                                    if (state.testTouchMode) return@detectDragGestures
                                    change.consume()
                                    val w = canvasBoxSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasBoxSize.height.coerceAtLeast(1).toFloat()
                                    val dxDp = (dragAmount.x / w) * renderResult.widthDp
                                    val dyDp = (dragAmount.y / h) * renderResult.heightDp
                                    vm.dragSelectedByDp(dxDp, dyDp)
                                }
                            },
                )

                // Floating stage toolbar (top-right)
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0xCCFFFFFF))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { vm.cycleBackdrop() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Wallpaper, contentDescription = "Backdrop: ${state.backdrop.label}", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { vm.toggleGrid() }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = "Snap grid",
                            modifier = Modifier.size(16.dp),
                            tint = if (state.showGrid) VulcanOrange else Color(0xFF1A1B1D),
                        )
                    }
                    IconButton(onClick = { vm.toggleTouchZones() }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.TouchApp,
                            contentDescription = "Touch zones",
                            modifier = Modifier.size(16.dp),
                            tint = if (state.showTouchZones) VulcanOrange else Color(0xFF1A1B1D),
                        )
                    }
                    IconButton(onClick = { vm.toggleTestTouchMode() }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Test touch actions live",
                            modifier = Modifier.size(18.dp),
                            tint = if (state.testTouchMode) VulcanOrange else Color(0xFF1A1B1D),
                        )
                    }
                }

                // Selected layer breadcrumb pill (bottom-left)
                val selLayer = doc.root.findById(state.selectedLayerId)
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0xDD1A1B1D))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Layers, contentDescription = null, tint = VulcanOrange, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (state.testTouchMode) "TEST MODE · Tap buttons" else (selLayer?.name ?: "Root"),
                        fontSize = 11.5.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            HorizontalDivider()

            // LOWER HALF: 4-Tab KWGT Inspector
            val tabs = listOf("Items", "Background", "Globals", "Data")
            TabRow(selectedTabIndex = activeTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(selected = activeTab == idx, onClick = { activeTab = idx }, text = { Text(label, fontSize = 13.sp) })
                }
            }
            Box(modifier = Modifier.fillMaxWidth().weight(0.56f)) {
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
            title = { Text("Rename Widget") },
            text = { OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, singleLine = true) },
            confirmButton = {
                Button(
                    onClick = {
                        vm.mutateDoc { it.copy(name = nameInput.trim().ifEmpty { it.name }) }
                        showRename = false
                    },
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel") } },
        )
    }
}
