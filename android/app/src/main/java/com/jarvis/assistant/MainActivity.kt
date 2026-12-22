package com.jarvis.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ui.JarvisViewModel
import com.jarvis.assistant.ui.Screen
import com.jarvis.assistant.ui.screens.HistoryScreen
import com.jarvis.assistant.ui.screens.MainScreen
import com.jarvis.assistant.ui.screens.MemoryScreen
import com.jarvis.assistant.ui.screens.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {

    private val vm: JarvisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                JarvisRoot(vm, onKeepScreenOn = ::setKeepScreenOn)
            }
        }
    }

    private fun setKeepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun JarvisRoot(vm: JarvisViewModel, onKeepScreenOn: (Boolean) -> Unit) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPermissionHelp by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) action?.invoke() else showPermissionHelp = true
    }

    // Every microphone feature goes through here: the system permission prompt appears the first time.
    val withMicPermission: (() -> Unit) -> Unit = { action ->
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !vm.voiceMode && !vm.wakeMode
            ) {
                // Optional: lets Android show the "JARVIS is listening" notification.
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            action()
        } else {
            pendingMicAction = action
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(vm.notice) {
        val message = vm.notice ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        if (vm.notice == message) vm.notice = null
    }

    val keepOn = vm.settings.keepScreenOn && (vm.voiceMode || vm.wakeMode)
    LaunchedEffect(keepOn) { onKeepScreenOn(keepOn) }

    BackHandler(enabled = vm.screen != Screen.MAIN) { vm.screen = Screen.MAIN }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when (vm.screen) {
                Screen.MAIN -> MainScreen(vm, withMicPermission)
                Screen.HISTORY -> HistoryScreen(vm)
                Screen.MEMORY -> MemoryScreen(vm)
                Screen.SETTINGS -> SettingsScreen(vm)
            }
        }
    }

    if (showPermissionHelp) {
        AlertDialog(
            onDismissRequest = { showPermissionHelp = false },
            title = { Text("Microphone access needed") },
            text = {
                Text(
                    "JARVIS needs the microphone to hear you. It only listens after you tap the mic or turn on Hands-free / Wake word. " +
                        "You can still type messages without it."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionHelp = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text("Open app settings") }
            },
            dismissButton = { TextButton(onClick = { showPermissionHelp = false }) { Text("Not now") } },
        )
    }
}
