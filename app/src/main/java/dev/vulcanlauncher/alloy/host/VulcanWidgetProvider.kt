package dev.vulcanlauncher.alloy.host

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.LIVE_PAGER_SLOTS
import dev.vulcanlauncher.alloy.model.PagerPartialUpdate
import dev.vulcanlauncher.alloy.model.PagerTransition
import dev.vulcanlauncher.alloy.model.TextAlignMode
import dev.vulcanlauncher.alloy.model.TouchAction
import dev.vulcanlauncher.alloy.model.TouchActionType
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetSizeDp
import dev.vulcanlauncher.alloy.model.WidgetSizeResolver
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.ui.MainActivity
import kotlin.math.roundToInt

/** Base AppWidgetProvider supporting multi-size DPI rendering, Binder-safe PNG URIs, and API 31+ exact touch zones. */
abstract class BaseVulcanWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // Rendering + Binder work is dispatched off the main thread to avoid ANRs.
        val pending = runCatching { goAsync() }.getOrNull()
        WidgetUpdateCoordinator.ensureStarted(context)
        WidgetUpdateCoordinator.syncWorkSchedule(context)
        WidgetUpdateCoordinator.pushWidgets(context, appWidgetIds, onComplete = { pending?.finish() })
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pending = runCatching { goAsync() }.getOrNull()
        val resolved = resolveOptionsCurrentSize(context, newOptions, fallbackW = 0f, fallbackH = 0f)
        WidgetUpdateCoordinator.updateSizeAndPush(
            context,
            appWidgetId,
            resolved?.widthDp ?: 0f,
            resolved?.heightDp ?: 0f,
            onComplete = { pending?.finish() },
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val repo = AlloyApp.of(context).repository
        for (id in appWidgetIds) {
            repo.deletePlacedWidget(id)
            WidgetImageProvider.deleteRendersForWidget(context, id)
        }
        FlowRunner.forget(context, appWidgetIds)
        WidgetUpdateCoordinator.syncWorkSchedule(context)
    }

    companion object {
        private val HOTSPOT_IDS =
            intArrayOf(
                R.id.hotspot_0, R.id.hotspot_1, R.id.hotspot_2, R.id.hotspot_3,
                R.id.hotspot_4, R.id.hotspot_5, R.id.hotspot_6, R.id.hotspot_7,
                R.id.hotspot_8, R.id.hotspot_9, R.id.hotspot_10, R.id.hotspot_11,
                R.id.hotspot_12, R.id.hotspot_13, R.id.hotspot_14, R.id.hotspot_15,
                R.id.hotspot_16, R.id.hotspot_17, R.id.hotspot_18, R.id.hotspot_19,
                R.id.hotspot_20, R.id.hotspot_21, R.id.hotspot_22, R.id.hotspot_23,
            )

        private val LIVE_CLOCK_IDS = intArrayOf(R.id.live_clock_0, R.id.live_clock_1)
        private val LIVE_CHRONO_IDS = intArrayOf(R.id.live_chrono_0, R.id.live_chrono_1)
        private val PAGER_SLOT_ALL_IDS =
            arrayOf(
                intArrayOf(
                    R.id.live_pager_0_auto_fade, R.id.live_pager_0_auto_slide, R.id.live_pager_0_auto_flip,
                    R.id.live_pager_0_manual_fade, R.id.live_pager_0_manual_slide, R.id.live_pager_0_manual_flip,
                ),
                intArrayOf(
                    R.id.live_pager_1_auto_fade, R.id.live_pager_1_auto_slide, R.id.live_pager_1_auto_flip,
                    R.id.live_pager_1_manual_fade, R.id.live_pager_1_manual_slide, R.id.live_pager_1_manual_flip,
                ),
            )
        private val LIVE_LIST_IDS = intArrayOf(R.id.live_list_0, R.id.live_list_1)

        private fun pagerFlipperViewId(slot: Int, autoStart: Boolean, transition: PagerTransition): Int? {
            if (slot !in PAGER_SLOT_ALL_IDS.indices) return null
            val offset =
                (if (autoStart) 0 else 3) +
                    when (transition) {
                        PagerTransition.FADE -> 0
                        PagerTransition.SLIDE -> 1
                        PagerTransition.FLIP -> 2
                    }
            return PAGER_SLOT_ALL_IDS[slot][offset]
        }

        // Page a pager was on before a tap, keyed by widget id and slot, read while the tap's redraw is built.
        private val pagerAnimFrom = java.util.concurrent.ConcurrentHashMap<Long, Int>()
        private val widgetLocks = java.util.concurrent.ConcurrentHashMap<Int, Any>()

        private fun pagerAnimKey(appWidgetId: Int, slot: Int): Long = appWidgetId.toLong() * 16 + slot

        /**
         * Animates tapped pagers to their new page. A partial update cannot do this: the launcher drops
         * partial actions on widgets built from a size map (seen on Android 15), so this is a full redraw
         * that shows the old page first and then the new one, which the ViewFlipper animates.
         */
        @RequiresApi(31)
        fun pushPartialPagerUpdates(
            context: Context,
            appWidgetId: Int,
            updates: List<PagerPartialUpdate>,
            awm: AppWidgetManager = AppWidgetManager.getInstance(context),
        ) {
            if (updates.isEmpty()) return
            for (u in updates) pagerAnimFrom[pagerAnimKey(appWidgetId, u.slot)] = u.fromPage
            try {
                pushWidget(context, appWidgetId, awm)
            } finally {
                for (u in updates) pagerAnimFrom.remove(pagerAnimKey(appWidgetId, u.slot))
            }
        }

        /** Resolves the orientation-appropriate widget size in dp from [options], or null when [options] has no bounds. */
        fun resolveOptionsCurrentSize(
            context: Context,
            options: Bundle?,
            fallbackW: Float,
            fallbackH: Float,
        ): WidgetSizeDp? {
            if (options == null) return null
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val optSizes =
                if (Build.VERSION.SDK_INT >= 31) {
                    @Suppress("DEPRECATION")
                    options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                        .orEmpty()
                        .map { WidgetSizeDp(it.width, it.height) }
                } else {
                    emptyList()
                }
            if (optSizes.none { it.widthDp > 20f && it.heightDp > 20f } &&
                minW <= 20 && maxW <= 20 && minH <= 20 && maxH <= 20
            ) {
                return null
            }
            val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            return WidgetSizeResolver.resolveCurrentSize(
                minW = minW,
                maxW = maxW,
                minH = minH,
                maxH = maxH,
                optionSizes = optSizes,
                isLandscape = isLandscape,
                fallbackW = fallbackW,
                fallbackH = fallbackH,
            )
        }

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
            fireFlows: Boolean = true,
        ) {
            val lock = widgetLocks.getOrPut(appWidgetId) { Any() }
            try {
                synchronized(lock) {
                    pushWidgetLocked(context, appWidgetId, awm, sharedCtx, fireFlows)
                }
            } catch (t: Exception) {
                android.util.Log.e("AlloyWidget", "pushWidget failed for $appWidgetId", t)
            }
        }

        private fun pushWidgetLocked(
            context: Context,
            appWidgetId: Int,
            awm: AppWidgetManager,
            sharedCtx: FormulaContext?,
            fireFlows: Boolean,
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
            // Shared scene vars: load persisted values once, then seed scene-scoped global defaults
            // without clobbering values other surfaces already set.
            SceneBus.initPersistence(context)
            SceneBus.seedSceneVarDefaults(binding.document.globals)

            val ctx = sharedCtx ?: OfflineTelemetry.collect(context, repo, app.networkStore)
            FlowRunner.run(context, appWidgetId, binding.document, ctx, fireFlows)
            val pagerPages = repo.loadPagerPages(appWidgetId)
            val options = runCatching { awm.getAppWidgetOptions(appWidgetId) }.getOrNull()
            val density = context.resources.displayMetrics.density.coerceIn(1f, 4f)

            if (Build.VERSION.SDK_INT >= 31) {
                @Suppress("DEPRECATION")
                val reportedSizes =
                    options?.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                        ?.filter { it.width > 20f && it.height > 20f }
                val variantSizes: List<SizeF> =
                    if (!reportedSizes.isNullOrEmpty()) {
                        reportedSizes
                    } else if (options != null) {
                        WidgetSizeResolver.resolveSynthesizedBoundsVariants(
                            minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                            maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0),
                            minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                            maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0),
                        ).map { SizeF(it.widthDp, it.heightDp) }
                    } else {
                        emptyList()
                    }
                if (variantSizes.isNotEmpty()) {
                    // RemoteViews(map) rejects more than 16 entries; cap to stay within that limit.
                    val safeSizes =
                        if (variantSizes.size > WidgetSizeResolver.MAX_SIZE_VARIANTS) {
                            variantSizes.take(WidgetSizeResolver.MAX_SIZE_VARIANTS)
                        } else {
                            variantSizes
                        }
                    // All size variants share one Binder transaction, so divide the inline
                    // bitmap budget by the variant count to never overflow the 1 MB limit.
                    val perSizeBudget = WidgetBinderBudget.perSizeBudget(sizeCount = safeSizes.size)
                    val map = LinkedHashMap<SizeF, RemoteViews>(safeSizes.size)
                    // Sizes that round to the same dp share one render: a second render under the same key deletes the
                    // first one's PNG (WidgetImageProvider.putRender), and a launcher that picks that size shows nothing.
                    // Android 17's Pixel launcher sends 373.7x202.3 and 373.7x201.9.
                    val bySizeKey = HashMap<String, RemoteViews>()
                    for (sz in safeSizes) {
                        val clamped = WidgetSizeResolver.clampSize(sz.width, sz.height)
                        val w = clamped.widthDp
                        val h = clamped.heightDp
                        val built = bySizeKey.getOrPut("${w.roundToInt()}x${h.roundToInt()}") {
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
                                pagerPages = pagerPages,
                                inlineBudgetBytes = perSizeBudget,
                            )
                        }
                        // RemoteViews(map) sets each entry's ideal size, so every size needs its own instance.
                        map[sz] = RemoteViews(built)
                    }
                    awm.updateAppWidget(appWidgetId, RemoteViews(map))
                    return
                }
            }

            val currentSize = resolveOptionsCurrentSize(context, options, binding.widthDp, binding.heightDp)
            val wDp = currentSize?.widthDp ?: binding.widthDp
            val hDp = currentSize?.heightDp ?: binding.heightDp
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
                    pagerPages = pagerPages,
                    inlineBudgetBytes = WidgetBinderBudget.TOTAL_INLINE_BYTES,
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
            pagerPages: Map<Int, Int> = emptyMap(),
            inlineBudgetBytes: Int = WidgetBinderBudget.TOTAL_INLINE_BYTES,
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
                    extractLiveOverlays = Build.VERSION.SDK_INT >= 31,
                    pagerPages = pagerPages,
                )
            bdBmp?.recycle()

            val autoPagerSig =
                rendered.livePagers.filter { it.autoStart }.joinToString(",") { "${it.slotIndex}:${it.transition}:${it.intervalMs}" }
            val rootLayout = if (repo.pagerLayoutAlt(appWidgetId, autoPagerSig)) R.layout.widget_root_alt else R.layout.widget_root
            val rv = RemoteViews(context.packageName, rootLayout)
            val sizeKey = "${widthDp.roundToInt()}x${heightDp.roundToInt()}"
            val top = rendered.topBitmap
            // Main + top bitmaps share one Binder transaction, so they share the inline budget.
            val inline =
                WidgetBinderBudget.fitsInline(
                    WidgetBinderBudget.aggregateBytes(
                        rendered.bitmap.allocationByteCount.toLong(),
                        top?.allocationByteCount?.toLong() ?: 0L,
                    ),
                    inlineBudgetBytes,
                )
            if (inline) {
                rv.setImageViewBitmap(R.id.widget_image, rendered.bitmap)
            } else {
                val uri = WidgetImageProvider.putRender(context, appWidgetId, sizeKey, rendered.bitmap)
                rv.setImageViewUri(R.id.widget_image, uri)
            }
            rv.setContentDescription(R.id.widget_image, doc.name)
            if (Build.VERSION.SDK_INT >= 31) {
                if (top == null) {
                    rv.setViewVisibility(R.id.widget_image_top, View.GONE)
                    WidgetImageProvider.deleteRendersWithKeyPrefix(context, appWidgetId, "${sizeKey}top", emptySet())
                } else {
                    rv.setViewVisibility(R.id.widget_image_top, View.VISIBLE)
                    if (inline) {
                        rv.setImageViewBitmap(R.id.widget_image_top, top)
                    } else {
                        rv.setImageViewUri(R.id.widget_image_top, WidgetImageProvider.putRender(context, appWidgetId, "${sizeKey}top", top))
                    }
                }
            }

            // Root tap action (also serves as API 26-30 fallback; if rootTouch is default on API <31, promote a pager tap)
            val effectiveRootTouch =
                if (Build.VERSION.SDK_INT < 31 &&
                    (doc.rootTouch.type == TouchActionType.NONE || doc.rootTouch.type == TouchActionType.OPEN_EDITOR)
                ) {
                    rendered.touchZones.firstOrNull { it.touch.type == TouchActionType.PAGER }?.touch ?: doc.rootTouch
                } else {
                    doc.rootTouch
                }
            if (effectiveRootTouch.type != TouchActionType.NONE) {
                rv.setOnClickPendingIntent(
                    R.id.widget_root,
                    hotspotPendingIntent(context, appWidgetId, slot = 99, action = effectiveRootTouch),
                )
            }

            // API 31+: position live launcher-driven views + up to 24 exact dp touch hotspots!
            if (Build.VERSION.SDK_INT >= 31) {
                bindLiveOverlaysApi31(context, rv, appWidgetId, sizeKey, density, rendered)

                val zones = rendered.touchZones.take(HOTSPOT_IDS.size)
                for (i in HOTSPOT_IDS.indices) {
                    val slotId = HOTSPOT_IDS[i]
                    if (i < zones.size) {
                        val z = zones[i]
                        positionOverlay(rv, slotId, z.rectDp, minSizeDp = 24f)
                        rv.setContentDescription(slotId, z.touch.label.ifEmpty { z.name })
                        rv.setOnClickPendingIntent(slotId, hotspotPendingIntent(context, appWidgetId, i, z.touch))
                    } else {
                        rv.setViewVisibility(slotId, View.GONE)
                    }
                }
            }
            return rv
        }

        @RequiresApi(31)
        private fun positionOverlay(rv: RemoteViews, viewId: Int, rectDp: RectF, minSizeDp: Float = 8f) {
            val left = rectDp.left.coerceAtLeast(0f)
            val top = rectDp.top.coerceAtLeast(0f)
            val w = rectDp.width().coerceAtLeast(minSizeDp)
            val h = rectDp.height().coerceAtLeast(minSizeDp)
            rv.setViewVisibility(viewId, View.VISIBLE)
            rv.setViewLayoutMargin(viewId, RemoteViews.MARGIN_LEFT, left, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutMargin(viewId, RemoteViews.MARGIN_TOP, top, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutWidth(viewId, w, TypedValue.COMPLEX_UNIT_DIP)
            rv.setViewLayoutHeight(viewId, h, TypedValue.COMPLEX_UNIT_DIP)
        }

        @RequiresApi(31)
        private fun bindLiveOverlaysApi31(
            context: Context,
            rv: RemoteViews,
            appWidgetId: Int,
            sizeKey: String,
            density: Float,
            rendered: dev.vulcanlauncher.alloy.render.RenderResult,
        ) {
            val densityDpi = context.resources.displayMetrics.densityDpi

            // 1a. Live AnalogClocks (dial in widget_image; hands rendered per-layer and ticked by launcher)
            // Clock-hand bitmaps go through WidgetImageProvider URIs, never inline Binder:
            // Icon.createWithBitmap would bypass the 1 MB budget and can overflow the transaction.
            for (i in LIVE_CLOCK_IDS.indices) {
                val slotId = LIVE_CLOCK_IDS[i]
                if (i < rendered.liveClocks.size) {
                    val ck = rendered.liveClocks[i]
                    positionOverlay(rv, slotId, ck.rectDp, minSizeDp = 24f)
                    val hands = CanvasRenderer.renderClockHandBitmaps(ck, density, densityDpi)
                    val handKeyPrefix = "${sizeKey}c${i}"
                    rv.setIcon(slotId, "setDial", Icon.createWithResource(context, R.drawable.analog_clock_empty_dial))
                    val hourUri = WidgetImageProvider.putRender(context, appWidgetId, "${handKeyPrefix}h", hands.hourHand)
                    hands.hourHand.recycle()
                    rv.setIcon(slotId, "setHourHand", Icon.createWithContentUri(hourUri))
                    val minuteUri = WidgetImageProvider.putRender(context, appWidgetId, "${handKeyPrefix}m", hands.minuteHand)
                    hands.minuteHand.recycle()
                    rv.setIcon(slotId, "setMinuteHand", Icon.createWithContentUri(minuteUri))
                    if (hands.secondHand != null) {
                        val secondUri = WidgetImageProvider.putRender(context, appWidgetId, "${handKeyPrefix}s", hands.secondHand)
                        hands.secondHand.recycle()
                        rv.setIcon(slotId, "setSecondHand", Icon.createWithContentUri(secondUri))
                    } else {
                        rv.setIcon(slotId, "setSecondHand", null)
                    }
                    rv.setString(slotId, "setTimeZone", ck.timezoneId)
                    rv.setContentDescription(slotId, ck.name)
                } else {
                    rv.setViewVisibility(slotId, View.GONE)
                    // Prune stale clock-hand render cache files when no analog clock occupies this slot.
                    WidgetImageProvider.deleteRendersWithKeyPrefix(context, appWidgetId, "${sizeKey}c${i}", emptySet())
                }
            }

            // 1b. Live Chronometer digital timers (zero wakeups; countdown synced via elapsedRealtime)
            for (i in LIVE_CHRONO_IDS.indices) {
                val slotId = LIVE_CHRONO_IDS[i]
                if (i < rendered.liveChronometers.size) {
                    val ch = rendered.liveChronometers[i]
                    positionOverlay(rv, slotId, ch.rectDp, minSizeDp = 12f)
                    val hGravity =
                        when (ch.align) {
                            TextAlignMode.CENTER -> Gravity.CENTER_HORIZONTAL
                            TextAlignMode.RIGHT -> Gravity.END
                            TextAlignMode.LEFT -> Gravity.START
                        }
                    rv.setTextColor(slotId, ch.textColorInt)
                    rv.setTextViewTextSize(slotId, TypedValue.COMPLEX_UNIT_DIP, ch.textSizeDp)
                    rv.setInt(slotId, "setGravity", Gravity.CENTER_VERTICAL or hGravity)
                    rv.setFloat(slotId, "setLetterSpacing", ch.letterSpacing)
                    rv.setChronometerCountDown(slotId, ch.countDown)
                    if (ch.format != null) rv.setString(slotId, "setFormat", ch.format)
                    rv.setChronometer(slotId, SystemClock.elapsedRealtime() + ch.remainingMs, ch.format, ch.running)
                    rv.setContentDescription(slotId, ch.name)
                } else {
                    rv.setViewVisibility(slotId, View.GONE)
                }
            }

            // 2. Auto/manual ViewFlipper pagers with fade/slide/flip transitions (autoStart & anims set in XML)
            val pagersBySlot = rendered.livePagers.associateBy { it.slotIndex }
            for (i in 0 until LIVE_PAGER_SLOTS) {
                val pager = pagersBySlot[i]
                val activeId = pager?.let { pagerFlipperViewId(i, it.autoStart, it.transition) }
                val keyPrefix = "${sizeKey}p${i}i"
                for (candidateId in PAGER_SLOT_ALL_IDS[i]) {
                    rv.removeAllViews(candidateId)
                    if (candidateId != activeId) rv.setViewVisibility(candidateId, View.GONE)
                }
                if (pager != null && activeId != null) {
                    positionOverlay(rv, activeId, pager.rectDp, minSizeDp = 12f)
                    if (pager.autoStart) rv.setInt(activeId, "setFlipInterval", pager.intervalMs)
                    val keepKeys = HashSet<String>(pager.pages.size)
                    for (page in pager.pages) {
                        val key = "${keyPrefix}${page.index}"
                        keepKeys += key
                        val uri = WidgetImageProvider.putRender(context, appWidgetId, key, page.bitmap)
                        page.bitmap.recycle()
                        val pageRv = RemoteViews(context.packageName, R.layout.widget_pager_page)
                        pageRv.setImageViewUri(R.id.widget_pager_page_image, uri)
                        pageRv.setContentDescription(R.id.widget_pager_page_image, page.label)
                        if (page.touch.type != TouchActionType.NONE) {
                            pageRv.setOnClickPendingIntent(
                                R.id.widget_pager_page_root,
                                hotspotPendingIntent(context, appWidgetId, slot = 60 + i * 8 + page.index, action = page.touch),
                            )
                        }
                        rv.addView(activeId, pageRv)
                    }
                    // Restores saved page without animating (animateFirstView="false") and primes mFirstTime=false so the first tap animates.
                    val lastPage = (pager.pages.size - 1).coerceAtLeast(0)
                    val fromPage = pagerAnimFrom[pagerAnimKey(appWidgetId, i)]
                    // A redraw rebuilds the flipper, so an auto pager resumes from the page the clock says it is on
                    // instead of restarting at its first page on every tick or tap elsewhere in the widget.
                    val shownPage =
                        if (pager.autoStart && fromPage == null && pager.intervalMs > 0) {
                            ((System.currentTimeMillis() / pager.intervalMs) % (lastPage + 1)).toInt()
                        } else {
                            pager.currentPage.coerceIn(0, lastPage)
                        }
                    if (fromPage != null && fromPage in 0..lastPage && fromPage != shownPage) rv.setDisplayedChild(activeId, fromPage)
                    rv.setDisplayedChild(activeId, shownPage)
                    WidgetImageProvider.deleteRendersWithKeyPrefix(context, appWidgetId, keyPrefix, keepKeys)
                } else {
                    WidgetImageProvider.deleteRendersWithKeyPrefix(context, appWidgetId, keyPrefix, emptySet())
                }
            }

            // 3. Scrollable RepeatLayer ListViews via RemoteCollectionItems + Binder-safe WidgetImageProvider URIs
            for (i in LIVE_LIST_IDS.indices) {
                val slotId = LIVE_LIST_IDS[i]
                val keyPrefix = "${sizeKey}l${i}r"
                if (i < rendered.liveLists.size) {
                    val list = rendered.liveLists[i]
                    positionOverlay(rv, slotId, list.rectDp, minSizeDp = 16f)
                    val templateIntent =
                        Intent(context, WidgetActionReceiver::class.java).apply {
                            action = WidgetActionReceiver.ACTION_HOTSPOT
                            putExtra(WidgetActionReceiver.EXTRA_WIDGET_ID, appWidgetId)
                        }
                    val templatePi =
                        PendingIntent.getBroadcast(
                            context,
                            appWidgetId * 100 + 80 + i,
                            templateIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                        )
                    rv.setPendingIntentTemplate(slotId, templatePi)
                    val itemsBuilder =
                        RemoteViews.RemoteCollectionItems.Builder()
                            .setHasStableIds(true)
                            .setViewTypeCount(1)
                    val keepKeys = HashSet<String>(list.rows.size)
                    for (row in list.rows) {
                        val key = "${keyPrefix}${row.index}"
                        keepKeys += key
                        val uri = WidgetImageProvider.putRender(context, appWidgetId, key, row.bitmap)
                        row.bitmap.recycle()
                        val rowRv = RemoteViews(context.packageName, R.layout.widget_list_row)
                        rowRv.setImageViewUri(R.id.widget_list_row_image, uri)
                        rowRv.setViewLayoutWidth(R.id.widget_list_row_image, row.widthDp, TypedValue.COMPLEX_UNIT_DIP)
                        rowRv.setViewLayoutHeight(R.id.widget_list_row_image, row.heightDp, TypedValue.COMPLEX_UNIT_DIP)
                        rowRv.setContentDescription(R.id.widget_list_row_image, row.label)
                        if (row.touch.type != TouchActionType.NONE) {
                            rowRv.setOnClickFillInIntent(R.id.widget_list_row_root, actionFillInIntent(row.touch))
                        }
                        itemsBuilder.addItem(row.index.toLong(), rowRv)
                    }
                    rv.setRemoteAdapter(slotId, itemsBuilder.build())
                    WidgetImageProvider.deleteRendersWithKeyPrefix(context, appWidgetId, keyPrefix, keepKeys)
                } else {
                    rv.setViewVisibility(slotId, View.GONE)
                    WidgetImageProvider.deleteRendersWithKeyPrefix(context, appWidgetId, keyPrefix, emptySet())
                }
            }
        }

        // Single encoder for a tap action's extras, shared by hotspots and list-row fill-in intents.
        internal fun actionFillInIntent(action: TouchAction): Intent =
            Intent().apply {
                putExtra(WidgetActionReceiver.EXTRA_ACTION_TYPE, action.type.wire)
                putExtra(WidgetActionReceiver.EXTRA_ACTION_TARGET, action.target)
                putExtra(WidgetActionReceiver.EXTRA_ACTION_ARG, action.arg)
                if (action.condition.isNotEmpty()) putExtra(WidgetActionReceiver.EXTRA_ACTION_IF, action.condition)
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
            if (action.type == TouchActionType.OPEN_EDITOR && !action.haptic && action.chain.isEmpty() && action.condition.isEmpty()) {
                return openEditorPendingIntent(context, appWidgetId)
            }
            val intent =
                actionFillInIntent(action).apply {
                    setClass(context, WidgetActionReceiver::class.java)
                    this.action = WidgetActionReceiver.ACTION_HOTSPOT
                    putExtra(WidgetActionReceiver.EXTRA_WIDGET_ID, appWidgetId)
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
