package dev.vulcanlauncher.alloy.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.ThemeWidgets
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperLine
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloyGreen
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.AlloyWell
import java.util.Locale

// ---------- Tab icons (the mock's line icons) ----------

private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) = "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 -$r ${r}h${-(w - 2 * r)}a$r $r 0 0 1 -$r -${r}v${-(h - 2 * r)}a$r $r 0 0 1 $r -${r}z"

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 -${2 * r} 0z"

private fun lineIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        for (d in paths) {
            addPath(addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()

internal val WallIcon = lineIcon("wall", rect(5f, 2.5f, 14f, 19f, 3f), "M5 16.5l4-4 3 3 2.2-2.2L19 18", circle(14.6f, 7.6f, 1.5f))
internal val WidgetIcon = lineIcon("widget", rect(3f, 3f, 8f, 8f, 2f), rect(13f, 3f, 8f, 8f, 2f), rect(3f, 13f, 18f, 8f, 2f))
internal val IconsIcon = lineIcon("icons", circle(7f, 7f, 3f), circle(17f, 7f, 3f), circle(7f, 17f, 3f), circle(17f, 17f, 3f))
internal val ScanIcon = lineIcon("scan", "M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2M7 12h10")

internal fun Shelf.icon() = when (this) {
    Shelf.WALLPAPERS -> WallIcon
    Shelf.WIDGETS -> WidgetIcon
    Shelf.ICONS -> IconsIcon
}

// ---------- Shared shelf parts ----------

/** Starters | Yours (count), in a sand well. */
@Composable
internal fun Segment(yours: Boolean, count: Int, onPick: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(14.dp)).background(AlloyWell).padding(3.dp)) {
        for (mine in listOf(false, true)) {
            val on = mine == yours
            Row(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(11.dp)).background(if (on) AlloySurface else Color.Transparent).selectable(on, role = Role.Tab) { onPick(mine) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (mine) "Yours" else "Starters", style = AlloyType.Pill, color = if (on) AlloyInk else AlloyInkMuted)
                if (mine) {
                    Box(Modifier.padding(start = 6.dp).clip(CircleShape).background(if (on) AlloyCopperSoft else AlloySurfaceTint).padding(horizontal = 7.dp, vertical = 1.dp)) {
                        Text("$count", style = AlloyType.Tab, color = if (on) AlloyCopperText else AlloyInkMuted)
                    }
                }
            }
        }
    }
}

/** A filter chip: outlined, filled with ink when on. [dots] shows a palette's first colours. */
@Composable
internal fun FilterChip(label: String, on: Boolean, dots: List<Color> = emptyList(), onClick: () -> Unit) {
    Row(
        Modifier.height(36.dp).clip(CircleShape).background(if (on) AlloyInk else Color.Transparent).border(1.dp, if (on) AlloyInk else AlloyOutline, CircleShape)
            .selectable(on, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dots.isNotEmpty()) {
            Row(Modifier.padding(end = 7.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) { dots.forEach { Box(Modifier.size(9.dp).clip(CircleShape).background(it)) } }
        }
        Text(label, style = AlloyType.Label, color = if (on) AlloySurface else AlloyInkMuted, maxLines = 1)
    }
}

@Composable
internal fun ChipRow(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

internal fun paletteDots(name: String, n: Int = 3): List<Color> = ThemeCodec.palettes[name].orEmpty().take(n).map(::hex)

/** Green dot + label, or a hollow muted one when [on] is false. */
@Composable
internal fun StatusLine(label: String, on: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).then(if (on) Modifier.background(AlloyGreen) else Modifier.border(1.3.dp, AlloyInkMuted, CircleShape)))
        Text(label, style = AlloyType.Status, color = if (on) AlloyGreen else AlloyInkMuted, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
    }
}

/** The still scene [t] shows, rendered off the main thread. */
@Composable
internal fun StillPicture(t: AlloyTheme, tvm: ThemeViewModel, wPx: Int, hPx: Int, modifier: Modifier) {
    val bmp by produceState<Bitmap?>(null, stillScene(t), wPx, hPx) { value = tvm.wallpaper(t, wPx, hPx) }
    Box(modifier.background(AlloySurfaceTint)) { bmp?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) } }
}

