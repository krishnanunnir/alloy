package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.WidgetDocument
import java.util.Locale
import kotlin.math.roundToInt

// Shelf logic with no Android or Compose dependencies, so GalleryAndLinksTest runs it on the JVM.

/** Launcher grid cells for a dp size, the way widget pickers label them ("4×2"). Approximate: ~82dp per cell. */
internal fun gridLabel(doc: WidgetDocument): String {
    if (doc.kind == DocumentKind.WALLPAPER) return "Wallpaper"
    fun cells(dp: Float) = (dp / 82f).roundToInt().coerceIn(1, 6)
    return "${cells(doc.designWidthDp)}×${cells(doc.designHeightDp)}"
}

/** The three tabs. Stored by name so the open one survives rotation. */
internal enum class Shelf(val label: String, val part: String) { WALLPAPERS("Wallpapers", "wallpaper"), WIDGETS("Widgets", "widgets"), ICONS("Icons", "icons") }

/** Where a widget or live wallpaper is filed. */
internal fun shelfFor(doc: WidgetDocument): Shelf = if (doc.kind == DocumentKind.WALLPAPER) Shelf.WALLPAPERS else Shelf.WIDGETS

/** The tab a theme part goes to ("wallpaper", "widgets", "icons"). */
internal fun shelfForPart(part: String): Shelf = Shelf.entries.firstOrNull { it.part == part } ?: Shelf.WIDGETS

/** A tab shows Yours if the user picked it, else when it has something in it. */
internal fun opensOnYours(picked: Boolean?, yoursCount: Int): Boolean = picked ?: (yoursCount > 0)

/** The Widgets size chips: only the sizes in [docs], narrow to wide. */
internal fun sizeChips(docs: List<WidgetDocument>): List<String> =
    docs.map(::gridLabel).distinct().sortedWith(compareBy({ it.substringBefore('×').toIntOrNull() ?: 0 }, { it.substringAfter('×').toIntOrNull() ?: 0 }))

internal fun filterBySize(docs: List<WidgetDocument>, size: String?): List<WidgetDocument> = if (size == null) docs else docs.filter { gridLabel(it) == size }

/** One wallpaper on the Wallpapers shelf: a built-in live one or a still scene of the current set. */
internal sealed interface WallItem {
    data class Live(val doc: WidgetDocument) : WallItem

    data class Still(val scene: Int) : WallItem
}

internal const val WALL_ALL = "all"
internal const val WALL_LIVE = "live"
internal const val WALL_STILL = "still"

internal fun wallItems(gallery: List<WidgetDocument>, filter: String): List<WallItem> {
    val live = gallery.filter { it.kind == DocumentKind.WALLPAPER }.map { WallItem.Live(it) }
    val still = WALL_NAMES.indices.map { WallItem.Still(it) }
    return when (filter) {
        WALL_LIVE -> live
        WALL_STILL -> still
        // Live and still alternate, as in the mock, so both kinds show above the fold.
        else -> (0 until maxOf(live.size, still.size)).flatMap { i -> listOfNotNull(live.getOrNull(i), still.getOrNull(i)) }
    }
}

/** "Aurora is on your Home screen. Two more are ready." */
internal fun wallSummary(onHome: String?, others: Int): String {
    val more = when (others) {
        0 -> ""
        1 -> "One more is ready."
        else -> "${countWord(others)} more are ready."
    }
    return if (onHome != null) "$onHome is on your Home screen. $more".trim() else if (others == 1) "One is ready to set." else "${countWord(others)} are ready to set."
}

/** Which scene a still wallpaper is, so a recorded set can be matched to the current set. */
internal fun stillScene(t: AlloyTheme): String = "${t.wall}|${t.seed}|${t.horizon}|${t.wallPalette ?: t.palette}"

/**
 * Whether the set's still wallpaper is on Home: true or false only when Android gave an id when Alloy set it and gives
 * one now; null (say nothing) when it can't be checked.
 */
internal fun stillOnHome(record: Pair<Int, String>?, systemId: Int, scene: String): Boolean? =
    if (record == null || systemId < 0) null else record.first == systemId && record.second == scene

/** The package scripts/build-icon-pack.mjs gives a set's icon pack. */
internal fun packPackage(name: String): String = "dev.vulcanlauncher.alloy.pack.t_" + name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")

/** "" stands for App colors in the Icons palette chips. */
internal const val APP_COLORS = ""

internal fun iconPaletteOf(t: AlloyTheme): String = if (t.appColors) APP_COLORS else t.iconsPalette ?: t.palette

/** The Icons palette chips: Default (App colors) first, then the set's own, then a few others. */
internal fun iconPaletteChips(t: AlloyTheme): List<String> {
    val current = iconPaletteOf(t)
    return (listOf(APP_COLORS, current) + listOf("Dusk", "Candy Shop", "Coast", "Sorbet", "Matcha").filter { it != current }.take(4)).distinct()
}

/** [t] with every icon in [finish] and [palette] (or each app's own color). Per-app colors are kept. */
internal fun withIconStyle(t: AlloyTheme, finish: String, palette: String): AlloyTheme =
    if (palette == APP_COLORS) t.copy(finish = finish, appColors = true) else t.copy(finish = finish, appColors = false, iconsPalette = palette.takeIf { it != t.palette })

internal fun iconStyleLine(t: AlloyTheme): String = "${t.finish.replaceFirstChar { it.uppercase() }} · ${iconPaletteOf(t).ifEmpty { "App colors" }}"

private val NUMBER_WORDS = listOf("None", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

internal fun countWord(n: Int) = NUMBER_WORDS.getOrNull(n) ?: n.toString()
