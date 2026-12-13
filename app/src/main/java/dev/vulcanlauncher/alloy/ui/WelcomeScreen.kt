package dev.vulcanlauncher.alloy.ui

import android.Manifest.permission
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.alloy.ui.theme.*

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
    Crossfade(setup, Modifier.fillMaxSize().background(AlloyStageMid), label = "Welcome step") { choosing ->
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                if (choosing) {
                    IconButton(
                        onClick = { setup = false },
                        modifier = Modifier.padding(24.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = AlloySurfaceTint, contentColor = AlloyInk),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                } else {
                    Sunrise()
                }
                Column(Modifier.padding(horizontal = 26.dp, vertical = 20.dp)) {
                    Text(if (choosing) "Make it personal" else "Welcome to Alloy",
                        style = AlloyType.PageTitle.copy(fontSize = 35.sp))
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (choosing) "Choose what your widgets can show. Every permission is optional."
                        else "Find a widget you love, make it your own, and add it to your home screen.",
                        style = AlloyType.Body.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    )
                    if (choosing) {
                        Spacer(Modifier.height(14.dp))
                        options.forEach { option ->
                            AccessRow(option, option.permission in selected) {
                                selected = if (it) selected + option.permission else selected - option.permission
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text("You can change access later in Settings.", style = AlloyType.Meta)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val next = !choosing && options.isNotEmpty()
                Button(
                    onClick = {
                        when {
                            next -> setup = true
                            selected.isEmpty() -> onDone()
                            else -> request.launch(selected.toTypedArray())
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(when {
                            next -> "Get started"
                            selected.isEmpty() -> "Explore the gallery"
                            else -> "Continue to permissions"
                        }, Modifier.padding(horizontal = 24.dp), style = AlloyType.Button)
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.align(Alignment.CenterEnd))
                    }
                }
                if (options.isNotEmpty()) {
                    Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(2) { index ->
                            val active = choosing == (index == 1)
                            Spacer(Modifier.size(if (active) 22.dp else 7.dp, 7.dp)
                                .background(if (active) AlloyCopper else AlloyOutline, RoundedCornerShape(50)))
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
            permission.ACTIVITY_RECOGNITION -> Icons.Rounded.DirectionsWalk
            else -> Icons.Rounded.Bluetooth
        }
        Icon(icon, null, tint = AlloyCopper)
        Column(Modifier.weight(1f)) {
            Text(option.title, style = AlloyType.Button, color = AlloyInk)
            Text(option.detail, style = AlloyType.Meta)
        }
        Checkbox(checked, onCheckedChange = null)
    }
    HorizontalDivider(color = AlloyOutlineSoft)
}

// The ridges and dial share a 380 × 376 viewport. Only the sun moves.
@Composable
private fun Sunrise() {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(1600)) }
    val ridges = remember {
        fun ridge(color: Color, contour: String) =
            color to PathParser().parsePathString("${contour}V378H0Z").toPath()
        listOf(
            ridge(Color(0xFFE6A363), "M0 218L47 235 78 233 163 273 234 251 279 230 323 226 380 202"),
            ridge(Color(0xFFCC7036), "M0 242Q58 237 122 267T256 290L380 226"),
            ridge(Color(0xFF994123), "M0 258Q100 311 180 301T380 252"),
            ridge(Color(0xFF582E23), "M0 277Q65 281 160 313T380 302"),
            ridge(AlloyStageMid, "M0 351Q115 357 210 324T380 287"),
        )
    }
    val clock = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF402819.toInt()
            typeface = Typeface.SERIF
            textAlign = Paint.Align.CENTER
            textSize = 77f
            letterSpacing = -0.06f
        }
    }
    val date = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF76503A.toInt()
            textAlign = Paint.Align.CENTER
            textSize = 13f
            letterSpacing = 0.16f
        }
    }
    Canvas(Modifier.fillMaxWidth().aspectRatio(380f / 376)) {
        drawRect(Brush.verticalGradient(listOf(AlloyStageMid, Color(0xFFFFD099)), endY = size.height * .79f))
        scale(size.width / 380f, pivot = Offset.Zero) {
            val center = Offset(190f, 232f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1BA), Color(0x00FFE6B0)), center, 200f), 200f, center)
            for (mark in -18..18) {
                rotate(mark * 5f, Offset(190f, 221f)) {
                    val major = mark % 3 == 0
                    drawLine(Color(0xFF976542), Offset(190f, 42f), Offset(190f, if (major) 55f else 48f),
                        strokeWidth = 1f, alpha = if (major) .85f else .44f)
                }
            }
            drawContext.canvas.nativeCanvas.apply {
                drawText("SUN · 13 DEC", 190f, 108f, date)
                drawText("06:42", 190f, 183f, clock)
            }
            val y = 355f - 74f * rise.value
            drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFAC32), Color(0xFFED5317)), y - 76f, y + 76f),
                76f, Offset(190f, y))
            ridges.forEach { (color, path) -> drawPath(path, color) }
        }
    }
}
