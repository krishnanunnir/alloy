package dev.vulcanlauncher.alloy.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.vulcanlauncher.alloy.ui.theme.AlloyTheme
import dev.vulcanlauncher.alloy.ui.theme.AlloyType
import dev.vulcanlauncher.alloy.ui.theme.Dock

class MainActivity : ComponentActivity() {
    private val showWelcome = mutableStateOf(false)
    private var lastHandledIntentUri: String? = null
    private val welcomePrefs by lazy { getSharedPreferences("welcome", MODE_PRIVATE) }
    private val vm: AlloyViewModel by viewModels()
    private val tvm: ThemeViewModel by viewModels()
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

    private val audioPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) dev.vulcanlauncher.alloy.host.VulcanWallpaperService.notifyWallpaperUpdated(this)
            vm.reloadAll()
            vm.showMessage(if (granted) "Live audio visualizer enabled" else "Audio visualizer permission declined")
        }

    private val notifPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.reloadAll()
            vm.showMessage(if (granted) "Sync notifications enabled" else "Notification permission declined")
        }

    private val pickBackdropLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) vm.saveWallpaperBackdropFromUri(uri)
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                vm.exportBackupPackToUri(uri) { ok ->
                    vm.showMessage(if (ok) "Exported full library backup (.vwgtpack)" else "Backup export failed")
                }
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importBackupPackFromUri(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light content under transparent bars: the canvas runs edge to edge, the dock and sheets pad by the real insets.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        lastHandledIntentUri = savedInstanceState?.getString(KEY_HANDLED_INTENT_URI)
        val intentUri = intent?.data?.toString()
        val configureId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val isConfigure = intent?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE ||
            configureId != AppWidgetManager.INVALID_APPWIDGET_ID
        // Never replay APPWIDGET_CONFIGURE on rotation (it would close open sheets). Data links must
        // still be handled after process death, where savedInstanceState is restored but the ViewModel is fresh.
        val shouldHandle = when {
            savedInstanceState == null -> true
            isConfigure -> false
            intentUri != null && intentUri != lastHandledIntentUri -> true
            else -> false
        }
        if (shouldHandle) handleIncomingIntent(intent)

        showWelcome.value = intent.action == Intent.ACTION_MAIN && !welcomePrefs.getBoolean("sunriseCompleted", false)
        setContent {
            AlloyTheme {
                if (showWelcome.value) {
                    WelcomeScreen {
                        welcomePrefs.edit().putBoolean("sunriseCompleted", true).apply()
                        showWelcome.value = false
                        vm.reloadAll()
                    }
                    return@AlloyTheme
                }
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
                    snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding().padding(bottom = 96.dp)) {
                            Snackbar(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(26.dp), containerColor = Dock, contentColor = Color.White) { Text(it.visuals.message, style = AlloyType.Body) }
                        } },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPad ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPad)) {
                        AppShell(
                            state = state,
                            vm = vm,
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
                            onRequestAudioPerm = { audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onRequestNotifPerm = {
                                if (android.os.Build.VERSION.SDK_INT >= 33) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onPickWallpaperBackdrop = {
                                try {
                                    pickBackdropLauncher.launch("image/*")
                                } catch (_: ActivityNotFoundException) {
                                    vm.showMessage("No photo picker app is available on this device")
                                }
                            },
                            onExportBackupPack = {
                                try {
                                    exportBackupLauncher.launch("alloy-backup.vwgtpack")
                                } catch (_: ActivityNotFoundException) {
                                    vm.showMessage("No file picker app is available on this device")
                                }
                            },
                            onImportBackupPack = {
                                try {
                                    importBackupLauncher.launch(arrayOf("*/*"))
                                } catch (_: ActivityNotFoundException) {
                                    vm.showMessage("No file picker app is available on this device")
                                }
                            },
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
        tvm.refreshApps()
        tvm.refreshShortcutCount()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action != Intent.ACTION_MAIN) showWelcome.value = false
        handleIncomingIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        lastHandledIntentUri?.let { outState.putString(KEY_HANDLED_INTENT_URI, it) }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent?.data?.toString()?.let { lastHandledIntentUri = it }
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

    private companion object {
        const val KEY_HANDLED_INTENT_URI = "handled_intent_uri"
    }
}
