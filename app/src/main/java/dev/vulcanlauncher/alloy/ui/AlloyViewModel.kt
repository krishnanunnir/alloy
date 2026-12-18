package dev.vulcanlauncher.alloy.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.ApiConnection
import dev.vulcanlauncher.alloy.data.ApiTestResult
import dev.vulcanlauncher.alloy.data.AppPrefs
import dev.vulcanlauncher.alloy.data.BackdropCutout
import dev.vulcanlauncher.alloy.data.GalleryCatalog
import dev.vulcanlauncher.alloy.data.GeocodedCity
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.data.PlacedWidgetBinding
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.host.BaseVulcanWidgetProvider
import dev.vulcanlauncher.alloy.host.NetworkSyncWorker
import dev.vulcanlauncher.alloy.host.PinRequestResult
import dev.vulcanlauncher.alloy.host.VulcanWallpaperService
import dev.vulcanlauncher.alloy.host.WidgetPinReceiver
import dev.vulcanlauncher.alloy.host.WidgetPreviewPublisher
import dev.vulcanlauncher.alloy.host.WidgetUpdateCoordinator
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookCodec
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.VWGT_MAX_ZIP_TOTAL_BYTES
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.WidgetPackage
import dev.vulcanlauncher.alloy.model.childrenOf
import dev.vulcanlauncher.alloy.model.newLayerId
import dev.vulcanlauncher.alloy.model.withGlobalValue
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AlloyUiState(
    val configureWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val placedWidgets: List<PlacedWidgetBinding> = emptyList(),
    val activeWallpaper: WidgetDocument? = null,
    /** True when Alloy is the system's live wallpaper. */
    val wallpaperIsLive: Boolean = false,
    /** Android's id for the Home screen wallpaper now (-1 if unknown), to tell whether Alloy's still one is still set. */
    val systemWallpaperId: Int = -1,
    /** Built-in widgets shipped in the APK (assets/gallery). */
    val gallery: List<WidgetDocument> = emptyList(),
    /** False until the first load finishes, so the screen can pick its opening tab. */
    val loaded: Boolean = false,
    /** A widget the user just put on Home from this app (shows the added state). */
    val added: PlacedWidgetBinding? = null,
    val userPresets: List<WidgetDocument> = emptyList(),
    val prefs: AppPrefs = AppPrefs(),
    val telemetry: FormulaContext = FormulaContext(),
    val apiConnections: List<ApiConnection> = emptyList(),
    val apiTestResult: ApiTestResult? = null,
    val testingApi: Boolean = false,
    val citySearchResults: List<GeocodedCity> = emptyList(),
    val searchingCities: Boolean = false,
    /** Widget arriving from Web Studio deep link (`alloy://import#w=...`) or a scanned QR code. */
    val incomingDoc: WidgetDocument? = null,
    /** Optional target placed widget ID for seamless "Edit on Web -> Update Home #id" round-tripping. */
    val incomingTargetWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    /** Staged assets from an incoming `.vwgt` archive (only committed to disk when user confirms Save/Enable). */
    val pendingIncomingAssets: Map<String, ByteArray> = emptyMap(),
    /** Existing placed widget opened directly for quick Globals tweak / swap. */
    val inspectingPlaced: PlacedWidgetBinding? = null,
    val hasWallpaperBackdrop: Boolean = false,
    val statusMessage: String? = null,
    /** A theme set arriving from a link or a scanned code (`/open#theme=...`), shown before it replaces anything. */
    val incomingTheme: dev.vulcanlauncher.alloy.model.AlloyTheme? = null,
    /** Which parts of [incomingTheme] to preselect (the link's `parts` hint). */
    val incomingThemeParts: List<String> = dev.vulcanlauncher.alloy.model.ThemeCodec.PARTS,
    /** The parts the incoming look carries; [incomingTheme] holds only what a v1 theme can. */
    val incomingOffered: List<String> = dev.vulcanlauncher.alloy.model.ThemeCodec.PARTS,
    /** The incoming look's live wallpaper, when it names a built-in one instead of a still. */
    val incomingWallpaper: WidgetDocument? = null,
    /** The incoming look's built-in and edited widgets, beside the theme clock and player. */
    val incomingPieces: List<WidgetDocument> = emptyList(),
    /** True when [incomingTheme] is the whole look, so it can be kept as a set. */
    val incomingFitsTheme: Boolean = true,
)

