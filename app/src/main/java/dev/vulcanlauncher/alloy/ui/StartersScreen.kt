package dev.vulcanlauncher.alloy.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.data.BundledPicture
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.Ink
import dev.vulcanlauncher.alloy.ui.theme.Muted
import dev.vulcanlauncher.alloy.ui.theme.ProvideField
import dev.vulcanlauncher.alloy.ui.theme.Soft

/** What Starters shows and what the person has chosen there; kept by the shell so it survives tab switches. */
internal class StartersInput(
    val state: AlloyUiState,
    val theme: AlloyTheme,
    val configuring: Boolean,
    val kind: StarterKind,
    val query: String,
    val does: String?,
    val iconPalette: String,
    val apps: List<ThemedApp>,
    val placedIds: Map<String, Int>,
    val liveId: String?,
)

/**
 * A standalone picker, on white, for one kind of piece: a search field behind its icon, and the built-in looks as
 * full-width color bands, the wallpapers in two tall columns, the widgets at their real relative size, and one band per
 * icon style. A launcher filling a slot sees only widgets, under "Choose a widget".
 */
@Composable
internal fun StartersScreen(
    input: StartersInput,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onDoes: (String?) -> Unit,
    onIconPalette: (String) -> Unit,
    onChoosePhoto: () -> Unit,
    onResetIcons: () -> Unit,
    onLook: (List<AlloyLook>, Int) -> Unit,
    onPiece: (WidgetDocument) -> Unit,
    onStill: (Int) -> Unit,
    onPicture: (BundledPicture) -> Unit = {},
    onIconStyle: (AlloyTheme) -> Unit,
) {
    val state = input.state
    var searching by rememberSaveable { mutableStateOf(input.query.isNotEmpty()) }
    var pendingPicture by remember { mutableStateOf<BundledPicture?>(null) }
    BackHandler(enabled = !input.configuring) {
        if (searching) {
            searching = false
            onQuery("")
        } else {
            onBack()
        }
    }
    val lookNames = remember(state.looks) { state.looks.associate { it.first to it.second.name } }
    fun lookOf(id: String) = state.meta[id]?.second?.let(lookNames::get)
    fun doesOf(id: String) = state.meta[id]?.first.orEmpty()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        if (input.configuring) 24.dp else 16.dp

    BoxWithConstraints(Modifier.fillMaxSize().background(Ground), contentAlignment = Alignment.TopCenter) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val lookLayout = when {
            screenWidth < 600.dp -> LookBandLayout.PHONE
            screenWidth > screenHeight -> LookBandLayout.LANDSCAPE
            else -> LookBandLayout.PORTRAIT
        }
        val lookMinHeight = when (lookLayout) {
            LookBandLayout.PHONE -> screenWidth * 0.73f
            LookBandLayout.PORTRAIT -> (screenWidth * 0.50f).coerceAtMost(screenHeight * 0.44f).coerceAtLeast(240.dp)
            LookBandLayout.LANDSCAPE -> ((screenHeight - 112.dp) / 2f).coerceAtLeast(200.dp)
        }
        Crossfade(input.kind, animationSpec = tween(180), label = "kind", modifier = Modifier.fillMaxSize()) { kind ->
            val edge = kind == StarterKind.LOOKS || kind == StarterKind.ICONS
            val pad = if (edge) 0.dp else 20.dp
            val headPad = if (edge && lookLayout != LookBandLayout.PHONE) (screenWidth * 0.05f).coerceAtLeast(20.dp) else 20.dp
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (kind == StarterKind.WIDGETS) 4 else 2),
                    contentPadding = PaddingValues(start = pad, end = pad, bottom = bottom),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (edge) 0.dp else 26.dp),
                    modifier = (if (edge) Modifier.fillMaxSize() else Modifier.capWidth().fillMaxHeight()).imePadding(),
                ) {
                    item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier.statusBarsPadding()
                                .then(if (edge) Modifier.displayCutoutPadding() else Modifier)
                                .padding(start = headPad - pad, end = headPad - pad, bottom = if (edge) 16.dp else 0.dp),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!input.configuring) BackAction(onBack)
                                Text(
                                    pickerTitle(kind, input.configuring),
                                    style = AlloyType.TitleSmall,
                                    modifier = Modifier.weight(1f).padding(top = 8.dp, start = if (input.configuring) 2.dp else 4.dp),
                                )
                                IconAction(Icons.Outlined.Search, "Search looks and pieces", { searching = !searching || input.query.isNotEmpty() })
                            }
                            if (searching) SearchField(input.query, onQuery)
                            when (kind) {
                                StarterKind.WALLPAPERS, StarterKind.WIDGETS -> {
                                    val chips = remember(state.gallery, state.meta, kind) {
                                        doesChips(state.gallery.filter { (it.kind == DocumentKind.WALLPAPER) == (kind == StarterKind.WALLPAPERS) }.map { doesOf(it.id) })
                                    }
                                    if (chips.isNotEmpty()) {
                                        ChipRow(Modifier.padding(top = 8.dp).bleed(20.dp)) {
                                            item("all") { Chip("All", input.does == null) { onDoes(null) } }
                                            items(chips, key = { it }) { d -> Chip(cap(d), input.does == d) { onDoes(d) } }
                                        }
                                    }
                                }
                                StarterKind.ICONS -> ChipRow(Modifier.padding(top = 8.dp).bleed(headPad)) {
                                    items(iconPaletteChips(input.theme), key = { "p_$it" }) { p ->
                                        Chip(p.ifEmpty { "Default" }, input.iconPalette == p, leading = { PaletteWheel(p, 20.dp) }) { onIconPalette(p) }
                                    }
                                }
                                StarterKind.LOOKS -> {}
                            }
                        }
                    }
                    if (!state.loaded) return@LazyVerticalGrid
                    when (kind) {
                        StarterKind.LOOKS -> looks(input, ctx, vm, tvm, lookLayout, lookMinHeight, ::doesOf, onLook)
                        StarterKind.WALLPAPERS -> wallpapers(input, ctx, vm, tvm, ::lookOf, ::doesOf, onPiece, onStill, { pendingPicture = it }, onChoosePhoto)
                        StarterKind.WIDGETS -> widgets(input, ctx, vm, ::lookOf, ::doesOf, onPiece)
                        StarterKind.ICONS -> iconBands(input, tvm, onIconStyle, onResetIcons)
                    }
                }
            }
        }
        StatusBarCover(Ground)
        pendingPicture?.let { pic ->
            AlertDialog(
                onDismissRequest = { pendingPicture = null },
                containerColor = Ground,
                title = { Text("Set ${pic.name} as your wallpaper?", style = AlloyType.State, color = Ink) },
                text = {
                    Column {
                        AssetPicture(
                            pic.assetPath,
                            720,
                            Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(20.dp)),
                        )
                        Text(
                            "Alloy sets this as your Home screen wallpaper. Your lock screen stays as it is.",
                            style = AlloyType.Body,
                            color = Ink,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        pendingPicture = null
                        onPicture(pic)
                    }) { Text("Set wallpaper", style = AlloyType.Action, color = Ink) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingPicture = null }) { Text("Cancel", style = AlloyType.Action, color = Muted) }
                },
            )
        }
    }
}

