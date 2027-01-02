package dev.vulcanlauncher.alloy.host

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.widget.RemoteViews
import dev.vulcanlauncher.alloy.R
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.data.BuiltinPresets
import dev.vulcanlauncher.alloy.data.OfflineTelemetry
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Android 15+ (API 35+) Generated Live Widget Previews publisher.
 *
 * Pushes crisp, live-rendered Skia [RemoteViews] previews for all 6 widget picker slots
 * (`HOME_SCREEN` and `KEYGUARD` lock screen / Android 16 Hub Mode) while strictly respecting
 * the OS ~2/hour rate limit via per-slot throttling and content-hash deduplication.
 */
object WidgetPreviewPublisher {
    private const val PREF_NAME = "alloy_preview_pub"
    private const val MIN_INTERVAL_MS = 35 * 60_000L
    private const val MAX_PREVIEW_BITMAP_BYTES = 360_000
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "vw-preview-pub").apply { isDaemon = true } }

    private data class SlotSpec(
        val cls: Class<out AppWidgetProvider>,
        val widthDp: Float,
        val heightDp: Float,
    )

    private val SLOTS =
        listOf(
            SlotSpec(VulcanWidget1x1::class.java, 92f, 92f),
            SlotSpec(VulcanWidget2x2::class.java, 168f, 168f),
            SlotSpec(VulcanWidget4x1::class.java, 320f, 84f),
            SlotSpec(VulcanWidget4x2::class.java, 320f, 164f),
            SlotSpec(VulcanWidget4x4::class.java, 320f, 320f),
            SlotSpec(VulcanWidget5x2::class.java, 380f, 164f),
        )

    fun publishIfDueAsync(context: Context, force: Boolean = false) {
        if (Build.VERSION.SDK_INT < 35) return
        val app = context.applicationContext
        executor.execute {
            runCatching { publishNow(app, force) }
        }
    }

    fun publishNow(context: Context, force: Boolean = false): Int {
        if (Build.VERSION.SDK_INT < 35) return 0
        val app = context.applicationContext
        val vApp = AlloyApp.of(app)
        val repo = vApp.repository
        val awm = AppWidgetManager.getInstance(app)
        val sp = app.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()

        val candidates =
            (repo.listPresets() + BuiltinPresets.ALL)
                .filter { it.kind == DocumentKind.WIDGET }
        if (candidates.isEmpty()) return 0

        val due =
            SLOTS.mapNotNull { slot ->
                val key = slot.cls.simpleName
                val lastMs = sp.getLong("ts_$key", 0L)
                if (!force && now - lastMs < MIN_INTERVAL_MS) return@mapNotNull null
                val doc = pickBestPresetForSlot(candidates, slot.widthDp, slot.heightDp)
                val sig = "${doc.id}:${doc.name}:${slot.widthDp.toInt()}x${slot.heightDp.toInt()}"
                if (!force && sp.getString("sig_$key", "") == sig && now - lastMs < 6 * 60 * 60_000L) return@mapNotNull null
                Triple(slot, doc, sig)
            }
        if (due.isEmpty()) return 0

        val depFlags = due.fold(0) { acc, (_, doc, _) -> acc or FormulaAnalyzer.analyze(doc).flags }
        val ctx = OfflineTelemetry.collect(app, repo, vApp.networkStore, depFlags = depFlags)
        var published = 0
        val categories = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN or AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD

        for ((slot, doc, sig) in due) {
            val key = slot.cls.simpleName
            val rv = renderPreviewRemoteViews(app, doc, ctx, slot.widthDp, slot.heightDp)
            val component = ComponentName(app, slot.cls)
            val ok =
                runCatching {
                    awm.setWidgetPreview(component, categories, rv)
                }.getOrDefault(false)
            if (ok) {
                sp.edit().putLong("ts_$key", now).putString("sig_$key", sig).apply()
                published++
            }
        }
        return published
    }

    internal fun pickBestPresetForSlot(
        candidates: List<WidgetDocument>,
        targetW: Float,
        targetH: Float,
    ): WidgetDocument {
        val targetAspect = (targetW / targetH.coerceAtLeast(1f)).coerceIn(0.25f, 5f)
        return candidates.minByOrNull { doc ->
            val aspect = (doc.designWidthDp / doc.designHeightDp.coerceAtLeast(1f)).coerceIn(0.25f, 5f)
            val areaDiff = abs((doc.designWidthDp * doc.designHeightDp) - (targetW * targetH)) / 100_000f
            abs(aspect - targetAspect) * 2.5f + areaDiff
        } ?: candidates.first()
    }

    private fun renderPreviewRemoteViews(
        context: Context,
        doc: WidgetDocument,
        ctx: dev.vulcanlauncher.alloy.formula.FormulaContext,
        widthDp: Float,
        heightDp: Float,
    ): RemoteViews {
        val vApp = AlloyApp.of(context)
        val repo = vApp.repository
        // Compute a density that guarantees the preview bitmap fits safely inside Binder inline limits
        // (setWidgetPreview stores RemoteViews directly inside AppWidgetService).
        val baseDensity = context.resources.displayMetrics.density.coerceIn(1f, 2f)
        val rawBytes = widthDp * baseDensity * heightDp * baseDensity * 4f
        val safeDensity =
            if (rawBytes > MAX_PREVIEW_BITMAP_BYTES) {
                (baseDensity * kotlin.math.sqrt(MAX_PREVIEW_BITMAP_BYTES / rawBytes)).coerceAtLeast(0.75f)
            } else {
                baseDensity
            }
        val rendered =
            CanvasRenderer.renderToBitmap(
                doc = doc,
                ctx = ctx,
                widthDp = widthDp,
                heightDp = heightDp,
                density = safeDensity,
                imageResolver = { key -> repo.loadAssetBitmap(key, net = vApp.networkStore) },
                fontResolver = { key -> repo.loadCustomFont(key) },
            )
        val bmp: Bitmap = rendered.bitmap
        return RemoteViews(context.packageName, R.layout.widget_root).apply {
            setImageViewBitmap(R.id.widget_image, bmp)
            setContentDescription(R.id.widget_image, doc.name)
        }
    }
}
