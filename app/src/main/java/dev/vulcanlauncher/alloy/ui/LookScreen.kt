package dev.vulcanlauncher.alloy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import dev.vulcanlauncher.alloy.ui.theme.ProvideField
import kotlin.math.absoluteValue

/**
 * A look, full screen in its own field. Starters and saved looks page sideways with the neighbours peeking, the field
 * blending as the page moves; each offers its colors, Set up and Save for later. A scanned look (from a link or a code)
 * doesn't page: it says where it came from and lists its parts to tick, each with what setting it up will do.
 */
@Composable
internal fun LookScreen(
    looks: List<AlloyLook>,
    start: Int,
    scanned: Boolean,
    host: String?,
    preselected: List<String>,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onSetUp: (AlloyLook) -> Unit,
    onSave: (AlloyLook) -> Unit,
    onRemove: ((AlloyLook) -> Unit)?,
    onDismiss: () -> Unit,
    occupiedParts: Set<String> = emptySet(),
) {
    if (looks.isEmpty()) return
    val pager = rememberPagerState(start.coerceIn(0, looks.lastIndex)) { looks.size }
    // The person's palette choice per page; the look itself until they pick. Saved across rotation.
    var chosen by rememberSaveable(
        looks,
        stateSaver = listSaver<Map<Int, String>, String>(
            save = { m -> m.flatMap { (k, v) -> listOf(k.toString(), v) } },
            restore = { flat -> flat.chunked(2).associate { it[0].toInt() to it[1] } },
        ),
    ) { mutableStateOf(emptyMap<Int, String>()) }
    fun at(i: Int): AlloyLook {
        val base = looks[i]
        val choice = chosen[i] ?: return base
        return lookInChoice(base, base, choice)
    }
    var partsByPage by rememberSaveable(
        looks,
        start,
        stateSaver = listSaver<Map<Int, List<String>>, String>(
            save = { m -> m.flatMap { (k, v) -> listOf(k.toString(), v.joinToString(",")) } },
            restore = { flat -> flat.chunked(2).associate { it[0].toInt() to it[1].split(',').filter(String::isNotEmpty) } },
        ),
    ) { mutableStateOf(emptyMap<Int, List<String>>()) }

    val cur = pager.currentPage
    val frac = pager.currentPageOffsetFraction
    val next = (cur + if (frac >= 0) 1 else -1).coerceIn(0, looks.lastIndex)
    val a = fieldOf(at(cur).palette)
    val b = fieldOf(at(next).palette)
    val t = frac.absoluteValue.coerceIn(0f, 1f)
    val field = lerp(Color(a.field), Color(b.field), t)
    val ink = lerp(Color(a.ink), Color(b.ink), t)

    val phone = phoneWidth(208.dp, 484.dp)

    ProvideField(field, ink, instant = pager.isScrollInProgress) {
        FullScreen(onDismiss, LocalField.current.field) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                val i = if (scanned) 0 else cur
                val base = looks[i]
                val look = at(i)
                val parts = partsByPage[i] ?: initialParts(looks, i, preselected, if (scanned) emptySet() else occupiedParts).toList()
                val pick = look.only(parts)
                val saveLook = lookToSave(look, parts, scanned)
                val ready = pieceCount(pick) > 0
                val canSave = pieceCount(saveLook) > 0
                val uiState by vm.state.collectAsState()
                val isSaved = uiState.savedLooks.any { it.name == look.name }
                Row(Modifier.capWidth().align(Alignment.CenterHorizontally).padding(start = 8.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackAction(onDismiss)
                    if (scanned) Text(host?.let { "From $it" } ?: "From a link", style = AlloyType.State, color = quiet(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    else Spacer(Modifier.weight(1f))
                    if (onRemove == null) TextAction(if (isSaved) "Saved" else "Save for later", { if (canSave) onSave(saveLook) })
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                if (scanned || looks.size == 1) {
                    val l = at(0)
                    val r = remember(l) { vm.resolve(l) }
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { Phone(lookSpec(l, r), phone, ctx, vm, tvm, description = "${l.name} on a phone") }
                } else {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        val side = ((maxWidth - phone) / 2).coerceAtLeast(0.dp)
                        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = side), pageSpacing = 26.dp, beyondViewportPageCount = 1) { i ->
                            val l = at(i)
                            val r = remember(l) { vm.resolve(l) }
                            Phone(lookSpec(l, r), phone, ctx, vm, tvm, description = "${l.name}, ${i + 1} of ${looks.size}")
                        }
                    }
                }

                Column(Modifier.capWidth().align(Alignment.CenterHorizontally).padding(horizontal = 22.dp)) {
                    ScreenTitle(look.name, Modifier.padding(top = 22.dp))
                    Text(plateLine(look), style = AlloyType.Sub, color = quiet(), modifier = Modifier.padding(top = 8.dp))
                }
                val changes = buildList {
                    if (look.wallpaper is LookWallpaper.Still) add("wallpaper")
                    if (look.widgets.any { it is LookWidget.Clock }) add("clock")
                    if (look.widgets.any { it is LookWidget.Player }) add("player")
                    if (look.icons != null) add("icons")
                }
                if (changes.isNotEmpty()) {
                    Text(if (changes == listOf("icons")) "Icon colors" else "Colors", style = AlloyType.Heading2,
                        modifier = Modifier.capWidth().align(Alignment.CenterHorizontally).padding(start = 22.dp, top = 16.dp))
                    val names = remember(base) { listOfNotNull(APP_COLORS.takeIf { base.icons != null }) + (listOf(base.palette) + ThemeCodec.palettes.keys).distinct() }
                    PaletteRow(colorChoice(look), LocalField.current.field, Modifier.padding(top = 18.dp), names = names) { c ->
                        chosen = chosen + (i to c)
                    }
                    Column(Modifier.capWidth().align(Alignment.CenterHorizontally).padding(horizontal = 22.dp)) {
                        val note = when {
                            colorChoice(look) == APP_COLORS -> "Each app keeps its own icon color."
                            changes == listOf("icons") -> "Only the icons change color."
                            else -> "Changes the " + changes.joinToString(", ") + "."
                        }
                        Text(note, style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 6.dp))
                    }
                }
                Column(Modifier.capWidth().align(Alignment.CenterHorizontally).padding(horizontal = 22.dp)) {
                    val r = remember(look) { vm.resolve(look) }
                    val note = remember(look, occupiedParts, scanned) { partsNote(look, occupiedParts, scanned) }
                    Column(Modifier.padding(top = 18.dp)) {
                        if (note != null) Text(note, style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(bottom = 8.dp))
                        for (part in offeredParts(look)) {
                            val on = part in parts
                            PartTick(partRow(look, part, r), partDetail(look, part), on) {
                                partsByPage = partsByPage + (i to if (on) parts - part else parts + part)
                            }
                        }
                    }
                    if (onRemove != null) TextAction("Remove from saved", { onRemove(base) }, Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
                }
                }
                PrimaryButton("Set up ${look.name}", { onSetUp(pick) }, Modifier.capWidth().align(Alignment.CenterHorizontally).padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 20.dp), enabled = ready)
            }
        }
    }
}