class AlloyViewModel(application: Application) : AndroidViewModel(application) {
    private val app = AlloyApp.of(application)
    private val repo = app.repository
    private val net = app.networkStore

    private val _state = MutableStateFlow(AlloyUiState())
    val state: StateFlow<AlloyUiState> = _state.asStateFlow()

    /** Doc id of the widget whose pin dialog is open, so only that confirmation shows the added state. */
    private var pendingPinDocId: String? = null

    init {
        reloadAll()
        viewModelScope.launch {
            WidgetPinReceiver.pinned.collect { wid ->
                val binding = withContext(Dispatchers.IO) { repo.loadPlacedWidget(wid) } ?: return@collect
                reloadAll()
                if (binding.document.id == pendingPinDocId) {
                    pendingPinDocId = null
                    _state.update { it.copy(added = binding) }
                }
            }
        }
        viewModelScope.launch {
            WidgetPinReceiver.notPlaced.collect { name ->
                pendingPinDocId = null
                reloadAll()
                showMessage("Your launcher didn't place $name. Add it from its widget list, under Alloy.")
            }
        }
    }

    /** Placed widgets a launcher actually shows; an id a launcher dropped or never bound is not on Home. */
    private fun boundPlaced(): List<PlacedWidgetBinding> {
        val bound = BaseVulcanWidgetProvider.allActiveWidgetIds(app).toSet()
        return repo.listPlacedWidgets().filter { it.appWidgetId in bound }
    }

    fun dismissAdded() = _state.update { it.copy(added = null) }

