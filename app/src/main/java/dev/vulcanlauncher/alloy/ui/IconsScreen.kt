package dev.vulcanlauncher.alloy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.Ink

/** [glyphs] in [t]'s style, [columns] to a row. */
@Composable
internal fun IconGrid(t: AlloyTheme, glyphs: List<String>, columns: Int, tvm: ThemeViewModel, gap: Dp = 6.dp) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val size = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in glyphs.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { ThemedIcon(t, it, tvm, size) } }
        }
    }
}

/** An app in Your icons; an ink dot marks one with its own style. */
@Composable
internal fun AppCell(t: AlloyTheme, app: ThemedApp, tvm: ThemeViewModel, onClick: () -> Unit) {
    val own = app.glyph in t.overrides
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp)
            .semantics { if (own) stateDescription = "Own color" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            ThemedIcon(t, app.glyph, tvm, 56.dp)
            if (own) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(14.dp).clip(CircleShape).background(Ground).padding(2.dp).clip(CircleShape).background(Ink))
        }
        Text(app.label, style = AlloyType.Small, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

/** What Alloy does with the icons, the apps in this style, and the export and restyle actions. */
@Composable
internal fun IconsSheet(
    t: AlloyTheme,
    apps: List<ThemedApp>,
    tvm: ThemeViewModel,
    packInstalled: Boolean,
    statusMessage: String? = null,
    onChangeStyle: () -> Unit,
    onExport: () -> Unit,
    onApp: (String) -> Unit,
    onRestyle: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlloySheet(onDismiss, statusMessage = statusMessage) {
        Text("Your icons", style = AlloyType.Heading1)
        Text(iconStyleLine(t), style = AlloyType.RowSmall, color = MutedText, modifier = Modifier.padding(top = 4.dp))
        Text(
            if (packInstalled) "Pick Alloy in your launcher's icon pack settings once. Changes here update live in Vulcan." else "Alloy styles its Home shortcuts and the icon export with this style. Alloy can't see which icon pack your launcher uses.",
            style = AlloyType.Body,
            color = MutedText,
            modifier = Modifier.padding(top = 10.dp),
        )
        Box(Modifier.padding(top = 16.dp)) { IconGrid(t, previewGlyphs(apps), 8, tvm, 5.dp) }
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniButton("Change style", onChangeStyle)
            MiniButton("Export pack", onExport, primary = false)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            SectionTitle("Your apps", Modifier.weight(1f))
            val edited = apps.count { it.glyph in t.overrides }
            if (edited > 0) Text("$edited edited", style = AlloyType.Small, color = MutedText, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (apps.isEmpty()) {
            Text("Alloy has no matching icons for your apps yet.", style = AlloyType.Body, color = MutedText)
        } else {
            for (row in apps.chunked(4)) {
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { a -> Box(Modifier.weight(1f)) { AppCell(t, a, tvm) { onApp(a.glyph) } } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(Ink))
                Text("Own color · tap an app to change it", style = AlloyType.Small, color = MutedText, modifier = Modifier.padding(start = 7.dp))
            }
        }
        TextAction("Restyle shortcuts on Home", onRestyle, Modifier.padding(top = 8.dp))
    }
}

/** A still scene: preview, seed and palette, then Set as wallpaper (after the usual confirm). */
@Composable
internal fun StillWallpaperSheet(start: AlloyTheme, setName: String, tvm: ThemeViewModel, wallpaperIsLive: Boolean, onSet: (AlloyTheme) -> Unit, onDismiss: () -> Unit) {
    var d by remember { mutableStateOf(start) }
    var confirm by remember { mutableStateOf(false) }
    AlloySheet(onDismiss) { close ->
        Text(WALL_NAMES.getOrElse(d.wall) { "" }, style = AlloyType.Heading1)
        Text("Still · ${d.wallPalette ?: d.palette}", style = AlloyType.RowSmall, color = MutedText, modifier = Modifier.padding(top = 4.dp))
        StillPicture(d, tvm, 540, 1140, Modifier.padding(top = 16.dp).width(190.dp).aspectRatio(9f / 19f).clip(RoundedCornerShape(24.dp)).align(Alignment.CenterHorizontally))
        SeedRow(d) { d = it }
        PartPalette(d.wallPalette, d.palette, "theme") { d = d.copy(wallPalette = it) }
        PrimaryButton("Set as wallpaper", { confirm = true }, Modifier.fillMaxWidth().padding(top = 20.dp))
        Text("Sets your Home screen only, after Alloy asks. It also becomes the wallpaper of “$setName”.", style = AlloyType.Small, color = MutedText, modifier = Modifier.padding(top = 10.dp))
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
            Text(app.label, style = AlloyType.Heading1, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (app.glyph in t.overrides) "Own color" else "Follows the pack", style = AlloyType.RowSmall, color = MutedText)
        }
    }
    AppIconEditor(t, app.glyph, app, tvm, report) { f ->
        val next = t.withOverride(app.glyph, f)
        if (next == null) report("Up to $MAX_OVERRIDES apps can have their own style") else tvm.update(next)
    }
    Spacer(Modifier.height(8.dp))
}
