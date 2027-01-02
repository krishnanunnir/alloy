package dev.vulcanlauncher.alloy.ui

import android.animation.ValueAnimator
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.render.CanvasRenderer
import dev.vulcanlauncher.alloy.render.RenderResult
import dev.vulcanlauncher.alloy.ui.theme.Soft
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val WALL_NAMES = listOf("Stillwater", "Petal press", "Silk dunes")
internal val CLOCK_NAMES = listOf("Almanac", "Day card", "Bold")

internal fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

internal fun hex(s: String?): Color = runCatching { Color(android.graphics.Color.parseColor(s)) }.getOrDefault(Soft)

internal fun paletteDots(name: String, n: Int = 3): List<Color> = ThemeCodec.palettes[name].orEmpty().take(n).map(::hex)

internal fun docAspect(doc: WidgetDocument) = doc.designWidthDp / doc.designHeightDp.coerceAtLeast(1f)

/** Grid columns a widget takes on a 4-wide Home row, from its design width. */
internal fun cellSpan(doc: WidgetDocument): Int = (doc.designWidthDp / 84f).roundToInt().coerceIn(1, 4)

/** The glyphs a preview shows: the user's own apps first, then samples. */
internal fun previewGlyphs(apps: List<ThemedApp>): List<String> =
    (apps.map { it.glyph } + listOf("instagram", "spotify", "gmail", "github", "google_phone", "google_messages", "firefox", "telegram")).distinct().take(8)

/** What a widget shows, in a couple of plain words ("clock", "weather"). */
internal fun features(doc: WidgetDocument): List<String> {
    val d = FormulaAnalyzer.analyze(doc)
    return buildList {
        if (d.needsTime) add("clock")
        if (d.needsWeather) add("weather")
        if (d.needsMedia) add("music")
        if (d.needsCalendar) add("calendar")
        if (d.needsBattery) add("battery")
        if (d.needsAqi) add("air quality")
        if (d.apiNames.isNotEmpty() || d.rssUrls.isNotEmpty() || d.jsonUrls.isNotEmpty()) add("web data")
    }.take(2)
}

/** "4×2 · Clock and weather" */
internal fun sizeLine(doc: WidgetDocument, grid: String = gridLabel(doc)): String {
    val f = features(doc).joinToString(" and ").replaceFirstChar { it.uppercase() }
    return listOf(grid, f).filter { it.isNotEmpty() }.joinToString(" · ")
}

/**
 * The cells a widget on Home sits in: the slot it was pinned through (VulcanWidget4x2 is 4×2). Its size in dp can't
 * tell, since each launcher sizes its cells differently: Pixel's 2-row slot reports ~240dp, which reads as "×3".
 * shortcut: shows the slot, not a later resize on Home; upgrade if launchers ever report cell spans.
 */
@Composable
internal fun placedGridLabel(doc: WidgetDocument, appWidgetId: Int?): String {
    val ctx = LocalContext.current
    return remember(doc, appWidgetId) {
        val info = appWidgetId?.let { AppWidgetManager.getInstance(ctx).getAppWidgetInfo(it) }
        if (Build.VERSION.SDK_INT >= 31 && info != null && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            "${info.targetCellWidth}×${info.targetCellHeight}"
        } else {
            gridLabel(doc)
        }
    }
}

/** A widget's render plus its dominant colour for the field around it. */
internal class Rendered(val result: RenderResult, val dominant: Int)

// One dominant colour per widget version + colour-affecting context, so clock ticks don't recompute it.
private val looks = LruCache<String, Int>(48)

private fun dominantOf(bitmap: Bitmap, widthDp: Float, heightDp: Float): Int {
    val w = max(1, (widthDp / 4f).roundToInt())
    val h = max(1, (heightDp / 4f).roundToInt())
    val px = IntArray(w * h)
    Bitmap.createScaledBitmap(bitmap, w, h, true).getPixels(px, 0, w, 0, 0, w, h)
    return dominantColor(px)
}

private fun lookSignature(doc: WidgetDocument, c: FormulaContext): String =
    buildString {
        append(doc.id).append(':').append(doc.hashCode())
        append('|').append(c.darkMode)
        append('|').append(c.accentHex).append('|').append(c.surfaceHex).append('|').append(c.onSurfaceHex).append('|').append(c.surfaceVariantHex)
        append('|').append(c.paletteColors.hashCode())
        append('|').append(c.mediaTitle).append('|').append(c.mediaArtist).append('|').append(c.mediaCoverKey).append('|').append(c.mediaPlaying)
        append('|').append(c.weather?.icon).append('|').append(c.weather?.condition).append('|').append(c.weather?.weatherCode).append('|').append(c.weather?.isDay)
        append('|').append(c.airQuality?.label).append('|').append(c.airQuality?.usAqi)
        append('|').append(c.sceneVars.hashCode()).append('|').append(c.globals.hashCode()).append('|').append(c.externalVars.hashCode())
        append('|').append(c.jsonFeeds.hashCode()).append('|').append(c.apiFeeds.hashCode()).append('|').append(c.rssFeeds.hashCode())
    }

