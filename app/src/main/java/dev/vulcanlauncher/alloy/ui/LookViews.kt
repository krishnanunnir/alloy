package dev.vulcanlauncher.alloy.ui

import android.app.WallpaperManager
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.ui.theme.AlloyCanvas
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopperSoft
import dev.vulcanlauncher.alloy.ui.theme.AlloyGreen
import dev.vulcanlauncher.alloy.ui.theme.AlloyInk
import dev.vulcanlauncher.alloy.ui.theme.AlloyInkMuted
import dev.vulcanlauncher.alloy.ui.theme.AlloyOutline
import dev.vulcanlauncher.alloy.ui.theme.AlloyStageBot
import dev.vulcanlauncher.alloy.ui.theme.AlloyStageMid
import dev.vulcanlauncher.alloy.ui.theme.AlloyStageTop
import dev.vulcanlauncher.alloy.ui.theme.AlloySurface
import dev.vulcanlauncher.alloy.ui.theme.AlloySurfaceTint
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.AlloyWell

internal val StageWash = Brush.verticalGradient(0f to AlloyStageTop, 0.6f to AlloyStageMid, 1f to AlloyStageBot)

private val LOOK_GLYPHS = listOf("instagram", "spotify", "gmail", "github", "google_phone", "google_messages", "firefox", "telegram")

// Live wallpapers that draw their own clock or text up top: widgets start below it (fraction of phone height, per the approved mock). Mirrors WALL_CONTENT_TOP in src/studio/components/LookMode.tsx.
private val WALL_CONTENT_TOP = mapOf("solstice_wallpaper" to 0.33f, "strata_wallpaper" to 0.37f, "aurora_veil_wallpaper" to 0.48f)

internal fun docAspect(doc: WidgetDocument) = doc.designWidthDp / doc.designHeightDp.coerceAtLeast(1f)

/** A look on a small phone: its wallpaper, up to two of its widgets and a row of icons in its style. */
@Composable
internal fun LookPreview(look: AlloyLook, r: ResolvedLook, width: Dp, ctx: FormulaContext, vm: AlloyViewModel, tvm: ThemeViewModel) {
    val shape = RoundedCornerShape(width * 0.12f)
    Box(Modifier.width(width).aspectRatio(9f / 19.5f).shadow(width * 0.05f, shape).clip(shape).background(Color(0xFF241B15)).padding(width * 0.025f).clip(shape).background(AlloySurfaceTint)) {
        val wall = r.wallpaper
        if (wall != null) {
            WidgetPicture(wall, ctx, vm, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (look.wallpaper is LookWallpaper.Still) {
            val px = with(LocalDensity.current) { width.roundToPx() }.coerceIn(80, 540)
            StillPicture(r.theme, tvm, px, px * 2, Modifier.fillMaxSize())
        } else if (look.wallpaper is LookWallpaper.Picture) {
            // The picture is only downloaded at setup, never for a preview: a soft wash of the look's palette stands in.
            val colors = paletteDots(look.palette, 4).takeIf { it.size >= 2 } ?: listOf(AlloyStageTop, AlloyStageBot)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)).background(Color.White.copy(alpha = 0.3f)))
            Text("PICTURE", style = AlloyType.Spec, color = AlloyInk, modifier = Modifier.align(Alignment.TopCenter).padding(top = width * 0.14f))
        }
        Column(Modifier.fillMaxWidth().padding(start = width * 0.06f, end = width * 0.06f, top = (look.wallpaper as? LookWallpaper.Preset)?.let { WALL_CONTENT_TOP[it.id] }?.let { width * (19.5f / 9f) * it } ?: (width * 0.3f)), verticalArrangement = Arrangement.spacedBy(width * 0.05f)) {
            r.widgets.filterNotNull().take(2).forEach { d -> WidgetPicture(d, ctx, vm, Modifier.fillMaxWidth().aspectRatio(docAspect(d))) }
        }
        if (look.icons != null) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = width * 0.07f, end = width * 0.07f, bottom = width * 0.14f), horizontalArrangement = Arrangement.SpaceBetween) {
                LOOK_GLYPHS.take(4).forEach { ThemedIcon(r.theme, it, tvm, width * 0.18f) }
            }
        }
    }
}

@Composable
internal fun PaletteDots(name: String, n: Int = 4, size: Dp = 9.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { paletteDots(name, n).forEach { Box(Modifier.size(size).clip(CircleShape).background(it)) } }
}

