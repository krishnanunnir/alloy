package dev.vulcanlauncher.alloy.ui

import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.ProvideField
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.width

// The scanner's own field, behind the camera and when it is off.
private val Slag = Color(0xFF4B4250)
private val Glass = Color.White.copy(alpha = 0.16f)

/** Full-screen QR scanner: one of the two ways a widget gets into the app. */
@Composable
fun ScannerScreen(
    onResult: (String) -> Unit,
    onPasteInstead: () -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val activity = LocalActivity.current
    var granted by remember { mutableStateOf(ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { if (!granted) { asked = true; askCamera.launch(Manifest.permission.CAMERA) } }
    // After a request attempt, a denial with no rationale means "don't ask again": offer app settings instead.
    val permanentlyDenied = asked && !granted && activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false
    var torch by remember { mutableStateOf(false) }
    StatusBarIcons(false)
    ProvideField(Slag, Color.White, instant = true) {
    FullScreen(onClose, Slag) {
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

            // Everything but the frame is dimmed, so the white controls read over any camera picture.
            Canvas(Modifier.fillMaxSize()) {
                val hole = Path().apply { addRoundRect(RoundRect(Rect(center, 128.dp.toPx()), CornerRadius(26.dp.toPx()))) }
                clipPath(hole, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.62f)) }
            }

            // Thick white corner brackets around where the decoder looks (the mock's 296-unit frame, stroke 7).
            Canvas(Modifier.align(Alignment.Center).size(260.dp).semantics { contentDescription = "Scan frame" }) {
                val u = size.width / 296f
                val p = Path().apply {
                    moveTo(4 * u, 62 * u); lineTo(4 * u, 32 * u); quadraticTo(4 * u, 4 * u, 32 * u, 4 * u); lineTo(62 * u, 4 * u)
                    moveTo(234 * u, 4 * u); lineTo(264 * u, 4 * u); quadraticTo(292 * u, 4 * u, 292 * u, 32 * u); lineTo(292 * u, 62 * u)
                    moveTo(292 * u, 234 * u); lineTo(292 * u, 264 * u); quadraticTo(292 * u, 292 * u, 264 * u, 292 * u); lineTo(234 * u, 292 * u)
                    moveTo(62 * u, 292 * u); lineTo(32 * u, 292 * u); quadraticTo(4 * u, 292 * u, 4 * u, 264 * u); lineTo(4 * u, 234 * u)
                }
                drawPath(p, Color.White, style = Stroke(7 * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            Text(
                "Point at an Alloy code",
                style = AlloyType.State,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 132.dp, start = 40.dp, end = 40.dp),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    if (permanentlyDenied) "Camera access is off. Alloy needs it to scan a QR code."
                    else "Alloy needs the camera to scan a QR code.",
                    style = AlloyType.Body, color = Color.White, textAlign = TextAlign.Center,
                )
                if (permanentlyDenied) {
                    PrimaryButton("Open app settings", {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.parse("package:${ctx.packageName}"))
                            )
                        }
                    }, Modifier.width(220.dp))
                } else {
                    PrimaryButton("Allow camera", { asked = true; askCamera.launch(Manifest.permission.CAMERA) }, Modifier.width(220.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassButton(Icons.Outlined.Close, "Close scanner", onClose)
            Text("Scan", style = AlloyType.Heading2, color = Color.White)
            Box(Modifier.size(48.dp))
        }

        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecondaryButton("Paste a link instead", onPasteInstead, Modifier.weight(1f))
            if (granted) {
                Surface(onClick = { torch = !torch }, shape = CircleShape, color = if (torch) Color.White else Glass, modifier = Modifier.size(60.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (torch) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                            contentDescription = if (torch) "Turn torch off" else "Turn torch on",
                            tint = if (torch) Slag else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun GlassButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Glass, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp)) }
    }
}
