package dev.vulcanlauncher.alloy.ui

import android.appwidget.AppWidgetManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.vulcanlauncher.alloy.data.PlacedWidgetBinding
import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.GlobalType
import dev.vulcanlauncher.alloy.model.ThemeCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.withGlobalValue
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Dock
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.LocalField
import dev.vulcanlauncher.alloy.ui.theme.ProvideField
import java.util.Locale
import kotlin.math.roundToInt

private val QUICK_SWATCHES = listOf("#2563EB", "#E8721C", "#121417", "#16A34A", "#DC2626", "#7C3AED", "#D97706", "#0D9488", "#FFFFFF")

/**
 * A widget's own full screen: its dominant color as the field, the widget at up to 350dp in the middle, [content] under
 * it scrolling, and [bottom] (the primary action) pinned above the navigation bar so it stays reachable.
 */
@Composable
private fun WidgetFrame(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    onBack: () -> Unit,
    sub: String,
    dark: Boolean = false,
    onDocChange: ((WidgetDocument) -> Unit)? = null,
    stageOverlay: @Composable () -> Unit = {},
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val renderCtx = remember(ctx, dark, doc.globals) {
        val sceneOverrides = doc.globals.filter { it.scope.equals("scene", ignoreCase = true) }.associate { it.name to it.value }
        ctx.copy(darkMode = dark, sceneVars = if (sceneOverrides.isEmpty()) ctx.sceneVars else ctx.sceneVars + sceneOverrides)
    }
    val r = rememberRender(doc, renderCtx, vm)
    val f = remember(r?.dominant) { r?.dominant?.let(::fieldFromLead) ?: fieldOf(null) }
    val wall = doc.kind == DocumentKind.WALLPAPER
    ProvideField(if (dark) Dock else Color(f.field), if (dark) Color.White else Color(f.ink)) {
        StatusBarIcons(!dark)
        FullScreen(onBack, LocalField.current.field) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Column(Modifier.capWidth().align(Alignment.CenterHorizontally)) {
                        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            CloseAction(onBack)
                            Spacer(Modifier.weight(1f))
                            stageOverlay()
                        }
                        Column(Modifier.padding(horizontal = 22.dp)) {
                            ScreenTitle(doc.name)
                            Text(sub, style = AlloyType.Sub, color = quiet(), modifier = Modifier.padding(top = 10.dp))
                        }
                        Box(Modifier.fillMaxWidth().heightIn(min = if (wall) 380.dp else if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700) 200.dp else 300.dp).padding(horizontal = 20.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
                            val m = if (wall) Modifier.size(190.dp, 380.dp).clip(RoundedCornerShape(26.dp)) else Modifier.widthIn(max = if (cellSpan(doc) <= 2) 250.dp else 350.dp).fillMaxWidth().aspectRatio(docAspect(doc))
                            RenderedPicture(doc, r, vm, m, contentScale = if (wall) ContentScale.Crop else ContentScale.Fit, onDocChange = onDocChange)
                        }
                        Column(Modifier.padding(horizontal = 22.dp), content = content)
                    }
                }
                Column(Modifier.capWidth().align(Alignment.CenterHorizontally).padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 12.dp), content = bottom)
            }
        }
    }
}

/** Title and detail copy for missing API connections; keyless blueprints don't claim a token is needed. */
internal fun missingApiPrompt(doc: WidgetDocument, missing: List<String>): Pair<String, String> {
    val needsToken =
        missing.any { id ->
            val spec = doc.apiSpecs.firstOrNull { it.id.equals(id, ignoreCase = true) }
            spec == null || spec.headerNames.isNotEmpty()
        }
    val names = missing.joinToString(", ")
    return if (needsToken) {
        "Needs a token" to "Connect $names to fill this widget. Tokens stay on this phone."
    } else {
        "Needs API connection" to "Connect $names to load live data for this widget."
    }
}

