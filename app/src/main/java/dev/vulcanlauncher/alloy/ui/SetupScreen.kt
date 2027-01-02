package dev.vulcanlauncher.alloy.ui

import androidx.compose.ui.unit.Dp
import android.app.WallpaperManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.host.PinRequestResult
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import dev.vulcanlauncher.alloy.ui.theme.ProvideField
import kotlinx.coroutines.delay

internal fun stepTitle(s: SetupStep, look: AlloyLook, r: ResolvedLook): String =
    when (s.kind) {
        StepKind.WALLPAPER -> "Wallpaper"
        StepKind.WIDGET -> r.widgets.getOrNull(s.widget)?.name ?: "Widget"
        StepKind.ICONS -> "${look.icons?.let(::iconsName).orEmpty()} icons"
    }

/** A step's piece mid-sentence, without the look's name: "clock", "wallpaper", "Neon Drive". */
internal fun pieceName(s: SetupStep, look: AlloyLook, r: ResolvedLook): String {
    val raw = stepTitle(s, look, r)
    if (s.kind != StepKind.WIDGET) return raw.replaceFirstChar { it.lowercase() }
    val stripped =
        when {
            raw.startsWith("${look.name} · ", ignoreCase = true) -> raw.substring(look.name.length + 3)
            raw.startsWith("${look.name} ", ignoreCase = true) -> raw.substring(look.name.length + 1)
            else -> raw
        }.trim().ifEmpty { raw }
    // Lowercase a single generic word ("Clock" -> "clock"), but keep multi-word proper titles ("Neon Drive").
    return if (' ' in stripped) stripped else stripped.replaceFirstChar { it.lowercase() }
}

/**
 * Setting up a look as one job. After Set up ([autoRun]) the steps run one after another with no tap between:
 * the wallpaper, then the icons, then each widget, stopping only for Android's own confirms. A cancelled confirm or a
 * failed step stops the run on its step, which offers its button and Skip; nothing reopens a system dialog without a tap.
 * Progress is kept, so leaving halfway and coming back from Your screen picks up where it was, stopped until tapped.
 * The phone starts empty and each piece lands on it as its real step completes.
 */
