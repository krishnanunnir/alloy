package dev.vulcanlauncher.vidgets.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsTheme

class MainActivity : ComponentActivity() {
    private val vm: VidgetsViewModel by viewModels()
    private var pendingExportDoc: WidgetDocument? = null

    private val importFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importFromUri(uri)
        }

    private val exportVwgtLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            val doc = pendingExportDoc
            pendingExportDoc = null
            if (uri != null && doc != null) {
                val bytes = vm.exportVwgtBytes(doc)
                runCatching { contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
                    .onSuccess { vm.showMessage("Exported ${doc.name}.vwgt") }
                    .onFailure { vm.showMessage("Export failed") }
            }
        }

    private val calendarPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.reloadAll()
            vm.showMessage(if (granted) "Calendar access enabled" else "Calendar permission declined")
        }

    private val bluetoothPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.reloadAll()
            vm.showMessage(if (granted) "Bluetooth accessory telemetry enabled" else "Bluetooth permission declined")
        }

    private val activityPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.reloadAll()
            vm.showMessage(if (granted) "Offline step counter enabled" else "Activity permission declined")
        }

    private val pickBackdropLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) vm.saveWallpaperBackdropFromUri(uri)
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                val bytes = vm.exportBackupPackBytes()
                runCatching { contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
                    .onSuccess { vm.showMessage("Exported full library backup (.vwgtpack)") }
                    .onFailure { vm.showMessage("Backup export failed") }
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importBackupPackFromUri(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            VidgetsTheme {
                val state by vm.state.collectAsState()
                val snackbar = remember { SnackbarHostState() }

                LaunchedEffect(state.statusMessage) {
                    val msg = state.statusMessage
                    if (!msg.isNullOrEmpty()) {
                        snackbar.showSnackbar(msg)
                        vm.showMessage(null)
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbar) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPad ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPad)) {
                        LibraryScreen(
                            state = state,
                            vm = vm,
                            onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
                            onExportVwgt = { doc ->
                                pendingExportDoc = doc
                                exportVwgtLauncher.launch("${doc.id}.vwgt")
                            },
                            onOpenWebStudio = { url -> openExternalUrl(url) },
                            onRequestCalendarPerm = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) },
                            onRequestBluetoothPerm = {
                                if (android.os.Build.VERSION.SDK_INT >= 31) {
                                    bluetoothPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                }
                            },
                            onRequestActivityPerm = {
                                if (android.os.Build.VERSION.SDK_INT >= 29) {
                                    activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                }
                            },
                            onPickWallpaperBackdrop = { pickBackdropLauncher.launch("image/*") },
                            onExportBackupPack = { exportBackupLauncher.launch("vidgets-backup.vwgtpack") },
                            onImportBackupPack = { importBackupLauncher.launch(arrayOf("*/*")) },
                            onConfiguredWidget = { wid ->
                                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
                                finish()
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.reloadAll()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val wid = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
        }
        vm.handleIncomingIntent(intent)
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            vm.showMessage("Could not open browser for Web Studio")
        }
    }
}
