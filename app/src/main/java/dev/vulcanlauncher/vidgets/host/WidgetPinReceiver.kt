package dev.vulcanlauncher.vidgets.host

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.vulcanlauncher.vidgets.VidgetsApp
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import java.util.UUID
import kotlin.math.abs

enum class PinRequestResult {
    REQUESTED,
    UNSUPPORTED_LAUNCHER,
    FAILED,
}

/**
 * Receives the Android system callback after `AppWidgetManager.requestPinAppWidget()` succeeds,
 * automatically binding the chosen `WidgetDocument` to the newly minted `appWidgetId` and rendering it.
 */
class WidgetPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PIN_COMPLETE) return
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val token = intent.getStringExtra(EXTRA_PIN_TOKEN) ?: return
        val pending = runCatching { goAsync() }.getOrNull()
        val appCtx = context.applicationContext
        Thread {
            try {
                val app = VidgetsApp.of(appCtx)
                val repo = app.repository
                val doc = repo.consumePendingPin(token) ?: return@Thread
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return@Thread

                val awm = AppWidgetManager.getInstance(appCtx)
                val opts = awm.getAppWidgetOptions(appWidgetId)
                var w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 20 }?.toFloat() ?: doc.designWidthDp
                var h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 20 }?.toFloat() ?: doc.designHeightDp
                if (Build.VERSION.SDK_INT >= 31) {
                    @Suppress("DEPRECATION")
                    val sizes = opts.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                    sizes?.firstOrNull()?.let { sz ->
                        if (sz.width > 20f && sz.height > 20f) {
                            w = sz.width
                            h = sz.height
                        }
                    }
                }

                repo.savePlacedWidget(appWidgetId, doc, w, h)
                BaseVulcanWidgetProvider.pushWidget(appCtx, appWidgetId, awm)
                WidgetUpdateCoordinator.syncWorkSchedule(appCtx)
                NetworkSyncWorker.enqueueOneShot(appCtx)
            } finally {
                pending?.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_PIN_COMPLETE = "dev.vulcanlauncher.vidgets.ACTION_PIN_COMPLETE"
        const val EXTRA_PIN_TOKEN = "pin_token"

        /** Picks the closest standard Vidgets AppWidgetProvider slot for a widget's design aspect/size. */
        fun chooseProvider(widthDp: Float, heightDp: Float): Class<out AppWidgetProvider> {
            val candidates: List<Pair<Class<out AppWidgetProvider>, Pair<Float, Float>>> =
                listOf(
                    VulcanWidget1x1::class.java to (84f to 84f),
                    VulcanWidget2x2::class.java to (160f to 160f),
                    VulcanWidget4x1::class.java to (328f to 84f),
                    VulcanWidget4x2::class.java to (328f to 160f),
                    VulcanWidget4x4::class.java to (328f to 328f),
                    VulcanWidget5x2::class.java to (380f to 168f),
                )
            val targetAspect = (widthDp / heightDp.coerceAtLeast(1f))
            return candidates.minByOrNull { (_, wh) ->
                val (cw, ch) = wh
                val sizeScore = abs(widthDp - cw) / 160f + abs(heightDp - ch) / 160f
                val aspectScore = abs(targetAspect - (cw / ch)) * 1.4f
                sizeScore + aspectScore
            }?.first ?: VulcanWidget4x2::class.java
        }

        /**
         * Requests the active Android launcher to pin [doc] directly to the Home screen.
         * Also saves [doc] as a pending pin so [WidgetPinReceiver] binds it automatically on confirmation.
         */
        fun requestPin(context: Context, doc: WidgetDocument): PinRequestResult {
            val awm = AppWidgetManager.getInstance(context)
            if (!awm.isRequestPinAppWidgetSupported) return PinRequestResult.UNSUPPORTED_LAUNCHER
            val providerCls = chooseProvider(doc.designWidthDp, doc.designHeightDp)
            val provider = ComponentName(context, providerCls)
            val token = UUID.randomUUID().toString()
            VidgetsApp.of(context).repository.savePendingPin(token, doc)

            val callbackIntent =
                Intent(context, WidgetPinReceiver::class.java).apply {
                    action = ACTION_PIN_COMPLETE
                    putExtra(EXTRA_PIN_TOKEN, token)
                }
            val flags =
                if (Build.VERSION.SDK_INT >= 31) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
            val callback = PendingIntent.getBroadcast(context, token.hashCode(), callbackIntent, flags)
            return runCatching {
                if (awm.requestPinAppWidget(provider, null, callback)) {
                    PinRequestResult.REQUESTED
                } else {
                    PinRequestResult.UNSUPPORTED_LAUNCHER
                }
            }.getOrElse { PinRequestResult.FAILED }
        }
    }
}
