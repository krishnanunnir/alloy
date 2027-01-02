package dev.vulcanlauncher.alloy.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.ApiConnection
import dev.vulcanlauncher.alloy.data.ApiTestResult
import dev.vulcanlauncher.alloy.data.AppPrefs
import dev.vulcanlauncher.alloy.data.BackdropCutout
import dev.vulcanlauncher.alloy.data.BundledPicture
import dev.vulcanlauncher.alloy.data.GalleryCatalog
import dev.vulcanlauncher.alloy.data.GeocodedCity
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.data.PlacedWidgetBinding
import dev.vulcanlauncher.alloy.data.ThemeStore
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
import dev.vulcanlauncher.alloy.data.LookStore
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.ThemeWidgets
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookCodec
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.VWGTPACK_MAX_BYTES
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.WidgetPackage
import dev.vulcanlauncher.alloy.model.childrenOf
import dev.vulcanlauncher.alloy.model.newLayerId
import dev.vulcanlauncher.alloy.model.withGlobalValue
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    /** Connection id that produced [apiTestResult], so copied formulas never use a mismatched draft id. */
    val testedApiId: String? = null,
    val testingApi: Boolean = false,
    val citySearchResults: List<GeocodedCity> = emptyList(),
    val searchingCities: Boolean = false,
    val citySearchRan: Boolean = false,
    /** Monotonic counter bumped whenever an external link or widget intent arrives, so open sheets dismiss cleanly. */
    val incomingEventSeq: Long = 0L,
    /** Bumped after a backup pack is restored, so the theme view model reloads from disk. */
    val backupRestoredSeq: Long = 0L,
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
    /** A look arriving from a link or a scanned code (`/open#theme=...`), with only the pieces this app can show. */
    val incomingLook: AlloyLook? = null,
    /** Which parts of [incomingLook] to preselect (the link's `parts` hint). */
    val incomingLookParts: List<String> = ThemeCodec.PARTS,
    /** The host [incomingLook]'s `#look=` file came from, or null for an inline link. */
    val incomingLookHost: String? = null,
    /** The built-in looks (assets/gallery/looks.json), as (id, look). */
    val looks: List<Pair<String, AlloyLook>> = emptyList(),
    /** Bundled offline picture wallpapers (assets/gallery/pictures.json). */
    val pictures: List<BundledPicture> = emptyList(),
    /** Each built-in piece's `does` tags and look id, by preset id. */
    val meta: Map<String, Pair<List<String>, String?>> = emptyMap(),
    /** Looks saved for later, newest first. */
    val savedLooks: List<AlloyLook> = emptyList(),
    /** The look being set up (or last set up), with each step's state. */
    val setup: LookSetup? = null,
    /** See [ThemeStore.pictureRecord]: the picture wallpaper Alloy last set (system id, look name). */
    val pictureRecord: Pair<Int, String>? = null,
)

/** A look's pieces as documents: its live wallpaper, widgets, theme, and optional offline picture asset path. */
data class ResolvedLook(
    val wallpaper: WidgetDocument?,
    val widgets: List<WidgetDocument?>,
    val theme: AlloyTheme,
    val pictureAsset: String? = null,
)

class AlloyViewModel(application: Application) : AndroidViewModel(application) {
    private val app = AlloyApp.of(application)
    private val repo = app.repository
    private val net = app.networkStore
    private val looks = LookStore(application)

    private val _state = MutableStateFlow(AlloyUiState())
    val state: StateFlow<AlloyUiState> = _state.asStateFlow()

    /** Name of a setup widget whose pin the launcher accepted without placing it, so setup stops and offers manual placement. */
    val setupNotPlaced = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Doc id of the widget whose pin dialog is open, so only that confirmation shows the added state. */
    private var pendingPinDocId: String? = null
    /** True while the pin dialog is one of a look's setup steps, which shows its progress instead of the added state. */
    private var pinForSetup = false

    /** Pending debounced tweak save, so leaving the screen within the debounce window never drops the user's edit. */
    private var pendingTweakJob: Job? = null
    private var pendingTweak: Pair<WidgetDocument, Int>? = null

    /** In-flight incoming-intent and link-import work; a newer intent or scan supersedes the older one. */
    private var incomingIntentJob: Job? = null
    private val incomingIntentGeneration = AtomicLong(0)
    private var importJob: Job? = null
    private val importGeneration = AtomicLong(0)
    private var citySearchJob: Job? = null
    private val citySearchGeneration = AtomicLong(0)
    private var testApiJob: Job? = null
    private val testApiGeneration = AtomicLong(0)
    private val prefsMutex = Mutex()
    private val prefsGeneration = AtomicLong(0)

    /** Launch intent key already handled by this ViewModel (survives rotation, resets on process death). */
    private var handledLaunchKey: String? = null

    fun shouldHandleLaunchIntent(key: String): Boolean {
        if (handledLaunchKey == key) return false
        handledLaunchKey = key
        return true
    }

    fun markLaunchIntentHandled(key: String) {
        handledLaunchKey = key
    }

    /** Bumped by state writers so a concurrent reload never writes/applies stale setup or prefs. */
    private val mutationVersion = AtomicLong(0)
    private val reloadGeneration = AtomicLong(0)

    private fun logError(where: String, e: Throwable) {
        android.util.Log.w("AlloyViewModel", "$where failed", e)
    }

    /** What the shell has open. Kept here because setting a wallpaper makes Android recreate the activity (Material You). */
    internal var open by mutableStateOf<Open?>(null)