private enum class LookBandLayout { PHONE, PORTRAIT, LANDSCAPE }

private fun pickerTitle(kind: StarterKind, configuring: Boolean): String = when {
    configuring -> "Choose a widget"
    kind == StarterKind.LOOKS -> "Choose a preset"
    else -> kind.label
}

/** The short line on a look band: "2 widgets · Sticker icons". */
private fun shortPlateLine(l: AlloyLook): String =
    listOfNotNull(
        l.widgets.size.takeIf { it > 0 }?.let { if (it == 1) "1 widget" else "$it widgets" },
        l.icons?.let { "${iconsName(it)} icons" },
    ).joinToString(" · ")

/** Runs [by] past the parent's side padding, so a scrolling row reaches the screen's edges. */
private fun Modifier.bleed(by: Dp) = layout { m, c ->
    val p = m.measure(c.copy(minWidth = 0, maxWidth = c.maxWidth + 2 * by.roundToPx()))
    layout(c.maxWidth, p.height) { p.place(-by.roundToPx(), 0) }
}

/** "Live wallpaper, 2 widgets, Sticker icons" */
internal fun plateLine(l: AlloyLook): String =
    listOfNotNull(
        when (l.wallpaper) {
            is LookWallpaper.Preset, is LookWallpaper.Doc -> "Live wallpaper"
            is LookWallpaper.Still -> "Still wallpaper"
            is LookWallpaper.Picture -> "Picture wallpaper"
            null -> null
        },
        l.widgets.size.takeIf { it > 0 }?.let { if (it == 1) "1 widget" else "$it widgets" },
        l.icons?.let { "${iconsName(it)} icons" },
    ).joinToString(", ")

