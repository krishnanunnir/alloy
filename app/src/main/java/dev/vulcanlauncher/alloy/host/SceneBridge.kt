package dev.vulcanlauncher.alloy.host

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.formula.FormulaEngine

/**
 * Thin Android glue connecting widget taps and wallpaper color computation to [SceneBus].
 */
object SceneBridge {
    /**
     * Publishes a widget tap to [SceneBus], resolving normalized `(x, y)` screen coordinates when
     * available from the launcher's `Intent.sourceBounds` or the widget's configured `BackdropCutout`.
     * When position is unknown, publishes `NaN` so opting-in wallpapers draw a full-screen pulse.
     */
    fun publishWidgetTap(context: Context, widgetId: Int, intent: Intent) {
        var xNorm = Float.NaN
        var yNorm = Float.NaN

        val bounds = intent.sourceBounds
        if (bounds != null && !bounds.isEmpty) {
            val dm = context.resources.displayMetrics
            if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                xNorm = (bounds.exactCenterX() / dm.widthPixels.toFloat()).coerceIn(0f, 1f)
                yNorm = (bounds.exactCenterY() / dm.heightPixels.toFloat()).coerceIn(0f, 1f)
            }
        }

        if ((!xNorm.isFinite() || !yNorm.isFinite()) && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val cutout = runCatching { AlloyApp.of(context).repository.loadPlacedWidget(widgetId)?.backdrop }.getOrNull()
            if (cutout != null && cutout.enabled) {
                xNorm = (cutout.xPct + cutout.wPct * 0.5f).coerceIn(0f, 1f)
                yNorm = (cutout.yPct + cutout.hPct * 0.5f).coerceIn(0f, 1f)
            }
        }

        SceneBus.publishTap(widgetId = widgetId, xNorm = xNorm, yNorm = yNorm, source = "widget")
    }

    /**
     * Publishes computed wallpaper colors onto [SceneBus] and refreshes only placed widgets that
     * declare a `$sc(...)` dependency when the palette actually changes.
     */
    fun publishWallpaperColors(
        context: Context,
        primaryArgb: Int,
        secondaryArgb: Int? = null,
        tertiaryArgb: Int? = null,
    ) {
        val opaqueMask = 0xFF shl 24
        val pHex = FormulaEngine.formatHexColor(primaryArgb or opaqueMask)
        val sHex = secondaryArgb?.let { FormulaEngine.formatHexColor(it or opaqueMask) }.orEmpty()
        val tHex = tertiaryArgb?.let { FormulaEngine.formatHexColor(it or opaqueMask) }.orEmpty()
        val changed = SceneBus.publishWallpaperColors(pHex, sHex, tHex, accentHex = pHex)
        if (changed) {
            WidgetUpdateCoordinator.refreshMatchingWidgets(context.applicationContext, sceneOnly = true)
        }
    }
}