/** A wallpaper on the shelf: a tall picture with LIVE on live ones, then its name and state. */
@Composable
internal fun WallTile(name: String, live: Boolean, status: String?, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    Column(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Box {
            picture(Modifier.fillMaxWidth().aspectRatio(9f / 14f).clip(RoundedCornerShape(18.dp)))
            if (live) {
                Row(Modifier.padding(10.dp).clip(CircleShape).background(Color(0x9E1D1814)).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFF0A030)))
                    Text("LIVE", style = AlloyType.Spec, color = Color.White, modifier = Modifier.padding(start = 5.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (status != null) StatusLine(status, true, Modifier.padding(top = 5.dp))
            }
            if (!live) Text("STILL", style = AlloyType.Spec, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A row in Wallpapers › Yours: thumbnail, name, kind, state, and one action. */
@Composable
internal fun YoursRow(name: String, spec: String, status: String?, statusOn: Boolean, action: String, onOpen: () -> Unit, onAction: () -> Unit, thumb: @Composable (Modifier) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AlloySurface).border(1.dp, AlloyOutline, RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = onOpen).padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        thumb(Modifier.size(58.dp, 90.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(spec.uppercase(Locale.US), style = AlloyType.Spec, modifier = Modifier.padding(top = 4.dp))
            if (status != null) StatusLine(status, statusOn, Modifier.padding(top = 6.dp))
        }
        Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(action, style = AlloyType.Pill, color = AlloyCopperText)
        }
    }
}

/** One icon style on the Icons shelf: 8 apps in that finish, marked when the set uses it. */
@Composable
internal fun IconStyleCard(t: AlloyTheme, finish: String, glyphs: List<String>, inUse: Boolean, tvm: ThemeViewModel, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AlloySurface)
            .border(if (inUse) 2.dp else 1.dp, if (inUse) AlloyCopperLine else AlloyOutline, RoundedCornerShape(22.dp))
            .selectable(inUse, role = Role.Button, onClick = onClick).padding(12.dp),
    ) {
        IconGrid(t, glyphs, 4, tvm)
        Text(cap(finish), style = AlloyType.WidgetName, modifier = Modifier.padding(start = 2.dp, top = 10.dp))
        if (inUse) StatusLine("In use", true, Modifier.padding(start = 2.dp, top = 5.dp))
    }
}

/** [glyphs] in [t]'s style, [columns] to a row. */
@Composable
internal fun IconGrid(t: AlloyTheme, glyphs: List<String>, columns: Int, tvm: ThemeViewModel, gap: androidx.compose.ui.unit.Dp = 6.dp) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in glyphs.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { ThemedIcon(t, it, tvm, size) } }
        }
    }
}