/** A look in Starters: its phone on the stage wash, then name and palette. */
@Composable
internal fun LookCard(look: AlloyLook, r: ResolvedLook, ctx: FormulaContext, vm: AlloyViewModel, tvm: ThemeViewModel, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(StageWash).border(1.dp, AlloyOutline, RoundedCornerShape(18.dp)).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            LookPreview(look, r, 100.dp, ctx, vm, tvm)
        }
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(look.name, style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            PaletteDots(look.palette)
        }
    }
}

@Composable
internal fun OutlineButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = CircleShape, color = AlloySurface, border = BorderStroke(1.dp, AlloyOutline), modifier = modifier.fillMaxWidth().height(52.dp)) {
        Box(contentAlignment = Alignment.Center) { Text(label, style = AlloyType.ButtonSmall, color = AlloyInk) }
    }
}

/**
 * A look (A4), or a scanned one (A6), in one big-preview sheet. A Starters or saved look offers palettes; a scanned
 * look instead lists its parts to tick, each saying what setting it up will do. [host] is where a `#look=` file came from.
 * [onSetUp] and [onSave] get the look with the chosen palette and parts.
 */
@Composable
internal fun LookSheet(
    start: AlloyLook,
    scanned: Boolean,
    host: String?,
    preselected: List<String>,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onSetUp: (AlloyLook) -> Unit,
    onSave: (AlloyLook) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var look by remember(start) { mutableStateOf(start) }
    var parts by remember(start) { mutableStateOf(offeredParts(start).filter { it in preselected }.toSet()) }
    val r = remember(look) { vm.resolve(look) }
    val chosen = look.only(parts)
    AlloySheet(onDismiss) { close ->
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(StageWash).padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
            LookPreview(look, r, 148.dp, ctx, vm, tvm)
        }
        Text(
            if (scanned) "LOOK · FROM ${host?.uppercase(Locale.ROOT) ?: "A LINK"}" else "LOOK · ${pieceCount(look)} PIECES",
            style = AlloyType.Spec, color = AlloyCopperText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 14.dp),
        )
        Text(look.name, style = AlloyType.SheetTitle, modifier = Modifier.padding(top = 4.dp))
        if (!scanned) {
            Text(lookLine(look), style = AlloyType.Meta, modifier = Modifier.padding(top = 4.dp))
            ChipRow {
                items(lookPalettes(start), key = { it }) { p -> FilterChip(p, look.palette == p, paletteDots(p, 4)) { look = start.inPalette(p).takeIf { p != start.palette } ?: start } }
            }
            if (look.widgets.any { it is LookWidget.Preset || it is LookWidget.Doc }) {
                Text("Built-in widgets keep their own fixed colors.", style = AlloyType.Small, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AlloySurface).border(1.dp, AlloyOutline, RoundedCornerShape(20.dp))) {
                for ((i, part) in offeredParts(look).withIndex()) {
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(AlloySurfaceTint))
                    val on = part in parts
                    val (label, spec) = partRow(look, part, r)
                    Row(
                        Modifier.fillMaxWidth().selectable(on, role = Role.Checkbox) { parts = if (on) parts - part else parts + part }.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            Modifier.padding(top = 1.dp).size(22.dp).clip(RoundedCornerShape(6.dp)).then(if (on) Modifier.background(AlloyCopper) else Modifier.border(1.5.dp, AlloyOutline, RoundedCornerShape(6.dp))),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp)) }
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(label, style = AlloyType.Label)
                            Text(partDetail(look, part), style = AlloyType.Small, modifier = Modifier.padding(top = 1.dp))
                        }
                        if (spec != null) Text(spec.uppercase(Locale.ROOT), style = AlloyType.Spec, modifier = Modifier.padding(start = 8.dp, top = 3.dp))
                    }
                }
            }
        }
        val ready = pieceCount(chosen) > 0
        CopperButton("Set up this look", null, {
            if (ready) {
                onSetUp(chosen)
                close()
            }
        }, Modifier.padding(top = 20.dp))
        OutlineButton("Save for later", {
            if (ready) {
                onSave(chosen)
                close()
            }
        }, Modifier.padding(top = 8.dp))
        if (onRemove != null) {
            TextButton({
                onRemove()
                close()
            }, Modifier.align(Alignment.CenterHorizontally)) { Text("Remove from saved", style = AlloyType.Pill, color = AlloyInkMuted) }
        }
    }
}

