package dev.vulcanlauncher.alloy.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import dev.vulcanlauncher.alloy.ui.theme.AlloyCopper

private val Slag = Color(0xFF15100C)
private val Amber = Color(0xFFF0A030)
private val Glass = Color.White.copy(alpha = 0.16f)

/** Full-screen QR scanner: one of the two ways a widget gets into the app. */
@Composable
fun ScannerScreen(
    onResult: (String) -> Unit,
    onPasteInstead: () -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) askCamera.launch(Manifest.permission.CAMERA) }
    var torch by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)

    Box(modifier = Modifier.fillMaxSize().background(Slag)) {
        if (granted) {
            val view = remember { BarcodeView(ctx).apply { decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE)) } }
            val deliver by rememberUpdatedState(onResult)
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            DisposableEffect(view, lifecycle) {
                var last = ""
                // The same code stays in frame for many frames: report each distinct one once.
                view.decodeContinuous(
                    BarcodeCallback { r ->
                        val text = r.text.orEmpty()
                        if (text.isNotEmpty() && text != last) {
                            last = text
                            deliver(text)
                        }
                    },
                )
                // Hold the camera only while the app is in front.
                val observer =
                    LifecycleEventObserver { _, e ->
                        if (e == Lifecycle.Event.ON_RESUME) view.resume() else if (e == Lifecycle.Event.ON_PAUSE) view.pause()
                    }
                lifecycle.addObserver(observer)
                onDispose {
                    lifecycle.removeObserver(observer)
                    view.pause()
                }
            }
            LaunchedEffect(torch) { runCatching { view.setTorch(torch) } }
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())

            // Scrim with a clear, amber-rimmed window where the decoder looks (centre square).
            Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                val side = size.width * 0.72f
                val topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f)
                val radius = CornerRadius(28.dp.toPx())
                drawRect(Color.Black.copy(alpha = 0.55f))
                drawRoundRect(Color.Black, topLeft, Size(side, side), radius, blendMode = BlendMode.Clear)
                drawRoundRect(Amber, topLeft, Size(side, side), radius, style = Stroke(3.dp.toPx()))
            }
            Text(
                "Point at the QR code on the widget's page",
                color = Color.White,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 124.dp, start = 32.dp, end = 32.dp),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Alloy needs the camera to scan a QR code.", color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
                Button(
                    onClick = { askCamera.launch(Manifest.permission.CAMERA) },
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlloyCopper),
                ) { Text("Allow camera", fontWeight = FontWeight.SemiBold) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassButton(Icons.Default.Close, "Close scanner", onClose)
            Text("Scan a widget", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (granted) {
                GlassButton(if (torch) Icons.Default.FlashOn else Icons.Default.FlashOff, if (torch) "Turn torch off" else "Turn torch on") { torch = !torch }
            } else {
                Box(Modifier.size(48.dp))
            }
        }

        Surface(
            onClick = onPasteInstead,
            shape = RoundedCornerShape(99.dp),
            color = Glass,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 36.dp),
        ) {
            Text("Paste a link instead", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 15.dp))
        }
    }
}

@Composable
private fun GlassButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Glass, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp)) }
    }
}
