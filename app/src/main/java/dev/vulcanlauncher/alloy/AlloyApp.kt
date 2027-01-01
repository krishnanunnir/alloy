package dev.vulcanlauncher.alloy

import android.app.Application
import dev.vulcanlauncher.alloy.data.NetworkDataStore
import dev.vulcanlauncher.alloy.data.WidgetRepository
import dev.vulcanlauncher.alloy.host.WidgetUpdateCoordinator

class AlloyApp : Application() {
    lateinit var repository: WidgetRepository
        private set
    lateinit var networkStore: NetworkDataStore
        private set

    override fun onCreate() {
        super.onCreate()
        dev.vulcanlauncher.alloy.render.EmbeddedFontCache.init(this)
        repository = WidgetRepository(this)
        networkStore = NetworkDataStore(this)
        dev.vulcanlauncher.alloy.data.TorchController.ensureRegistered(this)
        WidgetUpdateCoordinator.ensureStarted(this)
        WidgetUpdateCoordinator.syncWorkSchedule(this, allowStartFgs = false)
        dev.vulcanlauncher.alloy.host.WidgetPreviewPublisher.publishIfDueAsync(this)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        dev.vulcanlauncher.alloy.render.StyleSurfaceCache.shared.trimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            dev.vulcanlauncher.alloy.render.ThemeRenderer.clearCaches()
            dev.vulcanlauncher.alloy.render.EmbeddedFontCache.clearCaches()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        dev.vulcanlauncher.alloy.render.ThemeRenderer.clearCaches()
        dev.vulcanlauncher.alloy.render.EmbeddedFontCache.clearCaches()
    }

    companion object {
        fun of(context: android.content.Context): AlloyApp =
            context.applicationContext as AlloyApp
    }
}