/** What setting up [part] of [l] will do, so nothing on the phone changes by surprise. */
private fun partDetail(l: AlloyLook, part: String): String =
    when (part) {
        "wallpaper" -> if (l.wallpaper is LookWallpaper.Preset || l.wallpaper is LookWallpaper.Doc) "Android asks you to confirm it" else "Replaces your Home wallpaper"
        "widgets" -> "Android asks where to put it"
        else -> "Applied in Alloy"
    }

private fun partRow(l: AlloyLook, part: String, r: ResolvedLook): Pair<String, String?> =
    when (part) {
        "wallpaper" -> "Wallpaper" to when (l.wallpaper) {
            is LookWallpaper.Preset, is LookWallpaper.Doc -> "Live"
            is LookWallpaper.Picture -> "Picture"
            else -> "Still"
        }
        "widgets" -> r.widgets.mapNotNull { it?.name }.let { n -> if (n.size == l.widgets.size && n.size <= 2) n.joinToString(" + ") else "${l.widgets.size} widgets" } to null
        else -> "${l.icons?.let(::iconsName).orEmpty()} icons" to l.icons?.overrides?.size?.takeIf { it > 0 }?.let { if (it == 1) "1 override" else "$it overrides" }
    }

internal fun stepTitle(s: SetupStep, look: AlloyLook, r: ResolvedLook): String =
    when (s.kind) {
        StepKind.WALLPAPER -> "Wallpaper"
        StepKind.WIDGET -> r.widgets.getOrNull(s.widget)?.name ?: "Widget"
        StepKind.ICONS -> "${look.icons?.let(::iconsName).orEmpty()} icons"
    }

/** What Your screen's setup card says about the step that waits. */
internal fun waitingLine(s: SetupStep, look: AlloyLook, r: ResolvedLook): String =
    when (s.kind) {
        StepKind.WALLPAPER -> "The wallpaper isn't set yet."
        StepKind.WIDGET -> "${stepTitle(s, look, r)} isn't on Home yet."
        StepKind.ICONS -> "The icons aren't applied yet."
    }

/**
 * Setting up a look as one job (A5). After Set up ([autoRun]) the steps run one after another with no tap between:
 * the wallpaper, then the icons, then each widget, stopping only for Android's own confirms. A cancelled confirm or a
 * failed step stops the run on its row, which offers its button and Skip; nothing reopens a system dialog without a tap.
 * Progress is kept, so leaving halfway and coming back from Your screen picks up where it was, stopped until tapped.
 */