/** Missing-API prompt, with one tap to the API vault prefilled from the widget's blueprint. */
@Composable
private fun NeedsToken(doc: WidgetDocument, missing: List<String>, onOpenApiVault: (ApiBlueprint) -> Unit) {
    if (missing.isEmpty()) return
    val first = missing.first()
    val blueprint = doc.apiSpecs.firstOrNull { it.id.equals(first, true) } ?: ApiBlueprint(id = first, name = first)
    val (title, detail) = remember(doc, missing) { missingApiPrompt(doc, missing) }
    val ink = LocalContentColor.current
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(22.dp)).border(2.5.dp, ink, RoundedCornerShape(22.dp)).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AlloyType.State)
            Text(detail, style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 2.dp))
        }
        MiniButton("Connect", { onOpenApiVault(blueprint) })
    }
}

/** Weather / sun-times city prompt when a weather or astronomy widget is shown before the user picks a city. */
@Composable
internal fun NeedsWeatherCity(
    needsWeather: Boolean,
    needsAstronomy: Boolean,
    hasWeatherCity: Boolean,
    onSetWeatherCity: () -> Unit,
) {
    if (hasWeatherCity || (!needsWeather && !needsAstronomy)) return
    val ink = LocalContentColor.current
    val title = if (needsWeather) "Choose your weather city" else "Set your city for sun times"
    val detail =
        if (needsWeather) {
            "Pick your city in Settings so weather and sun times match your location."
        } else {
            "Sun times currently estimate from your time zone. Pick your city for exact times."
        }
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(22.dp)).border(2.5.dp, ink, RoundedCornerShape(22.dp)).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AlloyType.State)
            Text(detail, style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 2.dp))
        }
        MiniButton("Set city", onSetWeatherCity)
    }
}

/** Missing-permission hint for Calendar / Media / Bluetooth / Steps / Screen Time widgets. */
@Composable
private fun NeedsAccess(deps: dev.vulcanlauncher.alloy.formula.DataDependencies, onOpenAccessSettings: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val owner = LocalLifecycleOwner.current
    var resumeVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumeVersion++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val missing = remember(deps, resumeVersion) {
        buildList {
            if (deps.needsCalendar && ctx.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                add("Calendar")
            }
            if (deps.needsMedia || deps.needsNotifs) {
                val listener = android.content.ComponentName(ctx, dev.vulcanlauncher.alloy.data.VulcanNotificationListener::class.java)
                val granted =
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                        ctx.getSystemService(android.app.NotificationManager::class.java)?.isNotificationListenerAccessGranted(listener) == true
                    } else {
                        android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")
                            ?.split(":")?.any { android.content.ComponentName.unflattenFromString(it) == listener } == true
                    }
                if (!granted) add("Music & notifications")
            }
            if (deps.needsBluetooth && !dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.hasBluetoothPermission(ctx)) {
                add("Bluetooth")
            }
            if (deps.needsUsage && !dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.hasUsageAccess(ctx)) {
                add("Screen time")
            }
            if (deps.needsHealth && !dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry.hasActivityRecognition(ctx)) {
                add("Steps")
            }
            if (deps.needsAudioFft && ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                add("Microphone")
            }
        }
    }
    if (missing.isEmpty()) return
    val ink = LocalContentColor.current
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(22.dp)).border(2.5.dp, ink, RoundedCornerShape(22.dp)).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Needs widget access", style = AlloyType.State)
            Text("Enable ${missing.joinToString(", ")} in Settings so this widget shows live data.", style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 2.dp))
        }
        MiniButton("Access", onOpenAccessSettings)
    }
}

private fun missingApis(doc: WidgetDocument, connectedApiIds: Set<String>) = FormulaAnalyzer.analyze(doc).apiNames.filterNot { it in connectedApiIds }

