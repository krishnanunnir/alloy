package dev.vulcanlauncher.vidgets.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer
import dev.vulcanlauncher.vidgets.formula.FormulaContext
import dev.vulcanlauncher.vidgets.formula.FormulaEngine
import dev.vulcanlauncher.vidgets.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.vidgets.model.Anchor
import dev.vulcanlauncher.vidgets.model.ChartKind
import dev.vulcanlauncher.vidgets.model.ClipMode
import dev.vulcanlauncher.vidgets.model.ClockStyle
import dev.vulcanlauncher.vidgets.model.CrossAlign
import dev.vulcanlauncher.vidgets.model.FillMode
import dev.vulcanlauncher.vidgets.model.GlobalType
import dev.vulcanlauncher.vidgets.model.GlobalVar
import dev.vulcanlauncher.vidgets.model.ImageMask
import dev.vulcanlauncher.vidgets.model.ProgressKind
import dev.vulcanlauncher.vidgets.model.ScaleMode
import dev.vulcanlauncher.vidgets.model.ShapeKind
import dev.vulcanlauncher.vidgets.model.SizeSpec
import dev.vulcanlauncher.vidgets.model.StackDistribute
import dev.vulcanlauncher.vidgets.model.StackOrientation
import dev.vulcanlauncher.vidgets.model.TextAlignMode
import dev.vulcanlauncher.vidgets.model.TextCaseMode
import dev.vulcanlauncher.vidgets.model.TouchAction
import dev.vulcanlauncher.vidgets.model.TouchActionType
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.model.WidgetLayer
import dev.vulcanlauncher.vidgets.model.deepCloneWithNewIds
import dev.vulcanlauncher.vidgets.model.findById
import dev.vulcanlauncher.vidgets.model.flattenTree
import dev.vulcanlauncher.vidgets.render.VectorIcons
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobalt
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltLine
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltSoft
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInk
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInkMuted
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsOutline
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurface
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurfaceTint
import kotlin.math.roundToInt

private val SWATCH_HEXES =
    listOf("#121417", "#5A6270", "#F7F5F0", "#FFFFFF", "#2563EB", "#E8721C", "#DC2626", "#16A34A", "#7C3AED", "#D97706", "#0D9488", "#00000000")

@Composable
fun ItemsInspectorTab(
    doc: WidgetDocument,
    selectedLayerId: String,
    installedApps: List<InstalledAppInfo>,
    customFonts: List<String>,
    onSelectLayer: (String) -> Unit,
    onOpenAddLayer: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveOrder: (Int) -> Unit,
    onNudge: (Int, Int) -> Unit,
    onSaveAsKomponent: () -> Unit,
    onUpdateLayer: ((WidgetLayer) -> WidgetLayer) -> Unit,
    onOpenFormula: (label: String, current: String, onApply: (String) -> Unit) -> Unit,
    onPickImage: () -> Unit,
    onPickFont: () -> Unit,
) {
    val flat = remember(doc.root) { doc.root.flattenTree() }
    val selected = remember(doc.root, selectedLayerId) { doc.root.findById(selectedLayerId) }
    var inspectMode by remember { mutableStateOf(false) }

    if (!inspectMode || selected == null || selected.id == "root") {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${flat.size - 1} layers", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (selected != null && selected.id != "root") {
                        OutlinedButton(onClick = { inspectMode = true }) { Text("Edit Layer", fontSize = 12.sp) }
                    }
                    Button(onClick = onOpenAddLayer) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Layer", fontSize = 12.sp)
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(flat.drop(1), key = { it.layer.id }) { item ->
                    val isSel = item.layer.id == selectedLayerId
                    val isVis = item.layer.transform.visible != "0"
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = ((item.depth - 1) * 12).coerceAtMost(36).dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) VidgetsCobaltSoft else VidgetsSurfaceTint)
                                .border(1.dp, if (isSel) VidgetsCobaltLine else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectLayer(item.layer.id)
                                    inspectMode = true
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.layer.name,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = if (isSel) VidgetsCobalt else VidgetsInk,
                            )
                            Text(
                                layerSubtitle(item.layer),
                                fontSize = 11.5.sp,
                                color = VidgetsInkMuted,
                                maxLines = 1,
                            )
                        }
                        if (isSel) {
                            IconButton(onClick = { onMoveOrder(-1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp), tint = VidgetsCobalt)
                            }
                            IconButton(onClick = { onMoveOrder(1) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp), tint = VidgetsCobalt)
                            }
                            IconButton(onClick = onDuplicate, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(16.dp), tint = VidgetsCobalt)
                            }
                            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = VidgetsCobalt)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    onSelectLayer(item.layer.id)
                                    onUpdateLayer { l -> l.withBase(transform = l.transform.copy(visible = if (isVis) "0" else "1")) }
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    if (isVis) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle visibility",
                                    modifier = Modifier.size(16.dp),
                                    tint = VidgetsInkMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        LayerDetailInspector(
            layer = selected,
            globals = doc.globals,
            installedApps = installedApps,
            customFonts = customFonts,
            onBackToTree = { inspectMode = false },
            onNudge = onNudge,
            onSaveAsKomponent = onSaveAsKomponent,
            onUpdate = onUpdateLayer,
            onOpenFormula = onOpenFormula,
            onPickImage = onPickImage,
            onPickFont = onPickFont,
        )
    }
}

