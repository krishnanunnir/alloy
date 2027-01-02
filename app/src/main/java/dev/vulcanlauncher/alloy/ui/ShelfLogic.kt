package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.data.BundledPicture
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.IconStyle
import dev.vulcanlauncher.alloy.model.LookIcons
import dev.vulcanlauncher.alloy.model.WidgetDocument
import java.util.Locale
import kotlin.math.roundToInt

// Starters and Your screen logic with no Android or Compose dependencies, so GalleryAndLinksTest runs it on the JVM.

/** Launcher grid cells for a dp size, the way widget pickers label them ("4×2"). Approximate: ~82dp per cell. */
internal fun gridLabel(doc: WidgetDocument): String {
    if (doc.kind == DocumentKind.WALLPAPER) return "Wallpaper"
    fun cells(dp: Float) = (dp / 82f).roundToInt().coerceIn(1, 6)
    return "${cells(doc.designWidthDp)}×${cells(doc.designHeightDp)}"
}

/** The Starters pickers: presets first, then each kind of piece. */
internal enum class StarterKind(val label: String) { LOOKS("Looks"), WALLPAPERS("Wallpapers"), WIDGETS("Widgets"), ICONS("Icons") }

/** One wallpaper on the Wallpapers shelf: a built-in live one, a bundled artwork picture, or a still scene. */
internal sealed interface WallItem {
    data class Live(val doc: WidgetDocument) : WallItem

    data class Picture(val pic: BundledPicture) : WallItem

    data class Still(val scene: Int) : WallItem
}

/** Live and still alternate up top, followed by bundled artwork pictures. */
internal fun wallItems(gallery: List<WidgetDocument>, pictures: List<BundledPicture> = emptyList()): List<WallItem> {
    val live = gallery.filter { it.kind == DocumentKind.WALLPAPER }.map { WallItem.Live(it) }
    val still = WALL_NAMES.indices.map { WallItem.Still(it) }
    val top = (0 until maxOf(live.size, still.size)).flatMap { i -> listOfNotNull(live.getOrNull(i), still.getOrNull(i)) }
    return top + pictures.map { WallItem.Picture(it) }
}

/** Your screen's subtitle when no look is being set up: "Two on Home, one waiting." */
internal fun mineSummary(onHome: Int, waiting: Int): String =
    when {
        onHome == 0 && waiting == 0 -> ""
        onHome == 0 -> "${countWord(waiting)} waiting to go on Home."
        waiting == 0 -> when (onHome) {
            1 -> "One on Home."
            2 -> "Both on Home."
            else -> "All ${countWord(onHome).lowercase(Locale.US)} on Home."
        }
        else -> "${countWord(onHome)} on Home, ${countWord(waiting).lowercase(Locale.US)} waiting."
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
    if (palette == APP_COLORS) t.copy(finish = finish, appColors = true, iconStyle = null) else t.copy(finish = finish, appColors = false, iconsPalette = palette.takeIf { it != t.palette }, iconStyle = null)

internal fun iconStyleLine(t: AlloyTheme): String = "${iconsName(t)} · ${iconPaletteOf(t).ifEmpty { "Default colors" }}"

/** What the set's icons are called: its look's style, else its finish. */
internal fun iconsName(t: AlloyTheme): String = t.iconStyle?.let(IconStyle::parse)?.name ?: cap(t.finish)

internal fun iconsName(i: LookIcons): String = i.style?.name ?: cap(i.finish)

private val NUMBER_WORDS = listOf("None", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

internal fun countWord(n: Int) = NUMBER_WORDS.getOrNull(n) ?: n.toString()
