package dev.vulcanlauncher.alloy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import dev.vulcanlauncher.alloy.ui.theme.ProvideField

/** Everything Your screen needs from the shell. */
internal class YourScreenInput(
    val state: AlloyUiState,
    val theme: AlloyTheme,
    val rows: List<ScreenRow>,
    val mine: List<WidgetDocument>,
    val placedIds: Map<String, Int>,
    val liveId: String?,
    val stillHome: Boolean?,
    val pictureOn: Boolean,
    val iconsOnPhone: Boolean,
    val photoPreview: android.graphics.Bitmap? = null,
) {
    /** Removing a widget that is on Home would leave that copy with nothing to edit it from. */
    fun canRemove(id: String) = id !in placedIds && id != liveId && mine.any { it.id == id }
}

/**
 * Your screen, the builder on the look's field: Alloy, Scan and Settings up top, the phone drawn from what is really on
 * it (dashed gaps where a piece is missing), the Wallpaper, Widgets and Icons rows, a preset banner, then the controls
 * for what is on the phone and the looks saved for later.
 */
@Composable
internal fun YourScreen(
    input: YourScreenInput,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onSettings: () -> Unit,
    onScan: () -> Unit,
    onColors: () -> Unit,
    onAddStep: (Int) -> Unit,
    onAdd: (WidgetDocument) -> Unit,
    onRow: (ScreenRow) -> Unit,
    onSaved: (Int) -> Unit,
    onStarters: (StarterKind?) -> Unit,
) {
    val state = input.state
    val setup = state.setup
    val look = setup?.look
    val r = remember(look) { look?.let(vm::resolve) }
    val (spec, on) = rememberHomeSpec(input, vm, onStarters = onStarters, onAddStep = onAddStep, onRow = onRow)
    val empty = setup == null && !hasOnPhone(input)

    // The row slid open to show Delete, by its list key; one at a time.
    var swiped by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    fun swipe(key: String, label: String, onDelete: () -> Unit) = SwipeDelete(
        swiped == key,
        { swiped = if (it) key else null },
        {
            swiped = null
            pendingDelete = label to onDelete
        },
    )

    val title: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            ScreenTitle("Your screen")
            val sub = when {
                on != null -> piecesLine(on)
                empty -> "Start with any piece. Add the rest later."
                else -> "Tap a piece to change it."
            }
            Text(sub, style = AlloyType.Sub, color = quiet(), modifier = Modifier.padding(top = 8.dp))
        }
    }
    val preview: @Composable (Dp) -> Unit = { width ->
        Phone(
            spec, width, ctx, vm, tvm,
            description = if (empty) "Your phone, with nothing from Alloy yet" else "Your phone: ${on?.let(::piecesLine) ?: "what Alloy put on it"}",
        )
    }
    val toolbar: @Composable () -> Unit = { HeaderRow(onScan, onSettings) }
    Box(Modifier.fillMaxSize()) {
        LookPanes(toolbar, title, preview) { split, titleAbove ->
            val entries = remember(split, input.rows, setup, on, r) {
                if (split && setup != null && on != null && r != null) lookRows(input.rows, setup, on, r)
                else input.rows.map { LookRow(it) }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = if (split) Arrangement.Center else Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!titleAbove) item(key = "head") {
                    Column(Modifier.capWidth().then(if (split) Modifier else Modifier.statusBarsPadding())) {
                        if (!split) HeaderRow(onScan, onSettings)
                        title()
                    }
                }
                if (!split) item(key = "phone") {
                    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                        preview(phoneWidth(182.dp, 484.dp))
                    }
                }
                item(key = "choices") { ChoicesBlock(input, split, ctx, vm, tvm, onStarters) }
                item(key = "colors") {
                    Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                        SecondaryButton("Colors", onColors, Modifier.capWidth().padding(horizontal = 22.dp), wheel = colorChoice(input.theme))
                    }
                }
                if (!empty) {
                    item(key = "on_title") { SectionTitle("On your phone", Modifier.capWidth().padding(horizontal = 22.dp)) }
                    items(entries, key = { if (it.suggested) "suggested_${it.step}" else "row_${it.row.kind}_${it.row.id}" }) { entry ->
                        val row = entry.row
                        val doc = entry.preview ?: input.mine.firstOrNull { it.id == row.id }
                        val key = "row_${row.kind}_${row.id}"
                        ListRow(
                            row.name, row.detail,
                            // Alloy can't edit a downloaded picture, so its row opens nothing.
                            onClick = when {
                                entry.suggested -> ({ onAddStep(requireNotNull(entry.step)) })
                                row.kind == RowKind.PICTURE -> null
                                else -> ({ if (swiped != null) swiped = null else onRow(row) })
                            },
                            modifier = Modifier.animateItem().capWidth(),
                            inset = 22.dp,
                            delete = if (!entry.suggested && input.canRemove(row.id)) swipe(key, row.name) { vm.deletePreset(row.id) } else null,
                            thumb = { PieceThumb(row.kind, doc, input.theme, ctx, vm, tvm, input.photoPreview) },
                            trailing = {
                                when {
                                    entry.step != null ->
                                        MiniButton(if (row.kind == RowKind.WIDGET) "Add" else "Set", { onAddStep(entry.step) })
                                    !row.on && doc != null && (row.kind == RowKind.WIDGET || row.kind == RowKind.LIVE_WALLPAPER) ->
                                        MiniButton(if (row.kind == RowKind.WIDGET) "Add" else "Set", { onAdd(doc) })
                                    row.status != null -> StateText(row.status, row.on, onField = true)
                                }
                            },
                        )
                    }
                }
                if (state.savedLooks.isNotEmpty()) {
                    item(key = "saved_title") { SectionTitle("Saved for later", Modifier.capWidth().padding(horizontal = 22.dp)) }
                    items(state.savedLooks.size, key = { "saved_${state.savedLooks[it].name}" }) { i ->
                        val l = state.savedLooks[i]
                        val lr = remember(l) { vm.resolve(l) }
                        val key = "saved_${l.name}"
                        ListRow(
                            l.name, lookLine(l),
                            onClick = { if (swiped != null) swiped = null else onSaved(i) },
                            modifier = Modifier.animateItem().capWidth(),
                            inset = 22.dp,
                            delete = swipe(key, l.name) {
                                vm.removeSavedLook(l.name)
                                vm.showMessage("Removed \"${l.name}\"")
                            },
                            thumb = { Phone(lookSpec(l, lr), 26.dp, ctx, vm, tvm) },
                        )
                    }
                }
                item(key = "end") { Spacer(Modifier.height(8.dp).widthIn(max = MaxContent)) }
            }
        }
        StatusBarCover(LocalField.current.field)
        pendingDelete?.let { (label, confirm) ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text("Remove \"$label\"?", style = AlloyType.Heading2) },
                text = { Text("This permanently removes it from Alloy.", style = AlloyType.Body) },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        pendingDelete = null
                        confirm()
                    }) { Text("Remove", style = AlloyType.Action) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { pendingDelete = null }) {
                        Text("Cancel", style = AlloyType.Action)
                    }
                },
            )
        }
    }
}

