package dev.vulcanlauncher.vidgets.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.data.ApiConnection
import dev.vulcanlauncher.vidgets.data.ApiTestResult
import dev.vulcanlauncher.vidgets.data.AppPrefs
import dev.vulcanlauncher.vidgets.data.BuiltinPresets
import dev.vulcanlauncher.vidgets.data.GeocodedCity
import dev.vulcanlauncher.vidgets.data.OfflineTelemetry
import dev.vulcanlauncher.vidgets.data.PlacedWidgetBinding
import dev.vulcanlauncher.vidgets.data.VulcanNotificationListener
import dev.vulcanlauncher.vidgets.formula.FormulaContext
import dev.vulcanlauncher.vidgets.host.BaseVulcanWidgetProvider
import dev.vulcanlauncher.vidgets.host.NetworkSyncWorker
import dev.vulcanlauncher.vidgets.host.WidgetUpdateCoordinator
import dev.vulcanlauncher.vidgets.model.Anchor
import dev.vulcanlauncher.vidgets.model.CodecResult
import dev.vulcanlauncher.vidgets.model.GlobalType
import dev.vulcanlauncher.vidgets.model.GlobalVar
import dev.vulcanlauncher.vidgets.model.LayerTransform
import dev.vulcanlauncher.vidgets.model.SizeSpec
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.model.WidgetLayer
import dev.vulcanlauncher.vidgets.model.WidgetPackage
import dev.vulcanlauncher.vidgets.model.addChildTo
import dev.vulcanlauncher.vidgets.model.deepCloneWithNewIds
import dev.vulcanlauncher.vidgets.model.findById
import dev.vulcanlauncher.vidgets.model.findParentId
import dev.vulcanlauncher.vidgets.model.isContainer
import dev.vulcanlauncher.vidgets.model.moveChild
import dev.vulcanlauncher.vidgets.model.newLayerId
import dev.vulcanlauncher.vidgets.model.removeById
import dev.vulcanlauncher.vidgets.model.replaceById
import dev.vulcanlauncher.vidgets.model.withGlobalValue
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BackdropMode(val label: String) {
    WALLPAPER("Wallpaper"),
    LIGHT("Light"),
    DARK("Dark"),
    CHECKER("Alpha"),
}

data class InstalledAppInfo(val pkg: String, val label: String)

