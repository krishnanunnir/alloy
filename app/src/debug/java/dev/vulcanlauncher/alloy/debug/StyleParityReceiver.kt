package dev.vulcanlauncher.alloy.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.IconStyle
import dev.vulcanlauncher.alloy.render.StyleIconPainter
import dev.vulcanlauncher.alloy.render.ThemeRenderer
import java.io.File
import org.json.JSONObject

/**
 * Debug-only harness for scripts/style-parity-device.mjs. Reads `files/parity/job.json` from the app's external files
 * (pushed by adb; nothing is fetched), draws each case to `files/parity/out/<n>.png`, times the live icon path and
 * writes `files/parity/out/done.json`.
 */
class StyleParityReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        Thread {
            val root = File(app.filesDir, "parity")
            val out = File(root, "out").apply { deleteRecursively(); mkdirs() }
            val report = JSONObject()
            runCatching { run(app, JSONObject(File(root, "job.json").readText()), out, report) }
                .onFailure { report.put("error", it.stackTraceToString()) }
            File(out, "done.json").writeText(report.toString(1))
        }.start()
    }

    private fun run(context: Context, job: JSONObject, out: File, report: JSONObject) {
        val glyphs = job.getJSONObject("glyphs")
        val styles = job.getJSONObject("styles")
        val cases = job.getJSONArray("cases")
        for (n in 0 until cases.length()) {
            // [style, glyph, accent, radius, weight, size]
            val c = cases.getJSONArray(n)
            val style = requireNotNull(IconStyle.parse(styles.getJSONObject(c.getString(0)).toString())) { "style ${c.getString(0)} refused" }
            val json = glyphs.getJSONObject(c.getString(1))
            val size = c.getInt(5)
            val n0 = minOf(size, ThemeRenderer.STYLE_PX)
            var bmp = Bitmap.createBitmap(n0, n0, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp).apply { scale(n0 / 108f, n0 / 108f) }
            StyleIconPainter(style, json, ThemeRenderer.parseGlyph(json), 0xff000000.toInt() or c.getString(2).substring(1).toInt(16),
                c.getDouble(3).toFloat(), c.getDouble(4).toFloat()).draw(canvas)
            if (size > n0) bmp = Bitmap.createScaledBitmap(bmp, size, size, true)
            File(out, "$n.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // Timing of the live path (ThemeRenderer.icon): the first icon of a style is cold, the rest warm; hits are cache lookups.
        val timing = job.optJSONObject("timing") ?: return
        val ids = timing.getJSONArray("glyphs")
        val px = timing.getInt("px")
        val result = JSONObject()
        ThemeRenderer.icon(context, AlloyTheme(), ids.getString(0), px) // opens the glyph pack, so the first style's cold time is the style's own
        val cache = LruCache<String, Bitmap>(8 * 1024 * 1024)
        for (name in styles.keys()) {
            val styleJson = styles.getJSONObject(name).toString()
            // Measure with appColors=true (accent churn across real apps) and appColors=false (shared accent), plus export (432px).
            ThemeRenderer.clearCaches()
            val tChurn = AlloyTheme(iconStyle = styleJson, appColors = true)
            val ms = mutableListOf<Double>()
            val hits = mutableListOf<Double>()
            var cacheDiffBytes = 0
            for (i in 0 until ids.length()) {
                val id = ids.getString(i)
                val start = System.nanoTime()
                val b = ThemeRenderer.icon(context, tChurn, id, px) ?: continue
                ms += (System.nanoTime() - start) / 1e6
                // Verify cached vs uncached exact byte parity on first 5 icons.
                if (i < 5) {
                    val unc = ThemeRenderer.icon(context, tChurn, id, px, useCache = false)
                    if (unc == null || !b.sameAs(unc)) cacheDiffBytes++
                    unc?.recycle()
                }
                val key = "$id|$px|${tChurn.iconStyle}"
                cache.put(key, b)
                val h = System.nanoTime()
                cache.get(key)
                hits += (System.nanoTime() - h) / 1e6
            }
            val warm = ms.drop(1).sorted()
            val surfaceBytes = dev.vulcanlauncher.alloy.render.StyleSurfaceCache.shared.sizeBytes()
            // Also measure shared-accent warm (appColors=false, variation=0) over 20 icons.
            ThemeRenderer.clearCaches()
            val tSame = AlloyTheme(iconStyle = styleJson, appColors = false, variation = 0)
            val sameMs = mutableListOf<Double>()
            for (i in 0 until minOf(20, ids.length())) {
                val id = ids.getString(i)
                val start = System.nanoTime()
                val b = ThemeRenderer.icon(context, tSame, id, px) ?: continue
                sameMs += (System.nanoTime() - start) / 1e6
                b.recycle()
            }
            val sameWarm = sameMs.drop(1).sorted()
            // Export (432px) warm p50 over 5 icons.
            val expMs = mutableListOf<Double>()
            for (i in 0 until minOf(5, ids.length())) {
                val id = ids.getString(i)
                val start = System.nanoTime()
                val b = ThemeRenderer.icon(context, tChurn, id, 432) ?: continue
                expMs += (System.nanoTime() - start) / 1e6
                b.recycle()
            }
            result.put(name, JSONObject()
                .put("cold", ms.firstOrNull())
                .put("warmP50", warm.getOrNull(warm.size / 2)).put("warmP95", warm.getOrNull((warm.size * 95) / 100))
                .put("sameAccentWarmP50", sameWarm.getOrNull(sameWarm.size / 2))
                .put("export432P50", expMs.sorted().getOrNull(expMs.size / 2))
                .put("hitP50", hits.sorted().getOrNull(hits.size / 2))
                .put("cacheDiffIcons", cacheDiffBytes)
                .put("surfaceCacheBytes", surfaceBytes)
                .put("count", ms.size))
        }
        report.put("timing", result)
    }
}
