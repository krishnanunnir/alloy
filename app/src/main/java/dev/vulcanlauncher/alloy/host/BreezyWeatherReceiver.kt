package dev.vulcanlauncher.alloy.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.formula.BreezyWeatherParser
import java.util.concurrent.Executors

/**
 * Receives offline local weather broadcasts from Breezy Weather / Gadgetbridge
 * (`nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER`).
 *
 * Works even when Alloy' global **Offline-only** shield is enabled — zero internet calls!
 */
class BreezyWeatherReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_GENERIC_WEATHER) return
        val raw =
            intent.getStringExtra("WeatherJson")
                ?: intent.getStringExtra("weather_json")
                ?: intent.getStringExtra("data")
                ?: return
        if (raw.length > MAX_WEATHER_JSON_CHARS) return
        val pending = runCatching { goAsync() }.getOrNull()
        val appCtx = context.applicationContext
        val started =
            runCatching {
                worker.execute {
                    var handedOff = false
                    try {
                        val parsed = BreezyWeatherParser.parse(raw) ?: return@execute
                        val vApp = AlloyApp.of(appCtx)
                        vApp.networkStore.saveExternalWeather(parsed.weather)
                        parsed.airQuality?.let { vApp.networkStore.saveExternalAirQuality(it) }
                        handedOff = true
                        WidgetUpdateCoordinator.refreshMatchingWidgets(
                            context = appCtx,
                            networkOnly = true,
                            onComplete = { pending?.finish() },
                        )
                    } catch (t: Throwable) {
                        android.util.Log.e("AlloyBreezyWeather", "weather broadcast failed", t)
                    } finally {
                        if (!handedOff) pending?.finish()
                    }
                }
            }.isSuccess
        if (!started) pending?.finish()
    }

    companion object {
        const val ACTION_GENERIC_WEATHER = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER"
        private const val MAX_WEATHER_JSON_CHARS = 256 * 1024
        private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "vw-breezy-weather").apply { isDaemon = true } }
    }
}
