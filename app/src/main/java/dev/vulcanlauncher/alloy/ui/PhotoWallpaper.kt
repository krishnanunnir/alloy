package dev.vulcanlauncher.alloy.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.Ink
import dev.vulcanlauncher.alloy.ui.theme.Muted
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val LOCAL_PHOTO_NAME = "Your photo"

private const val MAX_PHOTO_BYTES = 32 * 1024 * 1024
private const val MAX_PREVIEW_SIDE = 1024
private const val MAX_WALLPAPER_SIDE = 4096
private const val MAX_THUMB_SIDE = 320
private const val PHOTO_THUMB_PREFIX = "photo_wall_"

private data class PreparedPhoto(val bitmap: Bitmap, val bytes: ByteArray)

/**
 * Lets the person pick one local photo with Android's system photo picker (no broad storage permission), previews it,
 * and sets it as the Home screen wallpaper only after an explicit confirmation.
 */
@Composable
internal fun rememberPhotoPicker(vm: AlloyViewModel, onApplied: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnApplied by rememberUpdatedState(onApplied)
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult // Cancelled.
        selectedUri = uri
        preview = null
        busy = true
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching { decodePhoto(context, uri, MAX_PREVIEW_SIDE) }.getOrNull()
            }
            busy = false
            if (decoded == null) {
                selectedUri = null
                vm.showMessage("Couldn't open that photo")
            } else {
                preview = decoded
            }
        }
    }

    val selected = preview
    if (selected != null) {
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    preview = null
                    selectedUri = null
                }
            },
            containerColor = Ground,
            title = { Text("Set this as your wallpaper?", style = AlloyType.State, color = Ink) },
            text = {
                Column {
                    Image(
                        bitmap = selected.asImageBitmap(),
                        contentDescription = "Selected photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(20.dp)),
                    )
                    Text(
                        "Alloy sets this photo as your Home screen wallpaper. Your lock screen stays as it is.",
                        style = AlloyType.Body,
                        color = Ink,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = confirm@{
                        val uri = selectedUri ?: return@confirm
                        if (busy) return@confirm
                        busy = true
                        scope.launch {
                            val prepared = withContext(Dispatchers.IO) {
                                runCatching { preparePhotoForWallpaper(context, uri) }.getOrNull()
                            }
                            if (prepared == null) {
                                busy = false
                                vm.showMessage("Couldn't open that photo")
                                return@launch
                            }
                            vm.setLocalPhotoWallpaper(
                                bitmap = prepared.bitmap,
                                backdropBytes = prepared.bytes,
                                onSet = {
                                    prepared.bitmap.recycle()
                                    busy = false
                                    preview = null
                                    selectedUri = null
                                    currentOnApplied()
                                },
                                onFail = { message ->
                                    prepared.bitmap.recycle()
                                    busy = false
                                    vm.showMessage(message)
                                },
                            )
                        }
                    },
                ) { Text("Set wallpaper", style = AlloyType.Action, color = Ink) }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        preview = null
                        selectedUri = null
                    },
                ) { Text("Cancel", style = AlloyType.Action, color = Muted) }
            },
        )
    }

    return {
        if (!busy) {
            try {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                vm.showMessage("No photo picker app is available on this device")
            }
        }
    }
}

/**
 * The small private thumbnail of the local photo Alloy set, keyed by the system wallpaper id in [pictureRecord].
 * Returns null when the record is a downloaded look picture or its thumbnail is missing.
 */
@Composable
internal fun rememberPhotoPreview(pictureRecord: Pair<Int, String>?): Bitmap? {
    val context = LocalContext.current
    val wallpaperId = pictureRecord?.first
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = wallpaperId) {
        value = withContext(Dispatchers.IO) {
            if (wallpaperId == null) null else loadPhotoThumbnail(context, wallpaperId)
        }
    }
    return bitmap
}

/** Saves a small private thumbnail for [wallpaperId], removing any thumbnail for an older wallpaper. */
internal fun savePhotoThumbnail(context: Context, wallpaperId: Int, bitmap: Bitmap) {
    if (wallpaperId < 0) return
    runCatching {
        val dir = context.applicationContext.filesDir
        val file = File(dir, "$PHOTO_THUMB_PREFIX$wallpaperId.png")
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.startsWith(PHOTO_THUMB_PREFIX) && f.name != file.name) f.delete()
        }
        val longest = maxOf(bitmap.width, bitmap.height)
        val scale = if (longest > MAX_THUMB_SIDE) MAX_THUMB_SIDE.toFloat() / longest else 1f
        val thumb = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        val tmp = File(dir, "${file.name}.tmp")
        try {
            val ok = tmp.outputStream().use { out -> thumb.compress(Bitmap.CompressFormat.PNG, 100, out) }
            if (!ok || tmp.length() == 0L) {
                tmp.delete()
                return@runCatching
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } finally {
            if (thumb !== bitmap) thumb.recycle()
            if (tmp.exists()) tmp.delete()
        }
    }
}

private fun loadPhotoThumbnail(context: Context, wallpaperId: Int): Bitmap? {
    if (wallpaperId < 0) return null
    val dir = context.applicationContext.filesDir
    val file = File(dir, "$PHOTO_THUMB_PREFIX$wallpaperId.png")
    dir.listFiles()?.forEach { f ->
        if (f.isFile && f.name.startsWith(PHOTO_THUMB_PREFIX) && f.name != file.name) f.delete()
    }
    if (!file.isFile || file.length() == 0L) return null
    return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
}

private fun preparePhotoForWallpaper(context: Context, uri: Uri): PreparedPhoto? {
    val bytes = readPhotoBytes(context, uri) ?: return null
    val bitmap = decodeOriented(bytes, MAX_WALLPAPER_SIDE) ?: return null
    val orientedBytes = runCatching {
        ByteArrayOutputStream().use { out ->
            if (bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) out.toByteArray() else null
        }
    }.getOrNull() ?: bytes
    return PreparedPhoto(bitmap, orientedBytes)
}

private fun decodePhoto(context: Context, uri: Uri, maxSide: Int): Bitmap? {
    val bytes = readPhotoBytes(context, uri) ?: return null
    return decodeOriented(bytes, maxSide)
}

private fun readPhotoBytes(context: Context, uri: Uri): ByteArray? =
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > MAX_PHOTO_BYTES) return@use null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }.getOrNull()

private fun decodeOriented(bytes: ByteArray, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
    val bitmap = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: return null
    val orientation = runCatching {
        ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    return applyExifOrientation(bitmap, orientation)
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        else -> return bitmap
    }
    val transformed = runCatching {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrNull() ?: return bitmap
    if (transformed !== bitmap) bitmap.recycle()
    return transformed
}