@Composable
private fun HeaderRow(onScan: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Alloy", style = AlloyType.Heading2, modifier = Modifier.weight(1f))
        TextAction("Scan", onScan, icon = Icons.Outlined.QrCodeScanner)
        IconAction(Icons.Outlined.Settings, "Settings", onSettings)
    }
}

/** Wallpaper, Widgets and Icons always show, independent of a look, with the preset banner under them. */
@Composable
private fun ChoicesBlock(
    input: YourScreenInput,
    split: Boolean,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onStarters: (StarterKind?) -> Unit,
) {
    val theme = input.theme
    val active = activeWallOf(input)
    val placed = remember(input.state.placedWidgets) {
        input.state.placedWidgets.map { it.document }.distinctBy { it.id }.filter { it.kind != DocumentKind.WALLPAPER }
    }
    val iconsRow = input.rows.firstOrNull { it.kind == RowKind.ICONS }
    val iconsOn = input.iconsOnPhone || input.state.setup?.steps?.any { it.kind == StepKind.ICONS && it.state == StepState.DONE } == true
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(Modifier.capWidth()) {
                BuilderRow(
                    "Wallpaper",
                    (active?.row?.name ?: active?.doc?.name).orEmpty(),
                    if (active != null) "Change" else "Choose",
                    { onStarters(StarterKind.WALLPAPERS) },
                ) {
                    if (active != null) PieceThumb(active.kind, active.doc, theme, ctx, vm, tvm, input.photoPreview)
                    else BuilderIcon(Icons.Outlined.Wallpaper)
                }
                BuilderRow(
                    "Widgets",
                    placed.joinToString(" · ") { it.name },
                    if (placed.isEmpty()) "Add" else "Edit",
                    { onStarters(StarterKind.WIDGETS) },
                ) {
                    if (placed.isNotEmpty()) PieceThumb(RowKind.WIDGET, placed.first(), theme, ctx, vm, tvm)
                    else BuilderIcon(Icons.Outlined.Widgets)
                }
                BuilderRow(
                    "Icons",
                    iconsRow?.name ?: "${iconsName(theme)} icons",
                    if (iconsOn) "Change" else "Choose",
                    { onStarters(StarterKind.ICONS) },
                ) {
                    PieceThumb(RowKind.ICONS, null, theme, ctx, vm, tvm)
                }
            }
        }
        val featured = input.state.looks.firstOrNull { it.second.name.equals("Groove", ignoreCase = true) }?.second
            ?: input.state.looks.firstOrNull()?.second
        val featuredResolved = remember(featured) { featured?.let(vm::resolve) }
        val bannerModifier = if (split) {
            Modifier.capWidth().padding(start = 22.dp, end = 22.dp, top = 10.dp).clip(RoundedCornerShape(22.dp))
        } else {
            Modifier.fillMaxWidth().padding(top = 8.dp)
        }
        PresetBanner(featured, featuredResolved, ctx, vm, tvm, onStarters, bannerModifier)
    }
}