/** An app in Icons › Yours; a copper dot marks one with its own style. */
@Composable
internal fun AppCell(t: AlloyTheme, app: ThemedApp, tvm: ThemeViewModel, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            ThemedIcon(t, app.glyph, tvm, 54.dp)
            if (app.glyph in t.overrides) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(13.dp).clip(CircleShape).background(AlloySurface).padding(2.dp).clip(CircleShape).background(AlloyCopper))
        }
        Text(app.label, style = AlloyType.Small, color = AlloyInk, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Small round action, copper when [primary]. */
@Composable
internal fun MiniButton(label: String, primary: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = if (primary) AlloyCopper else AlloySurface, border = if (primary) null else BorderStroke(1.dp, AlloyOutline)) {
        Box(Modifier.height(38.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text(label, style = AlloyType.Pill, color = if (primary) Color.White else AlloyInk) }
    }
}

// ---------- Sheets ----------

/** A still scene: preview, seed and palette, then Set as wallpaper (after the usual confirm). */
@Composable
internal fun StillWallpaperSheet(start: AlloyTheme, setName: String, tvm: ThemeViewModel, wallpaperIsLive: Boolean, onSet: (AlloyTheme) -> Unit, onDismiss: () -> Unit) {
    var d by remember { mutableStateOf(start) }
    var confirm by remember { mutableStateOf(false) }
    AlloySheet(onDismiss) { close ->
        Text(WALL_NAMES.getOrElse(d.wall) { "" }, style = AlloyType.SheetTitle)
        Text("Still · ${d.wallPalette ?: d.palette}", style = AlloyType.Meta, modifier = Modifier.padding(top = 6.dp))
        StillPicture(d, tvm, 540, 1140, Modifier.padding(top = 16.dp).width(190.dp).aspectRatio(9f / 19f).clip(RoundedCornerShape(24.dp)).align(Alignment.CenterHorizontally))
        SeedRow(d) { d = it }
        PartPalette(d.wallPalette, d.palette, "theme") { d = d.copy(wallPalette = it) }
        CopperButton("Set as wallpaper", null, { confirm = true }, Modifier.padding(top = 20.dp))
        Text("Sets your Home screen only, after Alloy asks. It also becomes the wallpaper of “$setName”.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
        if (confirm) {
            WallpaperConfirm(d, wallpaperIsLive, { confirm = false }) {
                onSet(d)
                close()
            }
        }
    }
}

/** What a scanned or opened theme link holds, one row per part to add. */
@Composable
internal fun ThemePartsSheet(
    received: AlloyTheme,
    preselected: List<String>,
    offered: List<String>,
    wallDoc: WidgetDocument?,
    pieces: List<WidgetDocument>,
    tvm: ThemeViewModel,
    vm: AlloyViewModel,
    ctx: FormulaContext,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var ticked by remember(received) { mutableStateOf(preselected.filter { it in offered }.toSet()) }
    AlloySheet(onDismiss) { close ->
        Text(
            "SCANNED · THEME",
            style = AlloyType.Spec,
            color = AlloyCopperText,
            modifier = Modifier.clip(CircleShape).background(AlloyCopperSoft).border(1.dp, AlloyCopperLine, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
        )
        Text(received.name, style = AlloyType.SheetTitle, modifier = Modifier.padding(top = 10.dp))
        Text("A matching wallpaper, widgets and icons. Choose what to add.", style = AlloyType.Body, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
        for (part in offered) {
            val on = part in ticked
            val shelf = shelfForPart(part)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).selectable(on, role = Role.Checkbox) { ticked = if (on) ticked - part else ticked + part }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).then(if (on) Modifier.background(AlloyCopper) else Modifier.border(1.5.dp, AlloyOutline, RoundedCornerShape(7.dp))),
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                Box(Modifier.padding(start = 12.dp).size(54.dp).clip(RoundedCornerShape(13.dp)).background(AlloySurfaceTint), contentAlignment = Alignment.Center) {
                    when (part) {
                        "wallpaper" -> if (wallDoc != null) WidgetPicture(wallDoc, ctx, vm, Modifier.padding(4.dp).fillMaxSize()) else StillPicture(received, tvm, 160, 160, Modifier.fillMaxSize())
                        "widgets" -> {
                            val doc = remember(received, pieces) {
                                when {
                                    !received.clockHidden -> ThemeWidgets.clock(received)
                                    !received.musicHidden -> ThemeWidgets.music(received)
                                    else -> pieces.first()
                                }
                            }
                            WidgetPicture(doc, ctx, vm, Modifier.padding(4.dp).fillMaxSize())
                        }
                        else -> Box(Modifier.padding(6.dp)) { IconGrid(received, previewGlyphs(emptyList()).take(4), 2, tvm, 3.dp) }
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(shelf.icon(), contentDescription = null, tint = AlloyCopper, modifier = Modifier.size(17.dp))
                        Text(part.replaceFirstChar { it.uppercase() }, style = AlloyType.Callout, color = AlloyInk, modifier = Modifier.padding(start = 6.dp))
                    }
                    Text(partLine(received, part, wallDoc, pieces), style = AlloyType.Small, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
                Text("→ ${shelf.label}".uppercase(Locale.US), style = AlloyType.Spec)
            }
        }
        val n = ticked.size
        CopperButton(if (n == 0) "Choose what to add" else "Add $n to Alloy", null, {
            if (n > 0) {
                onAdd(offered.filter { it in ticked })
                close()
            }
        }, Modifier.padding(top = 18.dp).alpha(if (n == 0) 0.5f else 1f))
        Text(
            "Each one goes to its own tab. Nothing on your Home screen changes until you set it.",
            style = AlloyType.Small,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        )
    }
}

private fun partLine(t: AlloyTheme, part: String, wallDoc: WidgetDocument?, pieces: List<WidgetDocument>): String =
    when (part) {
        "wallpaper" -> wallDoc?.let { "${it.name} · live" } ?: "${WALL_NAMES.getOrElse(t.wall) { "" }} in ${t.wallPalette ?: t.palette}"
        "widgets" -> (listOfNotNull(CLOCK_NAMES.getOrNull(t.widget)?.let { "$it clock" }?.takeIf { !t.clockHidden }, "Music".takeIf { !t.musicHidden }) + pieces.map { it.name }).joinToString(", ")
        else -> "${cap(t.finish)} in ${if (t.appColors) "app colors" else t.iconsPalette ?: t.palette}"
    }

/** One app's own style, in a sheet. */
@Composable
internal fun ColumnScope.AppSheetBody(t: AlloyTheme, app: ThemedApp, tvm: ThemeViewModel, report: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ThemedIcon(t, app.glyph, tvm, 56.dp)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(app.label, style = AlloyType.SheetTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (app.glyph in t.overrides) "Own color" else "Follows the pack", style = AlloyType.Meta)
        }
    }
    AppIconEditor(t, app.glyph, app, tvm, report) { f ->
        val next = t.withOverride(app.glyph, f)
        if (next == null) report("Up to $MAX_OVERRIDES apps can have their own style") else tvm.update(next)
    }
    Spacer(Modifier.height(8.dp))
}