    init {
        reloadAll()
        viewModelScope.launch {
            WidgetPinReceiver.pinned.collect { wid ->
                val binding = withContext(Dispatchers.IO) { repo.loadPlacedWidget(wid) } ?: return@collect
                reloadAll()
                if (binding.document.id == pendingPinDocId) {
                    pendingPinDocId = null
                    if (!pinForSetup) _state.update { it.copy(added = binding) }
                    pinForSetup = false
                }
            }
        }
        viewModelScope.launch {
            WidgetPinReceiver.notPlaced.collect { name ->
                val wasSetup = pinForSetup
                pendingPinDocId = null
                pinForSetup = false
                reloadAll()
                if (wasSetup) {
                    setupNotPlaced.tryEmit(name)
                } else {
                    showMessage("Your launcher didn't place $name. Add it from its widget list, under Alloy.")
                }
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
        val generation = reloadGeneration.incrementAndGet()
        val startVersion = mutationVersion.get()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val prefs = repo.loadPrefs()
                val placed = boundPlaced()
                val activeWp = repo.loadActiveWallpaper()
                val presets = repo.listPresets()
                val conns = repo.listApiConnections()
                val ctx = OfflineTelemetry.collect(app, repo, net)
                val gallery = GalleryCatalog.all(app)
                val looksList = GalleryCatalog.looks(app)
                val picturesList = GalleryCatalog.pictures(app)
                val metaMap = GalleryCatalog.meta(app)
                val savedLooks = looks.saved()
                val hasBackdrop = repo.hasWallpaperBackdrop()
                val pictureRecord = ThemeStore(app).pictureRecord()
                val live = runCatching { WallpaperManager.getInstance(app).wallpaperInfo?.packageName == app.packageName }.getOrDefault(false)
                val wallId = runCatching { WallpaperManager.getInstance(app).getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
                val stored = looks.setup()?.let(LookSetup::decode)
                val setup = stored?.let { reconcile(it, placed.map { p -> p.document.id }.toSet(), activeWp?.id?.takeIf { live }) }
                val unchanged = mutationVersion.get() == startVersion
                if (unchanged && setup != stored) looks.writeSetup(setup?.let(LookSetup::encode))
                _state.update {
                    if (reloadGeneration.get() != generation) return@update it
                    val applySetup = mutationVersion.get() == startVersion
                    it.copy(
                        loaded = true,
                        looks = looksList,
                        pictures = picturesList,
                        meta = metaMap,
                        savedLooks = if (applySetup) savedLooks else it.savedLooks,
                        setup = if (applySetup) setup else it.setup,
                        gallery = gallery,
                        wallpaperIsLive = live,
                        systemWallpaperId = wallId,
                        prefs = if (applySetup) prefs else it.prefs,
                        placedWidgets = if (applySetup) placed else it.placedWidgets,
                        activeWallpaper = if (applySetup) activeWp else it.activeWallpaper,
                        userPresets = if (applySetup) presets else it.userPresets,
                        apiConnections = if (applySetup) conns else it.apiConnections,
                        telemetry = ctx,
                        hasWallpaperBackdrop = if (applySetup) hasBackdrop else it.hasWallpaperBackdrop,
                        pictureRecord = if (applySetup) pictureRecord else it.pictureRecord,
                    )
                }
            }.onFailure { logError("reloadAll", it) }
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
        // A rapid second tap (A -> B) supersedes the first: cancel its job and stamp a monotonic
        // token so an already-dispatched Main update can still recognize it is stale.
        val generation = incomingIntentGeneration.incrementAndGet()
        incomingIntentJob?.cancel()
        incomingIntentJob = null
        importJob?.cancel()
        importJob = null
        importGeneration.incrementAndGet()

        val wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val isLauncherConfigure = intent.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
            // Disk reads and Binder calls (getAppWidgetOptions) go off the Main thread.
            incomingIntentJob =
                viewModelScope.launch(Dispatchers.IO) {
                    val existing = repo.loadPlacedWidget(wid)
                    val awm = AppWidgetManager.getInstance(app)
                    val opts = runCatching { awm.getAppWidgetOptions(wid) }.getOrNull()
                    val resolved =
                        BaseVulcanWidgetProvider.resolveOptionsCurrentSize(
                            app,
                            opts,
                            existing?.widthDp ?: 320f,
                            existing?.heightDp ?: 156f,
                        )
                    val w = resolved?.widthDp
                    val h = resolved?.heightDp
                    withContext(Dispatchers.Main) {
                        if (incomingIntentGeneration.get() != generation) return@withContext
                        if (existing != null) {
                            val sized = existing.copy(widthDp = w ?: existing.widthDp, heightDp = h ?: existing.heightDp)
                            _state.update {
                                it.copy(
                                    // Never corrupt configureWidgetId when user simply taps an existing placed widget!
                                    configureWidgetId = if (isLauncherConfigure) wid else AppWidgetManager.INVALID_APPWIDGET_ID,
                                    inspectingPlaced = sized,
                                    incomingEventSeq = it.incomingEventSeq + 1L,
                                )
                            }
                        } else if (isLauncherConfigure) {
                            _state.update {
                                it.copy(
                                    configureWidgetId = wid,
                                    inspectingPlaced = null,
                                    incomingEventSeq = it.incomingEventSeq + 1L,
                                )
                            }
                        }
                    }
                }
            return
        }

        val dataUri = intent.data ?: return
        val scheme = dataUri.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme in setOf("alloy", "vidgets", "https", "http")) {
            _state.update { it.copy(incomingEventSeq = it.incomingEventSeq + 1L) }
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

    /**
     * Saves [doc] as the active live wallpaper, hot-reloads [VulcanWallpaperService], then invokes [onReady] on Main
     * with the system picker intent. Disk writes run on Dispatchers.IO so the Main thread never blocks.
     */
    fun prepareLiveWallpaper(doc: WidgetDocument, onFail: ((String) -> Unit)? = null, onReady: (Intent) -> Unit) {
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            // Disk writes and Binder calls can throw (IOException, SecurityException); an uncaught
            // failure here would crash the app, so capture the result and report on Main instead.
            val prepared =
                runCatching {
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
                    val presets = repo.listPresets()
                    val intent =
                        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                            putExtra(
                                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                ComponentName(app, VulcanWallpaperService::class.java),
                            )
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    Triple(wpDoc, presets, intent)
                }
            if (prepared.isSuccess) mutationVersion.incrementAndGet()
            withContext(Dispatchers.Main) {
                val ok = prepared.getOrNull()
                if (ok == null) {
                    val err = "Couldn't save the live wallpaper — please try again."
                    if (onFail != null) onFail(err) else showMessage(err)
                    return@withContext
                }
                val (wpDoc, presets, intent) = ok
                _state.update {
                    it.copy(
                        activeWallpaper = wpDoc,
                        userPresets = presets,
                        incomingDoc = null,
                        incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                        pendingIncomingAssets = emptyMap(),
                        statusMessage = "Live Wallpaper ready — tap Set Wallpaper",
                    )
                }
                onReady(intent)
            }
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
        onPinResult: ((PinRequestResult, String) -> Unit)? = null,
        onError: ((String) -> Unit)? = null,
    ) {
        val personalDoc = if (doc.id.startsWith("preset_")) doc.copy(id = newLayerId("vw")) else doc
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                commitStagedAssetsIfAny()
                if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    repo.savePreset(personalDoc)
                    val existing = repo.loadPlacedWidget(targetWidgetId)
                    val w = existing?.widthDp ?: personalDoc.designWidthDp
                    val h = existing?.heightDp ?: personalDoc.designHeightDp
                    repo.savePlacedWidget(targetWidgetId, personalDoc, w, h)
                    BaseVulcanWidgetProvider.pushWidget(app, targetWidgetId)
                    WidgetUpdateCoordinator.syncWorkSchedule(app)
                    if (FormulaAnalyzer.analyze(personalDoc).needsNetwork) {
                        NetworkSyncWorker.enqueueOneShot(app)
                    }
                    val placed = boundPlaced()
                    val presets = repo.listPresets()
                    val wasConfigure = _state.value.configureWidgetId == targetWidgetId
                    mutationVersion.incrementAndGet()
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
                    return@runCatching
                }

                // The preset is saved when the pin is confirmed (WidgetPinReceiver), so a cancelled starter add leaves no trace.
                if (onPinResult == null) pinForSetup = false
                pendingPinDocId = personalDoc.id
                val pinResult = WidgetPinReceiver.requestPin(app, personalDoc)
                if (pinResult != PinRequestResult.REQUESTED) repo.savePreset(personalDoc)
                val presets = repo.listPresets()
                mutationVersion.incrementAndGet()
                withContext(Dispatchers.Main) {
                    val msg =
                        when (pinResult) {
                            PinRequestResult.REQUESTED -> null
                            PinRequestResult.UNSUPPORTED_LAUNCHER ->
                                "Saved \"${personalDoc.name}\" — long-press Home → Widgets → Alloy to place"
                            PinRequestResult.FAILED -> "Saved \"${personalDoc.name}\" — place from Home widget picker"
                        }
                    val handled = onPinResult != null
                    _state.update {
                        it.copy(
                            userPresets = presets,
                            incomingDoc = null,
                            incomingTargetWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID,
                            pendingIncomingAssets = emptyMap(),
                            statusMessage = if (handled) it.statusMessage else msg,
                        )
                    }
                    if (msg != null) {
                        onPinResult?.invoke(pinResult, msg)
                    }
                }
            }.onFailure {
                val msg = "Couldn't save widget — check available storage and try again."
                withContext(Dispatchers.Main) {
                    if (onError != null) {
                        pinForSetup = false
                        pendingPinDocId = null
                        onError(msg)
                    } else {
                        showMessage(msg)
                    }
                }
            }
        }
    }

    fun updatePlacedWidget(appWidgetId: Int, doc: WidgetDocument) {
        enableOnHome(doc, targetWidgetId = appWidgetId)
    }

    fun updatePlacedWidgetScale(appWidgetId: Int, scalePct: Int, fillWidth: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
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
            }.onFailure { logError("updatePlacedWidgetScale", it) }
        }
    }

    fun deletePreset(id: String) {
        cancelPendingTweaksFor(id)
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repo.deletePreset(id)
                mutationVersion.incrementAndGet()
                reloadAll()
                showMessage("Deleted from Alloy")
            }.onFailure { logError("deletePreset", it) }
        }
    }

    /** Keeps customize-sheet changes: saves the widget and, when it is on Home, redraws that instance at once. */
    fun saveTweaks(doc: WidgetDocument, placedWidgetId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            saveTweaksNow(doc, placedWidgetId)
        }
    }

    private suspend fun saveTweaksNow(doc: WidgetDocument, placedWidgetId: Int) {
        mutationVersion.incrementAndGet()
        runCatching {
            repo.savePreset(doc)
            var sceneUpdated = false
            for (g in doc.globals) {
                if (g.scope.equals("scene", ignoreCase = true)) {
                    dev.vulcanlauncher.alloy.host.SceneBus.setVar(g.name, g.value, app)
                    sceneUpdated = true
                }
            }
            if (doc.kind == DocumentKind.WALLPAPER && repo.loadActiveWallpaper()?.id == doc.id) {
                repo.saveActiveWallpaper(doc)
                VulcanWallpaperService.notifyWallpaperUpdated(app)
                _state.update { it.copy(activeWallpaper = doc) }
            }
            // Every Home copy of this widget shows the change (My widgets lists it once).
            val placedMatches = repo.listPlacedWidgets().filter { it.appWidgetId == placedWidgetId || it.document.id == doc.id }
            for (p in placedMatches) {
                repo.savePlacedWidget(p.appWidgetId, doc, p.widthDp, p.heightDp)
                BaseVulcanWidgetProvider.pushWidget(app, p.appWidgetId)
            }
            if (placedMatches.isNotEmpty()) {
                WidgetUpdateCoordinator.syncWorkSchedule(app)
            }
            val all = boundPlaced()
            val presets = repo.listPresets()
            val ctx = if (sceneUpdated) OfflineTelemetry.collect(app, repo, net) else null
            mutationVersion.incrementAndGet()
            _state.update { it.copy(placedWidgets = all, userPresets = presets, telemetry = ctx ?: it.telemetry) }
        }
    }

    /**
     * Debounced tweak save that survives navigation: the pending save lives in the ViewModel, not in a composable's
     * LaunchedEffect, so leaving MyWidgetScreen within the debounce window never cancels and drops the user's tweak.
     */
    fun saveTweaksDebounced(doc: WidgetDocument, placedWidgetId: Int) {
        pendingTweak = doc to placedWidgetId
        pendingTweakJob?.cancel()
        pendingTweakJob = viewModelScope.launch {
            delay(350)
            flushPendingTweaks()
        }
    }

    /** Drops a pending debounced tweak (the user reverted to the saved value before it fired). */
    fun cancelPendingTweaks() {
        pendingTweak = null
        pendingTweakJob?.cancel()
        pendingTweakJob = null
    }

    /** Cancels a pending debounced save only when it belongs to [id], so deleting never resurrects it. */
    private fun cancelPendingTweaksFor(id: String) {
        if (pendingTweak?.first?.id == id) {
            pendingTweak = null
            pendingTweakJob?.cancel()
            pendingTweakJob = null
        }
    }

    /** Saves any pending debounced tweak immediately. Call when leaving the tweak screen or when the ViewModel clears. */
    fun flushPendingTweaks() {
        val pending = pendingTweak ?: return
        pendingTweak = null
        pendingTweakJob?.cancel()
        pendingTweakJob = null
        viewModelScope.launch(Dispatchers.IO) { saveTweaksNow(pending.first, pending.second) }
    }

    override fun onCleared() {
        // Lifecycle 2.9 cancels viewModelScope before onCleared() runs, so the final debounced-tweak
        // flush must launch on a fresh scope — on viewModelScope it would be dropped silently and
        // closing the activity within the 350ms debounce window would lose the user's tweak.
        val pending = pendingTweak
        if (pending != null) {
            pendingTweak = null
            pendingTweakJob?.cancel()
            pendingTweakJob = null
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { saveTweaksNow(pending.first, pending.second) }
            }
        }
        super.onCleared()
    }

    /**
     * Redraws the set's theme clock and player, saved or on Home, in [t]'s palette.
     * shortcut: finds them by the name ThemeWidgets gives them ("<set> · Clock"); tag them in the document if names prove unreliable.
     */
    fun recolorThemeWidgets(t: AlloyTheme) {
        for (doc in _state.value.userPresets) {
            val fresh = when (doc.name) {
                "${t.name} · Clock" -> ThemeWidgets.clock(t)
                "${t.name} · Music" -> ThemeWidgets.music(t)
                else -> continue
            }
            saveTweaks(fresh.copy(id = doc.id), AppWidgetManager.INVALID_APPWIDGET_ID)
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

    /**
     * The only two ways in (pasted/opened link, scanned QR) both land here. Disk I/O runs on Dispatchers.IO;
     * [onResult] is invoked on Main with true when a widget was staged.
     *
     * A newer call supersedes any in-flight one: the older job is cancelled and a monotonic generation
     * token keeps a rapid scan A -> B from letting A apply state over B.
     */
    fun importFromLink(raw: String, explicitTargetWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID, onResult: (Boolean) -> Unit = {}) {
        incomingIntentJob?.cancel()
        incomingIntentJob = null
        incomingIntentGeneration.incrementAndGet()
        val generation = importGeneration.incrementAndGet()
        importJob?.cancel()
        importJob =
            viewModelScope.launch(Dispatchers.IO) {
                // Every link kind (widget, #theme=, #look=) runs its disk I/O here on IO, then applies
                // state and invokes [onResult] on Main — and only while this call is still the newest.
                if (raw.contains("#theme=") || raw.contains("&theme=")) {
                    importLook(raw, generation, onResult)
                    return@launch
                }
                if (raw.contains("#look=")) {
                    importLookFile(raw, generation, onResult)
                    return@launch
                }
                val presetId = WidgetCodec.presetIdFromLink(raw)
                val presetDoc = if (presetId != null) GalleryCatalog.find(app, presetId) else null
                if (presetId != null && presetDoc == null) {
                    applyImportOnMain(generation) {
                        showMessage("This widget is newer than this version of Alloy. Update the app to add it.")
                        onResult(false)
                    }
                    return@launch
                }
                val res = if (presetDoc != null) CodecResult.Ok(presetDoc) else WidgetCodec.decodeLink(raw)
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
                        mutationVersion.incrementAndGet()
                        repo.savePreset(doc)
                        val presets = repo.listPresets()
                        mutationVersion.incrementAndGet()
                        applyImportOnMain(generation) {
                            _state.update {
                                it.copy(
                                    userPresets = presets,
                                    placedWidgets = freshPlaced,
                                    incomingDoc = doc,
                                    incomingTargetWidgetId = matchedWid,
                                    pendingIncomingAssets = emptyMap(),
                                    incomingEventSeq = it.incomingEventSeq + 1L,
                                )
                            }
                            onResult(true)
                        }
                    }
                    is CodecResult.Error -> {
                        applyImportOnMain(generation) {
                            showMessage(if (res.reason == "not_a_link") "That isn't an Alloy widget link" else "Couldn't read that widget (${res.reason})")
                            onResult(false)
                        }
                    }
                }
            }
    }

    /** Runs [block] on Main, only while [generation] is still the newest import (rapid scans A -> B). */
    private suspend fun applyImportOnMain(generation: Long, block: () -> Unit) {
        withContext(Dispatchers.Main) {
            if (importGeneration.get() == generation) block()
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
            else -> showMessage("Action: ${action.type.wire}")
        }
        for (chained in action.chain) testTouchAction(current, chained, onUpdatedDoc)
    }

    fun updatePrefs(newPrefs: AppPrefs) {
        mutationVersion.incrementAndGet()
        val generation = prefsGeneration.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            prefsMutex.withLock {
                runCatching {
                    val prevPrefs = repo.loadPrefs()
                    val cityChanged =
                        prevPrefs.weatherCity != newPrefs.weatherCity ||
                            prevPrefs.weatherLat.toRawBits() != newPrefs.weatherLat.toRawBits() ||
                            prevPrefs.weatherLon.toRawBits() != newPrefs.weatherLon.toRawBits()
                    if (cityChanged) {
                        net.clearWeatherCache()
                    }
                    repo.savePrefs(newPrefs)
                    mutationVersion.incrementAndGet()
                    if (prefsGeneration.get() != generation) return@runCatching
                    // Apply the saved prefs before the slow weather/air-quality fetches so the UI never lags or reverts.
                    _state.update {
                        it.copy(
                            prefs = newPrefs,
                            citySearchResults = if (cityChanged) emptyList() else it.citySearchResults,
                            citySearchRan = if (cityChanged) false else it.citySearchRan,
                        )
                    }
                    WidgetUpdateCoordinator.syncWorkSchedule(app)
                    val activeDocs = repo.listPlacedWidgets().map { it.document } + listOfNotNull(repo.loadActiveWallpaper())
                    val activeDeps = activeDocs.map { FormulaAnalyzer.analyze(it) }
                    val viewingDoc =
                        when (val cur = open) {
                            is Open.Gallery -> cur.doc
                            is Open.Mine -> _state.value.userPresets.firstOrNull { it.id == cur.docId }
                            else -> null
                        } ?: _state.value.incomingDoc ?: _state.value.inspectingPlaced?.document ?: _state.value.added?.document
                    val viewingDeps = viewingDoc?.let { FormulaAnalyzer.analyze(it) }
                    val plan =
                        dev.vulcanlauncher.alloy.data.computePrefsChangeFetchPlan(
                            previous = prevPrefs,
                            next = newPrefs,
                            activeNeedsWeather = activeDeps.any { it.needsWeather },
                            activeNeedsAqi = activeDeps.any { it.needsAqi },
                            viewingNeedsWeather = viewingDeps?.needsWeather == true,
                            viewingNeedsAqi = viewingDeps?.needsAqi == true,
                        )
                    if (plan.fetchWeather) net.fetchWeatherNow(newPrefs)
                    if (plan.fetchAirQuality) net.fetchAirQualityNow(newPrefs)
                    val ctx = OfflineTelemetry.collect(app, repo, net)
                    WidgetUpdateCoordinator.refreshAllWidgets(app)
                    _state.update {
                        if (prefsGeneration.get() != generation) return@update it
                        it.copy(prefs = newPrefs, telemetry = ctx)
                    }
                }.onFailure { logError("updatePrefs", it) }
            }
        }
    }

    fun refreshNetworkDataNow() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val prefs = repo.loadPrefs()
                if (prefs.offlineOnly) {
                    showMessage("Offline-only mode is on")
                    return@launch
                }
                val conns = repo.listApiConnections().associateBy { it.id.lowercase(Locale.US) }
                val allDocs =
                    repo.listPlacedWidgets().map { it.document } +
                        listOfNotNull(repo.loadActiveWallpaper(), _state.value.incomingDoc, _state.value.inspectingPlaced?.document)
                var needsWeather = false
                var needsAqi = false
                for (doc in allDocs) {
                    val deps = FormulaAnalyzer.analyze(doc)
                    if (deps.needsWeather) needsWeather = true
                    if (deps.needsAqi) needsAqi = true
                    for (u in deps.rssUrls) net.fetchRssFeed(u, offlineOnly = prefs.offlineOnly)
                    for (u in deps.jsonUrls) net.fetchJsonFeed(u, offlineOnly = prefs.offlineOnly)
                    for (u in deps.imageUrls) net.fetchRemoteImage(u, offlineOnly = prefs.offlineOnly)
                    for (n in deps.apiNames) {
                        val c = conns[n] ?: continue
                        // Never auto-fire mutating POST/PUT/PATCH/DELETE webhooks on refresh!
                        if (c.method.equals("GET", ignoreCase = true)) {
                            net.fetchApiConnection(c, offlineOnly = prefs.offlineOnly)
                        }
                    }
                }
                if (needsWeather && prefs.hasWeatherCity) net.fetchWeatherNow(prefs)
                if (needsAqi && prefs.hasWeatherCity) net.fetchAirQualityNow(prefs)
                val ctx = OfflineTelemetry.collect(app, repo, net)
                WidgetUpdateCoordinator.refreshAllWidgets(app)
                _state.update { it.copy(telemetry = ctx, statusMessage = "Live widget data refreshed") }
            }.onFailure { logError("refreshNetworkDataNow", it) }
        }
    }

    fun saveApiConnection(conn: ApiConnection, previousId: String? = null, onDone: ((Boolean) -> Unit)? = null) {
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val saved = repo.saveApiConnection(conn)
                if (!saved) {
                    showMessage("Could not unlock API vault — existing connections were preserved")
                    onDone?.invoke(false)
                    return@launch
                }
                val cleanId = conn.id.trim().lowercase(Locale.US)
                val oldId = previousId?.trim()?.lowercase(Locale.US)
                if (!oldId.isNullOrEmpty() && oldId != cleanId) {
                    repo.deleteApiConnection(oldId)
                    net.removeCachedApi(oldId)
                }
                mutationVersion.incrementAndGet()
                val list = repo.listApiConnections()
                val prefs = repo.loadPrefs()
                // Only fetch automatically when an active placed widget or wallpaper actually references this connection.
                val activeDocs = repo.listPlacedWidgets().map { it.document } + listOfNotNull(repo.loadActiveWallpaper())
                val isUsedByActive = activeDocs.any { cleanId in FormulaAnalyzer.analyze(it).apiNames }
                if (!prefs.offlineOnly && isUsedByActive && conn.method.equals("GET", ignoreCase = true)) {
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
                onDone?.invoke(true)
            }.onFailure {
                logError("saveApiConnection", it)
                onDone?.invoke(false)
            }
        }
    }

    fun deleteApiConnection(id: String) {
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val deleted = repo.deleteApiConnection(id)
                if (!deleted) {
                    showMessage("Could not unlock API vault — existing connections were preserved")
                    return@launch
                }
                net.removeCachedApi(id)
                mutationVersion.incrementAndGet()
                val list = repo.listApiConnections()
                val ctx = OfflineTelemetry.collect(app, repo, net)
                WidgetUpdateCoordinator.refreshAllWidgets(app)
                _state.update { it.copy(apiConnections = list, telemetry = ctx, apiTestResult = null, statusMessage = "Removed API \"$id\"") }
            }.onFailure { logError("deleteApiConnection", it) }
        }
    }

    fun testApiConnection(conn: ApiConnection) {
        testApiJob?.cancel()
        val generation = testApiGeneration.incrementAndGet()
        val testedId = conn.id.trim().lowercase(Locale.US)
        testApiJob =
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    _state.update { it.copy(testingApi = true, apiTestResult = null, testedApiId = testedId) }
                    val res = net.fetchApiConnection(conn, repo.loadPrefs().offlineOnly)
                    if (testApiGeneration.get() != generation) return@launch
                    val ctx = OfflineTelemetry.collect(app, repo, net)
                    WidgetUpdateCoordinator.refreshAllWidgets(app)
                    if (testApiGeneration.get() != generation) return@launch
                    _state.update { it.copy(testingApi = false, apiTestResult = res, telemetry = ctx) }
                }.onFailure {
                    logError("testApiConnection", it)
                    if (testApiGeneration.get() == generation) {
                        _state.update { st -> st.copy(testingApi = false, apiTestResult = null) }
                    }
                }
            }
    }

    fun clearApiTestResult() {
        testApiJob?.cancel()
        testApiJob = null
        testApiGeneration.incrementAndGet()
        _state.update { it.copy(apiTestResult = null, testingApi = false, testedApiId = null) }
    }

    fun searchCities(query: String) {
        citySearchJob?.cancel()
        val generation = citySearchGeneration.incrementAndGet()
        citySearchJob =
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val prefs = repo.loadPrefs()
                    if (prefs.offlineOnly) return@launch
                    if (citySearchGeneration.get() != generation) return@launch
                    _state.update { it.copy(searchingCities = true, citySearchRan = false) }
                    val results = net.searchCities(query, offlineOnly = prefs.offlineOnly)
                    if (citySearchGeneration.get() != generation) return@launch
                    _state.update { it.copy(citySearchResults = results, searchingCities = false, citySearchRan = true) }
                }.onFailure { logError("searchCities", it) }
            }
    }

    fun clearCitySearch() {
        citySearchJob?.cancel()
        citySearchGeneration.incrementAndGet()
        _state.update { it.copy(citySearchResults = emptyList(), searchingCities = false, citySearchRan = false) }
    }

    fun updatePlacedWidgetBackdrop(appWidgetId: Int, backdrop: BackdropCutout) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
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
            }.onFailure { logError("updatePlacedWidgetBackdrop", it) }
        }
    }

    private fun readBoundedBytes(uri: Uri, maxBytes: Int): ByteArray? =
        runCatching {
            app.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > maxBytes) return@use null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        }.getOrNull()

    fun saveWallpaperBackdropFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = readBoundedBytes(uri, maxBytes = 16 * 1024 * 1024)
                val ok = bytes != null && repo.saveWallpaperBackdrop(bytes)
                if (ok) WidgetUpdateCoordinator.refreshAllWidgets(app)
                val has = repo.hasWallpaperBackdrop()
                _state.update {
                    it.copy(
                        hasWallpaperBackdrop = has,
                        statusMessage = if (ok) "Wallpaper backdrop calibrated for transparent widgets" else "Could not load wallpaper image",
                    )
                }
            }.onFailure { logError("saveWallpaperBackdropFromUri", it) }
        }
    }

    fun clearWallpaperBackdrop() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repo.clearWallpaperBackdrop()
                WidgetUpdateCoordinator.refreshAllWidgets(app)
                _state.update { it.copy(hasWallpaperBackdrop = false, statusMessage = "Cleared wallpaper backdrop") }
            }.onFailure { logError("clearWallpaperBackdrop", it) }
        }
    }

    fun exportBackupPackBytes(): ByteArray = repo.exportBackupPackBytes()

    /**
     * Exports the backup pack to [uri] off the Main thread, then reports success/failure via [onResult] on Main.
     * Keeps the Main thread free during the potentially slow zip + stream write.
     */
    fun exportBackupPackToUri(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val bytes = repo.exportBackupPackBytes()
                // "wt" truncates an existing larger file, so overwriting with a smaller backup never
                // leaves trailing corrupt ZIP bytes; fall back to the plain stream if unsupported.
                val stream =
                    runCatching { app.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: app.contentResolver.openOutputStream(uri)
                stream?.use { it.write(bytes) } != null
            }.getOrDefault(false)
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun importBackupPackFromUri(uri: Uri, onRestored: (() -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = readBoundedBytes(uri, maxBytes = VWGTPACK_MAX_BYTES)
                if (bytes == null || bytes.isEmpty()) {
                    showMessage("Could not read backup pack")
                    return@launch
                }
                val prevPrefs = repo.loadPrefs()
                when (val res = repo.importBackupPackBytes(bytes)) {
                    is CodecResult.Ok -> {
                        val b = res.value
                        val nextPrefs = repo.loadPrefs()
                        if (prevPrefs.weatherCity != nextPrefs.weatherCity ||
                            prevPrefs.weatherLat.toRawBits() != nextPrefs.weatherLat.toRawBits() ||
                            prevPrefs.weatherLon.toRawBits() != nextPrefs.weatherLon.toRawBits()
                        ) {
                            net.clearWeatherCache()
                        }
                        if (b.activeWallpaper != null) {
                            VulcanWallpaperService.notifyWallpaperUpdated(app)
                        }
                        WidgetUpdateCoordinator.syncWorkSchedule(app)
                        WidgetUpdateCoordinator.refreshAllWidgets(app)
                        reloadAll()
                        val extras = buildList {
                            if (b.komponents.isNotEmpty()) add("${b.komponents.size} komponents")
                            if (!b.prefsJson.isNullOrBlank()) add("settings")
                            if (!b.stateJson.isNullOrBlank()) add("habits")
                            if (!b.themesJson.isNullOrBlank()) add("themes")
                            if (!b.looksJson.isNullOrBlank()) add("looks")
                        }
                        val suffix = if (extras.isEmpty()) "" else " & ${extras.joinToString(", ")}"
                        showMessage("Restored ${b.presets.size} widgets$suffix")
                        _state.update { it.copy(backupRestoredSeq = it.backupRestoredSeq + 1L) }
                        withContext(Dispatchers.Main) { onRestored?.invoke() }
                    }
                    is CodecResult.Error -> showMessage("Restore failed: ${res.reason}")
                }
            }.onFailure { logError("importBackupPackFromUri", it) }
        }
    }

    fun refreshPickerPreviewsNow() {
        WidgetPreviewPublisher.publishIfDueAsync(app, force = true)
        showMessage("Refreshing Android 15+ widget picker previews")
    }

    fun dismissIncomingLook() = _state.update { it.copy(incomingLook = null, incomingLookHost = null) }

    /**
     * A v1 or v2 look link opens in the look sheet. Built-in pieces resolve from the gallery and edited widgets from
     * their `#w=` payload; a piece this app can't show is left out, and the user is told.
     * Runs on Dispatchers.IO; state and [onResult] are applied on Main while [generation] is current.
     */
    private suspend fun importLook(raw: String, generation: Long, onResult: (Boolean) -> Unit) {
        val link = runCatching { LookCodec.parseLink(raw) }.getOrNull()
        if (link == null) {
            applyImportOnMain(generation) {
                showMessage("Couldn't read that look link. If it's from a newer Alloy, update the app.")
                onResult(false)
            }
            return
        }
        val (incoming, failure) =
            runCatching { resolveIncomingLook(link, ThemeCodec.parseLinkParts(raw)) }
                .getOrDefault(null to "Couldn't read that look link. If it's from a newer Alloy, update the app.")
        applyImportOnMain(generation) { onResult(stageIncomingLook(incoming, failure)) }
    }

    /**
     * A `#look=<url>` link: the look lives in a small JSON file, fetched now because the person opened or scanned it.
     * Runs on Dispatchers.IO; [onResult] fires on Main once the download starts, and the look sheet opens when it
     * arrives — unless a newer import has superseded this one by then.
     */
    private suspend fun importLookFile(raw: String, generation: Long, onResult: (Boolean) -> Unit) {
        val url = LookCodec.lookFileUrl(raw)
        if (url == null) {
            applyImportOnMain(generation) {
                showMessage("Couldn't read that look link")
                onResult(false)
            }
            return
        }
        val offline = repo.loadPrefs().offlineOnly
        if (offline) {
            applyImportOnMain(generation) {
                showMessage(OFFLINE_LOOK)
                onResult(false)
            }
            return
        }
        val parts = ThemeCodec.parseLinkParts(raw)
        applyImportOnMain(generation) {
            showMessage("Getting the look…")
            onResult(true)
        }
        val look = runCatching { net.fetchLookFile(url, offlineOnly = offline)?.let(LookCodec::decodeFile) }.getOrNull()
        val failed = "Couldn't get that look. Check your connection, or update Alloy if it's from a newer version."
        val (incoming, failure) =
            if (look == null) null to failed
            else
                runCatching { resolveIncomingLook(look, parts, runCatching { java.net.URI(url).host }.getOrNull()) }
                    .getOrDefault(null to failed)
        applyImportOnMain(generation) {
            if (look == null) showMessage(failed) else stageIncomingLook(incoming, failure)
        }
    }

    /** A look resolved against disk, ready to stage on Main. */
    private data class IncomingLook(val look: AlloyLook, val parts: List<String>, val host: String?, val note: String?)

    /**
     * Resolves [link]'s pieces against disk (call on Dispatchers.IO). Returns the look to stage, or null
     * with the message to show when nothing this app can show remains.
     */
    private fun resolveIncomingLook(link: AlloyLook, parts: List<String>, host: String? = null): Pair<IncomingLook?, String?> {
        val r = resolve(link)
        val wallpaperOk = (link.wallpaper !is LookWallpaper.Preset && link.wallpaper !is LookWallpaper.Doc) || r.wallpaper != null
        val look = link.copy(wallpaper = link.wallpaper.takeIf { wallpaperOk }, widgets = link.widgets.filterIndexed { i, _ -> r.widgets[i] != null })
        val skipped = (if (wallpaperOk) 0 else 1) + link.widgets.size - look.widgets.size
        val note = if (skipped == 0) null else "$skipped ${if (skipped == 1) "piece" else "pieces"} of “${link.name}” need a newer Alloy. Update the app to add them."
        if (pieceCount(look) == 0) return null to (note ?: "That look is empty")
        return IncomingLook(look, parts, host, note) to null
    }

    /** Stages a resolved incoming look (Main); shows [failure] and returns false when there is nothing to stage. */
    private fun stageIncomingLook(incoming: IncomingLook?, failure: String?): Boolean {
        if (incoming == null) {
            showMessage(failure)
            return false
        }
        _state.update {
            it.copy(
                incomingLook = incoming.look,
                incomingLookParts = incoming.parts,
                incomingLookHost = incoming.host,
                statusMessage = incoming.note,
                incomingEventSeq = it.incomingEventSeq + 1L,
            )
        }
        return true
    }

    /** [look]'s pieces as documents. The theme clock and player are drawn from the look's palette and settings. */
    fun resolve(look: AlloyLook): ResolvedLook {
        val theme = LookCodec.toTheme(look)
        fun preset(id: String, wallpaper: Boolean) = GalleryCatalog.find(app, id)?.takeIf { (it.kind == DocumentKind.WALLPAPER) == wallpaper }
        val pictureAsset = (look.wallpaper as? LookWallpaper.Picture)?.let { GalleryCatalog.findBundledPicture(app, it)?.assetPath }
        return ResolvedLook(
            when (val w = look.wallpaper) {
                is LookWallpaper.Preset -> preset(w.id, true)
                // An edited live wallpaper becomes a wallpaper doc, as applyAsLiveWallpaper does.
                is LookWallpaper.Doc -> (WidgetCodec.decodeAny("#w=" + w.payload) as? CodecResult.Ok)?.value?.copy(kind = DocumentKind.WALLPAPER)
                else -> null
            },
            look.widgets.map { w ->
                when (w) {
                    is LookWidget.Preset -> preset(w.id, false)
                    is LookWidget.Doc -> (WidgetCodec.decodeAny("#w=" + w.payload) as? CodecResult.Ok)?.value?.takeIf { it.kind != DocumentKind.WALLPAPER }
                    is LookWidget.Clock -> ThemeWidgets.clock(theme)
                    is LookWidget.Player -> ThemeWidgets.music(theme)
                }
            },
            theme,
            pictureAsset,
        )
    }

    /**
     * Sets [look]'s picture wallpaper on Home (not the lock screen): uses the bundled offline asset when shipped in the
     * APK (works even with Offline-only on), otherwise downloads it now, verifies its hash, and keeps a backdrop copy.
     */
    fun setPictureWallpaper(look: AlloyLook, onSet: () -> Unit, onFail: (String) -> Unit) {
        val pic = look.wallpaper as? LookWallpaper.Picture ?: return onFail("This look has no picture wallpaper")
        viewModelScope.launch {
            runCatching {
                val msg = withContext(Dispatchers.IO) {
                    val bundled = GalleryCatalog.findBundledPicture(app, pic)
                    val loaded =
                        if (bundled != null) {
                            val bytes = GalleryCatalog.readAssetBytes(app, bundled.assetPath)
                                ?: return@withContext "Couldn't read the bundled wallpaper."
                            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                ?: return@withContext "Couldn't decode the bundled wallpaper."
                            bytes to bmp
                        } else {
                            val offline = repo.loadPrefs().offlineOnly
                            if (offline) return@withContext OFFLINE_LOOK
                            net.fetchPicture(pic.url, pic.sha256, offlineOnly = offline)
                                ?: return@withContext "Couldn't get the wallpaper. Check your connection and try again."
                        }
                    val (bytes, bmp) = loaded
                    try {
                        runCatching {
                            val wm = WallpaperManager.getInstance(app)
                            if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) return@runCatching "This phone doesn't let apps change the wallpaper"
                            wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM)
                            wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM).takeIf { it >= 0 }?.let { id ->
                                ThemeStore(app).recordPicture(id, look.name)
                                savePhotoThumbnail(app, id, bmp)
                            }
                            if (repo.saveWallpaperBackdrop(bytes)) WidgetUpdateCoordinator.refreshAllWidgets(app)
                            WALLPAPER_SET
                        }.getOrElse { "Couldn't set the wallpaper" }
                    } finally {
                        bmp.recycle()
                    }
                }
                if (msg == WALLPAPER_SET) {
                    onSet()
                    showMessage(msg)
                } else {
                    onFail(msg)
                }
                reloadAll()
            }.onFailure {
                logError("setPictureWallpaper", it)
                onFail("Couldn't set the wallpaper")
            }
        }
    }

    /** Sets one of the bundled offline artwork wallpapers directly on Home (never the lock screen). */
    fun setBundledPictureWallpaper(pic: BundledPicture, onSet: () -> Unit, onFail: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val msg = withContext(Dispatchers.IO) {
                    val bytes = GalleryCatalog.readAssetBytes(app, pic.assetPath)
                        ?: return@withContext "Couldn't read the wallpaper."
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return@withContext "Couldn't decode the wallpaper."
                    try {
                        runCatching {
                            val wm = WallpaperManager.getInstance(app)
                            if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) return@runCatching "This phone doesn't let apps change the wallpaper"
                            wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM)
                            wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM).takeIf { it >= 0 }?.let { id ->
                                ThemeStore(app).recordPicture(id, pic.name)
                                savePhotoThumbnail(app, id, bmp)
                            }
                            if (repo.saveWallpaperBackdrop(bytes)) WidgetUpdateCoordinator.refreshAllWidgets(app)
                            WALLPAPER_SET
                        }.getOrElse { "Couldn't set the wallpaper" }
                    } finally {
                        bmp.recycle()
                    }
                }
                if (msg == WALLPAPER_SET) {
                    onSet()
                    showMessage(msg)
                } else {
                    onFail(msg)
                }
                reloadAll()
            }.onFailure {
                logError("setBundledPictureWallpaper", it)
                onFail("Couldn't set the wallpaper")
            }
        }
    }

    /**
     * Sets a locally picked photo as the Home screen wallpaper (never the lock screen), records it with
     * [ThemeStore.recordPicture] so Your screen shows it, and keeps a small private thumbnail keyed by the
     * system wallpaper id for [rememberPhotoPreview].
     */
    fun setLocalPhotoWallpaper(bitmap: Bitmap, backdropBytes: ByteArray, onSet: () -> Unit, onFail: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val wm = WallpaperManager.getInstance(app)
                        if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) {
                            return@runCatching "This phone doesn't let apps change the wallpaper" to -1
                        }
                        wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                        val id = wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
                        if (id >= 0) {
                            ThemeStore(app).recordPicture(id, LOCAL_PHOTO_NAME)
                            savePhotoThumbnail(app, id, bitmap)
                        }
                        if (repo.saveWallpaperBackdrop(backdropBytes)) WidgetUpdateCoordinator.refreshAllWidgets(app)
                        WALLPAPER_SET to id
                    }.getOrElse { "Couldn't set the wallpaper" to -1 }
                }
                val (msg, _) = result
                if (msg == WALLPAPER_SET) {
                    onSet()
                    showMessage(msg)
                } else {
                    onFail(msg)
                }
                reloadAll()
            }.onFailure {
                logError("setLocalPhotoWallpaper", it)
                onFail("Couldn't set the wallpaper")
            }
        }
    }

    /** Keeps [look] under Saved for later on Your screen, without touching Home. */
    fun saveLook(look: AlloyLook) {
        mutationVersion.incrementAndGet()
        val list = upsertLook(looks.saved(), look)
        looks.writeSaved(list)
        _state.update { it.copy(savedLooks = list, statusMessage = "“${look.name}” is saved for later") }
    }

    fun removeSavedLook(name: String) {
        mutationVersion.incrementAndGet()
        val list = looks.saved().filterNot { it.name == name }
        looks.writeSaved(list)
        _state.update { it.copy(savedLooks = list) }
    }

    /** Starts setting up [look] (replacing any setup left halfway); steps Android already shows as done are ticked. */
    fun startSetup(look: AlloyLook) = writeSetup(LookSetup.start(look))

    /** Colors changed while [LookSetup.look] is the look on the phone: its drawing and the pieces still to add follow. */
    fun recolorSetup(choice: String) {
        _state.value.setup?.let { writeSetup(it.copy(look = lookInChoice(it.look, it.look, choice))) }
    }

    fun selectSetupStep(index: Int) {
        _state.value.setup?.let { writeSetup(it.onlyStep(index)) }
    }

    fun setStep(i: Int, state: StepState) {
        _state.value.setup?.let { writeSetup(it.with(i, state)) }
    }

    private fun writeSetup(s: LookSetup) {
        val st = _state.value
        val r = reconcile(s, st.placedWidgets.map { it.document.id }.toSet(), st.activeWallpaper?.id?.takeIf { st.wallpaperIsLive })
        looks.writeSetup(LookSetup.encode(r))
        mutationVersion.incrementAndGet()
        _state.update { it.copy(setup = r) }
    }

    /**
     * Asks Android to pin step [i]'s widget; the step is ticked once the launcher binds it (see [reloadAll]).
     * [onFail] hears when Android never showed its dialog (a launcher that can't pin); [onError] when saving failed.
     */
    fun pinSetupWidget(
        i: Int,
        doc: WidgetDocument,
        onFail: (PinRequestResult, String) -> Unit,
        onError: (String) -> Unit = { onFail(PinRequestResult.FAILED, it) },
    ) {
        val setup = _state.value.setup ?: return
        val personal = setupWidgetDoc(setup.steps.getOrNull(i), doc)
        writeSetup(setup.with(i, StepState.PENDING, personal.id))
        pinForSetup = true
        enableOnHome(
            personal,
            AppWidgetManager.INVALID_APPWIDGET_ID,
            onPinResult = { result, msg ->
                pinForSetup = false
                pendingPinDocId = null
                onFail(result, msg)
            },
            onError = { msg ->
                pinForSetup = false
                pendingPinDocId = null
                onError(msg)
            },
        )
    }

    /** Saves step [i]'s widget under the id the setup remembers so the launcher's widget picker can place the same one. */
    fun saveSetupWidget(i: Int, doc: WidgetDocument, onSaved: () -> Unit) {
        val setup = _state.value.setup ?: return
        val step = setup.steps.getOrNull(i) ?: return
        val stable = setupWidgetDoc(step, doc)
        writeSetup(setup.with(i, step.state, stable.id))
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repo.savePreset(stable)
                val presets = repo.listPresets()
                mutationVersion.incrementAndGet()
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(userPresets = presets) }
                    if (_state.value.setup?.steps?.getOrNull(i)?.docId == stable.id) onSaved()
                }
            }.onFailure {
                logError("saveSetupWidget", it)
                withContext(Dispatchers.Main) { showMessage("Couldn't save widget — check available storage and try again.") }
            }
        }
    }

    /** Clears a pending setup pin after Android's dialog was cancelled or the person left the step. */
    fun cancelSetupPin() {
        pinForSetup = false
        pendingPinDocId = null
    }

    /** Adds [doc] to the user's widgets (Widgets › Yours) without placing it; [quiet] skips the message. */
    fun saveToLibrary(doc: WidgetDocument, quiet: Boolean = false) {
        mutationVersion.incrementAndGet()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repo.savePreset(doc)
                val presets = repo.listPresets()
                mutationVersion.incrementAndGet()
                _state.update { it.copy(userPresets = presets, statusMessage = if (quiet) it.statusMessage else "\"${doc.name}\" is in your widgets") }
            }.onFailure { logError("saveToLibrary", it) }
        }
    }

    fun showMessage(msg: String?) = _state.update { it.copy(statusMessage = msg) }
}

private const val OFFLINE_LOOK = "Offline-only is on. Turn it off in Settings to get this look."
private const val WALLPAPER_SET = "Home screen wallpaper set"
