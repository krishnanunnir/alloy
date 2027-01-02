package dev.vulcanlauncher.alloy.ui

import android.Manifest.permission
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.vulcanlauncher.alloy.formula.withPreviewSamples
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.ui.theme.*
import kotlinx.coroutines.delay

private data class Access(val permission: String, val title: String, val detail: String)

@Composable
internal fun WelcomeScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val options = remember(context) {
        buildList {
            add(Access(permission.READ_CALENDAR, "Calendar", "Show your next event."))
            if (Build.VERSION.SDK_INT >= 29) {
                add(Access(permission.ACTIVITY_RECOGNITION, "Physical activity", "Track your daily steps."))
            }
            if (Build.VERSION.SDK_INT >= 31) {
                add(Access(permission.BLUETOOTH_CONNECT, "Nearby devices", "Show Bluetooth accessory battery levels."))
            }
        }.filter { context.checkSelfPermission(it.permission) != PackageManager.PERMISSION_GRANTED }
    }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onDone()
    }
    var setup by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = setup) { setup = false }
    val vm: AlloyViewModel = viewModel()
    val tvm: ThemeViewModel = viewModel()
    val state by vm.state.collectAsState()
    val look = state.looks.firstOrNull()?.second
    val f = remember(look) { fieldOf(look?.palette ?: "Candy Shop") }
    StatusBarIcons(true)
    Crossfade(setup, Modifier.fillMaxSize().background(Ground), label = "Welcome step") { choosing ->
      ProvideField(if (choosing) Ground else Color(f.field), if (choosing) Ink else Color(f.ink), instant = true) {
        Column(
            Modifier.fillMaxSize().background(LocalField.current.field).safeDrawingPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                if (choosing) {
                    IconButton(
                        onClick = { setup = false },
                        modifier = Modifier.padding(24.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Soft, contentColor = Ink),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                } else {
                    // Full height before the look is loaded, so the text under it never jumps.
                    Box(Modifier.fillMaxWidth().padding(top = 28.dp).height(phoneWidth(232.dp, 440.dp) * (780f / 360f)), contentAlignment = Alignment.Center) {
                        if (look != null) WelcomePhone(look, state, vm, tvm)
                    }
                }
                Column(Modifier.padding(horizontal = 26.dp, vertical = 20.dp)) {
                    Text(if (choosing) "Make it personal" else "Welcome to Alloy",
                        style = if (choosing) AlloyType.TitleSmall else AlloyType.Title)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (choosing) "Choose what your widgets can show. Every permission is optional."
                        else "Choose a wallpaper, widgets and icons in any order, or start with a preset.",
                        style = AlloyType.Sub, color = quiet(),
                    )
                    if (choosing) {
                        Spacer(Modifier.height(14.dp))
                        options.forEach { option ->
                            AccessRow(option, option.permission in selected) {
                                selected = if (it) selected + option.permission else selected - option.permission
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text("You can change access later in Settings.", style = AlloyType.RowSmall, color = Muted)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val next = !choosing && options.isNotEmpty()
                PrimaryButton(
                    when {
                        next -> "Get started"
                        selected.isEmpty() -> "Build my screen"
                        else -> "Continue to permissions"
                    },
                    {
                        when {
                            next -> setup = true
                            selected.isEmpty() -> onDone()
                            else -> request.launch(selected.toTypedArray())
                        }
                    },
                    Modifier.fillMaxWidth(),
                )
                if (options.isNotEmpty()) {
                    Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(2) { index ->
                            val active = choosing == (index == 1)
                            Spacer(Modifier.size(if (active) 22.dp else 7.dp, 7.dp)
                                .background(LocalContentColor.current.copy(alpha = if (active) 1f else 0.25f), RoundedCornerShape(50)))
                        }
                    }
                }
            }
        }
      }
    }
}

@Composable
private fun AccessRow(option: Access, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val icon = when (option.permission) {
            permission.READ_CALENDAR -> Icons.Rounded.CalendarToday
            permission.ACTIVITY_RECOGNITION -> Icons.AutoMirrored.Rounded.DirectionsWalk
            else -> Icons.Rounded.Bluetooth
        }
        Icon(icon, null, tint = Ink)
        Column(Modifier.weight(1f)) {
            Text(option.title, style = AlloyType.Button, color = Ink)
            Text(option.detail, style = AlloyType.RowSmall, color = Muted)
        }
        Checkbox(checked, onCheckedChange = null)
    }
    HorizontalDivider(color = Line)
}

/** The first look, landing piece by piece: wallpaper, widgets, icons. The same thing Set up does. */
@Composable
private fun WelcomePhone(look: AlloyLook, state: AlloyUiState, vm: AlloyViewModel, tvm: ThemeViewModel) {
    val full = remember(look) { lookSpec(look, vm.resolve(look)) }
    var landed by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(look) {
        while (landed < full.widgets.size + 2) {
            delay(450)
            landed++
        }
    }
    fun piece(at: Int) = PhonePiece(landed > at, "", null)
    val spec = full.copy(
        wallPiece = piece(0),
        widgets = full.widgets.mapIndexed { i, w -> PhoneWidget(w.doc, piece(i + 1)) },
        iconsPiece = full.iconsPiece?.let { piece(full.widgets.size + 1) },
    )
    val ctx = remember(state.telemetry) { state.telemetry.withPreviewSamples() }
    Phone(spec, phoneWidth(232.dp, 440.dp), ctx, vm, tvm, description = "The ${look.name} look on a phone")
}