/** A widget you could add: picture, one sentence, one button. Also used for a scanned or opened link. */
@Composable
internal fun GalleryScreen(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    primaryLabel: String,
    fromLink: Boolean,
    connectedApiIds: Set<String>,
    hasWeatherCity: Boolean,
    onPrimary: () -> Unit,
    onOpenApiVault: (ApiBlueprint) -> Unit,
    onSetWeatherCity: () -> Unit,
    onOpenAccessSettings: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    WidgetFrame(
        doc, ctx, vm, onDismiss, sizeLine(doc),
        bottom = { PrimaryButton(primaryLabel, onPrimary, Modifier.fillMaxWidth(), if (doc.kind == DocumentKind.WALLPAPER) null else Icons.Outlined.Add) },
    ) {
        if (doc.description.isNotBlank()) Text(doc.description, style = AlloyType.Body, modifier = Modifier.padding(bottom = 12.dp))
        NeedsWeatherCity(deps.needsWeather || deps.needsAqi, deps.needsAstronomy, hasWeatherCity, onSetWeatherCity)
        NeedsAccess(deps, onOpenAccessSettings)
        NeedsToken(doc, remember(deps, connectedApiIds) { deps.apiNames.filterNot { it in connectedApiIds } }, onOpenApiVault)
        // A widget from someone else must say before it is added that it will read the user's saved connections.
        val shared = remember(deps, connectedApiIds) { deps.apiNames.filter { it in connectedApiIds } }
        if (fromLink && shared.isNotEmpty()) {
            Text("Adding this widget lets it use your saved connection(s): ${shared.joinToString(", ")}.", style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** After a confirmed pin: where the widget went and the two next steps. */
@Composable
internal fun AddedScreen(
    binding: PlacedWidgetBinding,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    hasWeatherCity: Boolean,
    onSetWeatherCity: () -> Unit,
    onOpenAccessSettings: () -> Unit = {},
    onGoHome: () -> Unit,
    onMakeItYours: () -> Unit,
    onDismiss: () -> Unit,
) {
    val doc = binding.document
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    val view = LocalView.current
    val reduce = rememberReducedMotion()
    val shown = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        shown.animateTo(1f, tween(if (reduce) 0 else 420, easing = dev.vulcanlauncher.alloy.ui.theme.EaseOutExpo))
    }
    WidgetFrame(
        doc, ctx, vm, onDismiss, "On your Home screen",
        stageOverlay = {
            Row(
                Modifier.padding(end = 8.dp).graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 12.dp.toPx() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("On Home", style = AlloyType.State)
            }
        },
        bottom = {
            PrimaryButton("Go to Home", onGoHome, Modifier.fillMaxWidth(), Icons.Outlined.Home)
            TextAction("Make it yours", onMakeItYours, Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
        },
    ) {
        Text("${doc.name} is on your Home screen. Change it any time from Your screen.", style = AlloyType.Body)
        NeedsWeatherCity(deps.needsWeather || deps.needsAqi, deps.needsAstronomy, hasWeatherCity, onSetWeatherCity)
        NeedsAccess(deps, onOpenAccessSettings)
    }
}

/**
 * One of the user's widgets: its state, the things they can change (applied at once), and the rarer actions.
 * [placed] is the Home instance this screen edits, if any.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MyWidgetScreen(
    initial: WidgetDocument,
    placed: PlacedWidgetBinding?,
    state: AlloyUiState,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    configuring: Boolean,
    connectedApiIds: Set<String>,
    onAdd: (WidgetDocument) -> Unit,
    onEditOnWeb: (WidgetDocument) -> Unit,
    onCopyLink: (WidgetDocument) -> Unit,
    onRemove: (() -> Unit)?,
    onOpenApiVault: (ApiBlueprint) -> Unit,
    onSetWeatherCity: () -> Unit,
    onOpenAccessSettings: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var doc by remember(initial.id, placed?.appWidgetId) { mutableStateOf(initial) }
    var lastInitial by remember(initial.id, placed?.appWidgetId) { mutableStateOf(initial) }
    // Adopt persisted updates (e.g. after a flush/rotation) unless the user has an unsaved local edit.
    LaunchedEffect(initial) {
        if (doc == lastInitial) doc = initial
        lastInitial = initial
    }
    var dark by remember { mutableStateOf(false) }
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    val isWallpaper = doc.kind == DocumentKind.WALLPAPER
    val isLiveWallpaper = isWallpaper && state.wallpaperIsLive && state.activeWallpaper?.id == doc.id
    // Changes show on Home at once; the short wait keeps slider drags from writing every frame.
    // The debounce lives in the ViewModel, so leaving this screen within 350ms never drops the tweak.
    LaunchedEffect(doc, initial) {
        if (doc == initial) {
            vm.cancelPendingTweaks()
        } else {
            vm.saveTweaksDebounced(doc, placed?.appWidgetId ?: AppWidgetManager.INVALID_APPWIDGET_ID)
        }
    }
    // Flush any pending tweak when leaving this screen, so nothing is lost on fast navigation.
    DisposableEffect(Unit) {
        onDispose { vm.flushPendingTweaks() }
    }
    val onHome = placed != null || isLiveWallpaper
    WidgetFrame(
        doc, ctx, vm, onDismiss,
        sub = when {
            isLiveWallpaper -> "Your live wallpaper"
            placed != null -> "On your Home screen · ${placedGridLabel(doc, placed.appWidgetId)}"
            else -> sizeLine(doc)
        },
        dark = dark,
        onDocChange = { doc = it },
        stageOverlay = { LightDark(dark) { dark = it } },
        bottom = {
            when {
                configuring -> PrimaryButton("Use this widget", { onAdd(doc) }, Modifier.fillMaxWidth())
                onHome -> SecondaryButton(if (isWallpaper) "Set again" else "Add again", { onAdd(doc) }, Modifier.fillMaxWidth())
                else -> PrimaryButton(if (isWallpaper) "Set as wallpaper" else "Add to Home", { onAdd(doc) }, Modifier.fillMaxWidth(), if (isWallpaper) null else Icons.Outlined.Add)
            }
        },
    ) {
        NeedsWeatherCity(deps.needsWeather || deps.needsAqi, deps.needsAstronomy, state.prefs.hasWeatherCity, onSetWeatherCity)
        NeedsAccess(deps, onOpenAccessSettings)
        NeedsToken(doc, remember(doc, connectedApiIds) { missingApis(doc, connectedApiIds) }, onOpenApiVault)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GlobalControls(doc) { doc = it }
            if (placed != null) PlacedControls(placed, state.hasWallpaperBackdrop, vm)
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextAction("Edit on web", { onEditOnWeb(doc) }, icon = Icons.Outlined.Language)
            TextAction("Copy link", { onCopyLink(doc) }, icon = Icons.Outlined.ContentCopy)
            if (onRemove != null) TextAction("Remove", onRemove, icon = Icons.Outlined.Delete)
        }
    }
}

/** Preview the widget on a light or a dark wallpaper. */
@Composable
private fun LightDark(dark: Boolean, onChange: (Boolean) -> Unit) {
    val ink = LocalContentColor.current
    Row(Modifier.padding(end = 6.dp).clip(CircleShape).border(2.dp, ink, CircleShape).padding(3.dp)) {
        for ((label, isDark) in listOf("Light" to false, "Dark" to true)) {
            val on = dark == isDark
            Box(
                Modifier.heightIn(min = 42.dp).clip(CircleShape).background(if (on) ink else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onChange(isDark) }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, style = AlloyType.Action, color = if (on) LocalField.current.field else ink) }
        }
    }
}

@Composable
private fun fieldSwitchColors() = LocalContentColor.current.let { ink ->
    val field = LocalField.current.field
    SwitchDefaults.colors(
        checkedThumbColor = field, checkedTrackColor = ink, checkedBorderColor = ink,
        uncheckedThumbColor = ink, uncheckedTrackColor = Color.Transparent, uncheckedBorderColor = ink,
    )
}

@Composable
private fun fieldSliderColors() = LocalContentColor.current.let { ink ->
    SliderDefaults.colors(thumbColor = ink, activeTrackColor = ink, inactiveTrackColor = ink.copy(alpha = 0.22f), activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
}

@Composable
private fun SwitchRow(title: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(on, role = Role.Switch) { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AlloyType.RowTitle)
            if (detail != null) Text(detail, style = AlloyType.Small, color = quiet())
        }
        Switch(checked = on, onCheckedChange = null, colors = fieldSwitchColors())
    }
}

@Composable
private fun SliderRow(title: String, value: String, content: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(title, style = AlloyType.RowTitle, modifier = Modifier.weight(1f))
            Text(value, style = AlloyType.State)
        }
        content()
    }
}

