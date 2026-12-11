package dev.vulcanlauncher.alloy.host

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.ui.MainActivity
import kotlin.math.roundToInt

/** Base AppWidgetProvider supporting multi-size DPI rendering, Binder-safe PNG URIs, and API 31+ exact touch zones. */
abstract class BaseVulcanWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdateCoordinator.ensureStarted(context)
        for (id in appWidgetIds) {
            pushWidget(context, id, appWidgetManager)
        }
        WidgetUpdateCoordinator.syncWorkSchedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val repo = AlloyApp.of(context).repository
        val w = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val h = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        if (w > 20 && h > 20) repo.updatePlacedWidgetSize(appWidgetId, w.toFloat(), h.toFloat())
        pushWidget(context, appWidgetId, appWidgetManager)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val repo = AlloyApp.of(context).repository
        for (id in appWidgetIds) {
            repo.deletePlacedWidget(id)
            WidgetImageProvider.deleteRendersForWidget(context, id)
        }
        WidgetUpdateCoordinator.syncWorkSchedule(context)
    }

    companion object {
        private const val INLINE_BITMAP_MAX_BYTES = 420_000

        private val HOTSPOT_IDS =
            intArrayOf(
                R.id.hotspot_0, R.id.hotspot_1, R.id.hotspot_2, R.id.hotspot_3,
                R.id.hotspot_4, R.id.hotspot_5, R.id.hotspot_6, R.id.hotspot_7,
                R.id.hotspot_8, R.id.hotspot_9, R.id.hotspot_10, R.id.hotspot_11,
                R.id.hotspot_12, R.id.hotspot_13, R.id.hotspot_14, R.id.hotspot_15,
                R.id.hotspot_16, R.id.hotspot_17, R.id.hotspot_18, R.id.hotspot_19,
                R.id.hotspot_20, R.id.hotspot_21, R.id.hotspot_22, R.id.hotspot_23,
            )

        fun allProviderClasses(): List<Class<out AppWidgetProvider>> =
            listOf(
                VulcanWidget1x1::class.java,
                VulcanWidget2x2::class.java,
                VulcanWidget4x1::class.java,
                VulcanWidget4x2::class.java,
                VulcanWidget4x4::class.java,
                VulcanWidget5x2::class.java,
            )

        fun allActiveWidgetIds(context: Context): List<Int> {
            val awm = AppWidgetManager.getInstance(context)
            val ids = ArrayList<Int>()
            for (cls in allProviderClasses()) {
                ids += awm.getAppWidgetIds(ComponentName(context, cls)).toList()
            }
            return ids
        }

        fun pushWidget(
            context: Context,
            appWidgetId: Int,
            awm: AppWidgetManager = AppWidgetManager.getInstance(context),
            sharedCtx: FormulaContext? = null,
        ) {
            val app = AlloyApp.of(context)
            val repo = app.repository
            val binding = repo.loadPlacedWidget(appWidgetId)
            if (binding == null) {
                val placeholder = RemoteViews(context.packageName, R.layout.widget_loading)
                placeholder.setOnClickPendingIntent(R.id.widget_placeholder, openEditorPendingIntent(context, appWidgetId))
                awm.updateAppWidget(appWidgetId, placeholder)
                return
            }

            val ctx = sharedCtx ?: OfflineTelemetry.collect(context, repo, app.networkStore)
            val options = awm.getAppWidgetOptions(appWidgetId)
            val density = context.resources.displayMetrics.density.coerceIn(1f, 4f)

            if (Build.VERSION.SDK_INT >= 31) {
                @Suppress("DEPRECATION")
                val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                if (!sizes.isNullOrEmpty()) {
                    val map = LinkedHashMap<SizeF, RemoteViews>(sizes.size)
                    for (sz in sizes) {
                        val w = sz.width.coerceIn(48f, 900f)
                        val h = sz.height.coerceIn(40f, 900f)
                        map[sz] =
                            buildRemoteViewsForSize(
                                context,
                                appWidgetId,
                                binding.document,
                                ctx,
                                w,
                                h,
                                density,
                                userScale = binding.scalePct / 100f,
                                fillWidth = binding.fillWidth,
                                backdrop = binding.backdrop,
                            )
                    }
                    awm.updateAppWidget(appWidgetId, RemoteViews(map))
                    return
                }
            }

            val optW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 20 }?.toFloat()
            val optH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 20 }?.toFloat()
            val wDp = optW ?: binding.widthDp
            val hDp = optH ?: binding.heightDp
            val rv =
                buildRemoteViewsForSize(
                    context,
                    appWidgetId,
                    binding.document,
                    ctx,
                    wDp,
                    hDp,
                    density,
                    userScale = binding.scalePct / 100f,
                    fillWidth = binding.fillWidth,
                    backdrop = binding.backdrop,
                )
            awm.updateAppWidget(appWidgetId, rv)
        }

        private fun buildRemoteViewsForSize(
            context: Context,
            appWidgetId: Int,
            doc: WidgetDocument,
            ctx: FormulaContext,
            widthDp: Float,
            heightDp: Float,
            density: Float,
            userScale: Float = 1f,
            fillWidth: Boolean = false,
            backdrop: dev.vulcanlauncher.alloy.data.BackdropCutout = dev.vulcanlauncher.alloy.data.BackdropCutout(),
        ): RemoteViews {
            val vApp = AlloyApp.of(context)
            val repo = vApp.repository
            val bdBmp = if (backdrop.enabled) repo.loadWallpaperBackdropSlice(backdrop) else null
            val rendered =
                CanvasRenderer.renderToBitmap(
                    doc = doc,
                    ctx = ctx,
                    widthDp = widthDp,
                    heightDp = heightDp,
                    density = density,
                    imageResolver = { key -> repo.loadAssetBitmap(key, net = vApp.networkStore) },
                    fontResolver = { key -> repo.loadCustomFont(key) },
                    userScale = userScale,
                    fillWidth = fillWidth,
                    backdropBitmap = bdBmp,
                )
            bdBmp?.recycle()

            val rv = RemoteViews(context.packageName, R.layout.widget_root)
            if (rendered.bitmap.allocationByteCount <= INLINE_BITMAP_MAX_BYTES) {
                rv.setImageViewBitmap(R.id.widget_image, rendered.bitmap)
            } else {
                val sizeKey = "${widthDp.roundToInt()}x${heightDp.roundToInt()}"
                val uri = WidgetImageProvider.putRender(context, appWidgetId, sizeKey, rendered.bitmap)
                rv.setImageViewUri(R.id.widget_image, uri)
            }
            rv.setContentDescription(R.id.widget_image, doc.name)

            // Root tap action (also serves as API 26-30 fallback)
            if (doc.rootTouch.type != TouchActionType.NONE) {
                rv.setOnClickPendingIntent(
                    R.id.widget_root,
                    hotspotPendingIntent(context, appWidgetId, slot = 99, action = doc.rootTouch),
                )
            }

            // API 31+: position up to 24 exact dp touch hotspots over interactive layers!
            if (Build.VERSION.SDK_INT >= 31) {
                val zones = rendered.touchZones.take(HOTSPOT_IDS.size)
                for (i in HOTSPOT_IDS.indices) {
                    val slotId = HOTSPOT_IDS[i]
                    if (i < zones.size) {
                        val z = zones[i]
                        val left = z.rectDp.left.coerceAtLeast(0f)
                        val top = z.rectDp.top.coerceAtLeast(0f)
                        val w = z.rectDp.width().coerceAtLeast(24f)
                        val h = z.rectDp.height().coerceAtLeast(24f)
                        rv.setViewVisibility(slotId, View.VISIBLE)
                        rv.setViewLayoutMargin(slotId, RemoteViews.MARGIN_LEFT, left, TypedValue.COMPLEX_UNIT_DIP)
                        rv.setViewLayoutMargin(slotId, RemoteViews.MARGIN_TOP, top, TypedValue.COMPLEX_UNIT_DIP)
                        rv.setViewLayoutWidth(slotId, w, TypedValue.COMPLEX_UNIT_DIP)
                        rv.setViewLayoutHeight(slotId, h, TypedValue.COMPLEX_UNIT_DIP)
                        rv.setContentDescription(slotId, z.touch.label.ifEmpty { z.name })
                        rv.setOnClickPendingIntent(slotId, hotspotPendingIntent(context, appWidgetId, i, z.touch))
                    } else {
                        rv.setViewVisibility(slotId, View.GONE)
                    }
                }
            }
            return rv
        }

        private fun openEditorPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
            val intent =
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
            return PendingIntent.getActivity(
                context,
                appWidgetId * 100 + 98,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun hotspotPendingIntent(
            context: Context,
            appWidgetId: Int,
            slot: Int,
            action: TouchAction,
        ): PendingIntent {
            if (action.type == TouchActionType.OPEN_EDITOR && !action.haptic && action.chain.isEmpty()) {
                return openEditorPendingIntent(context, appWidgetId)
            }
            val intent =
                Intent(context, WidgetActionReceiver::class.java).apply {
                    this.action = WidgetActionReceiver.ACTION_HOTSPOT
                    putExtra(WidgetActionReceiver.EXTRA_WIDGET_ID, appWidgetId)
                    putExtra(WidgetActionReceiver.EXTRA_ACTION_TYPE, action.type.wire)
                    putExtra(WidgetActionReceiver.EXTRA_ACTION_TARGET, action.target)
                    putExtra(WidgetActionReceiver.EXTRA_ACTION_ARG, action.arg)
                    if (action.haptic) putExtra(WidgetActionReceiver.EXTRA_ACTION_HAPTIC, true)
                    if (action.intentData.isNotEmpty()) putExtra(WidgetActionReceiver.EXTRA_ACTION_DATA, action.intentData)
                    if (action.intentPackage.isNotEmpty()) putExtra(WidgetActionReceiver.EXTRA_ACTION_PKG, action.intentPackage)
                    if (action.intentClass.isNotEmpty()) putExtra(WidgetActionReceiver.EXTRA_ACTION_CLS, action.intentClass)
                    if (action.intentExtras.isNotEmpty()) {
                        val eo = org.json.JSONObject()
                        action.intentExtras.forEach { (k, v) -> eo.put(k, v) }
                        putExtra(WidgetActionReceiver.EXTRA_ACTION_EXTRAS, eo.toString())
                    }
                    if (action.chain.isNotEmpty()) {
                        val arr = org.json.JSONArray()
                        for (c in action.chain.take(4)) {
                            arr.put(dev.vulcanlauncher.alloy.model.WidgetCodec.encodeTouch(c))
                        }
                        putExtra(WidgetActionReceiver.EXTRA_ACTION_CHAIN, arr.toString())
                    }
                }
            return PendingIntent.getBroadcast(
                context,
                appWidgetId * 100 + slot,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

class VulcanWidget1x1 : BaseVulcanWidgetProvider()

class VulcanWidget2x2 : BaseVulcanWidgetProvider()

class VulcanWidget4x1 : BaseVulcanWidgetProvider()

class VulcanWidget4x2 : BaseVulcanWidgetProvider()

class VulcanWidget4x4 : BaseVulcanWidgetProvider()

class VulcanWidget5x2 : BaseVulcanWidgetProvider()
