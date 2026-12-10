package dev.vulcanlauncher.vidgets.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.formula.BreezyWeatherParser

/**
 * Receives offline local weather broadcasts from Breezy Weather / Gadgetbridge
 * (`nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER`).
 *
 * Works even when Vidgets' global **Offline-only** shield is enabled — zero internet calls!
 */
class BreezyWeatherReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_GENERIC_WEATHER) return
        val raw =
            intent.getStringExtra("WeatherJson")
                ?: intent.getStringExtra("weather_json")
                ?: intent.getStringExtra("data")
                ?: return
        val parsed = BreezyWeatherParser.parse(raw) ?: return
        val vApp = VidgetsApp.of(context)
        vApp.networkStore.saveExternalWeather(parsed.weather)
        parsed.airQuality?.let { vApp.networkStore.saveExternalAirQuality(it) }

        val pending = runCatching { goAsync() }.getOrNull()
        WidgetUpdateCoordinator.refreshMatchingWidgets(
            context = context,
            networkOnly = true,
            onComplete = { pending?.finish() },
        )
    }

    companion object {
        const val ACTION_GENERIC_WEATHER = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER"
    }
}
