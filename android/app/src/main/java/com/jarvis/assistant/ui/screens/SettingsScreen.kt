package com.jarvis.assistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.BuildConfig
import com.jarvis.assistant.ui.JarvisViewModel
import com.jarvis.assistant.ui.Screen
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: JarvisViewModel) {
    var draft by remember { mutableStateOf(vm.settings) }
    var showToken by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Settings", onBack = { vm.screen = Screen.MAIN })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Backend connection")
            Text(
                "JARVIS talks to your own backend over HTTPS. The AI API key lives only on that server, never in this app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = draft.backendUrl,
                onValueChange = { draft = draft.copy(backendUrl = it.trim()) },
                label = { Text("Backend URL") },
                placeholder = { Text("https://jarvis-backend.onrender.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = draft.accessToken,
                onValueChange = { draft = draft.copy(accessToken = it.trim()) },
                label = { Text("Access token (APP_ACCESS_TOKEN)") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (showToken) "Hide token" else "Show token")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { vm.testConnection(draft) }) { Text("Test connection") }

            HorizontalDivider()
            Section("Voice")
            LabeledSlider("Speaking speed", draft.speechRate, 0.5f..2.0f) { draft = draft.copy(speechRate = it) }
            LabeledSlider("Voice pitch", draft.pitch, 0.5f..2.0f) { draft = draft.copy(pitch = it) }
            OutlinedTextField(
                value = draft.languageTag,
                onValueChange = { draft = draft.copy(languageTag = it.trim()) },
                label = { Text("Language (blank = phone default)") },
                placeholder = { Text("e.g. en-GB, en-US, sw-KE") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = draft.wakePhrase,
                onValueChange = { draft = draft.copy(wakePhrase = it) },
                label = { Text("Wake word") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchRow("Read typed replies aloud", draft.autoSpeakTyped) { draft = draft.copy(autoSpeakTyped = it) }
            SwitchRow("Keep screen on during hands-free and wake word", draft.keepScreenOn) { draft = draft.copy(keepScreenOn = it) }
            Text(
                "Privacy: the microphone is only used after you tap the mic, or while Hands-free or Wake word is on. " +
                    "A notification is always shown while those modes are on. Speech recognition is done by your phone's speech service.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(onClick = { vm.saveSettings(draft) }, modifier = Modifier.fillMaxWidth()) { Text("Save settings") }
            Text(
                "JARVIS v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 32.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text("$label: ${(value * 100).roundToInt()}%")
        Slider(value = value, onValueChange = { onChange((it * 20).roundToInt() / 20f) }, valueRange = range)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
