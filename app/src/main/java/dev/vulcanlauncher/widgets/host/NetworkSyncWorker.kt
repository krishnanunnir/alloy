package dev.vulcanlauncher.widgets.host

import android.content.Context
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import dev.vulcanlauncher.widgets.VulcanWidgetsApp
import dev.vulcanlauncher.widgets.formula.FormulaAnalyzer

/** Periodic / on-demand worker that refreshes Open-Meteo weather and cached RSS/JSON feeds for active widgets. */
class NetworkSyncWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result {
        val app = VulcanWidgetsApp.of(applicationContext)
        val prefs = app.repository.loadPrefs()
        if (prefs.offlineOnly) return Result.success()

        val placed = app.repository.listPlacedWidgets()
        var needsWeather = false
        var needsAqi = false
        val rssUrls = LinkedHashSet<String>()
        val jsonUrls = LinkedHashSet<String>()
        val imgUrls = LinkedHashSet<String>()
        for (b in placed) {
            val deps = FormulaAnalyzer.analyze(b.document)
            if (deps.needsWeather) needsWeather = true
            if (deps.needsAqi) needsAqi = true
            rssUrls += deps.rssUrls
            jsonUrls += deps.jsonUrls
            imgUrls += deps.imageUrls
        }

        if (needsWeather) app.networkStore.fetchWeatherNow(prefs)
        if (needsAqi) app.networkStore.fetchAirQualityNow(prefs)
        for (u in rssUrls.take(6)) app.networkStore.fetchRssFeed(u, offlineOnly = false)
        for (u in jsonUrls.take(6)) app.networkStore.fetchJsonFeed(u, offlineOnly = false)
        for (u in imgUrls.take(6)) app.networkStore.fetchRemoteImage(u, offlineOnly = false)

        WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, networkOnly = true)
        return Result.success()
    }

    companion object {
        fun enqueueOneShot(context: Context) {
            val prefs = VulcanWidgetsApp.of(context).repository.loadPrefs()
            if (prefs.offlineOnly) return
            val req =
                OneTimeWorkRequestBuilder<NetworkSyncWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            WorkManager.getInstance(context.applicationContext).enqueue(req)
        }
    }
}
