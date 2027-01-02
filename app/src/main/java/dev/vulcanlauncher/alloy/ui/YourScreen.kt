package dev.vulcanlauncher.alloy.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.LocalField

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
) {
    /** Removing a widget that is on Home would leave that copy with nothing to edit it from. */
    fun canRemove(id: String) = id !in placedIds && id != liveId && mine.any { it.id == id }
}

/**
 * Your screen, on the look's field: the look's name, how many of its pieces are on the phone, the phone itself drawn
 * from what Android shows (missing pieces as gaps to tap), the next piece to add beside Colors, then the list of what's
 * on the phone and the looks saved for later.
 */
@Composable
internal fun YourScreen(
    input: YourScreenInput,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onSettings: () -> Unit,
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
    val (spec, on) = rememberHomeSpec(input, vm, onAddStep)
    val hasPieces = input.rows.any { it.on } || input.mine.isNotEmpty()
    val empty = setup == null && !hasPieces && state.savedLooks.isEmpty()
    val missing = on?.indexOfFirst { !it }?.takeIf { it >= 0 }
    val nextName = if (setup != null && missing != null && r != null) pieceName(setup.steps[missing], setup.look, r) else null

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

    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 110.dp
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "head") {
            Column(Modifier.capWidth().statusBarsPadding().padding(horizontal = 22.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) { IconAction(Icons.Outlined.Settings, "Settings", onSettings) }
                ScreenTitle(look?.name ?: "Your screen")
                val sub = when {
                    on != null -> piecesLine(on)
                    empty -> "Nothing from Alloy is on your phone yet. Pick a look to set it up in a few taps."
                    else -> mineSummary(
                        input.mine.count { it.kind != DocumentKind.WALLPAPER && it.id in input.placedIds },
                        input.mine.count { it.kind != DocumentKind.WALLPAPER && it.id !in input.placedIds },
                    ).ifEmpty { "What Alloy put on your phone." }
                }
                Text(sub, style = AlloyType.Sub, color = quiet(), modifier = Modifier.padding(top = 8.dp))
            }
        }
        item(key = "phone") {
            Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                Phone(
                    if (empty) emptySpec(input.theme, onStarters) else spec, phoneWidth(232.dp, 472.dp), ctx, vm, tvm,
                    description = if (empty) "Your phone, with nothing from Alloy yet" else "Your phone: ${on?.let(::piecesLine) ?: "what Alloy put on it"}",
                )
            }
        }
        item(key = "actions") {
            Row(Modifier.capWidth().padding(start = 22.dp, end = 22.dp, top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    empty -> PrimaryButton("See starters", { onStarters(null) }, Modifier.weight(1f))
                    nextName != null -> PrimaryButton("Add $nextName", { onAddStep(missing!!) }, Modifier.weight(1f))
                    else -> PrimaryButton("Change look", { onStarters(StarterKind.LOOKS) }, Modifier.weight(1f))
                }
                if (!empty) SecondaryButton("Colors", onColors, wheel = colorChoice(input.theme))
            }
        }
        if (!empty) {
            item(key = "on_title") { SectionTitle("On your phone", Modifier.capWidth().padding(horizontal = 22.dp)) }
            items(input.rows, key = { "row_${it.kind}_${it.id}" }) { row ->
                val doc = input.mine.firstOrNull { it.id == row.id }
                val key = "row_${row.kind}_${row.id}"
                ListRow(
                    row.name, row.detail,
                    // Alloy can't edit a downloaded picture, so its row opens nothing.
                    onClick = if (row.kind == RowKind.PICTURE) null else ({ if (swiped != null) swiped = null else onRow(row) }),
                    modifier = Modifier.animateItem().capWidth(),
                    inset = 22.dp,
                    delete = if (input.canRemove(row.id)) swipe(key, row.name) { vm.deletePreset(row.id) } else null,
                    thumb = { PieceThumb(row.kind, doc, input.theme, ctx, vm, tvm) },
                    trailing = {
                        when {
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

/** The phone Your screen and Colors draw, and which of the look's pieces are on it (null with no look). */
@Composable
internal fun rememberHomeSpec(input: YourScreenInput, vm: AlloyViewModel, onAddStep: (Int) -> Unit): Pair<PhoneSpec, List<Boolean>?> {
    val setup = input.state.setup
    val r = remember(setup?.look) { setup?.look?.let(vm::resolve) }
    val on = remember(setup, input.placedIds, input.liveId, input.stillHome, input.pictureOn) {
        setup?.let { piecesOnPhone(it, input.placedIds.keys, input.liveId, input.stillHome, input.pictureOn) }
    }
    val spec = remember(setup, on, r, input.rows, input.theme, input.iconsOnPhone) {
        if (setup != null && on != null && r != null) setupSpec(setup, on, r, input, onAddStep) else realSpec(input)
    }
    return spec to on
}

/** The look being set up, each piece where Android shows it, the rest as gaps. Icons show in the current set's style. */
private fun setupSpec(s: LookSetup, on: List<Boolean>, r: ResolvedLook, input: YourScreenInput, onAddStep: (Int) -> Unit): PhoneSpec {
    fun piece(i: Int, name: String) = PhonePiece(on[i], "Add $name", { onAddStep(i) })
    val wallStep = s.steps.indexOfFirst { it.kind == StepKind.WALLPAPER }
    val iconStep = s.steps.indexOfFirst { it.kind == StepKind.ICONS }
    val wall = r.wallpaper?.let { PhoneWall.Live(it) }
        ?: when (s.look.wallpaper) {
            is LookWallpaper.Still -> PhoneWall.Still(if (on[wallStep]) input.theme else r.theme)
            is LookWallpaper.Picture -> PhoneWall.Picture(s.look.palette)
            else -> PhoneWall.None
        }
    val widgets = s.steps.withIndex().filter { it.value.kind == StepKind.WIDGET }.map { (i, step) ->
        // The placed copy first: it has the person's own settings and colors.
        val doc = input.mine.firstOrNull { it.id == step.docId } ?: r.widgets.getOrNull(step.widget)
        PhoneWidget(doc, piece(i, doc?.name ?: "widget"))
    }
    return PhoneSpec(
        wall,
        if (wallStep >= 0) piece(wallStep, "wallpaper") else PhonePiece(false, "", null),
        wallTop(s.look),
        widgets,
        input.theme.takeIf { iconStep >= 0 },
        if (iconStep >= 0) piece(iconStep, "${s.look.icons?.let(::iconsName).orEmpty()} icons") else null,
        gaps = true,
    )
}

/** Nothing set up yet: a bare phone whose gaps lead to the matching Starters tab. */
private fun emptySpec(theme: AlloyTheme, onStarters: (StarterKind?) -> Unit): PhoneSpec =
    PhoneSpec(
        PhoneWall.None,
        PhonePiece(false, "", null),
        0.15f,
        List(2) { PhoneWidget(null, PhonePiece(false, "Find a widget") { onStarters(StarterKind.WIDGETS) }) },
        theme,
        PhonePiece(false, "Find icons") { onStarters(StarterKind.ICONS) },
        gaps = true,
    )

/** No look: what Alloy put on the phone, with no gaps. */
private fun realSpec(input: YourScreenInput): PhoneSpec {
    val live = input.mine.firstOrNull { it.id == input.liveId }
    val pictureRow = input.rows.firstOrNull { it.kind == RowKind.PICTURE && it.on }
    val wall = when {
        live != null -> PhoneWall.Live(live)
        pictureRow != null -> PhoneWall.Picture(input.theme.palette)
        input.stillHome == true -> PhoneWall.Still(input.theme)
        else -> PhoneWall.None
    }
    val placed = input.state.placedWidgets.map { it.document }.distinctBy { it.id }.take(4)
    val yes = PhonePiece(true, "", null)
    return PhoneSpec(wall, PhonePiece(wall != PhoneWall.None, "", null), 0.15f, placed.map { PhoneWidget(it, yes) }, input.theme.takeIf { input.iconsOnPhone }, yes.takeIf { input.iconsOnPhone }, gaps = false)
}

/** Which look a saved row opens, for the pager. */
internal fun savedIndex(list: List<AlloyLook>, look: AlloyLook) = list.indexOfFirst { it.name == look.name }.coerceAtLeast(0)
