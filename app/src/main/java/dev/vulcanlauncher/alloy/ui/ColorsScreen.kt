package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.ThemeCodec
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.LocalField

/**
 * Colors: the phone and four icons on the field, and a white tray with every palette (Default first) and one line
 * that says exactly what a change touches. A tap applies at once; the field follows the palette.
 */
@Composable
internal fun ColorsScreen(
    theme: AlloyTheme,
    spec: PhoneSpec,
    line: String,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onPick: (String) -> Unit,
    onEditThemes: () -> Unit,
    onDone: () -> Unit,
) {
    FullScreen(onDone, LocalField.current.field) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.weight(1f).capWidth().align(Alignment.CenterHorizontally).statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Phone(spec.copy(gaps = false), 188.dp, ctx, vm, tvm, description = "Your phone in ${colorChoice(theme).ifEmpty { "app colors" }}")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LOOK_GLYPHS.take(4).forEach { ThemedIcon(theme, it, tvm, 86.dp) }
                }
            }
            Tray {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(Modifier.capWidth().padding(start = 22.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Colors", style = AlloyType.Heading1, modifier = Modifier.weight(1f))
                        TextAction("Done", onDone)
                    }
                    Text(line, style = AlloyType.Body, color = quiet(), modifier = Modifier.capWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 16.dp))
                    // The palette in use when Colors opened sits right after Default; picks don't reorder the row.
                    val first by rememberSaveable { mutableStateOf(theme.palette) }
                    PaletteRow(colorChoice(theme), Ground, names = remember(first) { (listOf(APP_COLORS, first) + ThemeCodec.palettes.keys).distinctBy { it.trim().lowercase(java.util.Locale.US) } }, onPick = onPick)
                    Spacer(Modifier.padding(top = 8.dp))
                    TextAction("Edit wallpaper scenes, clocks and icons", onEditThemes, Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}