@Composable
private fun BuilderRow(title: String, detail: String, action: String, onClick: () -> Unit, thumb: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(76.dp, 52.dp).clip(RoundedCornerShape(14.dp)).background(LocalContentColor.current.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) { thumb() }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AlloyType.RowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) Text(detail, style = AlloyType.RowSmall, color = quiet(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("$action ›", style = AlloyType.Action, maxLines = 1)
    }
}

@Composable
private fun BuilderIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = quiet(), modifier = Modifier.size(26.dp))
}

/** The full-width preset banner, in Groove's own field, with its real phone peeking in from the bottom. */
@Composable
private fun PresetBanner(
    look: AlloyLook?,
    r: ResolvedLook?,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onStarters: (StarterKind?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val f = remember(look?.palette) { fieldOf(look?.palette ?: "Candy Shop") }
    ProvideField(Color(f.field), Color(f.ink), instant = true) {
        Box(
            modifier.heightIn(min = 104.dp).clipToBounds().background(Color(f.field))
                .clickable(role = Role.Button, onClickLabel = "Use a preset") { onStarters(StarterKind.LOOKS) },
        ) {
            if (look != null && r != null) {
                Box(Modifier.matchParentSize()) {
                    Phone(
                        lookSpec(look, r), 92.dp, ctx, vm, tvm,
                        modifier = Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true)
                            .padding(end = 22.dp).offset(y = 14.dp),
                        description = "${look.name} on a phone",
                    )
                }
            }
            Column(Modifier.align(Alignment.CenterStart).padding(start = 22.dp, end = 128.dp, top = 16.dp, bottom = 16.dp)) {
                Text("Want a complete look?", style = AlloyType.RowSmall, color = Color(f.ink).copy(alpha = 0.78f))
                Text("Use a preset ›", style = AlloyType.Heading2, color = Color(f.ink), modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

/** A tablet shows an action for every gap, including widgets not saved in the library yet. */
internal data class LookRow(val row: ScreenRow, val step: Int? = null, val preview: WidgetDocument? = null, val suggested: Boolean = false)

internal fun lookRows(rows: List<ScreenRow>, setup: LookSetup, on: List<Boolean>, resolved: ResolvedLook): List<LookRow> {
    val remaining = rows.toMutableList()
    val result = mutableListOf<LookRow>()
    for ((i, step) in setup.steps.withIndex().sortedBy { it.value.kind == StepKind.ICONS }) {
        val doc = when (step.kind) {
            StepKind.WIDGET -> resolved.widgets.getOrNull(step.widget)
            StepKind.WALLPAPER -> resolved.wallpaper
            StepKind.ICONS -> null
        }
        val kind = when (step.kind) {
            StepKind.WIDGET -> RowKind.WIDGET
            StepKind.ICONS -> RowKind.ICONS
            StepKind.WALLPAPER -> when (setup.look.wallpaper) {
                is LookWallpaper.Still -> RowKind.STILL
                is LookWallpaper.Picture -> RowKind.PICTURE
                else -> RowKind.LIVE_WALLPAPER
            }
        }
        val id = step.docId ?: doc?.id
        val existing = remaining.firstOrNull {
            it.kind == kind && when (kind) {
                RowKind.WIDGET, RowKind.LIVE_WALLPAPER -> it.id == id
                else -> true
            }
        }
        val action = i.takeUnless { on[i] }
        if (existing != null) {
            remaining.remove(existing)
            result += LookRow(existing, action)
        } else if (action != null) {
            val detail = when (kind) {
                RowKind.WIDGET -> doc?.let(::gridLabel) ?: "Widget"
                RowKind.LIVE_WALLPAPER -> "Live wallpaper"
                RowKind.STILL -> "Still wallpaper"
                RowKind.PICTURE -> "Picture wallpaper"
                RowKind.ICONS -> "Icons"
            }
            val row = ScreenRow(kind, "gap_$i", doc?.name ?: setup.look.name, detail, null, false)
            result += LookRow(row, i, doc, suggested = true)
        }
    }
    return result + remaining.map { LookRow(it) }
}

/** The phone Your screen and Colors draw, and which of the look's pieces are on it (null with no look). */
@Composable
internal fun rememberHomeSpec(
    input: YourScreenInput,
    vm: AlloyViewModel,
    onStarters: (StarterKind?) -> Unit = {},
    onRow: ((ScreenRow) -> Unit)? = null,
    onAddStep: (Int) -> Unit = {},
): Pair<PhoneSpec, List<Boolean>?> {
    val currentStarters by rememberUpdatedState(onStarters)
    val currentAddStep by rememberUpdatedState(onAddStep)
    val currentRow by rememberUpdatedState(onRow)
    val interactive = onRow != null
    val setup = input.state.setup
    val r = remember(setup?.look) { setup?.look?.let(vm::resolve) }
    val on = remember(setup, input.placedIds, input.liveId, input.stillHome, input.pictureOn) {
        setup?.let { piecesOnPhone(it, input.placedIds.keys, input.liveId, input.stillHome, input.pictureOn) }
    }
    val empty = setup == null && !hasOnPhone(input)
    val spec = remember(
        setup, on, r, input.rows, input.mine, input.theme, input.iconsOnPhone,
        input.photoPreview, input.pictureOn, input.liveId, input.stillHome,
        input.state.placedWidgets, input.state.meta, empty, interactive,
    ) {
        if (empty) emptySpec(input.theme) { currentStarters(it) }
        else mixedSpec(
            setup, on, r, input,
            onAddStep = { currentAddStep(it) },
            onStarters = { currentStarters(it) },
            onRow = if (interactive) ({ currentRow?.invoke(it) }) else null,
        )
    }
    return spec to on
}

private fun hasOnPhone(input: YourScreenInput): Boolean =
    input.rows.any { it.on } || input.iconsOnPhone || input.mine.isNotEmpty()

private class ActiveWall(val kind: RowKind, val wall: PhoneWall, val row: ScreenRow?, val doc: WidgetDocument?)

/** What is actually on the phone's wallpaper right now, including an independently set local photo. */
private fun activeWallOf(input: YourScreenInput): ActiveWall? {
    val liveDoc = input.mine.firstOrNull { it.id == input.liveId } ?: input.state.activeWallpaper?.takeIf { it.id == input.liveId }
    if (liveDoc != null) {
        val row = input.rows.firstOrNull { it.kind == RowKind.LIVE_WALLPAPER && it.id == liveDoc.id }
        return ActiveWall(RowKind.LIVE_WALLPAPER, PhoneWall.Live(liveDoc), row, liveDoc)
    }
    if (input.pictureOn) {
        val photo = input.photoPreview
        val wall = if (photo != null) PhoneWall.LocalPhoto(photo) else PhoneWall.Picture(input.theme.palette)
        return ActiveWall(RowKind.PICTURE, wall, input.rows.firstOrNull { it.kind == RowKind.PICTURE }, null)
    }
    if (input.stillHome == true) {
        val row = input.rows.firstOrNull { it.kind == RowKind.STILL && it.on } ?: input.rows.firstOrNull { it.kind == RowKind.STILL }
        return ActiveWall(RowKind.STILL, PhoneWall.Still(input.theme), row, null)
    }
    return null
}

/**
 * The phone in the builder: real on-phone pieces (including ones added after setup) with dashed gaps for anything
 * missing; a look setup keeps its own missing-step actions. Tapping a gap adds that piece; tapping a placed piece
 * opens it to edit or change.
 */
private fun mixedSpec(
    setup: LookSetup?,
    on: List<Boolean>?,
    r: ResolvedLook?,
    input: YourScreenInput,
    onAddStep: (Int) -> Unit,
    onStarters: (StarterKind?) -> Unit,
    onRow: ((ScreenRow) -> Unit)? = null,
): PhoneSpec {
    val active = activeWallOf(input)
    val wallStep = setup?.steps?.indexOfFirst { it.kind == StepKind.WALLPAPER }?.takeIf { it >= 0 }
    val iconStep = setup?.steps?.indexOfFirst { it.kind == StepKind.ICONS }?.takeIf { it >= 0 }

    val wall: PhoneWall
    val wallPiece: PhonePiece
    if (active != null) {
        wall = active.wall
        val wallTap = if (onRow != null) {
            {
                val row = active.row
                if (row != null && active.kind != RowKind.PICTURE) onRow(row)
                else onStarters(StarterKind.WALLPAPERS)
            }
        } else {
            null
        }
        val wallLabel = "Change ${active.row?.name ?: active.doc?.name ?: "wallpaper"}"
        wallPiece = PhonePiece(true, wallLabel, null, onTap = wallTap)
    } else if (setup != null && r != null && on != null && wallStep != null) {
        val step = setup.steps[wallStep]
        val content = setupWallContent(setup, r, on, wallStep, input)
        // Phone only draws a wallpaper gap when wall isn't None; Landing keeps this content hidden while absent.
        wall = if (content == PhoneWall.None) PhoneWall.Picture(input.theme.palette) else content
        wallPiece = PhonePiece(on.getOrElse(wallStep) { false }, "Add ${pieceName(step, setup.look, r)}", { onAddStep(wallStep) })
    } else {
        // Phone only draws a wallpaper gap when wall isn't None; Landing keeps this content hidden while absent.
        wall = PhoneWall.Picture(input.theme.palette)
        wallPiece = PhonePiece(false, "Add wallpaper", { onStarters(StarterKind.WALLPAPERS) })
    }

    fun widgetTapFor(doc: WidgetDocument?): (() -> Unit)? {
        if (onRow == null) return null
        val row = doc?.let { d -> input.rows.firstOrNull { it.kind == RowKind.WIDGET && it.id == d.id } }
        return { if (row != null) onRow(row) else onStarters(StarterKind.WIDGETS) }
    }

    val setupDocs = mutableSetOf<String>()
    val widgets = mutableListOf<PhoneWidget>()
    if (setup != null && r != null && on != null) {
        for ((i, step) in setup.steps.withIndex()) {
            if (step.kind != StepKind.WIDGET) continue
            val resolved = r.widgets.getOrNull(step.widget)
            val doc = input.mine.firstOrNull { it.id == step.docId } ?: resolved
            step.docId?.let(setupDocs::add)
            resolved?.id?.let(setupDocs::add)
            doc?.id?.let(setupDocs::add)
            val preset = setup.look.widgets.getOrNull(step.widget) as? LookWidget.Preset
            val tags = preset?.let { input.state.meta[it.id]?.first }.orEmpty()
            val name = when {
                "music" in tags -> "player"
                "clock" in tags -> "clock"
                else -> pieceName(step, setup.look, r)
            }
            val present = on.getOrElse(i) { false } || (doc?.id != null && doc.id in input.placedIds)
            val label = if (present) "Edit ${doc?.name ?: name}" else "Add $name"
            widgets += PhoneWidget(doc, PhonePiece(present, label, { onAddStep(i) }, onTap = if (present) widgetTapFor(doc) else null))
        }
    }
    val independent = input.state.placedWidgets.map { it.document }.distinctBy { it.id }
        .filter { it.kind != DocumentKind.WALLPAPER && it.id !in setupDocs }
    widgets += independent.map { doc ->
        PhoneWidget(doc, PhonePiece(true, "Edit ${doc.name}", null, onTap = widgetTapFor(doc)))
    }
    if (widgets.isEmpty()) {
        widgets += PhoneWidget(null, PhonePiece(false, "Add widget", { onStarters(StarterKind.WIDGETS) }))
    }

    val iconsPresent = input.iconsOnPhone || (setup != null && on != null && iconStep != null && on.getOrElse(iconStep) { false })
    val icons = input.theme
    val iconsPiece = when {
        iconsPresent -> {
            val iconsRow = input.rows.firstOrNull { it.kind == RowKind.ICONS }
            val iconsTap: (() -> Unit)? = if (onRow != null) {
                { if (iconsRow != null) onRow(iconsRow) else onStarters(StarterKind.ICONS) }
            } else {
                null
            }
            PhonePiece(true, "Edit icons", null, onTap = iconsTap)
        }
        setup != null && r != null && on != null && iconStep != null -> {
            val step = setup.steps[iconStep]
            PhonePiece(false, "Add ${pieceName(step, setup.look, r)}", { onAddStep(iconStep) })
        }
        else -> PhonePiece(false, "Add icons", { onStarters(StarterKind.ICONS) })
    }

    return PhoneSpec(
        wall,
        wallPiece,
        setup?.look?.let(::wallTop) ?: 0.15f,
        widgets,
        icons,
        iconsPiece,
        gaps = true,
    )
}

private fun setupWallContent(s: LookSetup, r: ResolvedLook, on: List<Boolean>, wallStep: Int, input: YourScreenInput): PhoneWall =
    r.wallpaper?.let { PhoneWall.Live(it) }
        ?: when (s.look.wallpaper) {
            is LookWallpaper.Still -> PhoneWall.Still(if (on.getOrElse(wallStep) { false }) input.theme else r.theme)
            is LookWallpaper.Picture -> {
                val photo = input.photoPreview
                if (input.pictureOn && photo != null) PhoneWall.LocalPhoto(photo) else PhoneWall.Picture(s.look.palette, r.pictureAsset)
            }
            else -> PhoneWall.None
        }

/** Nothing on the phone yet: a bare phone whose dashed gaps lead to the matching Starters tab. */
private fun emptySpec(theme: AlloyTheme, onStarters: (StarterKind?) -> Unit): PhoneSpec =
    PhoneSpec(
        // Phone only draws a wallpaper gap when wall isn't None; Landing keeps this content hidden while absent.
        PhoneWall.Picture(theme.palette),
        PhonePiece(false, "Add wallpaper", { onStarters(StarterKind.WALLPAPERS) }),
        0.15f,
        listOf(PhoneWidget(null, PhonePiece(false, "Add widget", { onStarters(StarterKind.WIDGETS) }))),
        theme,
        PhonePiece(false, "Add icons", { onStarters(StarterKind.ICONS) }),
        gaps = true,
    )

/** Which look a saved row opens, for the pager. */
internal fun savedIndex(list: List<AlloyLook>, look: AlloyLook) = list.indexOfFirst { it.name == look.name }.coerceAtLeast(0)