@Composable
internal fun SetupScreen(
    setup: LookSetup,
    autoRun: Boolean,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onClose: () -> Unit,
    onFinishLater: () -> Unit,
) {
    val context = LocalContext.current
    val look = setup.look
    val r = remember(look) { vm.resolve(look) }
    var running by rememberSaveable { mutableStateOf(autoRun) }
    // The step Alloy started and is waiting on, and why the run stopped on the current row.
    var inFlight by rememberSaveable { mutableStateOf<Int?>(null) }
    var stopped by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(onBack = if (setup.finished) onClose else onFinishLater)

    fun stop(msg: String) {
        running = false
        inFlight = null
        stopped = msg
    }

    val liveWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val i = inFlight ?: return@rememberLauncherForActivityResult
        val live = runCatching { WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName }.getOrDefault(false)
        if (live) {
            vm.setStep(i, StepState.DONE)
            vm.reloadAll()
        } else {
            stop("Not set yet")
        }
    }

    fun act(i: Int, step: SetupStep) {
        val theme = tvm.theme.value
        when (step.kind) {
            StepKind.WALLPAPER -> {
                val live = r.wallpaper
                when {
                    // FLAG_ACTIVITY_NEW_TASK would hand back a cancel at once, before the person answers.
                    live != null -> runCatching { liveWallpaper.launch(vm.applyAsLiveWallpaper(live).apply { removeFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                        .onFailure { stop("Pick Alloy in your phone's wallpaper settings to use it.") }
                    look.wallpaper is LookWallpaper.Picture -> vm.setPictureWallpaper(look, onSet = { vm.setStep(i, StepState.DONE) }, onFail = ::stop)
                    else -> {
                        // The look sheet already said this replaces the Home wallpaper, so no second confirm.
                        val next = ThemeCodec.mergeParts(theme, r.theme, listOf("wallpaper"))
                        tvm.update(next)
                        tvm.setHomeWallpaper(next, onSet = {
                            vm.setStep(i, StepState.DONE)
                            vm.reloadAll()
                        }, onFail = ::stop) { vm.showMessage(it) }
                    }
                }
            }
            StepKind.WIDGET -> {
                val doc = r.widgets.getOrNull(step.widget) ?: return stop("This widget needs a newer Alloy")
                val w = look.widgets[step.widget]
                // The set keeps the theme clock's and player's settings, so the palette pill can recolor them later.
                if (w is LookWidget.Clock || w is LookWidget.Player) tvm.update(ThemeCodec.mergeParts(theme, r.theme, listOf("widgets")))
                vm.pinSetupWidget(i, doc, onFail = ::stop)
            }
            StepKind.ICONS -> {
                val next = ThemeCodec.mergeParts(theme, r.theme, listOf("icons"))
                tvm.update(next)
                if (tvm.shortcutsOnHome.value > 0) tvm.refreshShortcuts(next) {}
                vm.setStep(i, StepState.DONE)
            }
        }
    }

    // A step in flight ends once its state changes: set by Alloy, by the pin callback, or by reconcile.
    LaunchedEffect(setup) {
        inFlight?.let { if (setup.steps.getOrNull(it)?.state != StepState.PENDING) inFlight = null }
    }
    LaunchedEffect(setup.current, running, inFlight) {
        val i = nextToRun(setup, running, inFlight)
        if (i >= 0) {
            stopped = null
            inFlight = i
            act(i, setup.steps[i])
        }
    }

    // Android gives no callback when a pin dialog is cancelled: back in Alloy with the step still waiting means it was.
    // The pin callback can land just after the resume, hence the grace period.
    val owner = LocalLifecycleOwner.current
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        var away = false
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE && inFlight != null) away = true
            if (e == Lifecycle.Event.ON_RESUME && away) {
                away = false
                resumes++
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumes) {
        if (resumes == 0) return@LaunchedEffect
        delay(1500)
        val i = inFlight ?: return@LaunchedEffect
        val step = vm.state.value.setup?.steps?.getOrNull(i) ?: return@LaunchedEffect
        if (step.state == StepState.PENDING && stepRun(step, look) == StepRun.CONFIRM) stop(if (step.kind == StepKind.WIDGET) "Not added yet" else "Not set yet")
    }

    Box(Modifier.fillMaxSize().background(AlloyCanvas)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(onClick = if (setup.finished) onClose else onFinishLater, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = AlloyInk) }
                }
                Spacer(Modifier.weight(1f))
                if (!setup.finished) TextButton(onFinishLater) { Text("Finish later", style = AlloyType.Pill, color = AlloyInkMuted) }
            }
            Text(if (setup.finished) "${look.name} is on your phone" else "Setting up ${look.name}", style = AlloyType.SheetTitle, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp))
            Text(
                if (setup.finished) "Change its palette any time from the pill on Your screen." else "Alloy does what it can by itself. Android asks you to confirm the rest.",
                style = AlloyType.Body,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp),
            )
            val settled = setup.steps.size - setup.pending
            Box(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(AlloyWell)) {
                Box(Modifier.fillMaxWidth(settled / setup.steps.size.coerceAtLeast(1).toFloat()).height(6.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFF0A030), AlloyCopper))))
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AlloySurface).border(1.dp, AlloyOutline, RoundedCornerShape(20.dp))) {
                setup.steps.forEachIndexed { i, step ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(AlloySurfaceTint))
                    val current = i == setup.current
                    val note = when {
                        !current -> null
                        inFlight == i -> when {
                            step.kind == StepKind.WALLPAPER && look.wallpaper is LookWallpaper.Picture -> "Getting the wallpaper…"
                            stepRun(step, look) == StepRun.CONFIRM -> "Waiting for Android…"
                            else -> "Setting it up…"
                        }
                        else -> stopped
                    }
                    StepRow(
                        i, step, current, buttons = current && !running, note, look, r, ctx, vm, tvm,
                        onAct = {
                            stopped = null
                            running = true
                        },
                        onSkip = {
                            stopped = null
                            vm.setStep(i, StepState.SKIPPED)
                            running = true
                        },
                        onRetry = { vm.setStep(i, StepState.PENDING) },
                    )
                }
            }
            if (setup.finished) CopperButton("See your screen", null, onClose, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp))
        }
    }
}