    fun reloadAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = repo.loadPrefs()
            val placed = boundPlaced()
            val activeWp = repo.loadActiveWallpaper()
            val presets = repo.listPresets()
            val conns = repo.listApiConnections()
            val ctx = OfflineTelemetry.collect(app, repo, net)
            val gallery = GalleryCatalog.all(app)
            val live = runCatching { WallpaperManager.getInstance(app).wallpaperInfo?.packageName == app.packageName }.getOrDefault(false)
            val wallId = runCatching { WallpaperManager.getInstance(app).getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
            _state.update {
                it.copy(
                    loaded = true,
                    gallery = gallery,
                    wallpaperIsLive = live,
                    systemWallpaperId = wallId,
                    prefs = prefs,
                    placedWidgets = placed,
                    activeWallpaper = activeWp,
                    userPresets = presets,
                    apiConnections = conns,
                    telemetry = ctx,
                    hasWallpaperBackdrop = repo.hasWallpaperBackdrop(),
                )
            }
        }
    }

    fun loadAssetBitmap(key: String): Bitmap? {
        if (key.startsWith("https://", ignoreCase = true)) {
            return net.loadCachedRemoteImage(key)
        }
        val staged = _state.value.pendingIncomingAssets[key]
        if (staged != null) {
            return runCatching { android.graphics.BitmapFactory.decodeByteArray(staged, 0, staged.size) }.getOrNull()
        }
        return repo.loadAssetBitmap(key)
    }

    fun loadCustomFont(key: String): Typeface? = repo.loadCustomFont(key)

    /** Handles `APPWIDGET_CONFIGURE`, placed-widget inspection, `alloy://` and `https://.../#w=` links. */
    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val isLauncherConfigure = intent.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            val existing = repo.loadPlacedWidget(wid)
            val awm = AppWidgetManager.getInstance(app)
            val opts = awm.getAppWidgetOptions(wid)
            val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 20 }?.toFloat()
            val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 20 }?.toFloat()
            if (existing != null) {
                val sized = existing.copy(widthDp = w ?: existing.widthDp, heightDp = h ?: existing.heightDp)
                _state.update {
                    it.copy(
                        // Never corrupt configureWidgetId when user simply taps an existing placed widget!
                        configureWidgetId = if (isLauncherConfigure) wid else AppWidgetManager.INVALID_APPWIDGET_ID,
                        inspectingPlaced = sized,
                    )
                }
            } else if (isLauncherConfigure) {
                _state.update { it.copy(configureWidgetId = wid, inspectingPlaced = null) }
            }
            return
        }

        val dataUri = intent.data ?: return
        val scheme = dataUri.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme in setOf("alloy", "vidgets", "https", "http")) {
            val explicitWid = dataUri.getQueryParameter("wid")?.toIntOrNull() ?: AppWidgetManager.INVALID_APPWIDGET_ID
            importFromLink(dataUri.toString(), explicitTargetWidgetId = explicitWid)
        }
    }

    fun dismissIncoming() =
        _state.update {
            it.copy(
                incomingDoc = null,
                incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                pendingIncomingAssets = emptyMap(),
            )
        }

    fun openPlacedInspector(binding: PlacedWidgetBinding) = _state.update { it.copy(inspectingPlaced = binding) }

    fun dismissPlacedInspector() = _state.update { it.copy(inspectingPlaced = null) }

    private fun commitStagedAssetsIfAny() {
        val staged = _state.value.pendingIncomingAssets
        if (staged.isNotEmpty()) {
            for ((k, bytes) in staged) repo.saveAsset(k, bytes)
        }
    }

    /** Saves [doc] as the active KLWP live wallpaper, hot-reloads [VulcanWallpaperService], and returns the system picker intent. */
    fun applyAsLiveWallpaper(doc: WidgetDocument): Intent {
        commitStagedAssetsIfAny()
        val wpDoc =
            if (doc.kind == DocumentKind.WALLPAPER) doc
            else doc.copy(kind = DocumentKind.WALLPAPER)
        repo.saveActiveWallpaper(wpDoc)
        repo.savePreset(wpDoc)
        VulcanWallpaperService.notifyWallpaperUpdated(app)
        if (!repo.loadPrefs().offlineOnly && FormulaAnalyzer.analyze(wpDoc).needsNetwork) {
            NetworkSyncWorker.enqueueOneShot(app)
        }
        _state.update {
            it.copy(
                activeWallpaper = wpDoc,
                userPresets = repo.listPresets(),
                incomingDoc = null,
                incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                pendingIncomingAssets = emptyMap(),
                statusMessage = "Live Wallpaper ready — tap Set Wallpaper",
            )
        }
        return Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(app, VulcanWallpaperService::class.java),
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Enables [doc] on Home:
     * - If [targetWidgetId] is valid (launcher `APPWIDGET_CONFIGURE` OR round-trip "Update Home #id"), updates that exact slot.
     * - Otherwise requests Android 8+ 1-tap `requestPinAppWidget()`.
     */
    fun enableOnHome(
        doc: WidgetDocument,
        targetWidgetId: Int = _state.value.configureWidgetId,
        onConfiguredWidget: (Int) -> Unit = {},
    ) {
        val personalDoc = if (doc.id.startsWith("preset_")) doc.copy(id = newLayerId("vw")) else doc
        viewModelScope.launch(Dispatchers.IO) {
            commitStagedAssetsIfAny()
            if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                repo.savePreset(personalDoc)
                val existing = repo.loadPlacedWidget(targetWidgetId)
                val w = existing?.widthDp ?: personalDoc.designWidthDp
                val h = existing?.heightDp ?: personalDoc.designHeightDp
                repo.savePlacedWidget(targetWidgetId, personalDoc, w, h)
                BaseVulcanWidgetProvider.pushWidget(app, targetWidgetId)
                WidgetUpdateCoordinator.syncWorkSchedule(app)
                NetworkSyncWorker.enqueueOneShot(app)
                val placed = boundPlaced()
                val presets = repo.listPresets()
                val wasConfigure = _state.value.configureWidgetId == targetWidgetId
                withContext(Dispatchers.Main) {
                    _state.update {
                        it.copy(
                            placedWidgets = placed,
                            userPresets = presets,
                            incomingDoc = null,
                            incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                            pendingIncomingAssets = emptyMap(),
                            inspectingPlaced = null,
                            configureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                            statusMessage = if (existing != null) "Updated Home #$targetWidgetId" else "Enabled \"${personalDoc.name}\" on Home",
                        )
                    }
                    if (wasConfigure) onConfiguredWidget(targetWidgetId)
                }
                return@launch
            }

            // The preset is saved when the pin is confirmed (WidgetPinReceiver), so a cancelled starter add leaves no trace.
            pendingPinDocId = personalDoc.id
            val pinResult = WidgetPinReceiver.requestPin(app, personalDoc)
            if (pinResult != PinRequestResult.REQUESTED) repo.savePreset(personalDoc)
            val presets = repo.listPresets()
            withContext(Dispatchers.Main) {
                val msg =
                    when (pinResult) {
                        PinRequestResult.REQUESTED -> null
                        PinRequestResult.UNSUPPORTED_LAUNCHER ->
                            "Saved \"${personalDoc.name}\" — long-press Home → Widgets → Alloy to place"
                        PinRequestResult.FAILED -> "Saved \"${personalDoc.name}\" — place from Home widget picker"
                    }
                _state.update {
                    it.copy(
                        userPresets = presets,
                        incomingDoc = null,
                        incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                        pendingIncomingAssets = emptyMap(),
                        statusMessage = msg,
                    )
                }
            }
        }
    }

    fun updatePlacedWidget(appWidgetId: Int, doc: WidgetDocument) {
        enableOnHome(doc, targetWidgetId = appWidgetId)
    }

    fun updatePlacedWidgetScale(appWidgetId: Int, scalePct: Int, fillWidth: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updatePlacedWidgetScale(appWidgetId, scalePct, fillWidth)
            BaseVulcanWidgetProvider.pushWidget(app, appWidgetId)
            val activeIds = BaseVulcanWidgetProvider.allActiveWidgetIds(app).toSet()
            val placed = repo.listPlacedWidgets().filter { it.appWidgetId in activeIds }
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        placedWidgets = placed,
                        inspectingPlaced = placed.firstOrNull { p -> p.appWidgetId == appWidgetId } ?: it.inspectingPlaced,
                    )
                }
            }
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deletePreset(id)
            reloadAll()
            showMessage("Removed from your widgets")
        }
    }

    /** Keeps customize-sheet changes: saves the widget and, when it is on Home, redraws that instance at once. */
    fun saveTweaks(doc: WidgetDocument, placedWidgetId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.savePreset(doc)
            if (doc.kind == DocumentKind.WALLPAPER && repo.loadActiveWallpaper()?.id == doc.id) {
                repo.saveActiveWallpaper(doc)
                VulcanWallpaperService.notifyWallpaperUpdated(app)
                _state.update { it.copy(activeWallpaper = doc) }
            }
            // Every Home copy of this widget shows the change (My widgets lists it once).
            for (p in repo.listPlacedWidgets().filter { it.appWidgetId == placedWidgetId || it.document.id == doc.id }) {
                repo.savePlacedWidget(p.appWidgetId, doc, p.widthDp, p.heightDp)
                BaseVulcanWidgetProvider.pushWidget(app, p.appWidgetId)
            }
            val all = boundPlaced()
            val presets = repo.listPresets()
            _state.update { it.copy(placedWidgets = all, userPresets = presets) }
        }
    }

    /** Builds Web Studio URL with optional `?wid=<id>` + `#w=<encoded>` so edits round-trip right back to the placed Home slot. */
    fun buildWebStudioUrl(doc: WidgetDocument? = null, placedWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID): String {
        val base = _state.value.prefs.studioUrl.trim().substringBefore('#').ifEmpty { AppPrefs.DEFAULT_STUDIO_URL }
        if (doc == null) return base
        val withWid =
            if (placedWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val sep = if (base.contains('?')) '&' else '?'
                "$base${sep}wid=$placedWidgetId"
            } else {
                base
            }
        return WidgetCodec.encodeShareLink(doc, withWid) ?: run {
            showMessage("Widget too large for URL link — use Export .vwgt instead")
            withWid
        }
    }

    /** Packs [doc] plus all referenced local assets & custom fonts into a portable `.vwgt` ZIP archive. */
    /** The only two ways in (pasted/opened link, scanned QR) both land here. Returns true when a widget was staged. */
    /** The widget a link names, without importing it (for the paste sheet's clipboard offer). */
    fun peekLink(raw: String?): WidgetDocument? {
        if (raw.isNullOrBlank()) return null
        WidgetCodec.presetIdFromLink(raw)?.let { return GalleryCatalog.find(app, it) }
        return (WidgetCodec.decodeLink(raw) as? CodecResult.Ok)?.value
    }

    fun importFromLink(raw: String, explicitTargetWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID): Boolean {
        if (raw.contains("#theme=") || raw.contains("&theme=")) return importLook(raw)
        val presetId = WidgetCodec.presetIdFromLink(raw)
        val res =
            if (presetId != null) {
                GalleryCatalog.find(app, presetId)?.let { CodecResult.Ok(it) } ?: run {
                    showMessage("This widget is newer than this version of Alloy. Update the app to add it.")
                    return false
                }
            } else {
                WidgetCodec.decodeLink(raw)
            }
        when (res) {
            is CodecResult.Ok -> {
                val doc = res.value
                // Reload from disk so widgets pinned in the background (WidgetPinReceiver) are immediately matched.
                val freshPlaced = boundPlaced()
                val matchedWid =
                    when {
                        explicitTargetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                            freshPlaced.any { it.appWidgetId == explicitTargetWidgetId } -> explicitTargetWidgetId
                        // A starter widget can be on Home many times; only an explicit ?wid= picks one to replace.
                        presetId != null -> AppWidgetManager.INVALID_APPWIDGET_ID
                        else -> freshPlaced.firstOrNull { it.document.id == doc.id }?.appWidgetId ?: AppWidgetManager.INVALID_APPWIDGET_ID
                    }
                // A scanned or opened widget is one of the user's widgets from now on, added to Home or not.
                repo.savePreset(doc)
                _state.update {
                    it.copy(
                        userPresets = repo.listPresets(),
                        placedWidgets = freshPlaced,
                        incomingDoc = doc,
                        incomingTargetWidgetId = matchedWid,
                        pendingIncomingAssets = emptyMap(),
                    )
                }
                return true
            }
            is CodecResult.Error -> {
                showMessage(if (res.reason == "not_a_link") "That isn't an Alloy widget link" else "Couldn't read that widget (${res.reason})")
                return false
            }
        }
    }

    fun testTouchAction(doc: WidgetDocument, action: TouchAction, onUpdatedDoc: (WidgetDocument) -> Unit) {
        if (action.haptic) {
            dev.vulcanlauncher.alloy.host.TouchActionExecutor.performTapHaptic(app)
        }
        var current = doc
        when (action.type) {
            TouchActionType.NONE -> Unit
            TouchActionType.TOGGLE_GLOBAL -> {
                val cur = current.globals.firstOrNull { it.name.equals(action.target, true) } ?: return
                val next = if (cur.value.equals("true", true) || cur.value == "1") "false" else "true"
                current = current.withGlobalValue(cur.name, next)
                onUpdatedDoc(current)
                showMessage("Toggled ${cur.name} → $next")
            }
            TouchActionType.CYCLE_GLOBAL -> {
                val cur = current.globals.firstOrNull { it.name.equals(action.target, true) } ?: return
                if (cur.options.isEmpty()) return
                val idx = cur.options.indexOfFirst { it.equals(cur.value, true) }
                val next = cur.options[(idx + 1) % cur.options.size]
                current = current.withGlobalValue(cur.name, next)
                onUpdatedDoc(current)
                showMessage("Cycled ${cur.name} → $next")
            }
            TouchActionType.SET_GLOBAL -> {
                current = current.withGlobalValue(action.target, action.arg)
                onUpdatedDoc(current)
                showMessage("Set ${action.target} → ${action.arg}")
            }
            TouchActionType.COUNTER_STEP -> {
                val delta = action.arg.toIntOrNull() ?: 1
                repo.stepCounter(action.target, delta)
                reloadAll()
                showMessage("Counter ${action.target} ${if (delta >= 0) "+$delta" else "$delta"}")
            }
            TouchActionType.COUNTER_RESET -> {
                repo.resetCounter(action.target)
                reloadAll()
                showMessage("Reset counter ${action.target}")
            }
            TouchActionType.TIMER_TOGGLE -> {
                repo.toggleTimer(action.target, action.arg.toIntOrNull() ?: 25)
                reloadAll()
                showMessage("Toggled timer ${action.target}")
            }
            TouchActionType.TIMER_RESET -> {
                repo.resetTimer(action.target)
                reloadAll()
                showMessage("Reset timer ${action.target}")
            }
            TouchActionType.MEDIA -> {
                VulcanNotificationListener.sendMediaCommand(app, action.target.ifEmpty { "toggle" })
                showMessage("Media: ${action.target.ifEmpty { "toggle" }}")
            }
            TouchActionType.REFRESH -> refreshNetworkDataNow()
            TouchActionType.API_CALL -> {
                val conn = _state.value.apiConnections.firstOrNull { it.id.equals(action.target.trim(), true) }
                if (conn != null) {
                    testApiConnection(conn)
                    showMessage("Triggered API: ${conn.name}")
                } else {
                    showMessage("Add API \"${action.target}\" in Bridge → API Vault")
                }
            }
            TouchActionType.LAUNCH_APP -> showMessage("Launches app: ${action.target}")
            TouchActionType.OPEN_CLOCK -> showMessage("Opens Clock & Alarms")
            TouchActionType.OPEN_CALENDAR -> showMessage("Opens Calendar")
            TouchActionType.OPEN_URL -> showMessage("Opens URL: ${action.target}")
            TouchActionType.COPY_TEXT -> showMessage("Copies text: ${action.target}")
            TouchActionType.VOLUME_STEP -> showMessage("Volume: ${action.target}")
            TouchActionType.SEND_BROADCAST -> showMessage("Broadcast: ${action.target}")
            TouchActionType.TOGGLE_FLASHLIGHT -> {
                val ok = dev.vulcanlauncher.alloy.data.TorchController.toggle(app, action.target.ifEmpty { "toggle" })
                reloadAll()
                showMessage(if (ok) "Flashlight: ${if (dev.vulcanlauncher.alloy.data.TorchController.isOn(app)) "ON" else "OFF"}" else "Flashlight unavailable")
            }
            TouchActionType.LAUNCH_INTENT -> showMessage("Intent: ${action.target}")
            TouchActionType.PAGER -> showMessage("Pager: ${action.target.ifEmpty { "next" }}")
            TouchActionType.OPEN_EDITOR -> showMessage("Opens Alloy customize sheet")
        }
        for (chained in action.chain) testTouchAction(current, chained, onUpdatedDoc)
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
            val conns = repo.listApiConnections().associateBy { it.id.lowercase(Locale.US) }
            val allDocs =
                repo.listPlacedWidgets().map { it.document } +
                    listOfNotNull(_state.value.incomingDoc, _state.value.inspectingPlaced?.document)
            for (doc in allDocs) {
                val deps = FormulaAnalyzer.analyze(doc)
                for (u in deps.rssUrls) net.fetchRssFeed(u, offlineOnly = false)
                for (u in deps.jsonUrls) net.fetchJsonFeed(u, offlineOnly = false)
                for (u in deps.imageUrls) net.fetchRemoteImage(u, offlineOnly = false)
                for (n in deps.apiNames) {
                    val c = conns[n] ?: continue
                    // Never auto-fire mutating POST/PUT/PATCH/DELETE webhooks on refresh!
                    if (c.method.equals("GET", ignoreCase = true)) {
                        net.fetchApiConnection(c, offlineOnly = false)
                    }
                }
            }
            val ctx = OfflineTelemetry.collect(app, repo, net)
            WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update { it.copy(telemetry = ctx, statusMessage = "Live widget data refreshed") }
        }
    }

    fun saveApiConnection(conn: ApiConnection) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveApiConnection(conn)
            val list = repo.listApiConnections()
            val prefs = repo.loadPrefs()
            if (!prefs.offlineOnly && conn.method.equals("GET", ignoreCase = true)) {
                net.fetchApiConnection(conn, offlineOnly = false)
            }
            val ctx = OfflineTelemetry.collect(app, repo, net)
            WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update {
                it.copy(
                    apiConnections = list,
                    telemetry = ctx,
                    statusMessage = "Saved API \"${conn.id}\"",
                )
            }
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
            WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update { it.copy(testingApi = false, apiTestResult = res, telemetry = ctx) }
        }
    }

    fun clearApiTestResult() = _state.update { it.copy(apiTestResult = null) }

    fun searchCities(query: String) {
        val prefs = _state.value.prefs
        if (prefs.offlineOnly) return
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(searchingCities = true) }
            val results = net.searchCities(query, offlineOnly = false)
            _state.update { it.copy(citySearchResults = results, searchingCities = false) }
        }
    }

    fun updatePlacedWidgetBackdrop(appWidgetId: Int, backdrop: BackdropCutout) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updatePlacedWidgetBackdrop(appWidgetId, backdrop)
            BaseVulcanWidgetProvider.pushWidget(app, appWidgetId)
            val placed = boundPlaced()
            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        placedWidgets = placed,
                        inspectingPlaced = placed.firstOrNull { p -> p.appWidgetId == appWidgetId } ?: it.inspectingPlaced,
                    )
                }
            }
        }
    }

    fun saveWallpaperBackdropFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes =
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            val ok = bytes != null && bytes.size <= 16 * 1024 * 1024 && repo.saveWallpaperBackdrop(bytes)
            if (ok) WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update {
                it.copy(
                    hasWallpaperBackdrop = repo.hasWallpaperBackdrop(),
                    statusMessage = if (ok) "Wallpaper backdrop calibrated for transparent widgets" else "Could not load wallpaper image",
                )
            }
        }
    }

    fun clearWallpaperBackdrop() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.clearWallpaperBackdrop()
            WidgetUpdateCoordinator.refreshAllWidgets(app)
            _state.update { it.copy(hasWallpaperBackdrop = false, statusMessage = "Cleared wallpaper backdrop") }
        }
    }

    fun exportBackupPackBytes(): ByteArray = repo.exportBackupPackBytes()

    fun importBackupPackFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes =
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                showMessage("Could not read backup pack")
                return@launch
            }
            when (val res = repo.importBackupPackBytes(bytes)) {
                is CodecResult.Ok -> {
                    val b = res.value
                    reloadAll()
                    showMessage("Restored ${b.presets.size} widgets & ${b.komponents.size} komponents")
                }
                is CodecResult.Error -> showMessage("Restore failed: ${res.reason}")
            }
        }
    }

    fun refreshPickerPreviewsNow() {
        WidgetPreviewPublisher.publishIfDueAsync(app, force = true)
        showMessage("Refreshing Android 15+ widget picker previews")
    }

    fun dismissIncomingTheme() = _state.update { it.copy(incomingTheme = null, incomingWallpaper = null, incomingPieces = emptyList()) }

    /**
     * A v1 or v2 look link. Theme parts go to the parts sheet as before; built-in pieces resolve from the gallery and
     * edited widgets from their `#w=` payload. A piece this app can't resolve is skipped, and the user is told.
     */
    private fun importLook(raw: String): Boolean {
        val look = LookCodec.parseLink(raw) ?: run {
            showMessage("Couldn't read that look link. If it's from a newer Alloy, update the app.")
            return false
        }
        var skipped = 0
        fun preset(id: String, wallpaper: Boolean) =
            GalleryCatalog.find(app, id)?.takeIf { (it.kind == DocumentKind.WALLPAPER) == wallpaper }.also { if (it == null) skipped++ }
        val wallpaper = (look.wallpaper as? LookWallpaper.Preset)?.let { preset(it.id, true) }
        val pieces = look.widgets.mapNotNull { w ->
            when (w) {
                is LookWidget.Preset -> preset(w.id, false)
                is LookWidget.Doc -> (WidgetCodec.decodeAny("#w=" + w.payload) as? CodecResult.Ok)?.value
                    ?.takeIf { it.kind != DocumentKind.WALLPAPER }.also { if (it == null) skipped++ }
                else -> null
            }
        }
        val theme = LookCodec.toTheme(look)
        val offered = dev.vulcanlauncher.alloy.model.ThemeCodec.PARTS.filter {
            when (it) {
                "wallpaper" -> look.wallpaper is LookWallpaper.Still || wallpaper != null
                "widgets" -> !(theme.clockHidden && theme.musicHidden) || pieces.isNotEmpty()
                else -> look.icons != null
            }
        }
        val note = if (skipped == 0) null else "$skipped ${if (skipped == 1) "piece" else "pieces"} of “${look.name}” need a newer Alloy. Update the app to add them."
        if (offered.isEmpty()) {
            showMessage(note ?: "That look is empty")
            return false
        }
        _state.update {
            it.copy(
                incomingTheme = theme,
                incomingThemeParts = dev.vulcanlauncher.alloy.model.ThemeCodec.parseLinkParts(raw),
                incomingOffered = offered,
                incomingWallpaper = wallpaper,
                incomingPieces = pieces,
                incomingFitsTheme = LookCodec.fitsTheme(look),
                statusMessage = note ?: it.statusMessage,
            )
        }
        return true
    }

    /** Opens [doc]'s sheet as if its own link was opened; like a scanned widget, it is one of the user's from now on. */
    fun offer(doc: WidgetDocument) {
        repo.savePreset(doc)
        _state.update {
            it.copy(
                userPresets = repo.listPresets(),
                incomingDoc = doc,
                incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                pendingIncomingAssets = emptyMap(),
            )
        }
    }

    /** Adds [doc] to the user's widgets (Widgets › Yours) without placing it; [quiet] skips the message. */
    fun saveToLibrary(doc: WidgetDocument, quiet: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.savePreset(doc)
            val presets = repo.listPresets()
            _state.update { it.copy(userPresets = presets, statusMessage = if (quiet) it.statusMessage else "\"${doc.name}\" is in your widgets") }
        }
    }

    fun showMessage(msg: String?) = _state.update { it.copy(statusMessage = msg) }
}