/** The widget's Quick Globals: colors, switches, lists, numbers and text. */
@Composable
private fun GlobalControls(doc: WidgetDocument, onChange: (WidgetDocument) -> Unit) {
    val ink = LocalContentColor.current
    for (g in doc.globals) {
        // Skip internal design-token bindings and formula-backed values that aren't user-editable literals.
        if (g.name.startsWith("tok_", ignoreCase = true)) continue
        if (g.type == GlobalType.TEXT && g.value.trim().startsWith("$")) continue
        val rawLabel = g.label.ifBlank { g.name }
        val label = if ('_' in rawLabel && ' ' !in rawLabel) rawLabel.replace('_', ' ').replaceFirstChar { it.uppercase() } else rawLabel
        when (g.type) {
            GlobalType.COLOR ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, style = AlloyType.RowTitle)
                    val swatches = remember(g.name) {
                        val init = g.value.trim()
                        if (init.startsWith("#") && QUICK_SWATCHES.none { it.equals(init, true) }) listOf(init) + QUICK_SWATCHES else QUICK_SWATCHES
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (h in swatches) {
                            val selected = g.value.equals(h, true)
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton) { onChange(doc.withGlobalValue(g.name, h)) }
                                    .semantics { contentDescription = h },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(if (selected) 42.dp else 36.dp).border(if (selected) 3.dp else 0.dp, if (selected) ink else Color.Transparent, CircleShape).padding(if (selected) 5.dp else 0.dp).clip(CircleShape).background(hex(h)).border(1.dp, ink.copy(alpha = 0.18f), CircleShape))
                            }
                        }
                    }
                }
            GlobalType.SWITCH -> {
                val on = g.value.equals("true", true) || g.value == "1"
                SwitchRow(label, null, on) { onChange(doc.withGlobalValue(g.name, if (it) "true" else "false")) }
            }
            GlobalType.LIST, GlobalType.TIMEZONE -> {
                val opts = g.options.ifEmpty { WORLD_TIMEZONES.take(10).map { it.code } }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, style = AlloyType.RowTitle)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (opt in opts) {
                            val on = g.value.equals(opt, true)
                            Box(
                                Modifier.heightIn(min = 44.dp).clip(CircleShape).then(if (on) Modifier.background(ink) else Modifier.border(2.dp, ink, CircleShape))
                                    .selectable(on, role = Role.RadioButton) { onChange(doc.withGlobalValue(g.name, opt)) }.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(opt.substringAfterLast('/').replace('_', ' '), style = AlloyType.Action, color = if (on) LocalField.current.field else ink, maxLines = 1) }
                        }
                    }
                }
            }
            GlobalType.NUMBER -> {
                val cur = g.value.toFloatOrNull() ?: g.min
                val hi = if (g.max > g.min) g.max else g.min + 100f
                SliderRow(label, if (cur % 1f == 0f) cur.toInt().toString() else String.format(Locale.US, "%.1f", cur)) {
                    Slider(
                        value = cur.coerceIn(g.min, hi),
                        onValueChange = { v -> onChange(doc.withGlobalValue(g.name, if (g.step >= 1f) v.toInt().toString() else String.format(Locale.US, "%.1f", v))) },
                        valueRange = g.min..hi,
                        colors = fieldSliderColors(),
                    )
                }
            }
            else ->
                OutlinedTextField(
                    value = g.value,
                    onValueChange = { onChange(doc.withGlobalValue(g.name, it)) },
                    label = { Text(label) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = fieldTextColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
        }
    }
}

