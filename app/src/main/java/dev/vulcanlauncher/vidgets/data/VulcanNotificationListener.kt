package dev.vulcanlauncher.vidgets.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.palette.graphics.Palette
import dev.vulcanlauncher.vidgets.formula.FormulaEngine
import dev.vulcanlauncher.vidgets.formula.NotifSnapshot
import dev.vulcanlauncher.vidgets.host.WidgetUpdateCoordinator

data class MediaSnapshot(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val pkg: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

/**
 * Optional notification listener supplying live media metadata, album art, extracted Palette
 * colors (`$bp(...)$`), transport controls, and active notification counts (`$ni(...)$`).
 */
class VulcanNotificationListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val debouncedRefresh = Runnable {
        refreshMediaSnapshot(applicationContext)
        refreshNotifications()
        WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, mediaOrNotifsOnly = true)
    }

    override fun onListenerConnected() {
        isConnected = true
        WidgetUpdateCoordinator.ensureStarted(applicationContext)
        scheduleRefresh()
    }

    override fun onListenerDisconnected() {
        isConnected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        scheduleRefresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        scheduleRefresh()
    }

    private fun scheduleRefresh() {
        handler.removeCallbacks(debouncedRefresh)
        handler.postDelayed(debouncedRefresh, 300L)
    }

    private fun refreshNotifications() {
        val pm = packageManager
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        latestNotifications =
            active
                .filter { !it.isOngoing }
                .take(16)
                .map { sbn ->
                    val extras = sbn.notification.extras
                    val appLabel =
                        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() }
                            .getOrDefault(sbn.packageName)
                    NotifSnapshot(
                        pkg = sbn.packageName,
                        appName = appLabel.take(32),
                        title = extras?.getCharSequence("android.title")?.toString()?.take(64).orEmpty(),
                        text = extras?.getCharSequence("android.text")?.toString()?.take(96).orEmpty(),
                        postTimeMs = sbn.postTime,
                    )
                }
    }

    companion object {
        @Volatile var isConnected: Boolean = false
        @Volatile var latestMedia: MediaSnapshot = MediaSnapshot()
        @Volatile var latestCoverBitmap: Bitmap? = null
        @Volatile var latestPalette: Map<String, String> = emptyMap()
        @Volatile var latestNotifications: List<NotifSnapshot> = emptyList()

        fun activeController(context: Context): MediaController? =
            runCatching {
                context.applicationContext
                    .getSystemService(MediaSessionManager::class.java)
                    ?.getActiveSessions(ComponentName(context.applicationContext, VulcanNotificationListener::class.java))
                    ?.firstOrNull()
            }.getOrNull()

        private val paletteExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "vw-palette").apply { isDaemon = true } }

        fun refreshMediaSnapshot(context: Context) {
            val c = activeController(context)
            if (c == null) {
                latestMedia = MediaSnapshot()
                latestCoverBitmap = null
                latestPalette = emptyMap()
                return
            }
            val md = c.metadata
            val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.take(64).orEmpty()
            val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.take(64).orEmpty()
            val album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.take(64).orEmpty()
            val durMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
            val posMs = c.playbackState?.position?.coerceAtLeast(0L) ?: 0L
            val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
            latestMedia = MediaSnapshot(title, artist, album, c.packageName.orEmpty(), playing, posMs, durMs)

            val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            latestCoverBitmap = art
            if (art != null) {
                val appCtx = context.applicationContext
                paletteExecutor.execute {
                    val p = runCatching { Palette.from(art).generate() }.getOrNull() ?: return@execute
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
                    latestPalette = map
                    WidgetUpdateCoordinator.refreshMatchingWidgets(appCtx, mediaOrNotifsOnly = true)
                }
            } else {
                latestPalette = emptyMap()
            }
        }

        fun sendMediaCommand(context: Context, cmd: String) {
            val c = activeController(context) ?: return
            runCatching {
                when (cmd.lowercase()) {
                    "toggle", "playpause" ->
                        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
                        else c.transportControls.play()
                    "next" -> c.transportControls.skipToNext()
                    "prev" -> c.transportControls.skipToPrevious()
                }
            }
        }
    }
}
