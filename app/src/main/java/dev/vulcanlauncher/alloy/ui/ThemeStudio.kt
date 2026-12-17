package dev.vulcanlauncher.alloy.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.IconOverride
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.ThemeWidgets
import dev.vulcanlauncher.alloy.ui.theme.AlloyCanvas
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperLine
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.AlloyWell
import kotlin.math.roundToInt
import kotlin.random.Random

internal val WALL_NAMES = listOf("Stillwater", "Petal press", "Silk dunes")
internal val CLOCK_NAMES = listOf("Almanac", "Day card", "Bold")
private const val MAX_OVERRIDES = 64

private enum class ThemeTab(val label: String) { Themes("Themes"), Widgets("Widgets"), Icons("Icons"), Wallpaper("Wallpaper") }

private sealed interface ThemeSheet {
    data object Detail : ThemeSheet
    data object Setup : ThemeSheet
    data object Share : ThemeSheet
}

private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

private fun hex(s: String?): Color = runCatching { Color(android.graphics.Color.parseColor(s)) }.getOrDefault(AlloyOutline)

private fun widgetsLine(t: AlloyTheme) = listOfNotNull(CLOCK_NAMES.getOrNull(t.widget)?.takeIf { !t.clockHidden }, "Music".takeIf { !t.musicHidden }).joinToString(" + ").ifEmpty { "Hidden" }

/** An app's own style; an empty override is dropped, and at most [MAX_OVERRIDES] apps keep one. */
private fun AlloyTheme.withOverride(id: String, f: (IconOverride) -> IconOverride): AlloyTheme? {
    val o = f(overrides[id] ?: IconOverride())
    if (o == IconOverride()) return copy(overrides = overrides - id)
    if (id !in overrides && overrides.size >= MAX_OVERRIDES) return null
    return copy(overrides = overrides + (id to o))
}

/** The glyphs a preview shows: the user's own apps first, then samples. */
private fun previewGlyphs(apps: List<ThemedApp>): List<String> =
    (apps.map { it.glyph } + listOf("instagram", "spotify", "gmail", "github", "google_phone", "google_messages", "firefox", "telegram")).distinct().take(8)

/**
 * Theme sets: a matching wallpaper, clock and music widgets and icon style. Starter sets, saved sets and a
 * standalone editor for each part; links and scans of `/open#theme=` land in [received].
 */