data class EditorUiState(
    val activeScreen: Screen = Screen.LIBRARY,
    val configureWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val placedWidgets: List<PlacedWidgetBinding> = emptyList(),
    val userPresets: List<WidgetDocument> = emptyList(),
    val builtinPresets: List<WidgetDocument> = BuiltinPresets.ALL,
    val savedKomponents: List<WidgetLayer.KomponentLayer> = emptyList(),
    val customFonts: List<String> = emptyList(),
    val prefs: AppPrefs = AppPrefs(),
    val telemetry: FormulaContext = FormulaContext(),
    // Editor state
    val editingDoc: WidgetDocument? = null,
    val editingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val editingWidthDp: Float = 320f,
    val editingHeightDp: Float = 156f,
    val selectedLayerId: String = "root",
    val undoStack: List<WidgetDocument> = emptyList(),
    val redoStack: List<WidgetDocument> = emptyList(),
    val backdrop: BackdropMode = BackdropMode.LIGHT,
    val showGrid: Boolean = false,
    val showTouchZones: Boolean = false,
    val testTouchMode: Boolean = false,
    val snapGuideX: Boolean = false,
    val snapGuideY: Boolean = false,
    val statusMessage: String? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val citySearchResults: List<GeocodedCity> = emptyList(),
    val searchingCities: Boolean = false,
    val apiConnections: List<ApiConnection> = emptyList(),
    val apiTestResult: ApiTestResult? = null,
    val testingApi: Boolean = false,
) {
    enum class Screen { LIBRARY, EDITOR }

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val app = VidgetsApp.of(application)
    private val repo = app.repository
    private val net = app.networkStore

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    init {
        reloadAll()
        loadInstalledAppsAsync()
    }

    fun setConfigureWidgetId(appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val existing = repo.loadPlacedWidget(appWidgetId)
        val awm = AppWidgetManager.getInstance(app)
        val opts = awm.getAppWidgetOptions(appWidgetId)
        val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 20 }?.toFloat()
        val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 20 }?.toFloat()
        if (existing != null) {
            openEditor(existing.document, appWidgetId, w ?: existing.widthDp, h ?: existing.heightDp)
        } else {
            _state.update { it.copy(configureWidgetId = appWidgetId, activeScreen = EditorUiState.Screen.LIBRARY) }
        }
    }

    fun reloadAll() {
        viewModelScope.launch(Dispatchers.IO) {
            VulcanNotificationListener.refreshMediaSnapshot(app)
            val placed = repo.listPlacedWidgets()
            val presets = repo.listPresets()
            val komps = repo.listKomponents()
            val fonts = repo.listCustomFonts()
            val prefs = repo.loadPrefs()
            val apis = repo.listApiConnections()
            val ctx = OfflineTelemetry.collect(app, repo, net)
            _state.update {
                it.copy(
                    placedWidgets = placed,
                    userPresets = presets,
                    savedKomponents = komps,
                    customFonts = fonts,
                    prefs = prefs,
                    apiConnections = apis,
                    telemetry = ctx,
                )
            }
        }
    }

    fun loadAssetBitmap(key: String): Bitmap? = repo.loadAssetBitmap(key, net = net)

    fun loadCustomFont(key: String): Typeface? = repo.loadCustomFont(key)

    fun openEditor(doc: WidgetDocument, appWidgetId: Int = _state.value.configureWidgetId, widthDp: Float = doc.designWidthDp, heightDp: Float = doc.designHeightDp) {
        val firstSelectable = doc.root.children.firstOrNull()?.id ?: "root"
        _state.update {
            it.copy(
                activeScreen = EditorUiState.Screen.EDITOR,
                editingDoc = doc,
                editingWidgetId = appWidgetId,
                editingWidthDp = widthDp.coerceIn(80f, 600f),
                editingHeightDp = heightDp.coerceIn(56f, 600f),
                selectedLayerId = firstSelectable,
                undoStack = emptyList(),
                redoStack = emptyList(),
            )
        }
    }

    fun createBlankWidget(widthDp: Float = 328f, heightDp: Float = 164f) {
        val doc =
            WidgetDocument(
                id = newLayerId("vw"),
                name = "Custom Widget",
                designWidthDp = widthDp,
                designHeightDp = heightDp,
                background =
                    dev.vulcanlauncher.vidgets.model.WidgetBackground(
                        fill = dev.vulcanlauncher.vidgets.model.FillSpec(dev.vulcanlauncher.vidgets.model.FillMode.SOLID, "#FFFFFF"),
                        cornerRadiusDp = 26f,
                        stroke = dev.vulcanlauncher.vidgets.model.StrokeSpec(1.2f, "#DDE2EC"),
                        paddingDp = 12f,
                    ),
                globals = listOf(GlobalVar("accent", GlobalType.COLOR, "Accent", "#2563EB")),
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        name = "Root",
                        children =
                            listOf(
                                WidgetLayer.TextLayer(
                                    id = newLayerId("tx"),
                                    name = "Clock",
                                    transform = LayerTransform(anchor = Anchor.CENTER),
                                    text = "\$df(HH:mm)\$",
                                    sizeSp = 40f,
                                    weight = 300,
                                    color = "#121417",
                                ),
                            ),
                    ),
            )
        openEditor(doc, _state.value.configureWidgetId, widthDp, heightDp)
    }

    fun closeEditor() {
        _state.update { it.copy(activeScreen = EditorUiState.Screen.LIBRARY) }
        reloadAll()
    }

    fun selectLayer(layerId: String) {
        _state.update { it.copy(selectedLayerId = layerId) }
    }

    fun mutateDoc(recordUndo: Boolean = true, transform: (WidgetDocument) -> WidgetDocument) {
        _state.update { s ->
            val cur = s.editingDoc ?: return@update s
            val next = transform(cur)
            if (next == cur) return@update s
            val undo = if (recordUndo) (s.undoStack + cur).takeLast(50) else s.undoStack
            s.copy(editingDoc = next, undoStack = undo, redoStack = if (recordUndo) emptyList() else s.redoStack)
        }
    }

    fun undo() {
        _state.update { s ->
            val cur = s.editingDoc ?: return@update s
            val prev = s.undoStack.lastOrNull() ?: return@update s
            s.copy(
                editingDoc = prev,
                undoStack = s.undoStack.dropLast(1),
                redoStack = (s.redoStack + cur).takeLast(50),
            )
        }
    }

    fun redo() {
        _state.update { s ->
            val cur = s.editingDoc ?: return@update s
            val next = s.redoStack.lastOrNull() ?: return@update s
            s.copy(
                editingDoc = next,
                undoStack = (s.undoStack + cur).takeLast(50),
                redoStack = s.redoStack.dropLast(1),
            )
        }
    }

    fun addLayer(layer: WidgetLayer) {
        val s = _state.value
        val doc = s.editingDoc ?: return
        val selected = doc.root.findById(s.selectedLayerId)
        val targetParentId =
            when {
                selected != null && selected.isContainer() -> selected.id
                selected != null -> doc.root.findParentId(selected.id) ?: "root"
                else -> "root"
            }
        mutateDoc { d ->
            d.copy(root = d.root.addChildTo(targetParentId, layer) as WidgetLayer.OverlapGroup)
        }
        selectLayer(layer.id)
    }

    fun duplicateSelected() {
        val s = _state.value
        val doc = s.editingDoc ?: return
        if (s.selectedLayerId == "root") return
        val target = doc.root.findById(s.selectedLayerId) ?: return
        val parentId = doc.root.findParentId(target.id) ?: "root"
        val clone = target.deepCloneWithNewIds()
        mutateDoc { d ->
            d.copy(root = d.root.addChildTo(parentId, clone) as WidgetLayer.OverlapGroup)
        }
        selectLayer(clone.id)
    }

    fun deleteSelected() {
        val s = _state.value
        if (s.selectedLayerId == "root") return
        val idToDelete = s.selectedLayerId
        mutateDoc { d ->
            d.copy(root = d.root.removeById(idToDelete) as WidgetLayer.OverlapGroup)
        }
        selectLayer("root")
    }

    fun moveSelectedOrder(delta: Int) {
        val s = _state.value
        if (s.selectedLayerId == "root") return
        mutateDoc { d ->
            d.copy(root = d.root.moveChild(s.selectedLayerId, delta) as WidgetLayer.OverlapGroup)
        }
    }

    /** Drops a ready-made no-code block onto the root canvas at exact center-relative dp coordinates. */
    fun addBlockAtDp(
        spec: NoCodeBlockSpec,
        centerOffsetXDp: Float = 0f,
        centerOffsetYDp: Float = 0f,
    ) {
        val sx = if (kotlin.math.abs(centerOffsetXDp) <= 5f) 0 else centerOffsetXDp.roundToInt()
        val sy = if (kotlin.math.abs(centerOffsetYDp) <= 5f) 0 else centerOffsetYDp.roundToInt()
        val layer = spec.create(sx, sy)
        mutateDoc { d ->
            val existingNames = d.globals.map { it.name.lowercase(Locale.ROOT) }.toSet()
            val missingGlobals = spec.requiredGlobals.filter { it.name.lowercase(Locale.ROOT) !in existingNames }
            d.copy(
                globals = d.globals + missingGlobals,
                root = d.root.addChildTo("root", layer) as WidgetLayer.OverlapGroup,
            )
        }
        selectLayer(layer.id)
        showMessage("Added ${spec.title} — drag to move, grab corner to resize")
    }

    /** Records a single undo checkpoint before a continuous canvas drag or resize gesture. */
    fun beginCanvasGesture() {
        _state.update { s ->
            val cur = s.editingDoc ?: return@update s
            s.copy(undoStack = (s.undoStack + cur).takeLast(50), redoStack = emptyList())
        }
    }

    /** Clears live alignment guide overlays when a canvas drag/resize gesture ends. */
    fun endCanvasGesture() {
        _state.update { it.copy(snapGuideX = false, snapGuideY = false) }
    }

    /** Drags selected layer smoothly in dp with magnetic 0-center snap guides. */
    fun dragSelectedByDp(dxDp: Float, dyDp: Float) {
        val id = _state.value.selectedLayerId
        if (id == "root") return
        var snappedX = false
        var snappedY = false
        mutateDoc(recordUndo = false) { d ->
            val updatedRoot =
                d.root.replaceById(id) { layer ->
                    if (layer.locked) layer
                    else {
                        val curX = layer.transform.xDp.toFloatOrNull() ?: 0f
                        val curY = layer.transform.yDp.toFloatOrNull() ?: 0f
                        var nx = curX + dxDp
                        var ny = curY + dyDp
                        if (kotlin.math.abs(nx) <= 4f) {
                            nx = 0f
                            snappedX = true
                        }
                        if (kotlin.math.abs(ny) <= 4f) {
                            ny = 0f
                            snappedY = true
                        }
                        layer.withBase(
                            transform =
                                layer.transform.copy(
                                    xDp = nx.roundToInt().toString(),
                                    yDp = ny.roundToInt().toString(),
                                ),
                        )
                    }
                } as WidgetLayer.OverlapGroup
            d.copy(root = updatedRoot)
        }
        _state.update { it.copy(snapGuideX = snappedX, snapGuideY = snappedY) }
    }

    /** Resizes the selected layer directly from the bottom-right canvas corner handle. */
    fun resizeSelectedByDp(dwDp: Float, dhDp: Float, currentWidthDp: Float, currentHeightDp: Float) {
        val s = _state.value
        val id = s.selectedLayerId
        if (id == "root") return
        val maxW = s.editingWidthDp.coerceAtLeast(60f)
        val maxH = s.editingHeightDp.coerceAtLeast(48f)
        mutateDoc(recordUndo = false) { d ->
            val updatedRoot =
                d.root.replaceById(id) { layer ->
                    if (layer.locked) layer
                    else when (layer) {
                        is WidgetLayer.TextLayer -> {
                            val deltaSp = (dwDp * 0.22f + dhDp * 0.45f)
                            val nextSp = (layer.sizeSp + deltaSp).coerceIn(8f, 96f)
                            layer.copy(sizeSp = (nextSp * 2f).roundToInt() / 2f)
                        }
                        else -> {
                            val baseW = (layer.transform.width as? SizeSpec.Fixed)?.dp ?: currentWidthDp.coerceAtLeast(24f)
                            val baseH = (layer.transform.height as? SizeSpec.Fixed)?.dp ?: currentHeightDp.coerceAtLeast(20f)
                            val nextW = (baseW + dwDp).coerceIn(24f, maxW).roundToInt().toFloat()
                            val nextH = (baseH + dhDp).coerceIn(20f, maxH).roundToInt().toFloat()
                            layer.withBase(
                                transform =
                                    layer.transform.copy(
                                        width = SizeSpec.Fixed(nextW),
                                        height = SizeSpec.Fixed(nextH),
                                    ),
                            )
                        }
                    }
                } as WidgetLayer.OverlapGroup
            d.copy(root = updatedRoot)
        }
    }

    fun updateSelectedLayer(transform: (WidgetLayer) -> WidgetLayer) {
        val id = _state.value.selectedLayerId
        mutateDoc { d ->
            d.copy(root = d.root.replaceById(id, transform) as WidgetLayer.OverlapGroup)
        }
    }

    fun cycleBackdrop() {
        _state.update { s ->
            val all = BackdropMode.entries
            s.copy(backdrop = all[(s.backdrop.ordinal + 1) % all.size])
        }
    }

    fun toggleGrid() = _state.update { it.copy(showGrid = !it.showGrid) }

    fun toggleTouchZones() = _state.update { it.copy(showTouchZones = !it.showTouchZones) }

    fun toggleTestTouchMode() =
        _state.update { s ->
            val next = !s.testTouchMode
            s.copy(
                testTouchMode = next,
                statusMessage = if (next) "Test mode ON — tap buttons on the preview to run actions" else "Edit mode",
            )
        }

    fun setPreviewSize(widthDp: Float, heightDp: Float) {
        _state.update { it.copy(editingWidthDp = widthDp, editingHeightDp = heightDp) }
        mutateDoc { it.copy(designWidthDp = widthDp, designHeightDp = heightDp) }
    }

    fun nudgeSelected(dxDp: Int, dyDp: Int) {
        val id = _state.value.selectedLayerId
        if (id == "root") return
        mutateDoc { d ->
            val updated =
                d.root.replaceById(id) { layer ->
                    val cx = layer.transform.xDp.toFloatOrNull()?.roundToInt() ?: 0
                    val cy = layer.transform.yDp.toFloatOrNull()?.roundToInt() ?: 0
                    layer.withBase(transform = layer.transform.copy(xDp = (cx + dxDp).toString(), yDp = (cy + dyDp).toString()))
                } as WidgetLayer.OverlapGroup
            d.copy(root = updated)
        }
    }

    fun saveSelectedAsKomponent() {
        val s = _state.value
        val doc = s.editingDoc ?: return
        val layer = doc.root.findById(s.selectedLayerId) ?: return
        if (layer.id == "root") return
        val komp =
            if (layer is WidgetLayer.KomponentLayer) layer.copy(id = newLayerId("kp"))
            else WidgetLayer.KomponentLayer(
                id = newLayerId("kp"),
                name = layer.name,
                globals = doc.globals,
                children = listOf(layer),
            )
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveKomponent(komp)
            val komps = repo.listKomponents()
            _state.update { it.copy(savedKomponents = komps, statusMessage = "Saved \"${komp.name}\" as reusable Komponent") }
        }
    }

    fun importCustomFontForSelected(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: return@launch
            if (bytes.size > 4 * 1024 * 1024) {
                showMessage("Font file too large (max 4 MB)")
                return@launch
            }
            val key = repo.saveAsset("fonts/font_${System.currentTimeMillis()}.ttf", bytes)
            val fonts = repo.listCustomFonts()
            withContext(Dispatchers.Main) {
                _state.update { it.copy(customFonts = fonts) }
                updateSelectedLayer { l -> if (l is WidgetLayer.TextLayer) l.copy(fontFamily = key) else l }
                showMessage("Custom font applied")
            }
        }
    }

    /** Executes a layer's TouchAction live inside the Editor preview (bridging KWGT's save-and-exit limitation). */
    fun testTouchActionInEditor(action: dev.vulcanlauncher.vidgets.model.TouchAction) {
        val doc = _state.value.editingDoc ?: return
        when (action.type) {
            dev.vulcanlauncher.vidgets.model.TouchActionType.NONE -> Unit
            dev.vulcanlauncher.vidgets.model.TouchActionType.TOGGLE_GLOBAL -> {
                val cur = doc.globals.firstOrNull { it.name.equals(action.target, true) } ?: return
                val isOn = cur.value.equals("true", true) || cur.value == "1"
                val next = if (isOn) "false" else "true"
                updateGlobalValue(cur.name, next)
                showMessage("Toggled ${cur.name} → $next")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.CYCLE_GLOBAL -> {
                val cur = doc.globals.firstOrNull { it.name.equals(action.target, true) } ?: return
                if (cur.options.isEmpty()) return
                val idx = cur.options.indexOfFirst { it.equals(cur.value, true) }
                val next = cur.options[(idx + 1) % cur.options.size]
                updateGlobalValue(cur.name, next)
                showMessage("Cycled ${cur.name} → $next")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.SET_GLOBAL -> {
                updateGlobalValue(action.target, action.arg)
                showMessage("Set ${action.target} → ${action.arg}")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.COUNTER_STEP -> {
                val delta = action.arg.toIntOrNull() ?: 1
                repo.stepCounter(action.target, delta)
                reloadAll()
                showMessage("Counter ${action.target} ${if (delta >= 0) "+$delta" else "$delta"}")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.COUNTER_RESET -> {
                repo.resetCounter(action.target)
                reloadAll()
                showMessage("Reset counter ${action.target}")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.TIMER_TOGGLE -> {
                repo.toggleTimer(action.target, action.arg.toIntOrNull() ?: 25)
                reloadAll()
                showMessage("Toggled timer ${action.target}")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.TIMER_RESET -> {
                repo.resetTimer(action.target)
                reloadAll()
                showMessage("Reset timer ${action.target}")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.MEDIA -> {
                VulcanNotificationListener.sendMediaCommand(app, action.target.ifEmpty { "toggle" })
                showMessage("Media: ${action.target.ifEmpty { "toggle" }}")
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.VOLUME_STEP -> showMessage("Volume: ${action.target}")
            dev.vulcanlauncher.vidgets.model.TouchActionType.REFRESH -> refreshNetworkDataNow()
            dev.vulcanlauncher.vidgets.model.TouchActionType.LAUNCH_APP -> showMessage("Would launch: ${action.target}")
            dev.vulcanlauncher.vidgets.model.TouchActionType.COPY_TEXT -> showMessage("Would copy: ${action.target}")
            dev.vulcanlauncher.vidgets.model.TouchActionType.OPEN_URL -> showMessage("Would open: ${action.target}")
            dev.vulcanlauncher.vidgets.model.TouchActionType.OPEN_CLOCK -> showMessage("Opens Clock / Alarms")
            dev.vulcanlauncher.vidgets.model.TouchActionType.OPEN_CALENDAR -> showMessage("Opens Calendar")
            dev.vulcanlauncher.vidgets.model.TouchActionType.SEND_BROADCAST -> showMessage("Broadcast: ${action.target}")
            dev.vulcanlauncher.vidgets.model.TouchActionType.API_CALL -> {
                val conn = _state.value.apiConnections.firstOrNull { it.id.equals(action.target.trim(), true) }
                if (conn != null) {
                    testApiConnection(conn)
                    showMessage("Triggered API: ${conn.name}")
                } else {
                    showMessage("API \"${action.target}\" not configured yet (Settings → API)")
                }
            }
            dev.vulcanlauncher.vidgets.model.TouchActionType.OPEN_EDITOR -> showMessage("Opens Vidgets editor")
        }
        for (chained in action.chain) testTouchActionInEditor(chained)
    }

    fun updateGlobalValue(name: String, newValue: String) {
        mutateDoc { it.withGlobalValue(name, newValue) }
    }

    fun addGlobal(g: GlobalVar) {
        mutateDoc { d ->
            if (d.globals.any { it.name.equals(g.name, true) }) d else d.copy(globals = d.globals + g)
        }
    }

    fun removeGlobal(name: String) {
        mutateDoc { d -> d.copy(globals = d.globals.filterNot { it.name.equals(name, true) }) }
    }

    fun saveAndApply(onConfiguredWidget: (Int) -> Unit = {}) {
        val s = _state.value
        val doc = s.editingDoc ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repo.savePreset(doc)
            val wid = s.editingWidgetId
            if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
                repo.savePlacedWidget(wid, doc, s.editingWidthDp, s.editingHeightDp)
                BaseVulcanWidgetProvider.pushWidget(app, wid)
                WidgetUpdateCoordinator.syncWorkSchedule(app)
                NetworkSyncWorker.enqueueOneShot(app)
            }
            val placed = repo.listPlacedWidgets()
            val presets = repo.listPresets()
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        placedWidgets = placed,
                        userPresets = presets,
                        statusMessage = if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) "Saved & applied to Home" else "Saved to My Widgets",
                    )
                }
                if (wid != AppWidgetManager.INVALID_APPWIDGET_ID && s.configureWidgetId == wid) {
                    onConfiguredWidget(wid)
                }
            }
        }
    }

    fun quickSaveOrApply(doc: WidgetDocument, onConfiguredWidget: (Int) -> Unit = {}) {
        val s = _state.value
        val copyDoc = if (doc.id.startsWith("preset_")) doc.copy(id = newLayerId("vw")) else doc
        viewModelScope.launch(Dispatchers.IO) {
            repo.savePreset(copyDoc)
            val wid = s.configureWidgetId
            if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
                repo.savePlacedWidget(wid, copyDoc, copyDoc.designWidthDp, copyDoc.designHeightDp)
                BaseVulcanWidgetProvider.pushWidget(app, wid)
                WidgetUpdateCoordinator.syncWorkSchedule(app)
                NetworkSyncWorker.enqueueOneShot(app)
            }
            val placed = repo.listPlacedWidgets()
            val presets = repo.listPresets()
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        placedWidgets = placed,
                        userPresets = presets,
                        statusMessage = if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) "Applied \"${copyDoc.name}\" to Home" else "Saved \"${copyDoc.name}\" to My Widgets",
                    )
                }
                if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    onConfiguredWidget(wid)
                }
            }
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deletePreset(id)
            reloadAll()
        }
    }

    fun importFromText(raw: String) {
        when (val res = WidgetCodec.decodeAny(raw)) {
            is CodecResult.Ok -> {
                repo.savePreset(res.value)
                reloadAll()
                openEditor(res.value)
                showMessage("Imported \"${res.value.name}\"")
            }
            is CodecResult.Error -> showMessage("Import failed: ${res.reason}")
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                showMessage("Could not read file")
                return@launch
            }
            // ZIP magic PK\x03\x04 -> .vwgt archive, otherwise UTF-8 JSON
            val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
            val decoded =
                if (isZip) {
                    when (val z = WidgetCodec.decodeVwgtZip(bytes)) {
                        is CodecResult.Ok -> {
                            for ((k, v) in z.value.assets) repo.saveAsset(k, v)
                            CodecResult.Ok(z.value.document)
                        }
                        is CodecResult.Error -> z
                    }
                } else {
                    WidgetCodec.decodeAny(String(bytes, Charsets.UTF_8))
                }
            withContext(Dispatchers.Main) {
                when (decoded) {
                    is CodecResult.Ok -> {
                        repo.savePreset(decoded.value)
                        reloadAll()
                        openEditor(decoded.value)
                        showMessage("Imported \"${decoded.value.name}\"")
                    }
                    is CodecResult.Error -> showMessage("Import failed: ${decoded.reason}")
                }
            }
        }
    }

    fun importLocalImageForSelected(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: return@launch
            if (bytes.size > 4 * 1024 * 1024) {
                showMessage("Image too large (max 4 MB)")
                return@launch
            }
            val key = repo.saveAsset("assets/img_${System.currentTimeMillis()}.png", bytes)
            withContext(Dispatchers.Main) {
                updateSelectedLayer { l -> if (l is WidgetLayer.ImageLayer) l.copy(source = key) else l }
                showMessage("Image attached")
            }
        }
    }

    fun exportVwgtBytes(): ByteArray? {
        val doc = _state.value.editingDoc ?: return null
        return WidgetCodec.encodeVwgtZip(WidgetPackage(doc))
    }

    fun updatePrefs(newPrefs: AppPrefs) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.savePrefs(newPrefs)
            WidgetUpdateCoordinator.syncWorkSchedule(app)
            if (!newPrefs.offlineOnly) net.fetchWeatherNow(newPrefs)
            val ctx = OfflineTelemetry.collect(app, repo, net)
            WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update { it.copy(prefs = newPrefs, telemetry = ctx) }
        }
    }

    fun refreshNetworkDataNow() {
        val prefs = _state.value.prefs
        if (prefs.offlineOnly) {
            showMessage("Offline-only mode is on")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            net.fetchWeatherNow(prefs)
            net.fetchAirQualityNow(prefs)
            _state.value.editingDoc?.let { doc ->
                val deps = dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer.analyze(doc)
                for (u in deps.rssUrls) net.fetchRssFeed(u, offlineOnly = false)
                for (u in deps.jsonUrls) net.fetchJsonFeed(u, offlineOnly = false)
                for (u in deps.imageUrls) net.fetchRemoteImage(u, offlineOnly = false)
                if (deps.apiNames.isNotEmpty()) {
                    val conns = repo.listApiConnections().associateBy { it.id.lowercase(Locale.US) }
                    for (n in deps.apiNames) conns[n]?.let { net.fetchApiConnection(it, offlineOnly = false) }
                }
            }
            val ctx = OfflineTelemetry.collect(app, repo, net)
            WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update { it.copy(telemetry = ctx, statusMessage = "Data refreshed") }
        }
    }

    fun saveApiConnection(conn: ApiConnection) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveApiConnection(conn)
            val list = repo.listApiConnections()
            _state.update { it.copy(apiConnections = list, statusMessage = "Saved API \"${conn.id}\"") }
        }
    }

    fun deleteApiConnection(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteApiConnection(id)
            val list = repo.listApiConnections()
            _state.update { it.copy(apiConnections = list, statusMessage = "Removed API \"$id\"") }
        }
    }

    fun testApiConnection(conn: ApiConnection) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(testingApi = true, apiTestResult = null) }
            val res = net.fetchApiConnection(conn, _state.value.prefs.offlineOnly)
            val ctx = OfflineTelemetry.collect(app, repo, net)
            _state.update { it.copy(testingApi = false, apiTestResult = res, telemetry = ctx) }
        }
    }

    fun clearApiTestResult() {
        _state.update { it.copy(apiTestResult = null) }
    }

    fun searchCities(query: String) {
        val prefs = _state.value.prefs
        if (prefs.offlineOnly) return
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(searchingCities = true) }
            val results = net.searchCities(query, offlineOnly = false)
            _state.update { it.copy(citySearchResults = results, searchingCities = false) }
        }
    }

    fun showMessage(msg: String?) = _state.update { it.copy(statusMessage = msg) }

    private fun loadInstalledAppsAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps =
                runCatching { pm.queryIntentActivities(mainIntent, 0) }
                    .getOrNull()
                    .orEmpty()
                    .mapNotNull { ri ->
                        val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                        val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                        InstalledAppInfo(pkg, label)
                    }
                    .distinctBy { it.pkg }
                    .sortedBy { it.label.lowercase(Locale.US) }
            _state.update { it.copy(installedApps = apps) }
        }
    }
}
