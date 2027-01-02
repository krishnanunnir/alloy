package dev.vulcanlauncher.alloy.host

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.model.WidgetDocument
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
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
                val app = AlloyApp.of(appCtx)
                val repo = app.repository
                val doc = repo.consumePendingPin(token) ?: return@Thread

                val awm = AppWidgetManager.getInstance(appCtx)
                val providerMatches = awm.getAppWidgetInfo(appWidgetId)?.provider?.packageName == appCtx.packageName
                val alreadyBound = repo.loadPlacedWidget(appWidgetId) != null
                if (!WidgetPinGuard.shouldBindPin(
                        appWidgetId = appWidgetId,
                        invalidId = AppWidgetManager.INVALID_APPWIDGET_ID,
                        alreadyBound = alreadyBound,
                        providerMatches = providerMatches,
                    )
                ) {
                    // Invalid id, already-bound id, or a launcher that accepted the pin without
                    // binding: keep the doc as a preset and notify the UI instead of overwriting.
                    repo.savePreset(doc)
                    if (WidgetPinGuard.shouldNotifyNotPlaced(
                            appWidgetId = appWidgetId,
                            invalidId = AppWidgetManager.INVALID_APPWIDGET_ID,
                            alreadyBound = alreadyBound,
                            providerMatches = providerMatches,
                        )
                    ) {
                        notPlaced.tryEmit(doc.name)
                    }
                    return@Thread
                }
                val opts = runCatching { awm.getAppWidgetOptions(appWidgetId) }.getOrNull()
                var w = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)?.takeIf { it > 20 }?.toFloat() ?: doc.designWidthDp
                var h = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)?.takeIf { it > 20 }?.toFloat() ?: doc.designHeightDp
                if (Build.VERSION.SDK_INT >= 31) {
                    @Suppress("DEPRECATION")
                    val sizes = opts?.getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                    sizes?.firstOrNull()?.let { sz ->
                        if (sz.width > 20f && sz.height > 20f) {
                            w = sz.width
                            h = sz.height
                        }
                    }
                }

                repo.savePlacedWidget(appWidgetId, doc, w, h)
                // A widget on Home is one of the user's widgets, so it stays in My widgets after it is removed from Home.
                repo.savePreset(doc)
                BaseVulcanWidgetProvider.pushWidget(appCtx, appWidgetId, awm)
                WidgetUpdateCoordinator.syncWorkSchedule(appCtx)
                if (dev.vulcanlauncher.alloy.formula.FormulaAnalyzer.analyze(doc).needsNetwork) {
                    NetworkSyncWorker.enqueueOneShot(appCtx)
                }
                pinned.tryEmit(appWidgetId)
            } catch (t: Throwable) {
                android.util.Log.e("AlloyWidgetPin", "pin bind failed", t)
            } finally {
                pending?.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_PIN_COMPLETE = "dev.vulcanlauncher.alloy.ACTION_PIN_COMPLETE"
        const val EXTRA_PIN_TOKEN = "pin_token"

        /** App widget ids bound by a confirmed pin while the app process runs, so an open app can show the added state. */
        val pinned = MutableSharedFlow<Int>(extraBufferCapacity = 8)

        /** Name of a widget whose pin the launcher accepted without placing it. */
        val notPlaced = MutableSharedFlow<String>(extraBufferCapacity = 4)

        /** Picks the closest standard Alloy AppWidgetProvider slot for a widget's design aspect/size. */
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
            val repo = AlloyApp.of(context).repository
            repo.savePendingPin(token, doc)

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
            // Monotonic request code: token.hashCode() can collide across tokens, delivering
            // one pin's callback extras to another pin's PendingIntent.
            val callback = PendingIntent.getBroadcast(context, WidgetPinGuard.nextRequestCode(), callbackIntent, flags)
            return runCatching {
                if (awm.requestPinAppWidget(provider, null, callback)) {
                    PinRequestResult.REQUESTED
                } else {
                    // Launcher refused the pin; remove the pending record so it doesn't leak.
                    repo.consumePendingPin(token)
                    PinRequestResult.UNSUPPORTED_LAUNCHER
                }
            }.getOrElse {
                repo.consumePendingPin(token)
                PinRequestResult.FAILED
            }
        }
    }
}