private fun LazyGridScope.looks(
    input: StartersInput,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    layout: LookBandLayout,
    minHeight: Dp,
    doesOf: (String) -> List<String>,
    onLook: (List<AlloyLook>, Int) -> Unit,
) {
    val state = input.state
    val docs = state.gallery.associateBy { it.id }
    // A look is found by its name, its palette and what its pieces are and do.
    val list = filterStarters(state.looks.map { it.second }, input.query, null, { emptyList() }) { l ->
        val ids = l.widgets.mapNotNull { (it as? LookWidget.Preset)?.id } + listOfNotNull((l.wallpaper as? LookWallpaper.Preset)?.id)
        searchText(l.name, l.palette, l.icons?.finish, *ids.flatMap { id -> listOfNotNull(docs[id]?.name, docs[id]?.let(::gridLabel)) + doesOf(id) }.toTypedArray())
    }
    items(list, key = { "l_${it.name}" }, span = { GridItemSpan(maxLineSpan) }) { l ->
        val r = remember(l) { vm.resolve(l) }
        LookPlate(l, r, ctx, vm, tvm, layout, minHeight) { onLook(list, list.indexOf(l)) }
    }
    if (list.isEmpty()) noMatch(input.query, StarterKind.LOOKS)
}

/**
 * A look in Starters as a full-width band in its field. On a phone the title and 2×2 icons sit left with the phone
 * cropped on the right; a portrait tablet puts four icons in a row under the title; landscape puts the title left,
 * icons in the middle and the preview on the right. Words set the height, so large text grows the band.
 */