@Composable
internal fun ThemeStudio(
    vm: AlloyViewModel,
    ctx: FormulaContext,
    received: AlloyTheme?,
    wallpaperIsLive: Boolean,
    onScan: () -> Unit,
    onClose: () -> Unit,
) {
    val tvm: ThemeViewModel = viewModel()
    val t by tvm.theme.collectAsState()
    val saved by tvm.saved.collectAsState()
    val apps by tvm.apps.collectAsState()
    var tab by rememberSaveable { mutableStateOf(ThemeTab.Themes) }
    var sheet by remember { mutableStateOf<ThemeSheet?>(null) }
    var confirmWallpaper by remember { mutableStateOf(false) }
    val report: (String) -> Unit = { vm.showMessage(it) }
    val exportTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) tvm.exportIcons(t, uri, report) }
    BackHandler(onBack = onClose)

    // Switching never loses edits: an unsaved set is kept in My sets first.
    fun switchTo(next: AlloyTheme) {
        if (!tvm.isKept()) {
            tvm.saveSet()
            report("Kept your changes to “${t.name}” in My sets")
        }
        tvm.update(next)
    }
    val update: (AlloyTheme) -> Unit = tvm::update
    val glyphs = remember(apps) { previewGlyphs(apps) }

    Box(Modifier.fillMaxSize().background(AlloyCanvas)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(onClick = onClose, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = AlloyInk) }
                }
                Text("Themes", style = AlloyType.BarTitle, color = AlloyInk, modifier = Modifier.weight(1f).padding(start = 4.dp))
                Pill("Scan", Icons.Default.QrCodeScanner, onClick = onScan)
            }
            Tabs(ThemeTab.entries.map { it.label }, tab.ordinal, Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { tab = ThemeTab.entries[it] }
            val scroll = rememberScrollState()
            LaunchedEffect(tab) { scroll.scrollTo(0) }
            Column(Modifier.weight(1f).verticalScroll(scroll).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
                when (tab) {
                    ThemeTab.Themes ->
                        ThemesTab(t, saved, tvm, onOpen = { sheet = ThemeSheet.Detail }, onPick = { next -> switchTo(next); sheet = ThemeSheet.Detail })
                    ThemeTab.Widgets ->
                        WidgetsEditor(t, tvm, vm, ctx, glyphs, update)
                    ThemeTab.Icons ->
                        IconsEditor(t, tvm, apps, update, report, onExport = { exportTree.launch(null) })
                    ThemeTab.Wallpaper ->
                        WallpaperEditor(t, tvm, vm, ctx, glyphs, update, onSet = { confirmWallpaper = true })
                }
            }
        }
    }

    when (sheet) {
        ThemeSheet.Detail ->
            AlloySheet({ sheet = null }) { close ->
                DetailBody(
                    t, tvm, vm, ctx, glyphs, saved,
                    onUpdate = update,
                    onEdit = { target ->
                        tab = target
                        close()
                    },
                    onSetup = { sheet = ThemeSheet.Setup },
                    onShare = { sheet = ThemeSheet.Share },
                )
            }
        ThemeSheet.Setup ->
            AlloySheet({ sheet = null }) {
                SetupBody(
                    t, vm,
                    onWallpaper = { confirmWallpaper = true },
                    onExport = { exportTree.launch(null) },
                    onShortcuts = {
                        tab = ThemeTab.Icons
                        sheet = null
                    },
                )
            }
        ThemeSheet.Share -> AlloySheet({ sheet = null }) { ShareBody(t, report) }
        null -> {}
    }

    if (received != null) {
        AlloySheet(vm::dismissIncomingTheme) { close ->
            Text("Shared with you", style = AlloyType.Meta)
            Text(received.name, style = AlloyType.SheetTitle, modifier = Modifier.padding(top = 4.dp))
            HomePreview(received, tvm, vm, ctx, glyphs, Modifier.padding(top = 16.dp).width(220.dp).align(Alignment.CenterHorizontally))
            Text(
                "${WALL_NAMES.getOrElse(received.wall) { "" }} · ${widgetsLine(received)} · ${cap(received.finish)} icons",
                style = AlloyType.Meta,
                modifier = Modifier.padding(top = 14.dp),
            )
            CopperButton("Use this set", null, {
                switchTo(received)
                tvm.saveSet(received)
                tab = ThemeTab.Themes
                close()
            }, Modifier.padding(top = 18.dp))
            Text("It's added to My sets. Nothing on your Home screen changes until you set it up.", style = AlloyType.Small, modifier = Modifier.padding(top = 10.dp))
        }
    }

    if (confirmWallpaper) {
        AlertDialog(
            onDismissRequest = { confirmWallpaper = false },
            containerColor = AlloySurface,
            title = { Text("Replace your Home screen wallpaper?", style = AlloyType.Callout, color = AlloyInk) },
            text = {
                Text(
                    "Alloy sets “${WALL_NAMES.getOrElse(t.wall) { "" }}” in ${t.wallPalette ?: t.palette} as your Home screen wallpaper. Your lock screen stays as it is." +
                        if (wallpaperIsLive) " This replaces Alloy's live wallpaper." else "",
                    style = AlloyType.Body,
                )
            },
            confirmButton = {
                TextButton({
                    confirmWallpaper = false
                    tvm.setHomeWallpaper(t, report)
                }) { Text("Set wallpaper", style = AlloyType.Pill, color = AlloyCopperText) }
            },
            dismissButton = { TextButton({ confirmWallpaper = false }) { Text("Cancel", style = AlloyType.Pill, color = AlloyInkMuted) } },
        )
    }
}

/** The way into Themes from the main shelves: the current set's wallpaper with its name. */
@Composable
internal fun ThemeEntryCard(onOpen: () -> Unit) {
    val tvm: ThemeViewModel = viewModel()
    val t by tvm.theme.collectAsState()
    val wall by produceState<Bitmap?>(null, t.wall, t.seed, t.horizon, t.palette, t.wallPalette) { value = tvm.wallpaper(t, 270, 270) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AlloySurface).border(1.dp, AlloyOutline, RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(AlloySurfaceTint)) {
            wall?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("Themes", style = AlloyType.WidgetName)
            Text("Match your wallpaper, widgets and icons · ${t.name}", style = AlloyType.Meta, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = AlloyInkMuted, modifier = Modifier.padding(end = 6.dp))
    }
}

