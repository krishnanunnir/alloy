package dev.vulcanlauncher.alloy.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.vulcanlauncher.alloy.data.AppPrefs
import dev.vulcanlauncher.alloy.data.DeviceExtraTelemetry
import dev.vulcanlauncher.alloy.data.UpdateMode
import dev.vulcanlauncher.alloy.data.VulcanNotificationListener
import dev.vulcanlauncher.alloy.host.WidgetUpdateCoordinator
import dev.vulcanlauncher.alloy.ui.theme.*

internal enum class SettingsPage(val title: String) {
    INDEX("Settings"), ACCESS("Widget access"), UPDATES("Widget updates"), WEATHER("Weather city"),
    BACKUP("Backup & restore"), STUDIO("Web Studio"), ADVANCED("Advanced"),
}

@Composable
private fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (title != null) Text(title, Modifier.padding(top = 20.dp), style = AlloyType.Heading2, color = Ink)
    Column(Modifier.fillMaxWidth(), content = content)
}

@Composable
private fun Setting(
    title: String,
    detail: String = "",
    icon: ImageVector? = null,
    status: String? = null,
    checked: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val action = when {
        onClick == null -> Modifier
        checked != null -> Modifier.toggleable(checked, role = Role.Switch) { onClick() }
        else -> Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).then(action).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(21.dp), tint = Ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = AlloyType.Action, color = Ink)
            if (detail.isNotEmpty()) Text(detail, style = AlloyType.RowSmall, color = Muted)
        }
        when {
            checked != null -> Switch(checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = Ink))
            status != null -> Text(status, style = AlloyType.Action, color = if (onClick == null) Good else Ink)
            onClick != null -> Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Muted)
        }
    }
}

@Composable
private fun DividerLine() = HorizontalDivider(color = Line)