@Composable
private fun LookPlate(
    l: AlloyLook,
    r: ResolvedLook,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    layout: LookBandLayout,
    minHeight: Dp,
    onClick: () -> Unit,
) {
    val f = remember(l.palette) { fieldOf(l.palette) }
    ProvideField(Color(f.field), Color(f.ink), instant = true) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().heightIn(min = minHeight).background(Color(f.field)).clipToBounds()
                .clickable(role = Role.Button, onClickLabel = "Open ${l.name}", onClick = onClick),
        ) {
            val w = maxWidth
            val ink = Color(f.ink)
            val line = remember(l) { shortPlateLine(l) }
            when (layout) {
                LookBandLayout.PHONE -> {
                    val phoneW = w * 0.39f
                    val padH = w * 0.056f
                    val phoneEnd = w * 0.055f
                    Box(Modifier.matchParentSize()) {
                        Phone(
                            lookSpec(l, r), phoneW, ctx, vm, tvm,
                            Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true)
                                .padding(end = phoneEnd).offset(y = w * 0.07f),
                        )
                    }
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = minHeight)
                            .padding(start = padH, end = padH, top = w * 0.06f, bottom = w * 0.05f),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.width((w - phoneW - padH - phoneEnd - w * 0.03f).coerceAtLeast(w * 0.3f))) {
                            Text(l.name, style = AlloyType.TitleSmall, color = ink)
                            if (line.isNotEmpty()) Text(
                                line, style = AlloyType.RowSmall, color = ink.copy(alpha = 0.78f),
                                modifier = Modifier.padding(top = w * 0.024f),
                            )
                        }
                        if (l.icons != null) {
                            val icon = w * 0.142f
                            val gap = w * 0.012f
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                                for (row in LOOK_GLYPHS.take(4).chunked(2)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                        row.forEach { ThemedIcon(r.theme, it, tvm, icon) }
                                    }
                                }
                            }
                        }
                    }
                }
                LookBandLayout.PORTRAIT -> {
                    val phoneW = (w * 0.28f).coerceAtMost(240.dp)
                    val padH = w * 0.05f
                    val phoneEnd = w * 0.06f
                    Box(Modifier.matchParentSize()) {
                        Phone(
                            lookSpec(l, r), phoneW, ctx, vm, tvm,
                            Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true)
                                .padding(end = phoneEnd).offset(y = w * 0.04f),
                        )
                    }
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = minHeight)
                            .padding(start = padH, end = padH, top = w * 0.045f, bottom = w * 0.045f),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.width((w - phoneW - padH - phoneEnd - w * 0.04f).coerceAtLeast(w * 0.35f))) {
                            Text(l.name, style = AlloyType.Title, color = ink)
                            if (line.isNotEmpty()) Text(
                                line, style = AlloyType.Body, color = ink.copy(alpha = 0.78f),
                                modifier = Modifier.padding(top = w * 0.01f),
                            )
                        }
                        if (l.icons != null) {
                            val icon = (w * 0.095f).coerceAtMost(76.dp)
                            val gap = w * 0.012f
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                LOOK_GLYPHS.take(4).forEach { ThemedIcon(r.theme, it, tvm, icon) }
                            }
                        }
                    }
                }
                LookBandLayout.LANDSCAPE -> {
                    val phoneW = minOf(w * 0.14f, minHeight * 0.56f)
                    val phoneEnd = w * 0.08f
                    val padH = w * 0.05f
                    val icon = (w * 0.066f).coerceAtMost(84.dp)
                    val gap = w * 0.01f
                    Box(Modifier.matchParentSize()) {
                        Phone(
                            lookSpec(l, r), phoneW, ctx, vm, tvm,
                            Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true)
                                .padding(end = phoneEnd).offset(y = w * 0.019f),
                        )
                    }
                    if (l.icons != null) {
                        Box(Modifier.matchParentSize()) {
                            Row(
                                Modifier.align(Alignment.CenterStart).offset(x = w * 0.39f),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) { LOOK_GLYPHS.take(4).forEach { ThemedIcon(r.theme, it, tvm, icon) } }
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = minHeight)
                            .padding(start = padH, end = phoneW + phoneEnd + w * 0.02f, top = w * 0.03f, bottom = w * 0.03f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Column(Modifier.width((w * 0.32f).coerceAtLeast(w * 0.22f))) {
                            Text(l.name, style = AlloyType.Title, color = ink)
                            if (line.isNotEmpty()) Text(
                                line, style = AlloyType.RowSmall, color = ink.copy(alpha = 0.78f),
                                modifier = Modifier.padding(top = w * 0.01f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.wallpapers(
    input: StartersInput,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    lookOf: (String) -> String?,
    doesOf: (String) -> List<String>,
    onPiece: (WidgetDocument) -> Unit,
    onStill: (Int) -> Unit,
    onPicture: (BundledPicture) -> Unit,
    onChoosePhoto: () -> Unit,
) {
    item(key = "choose_photo", span = { GridItemSpan(maxLineSpan) }) {
        PrimaryButton("Choose a photo", onChoosePhoto, Modifier.fillMaxWidth())
    }
    val all = wallItems(input.state.gallery, input.state.pictures)
    val list = filterStarters(all, input.query, input.does, { if (it is WallItem.Live) doesOf(it.doc.id) else emptyList() }) {
        when (it) {
            is WallItem.Live -> searchText(it.doc.name, "live wallpaper", lookOf(it.doc.id), *doesOf(it.doc.id).toTypedArray())
            is WallItem.Picture -> searchText(it.pic.name, "picture wallpaper", it.pic.lookId)
            is WallItem.Still -> searchText(WALL_NAMES[it.scene], "still wallpaper", input.theme.palette)
        }
    }
    items(
        list,
        key = {
            when (it) {
                is WallItem.Live -> "wl_${it.doc.id}"
                is WallItem.Picture -> "wp_${it.pic.id}"
                is WallItem.Still -> "ws_${it.scene}"
            }
        },
    ) { w ->
        when (w) {
            is WallItem.Live -> WallTile(w.doc.name, "Live", "Live now".takeIf { w.doc.id == input.liveId }, { onPiece(w.doc) }) { m ->
                WidgetPicture(w.doc, ctx, vm, m, contentScale = ContentScale.Crop)
            }
            is WallItem.Picture -> WallTile(w.pic.name, "Artwork", null, { onPicture(w.pic) }) { m ->
                AssetPicture(w.pic.assetPath, 480, m)
            }
            is WallItem.Still -> WallTile(WALL_NAMES[w.scene], "Still", null, { onStill(w.scene) }) { m ->
                StillPicture(input.theme.copy(wall = w.scene), tvm, 360, 640, m)
            }
        }
    }
    if (list.isEmpty()) noMatch(input.query, StarterKind.WALLPAPERS)
}

@Composable
private fun WallTile(name: String, kind: String, status: String?, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 4.dp)).clickable(role = Role.Button, onClick = onClick)) {
        picture(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(20.dp)))
        Text(name, style = AlloyType.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 10.dp))
        if (status != null) StateText(status, true, onField = false, Modifier.padding(start = 2.dp, top = 2.dp))
        else Text(kind, style = AlloyType.RowSmall, color = Muted, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
    }
}

private fun LazyGridScope.widgets(
    input: StartersInput,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    lookOf: (String) -> String?,
    doesOf: (String) -> List<String>,
    onPiece: (WidgetDocument) -> Unit,
) {
    val builtins = input.state.gallery.filter { it.kind != DocumentKind.WALLPAPER }
    val all =
        if (input.configuring) {
            pickerWidgets(builtins, input.state.userPresets, input.state.placedWidgets.map { it.document })
        } else {
            builtins
        }
    val list = filterStarters(all, input.query, input.does, { doesOf(it.id) }) { d -> searchText(d.name, gridLabel(d), lookOf(d.id), *doesOf(d.id).toTypedArray()) }
    // Each widget takes its Home width in cells: a 4-wide one fills the row, 2×2 ones sit in pairs.
    items(list, key = { "g_${it.id}" }, span = { GridItemSpan(cellSpan(it).let { s -> if (s == 3) 4 else s.coerceAtLeast(2) }) }) { doc ->
        Column(Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 4.dp)).clickable(role = Role.Button, onClick = { onPiece(doc) })) {
            WidgetPicture(doc, ctx, vm, Modifier.fillMaxWidth().aspectRatio(docAspect(doc)))
            Text(doc.name, style = AlloyType.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 10.dp))
            if (doc.id in input.placedIds) StateText("On Home", true, onField = false, Modifier.padding(start = 2.dp, top = 2.dp))
            else Text(listOfNotNull(gridLabel(doc), lookOf(doc.id)).joinToString(" · "), style = AlloyType.RowSmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
        }
    }
    if (list.isEmpty()) noMatch(input.query, StarterKind.WIDGETS)
}