// ---------- Themes tab ----------

@Composable
private fun ThemesTab(t: AlloyTheme, saved: List<AlloyTheme>, tvm: ThemeViewModel, onOpen: () -> Unit, onPick: (AlloyTheme) -> Unit) {
    val wall by produceState<Bitmap?>(null, t.wall, t.seed, t.horizon, t.palette, t.wallPalette) { value = tvm.wallpaper(t, 720, 420) }
    Box(
        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(26.dp)).background(AlloySurfaceTint).clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "Current set, ${t.name}. Open" },
    ) {
        wall?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0x99000000))))
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("Current set", style = AlloyType.Small, color = Color.White.copy(alpha = 0.85f))
                Text(t.name, style = AlloyType.AddedTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = AlloyInk)
            }
        }
    }
    Section("Starter sets")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(ThemeCodec.starters, key = { "s_" + it.name }) { s -> SetCard(s, s == t, tvm) { onPick(s) } } }
    Section("My sets")
    if (saved.isEmpty()) {
        Text("Save a set from its preview to find it here.", style = AlloyType.Body)
    } else {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(saved, key = { "m_" + it.name }) { s -> SetCard(s, s == t, tvm) { onPick(s) } } }
    }
    Text("Choose a set, then open any editor above to make it yours. Your changes save as you go.", style = AlloyType.Small, modifier = Modifier.padding(top = 18.dp))
}

@Composable
private fun SetCard(t: AlloyTheme, selected: Boolean, tvm: ThemeViewModel, onClick: () -> Unit) {
    val wall by produceState<Bitmap?>(null, t) { value = tvm.wallpaper(t, 300, 380) }
    Column(Modifier.width(140.dp).selectable(selected, role = Role.Button, onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(20.dp)).background(AlloySurfaceTint)
                .border(if (selected) 2.dp else 1.dp, if (selected) AlloyCopper else AlloyOutline, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            wall?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in listOf(listOf("instagram", "spotify"), listOf("gmail", "github"))) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { ThemedIcon(t, it, tvm, 40.dp) } }
                }
            }
        }
        Text(t.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
    }
}

// ---------- Preview ----------

/** The set on a phone screen: its wallpaper, clock and music widgets and a row of the user's icons. */
@Composable
private fun HomePreview(t: AlloyTheme, tvm: ThemeViewModel, vm: AlloyViewModel, ctx: FormulaContext, glyphs: List<String>, modifier: Modifier = Modifier, plain: Boolean = false) {
    BoxWithConstraints(modifier.aspectRatio(9f / 19f).clip(RoundedCornerShape(24.dp)).background(AlloySurfaceTint).border(1.dp, AlloyInk.copy(alpha = 0.08f), RoundedCornerShape(24.dp))) {
        val mw = maxWidth
        val wPx = with(LocalDensity.current) { mw.roundToPx() }.coerceIn(120, 720)
        val wall by produceState<Bitmap?>(null, t.wall, t.seed, t.horizon, t.palette, t.wallPalette, wPx) { value = tvm.wallpaper(t, wPx, wPx * 19 / 9) }
        wall?.let { Image(it.asImageBitmap(), contentDescription = "Wallpaper preview", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (!plain) {
            val pad = mw * 0.07f
            Column(Modifier.fillMaxSize().padding(start = pad, end = pad, top = pad * 1.6f, bottom = pad * 1.2f)) {
                if (!t.clockHidden) {
                    val clock = remember(t.name, t.palette, t.clockPalette, t.widget, t.hours, t.weather) { ThemeWidgets.clock(t) }
                    WidgetPicture(clock, ctx, vm, Modifier.fillMaxWidth().aspectRatio(clock.designWidthDp / clock.designHeightDp.coerceAtLeast(1f)))
                }
                Spacer(Modifier.weight(1f))
                if (!t.musicHidden) {
                    val music = remember(t.name, t.palette, t.musicPalette, t.player, t.opacity) { ThemeWidgets.music(t) }
                    WidgetPicture(music, ctx, vm, Modifier.fillMaxWidth().aspectRatio(music.designWidthDp / music.designHeightDp.coerceAtLeast(1f)))
                    Spacer(Modifier.height(pad))
                }
                val icon = (mw - pad * 2) / 4 - 6.dp
                for (row in glyphs.chunked(4)) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) { row.forEach { ThemedIcon(t, it, tvm, icon) } }
                }
            }
        }
    }
}