/** Renders [doc] off the main thread once per document and data; null until the first frame is ready. */
@Composable
internal fun rememberRender(doc: WidgetDocument, ctx: FormulaContext, vm: AlloyViewModel): Rendered? {
    val density = LocalDensity.current.density.coerceIn(1.5f, 2.5f)
    val result by produceState<Rendered?>(null, doc, ctx, density) {
        val screens = doc.screenCount.coerceAtLeast(1)
        val c =
            if (doc.kind == DocumentKind.WALLPAPER || screens > 1) {
                val idx = doc.defaultScreen.coerceIn(1, screens)
                ctx.copy(isWallpaper = doc.kind == DocumentKind.WALLPAPER, screenCount = screens, screenIndex = idx, scrollX = if (screens > 1) (idx - 1f) / (screens - 1f) else 0.5f)
            } else {
                ctx
            }
        value =
            withContext(Dispatchers.Default) {
                val r =
                    CanvasRenderer.renderToBitmap(
                        doc = doc,
                        ctx = c,
                        widthDp = doc.designWidthDp,
                        heightDp = doc.designHeightDp,
                        density = density,
                        imageResolver = { k -> vm.loadAssetBitmap(k) },
                        fontResolver = { k -> vm.loadCustomFont(k) },
                    )
                val key = lookSignature(doc, c)
                val dominant = looks.get(key) ?: dominantOf(r.bitmap, doc.designWidthDp, doc.designHeightDp).also { looks.put(key, it) }
                Rendered(r, dominant)
            }
    }
    return result
}

/** The widget at its own aspect ratio. With [onDocChange], taps run its buttons the way they would on Home. */
@Composable
internal fun WidgetPicture(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    shape: Shape? = null,
    onDocChange: ((WidgetDocument) -> Unit)? = null,
) = RenderedPicture(doc, rememberRender(doc, ctx, vm), vm, modifier, contentScale, shape, onDocChange)

/** [WidgetPicture] for a render the caller already holds. */
@Composable
internal fun RenderedPicture(
    doc: WidgetDocument,
    rendered: Rendered?,
    vm: AlloyViewModel,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    shape: Shape? = null,
    onDocChange: ((WidgetDocument) -> Unit)? = null,
) {
    val r = rendered?.result
    val tap =
        if (onDocChange != null && r != null && r.touchZones.isNotEmpty()) {
            Modifier.pointerInput(r, doc, contentScale) {
                detectTapGestures { o ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val dw = r.widthDp.coerceAtLeast(1f)
                    val dh = r.heightDp.coerceAtLeast(1f)
                    val scaleX: Float
                    val scaleY: Float
                    when (contentScale) {
                        ContentScale.Crop -> {
                            val s = maxOf(w / dw, h / dh)
                            scaleX = s
                            scaleY = s
                        }
                        ContentScale.FillBounds -> {
                            scaleX = w / dw
                            scaleY = h / dh
                        }
                        ContentScale.FillWidth -> {
                            val s = w / dw
                            scaleX = s
                            scaleY = s
                        }
                        ContentScale.FillHeight -> {
                            val s = h / dh
                            scaleX = s
                            scaleY = s
                        }
                        else -> {
                            val s = minOf(w / dw, h / dh)
                            scaleX = s
                            scaleY = s
                        }
                    }
                    val offsetX = (w - dw * scaleX) / 2f
                    val offsetY = (h - dh * scaleY) / 2f
                    val x = (o.x - offsetX) / scaleX
                    val y = (o.y - offsetY) / scaleY
                    r.touchZones.firstOrNull { z -> x in z.rectDp.left..z.rectDp.right && y in z.rectDp.top..z.rectDp.bottom }
                        ?.let { vm.testTouchAction(doc, it.touch, onDocChange) }
                }
            }
        } else {
            Modifier
        }
    Box(modifier.then(if (shape != null) Modifier.clip(shape) else Modifier).then(tap)) {
        if (r != null) Image(r.bitmap.asImageBitmap(), contentDescription = doc.name, contentScale = contentScale, modifier = Modifier.fillMaxSize())
    }
}

/** The system "Remove animations" setting: motion becomes plain fades. */
@Composable
internal fun rememberReducedMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

/** The still scene [t] shows, rendered off the main thread. */
@Composable
internal fun StillPicture(t: AlloyTheme, tvm: ThemeViewModel, wPx: Int, hPx: Int, modifier: Modifier) {
    val bmp by produceState<Bitmap?>(null, stillScene(t), wPx, hPx) { value = tvm.wallpaper(t, wPx, hPx) }
    Box(modifier.background(Soft)) { bmp?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) } }
}

@Composable
internal fun ThemedIcon(t: AlloyTheme, id: String, tvm: ThemeViewModel, size: Dp, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceIn(32, 256)
    val bmp by produceState<Bitmap?>(null, t, id, px) { value = tvm.icon(t, id, px) }
    Box(modifier.size(size)) { bmp?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) } }
}

private val assetPictureCache = LruCache<String, Bitmap>(24)

/** Decodes a bundled asset wallpaper off the main thread, downsampled to [maxSidePx], with an in-memory LRU cache. */
@Composable
internal fun AssetPicture(
    assetPath: String,
    maxSidePx: Int,
    modifier: Modifier,
    fallback: @Composable () -> Unit = {},
) {
    val ctx = LocalContext.current.applicationContext
    val bucket = maxSidePx.coerceIn(120, 1080)
    val key = "$assetPath@$bucket"
    val bmp by produceState<Bitmap?>(assetPictureCache.get(key), key) {
        if (value != null) return@produceState
        val decoded =
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = ctx.assets.open(assetPath).use { it.readBytes() }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    val longest = maxOf(bounds.outWidth, bounds.outHeight)
                    while (longest / (sample * 2) >= bucket) sample *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                }.getOrNull()
            }
        if (decoded != null) assetPictureCache.put(key, decoded)
        value = decoded
    }
    val ready = bmp
    if (ready != null) {
        Image(ready.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        fallback()
    }
}
