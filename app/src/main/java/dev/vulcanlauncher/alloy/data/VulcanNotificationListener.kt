package dev.vulcanlauncher.alloy.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import androidx.palette.graphics.Palette
import dev.vulcanlauncher.alloy.formula.FormulaEngine
import dev.vulcanlauncher.alloy.formula.NotifSnapshot
import dev.vulcanlauncher.alloy.host.VulcanWallpaperService
import dev.vulcanlauncher.alloy.host.WidgetUpdateCoordinator

data class MediaSnapshot(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val pkg: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lastPositionUpdateElapsedMs: Long = 0L,
) {
    /** Live interpolated playback position in ms while [playing] is true. */
    fun currentPositionMs(nowElapsedMs: Long): Long {
        val base = positionMs.coerceAtLeast(0L)
        if (!playing || lastPositionUpdateElapsedMs <= 0L) {
            return if (durationMs > 0L) base.coerceAtMost(durationMs) else base
        }
        val dt = (nowElapsedMs - lastPositionUpdateElapsedMs).coerceAtLeast(0L)
        val speed = playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
        val live = base + (dt * speed).toLong()
        return if (durationMs > 0L) live.coerceIn(0L, durationMs) else live.coerceAtLeast(0L)
    }
}

/**
 * Optional notification listener supplying live media metadata, album art, extracted Palette
 * colors (`$bp(...)$`), transport controls, and active notification counts (`$ni(...)$`).
 */
class VulcanNotificationListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private var sessionManager: MediaSessionManager? = null
    private var observedController: MediaController? = null
    private var sessionsListenerRegistered = false

    private val debouncedRefresh = Runnable {
        refreshMediaSnapshot(applicationContext)
        refreshNotifications()
        WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
        VulcanWallpaperService.notifyMediaChanged(applicationContext)
    }

    private val controllerCallback =
        object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                val c = observedController
                if (c != null) {
                    updateFromController(applicationContext, c)
                } else {
                    refreshMediaSnapshot(applicationContext)
                }
                VulcanWallpaperService.notifyMediaChanged(applicationContext)
                WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                val c = observedController
                if (c != null) {
                    updateFromController(applicationContext, c)
                } else {
                    refreshMediaSnapshot(applicationContext)
                }
                VulcanWallpaperService.notifyMediaChanged(applicationContext)
                WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
            }

            override fun onSessionDestroyed() {
                rebindActiveController()
                refreshMediaSnapshot(applicationContext)
                VulcanWallpaperService.notifyMediaChanged(applicationContext)
                WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
            }
        }

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(selectBestController(controllers.orEmpty()))
            refreshMediaSnapshot(applicationContext, controllers)
            VulcanWallpaperService.notifyMediaChanged(applicationContext)
            WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
        }

    override fun onListenerConnected() {
        isConnected = true
        registerSessionWatcher()
        WidgetUpdateCoordinator.ensureStarted(applicationContext)
        scheduleRefresh()
    }

    override fun onListenerDisconnected() {
        isConnected = false
        handler.removeCallbacks(debouncedRefresh)
        unregisterSessionWatcher()
        paletteGeneration.incrementAndGet()
        artGeneration.incrementAndGet()
        latestMedia = MediaSnapshot()
        latestCoverBitmap = null
        latestPalette = emptyMap()
        latestNotifications = emptyList()
        lastArtTrackKey = ""
        WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
        VulcanWallpaperService.notifyMediaChanged(applicationContext)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterSessionWatcher()
        paletteGeneration.incrementAndGet()
        artGeneration.incrementAndGet()
        shutdownArtExecutor()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        scheduleRefresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        scheduleRefresh()
    }

    private fun registerSessionWatcher() {
        val msm = getSystemService(MediaSessionManager::class.java) ?: return
        sessionManager = msm
        if (!sessionsListenerRegistered) {
            runCatching {
                msm.addOnActiveSessionsChangedListener(
                    activeSessionsListener,
                    ComponentName(applicationContext, VulcanNotificationListener::class.java),
                    handler,
                )
                sessionsListenerRegistered = true
            }
        }
        rebindActiveController()
    }

    private fun unregisterSessionWatcher() {
        bindBestController(null)
        if (sessionsListenerRegistered) {
            runCatching { sessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener) }
            sessionsListenerRegistered = false
        }
    }

    private fun rebindActiveController() {
        bindBestController(activeController(applicationContext))
    }

    private fun bindBestController(next: MediaController?) {
        val prev = observedController
        if (prev?.sessionToken == next?.sessionToken) return
        if (prev != null) {
            runCatching { prev.unregisterCallback(controllerCallback) }
        }
        observedController = next
        if (next != null) {
            runCatching { next.registerCallback(controllerCallback, handler) }
        }
    }

    private fun scheduleRefresh() {
        handler.removeCallbacks(debouncedRefresh)
        handler.postDelayed(debouncedRefresh, 220L)
    }

    private fun refreshNotifications() {
        val pm = packageManager
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        latestNotifications =
            active
                .filter { !it.isOngoing }
                .take(16)
                .mapNotNull { sbn ->
                    // Reading extras unmarshals a third-party Bundle; a BadParcelableException or
                    // ClassCastException from a malformed notification must never crash the process.
                    runCatching {
                        val extras = sbn.notification.extras
                        val appLabel =
                            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() }
                                .getOrDefault(sbn.packageName)
                        NotifSnapshot(
                            pkg = sbn.packageName,
                            appName = appLabel.take(32),
                            title = runCatching { extras?.getCharSequence("android.title")?.toString() }.getOrNull()?.take(64).orEmpty(),
                            text = runCatching { extras?.getCharSequence("android.text")?.toString() }.getOrNull()?.take(96).orEmpty(),
                            postTimeMs = sbn.postTime,
                        )
                    }.getOrNull()
                }
    }

    companion object {
        @Volatile var isConnected: Boolean = false
        @Volatile var latestMedia: MediaSnapshot = MediaSnapshot()
        @Volatile var latestCoverBitmap: Bitmap? = null
        @Volatile var latestPalette: Map<String, String> = emptyMap()
        @Volatile var latestNotifications: List<NotifSnapshot> = emptyList()
        @Volatile private var lastArtTrackKey: String = ""

        private fun selectBestController(controllers: List<MediaController>): MediaController? {
            if (controllers.isEmpty()) return null
            val nonTelecom = controllers.filter { it.packageName != "com.android.server.telecom" }
            val pool = if (nonTelecom.isNotEmpty()) nonTelecom else controllers
            return pool.firstOrNull {
                val st = it.playbackState?.state
                st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
            }
                ?: pool.firstOrNull { it.metadata != null && it.playbackState?.state == PlaybackState.STATE_PAUSED }
                ?: pool.firstOrNull { it.metadata != null }
                ?: pool.firstOrNull()
        }

        fun activeController(context: Context): MediaController? =
            runCatching {
                val list =
                    context.applicationContext
                        .getSystemService(MediaSessionManager::class.java)
                        ?.getActiveSessions(ComponentName(context.applicationContext, VulcanNotificationListener::class.java))
                        .orEmpty()
                selectBestController(list)
            }.getOrNull()

        private val paletteExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "vw-palette").apply { isDaemon = true } }

        private val paletteGeneration = java.util.concurrent.atomic.AtomicLong(0L)
        private val artGeneration = java.util.concurrent.atomic.AtomicLong(0L)
        private val artExecutorLock = Any()
        @Volatile private var artExecutor: java.util.concurrent.ExecutorService? = null

        private fun artExecutor(): java.util.concurrent.ExecutorService =
            artExecutor?.takeIf { !it.isShutdown } ?: synchronized(artExecutorLock) {
                artExecutor?.takeIf { !it.isShutdown }
                    ?: java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "vw-art").apply { isDaemon = true } }
                        .also { artExecutor = it }
            }

        private fun shutdownArtExecutor() {
            synchronized(artExecutorLock) {
                artExecutor?.shutdownNow()
                artExecutor = null
            }
        }

        fun refreshMediaSnapshot(context: Context, controllers: List<MediaController>? = null) {
            val c = if (controllers != null) selectBestController(controllers) else activeController(context)
            if (c == null) {
                paletteGeneration.incrementAndGet()
                artGeneration.incrementAndGet()
                latestMedia = MediaSnapshot()
                latestCoverBitmap = null
                latestPalette = emptyMap()
                lastArtTrackKey = ""
                return
            }
            updateFromController(context, c)
        }

        private fun updateFromController(context: Context, c: MediaController) {
            val md = c.metadata
            val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.take(64).orEmpty()
            val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.take(64).orEmpty()
            val album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.take(64).orEmpty()
            val durMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
            val ps = c.playbackState
            val posMs = ps?.position?.coerceAtLeast(0L) ?: 0L
            val state = ps?.state ?: PlaybackState.STATE_NONE
            val playing = state == PlaybackState.STATE_PLAYING
            val speed = ps?.playbackSpeed?.takeIf { it.isFinite() && it > 0f } ?: 1f
            val updatedAt = ps?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
            latestMedia = MediaSnapshot(title, artist, album, c.packageName.orEmpty(), playing, posMs, durMs, speed, updatedAt)

            val trackKey = "${c.packageName}|$title|$artist|$album"
            if (trackKey == lastArtTrackKey && latestCoverBitmap != null) return
            if (md == null) {
                paletteGeneration.incrementAndGet()
                artGeneration.incrementAndGet()
                latestCoverBitmap = null
                latestPalette = emptyMap()
                lastArtTrackKey = trackKey
                return
            }
            val appCtx = context.applicationContext
            val artGen = artGeneration.incrementAndGet()
            val scheduled =
                runCatching {
                    artExecutor().execute {
                        try {
                            if (artGeneration.get() != artGen) return@execute
                            val art =
                                runCatching {
                                    md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                                        ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
                                }.getOrNull()
                            if (artGeneration.get() != artGen) return@execute
                            if (art == null) {
                                paletteGeneration.incrementAndGet()
                                latestCoverBitmap = null
                                latestPalette = emptyMap()
                                lastArtTrackKey = trackKey
                                return@execute
                            }
                            // Downsample to at most 512px per side so a huge album cover cannot pin tens of MB
                            // in a static field, and copy HARDWARE bitmaps to ARGB_8888 so Palette and software
                            // Canvas rendering never crash. We intentionally do NOT recycle the previous bitmap —
                            // other render threads may still hold a reference and drawing a recycled bitmap crashes.
                            val softArt =
                                if (android.os.Build.VERSION.SDK_INT >= 26 && art.config == Bitmap.Config.HARDWARE) {
                                    runCatching { art.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
                                } else {
                                    art
                                }
                            if (softArt == null) {
                                paletteGeneration.incrementAndGet()
                                latestCoverBitmap = null
                                latestPalette = emptyMap()
                                lastArtTrackKey = trackKey
                                return@execute
                            }
                            val scaled =
                                if (softArt.width > 512 || softArt.height > 512) {
                                    val scale = minOf(512f / softArt.width, 512f / softArt.height)
                                    val w = (softArt.width * scale).toInt().coerceAtLeast(1)
                                    val h = (softArt.height * scale).toInt().coerceAtLeast(1)
                                    runCatching { Bitmap.createScaledBitmap(softArt, w, h, true) }.getOrDefault(softArt)
                                } else {
                                    softArt
                                }
                            if (artGeneration.get() != artGen) return@execute
                            val trackChanged = trackKey != lastArtTrackKey || latestCoverBitmap == null
                            latestCoverBitmap = scaled
                            lastArtTrackKey = trackKey
                            if (trackChanged) {
                                val gen = paletteGeneration.incrementAndGet()
                                paletteExecutor.execute {
                                    if (paletteGeneration.get() != gen) return@execute
                                    val p = runCatching { Palette.from(scaled).generate() }.getOrNull() ?: return@execute
                                    val map = LinkedHashMap<String, String>()
                                    p.vibrantSwatch?.let { map["vibrant"] = FormulaEngine.formatHexColor(it.rgb) }
                                    p.darkVibrantSwatch?.let { map["dark_vibrant"] = FormulaEngine.formatHexColor(it.rgb) }
                                    p.lightVibrantSwatch?.let { map["light_vibrant"] = FormulaEngine.formatHexColor(it.rgb) }
                                    p.mutedSwatch?.let { map["muted"] = FormulaEngine.formatHexColor(it.rgb) }
                                    p.darkMutedSwatch?.let { map["dark_muted"] = FormulaEngine.formatHexColor(it.rgb) }
                                    p.dominantSwatch?.let {
                                        map["dominant"] = FormulaEngine.formatHexColor(it.rgb)
                                        map["on_dominant"] = FormulaEngine.formatHexColor(it.titleTextColor)
                                    }
                                    if (paletteGeneration.get() != gen) return@execute
                                    latestPalette = map
                                    WidgetUpdateCoordinator.refreshMatchingWidgets(appCtx, mediaOrNotifsOnly = true)
                                    VulcanWallpaperService.notifyMediaChanged(appCtx)
                                }
                            }
                        } catch (t: Throwable) {
                            android.util.Log.e("AlloyMedia", "album art processing failed", t)
                        }
                    }
                }.isSuccess
            if (!scheduled) {
                paletteGeneration.incrementAndGet()
                latestCoverBitmap = null
                latestPalette = emptyMap()
                lastArtTrackKey = trackKey
            }
        }

        fun sendMediaCommand(context: Context, cmd: String) {
            val appCtx = context.applicationContext
            val norm = cmd.lowercase()
            val c = activeController(appCtx)
            if (c != null) {
                val wasPlaying =
                    c.playbackState?.state == PlaybackState.STATE_PLAYING ||
                        c.playbackState?.state == PlaybackState.STATE_BUFFERING
                runCatching {
                    when (norm) {
                        "toggle", "playpause" ->
                            if (wasPlaying) c.transportControls.pause()
                            else c.transportControls.play()
                        "play" -> c.transportControls.play()
                        "pause" -> c.transportControls.pause()
                        "next" -> c.transportControls.skipToNext()
                        "prev", "previous" -> c.transportControls.skipToPrevious()
                    }
                }
                // Optimistically reflect play/pause immediately so wallpaper/widget UI transitions with 0ms lag;
                // the real MediaController.Callback reconciles authoritative state right after.
                val nowElapsed = SystemClock.elapsedRealtime()
                val cur = latestMedia
                val nextPlaying =
                    when (norm) {
                        "toggle", "playpause" -> !wasPlaying
                        "play" -> true
                        "pause" -> false
                        else -> cur.playing
                    }
                if (cur.title.isNotEmpty() || cur.pkg.isNotEmpty()) {
                    latestMedia =
                        cur.copy(
                            playing = nextPlaying,
                            positionMs = cur.currentPositionMs(nowElapsed),
                            lastPositionUpdateElapsedMs = nowElapsed,
                        )
                }
                VulcanWallpaperService.notifyMediaChanged(appCtx)
                return
            }

            // Fallback when notification listener isn't active or no MediaController is bound yet
            val keyCode =
                when (norm) {
                    "toggle", "playpause" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                    "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
                    "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
                    "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                    "prev", "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                }
            val am = appCtx.getSystemService(AudioManager::class.java)
            if (am != null) {
                val now = SystemClock.uptimeMillis()
                runCatching {
                    am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
                    am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
                }
            }
            VulcanWallpaperService.notifyMediaChanged(appCtx)
        }
    }
}