@Composable
private fun AccessRow(name: String, purpose: String, enabled: Boolean, enable: () -> Unit) {
    Setting(name, purpose, status = if (enabled) "Enabled" else "Enable", onClick = if (enabled) null else enable)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsSheet(
    state: AlloyUiState,
    vm: AlloyViewModel,
    initialPage: SettingsPage = SettingsPage.INDEX,
    onRequestCalendarPerm: () -> Unit,
    onRequestBluetoothPerm: () -> Unit,
    onRequestActivityPerm: () -> Unit,
    onRequestAudioPerm: () -> Unit,
    onRequestNotifPerm: () -> Unit = {},
    onPickWallpaperBackdrop: () -> Unit,
    onExportBackupPack: () -> Unit,
    onImportBackupPack: () -> Unit,
    onOpenApiConnections: () -> Unit,
    onOpenWebStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var page by rememberSaveable(initialPage) { mutableStateOf(initialPage) }
    var cityQuery by rememberSaveable { mutableStateOf("") }
    var studioUrl by rememberSaveable(state.prefs.studioUrl) { mutableStateOf(state.prefs.studioUrl) }
    val owner = LocalLifecycleOwner.current
    var resumeVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeVersion++
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            vm.clearCitySearch()
        }
    }

    fun openSettings(action: String, packageOnly: Boolean = false) {
        val intent = Intent(action)
        if (packageOnly) intent.data = Uri.parse("package:${ctx.packageName}")
        runCatching { ctx.startActivity(intent) }.onFailure { vm.showMessage("This setting is unavailable on your device") }
    }

    val indexScroll = rememberScrollState()
    val navigateBack: () -> Unit = {
        if (page == SettingsPage.INDEX || (initialPage != SettingsPage.INDEX && page == initialPage)) onDismiss() else page = SettingsPage.INDEX
    }
    Dialog(
        onDismissRequest = navigateBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
        val settingsSnackbar = remember { SnackbarHostState() }
        LaunchedEffect(state.statusMessage) {
            val msg = state.statusMessage
            if (!msg.isNullOrEmpty()) {
                settingsSnackbar.showSnackbar(msg)
                vm.showMessage(null)
            }
        }
        Box(Modifier.fillMaxSize().background(Ground).safeDrawingPadding().imePadding()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.capWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page != SettingsPage.INDEX) {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Ink)
                    }
                }
                Text(page.title, Modifier.weight(1f).padding(start = if (page == SettingsPage.INDEX) 6.dp else 0.dp), style = if (page == SettingsPage.INDEX) AlloyType.TitleSmall else AlloyType.Heading1)
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close settings", tint = Muted) }
            }
            key(page) {
                val scroll = if (page == SettingsPage.INDEX) indexScroll else rememberScrollState()
                Column(
                    Modifier.capWidth().verticalScroll(scroll).padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (page) {
                        SettingsPage.INDEX -> {
                            Group("Widgets") {
                                Setting("Widget access", "Music, calendar and device data", Icons.Outlined.Shield) { page = SettingsPage.ACCESS }
                                DividerLine()
                                Setting("Widget updates", state.prefs.updateMode.label, Icons.Outlined.Update) { page = SettingsPage.UPDATES }
                                DividerLine()
                                Setting("Weather city", state.prefs.weatherCity.ifBlank { "Not set" }, Icons.Outlined.Cloud) { page = SettingsPage.WEATHER }
                                DividerLine()
                                Setting("Glass backdrop", if (state.hasWallpaperBackdrop) "Change wallpaper image" else "Choose a wallpaper image",
                                    Icons.Outlined.Image, onClick = onPickWallpaperBackdrop)
                            }
                            Group("Data & privacy") {
                                Setting("Offline-only mode", "Pause weather, feeds and web requests.", checked = state.prefs.offlineOnly) {
                                    vm.updatePrefs(state.prefs.copy(offlineOnly = !state.prefs.offlineOnly))
                                }
                                DividerLine()
                                Setting("Connected services", "${state.apiConnections.size} connected", Icons.Outlined.Link, onClick = onOpenApiConnections)
                                DividerLine()
                                Setting("Backup & restore", icon = Icons.Outlined.Inventory2) { page = SettingsPage.BACKUP }
                            }
                            Group("Studio & tools") {
                                Setting("Web Studio", "Open or configure Web Studio address", Icons.Outlined.Web) { page = SettingsPage.STUDIO }
                                DividerLine()
                                Setting("Advanced", if (Build.VERSION.SDK_INT >= 35) "Automations and picker previews" else "Automations",
                                    Icons.Outlined.Tune) { page = SettingsPage.ADVANCED }
                            }
                        }
                        SettingsPage.ACCESS -> key(resumeVersion) {
                            Text("Only enable what your widgets use.", style = AlloyType.Body, color = Muted)
                            Group {
                                val listener = ComponentName(ctx, VulcanNotificationListener::class.java)
                                val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                    ctx.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(listener) == true
                                } else {
                                    Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")
                                        ?.split(":")?.any { ComponentName.unflattenFromString(it) == listener } == true
                                }
                                AccessRow("Music & notifications", "Read notifications to show song details, album art and alerts.", granted) {
                                    openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                }
                                DividerLine()
                                AccessRow("Calendar", "Show upcoming events.",
                                    ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED, onRequestCalendarPerm)
                                DividerLine()
                                AccessRow("Bluetooth", "Show connected devices.", DeviceExtraTelemetry.hasBluetoothPermission(ctx), onRequestBluetoothPerm)
                                DividerLine()
                                AccessRow("Screen time", "Show app usage.", DeviceExtraTelemetry.hasUsageAccess(ctx)) {
                                    openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                }
                                DividerLine()
                                AccessRow("Steps", "Show activity counts.", DeviceExtraTelemetry.hasActivityRecognition(ctx), onRequestActivityPerm)
                                DividerLine()
                                AccessRow(
                                    "Audio visualizer",
                                    "React to live music playback audio (optional; smooth animation works without it).",
                                    ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                                    onRequestAudioPerm,
                                )
                            }
                        }
                        SettingsPage.UPDATES -> {
                            Group("Update mode") {
                                Column(Modifier.selectableGroup()) {
                                    for (mode in UpdateMode.entries) {
                                        val selected = state.prefs.updateMode == mode
                                        Row(
                                            Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                                                vm.updatePrefs(state.prefs.copy(updateMode = mode))
                                                if (mode == UpdateMode.RELIABLE && Build.VERSION.SDK_INT >= 33 &&
                                                    ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    onRequestNotifPerm()
                                                }
                                            }.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = Ink))
                                            Column {
                                                Text(mode.label, style = AlloyType.Action, color = Ink)
                                                Text(when (mode) {
                                                    UpdateMode.SMART -> "Update each minute while the screen is on."
                                                    UpdateMode.RELIABLE -> "Frequent updates with a persistent notification."
                                                    UpdateMode.CONSERVATIVE -> "Update every five minutes while the screen is on."
                                                }, style = AlloyType.RowSmall)
                                            }
                                        }
                                    }
                                }
                            }
                            key(resumeVersion) {
                                Group {
                                    if (Build.VERSION.SDK_INT >= 33 && state.prefs.updateMode == UpdateMode.RELIABLE) {
                                        AccessRow(
                                            "Sync notification",
                                            "Show Reliable Service status notification.",
                                            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                                            onRequestNotifPerm,
                                        )
                                        DividerLine()
                                    }
                                    if (Build.VERSION.SDK_INT >= 31) {
                                        AccessRow("Precise clock updates", "Allow exact alarms for minute-by-minute updates.",
                                            WidgetUpdateCoordinator.canScheduleExactClockTicks(ctx)) {
                                            openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageOnly = true)
                                        }
                                        DividerLine()
                                    }
                                    Setting("Refresh data now", icon = Icons.Outlined.Refresh) { vm.refreshNetworkDataNow() }
                                    DividerLine()
                                    val unrestricted = ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true
                                    Setting("Background updates", if (unrestricted) "Unrestricted" else "If widgets stop updating, check battery settings.") {
                                        openSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    }
                                }
                            }
                        }
                        SettingsPage.BACKUP -> Group {
                            Setting("Back up widgets", "Save a copy to a file.", Icons.Outlined.FileUpload, onClick = onExportBackupPack)
                            DividerLine()
                            Setting("Restore backup", "Choose an existing backup.", Icons.Outlined.FileOpen, onClick = onImportBackupPack)
                        }
                        SettingsPage.ADVANCED -> Group {
                            Setting("Tasker & MacroDroid", "Let automations update widget values.", checked = state.prefs.taskerBridgeEnabled) {
                                vm.updatePrefs(state.prefs.copy(taskerBridgeEnabled = !state.prefs.taskerBridgeEnabled))
                            }
                            if (Build.VERSION.SDK_INT >= 35) {
                                DividerLine()
                                Setting("Update picker previews", "Refresh the Android widget picker.") { vm.refreshPickerPreviewsNow() }
                            }
                        }
                        SettingsPage.WEATHER -> {
                            if (state.prefs.hasWeatherCity) {
                                Text("Current city · ${state.prefs.weatherCity}", style = AlloyType.Body, color = Muted)
                            } else {
                                Text(
                                    "No city set yet. Sun times estimate from your time zone; choose a city for local weather and exact sun times.",
                                    style = AlloyType.Body,
                                    color = Muted,
                                )
                            }
                            if (state.prefs.offlineOnly) {
                                Text("Turn off Offline-only mode in Settings to search for a city.", style = AlloyType.Body, color = Muted)
                            } else {
                                OutlinedTextField(
                                    cityQuery,
                                    { cityQuery = it },
                                    Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Search city (Open-Meteo)") },
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                        onSearch = { if (cityQuery.trim().length >= 2) vm.searchCities(cityQuery) },
                                    ),
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { vm.searchCities(cityQuery) }, enabled = cityQuery.trim().length >= 2 && !state.searchingCities,
                                        colors = ButtonDefaults.buttonColors(containerColor = Ink)) {
                                        Text(if (state.searchingCities) "Searching…" else "Find")
                                    }
                                    if (state.prefs.hasWeatherCity) {
                                        TextButton(onClick = {
                                            vm.updatePrefs(state.prefs.copy(weatherCity = "", weatherLat = Double.NaN, weatherLon = Double.NaN))
                                            vm.showMessage("Cleared weather city")
                                        }) { Text("Clear city") }
                                    }
                                }
                                if (state.citySearchResults.isNotEmpty()) {
                                    Group {
                                        for (city in state.citySearchResults.take(4)) {
                                            Setting(city.name, listOf(city.admin, city.country).filter { it.isNotBlank() }.joinToString(", ")) {
                                                vm.updatePrefs(state.prefs.copy(weatherCity = city.name, weatherLat = city.lat, weatherLon = city.lon))
                                                cityQuery = ""
                                                if (initialPage == SettingsPage.WEATHER) onDismiss() else page = SettingsPage.INDEX
                                            }
                                        }
                                    }
                                } else if (state.citySearchRan && !state.searchingCities) {
                                    Text("No matching cities found. Check spelling or your connection.", style = AlloyType.Body, color = Muted)
                                }
                            }
                        }
                        SettingsPage.STUDIO -> {
                            Group {
                                Setting("Open Web Studio", "Create and edit widgets in your browser.", onClick = onOpenWebStudio)
                            }
                            OutlinedTextField(studioUrl, { studioUrl = it }, Modifier.fillMaxWidth(), label = { Text("Studio address") }, singleLine = true)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val trimmed = studioUrl.trim()
                                    val ok = dev.vulcanlauncher.alloy.model.WidgetBackupPack.isValidStudioUrl(trimmed)
                                    if (!ok) {
                                        vm.showMessage("Studio address must use https:// (or http://localhost)")
                                    } else {
                                        vm.updatePrefs(state.prefs.copy(studioUrl = trimmed))
                                        vm.showMessage("Web studio address saved")
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = Ink)) { Text("Save") }
                                TextButton(onClick = {
                                    studioUrl = AppPrefs.DEFAULT_STUDIO_URL
                                    vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl))
                                    vm.showMessage("Web studio address reset")
                                }) { Text("Reset") }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(settingsSnackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) {
            Snackbar(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(26.dp), containerColor = Dock, contentColor = androidx.compose.ui.graphics.Color.White) {
                Text(it.visuals.message, style = AlloyType.Body)
            }
        }
        }
    }
}
