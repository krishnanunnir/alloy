package dev.vulcanlauncher.widgets.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.widgets.data.VulcanNotificationListener
import dev.vulcanlauncher.widgets.formula.FormulaAnalyzer
import dev.vulcanlauncher.widgets.formula.FormulaContext
import dev.vulcanlauncher.widgets.model.WidgetDocument
import dev.vulcanlauncher.widgets.model.newLayerId
import dev.vulcanlauncher.widgets.render.CanvasRenderer
import dev.vulcanlauncher.widgets.ui.theme.VulcanOrange
import dev.vulcanlauncher.widgets.ui.theme.VulcanStage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: EditorUiState,
    vm: EditorViewModel,
    onImportFile: () -> Unit,
    onRequestCalendarPerm: () -> Unit,
) {
    val configuring = state.configureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    var tab by remember(configuring, state.placedWidgets.size) {
        mutableIntStateOf(if (!configuring && state.placedWidgets.isNotEmpty()) 0 else 2)
    }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val tabs = listOf("On Home (${state.placedWidgets.size})", "My Widgets (${state.userPresets.size})", "Presets (${state.builtinPresets.size})")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (configuring) "Choose a Widget" else "Vulcan Widgets", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        if (configuring) {
                            Text("Pick a preset or create a custom design", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showAiSheet = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Build with AI", tint = VulcanOrange)
                    }
                    IconButton(onClick = onImportFile) { Icon(Icons.Default.FileOpen, contentDescription = "Import .vwgt or .json") }
                    IconButton(onClick = { showPasteDialog = true }) { Icon(Icons.Default.Link, contentDescription = "Paste share link or JSON") }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, contentDescription = "Data & Privacy Settings") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { vm.createBlankWidget() }, containerColor = VulcanOrange, contentColor = Color.White) {
                Icon(Icons.Default.Add, contentDescription = "New blank widget")
            }
        },
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad)) {
            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label, fontSize = 12.5.sp) })
                }
            }
            when (tab) {
                0 -> {
                    if (state.placedWidgets.isEmpty()) {
                        EmptyHint("No Vulcan Widgets placed on Home yet.\nLong-press your Home screen → Widgets → Vulcan Widgets, or tap Presets to explore & design.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(state.placedWidgets, key = { it.appWidgetId }) { b ->
                                WidgetPreviewCard(
                                    doc = b.document,
                                    ctx = state.telemetry,
                                    vm = vm,
                                    badge = "Home #${b.appWidgetId} · ${b.widthDp.toInt()}×${b.heightDp.toInt()} dp",
                                    deletable = false,
                                    onOpen = { vm.openEditor(b.document, b.appWidgetId, b.widthDp, b.heightDp) },
                                    onDelete = {},
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (state.userPresets.isEmpty()) {
                        EmptyHint("Your saved and imported widgets appear here.\nTap + to create from scratch, or customize any built-in preset.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(state.userPresets, key = { it.id }) { doc ->
                                WidgetPreviewCard(
                                    doc = doc,
                                    ctx = state.telemetry,
                                    vm = vm,
                                    badge = "${doc.designWidthDp.toInt()}×${doc.designHeightDp.toInt()} dp",
                                    deletable = true,
                                    onOpen = { vm.openEditor(doc) },
                                    onDelete = { vm.deletePreset(doc.id) },
                                )
                            }
                        }
                    }
                }
                2 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.builtinPresets, key = { it.id }) { preset ->
                            WidgetPreviewCard(
                                doc = preset,
                                ctx = state.telemetry,
                                vm = vm,
                                badge = "${preset.category} · ${preset.designWidthDp.toInt()}×${preset.designHeightDp.toInt()} dp",
                                deletable = false,
                                onOpen = { vm.openEditor(preset.copy(id = newLayerId("vw"))) },
                                onDelete = {},
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Import Link or JSON") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste #w= / #c= link, vwgt JSON, or vulcan-card-1 JSON") },
                    minLines = 4,
                    maxLines = 8,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.importFromText(raw)
                        showPasteDialog = false
                    },
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAiSheet) {
        AiBuilderSheet(
            currentDoc = null,
            onDismiss = { showAiSheet = false },
            onImportFile = onImportFile,
            onImported = { doc ->
                vm.openEditor(doc)
                vm.showMessage("Loaded AI widget \"${doc.name}\"")
            },
            onToast = { vm.showMessage(it) },
        )
    }

    if (showSettings) {
        SettingsSheet(
            state = state,
            vm = vm,
            onRequestCalendarPerm = onRequestCalendarPerm,
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun EmptyHint(msg: String) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(msg, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WidgetPreviewCard(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: EditorViewModel,
    badge: String,
    deletable: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val density = LocalDensity.current.density
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    val preview =
        remember(doc, ctx, density) {
            CanvasRenderer.renderToBitmap(
                doc = doc,
                ctx = ctx,
                widthDp = doc.designWidthDp,
                heightDp = doc.designHeightDp,
                density = density.coerceIn(1.5f, 2.25f),
                imageResolver = { k -> vm.loadAssetBitmap(k) },
                fontResolver = { k -> vm.loadCustomFont(k) },
            )
        }
    val aspect = (doc.designWidthDp / doc.designHeightDp).coerceIn(0.6f, 4.2f)

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(VulcanStage)
                        .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = preview.bitmap.asImageBitmap(),
                    contentDescription = doc.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(if (aspect <= 1.2f) 0.56f else 1f).aspectRatio(aspect),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        "$badge · ${deps.summaryBadges().take(3).joinToString(" · ")}",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (deletable) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete widget", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(onClick = onOpen) { Text("Edit", fontSize = 12.5.sp) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    state: EditorUiState,
    vm: EditorViewModel,
    onRequestCalendarPerm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var cityQuery by remember { mutableStateOf(state.prefs.weatherCity) }
    val hasCalendar = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Data & Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline-only mode", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Block all optional weather, RSS, and JSON network calls.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = state.prefs.offlineOnly,
                    onCheckedChange = { vm.updatePrefs(state.prefs.copy(offlineOnly = it)) },
                )
            }

            HorizontalDivider()

            Text("Weather Location (Open-Meteo · No API Key)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityQuery,
                    onValueChange = { cityQuery = it },
                    label = { Text("City") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !state.prefs.offlineOnly,
                )
                Button(onClick = { vm.searchCities(cityQuery) }, enabled = !state.prefs.offlineOnly && !state.searchingCities) {
                    Text(if (state.searchingCities) "..." else "Search")
                }
            }
            for (c in state.citySearchResults.take(4)) {
                Text(
                    "${c.name}${if (c.admin.isNotEmpty()) ", ${c.admin}" else ""} (${c.country})",
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                cityQuery = c.name
                                vm.updatePrefs(state.prefs.copy(weatherCity = c.name, weatherLat = c.lat, weatherLon = c.lon))
                                vm.showMessage("Weather set to ${c.name}")
                            }
                            .padding(vertical = 6.dp),
                    fontSize = 13.sp,
                )
            }

            HorizontalDivider()

            Text("Optional Permissions (Earned on Demand)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Media & Notifications", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(if (VulcanNotificationListener.isConnected) "Connected" else "Off · enables album art & media controls", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(
                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } },
                ) { Text("Configure") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Calendar Events", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(if (hasCalendar) "Granted" else "Off · enables next-event formulas", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onRequestCalendarPerm, enabled = !hasCalendar) {
                    Text(if (hasCalendar) "Granted" else "Allow")
                }
            }
            val pm = ctx.getSystemService(PowerManager::class.java)
            val unrestricted = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
            HorizontalDivider()
            Text("Background Reliability (Zero Persistent Notification)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Battery Optimization", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(
                        if (unrestricted) "Unrestricted · clocks & weather stay fresh"
                        else "Optimized · set Unrestricted if OEM kills updates",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
                ) { Text(if (unrestricted) "OK" else "Settings") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
