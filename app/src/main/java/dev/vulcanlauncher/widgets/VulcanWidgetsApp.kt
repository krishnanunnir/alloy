package dev.vulcanlauncher.widgets

import android.app.Application
import dev.vulcanlauncher.widgets.data.NetworkDataStore
import dev.vulcanlauncher.widgets.data.WidgetRepository
import dev.vulcanlauncher.widgets.host.WidgetUpdateCoordinator

class VulcanWidgetsApp : Application() {
    lateinit var repository: WidgetRepository
        private set
    lateinit var networkStore: NetworkDataStore
        private set

    override fun onCreate() {
        super.onCreate()
        repository = WidgetRepository(this)
        networkStore = NetworkDataStore(this)
        WidgetUpdateCoordinator.ensureStarted(this)
    }

    companion object {
        fun of(context: android.content.Context): VulcanWidgetsApp =
            context.applicationContext as VulcanWidgetsApp
    }
}