@Composable
private fun fieldTextColors() = LocalContentColor.current.let { ink ->
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = ink, unfocusedTextColor = ink, focusedBorderColor = ink, unfocusedBorderColor = ink.copy(alpha = 0.6f),
        focusedLabelColor = ink, unfocusedLabelColor = ink.copy(alpha = 0.74f), cursorColor = ink,
        focusedPlaceholderColor = ink.copy(alpha = 0.6f), unfocusedPlaceholderColor = ink.copy(alpha = 0.6f),
    )
}

/** Per-instance Home controls: scale, fill width and the transparent wallpaper cutout. */
@Composable
private fun PlacedControls(placed: PlacedWidgetBinding, hasWallpaperBackdrop: Boolean, vm: AlloyViewModel) {
    var scalePct by remember(placed.appWidgetId, placed.scalePct) { mutableIntStateOf(placed.scalePct) }
    var fillWidth by remember(placed.appWidgetId, placed.fillWidth) { mutableStateOf(placed.fillWidth) }
    SliderRow("Size on Home", "$scalePct%") {
        Slider(
            value = scalePct.toFloat(),
            onValueChange = { scalePct = (it / 5f).roundToInt() * 5 },
            onValueChangeFinished = { vm.updatePlacedWidgetScale(placed.appWidgetId, scalePct, fillWidth) },
            valueRange = 50f..200f,
            colors = fieldSliderColors(),
        )
    }
    SwitchRow("Fill cell width", "Expand across the full cell width without cropping height", fillWidth) {
        fillWidth = it
        vm.updatePlacedWidgetScale(placed.appWidgetId, scalePct, it)
    }
    if (hasWallpaperBackdrop) {
        var bd by remember(placed.appWidgetId) { mutableStateOf(placed.backdrop) }
        SwitchRow("Glass cutout", "Show a slice of your wallpaper behind it", bd.enabled) { on ->
            bd = bd.copy(enabled = on)
            vm.updatePlacedWidgetBackdrop(placed.appWidgetId, bd)
        }
        if (bd.enabled) {
            SliderRow("Slice position", "${(bd.yPct * 100).toInt()}%") {
                Slider(value = bd.yPct, onValueChange = { bd = bd.copy(yPct = it) }, onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placed.appWidgetId, bd) }, valueRange = 0f..0.75f, colors = fieldSliderColors())
            }
            SliderRow("Frost", "${bd.blurDp.toInt()} dp") {
                Slider(value = bd.blurDp, onValueChange = { bd = bd.copy(blurDp = it) }, onValueChangeFinished = { vm.updatePlacedWidgetBackdrop(placed.appWidgetId, bd) }, valueRange = 0f..24f, colors = fieldSliderColors())
            }
        }
    }
}

