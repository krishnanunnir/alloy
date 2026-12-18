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

internal val HomeIcon = lineIcon("home", "M4 11l8-7 8 7v9h-5v-6H9v6H4z")
internal val StartersIcon = lineIcon("starters", rect(4f, 4f, 7f, 7f, 2f), rect(13f, 4f, 7f, 7f, 2f), rect(4f, 13f, 7f, 7f, 2f), rect(13f, 13f, 7f, 7f, 2f))
internal val SearchIcon = lineIcon("search", circle(11f, 11f, 6f), "M20 20l-4-4")
internal val ScanIcon = lineIcon("scan", "M4 8V6a2 2 0 0 1 2-2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1-2 2h-2M8 20H6a2 2 0 0 1-2-2v-2M7 12h10")

// ---------- Shared shelf parts ----------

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
internal fun WallTile(name: String, live: Boolean, status: String?, spec: String?, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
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
            if (spec != null) Text(spec.uppercase(Locale.US), style = AlloyType.Spec, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** One icon style on the Icons shelf: 8 apps in that finish, marked when the set uses it. */
@Composable
internal fun IconStyleCard(t: AlloyTheme, finish: String, glyphs: List<String>, inUse: Boolean, from: String?, tvm: ThemeViewModel, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AlloySurface)
            .border(if (inUse) 2.dp else 1.dp, if (inUse) AlloyCopperLine else AlloyOutline, RoundedCornerShape(22.dp))
            .selectable(inUse, role = Role.Button, onClick = onClick).padding(12.dp),
    ) {
        IconGrid(t, glyphs, 4, tvm)
        Row(Modifier.padding(start = 2.dp, top = 10.dp), verticalAlignment = Alignment.Top) {
            Text(cap(finish), style = AlloyType.WidgetName, modifier = Modifier.weight(1f))
            if (from != null) Text(from.uppercase(Locale.US), style = AlloyType.Spec, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        }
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
