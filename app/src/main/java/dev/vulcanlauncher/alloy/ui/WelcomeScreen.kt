package dev.vulcanlauncher.alloy.ui

import android.Manifest.permission
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
    Column(
        Modifier.fillMaxSize().background(AlloyCanvas).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            WidgetLandscape()
            Spacer(Modifier.height(24.dp))
            Text("Welcome to Alloy", style = AlloyType.PageTitle.copy(fontSize = 34.sp))
            Spacer(Modifier.height(10.dp))
            Text(
                if (options.isEmpty()) "Explore widgets for your home screen."
                else "Choose what your home screen widgets can show. You can start without any permissions.",
                style = AlloyType.Body,
            )
            Spacer(Modifier.height(16.dp))
            options.forEach { option ->
                val checked = option.permission in selected
                Row(
                    Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) {
                        selected = if (it) selected + option.permission else selected - option.permission
                    }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(option.title, style = AlloyType.Button, color = AlloyInk)
                        Text(option.detail, style = AlloyType.Meta)
                    }
                    Switch(checked, onCheckedChange = null)
                }
                HorizontalDivider(color = AlloyOutline)
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (selected.isEmpty()) onDone() else request.launch(selected.toTypedArray())
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            ) {
                Text(if (selected.isEmpty()) "Explore the gallery →" else "Continue to permissions →",
                    style = AlloyType.Button)
            }
            Spacer(Modifier.height(14.dp))
            Text("You can change access later in Settings.", Modifier.align(Alignment.CenterHorizontally),
                style = AlloyType.Small)
        }
    }
}

// Decorative sample widgets in the illustration's 340 × 188 coordinate space.
@Composable
private fun WidgetLandscape() {
    Canvas(Modifier.fillMaxWidth().aspectRatio(340f / 188).clip(RoundedCornerShape(28.dp))) {
        scale(size.width / 340f, pivot = Offset.Zero) {
            drawRect(Color(0xFFEDDFC8), size = androidx.compose.ui.geometry.Size(340f, 188f))
            drawCircle(Color(0xFFF5A331), 43f, Offset(257f, 66f))
            fun hill(color: Color, start: Float, x: Float, y: Float, middle: Float, height: Float, end: Float) {
                drawPath(Path().apply {
                    moveTo(0f, start)
                    quadraticTo(x, y, middle, height)
                    quadraticTo(2 * middle - x, 2 * height - y, 340f, end)
                    lineTo(340f, 188f)
                    lineTo(0f, 188f)
                    close()
                }, color)
            }
            hill(Color(0xFFD99458), 140f, 90f, 43f, 187f, 98f, 72f)
            hill(Color(0xFFA94924), 110f, 80f, 174f, 203f, 119f, 122f)
            hill(Color(0xFF623927), 173f, 80f, 115f, 211f, 157f, 124f)
            with(drawContext.canvas.nativeCanvas) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = 0xFFFFFAF1.toInt()
                drawRoundRect(19f, 20f, 191f, 128f, 21f, 21f, paint)
                drawRoundRect(210f, 97f, 321f, 169f, 20f, 20f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 6f
                paint.color = 0xFFEADFCF.toInt()
                drawCircle(237f, 133f, 16f, paint)
                paint.color = 0xFFB8501A.toInt()
                drawArc(221f, 117f, 253f, 149f, -90f, 260f, false, paint)
                paint.style = Paint.Style.FILL
                paint.color = 0xFF291D15.toInt()
                paint.typeface = Typeface.SERIF
                paint.textSize = 49f
                drawText("09:41", 35f, 80f, paint)
                paint.typeface = Typeface.DEFAULT
                paint.textSize = 14f
                drawText("Sunday, 13 Dec", 38f, 105f, paint)
                paint.textSize = 12f
                drawText("steps", 262f, 147f, paint)
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textSize = 16f
                drawText("7,214", 262f, 132f, paint)
            }
        }
    }
}