@Composable
internal fun SetupScreen(
    setup: LookSetup,
    autoRun: Boolean,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    tvm: ThemeViewModel,
    hasWeatherCity: Boolean,
    onSetWeatherCity: () -> Unit,
    onClose: () -> Unit,
    onFinishLater: () -> Unit,
) {
    val context = LocalContext.current
    val look = setup.look
    val r = remember(look) { vm.resolve(look) }
    var running by rememberSaveable { mutableStateOf(autoRun) }
    // The step Alloy started and is waiting on, and why the run stopped on the current step.
    var inFlight by rememberSaveable { mutableStateOf<Int?>(null) }
    var stopped by rememberSaveable { mutableStateOf<String?>(null) }
    // A widget step whose launcher can't pin directly, and whether the manual guidance sheet is open.
    var manualFor by rememberSaveable { mutableStateOf<Int?>(null) }
    var showManual by rememberSaveable { mutableStateOf(false) }

    fun stop(msg: String) {
        running = false
        inFlight = null
        stopped = msg
        vm.cancelSetupPin()
    }

    fun openManual(i: Int, step: SetupStep) {
        val doc = r.widgets.getOrNull(step.widget) ?: return stop("This widget needs a newer Alloy")
        vm.saveSetupWidget(i, doc) {
            if (vm.state.value.setup?.current == i) showManual = true
        }
    }

    var wasAlreadyLive by rememberSaveable { mutableStateOf(false) }

    val liveWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val i = inFlight ?: return@rememberLauncherForActivityResult
        val live = runCatching { WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName }.getOrDefault(false)
        val confirmed = if (wasAlreadyLive) res.resultCode == android.app.Activity.RESULT_OK else live
        if (confirmed) {
            vm.setStep(i, StepState.DONE)
            vm.reloadAll()
        } else {
            stop("Not set yet")
        }
    }

    fun act(i: Int, step: SetupStep) {
        val theme = tvm.theme.value
        val lookName = look.name
        when (step.kind) {
            StepKind.WALLPAPER -> {
                val live = r.wallpaper
                when {
                    // FLAG_ACTIVITY_NEW_TASK would hand back a cancel at once, before the person answers.
                    live != null -> {
                        wasAlreadyLive = runCatching { WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName }.getOrDefault(false)
                        vm.prepareLiveWallpaper(live, onFail = ::stop) { intent ->
                            runCatching { liveWallpaper.launch(intent.apply { removeFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                                .onFailure { stop("Pick Alloy in your phone's wallpaper settings to use it.") }
                        }
                    }
                    look.wallpaper is LookWallpaper.Picture -> vm.setPictureWallpaper(
                        look,
                        onSet = { if (vm.state.value.setup?.look?.name == lookName) vm.setStep(i, StepState.DONE) },
                        onFail = ::stop,
                    )
                    else -> {
                        // The look already said this replaces the Home wallpaper, so no second confirm.
                        val next = ThemeCodec.mergeParts(theme, r.theme, listOf("wallpaper"))
                        tvm.update(next)
                        tvm.setHomeWallpaper(next, onSet = {
                            if (vm.state.value.setup?.look?.name == lookName) vm.setStep(i, StepState.DONE)
                            vm.reloadAll()
                        }, onFail = ::stop) { vm.showMessage(it) }
                    }
                }
            }
            StepKind.WIDGET -> {
                val doc = r.widgets.getOrNull(step.widget) ?: return stop("This widget needs a newer Alloy")
                val w = look.widgets[step.widget]
                // The set keeps the theme clock's and player's settings, so Colors can recolor them later.
                if (w is LookWidget.Clock || w is LookWidget.Player) tvm.update(ThemeCodec.mergeParts(theme, r.theme, listOf("widgets")))
                vm.pinSetupWidget(
                    i,
                    doc,
                    onFail = { result, msg ->
                        if (result == PinRequestResult.REQUESTED) {
                            stop(msg)
                        } else {
                            manualFor = i
                            stop(
                                when (result) {
                                    PinRequestResult.UNSUPPORTED_LAUNCHER ->
                                        "This launcher asks you to add widgets from Home. ${doc.name} is saved in Alloy."
                                    else -> "Couldn't add it automatically. ${doc.name} is saved in Alloy; add it from Home."
                                },
                            )
                            showManual = true
                        }
                    },
                    onError = ::stop,
                )
            }
            StepKind.ICONS -> {
                val next = ThemeCodec.mergeParts(theme, r.theme, listOf("icons"))
                tvm.update(next)
                tvm.markIconsChosen(true)
                if (tvm.shortcutsOnHome.value > 0) tvm.refreshShortcuts(next) {}
                vm.setStep(i, StepState.DONE)
            }
        }
    }

    // A recreated composition loses async callbacks captured by the old one; INSTANT steps have no pending
    // Android result, so re-arm them instead of staying stuck with running=true and inFlight=i.
    val restoredInFlight = remember { inFlight }
    var restoredChecked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val i = restoredInFlight
        if (i != null) {
            val step = setup.steps.getOrNull(i)
            if (step != null && stepRun(step, look) == StepRun.INSTANT) {
                inFlight = null
                stopped = null
            }
        }
        restoredChecked = true
    }
    // A step in flight ends once its state changes: set by Alloy, by the pin callback, or by reconcile.
    LaunchedEffect(setup) {
        inFlight?.let { if (setup.steps.getOrNull(it)?.state != StepState.PENDING) inFlight = null }
    }
    LaunchedEffect(restoredChecked, setup.current, running, inFlight) {
        if (!restoredChecked) return@LaunchedEffect
        val i = nextToRun(setup, running, inFlight)
        if (i >= 0) {
            stopped = null
            inFlight = i
            act(i, setup.steps[i])
        }
    }
    // A rotation recreates effects, but it isn't a new step. Keep the message and any open guide.
    var displayedStep by rememberSaveable { mutableIntStateOf(setup.current) }
    LaunchedEffect(setup.current) {
        if (displayedStep != setup.current) {
            displayedStep = setup.current
            stopped = null
            showManual = false
            if (manualFor != setup.current) manualFor = null
        }
    }
    LaunchedEffect(vm) {
        vm.setupNotPlaced.collect { name ->
            val cur = vm.state.value.setup
            val i = cur?.current ?: -1
            if (cur != null && i >= 0 && cur.steps.getOrNull(i)?.kind == StepKind.WIDGET) {
                manualFor = i
                stop("Your launcher didn't place $name. Add it from Home's widget picker.")
                showManual = true
            }
        }
    }

    // Android gives no callback when a pin dialog is cancelled: back in Alloy with the step still waiting means it was.
    // The pin callback can land just after the resume, hence the grace period.
    val owner = LocalLifecycleOwner.current
    var resumes by remember { mutableIntStateOf(0) }
    var resumedFor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(inFlight) {
        resumes = 0
        resumedFor = null
    }
    DisposableEffect(owner) {
        // Counted from any resume with a step in flight, not from a pause seen here: a new wallpaper makes Android
        // recreate the activity while its dialog is up, and then this screen never sees the pause.
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                val current = inFlight
                if (current != null) {
                    resumes++
                    resumedFor = current
                }
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // Keyed on the in-flight step's state too, so a reconcile that ticks the step cancels the timeout cleanly
    // instead of falsely reporting "Not added yet" while reloadAll() is still reconciling on a slow device.
    val inFlightState = inFlight?.let { setup.steps.getOrNull(it)?.state }
    LaunchedEffect(resumes, resumedFor, inFlight, inFlightState) {
        val i = inFlight ?: return@LaunchedEffect
        if (resumedFor != i) return@LaunchedEffect
        val step = setup.steps.getOrNull(i) ?: return@LaunchedEffect
        if (step.state != StepState.PENDING) return@LaunchedEffect
        // A longer grace period: slow devices need more time for the pin callback or reconcile to land.
        delay(2500)
        // Still behind Android's dialog: the resume that counts comes when it closes.
        if (!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
        val currentStep = vm.state.value.setup?.steps?.getOrNull(i) ?: return@LaunchedEffect
        if (currentStep.state == StepState.PENDING && stepRun(currentStep, look) == StepRun.CONFIRM) {
            stop(if (currentStep.kind == StepKind.WIDGET) "Not added yet" else "Not set yet")
        }
    }

    val f = remember(look.palette) { fieldOf(look.palette) }
    val leave = {
        vm.cancelSetupPin()
        onFinishLater()
    }
    val back = if (setup.finished) onClose else leave
    ProvideField(Color(f.field), Color(f.ink)) {
        FullScreen(back, LocalField.current.field) {
            val toolbar: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackAction(back)
                    Spacer(Modifier.weight(1f))
                    if (!setup.finished) TextAction("Finish later", leave)
                }
            }
            val title: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                    ScreenTitle(if (setup.finished && setup.done < setup.steps.size) "${setup.done} of ${setup.steps.size} pieces are on your phone" else if (setup.finished) "${look.name} is on your phone" else "Set up ${look.name}", small = true)
                    Text(
                        if (setup.finished) "Change its colors any time on Your screen." else "${setup.done} of ${setup.steps.size} pieces on your phone",
                        style = AlloyType.Sub, color = quiet(), modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            val preview: @Composable (Dp) -> Unit = { width ->
                Phone(
                    setupPhone(setup, r), width, ctx, vm, tvm,
                    description = "${setup.done} of ${setup.steps.size} pieces set up" +
                        (setup.steps.getOrNull(setup.current)?.let { ". Next: ${pieceName(it, look, r)}" } ?: ""),
                )
            }
            Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                LookPanes(toolbar, title, preview) { split, titleAbove ->
                    Column(
                        Modifier.fillMaxSize().then(if (split) Modifier else Modifier.statusBarsPadding())
                            .verticalScroll(rememberScrollState()).padding(vertical = if (split) 16.dp else 0.dp),
                        verticalArrangement = if (split) Arrangement.Center else Arrangement.Top,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (!split) Box(Modifier.capWidth()) { toolbar() }
                        if (!titleAbove) Box(Modifier.capWidth()) { title() }
                        if (!split) Box(Modifier.fillMaxWidth().padding(top = 22.dp), contentAlignment = Alignment.Center) {
                            preview(phoneWidth(232.dp, 580.dp))
                        }
                        Column(Modifier.capWidth().padding(horizontal = 22.dp)) {
                            if (!setup.finished) {
                                val i = setup.current
                                val step = setup.steps[i]
                                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Step ${i + 1} of ${setup.steps.size}", style = AlloyType.Label, color = quiet(), modifier = Modifier.weight(1f))
                                    if (!running) {
                                        TextAction("Skip", {
                                            stopped = null
                                            showManual = false
                                            if (manualFor == i) manualFor = null
                                            vm.setStep(i, StepState.SKIPPED)
                                            running = true
                                        })
                                    }
                                }
                                StepBar(setup)
                                val note = if (inFlight == i) {
                                    when {
                                        step.kind == StepKind.WALLPAPER && look.wallpaper is LookWallpaper.Picture ->
                                            if (r.pictureAsset != null) "Setting the wallpaper…" else "Getting the wallpaper…"
                                        stepRun(step, look) == StepRun.CONFIRM -> "Waiting for Android…"
                                        else -> "Setting it up…"
                                    }
                                } else {
                                    stopped
                                }
                                Text(stepTitle(step, look, r), style = AlloyType.Heading1, modifier = Modifier.padding(top = 4.dp))
                                if (note != null) {
                                    val formattedNote = if (note.endsWith(".") || note.endsWith("…")) note else "$note."
                                    Text(
                                        formattedNote,
                                        style = AlloyType.Body,
                                        modifier = Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                }
                                if (stopped == null) {
                                    Text(
                                        stepDetail(step, look, r),
                                        style = AlloyType.Body, color = quiet(),
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                                if (!running) {
                                    val manual = step.kind == StepKind.WIDGET && manualFor == i
                                    PrimaryButton(
                                        when {
                                            manual -> "Add manually"
                                            step.kind == StepKind.WALLPAPER -> "Set wallpaper"
                                            step.kind == StepKind.WIDGET -> "Add to Home"
                                            else -> "Use these icons"
                                        },
                                        {
                                            stopped = null
                                            if (manual) openManual(i, step) else running = true
                                        },
                                        Modifier.fillMaxWidth().padding(top = 20.dp),
                                    )
                                    if (step.kind == StepKind.WIDGET && !manual) {
                                        SecondaryButton("Add manually", { openManual(i, step) }, Modifier.fillMaxWidth().padding(top = 10.dp))
                                    }
                                }
                            } else {
                                val lookDocs = remember(r) { listOfNotNull(r.wallpaper) + r.widgets.filterNotNull() }
                                val lookDeps = remember(lookDocs) { lookDocs.map { FormulaAnalyzer.analyze(it) } }
                                NeedsWeatherCity(
                                    needsWeather = lookDeps.any { it.needsWeather || it.needsAqi },
                                    needsAstronomy = lookDeps.any { it.needsAstronomy },
                                    hasWeatherCity = hasWeatherCity,
                                    onSetWeatherCity = onSetWeatherCity,
                                )
                                PrimaryButton("See your screen", onClose, Modifier.fillMaxWidth().padding(top = 24.dp))
                            }
                            // A skipped step can be done later from here: a tap puts it back in line.
                            setup.steps.forEachIndexed { i, s ->
                                if (s.state == StepState.SKIPPED) TextAction("Add ${pieceName(s, look, r)}", { vm.setStep(i, StepState.PENDING) }, Modifier.padding(top = 6.dp))
                            }
                        }
                        if (!split) Spacer(Modifier.height(48.dp))
                    }
                }
            }
        }
        if (showManual) {
            val manualIndex = manualFor ?: setup.current
            val manualStep = setup.steps.getOrNull(manualIndex)
            val manualDoc = manualStep?.let { r.widgets.getOrNull(it.widget) }
            if (manualStep != null && manualStep.kind == StepKind.WIDGET && manualDoc != null) {
                AlloySheet(onDismiss = { showManual = false }) {
                    Text("Add ${pieceName(manualStep, look, r)} manually", style = AlloyType.Heading1)
                    Text("${manualDoc.name} is saved in Alloy.", style = AlloyType.Body, color = quiet(), modifier = Modifier.padding(top = 8.dp))
                    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        manualPlacementSteps(manualDoc.name).forEachIndexed { index, line ->
                            Text("${index + 1}. $line", style = AlloyType.Body)
                        }
                    }
                    Text(
                        "Alloy marks this step done once Android confirms the widget is on Home.",
                        style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 12.dp),
                    )
                    PrimaryButton(
                        "Continue later",
                        {
                            showManual = false
                            vm.cancelSetupPin()
                            onFinishLater()
                        },
                        Modifier.fillMaxWidth().padding(top = 18.dp),
                    )
                    SecondaryButton("Cancel", { showManual = false }, Modifier.fillMaxWidth().padding(top = 10.dp))
                }
            }
        }
    }
}

/** The setup's phone: the whole look shown, unfinished pieces faded, and the current step outlined. */
private fun setupPhone(s: LookSetup, r: ResolvedLook): PhoneSpec {
    val full = lookSpec(s.look, r)
    fun piece(k: StepKind, widget: Int = -1): PhonePiece {
        val i = s.steps.indexOfFirst { it.kind == k && (widget < 0 || it.widget == widget) }
        val state = s.steps.getOrNull(i)?.state ?: StepState.PENDING
        return PhonePiece(true, "", null, faded = state != StepState.DONE, current = i >= 0 && i == s.current)
    }
    return full.copy(
        wallPiece = if (s.steps.any { it.kind == StepKind.WALLPAPER }) piece(StepKind.WALLPAPER) else full.wallPiece,
        widgets = full.widgets.mapIndexed { i, w -> PhoneWidget(w.doc, piece(StepKind.WIDGET, i)) },
        iconsPiece = full.iconsPiece?.let { piece(StepKind.ICONS) },
        gaps = false,
    )
}

/** One 8dp segment per step: filled when done, outlined while waiting, faint when skipped. */
@Composable
private fun StepBar(s: LookSetup) {
    val ink = LocalContentColor.current
    Row(
        Modifier.fillMaxWidth().padding(top = 22.dp).semantics { contentDescription = "${s.done} of ${s.steps.size} done" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        s.steps.forEachIndexed { i, step ->
            val m = Modifier.weight(1f).height(8.dp).clip(CircleShape)
            Box(
                when (step.state) {
                    StepState.DONE -> m.background(ink)
                    StepState.SKIPPED -> m.background(ink.copy(alpha = 0.18f))
                    StepState.PENDING -> m.border(2.dp, ink.copy(alpha = if (i == s.current) 1f else 0.45f), CircleShape)
                },
            )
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
                ?: (
                    if (r.pictureAsset != null) {
                        "Included with Alloy. Replaces your Home wallpaper; your lock screen stays as it is."
                    } else {
                        "A picture from ${(look.wallpaper as? LookWallpaper.Picture)?.url?.let { runCatching { java.net.URI(it).host }.getOrNull() } ?: ""}. Alloy downloads it and sets it; your lock screen stays as it is."
                    }
                    ).takeIf { look.wallpaper is LookWallpaper.Picture }
                ?: "${WALL_NAMES.getOrElse(still?.scene ?: 0) { "" }} in ${still?.palette ?: look.palette}. Alloy sets it after you confirm; your lock screen stays as it is."
            StepKind.WIDGET -> "Android will ask where to put it." +
                if (look.widgets.getOrNull(s.widget) is LookWidget.Player || r.widgets.getOrNull(s.widget)?.category.equals("Music", true)) " Needs notification access to see what's playing." else ""
            StepKind.ICONS -> "Alloy styles its Home shortcuts and icon export with them. To restyle every app, pick an Alloy icon pack in your launcher's icon settings."
        }
    }
}