@Composable
private fun ThemedIcon(t: AlloyTheme, id: String, tvm: ThemeViewModel, size: Dp, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceIn(32, 256)
    val bmp by produceState<Bitmap?>(null, t, id, px) { value = tvm.icon(t, id, px) }
    Box(modifier.size(size)) { bmp?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) } }
}

// ---------- Detail, setup and share sheets ----------

@Composable
private fun ColumnScope.DetailBody(
    t: AlloyTheme,
    tvm: ThemeViewModel,
    vm: AlloyViewModel,
    ctx: FormulaContext,
    glyphs: List<String>,
    saved: List<AlloyTheme>,
    onUpdate: (AlloyTheme) -> Unit,
    onEdit: (ThemeTab) -> Unit,
    onSetup: () -> Unit,
    onShare: () -> Unit,
) {
    var name by remember { mutableStateOf(t.name) }
    val isSaved = t in saved
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t.name, style = AlloyType.SheetTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Pill(if (isSaved) "Saved ✓" else "Save", null) { if (!isSaved) tvm.saveSet(t).also { vm.showMessage("“${t.name}” is in My sets") } }
    }
    HomePreview(t, tvm, vm, ctx, glyphs, Modifier.padding(top = 16.dp).width(220.dp).align(Alignment.CenterHorizontally))
    OutlinedTextField(
        value = name,
        onValueChange = { v ->
            name = v.take(48)
            if (name.isNotBlank()) onUpdate(t.copy(name = name))
        },
        label = { Text("Name") },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    )
    Section("Palette", t.palette)
    Tones(t.palette) { onUpdate(t.copy(palette = it)) }
    Spacer(Modifier.height(14.dp))
    DetailRow("Wallpaper", WALL_NAMES.getOrElse(t.wall) { "" }) { onEdit(ThemeTab.Wallpaper) }
    DetailRow("Widgets", widgetsLine(t)) { onEdit(ThemeTab.Widgets) }
    DetailRow("Icons", cap(t.finish)) { onEdit(ThemeTab.Icons) }
    CopperButton("Set up home screen", null, onSetup, Modifier.padding(top = 18.dp))
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
        TextButton(onShare) { Text("Share set", style = AlloyType.Pill, color = AlloyCopperText) }
        if (isSaved) TextButton({ tvm.deleteSet(t.name) }) { Text("Remove from My sets", style = AlloyType.Pill, color = AlloyInkMuted) }
    }
}

@Composable
private fun DetailRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(AlloySurfaceTint).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = AlloyType.Label, modifier = Modifier.weight(1f))
        Text("$value  ›", style = AlloyType.Meta)
    }
}

@Composable
private fun ColumnScope.SetupBody(t: AlloyTheme, vm: AlloyViewModel, onWallpaper: () -> Unit, onExport: () -> Unit, onShortcuts: () -> Unit) {
    Text("Set up home screen", style = AlloyType.SheetTitle)
    Text("Alloy does what Android allows. Your launcher handles the rest.", style = AlloyType.Body, modifier = Modifier.padding(top = 6.dp))
    Step("Wallpaper", "${WALL_NAMES.getOrElse(t.wall) { "" }} in ${t.wallPalette ?: t.palette}. Alloy asks before changing it.") { Pill("Set wallpaper", null, onClick = onWallpaper) }
    for ((label, hidden, doc) in listOf(Triple("Clock widget", t.clockHidden, { ThemeWidgets.clock(t) }), Triple("Music widget", t.musicHidden, { ThemeWidgets.music(t) }))) {
        if (hidden) {
            Step(label, "Hidden in this set.") {}
        } else {
            Step(label, if (label.startsWith("Music")) "Shows what's playing once Alloy has notification access in Settings." else "${CLOCK_NAMES.getOrElse(t.widget) { "" }}, styled with the set.") {
                Pill("Add to Home", null) { vm.enableOnHome(doc()) }
                TextButton({ vm.saveToLibrary(doc()) }) { Text("Save", style = AlloyType.Pill, color = AlloyInkMuted) }
            }
        }
    }
    Step("App icons", "Choose an installed Alloy pack in your launcher's icon pack settings to style existing apps. Shortcuts add separate icons. Export saves PNGs and the theme recipe.") {
        Pill("Export pack", null, onClick = onExport)
        TextButton(onShortcuts) { Text("Shortcuts", style = AlloyType.Pill, color = AlloyInkMuted) }
    }
}

