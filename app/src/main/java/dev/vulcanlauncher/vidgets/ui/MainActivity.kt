package dev.vulcanlauncher.vidgets.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsTheme

class MainActivity : ComponentActivity() {
    private val vm: EditorViewModel by viewModels()

    private val importFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importFromUri(uri)
        }

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importLocalImageForSelected(uri)
        }

    private val pickFontLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.importCustomFontForSelected(uri)
        }

    private val exportVwgtLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                val bytes = vm.exportVwgtBytes() ?: return@registerForActivityResult
                runCatching { contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
                    .onSuccess { vm.showMessage("Exported .vwgt archive") }
                    .onFailure { vm.showMessage("Export failed") }
            }
        }

    private val calendarPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.reloadAll()
            vm.showMessage(if (granted) "Calendar access enabled" else "Calendar permission declined")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidgetConfigureIntent(intent)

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
                        BackHandler(enabled = state.activeScreen == EditorUiState.Screen.EDITOR) {
                            vm.closeEditor()
                        }
                        when (state.activeScreen) {
                            EditorUiState.Screen.LIBRARY ->
                                LibraryScreen(
                                    state = state,
                                    vm = vm,
                                    onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
                                    onRequestCalendarPerm = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) },
                                    onConfiguredWidget = { wid ->
                                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
                                        finish()
                                    },
                                )
                            EditorUiState.Screen.EDITOR ->
                                EditorScreen(
                                    state = state,
                                    vm = vm,
                                    onPickImage = { pickImageLauncher.launch(arrayOf("image/*")) },
                                    onPickFont = { pickFontLauncher.launch(arrayOf("*/*")) },
                                    onExportVwgt = {
                                        val name = (state.editingDoc?.id ?: "widget") + ".vwgt"
                                        exportVwgtLauncher.launch(name)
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetConfigureIntent(intent)
    }

    private fun handleWidgetConfigureIntent(intent: Intent?) {
        val wid = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (wid != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
            vm.setConfigureWidgetId(wid)
        }
    }
}