@Composable
private fun StepRow(
    i: Int,
    step: SetupStep,
    current: Boolean,
    buttons: Boolean,
    note: String?,
    look: AlloyLook,
    r: ResolvedLook,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    onAct: () -> Unit,
    onSkip: () -> Unit,
    onRetry: () -> Unit,
) {
    val done = step.state == StepState.DONE
    val skipped = step.state == StepState.SKIPPED
    Row(
        Modifier.fillMaxWidth().background(if (current) AlloyCopperSoft else Color.Transparent)
            .then(if (skipped) Modifier.clickable(role = Role.Button, onClick = onRetry) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .background(if (done) AlloyGreen else Color.White)
                .border(1.5.dp, if (done) AlloyGreen else if (current) AlloyCopper else AlloyOutline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Rounded.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(16.dp))
            else Text("${i + 1}", style = AlloyType.Pill, color = if (current) AlloyCopper else AlloyInkMuted)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(stepTitle(step, look, r), style = AlloyType.WidgetName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(note ?: stepDetail(step, look, r), style = AlloyType.Small, modifier = Modifier.padding(top = 2.dp))
            if (buttons) {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniButton(
                        when (step.kind) {
                            StepKind.WALLPAPER -> "Set wallpaper"
                            StepKind.WIDGET -> "Add to Home"
                            StepKind.ICONS -> "Use these icons"
                        },
                        primary = true,
                        onClick = onAct,
                    )
                    MiniButton("Skip", primary = false, onClick = onSkip)
                }
            }
        }
        if (current) {
            val m = Modifier.padding(start = 10.dp, top = 4.dp)
            when (step.kind) {
                StepKind.WIDGET -> r.widgets.getOrNull(step.widget)?.let { WidgetPicture(it, ctx, vm, m.width(84.dp).aspectRatio(docAspect(it))) }
                StepKind.WALLPAPER ->
                    r.wallpaper?.let { WidgetPicture(it, ctx, vm, m.size(52.dp, 92.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) }
                        ?: if (look.wallpaper is LookWallpaper.Still) StillPicture(r.theme, tvm, 156, 276, m.size(52.dp, 92.dp).clip(RoundedCornerShape(10.dp))) else Unit
                StepKind.ICONS -> Box(m.width(64.dp)) { IconGrid(r.theme, LOOK_GLYPHS.take(4), 2, tvm, 4.dp) }
            }
        }
    }
}

private fun stepDetail(s: SetupStep, look: AlloyLook, r: ResolvedLook): String {
    val still = look.wallpaper as? LookWallpaper.Still
    return when (s.state) {
        StepState.SKIPPED -> "Skipped · tap to do it now"
        StepState.DONE -> when (s.kind) {
            StepKind.WALLPAPER -> r.wallpaper?.let { "${it.name} · live now" }
                ?: if (look.wallpaper is LookWallpaper.Picture) "Picture · on Home" else "${WALL_NAMES.getOrElse(still?.scene ?: 0) { "" }} · on Home"
            StepKind.WIDGET -> "On your Home screen"
            StepKind.ICONS -> "To restyle every app, pick Alloy's icons in your launcher's settings"
        }
        StepState.PENDING -> when (s.kind) {
            StepKind.WALLPAPER -> r.wallpaper?.let { "${it.name}. Android opens its wallpaper picker; tap Set wallpaper there." }
                ?: "A picture from ${(look.wallpaper as? LookWallpaper.Picture)?.url?.let { java.net.URI(it).host } ?: ""}. Alloy downloads it and sets it; your lock screen stays as it is.".takeIf { look.wallpaper is LookWallpaper.Picture }
                ?: "${WALL_NAMES.getOrElse(still?.scene ?: 0) { "" }} in ${still?.palette ?: look.palette}. Alloy sets it after you confirm; your lock screen stays as it is."
            StepKind.WIDGET -> "Android will ask where to put it." +
                if (look.widgets.getOrNull(s.widget) is LookWidget.Player || r.widgets.getOrNull(s.widget)?.category.equals("Music", true)) " Needs notification access to see what's playing." else ""
            StepKind.ICONS -> "Alloy styles its Home shortcuts and icon export with them. To restyle every app, pick an Alloy icon pack in your launcher's icon settings."
        }
    }
}
