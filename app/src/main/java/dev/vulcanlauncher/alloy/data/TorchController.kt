package dev.vulcanlauncher.alloy.data

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.vulcanlauncher.alloy.host.VulcanWallpaperService
import dev.vulcanlauncher.alloy.host.WidgetUpdateCoordinator

/**
 * Permission-free flashlight controller backed by [CameraManager.setTorchMode] and
 * [CameraManager.TorchCallback] so widgets and wallpapers always reflect live torch state
 * (including toggles made from system Quick Settings).
 */
object TorchController {
    @Volatile private var registered = false
    @Volatile private var torchCameraId: String? = null
    @Volatile private var torchOn = false
    @Volatile private var callbackSeen = false
    @Volatile private var lastSelfToggleMs = 0L

    fun ensureRegistered(context: Context) {
        if (registered) return
        synchronized(this) {
            if (registered) return
            val appCtx = context.applicationContext
            val cm = appCtx.getSystemService(CameraManager::class.java) ?: return
            torchCameraId = findTorchCameraId(cm)
            val callback =
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                        if (torchCameraId == null) torchCameraId = cameraId
                        if (cameraId != torchCameraId) return
                        val prev = torchOn
                        val first = !callbackSeen
                        callbackSeen = true
                        torchOn = enabled
                        if (!first && prev != enabled) {
                            VulcanWallpaperService.notifyTorchChanged(appCtx)
                            if (SystemClock.uptimeMillis() - lastSelfToggleMs > 500L) {
                                WidgetUpdateCoordinator.refreshAllWidgets(appCtx)
                            }
                        }
                    }

                    override fun onTorchModeUnavailable(cameraId: String) {
                        if (cameraId == torchCameraId && torchOn) {
                            torchOn = false
                            VulcanWallpaperService.notifyTorchChanged(appCtx)
                            WidgetUpdateCoordinator.refreshAllWidgets(appCtx)
                        }
                    }
                }
            registered = runCatching { cm.registerTorchCallback(callback, Handler(Looper.getMainLooper())) }.isSuccess
        }
    }

    fun isOn(context: Context): Boolean {
        ensureRegistered(context)
        return torchOn
    }

    /** Toggles or explicitly sets ("on" / "off") the device flashlight. Returns true if state changed. */
    fun toggle(context: Context, mode: String = "toggle"): Boolean {
        val appCtx = context.applicationContext
        ensureRegistered(appCtx)
        val cm = appCtx.getSystemService(CameraManager::class.java) ?: return false
        val camId = torchCameraId ?: findTorchCameraId(cm)?.also { torchCameraId = it } ?: return false
        val desired =
            when (mode.trim().lowercase()) {
                "on", "1", "true" -> true
                "off", "0", "false" -> false
                else -> !torchOn
            }
        return runCatching {
            lastSelfToggleMs = SystemClock.uptimeMillis()
            cm.setTorchMode(camId, desired)
            torchOn = desired
            VulcanWallpaperService.notifyTorchChanged(appCtx)
            true
        }.getOrDefault(false)
    }

    private fun findTorchCameraId(cm: CameraManager): String? =
        runCatching {
            val ids = cm.cameraIdList
            ids.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
}