private fun layerSubtitle(l: WidgetLayer): String =
    when (l) {
        is WidgetLayer.OverlapGroup -> "Overlap Group · ${l.children.size} items"
        is WidgetLayer.StackGroup -> "Stack (${l.orientation.wire.uppercase()}) · ${l.children.size} items"
        is WidgetLayer.TextLayer -> "Text · ${l.text.take(28)}"
        is WidgetLayer.ShapeLayer -> "Shape · ${l.kind.wire}"
        is WidgetLayer.ProgressLayer -> "Progress · ${l.kind.wire}"
        is WidgetLayer.ClockLayer -> "Clock · ${l.style.wire}"
        is WidgetLayer.ChartLayer -> "Chart · ${l.source}"
        is WidgetLayer.IconLayer -> "Icon · ${l.icon.take(20)}"
        is WidgetLayer.ImageLayer -> "Image · ${l.mask.wire}"
        is WidgetLayer.KomponentLayer -> "Komponent · ${l.children.size} items"
        is WidgetLayer.CalendarLayer -> "Calendar · ${l.headerFormat}"
    }

@Composable
private fun LayerDetailInspector(
    layer: WidgetLayer,
    globals: List<GlobalVar>,
    installedApps: List<InstalledAppInfo>,
    customFonts: List<String>,
    onBackToTree: () -> Unit,
    onNudge: (Int, Int) -> Unit,
    onSaveAsKomponent: () -> Unit,
    onUpdate: ((WidgetLayer) -> WidgetLayer) -> Unit,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
    onPickImage: () -> Unit,
    onPickFont: () -> Unit,
) {
    var subTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Content", "Position", "Style", "Touch")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBackToTree) { Text("← Layers") }
            Text(layer.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            TextButton(onClick = onSaveAsKomponent) { Text("Save Komp", fontSize = 11.5.sp) }
        }
        TabRow(selectedTabIndex = subTab, containerColor = Color.Transparent) {
            subTabs.forEachIndexed { idx, label ->
                Tab(selected = subTab == idx, onClick = { subTab = idx }, text = { Text(label, fontSize = 12.sp) })
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (subTab) {
                0 -> LayerContentSubTab(layer, globals, customFonts, onUpdate, onOpenFormula, onPickImage, onPickFont)
                1 -> LayerPositionSubTab(layer, onNudge, onUpdate, onOpenFormula)
                2 -> LayerStyleSubTab(layer, globals, onUpdate, onOpenFormula)
                3 -> TouchActionSubTab(layer.touch, globals, installedApps, onOpenFormula) { next ->
                    onUpdate { it.withBase(touch = next) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayerContentSubTab(
    layer: WidgetLayer,
    globals: List<GlobalVar>,
    customFonts: List<String>,
    onUpdate: ((WidgetLayer) -> WidgetLayer) -> Unit,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
    onPickImage: () -> Unit,
    onPickFont: () -> Unit,
) {
    OutlinedTextField(
        value = layer.name,
        onValueChange = { v -> onUpdate { it.withBase(name = v.take(36)) } },
        label = { Text("Layer Name") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    when (layer) {
        is WidgetLayer.TextLayer -> {
            FormulaField("Text", layer.text, onOpenFormula) { v -> onUpdate { (it as WidgetLayer.TextLayer).copy(text = v) } }
            LabeledSlider("Font Size", layer.sizeSp, 8f..72f, "${layer.sizeSp.roundToInt()} sp") { v ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(sizeSp = v) }
            }
            LabeledSlider("Weight", layer.weight.toFloat(), 100f..900f, "${layer.weight}") { v ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(weight = (v / 100f).roundToInt() * 100) }
            }
            ChipSelector("Font", listOf("sans", "serif", "mono", "condensed") + customFonts, layer.fontFamily) { f ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(fontFamily = f) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onPickFont) { Text("Import .ttf/.otf", fontSize = 11.5.sp) }
                OutlinedButton(onClick = { onUpdate { (it as WidgetLayer.TextLayer).copy(text = "${it.text}[c=#E8721C][b]accent[/b][/c]") } }) {
                    Text("+ BBCode", fontSize = 11.5.sp)
                }
            }
            ChipSelector("Align", TextAlignMode.entries.map { it.wire }, layer.align.wire) { a ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(align = TextAlignMode.parse(a)) }
            }
            ChipSelector("Case", TextCaseMode.entries.map { it.wire }, layer.caseMode.wire) { c ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(caseMode = TextCaseMode.parse(c)) }
            }
            LabeledSlider("Curved Arc Radius (0 = straight)", layer.arcRadiusDp, -160f..160f, "${layer.arcRadiusDp.roundToInt()} dp") { v ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(arcRadiusDp = if (kotlin.math.abs(v) < 12f) 0f else v) }
            }
        }
        is WidgetLayer.ShapeLayer -> {
            ChipSelector("Shape", ShapeKind.entries.map { it.wire }, layer.kind.wire) { k ->
                onUpdate { (it as WidgetLayer.ShapeLayer).copy(kind = ShapeKind.parse(k)) }
            }
            if (layer.kind == ShapeKind.ROUND_RECT) {
                LabeledSlider("Corner Radius", layer.cornerRadiusDp, 0f..64f, "${layer.cornerRadiusDp.roundToInt()} dp") { v ->
                    onUpdate { (it as WidgetLayer.ShapeLayer).copy(cornerRadiusDp = v) }
                }
            }
            if (layer.kind == ShapeKind.ARC || layer.kind == ShapeKind.PIE) {
                FormulaField("Start Angle", layer.startAngleDeg, onOpenFormula) { v ->
                    onUpdate { (it as WidgetLayer.ShapeLayer).copy(startAngleDeg = v) }
                }
                FormulaField("Sweep Angle", layer.sweepAngleDeg, onOpenFormula) { v ->
                    onUpdate { (it as WidgetLayer.ShapeLayer).copy(sweepAngleDeg = v) }
                }
            }
            ChipSelector("Clip / Mask Mode", ClipMode.entries.map { it.wire }, layer.clipMode.wire) { m ->
                onUpdate { (it as WidgetLayer.ShapeLayer).copy(clipMode = ClipMode.parse(m)) }
            }
        }
        is WidgetLayer.ProgressLayer -> {
            ChipSelector("Style", ProgressKind.entries.map { it.wire }, layer.kind.wire) { k ->
                onUpdate { (it as WidgetLayer.ProgressLayer).copy(kind = ProgressKind.parse(k)) }
            }
            FormulaField("Value", layer.value, onOpenFormula) { v ->
                onUpdate { (it as WidgetLayer.ProgressLayer).copy(value = v) }
            }
            LabeledSlider("Thickness", layer.thicknessDp, 2f..24f, "${layer.thicknessDp.roundToInt()} dp") { v ->
                onUpdate { (it as WidgetLayer.ProgressLayer).copy(thicknessDp = v) }
            }
            if (layer.kind == ProgressKind.DOTS) {
                FormulaField("Dot Series", layer.dotSeries, onOpenFormula) { v ->
                    onUpdate { (it as WidgetLayer.ProgressLayer).copy(dotSeries = v) }
                }
            }
        }
        is WidgetLayer.ClockLayer -> {
            ChipSelector("Dial Style", ClockStyle.entries.map { it.wire }, layer.style.wire) { s ->
                onUpdate { (it as WidgetLayer.ClockLayer).copy(style = ClockStyle.parse(s)) }
            }
            FormulaField("Dial Label", layer.brandLabel, onOpenFormula) { v ->
                onUpdate { (it as WidgetLayer.ClockLayer).copy(brandLabel = v) }
            }
            FormulaField("Timezone", layer.timezone, onOpenFormula) { v ->
                onUpdate { (it as WidgetLayer.ClockLayer).copy(timezone = v) }
            }
            SwitchRow("Show Date Window", layer.showDate) { b -> onUpdate { (it as WidgetLayer.ClockLayer).copy(showDate = b) } }
            SwitchRow("Show Second Hand", layer.showSeconds) { b -> onUpdate { (it as WidgetLayer.ClockLayer).copy(showSeconds = b) } }
        }
        is WidgetLayer.ChartLayer -> {
            ChipSelector("Chart Type", ChartKind.entries.map { it.wire }, layer.kind.wire) { k ->
                onUpdate { (it as WidgetLayer.ChartLayer).copy(kind = ChartKind.parse(k)) }
            }
            ChipSelector(
                "Source",
                listOf("battery.history", "ram.history", "weather.hourly_temp", "weather.hourly_rain", "weather.daily_max"),
                layer.source,
            ) { s -> onUpdate { (it as WidgetLayer.ChartLayer).copy(source = s) } }
            SwitchRow("Smooth Curve", layer.smooth) { b -> onUpdate { (it as WidgetLayer.ChartLayer).copy(smooth = b) } }
        }
        is WidgetLayer.IconLayer -> {
            FormulaField("Icon Name or svg: Path", layer.icon, onOpenFormula) { v ->
                onUpdate { (it as WidgetLayer.IconLayer).copy(icon = v) }
            }
            Text("Built-in Icons", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (name in VectorIcons.ICON_NAMES.take(24)) {
                    FilterChip(
                        selected = layer.icon == name,
                        onClick = { onUpdate { (it as WidgetLayer.IconLayer).copy(icon = name) } },
                        label = { Text(name, fontSize = 11.sp) },
                    )
                }
            }
        }
        is WidgetLayer.ImageLayer -> {
            FormulaField("Image Source", layer.source, onOpenFormula) { v ->
                onUpdate { (it as WidgetLayer.ImageLayer).copy(source = v) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickImage) { Text("Pick Photo") }
                OutlinedButton(onClick = { onUpdate { (it as WidgetLayer.ImageLayer).copy(source = "\$mi(cover)\$") } }) {
                    Text("Album Art")
                }
            }
            ChipSelector("Mask", ImageMask.entries.map { it.wire }, layer.mask.wire) { m ->
                onUpdate { (it as WidgetLayer.ImageLayer).copy(mask = ImageMask.parse(m)) }
            }
            LabeledSlider("Blur (Frosted FX)", layer.blurRadiusDp, 0f..24f, "${layer.blurRadiusDp.roundToInt()} dp") { b ->
                onUpdate { (it as WidgetLayer.ImageLayer).copy(blurRadiusDp = b) }
            }
            LabeledSlider("Saturation", layer.saturation, 0f..200f, "${layer.saturation.roundToInt()}%") { s ->
                onUpdate { (it as WidgetLayer.ImageLayer).copy(saturation = s) }
            }
            LabeledSlider("Brightness", layer.brightness, -80f..80f, "${layer.brightness.roundToInt()}") { b ->
                onUpdate { (it as WidgetLayer.ImageLayer).copy(brightness = b) }
            }
            SwitchRow("Grayscale", layer.grayscale) { b -> onUpdate { (it as WidgetLayer.ImageLayer).copy(grayscale = b) } }
            SwitchRow("Sepia", layer.sepia) { b -> onUpdate { (it as WidgetLayer.ImageLayer).copy(sepia = b) } }
            SwitchRow("Invert", layer.invert) { b -> onUpdate { (it as WidgetLayer.ImageLayer).copy(invert = b) } }
        }
        is WidgetLayer.CalendarLayer -> {
            SwitchRow("Start Week on Monday", layer.startOnMonday) { b -> onUpdate { (it as WidgetLayer.CalendarLayer).copy(startOnMonday = b) } }
            SwitchRow("Show Month Header", layer.showHeader) { b -> onUpdate { (it as WidgetLayer.CalendarLayer).copy(showHeader = b) } }
            OutlinedTextField(
                value = layer.headerFormat,
                onValueChange = { v -> onUpdate { (it as WidgetLayer.CalendarLayer).copy(headerFormat = v) } },
                label = { Text("Header Format (e.g. MMMM yyyy)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
        is WidgetLayer.StackGroup -> {
            ChipSelector("Direction", listOf("v", "h"), layer.orientation.wire) { d ->
                onUpdate { (it as WidgetLayer.StackGroup).copy(orientation = StackOrientation.parse(d)) }
            }
            ChipSelector("Cross Align", CrossAlign.entries.map { it.wire }, layer.align.wire) { a ->
                onUpdate { (it as WidgetLayer.StackGroup).copy(align = CrossAlign.parse(a)) }
            }
            ChipSelector("Distribute", StackDistribute.entries.map { it.wire }, layer.distribute.wire) { d ->
                onUpdate { (it as WidgetLayer.StackGroup).copy(distribute = StackDistribute.parse(d)) }
            }
            LabeledSlider("Gap", layer.gapDp, 0f..32f, "${layer.gapDp.roundToInt()} dp") { v ->
                onUpdate { (it as WidgetLayer.StackGroup).copy(gapDp = v) }
            }
        }
        is WidgetLayer.OverlapGroup -> {
            SwitchRow("Clip to Bounds", layer.clipToBounds) { b -> onUpdate { (it as WidgetLayer.OverlapGroup).copy(clipToBounds = b) } }
            LabeledSlider("Clip Corner Radius", layer.clipRadiusDp, 0f..48f, "${layer.clipRadiusDp.roundToInt()} dp") { v ->
                onUpdate { (it as WidgetLayer.OverlapGroup).copy(clipRadiusDp = v) }
            }
        }
        is WidgetLayer.KomponentLayer -> {
            Text("Reusable Komponent (${layer.children.size} child layers, ${layer.globals.size} scoped globals)", fontSize = 12.sp)
        }
    }
}

@Composable
private fun LayerPositionSubTab(
    layer: WidgetLayer,
    onNudge: (Int, Int) -> Unit,
    onUpdate: ((WidgetLayer) -> WidgetLayer) -> Unit,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
) {
    val t = layer.transform
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Precision Nudge", fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = { onNudge(-2, 0) }) { Text("←", fontSize = 13.sp) }
            OutlinedButton(onClick = { onNudge(0, -2) }) { Text("↑", fontSize = 13.sp) }
            OutlinedButton(onClick = { onNudge(0, 2) }) { Text("↓", fontSize = 13.sp) }
            OutlinedButton(onClick = { onNudge(2, 0) }) { Text("→", fontSize = 13.sp) }
        }
    }
    Text("9-Point Anchor", fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val grid =
        listOf(
            listOf(Anchor.TOP_LEFT, Anchor.TOP_CENTER, Anchor.TOP_RIGHT),
            listOf(Anchor.CENTER_LEFT, Anchor.CENTER, Anchor.CENTER_RIGHT),
            listOf(Anchor.BOTTOM_LEFT, Anchor.BOTTOM_CENTER, Anchor.BOTTOM_RIGHT),
        )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in grid) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (a in row) {
                    val sel = t.anchor == a
                    Box(
                        modifier =
                            Modifier
                                .size(44.dp, 32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) VidgetsCobalt else VidgetsSurfaceTint)
                                .clickable { onUpdate { it.withBase(transform = t.copy(anchor = a)) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(a.wire.uppercase(), fontSize = 11.sp, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
    FormulaField("X Offset (dp)", t.xDp, onOpenFormula) { v -> onUpdate { it.withBase(transform = t.copy(xDp = v)) } }
    FormulaField("Y Offset (dp)", t.yDp, onOpenFormula) { v -> onUpdate { it.withBase(transform = t.copy(yDp = v)) } }
    SizeSpecPicker("Width", t.width) { s -> onUpdate { it.withBase(transform = t.copy(width = s)) } }
    SizeSpecPicker("Height", t.height) { s -> onUpdate { it.withBase(transform = t.copy(height = s)) } }
    FormulaField("Visibility (1=show, 0=hide)", t.visible, onOpenFormula) { v ->
        onUpdate { it.withBase(transform = t.copy(visible = v)) }
    }
}

@Composable
private fun LayerStyleSubTab(
    layer: WidgetLayer,
    globals: List<GlobalVar>,
    onUpdate: ((WidgetLayer) -> WidgetLayer) -> Unit,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
) {
    val t = layer.transform
    when (layer) {
        is WidgetLayer.TextLayer -> {
            ColorFieldWithSwatches("Text Color", layer.color, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(color = c) }
            }
            LabeledSlider("Shadow Blur", layer.shadow.radiusDp, 0f..16f, "${layer.shadow.radiusDp.roundToInt()} dp") { r ->
                onUpdate { (it as WidgetLayer.TextLayer).copy(shadow = layer.shadow.copy(radiusDp = r)) }
            }
        }
        is WidgetLayer.ShapeLayer -> {
            ChipSelector("Fill Mode", FillMode.entries.map { it.wire }, layer.fill.mode.wire) { m ->
                onUpdate { (it as WidgetLayer.ShapeLayer).copy(fill = layer.fill.copy(mode = FillMode.parse(m))) }
            }
            ColorFieldWithSwatches("Fill Color", layer.fill.color, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ShapeLayer).copy(fill = layer.fill.copy(color = c)) }
            }
            if (layer.fill.mode != FillMode.SOLID && layer.fill.mode != FillMode.NONE) {
                ColorFieldWithSwatches("Gradient End", layer.fill.endColor, globals, onOpenFormula) { c ->
                    onUpdate { (it as WidgetLayer.ShapeLayer).copy(fill = layer.fill.copy(endColor = c)) }
                }
                LabeledSlider("Gradient Angle", layer.fill.angleDeg, 0f..360f, "${layer.fill.angleDeg.roundToInt()}°") { a ->
                    onUpdate { (it as WidgetLayer.ShapeLayer).copy(fill = layer.fill.copy(angleDeg = a)) }
                }
            }
            LabeledSlider("Stroke Width", layer.stroke.widthDp, 0f..12f, "${layer.stroke.widthDp.roundToInt()} dp") { w ->
                onUpdate { (it as WidgetLayer.ShapeLayer).copy(stroke = layer.stroke.copy(widthDp = w)) }
            }
            ChipSelector("Blend Mode", dev.vulcanlauncher.vidgets.model.BlendModeKind.entries.map { it.wire }, layer.blendMode.wire) { b ->
                onUpdate { (it as WidgetLayer.ShapeLayer).copy(blendMode = dev.vulcanlauncher.vidgets.model.BlendModeKind.parse(b)) }
            }
        }
        is WidgetLayer.ProgressLayer -> {
            ColorFieldWithSwatches("Active Fill", layer.fillColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ProgressLayer).copy(fillColor = c) }
            }
            ColorFieldWithSwatches("Track Color", layer.trackColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ProgressLayer).copy(trackColor = c) }
            }
        }
        is WidgetLayer.ClockLayer -> {
            ColorFieldWithSwatches("Accent Pivot", layer.accentColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ClockLayer).copy(accentColor = c) }
            }
            ColorFieldWithSwatches("Hands & Ticks", layer.handColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ClockLayer).copy(handColor = c, tickColor = c) }
            }
        }
        is WidgetLayer.ChartLayer -> {
            ColorFieldWithSwatches("Line Color", layer.strokeColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ChartLayer).copy(strokeColor = c) }
            }
            ColorFieldWithSwatches("Accent Dot", layer.accentColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.ChartLayer).copy(accentColor = c) }
            }
        }
        is WidgetLayer.IconLayer -> {
            ColorFieldWithSwatches("Icon Tint", layer.color, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.IconLayer).copy(color = c) }
            }
        }
        is WidgetLayer.CalendarLayer -> {
            ColorFieldWithSwatches("Today Accent", layer.accentColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.CalendarLayer).copy(accentColor = c) }
            }
            ColorFieldWithSwatches("Day Text", layer.textColor, globals, onOpenFormula) { c ->
                onUpdate { (it as WidgetLayer.CalendarLayer).copy(textColor = c) }
            }
        }
        is WidgetLayer.ImageLayer -> {
            ChipSelector("Blend Mode", dev.vulcanlauncher.vidgets.model.BlendModeKind.entries.map { it.wire }, layer.blendMode.wire) { b ->
                onUpdate { (it as WidgetLayer.ImageLayer).copy(blendMode = dev.vulcanlauncher.vidgets.model.BlendModeKind.parse(b)) }
            }
        }
        else -> Unit
    }
    FormulaField("Rotation (deg)", t.rotationDeg, onOpenFormula) { v -> onUpdate { it.withBase(transform = t.copy(rotationDeg = v)) } }
    FormulaField("Opacity (0-100)", t.opacity, onOpenFormula) { v -> onUpdate { it.withBase(transform = t.copy(opacity = v)) } }
}