// The band colors cycle through the mock's palettes, so neighbouring styles never share a color.
private val BAND_PALETTES = listOf("Sunny Side", "Coast", "Candy Shop", "Lagoon", "Arcade", "Desert", "Monsoon", "Sakura", "Dusk", "Graphite")

private fun LazyGridScope.iconBands(input: StartersInput, tvm: ThemeViewModel, onIconStyle: (AlloyTheme) -> Unit, onResetIcons: () -> Unit) {
    val state = input.state
    val t = input.theme
    val usedBy = state.looks.groupBy({ it.second.icons?.finish }, { it.second.name })
    val list = ThemeCodec.finishes.filter { f -> matches(input.query, searchText(f, "icons", *usedBy[f].orEmpty().toTypedArray())) }
    item(key = "original_icons", span = { GridItemSpan(maxLineSpan) }) {
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp), contentAlignment = Alignment.Center) {
            SecondaryButton("Keep original app icons", onResetIcons, Modifier.capWidth())
        }
    }
    items(list, key = { "f_$it" }, span = { GridItemSpan(maxLineSpan) }) { f ->
        val styled = withIconStyle(t, f, input.iconPalette)
        val inUse = t.finish == f && t.iconStyle == null && iconPaletteOf(t) == input.iconPalette
        val field = remember(f) { fieldOf(BAND_PALETTES[ThemeCodec.finishes.indexOf(f) % BAND_PALETTES.size]) }
        val ink = Color(field.ink)
        Box(
            Modifier.fillMaxWidth().background(Color(field.field)).clickable(role = Role.Button, onClickLabel = "Use ${cap(f)} icons") { onIconStyle(styled) },
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(cap(f), style = AlloyType.Heading1, color = ink, modifier = Modifier.weight(1f))
                    if (inUse) androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink) { StateText("In use", true, onField = true) }
                }
                usedBy[f]?.firstOrNull()?.let { Text("From $it", style = AlloyType.RowSmall, color = ink.copy(alpha = 0.78f), modifier = Modifier.padding(top = 2.dp)) }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    previewGlyphs(input.apps).take(4).forEach { ThemedIcon(styled, it, tvm, 76.dp) }
                }
            }
        }
    }
    if (list.isEmpty()) noMatch(input.query, StarterKind.ICONS)
}

private fun LazyGridScope.noMatch(query: String, kind: StarterKind) {
    item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
        Text(
            if (query.isBlank()) "Nothing here yet." else "Nothing in ${kind.label} matches “${query.trim()}”.",
            style = AlloyType.Body, color = Muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        )
    }
}

/** One search over names, what pieces do, sizes ("4x2") and looks. Opens focused. */
@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val request = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (value.isEmpty()) runCatching { request.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 52.dp).clip(CircleShape).background(Soft).padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted, modifier = Modifier.padding(end = 10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Search looks and pieces", style = AlloyType.Body, color = Muted)
            BasicTextField(
                value, onChange,
                singleLine = true,
                textStyle = AlloyType.Body.copy(color = Ink),
                cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(request).semantics { contentDescription = "Search looks and pieces" },
            )
        }
        if (value.isNotEmpty()) TextAction("Clear", { onChange("") }, color = Muted)
        else Spacer(Modifier.width(12.dp))
    }
}