@Composable
private fun PartTick(label: String, detail: String, on: Boolean, onToggle: () -> Unit) {
    val ink = LocalContentColor.current
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(on, role = Role.Checkbox) { onToggle() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).then(if (on) Modifier.background(ink) else Modifier.border(2.5.dp, ink, RoundedCornerShape(8.dp))),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Outlined.Check, contentDescription = null, tint = LocalField.current.field, modifier = Modifier.size(19.dp)) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(label, style = AlloyType.RowTitle)
            Text(detail, style = AlloyType.RowSmall, color = quiet(), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** What setting up [part] of [l] will do, so nothing on the phone changes by surprise. */
internal fun partDetail(l: AlloyLook, part: String): String =
    when (part) {
        "wallpaper" -> if (l.wallpaper is LookWallpaper.Preset || l.wallpaper is LookWallpaper.Doc) "Android asks you to confirm it" else "Replaces your Home wallpaper"
        "widgets" -> "Android asks where to put it"
        else -> "Applied in Alloy"
    }

/** A part's row label, with its kind: "Wallpaper · Live", "Clock + Weather", "Sticker icons · 2 overrides". */
internal fun partRow(l: AlloyLook, part: String, r: ResolvedLook): String =
    when (part) {
        "wallpaper" -> "Wallpaper · " + when (l.wallpaper) {
            is LookWallpaper.Preset, is LookWallpaper.Doc -> "Live"
            is LookWallpaper.Picture -> "Picture"
            else -> "Still"
        }
        "widgets" -> r.widgets.mapNotNull { it?.name }.let { n -> if (n.size == l.widgets.size && n.size <= 2) n.joinToString(" + ") else "${l.widgets.size} widgets" }
        else -> "${l.icons?.let(::iconsName).orEmpty()} icons" +
            (l.icons?.overrides?.size?.takeIf { it > 0 }?.let { if (it == 1) " · 1 override" else " · $it overrides" } ?: "")
    }