@Composable
fun TouchActionSubTab(
    touch: TouchAction,
    globals: List<GlobalVar>,
    installedApps: List<InstalledAppInfo>,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
    onChange: (TouchAction) -> Unit,
) {
    var showAppPicker by remember { mutableStateOf(false) }
    ChipSelector("Tap Action", TouchActionType.entries.map { it.wire }, touch.type.wire) { w ->
        onChange(touch.copy(type = TouchActionType.parse(w)))
    }
    when (touch.type) {
        TouchActionType.LAUNCH_APP -> {
            val label = installedApps.firstOrNull { it.pkg == touch.target }?.label ?: touch.target.ifEmpty { "Choose app..." }
            OutlinedButton(onClick = { showAppPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("App: $label")
            }
        }
        TouchActionType.TOGGLE_GLOBAL, TouchActionType.CYCLE_GLOBAL -> {
            ChipSelector("Target Global", globals.map { it.name }, touch.target) { g -> onChange(touch.copy(target = g)) }
        }
        TouchActionType.SET_GLOBAL -> {
            ChipSelector("Target Global", globals.map { it.name }, touch.target) { g -> onChange(touch.copy(target = g)) }
            FormulaField("New Value (formula ok)", touch.arg, onOpenFormula) { v -> onChange(touch.copy(arg = v)) }
        }
        TouchActionType.VOLUME_STEP -> {
            ChipSelector("Volume Action", listOf("up", "down", "mute"), touch.target.ifEmpty { "up" }) { c ->
                onChange(touch.copy(target = c))
            }
        }
        TouchActionType.SEND_BROADCAST -> {
            OutlinedTextField(
                value = touch.target,
                onValueChange = { onChange(touch.copy(target = it)) },
                label = { Text("Intent Action (e.g. com.example.EVENT)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            FormulaField("Payload Extra (optional)", touch.arg, onOpenFormula) { v ->
                onChange(touch.copy(arg = v))
            }
        }
        TouchActionType.API_CALL -> {
            OutlinedTextField(
                value = touch.target,
                onValueChange = { onChange(touch.copy(target = it)) },
                label = { Text("API Connection ID (e.g. webhook, homeassistant)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            FormulaField("POST Body Override (optional)", touch.arg, onOpenFormula) { v ->
                onChange(touch.copy(arg = v))
            }
        }
        TouchActionType.COUNTER_STEP, TouchActionType.COUNTER_RESET -> {
            OutlinedTextField(
                value = touch.target,
                onValueChange = { onChange(touch.copy(target = it)) },
                label = { Text("Counter Key (e.g. water)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            if (touch.type == TouchActionType.COUNTER_STEP) {
                OutlinedTextField(
                    value = touch.arg.ifEmpty { "1" },
                    onValueChange = { onChange(touch.copy(arg = it)) },
                    label = { Text("Step (+/-)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }
        TouchActionType.TIMER_TOGGLE, TouchActionType.TIMER_RESET -> {
            OutlinedTextField(
                value = touch.target,
                onValueChange = { onChange(touch.copy(target = it)) },
                label = { Text("Timer Key (e.g. focus)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            if (touch.type == TouchActionType.TIMER_TOGGLE) {
                OutlinedTextField(
                    value = touch.arg.ifEmpty { "25" },
                    onValueChange = { onChange(touch.copy(arg = it)) },
                    label = { Text("Duration (minutes)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }
        TouchActionType.MEDIA -> {
            ChipSelector("Media Command", listOf("toggle", "next", "prev"), touch.target.ifEmpty { "toggle" }) { c ->
                onChange(touch.copy(target = c))
            }
        }
        TouchActionType.COPY_TEXT, TouchActionType.OPEN_URL -> {
            FormulaField(if (touch.type == TouchActionType.COPY_TEXT) "Text to Copy" else "HTTPS URL", touch.target, onOpenFormula) { v ->
                onChange(touch.copy(target = v))
            }
        }
        else -> Unit
    }

    if (showAppPicker) {
        var q by remember { mutableStateOf("") }
        val filtered = remember(q, installedApps) {
            if (q.isBlank()) installedApps else installedApps.filter { it.label.contains(q, true) || it.pkg.contains(q, true) }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Choose App") },
            text = {
                Column {
                    OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Search apps") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered) { app ->
                            Text(
                                "${app.label} (${app.pkg})",
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onChange(touch.copy(target = app.pkg, label = "Open ${app.label}"))
                                            showAppPicker = false
                                        }
                                        .padding(vertical = 10.dp),
                                fontSize = 13.sp,
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAppPicker = false }) { Text("Close") } },
        )
    }
}

@Composable
fun BackgroundInspectorTab(
    doc: WidgetDocument,
    installedApps: List<InstalledAppInfo>,
    onSetSize: (Float, Float) -> Unit,
    onMutate: ((WidgetDocument) -> WidgetDocument) -> Unit,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val sizePresets = listOf("1×1" to (80f to 80f), "2×2" to (160f to 160f), "4×1" to (328f to 82f), "4×2" to (328f to 160f), "4×4" to (328f to 328f), "5×2" to (380f to 160f))
        Text("Widget Aspect Size", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            for ((lbl, dim) in sizePresets) {
                val active = kotlin.math.abs(doc.designWidthDp - dim.first) < 8f && kotlin.math.abs(doc.designHeightDp - dim.second) < 8f
                FilterChip(selected = active, onClick = { onSetSize(dim.first, dim.second) }, label = { Text(lbl, fontSize = 11.5.sp) })
            }
        }
        ChipSelector("Surface Fill", FillMode.entries.map { it.wire }, doc.background.fill.mode.wire) { m ->
            onMutate { it.copy(background = it.background.copy(fill = it.background.fill.copy(mode = FillMode.parse(m)))) }
        }
        if (doc.background.fill.mode != FillMode.NONE) {
            ColorFieldWithSwatches("Background Color", doc.background.fill.color, doc.globals, onOpenFormula) { c ->
                onMutate { it.copy(background = it.background.copy(fill = it.background.fill.copy(color = c))) }
            }
            if (doc.background.fill.mode != FillMode.SOLID) {
                ColorFieldWithSwatches("Gradient End", doc.background.fill.endColor, doc.globals, onOpenFormula) { c ->
                    onMutate { it.copy(background = it.background.copy(fill = it.background.fill.copy(endColor = c))) }
                }
            }
        }
        LabeledSlider("Corner Radius", doc.background.cornerRadiusDp, 0f..48f, "${doc.background.cornerRadiusDp.roundToInt()} dp") { r ->
            onMutate { it.copy(background = it.background.copy(cornerRadiusDp = r)) }
        }
        LabeledSlider("Inner Padding", doc.background.paddingDp, 0f..36f, "${doc.background.paddingDp.roundToInt()} dp") { p ->
            onMutate { it.copy(background = it.background.copy(paddingDp = p)) }
        }
        ChipSelector("Scale Mode", ScaleMode.entries.map { it.wire }, doc.scaleMode.wire) { s ->
            onMutate { it.copy(scaleMode = ScaleMode.parse(s)) }
        }
        HorizontalDivider()
        Text("Root Widget Tap Action", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        TouchActionSubTab(doc.rootTouch, doc.globals, installedApps, onOpenFormula) { next ->
            onMutate { it.copy(rootTouch = next) }
        }
    }
}

@Composable
fun GlobalsInspectorTab(
    doc: WidgetDocument,
    onUpdateGlobal: (String, String) -> Unit,
    onAddGlobal: (GlobalVar) -> Unit,
    onRemoveGlobal: (String) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Reusable variables (\$gv(name)\$)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Global", fontSize = 12.sp)
            }
        }
        if (doc.globals.isEmpty()) {
            Text("No globals yet. Add a Color, Text, Number, Switch, or Timezone global to tweak your widget in 1 tap.", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        for (g in doc.globals) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(VidgetsSurfaceTint).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${g.label}  ·  gv(${g.name})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    IconButton(onClick = { onRemoveGlobal(g.name) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete global", modifier = Modifier.size(16.dp))
                    }
                }
                when (g.type) {
                    GlobalType.SWITCH -> {
                        val checked = g.value.equals("true", true) || g.value == "1"
                        SwitchRow("Enabled", checked) { onUpdateGlobal(g.name, if (it) "true" else "false") }
                    }
                    GlobalType.COLOR -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            for (hex in SWATCH_HEXES) {
                                ColorDot(hex, g.value.equals(hex, true)) { onUpdateGlobal(g.name, hex) }
                            }
                        }
                        OutlinedTextField(
                            value = g.value,
                            onValueChange = { onUpdateGlobal(g.name, it) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    GlobalType.TIMEZONE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            for (tz in WORLD_TIMEZONES) {
                                FilterChip(
                                    selected = g.value == tz.tzId,
                                    onClick = { onUpdateGlobal(g.name, tz.tzId) },
                                    label = { Text(tz.code, fontSize = 11.sp) },
                                )
                            }
                        }
                    }
                    else -> {
                        OutlinedTextField(
                            value = g.value,
                            onValueChange = { onUpdateGlobal(g.name, it) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(GlobalType.COLOR) }
        var defVal by remember { mutableStateOf("#E8721C") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Global Variable") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. accent)") }, singleLine = true)
                    ChipSelector("Type", GlobalType.entries.map { it.wire }, type.wire) { w ->
                        type = GlobalType.parse(w)
                        defVal =
                            when (type) {
                                GlobalType.COLOR -> "#E8721C"
                                GlobalType.SWITCH -> "true"
                                GlobalType.NUMBER -> "10"
                                GlobalType.TIMEZONE -> "Asia/Kolkata"
                                else -> "Hello"
                            }
                    }
                    OutlinedTextField(value = defVal, onValueChange = { defVal = it }, label = { Text("Default Value") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = name.trim().lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
                        if (clean.isNotEmpty()) {
                            onAddGlobal(GlobalVar(clean, type, clean.replaceFirstChar { it.uppercase() }, defVal))
                            showAdd = false
                        }
                    },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataInspectorTab(
    doc: WidgetDocument,
    ctx: FormulaContext,
    offlineOnly: Boolean,
    onRefreshNow: () -> Unit,
    onOpenAiTweak: () -> Unit,
    onCopyShareLink: () -> Unit,
    onExportVwgt: () -> Unit,
) {
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Detected Data Dependencies", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (badge in deps.summaryBadges()) {
                Box(modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(VidgetsSurfaceTint).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(badge, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Text(
            if (offlineOnly) "Offline-only mode is ON — network formulas use cached values."
            else if (deps.needsNetwork) "This widget uses optional network data (Open-Meteo / RSS / JSON)."
            else "100% offline — zero network requests will be made for this widget.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRefreshNow) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Refresh Data", fontSize = 12.sp)
            }
            Button(onClick = onOpenAiTweak) {
                Text("Tweak with AI", fontSize = 12.sp)
            }
        }
        HorizontalDivider()
        Text("Share & Export", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCopyShareLink) { Text("Copy Share Link", fontSize = 12.sp) }
            OutlinedButton(onClick = onExportVwgt) { Text("Export .vwgt", fontSize = 12.sp) }
        }
        HorizontalDivider()
        Text(
            "Live snapshot · Battery ${ctx.batteryPct}% · RAM ${ctx.ramPct}% · Weather: ${ctx.weather?.let { "${it.city} ${it.tempC.roundToInt()}°C" } ?: "not fetched"}",
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddLayerSheet(
    savedKomponents: List<WidgetLayer.KomponentLayer>,
    onDismiss: () -> Unit,
    onPick: (WidgetLayer) -> Unit,
) {
    val entries =
        listOf(
            "Text" to "Clock, date, formula, BBCode rich text, or curved arc" to { WidgetLayer.TextLayer(text = "\$df(HH:mm)\$", sizeSp = 24f) },
            "Shape" to "Rect, circle, arc, star, rhombus, gradient, or clip mask" to { WidgetLayer.ShapeLayer() },
            "Progress" to "Ring, arc, linear bar, segmented, or dots" to { WidgetLayer.ProgressLayer() },
            "Analog Clock" to "Braun, Swiss, Minimal, or Dots dial" to { WidgetLayer.ClockLayer() },
            "Monthly Calendar" to "Full month grid with today badge & event dots" to { WidgetLayer.CalendarLayer() },
            "Chart / Sparkline" to "Area, line, or bar chart (RAM, battery, weather)" to { WidgetLayer.ChartLayer() },
            "Icon / SVG" to "50+ built-in icons or custom svg: path" to { WidgetLayer.IconLayer() },
            "Image / Album Art" to "Local photo, https:// URL, or live \$mi(cover)\$ + blur FX" to { WidgetLayer.ImageLayer() },
            "Stack Group" to "Vertical or horizontal auto-layout flow" to { WidgetLayer.StackGroup() },
            "Overlap Group" to "Anchored container with clipping & transforms" to { WidgetLayer.OverlapGroup(transform = dev.vulcanlauncher.vidgets.model.LayerTransform(width = SizeSpec.Fixed(120f), height = SizeSpec.Fixed(80f))) },
            "Komponent" to "Reusable sub-widget with scoped Globals" to { WidgetLayer.KomponentLayer() },
        ) +
            savedKomponents.map { k ->
                ("Komponent · ${k.name}" to "Saved reusable module (${k.children.size} layers)") to { k.deepCloneWithNewIds() }
            }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = VidgetsSurface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Add Layer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(entries) { (meta, factory) ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPick(factory())
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp),
                    ) {
                        Text(meta.first, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(meta.second, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ----- Reusable compact inspector controls -----

@Composable
private fun FormulaField(
    label: String,
    value: String,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
    onChange: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = if (value.contains('$')) FontFamily.Monospace else FontFamily.Default),
        )
        IconButton(onClick = { onOpenFormula(label, value, onChange) }) {
            Icon(Icons.Default.Functions, contentDescription = "Edit formula", tint = VidgetsCobalt)
        }
    }
}

@Composable
private fun ColorFieldWithSwatches(
    label: String,
    value: String,
    globals: List<GlobalVar>,
    onOpenFormula: (String, String, (String) -> Unit) -> Unit,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FormulaField(label, value, onOpenFormula, onChange)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            for (g in globals.filter { it.type == GlobalType.COLOR }) {
                FilterChip(
                    selected = value == "\$gv(${g.name})\$",
                    onClick = { onChange("\$gv(${g.name})\$") },
                    label = { Text("gv(${g.name})", fontSize = 11.sp) },
                )
            }
            for (hex in SWATCH_HEXES) {
                ColorDot(hex, value.equals(hex, true)) { onChange(hex) }
            }
        }
    }
}

@Composable
private fun ColorDot(hex: String, selected: Boolean, onClick: () -> Unit) {
    val c = Color(FormulaEngine.parseHexColor(hex) ?: 0xFF1A1B1D.toInt())
    Box(
        modifier =
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(c)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) VidgetsCobalt else Color(0x44000000), CircleShape)
                .clickable(onClick = onClick),
    )
}

@Composable
private fun ChipSelector(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            for (opt in options) {
                FilterChip(
                    selected = selected.equals(opt, true),
                    onClick = { onSelect(opt) },
                    label = { Text(opt, fontSize = 11.5.sp) },
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: String, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(display, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SizeSpecPicker(label: String, spec: SizeSpec, onChange: (SizeSpec) -> Unit) {
    val mode =
        when (spec) {
            is SizeSpec.Fixed -> "fixed"
            SizeSpec.MatchParent -> "match"
            SizeSpec.WrapContent -> "wrap"
            is SizeSpec.Percent -> "pct"
        }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ChipSelector(label, listOf("wrap", "match", "fixed", "pct"), mode) { next ->
            onChange(
                when (next) {
                    "match" -> SizeSpec.MatchParent
                    "fixed" -> SizeSpec.Fixed(100f)
                    "pct" -> SizeSpec.Percent(50f)
                    else -> SizeSpec.WrapContent
                },
            )
        }
        if (spec is SizeSpec.Fixed) {
            LabeledSlider("$label (dp)", spec.dp, 8f..360f, "${spec.dp.roundToInt()} dp") { onChange(SizeSpec.Fixed(it)) }
        } else if (spec is SizeSpec.Percent) {
            LabeledSlider("$label (%)", spec.pct, 10f..100f, "${spec.pct.roundToInt()}%") { onChange(SizeSpec.Percent(it)) }
        }
    }
}
