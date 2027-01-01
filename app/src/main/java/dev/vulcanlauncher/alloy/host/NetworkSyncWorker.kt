package dev.vulcanlauncher.alloy.host

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer

/** Periodic / on-demand worker that refreshes Open-Meteo weather and cached RSS/JSON feeds for active widgets. */
class NetworkSyncWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result {
        val app = AlloyApp.of(applicationContext)
        val prefs = app.repository.loadPrefs()
        if (prefs.offlineOnly) return Result.success()

        val placed = app.repository.listPlacedWidgets()
        var needsWeather = false
        var needsAqi = false
        val rssUrls = LinkedHashSet<String>()
        val jsonUrls = LinkedHashSet<String>()
        val imgUrls = LinkedHashSet<String>()
        val apiNames = LinkedHashSet<String>()
        val docs = placed.map { it.document } + listOfNotNull(app.repository.loadActiveWallpaper())
        for (doc in docs) {
            val deps = FormulaAnalyzer.analyze(doc)
            if (deps.needsWeather) needsWeather = true
            if (deps.needsAqi) needsAqi = true
            rssUrls += deps.rssUrls
            jsonUrls += deps.jsonUrls
            imgUrls += deps.imageUrls
            apiNames += deps.apiNames
        }

        if (needsWeather && prefs.hasWeatherCity) app.networkStore.fetchWeatherNow(prefs)
        if (needsAqi && prefs.hasWeatherCity) app.networkStore.fetchAirQualityNow(prefs)
        for (u in rssUrls.take(6)) app.networkStore.fetchRssFeed(u, offlineOnly = false)
        for (u in jsonUrls.take(6)) app.networkStore.fetchJsonFeed(u, offlineOnly = false)
        for (u in imgUrls.take(6)) app.networkStore.fetchRemoteImage(u, offlineOnly = false)
        if (apiNames.isNotEmpty()) {
            val conns = app.repository.listApiConnections().associateBy { it.id.lowercase() }
            for (name in apiNames.take(8)) {
                val c = conns[name] ?: continue
                // Never auto-poll mutating webhooks (POST/PUT/PATCH/DELETE) in background sync!
                if (!c.method.equals("GET", ignoreCase = true)) continue
                app.networkStore.fetchApiConnection(c, offlineOnly = false)
            }
        }

        // suppressFlows: a network refresh must not fire REFRESH flows, which would enqueue
        // another NetworkSyncWorker — an infinite loop.
        WidgetUpdateCoordinator.refreshMatchingWidgets(applicationContext, networkOnly = true, suppressFlows = true)
        if (app.repository.loadActiveWallpaper() != null) {
            VulcanWallpaperService.notifyWallpaperUpdated(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private const val ONE_SHOT_WORK = "alloy_one_shot_sync"

        fun enqueueOneShot(context: Context) {
            val prefs = AlloyApp.of(context).repository.loadPrefs()
            if (prefs.offlineOnly) return
            val req =
                OneTimeWorkRequestBuilder<NetworkSyncWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(ONE_SHOT_WORK, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