@Composable
private fun Step(title: String, detail: String, actions: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(AlloySurfaceTint).padding(16.dp)) {
        Text(title, style = AlloyType.Label)
        Text(detail, style = AlloyType.Small, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

@Composable
private fun ColumnScope.ShareBody(t: AlloyTheme, report: (String) -> Unit) {
    val context = LocalContext.current
    val link = remember(t) { ThemeCodec.link(t) }
    val qr = remember(link) { runCatching { QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 0, 0) }.getOrNull() }
    Text("Share “${t.name}”", style = AlloyType.SheetTitle)
    Text("Scan with Alloy on another phone, or open the link. It holds only this set's choices.", style = AlloyType.Body, modifier = Modifier.padding(top = 6.dp))
    if (qr != null) {
        Canvas(Modifier.padding(top = 18.dp).size(240.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp).semantics { contentDescription = "Code for ${t.name}" }) {
            val c = size.width / qr.width
            for (y in 0 until qr.height) for (x in 0 until qr.width) if (qr.get(x, y)) drawRect(AlloyInk, Offset(x * c, y * c), Size(c + 0.5f, c + 0.5f))
        }
    } else {
        Text("This set is too detailed for a code. Share the link instead.", style = AlloyType.Small, modifier = Modifier.padding(top = 14.dp))
    }
    CopperButton("Share link", null, {
        runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link), t.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }, Modifier.padding(top = 18.dp))
    TextButton({
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(t.name, link))
        report("Link copied for “${t.name}”")
    }, Modifier.align(Alignment.CenterHorizontally)) { Text("Copy link", style = AlloyType.Pill, color = AlloyCopperText) }
}

// ---------- Editors ----------

@Composable
private fun EditorHeader(title: String, onReset: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AlloyType.AddedTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        TextButton(onReset) { Text("Reset", style = AlloyType.Pill, color = AlloyInkMuted) }
    }
}

