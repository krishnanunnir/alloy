package dev.vulcanlauncher.vidgets

import android.app.Application
import dev.vulcanlauncher.vidgets.data.NetworkDataStore
import dev.vulcanlauncher.vidgets.data.WidgetRepository
import dev.vulcanlauncher.vidgets.host.WidgetUpdateCoordinator

class VidgetsApp : Application() {
    lateinit var repository: WidgetRepository
        private set
    lateinit var networkStore: NetworkDataStore
        private set

    override fun onCreate() {
        super.onCreate()
        repository = WidgetRepository(this)
        networkStore = NetworkDataStore(this)
        WidgetUpdateCoordinator.ensureStarted(this)
        WidgetUpdateCoordinator.syncWorkSchedule(this)
        dev.vulcanlauncher.vidgets.host.WidgetPreviewPublisher.publishIfDueAsync(this)
    }

    companion object {
        fun of(context: android.content.Context): VidgetsApp =
            context.applicationContext as VidgetsApp
    }
}