/** Paste a link: offers the widget or look already on the clipboard in one tap, else a field. */
@Composable
internal fun PasteSheet(
    clip: String?,
    ctx: FormulaContext,
    vm: AlloyViewModel,
    statusMessage: String? = null,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val clipTheme = remember(clip) { clip?.let { ThemeCodec.parseLink(it) } }
    val clipDoc = remember(clip) { if (clipTheme == null) vm.peekLink(clip) else null }
    var raw by rememberSaveable { mutableStateOf("") }
    AlloySheet(onDismiss, statusMessage = statusMessage) { _ ->
        Text("Paste an Alloy link", style = AlloyType.Heading1)
        if (clip != null && clipTheme != null) {
            Text("Theme on your clipboard · ${clipTheme.palette}", style = AlloyType.Body, color = quiet(), modifier = Modifier.padding(top = 14.dp))
            PrimaryButton("Preview ${clipTheme.name}", { onOpen(clip) }, Modifier.fillMaxWidth().padding(top = 12.dp))
        }
        if (clip != null && clipDoc != null) {
            Text("Found on your clipboard", style = AlloyType.Label, color = quiet(), modifier = Modifier.padding(top = 16.dp))
            ListRow(clipDoc.name, sizeLine(clipDoc), { onOpen(clip) }, thumb = { Thumb(clipDoc, ctx, vm) })
            PrimaryButton("Open ${clipDoc.name}", { onOpen(clip) }, Modifier.fillMaxWidth().padding(top = 8.dp))
            Text("Or paste a different one", style = AlloyType.Small, color = quiet(), modifier = Modifier.padding(top = 18.dp))
        }
        OutlinedTextField(
            value = raw,
            onValueChange = { raw = it },
            placeholder = { Text("alloy:// or https:// link", style = AlloyType.Mono) },
            textStyle = AlloyType.Mono,
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = fieldTextColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { if (raw.isNotBlank()) onOpen(raw) }),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        PrimaryButton("Open", { onOpen(raw) }, Modifier.fillMaxWidth().padding(top = 12.dp), enabled = raw.isNotBlank())
    }
}

/** A widget's small picture on a soft ground; wallpapers are cropped to fill. */
@Composable
internal fun Thumb(doc: WidgetDocument, ctx: FormulaContext, vm: AlloyViewModel) {
    val wall = doc.kind == DocumentKind.WALLPAPER
    Box(Modifier.size(76.dp, 60.dp).clip(RoundedCornerShape(14.dp)).background(dev.vulcanlauncher.alloy.ui.theme.Soft), contentAlignment = Alignment.Center) {
        if (wall) WidgetPicture(doc, ctx, vm, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else WidgetPicture(doc, ctx, vm, Modifier.size(64.dp, 48.dp))
    }
}
