package dev.vulcanlauncher.alloy.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.BorderStroke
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

private enum class SettingsPage(val title: String) {
    INDEX("Settings"), ACCESS("Widget access"), UPDATES("Widget updates"), WEATHER("Weather city"),
    BACKUP("Backup & restore"), STUDIO("Web Studio"), ADVANCED("Advanced"),
}

@Composable
private fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (title != null) Text(title, Modifier.padding(start = 12.dp, top = 8.dp), style = AlloyType.Pill, color = AlloyCopperText)
    Surface(shape = RoundedCornerShape(19.dp), color = AlloySurface, border = BorderStroke(1.dp, AlloyOutline)) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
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
        Modifier.fillMaxWidth().heightIn(min = 56.dp).then(action).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(21.dp), tint = AlloyCopperText)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = AlloyType.ButtonSmall, color = AlloyInk)
            if (detail.isNotEmpty()) Text(detail, style = AlloyType.Meta)
        }
        when {
            checked != null -> Switch(checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = AlloyCopper))
            status != null -> Text(status, style = AlloyType.Pill, color = if (onClick == null) AlloyGreen else AlloyCopperText)
            onClick != null -> Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = AlloyInkMuted)
        }
    }
}

@Composable
private fun DividerLine() = HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AlloyOutline)

@Composable
private fun AccessRow(name: String, purpose: String, enabled: Boolean, enable: () -> Unit) {
    Setting(name, purpose, status = if (enabled) "Enabled" else "Enable", onClick = if (enabled) null else enable)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsSheet(
    state: AlloyUiState,
    vm: AlloyViewModel,
    onRequestCalendarPerm: () -> Unit,
    onRequestBluetoothPerm: () -> Unit,
    onRequestActivityPerm: () -> Unit,
    onPickWallpaperBackdrop: () -> Unit,
    onExportBackupPack: () -> Unit,
    onImportBackupPack: () -> Unit,
    onOpenApiConnections: () -> Unit,
    onOpenWebStudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var page by rememberSaveable { mutableStateOf(SettingsPage.INDEX) }
    var cityQuery by rememberSaveable { mutableStateOf("") }
    var studioUrl by rememberSaveable(state.prefs.studioUrl) { mutableStateOf(state.prefs.studioUrl) }
    val owner = LocalLifecycleOwner.current
    var resumeVersion by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeVersion++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    fun openSettings(action: String, packageOnly: Boolean = false) {
        val intent = Intent(action)
        if (packageOnly) intent.data = Uri.parse("package:${ctx.packageName}")
        runCatching { ctx.startActivity(intent) }.onFailure { vm.showMessage("This setting is unavailable on your device") }
    }

    val indexScroll = rememberScrollState()
    val navigateBack: () -> Unit = {
        if (page == SettingsPage.INDEX) onDismiss() else page = SettingsPage.INDEX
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
        Column(Modifier.fillMaxSize().background(AlloyCanvas).safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page != SettingsPage.INDEX) {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = AlloyInk)
                    }
                }
                Text(page.title, Modifier.weight(1f), style = AlloyType.SheetTitle)
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close settings", tint = AlloyInkMuted) }
            }
            key(page) {
                val scroll = if (page == SettingsPage.INDEX) indexScroll else rememberScrollState()
                Column(
                    Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (page) {
                        SettingsPage.INDEX -> {
                            Group("Widgets") {
                                Setting("Widget access", "Music, calendar and device data", Icons.Outlined.Shield) { page = SettingsPage.ACCESS }
                                DividerLine()
                                Setting("Widget updates", state.prefs.updateMode.label, Icons.Outlined.Update) { page = SettingsPage.UPDATES }
                                DividerLine()
                                Setting("Weather city", state.prefs.weatherCity, Icons.Outlined.Cloud) { page = SettingsPage.WEATHER }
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
                                Setting("Web Studio", "Web address and desktop live sync", Icons.Outlined.Web) { page = SettingsPage.STUDIO }
                                DividerLine()
                                Setting("Advanced", if (Build.VERSION.SDK_INT >= 35) "Automations and picker previews" else "Automations",
                                    Icons.Outlined.Tune) { page = SettingsPage.ADVANCED }
                            }
                        }
                        SettingsPage.ACCESS -> key(resumeVersion) {
                            Text("Only enable what your widgets use.", style = AlloyType.Body)
                            Group {
                                val listener = ComponentName(ctx, VulcanNotificationListener::class.java)
                                val granted = ctx.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(listener) == true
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
                                            }.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = AlloyCopper))
                                            Column {
                                                Text(mode.label, style = AlloyType.ButtonSmall, color = AlloyInk)
                                                Text(when (mode) {
                                                    UpdateMode.SMART -> "Update each minute while the screen is on."
                                                    UpdateMode.RELIABLE -> "Frequent updates with a persistent notification."
                                                    UpdateMode.CONSERVATIVE -> "Update every five minutes while the screen is on."
                                                }, style = AlloyType.Meta)
                                            }
                                        }
                                    }
                                }
                            }
                            key(resumeVersion) {
                                Group {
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
                                Setting("Update picker previews", "Refresh the Android widget gallery.") { vm.refreshPickerPreviewsNow() }
                            }
                        }
                        SettingsPage.WEATHER -> {
                            Text("Current city · ${state.prefs.weatherCity}", style = AlloyType.Body)
                            if (state.prefs.offlineOnly) {
                                Text("Turn off Offline-only mode in Settings to search for a city.", style = AlloyType.Body)
                            } else {
                                OutlinedTextField(cityQuery, { cityQuery = it }, Modifier.fillMaxWidth(), singleLine = true,
                                    label = { Text("Search city (Open-Meteo)") })
                                Button(onClick = { vm.searchCities(cityQuery) }, enabled = cityQuery.trim().length >= 2,
                                    colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper)) { Text("Find") }
                                if (state.citySearchResults.isNotEmpty()) Group {
                                    for (city in state.citySearchResults.take(4)) {
                                        Setting(city.name, listOf(city.admin, city.country).filter { it.isNotBlank() }.joinToString(", ")) {
                                            vm.updatePrefs(state.prefs.copy(weatherCity = city.name, weatherLat = city.lat, weatherLon = city.lon))
                                            cityQuery = ""
                                            page = SettingsPage.INDEX
                                        }
                                    }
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
                                    vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl))
                                    vm.showMessage("Web studio address saved")
                                }, colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper)) { Text("Save") }
                                TextButton(onClick = {
                                    studioUrl = AppPrefs.DEFAULT_STUDIO_URL
                                    vm.updatePrefs(state.prefs.copy(studioUrl = studioUrl))
                                }) { Text("Reset") }
                            }
                            Group {
                                val sync = state.lanSync
                                Setting("Desktop live sync", "Receive edits over Wi-Fi.", checked = sync.running) { vm.toggleLanHotReload() }
                                if (sync.running) {
                                    DividerLine()
                                    Setting("Copy address and token", "${sync.url}\nToken: ${sync.token}\nPushes: ${sync.pushCount}", status = "Copy") {
                                        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                                            ClipData.newPlainText("Alloy Live Sync", "${sync.url} | ${sync.token}"),
                                        )
                                        vm.showMessage("Copied URL & token")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