/** Palette choice for one part: its own palette, or follow the set's. */
@Composable
private fun PartPalette(own: String?, setPalette: String, following: String, onPick: (String?) -> Unit) {
    Section("Palette", own ?: setPalette)
    Tones(own ?: setPalette) { onPick(it) }
    if (own != null) TextButton({ onPick(null) }) { Text("Use $following colors", style = AlloyType.Pill, color = AlloyCopperText) }
    else Text("✓ Following $following colors", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ColumnScope.WallpaperEditor(t: AlloyTheme, tvm: ThemeViewModel, vm: AlloyViewModel, ctx: FormulaContext, glyphs: List<String>, update: (AlloyTheme) -> Unit, onSet: () -> Unit) {
    HomePreview(t, tvm, vm, ctx, glyphs, Modifier.width(200.dp).align(Alignment.CenterHorizontally), plain = true)
    EditorHeader("Wallpaper") { tvm.baseOf(t).let { b -> update(t.copy(wall = b.wall, seed = b.seed, horizon = b.horizon, wallPalette = b.wallPalette)) } }
    Section("Design")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WALL_NAMES.forEachIndexed { i, name ->
            Option(name, t.wall == i, Modifier.weight(1f), { update(t.copy(wall = i)) }) {
                val b by produceState<Bitmap?>(null, i, t.palette, t.wallPalette, t.seed) { value = tvm.wallpaper(t.copy(wall = i), 160, 200) }
                b?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
        }
    }
    SliderRow("Composition", t.horizon, 38..66, "%") { update(t.copy(horizon = it)) }
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        var seed by remember(t.seed) { mutableStateOf(t.seed.toString()) }
        OutlinedTextField(
            value = seed,
            onValueChange = { v ->
                seed = v.filter(Char::isDigit).take(6)
                seed.toIntOrNull()?.let { update(t.copy(seed = it.coerceIn(0, 999_999))) }
            },
            label = { Text("Seed") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f).onFocusChanged {
                if (!it.isFocused && seed.isEmpty()) seed = t.seed.toString()
            },
        )
        Pill("Shuffle", null, Modifier.padding(start = 12.dp)) { update(t.copy(seed = Random.nextInt(0, 1_000_000))) }
    }
    PartPalette(t.wallPalette, t.palette, "theme") { update(t.copy(wallPalette = it)) }
    CopperButton("Set as wallpaper", null, onSet, Modifier.padding(top = 20.dp))
    Text("Sets your Home screen only. Alloy asks first.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ColumnScope.WidgetsEditor(t: AlloyTheme, tvm: ThemeViewModel, vm: AlloyViewModel, ctx: FormulaContext, glyphs: List<String>, update: (AlloyTheme) -> Unit) {
    var part by rememberSaveable { mutableStateOf(0) }
    HomePreview(t, tvm, vm, ctx, glyphs, Modifier.width(200.dp).align(Alignment.CenterHorizontally))
    Tabs(listOf("Clock", "Music"), part, Modifier.padding(top = 18.dp)) { part = it }
    val base = tvm.baseOf(t)
    if (part == 0) {
        EditorHeader("Clock") { update(t.copy(widget = base.widget, hours = base.hours, weather = base.weather, clockHidden = base.clockHidden, clockPalette = base.clockPalette)) }
        Section("Style")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CLOCK_NAMES.forEachIndexed { i, name ->
                Option(name, t.widget == i, Modifier.weight(1f), { update(t.copy(widget = i)) }) {
                    Text(
                        "9:41",
                        style = if (i == 0) AlloyType.BarTitle else if (i == 2) AlloyType.AddedTitle else AlloyType.Callout,
                        color = AlloyInk,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
        Tabs(listOf("24 hour", "12 hour"), t.hours, Modifier.padding(top = 14.dp)) { update(t.copy(hours = it)) }
        Tabs(listOf("Weather on", "Off"), t.weather, Modifier.padding(top = 10.dp)) { update(t.copy(weather = it)) }
        PartPalette(t.clockPalette, t.palette, "theme") { update(t.copy(clockPalette = it)) }
        HideToggle(t.clockHidden) { update(t.copy(clockHidden = it)) }
        if (!t.clockHidden) WidgetActions(vm) { ThemeWidgets.clock(t) }
    } else {
        EditorHeader("Music player") { update(t.copy(player = base.player, opacity = base.opacity, musicHidden = base.musicHidden, musicPalette = base.musicPalette)) }
        Tabs(listOf("Artwork", "Minimal"), t.player, Modifier.padding(top = 4.dp)) { update(t.copy(player = it)) }
        SliderRow("Background", t.opacity, 50..100, "%") { update(t.copy(opacity = it)) }
        PartPalette(t.musicPalette, t.palette, "theme") { update(t.copy(musicPalette = it)) }
        HideToggle(t.musicHidden) { update(t.copy(musicHidden = it)) }
        if (!t.musicHidden) {
            WidgetActions(vm) { ThemeWidgets.music(t) }
            Text("Shows what's playing once Alloy has notification access in Settings.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun HideToggle(hidden: Boolean, onChange: (Boolean) -> Unit) {
    TextButton({ onChange(!hidden) }, Modifier.padding(top = 6.dp)) { Text(if (hidden) "Show widget in this set" else "Hide widget in this set", style = AlloyType.Pill, color = AlloyInkMuted) }
}

/** Puts the set's widget on Home (pin request, through the same path as the Gallery) or into My widgets. */
@Composable
private fun WidgetActions(vm: AlloyViewModel, doc: () -> dev.vulcanlauncher.alloy.model.WidgetDocument) {
    CopperButton("Add to Home", null, { vm.enableOnHome(doc()) }, Modifier.padding(top = 14.dp))
    TextButton({ vm.saveToLibrary(doc()) }, Modifier.fillMaxWidth()) { Text("Save to My widgets", style = AlloyType.Pill, color = AlloyCopperText) }
}

@Composable
private fun IconsEditor(t: AlloyTheme, tvm: ThemeViewModel, apps: List<ThemedApp>, update: (AlloyTheme) -> Unit, report: (String) -> Unit, onExport: () -> Unit) {
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    val app = apps.firstOrNull { it.glyph == target }
    val shown = remember(apps) { apps.map { it.glyph }.distinct().take(12).ifEmpty { previewGlyphs(emptyList()) } }
    // A grid of the user's own apps in the current style.
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AlloySurfaceTint).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in shown.chunked(4)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { row.forEach { ThemedIcon(t, it, tvm, 56.dp) } }
    }
    if (apps.isEmpty()) Text("Alloy has no matching icons for your apps yet; showing samples.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
    Section("Style")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Chip("Entire pack", target == null) { target = null } }
        items(apps.distinctBy { it.glyph }, key = { it.glyph }) { a ->
            Chip(a.label, target == a.glyph, leading = { ThemedIcon(t, a.glyph, tvm, 22.dp) }) { target = a.glyph }
        }
    }
    val id = target
    val ov = id?.let { t.overrides[it] }
    fun edit(f: (IconOverride) -> IconOverride) {
        if (id == null) return
        val next = t.withOverride(id, f)
        if (next == null) report("Up to $MAX_OVERRIDES apps can have their own style") else update(next)
    }
    EditorHeader(app?.label ?: "Icon pack") {
        if (id == null) tvm.baseOf(t).let { b -> update(t.copy(finish = b.finish, iconsRadius = b.iconsRadius, iconsWeight = b.iconsWeight, variation = b.variation, iconsPalette = b.iconsPalette, appColors = b.appColors)) }
        else update(t.copy(overrides = t.overrides - id))
    }
    Section("Finish")
    val finish = ov?.finish ?: t.finish
    for (row in ThemeCodec.finishes.chunked(4)) {
        Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { f ->
                Option(cap(f), finish == f, Modifier.weight(1f), { if (id == null) update(t.copy(finish = f)) else edit { it.copy(finish = f) } }) {
                    ThemedIcon(if (id == null) t.copy(finish = f) else t.withOverride(id) { it.copy(finish = f) } ?: t, id ?: shown.first(), tvm, 44.dp, Modifier.align(Alignment.Center))
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    SliderRow("Corner radius", ov?.radius ?: t.iconsRadius, 0..50, "") { v -> if (id == null) update(t.copy(iconsRadius = v)) else edit { it.copy(radius = v) } }
    SliderRow("Stroke weight", ov?.weight ?: t.iconsWeight, 10..30, "", scale = 10) { v -> if (id == null) update(t.copy(iconsWeight = v)) else edit { it.copy(weight = v) } }
    if (id == null && !t.appColors) SliderRow("Variety", t.variation, 0..100, "%") { update(t.copy(variation = it)) }
    if (id == null) {
        Section("Icon colors")
        Tabs(listOf("Palette", "App defaults"), if (t.appColors) 1 else 0) {
            update(t.copy(appColors = it == 1))
        }
        if (t.appColors) {
            Text("Each app uses its own color unless you customize it.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
        } else {
            PartPalette(t.iconsPalette, t.palette, "theme") { update(t.copy(iconsPalette = it)) }
        }
        CopperButton("Export icon pack", null, onExport, Modifier.padding(top = 20.dp))
        TextButton({ tvm.refreshShortcuts(t, report) }, Modifier.fillMaxWidth()) { Text("Restyle shortcuts on Home", style = AlloyType.Pill, color = AlloyCopperText) }
        Text(
            "In Vulcan, select an installed pack under Look & feel → Icon pack. Export saves PNGs and theme.json to a folder. Shortcuts add separate icons.",
            style = AlloyType.Small,
            modifier = Modifier.padding(top = 4.dp),
        )
    } else {
        val defaultColor = ThemeCodec.defaultAppColor(id)
        val usePack = ov?.palette == null && ov?.color == null
        Section("Icon color", ThemeCodec.iconColor(t, id))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Follow pack", usePack) { edit { it.copy(palette = null, color = null) } }
            Chip("App default", ov?.color == defaultColor, leading = {
                Box(Modifier.size(16.dp).background(hex(defaultColor), RoundedCornerShape(8.dp)))
            }) { edit { it.copy(palette = null, color = defaultColor) } }
        }
        var custom by remember(id, ov?.color, ov?.palette, t.appColors, t.iconsPalette, t.palette, t.variation) {
            mutableStateOf(ThemeCodec.iconColor(t, id))
        }
        OutlinedTextField(
            value = custom, singleLine = true, label = { Text("Custom color · #RRGGBB") },
            onValueChange = { input ->
                custom = "#" + input.filter { it in "0123456789abcdefABCDEF" }.take(6)
                if (custom.length == 7) edit { it.copy(color = custom, palette = null) }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        )
        Section("Choose a palette", ov?.palette)
        Tones(ov?.palette.orEmpty()) { p -> edit { it.copy(palette = p, color = null) } }
        if (app != null) {
            CopperButton("Add themed ${app.label} to Home", null, { tvm.pinShortcut(t, app, report) }, Modifier.padding(top = 20.dp))
            Text("Your launcher adds it as a shortcut that opens ${app.label}; some launchers mark it with a small badge.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// ---------- Small parts ----------

@Composable
private fun Section(title: String, value: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = AlloyType.Label, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = AlloyType.Meta)
    }
}

/** A segmented row in a sand well; the selected segment is lifted on the surface. */
@Composable
private fun Tabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AlloyWell).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(if (on) AlloySurface else Color.Transparent).selectable(on, role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = AlloyType.Pill, color = if (on) AlloyInk else AlloyInkMuted, maxLines = 1) }
        }
    }
}

@Composable
private fun Pill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = AlloyCopperSoft, border = BorderStroke(1.dp, AlloyCopperLine), modifier = modifier) {
        Row(Modifier.height(40.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = AlloyCopperText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = AlloyType.Pill, color = AlloyCopperText)
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, leading: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(CircleShape).background(if (selected) AlloyInk else AlloySurfaceTint).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = AlloyType.Pill, color = if (selected) AlloySurface else AlloyInk, maxLines = 1)
    }
}

@Composable
private fun Option(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, preview: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Column(modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(AlloySurfaceTint)
                .border(if (selected) 2.dp else 1.dp, if (selected) AlloyCopper else AlloyOutline, RoundedCornerShape(16.dp)),
        ) { preview() }
        Text(label, style = AlloyType.Small, color = if (selected) AlloyInk else AlloyInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 6.dp))
    }
}

/** A slider that commits when the finger lifts, so the preview re-renders once per change. [scale] divides the shown value. */
@Composable
private fun SliderRow(label: String, value: Int, range: IntRange, suffix: String, scale: Int = 1, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = if (scale == 1) v.roundToInt().toString() else "%.1f".format(v / scale)
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = AlloyType.Label, modifier = Modifier.weight(1f))
        Text(shown + suffix, style = AlloyType.Meta)
    }
    Slider(
        value = v,
        onValueChange = { v = it },
        onValueChangeFinished = { onChange(v.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        modifier = Modifier.semantics { contentDescription = label },
    )
}

/** All palettes as four-colour dots; [selected] is ringed in copper. */
@Composable
private fun Tones(selected: String, onPick: (String) -> Unit) {
    val names = remember { ThemeCodec.palettes.keys.toList() }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(names, key = { it }) { n ->
            val colors = ThemeCodec.palettes[n].orEmpty().take(4).map(::hex)
            val on = n == selected
            Box(
                Modifier.size(48.dp).clip(CircleShape).border(2.dp, if (on) AlloyCopper else Color.Transparent, CircleShape).padding(4.dp)
                    .selectable(on, role = Role.RadioButton) { onPick(n) }
                    .semantics { contentDescription = n },
            ) {
                Canvas(Modifier.fillMaxSize().clip(CircleShape)) {
                    colors.forEachIndexed { i, c -> drawArc(c, 270f + i * 90f, 90f, useCenter = true) }
                }
            }
        }
    }
}
