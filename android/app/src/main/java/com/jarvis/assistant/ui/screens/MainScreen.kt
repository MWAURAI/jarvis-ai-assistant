package com.jarvis.assistant.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.ChatMessage
import com.jarvis.assistant.data.Role
import com.jarvis.assistant.ui.JarvisViewModel
import com.jarvis.assistant.ui.Phase
import com.jarvis.assistant.ui.Screen
import com.jarvis.assistant.ui.components.JarvisOrb
import com.jarvis.assistant.ui.theme.JarvisColors

/**
 * Main screen. On phones: orb on top, conversation below, controls at the bottom.
 * On wide screens (tablets, foldables, landscape): orb on the left, conversation on the right.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    vm: JarvisViewModel,
    withMicPermission: (() -> Unit) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    "J.A.R.V.I.S.",
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                    color = JarvisColors.Cyan,
                )
            },
            actions = {
                IconButton(onClick = { vm.newConversation() }) { Icon(Icons.Filled.Add, "New conversation") }
                IconButton(onClick = { vm.screen = Screen.HISTORY }) { Icon(Icons.Filled.History, "Conversation history") }
                IconButton(onClick = { vm.screen = Screen.MEMORY }) { Icon(Icons.Filled.Psychology, "Memories") }
                IconButton(onClick = { vm.screen = Screen.SETTINGS }) { Icon(Icons.Filled.Settings, "Settings") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            windowInsets = WindowInsets(0, 0, 0, 0), // Scaffold already applies the system-bar padding
        )

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth > 600.dp && maxWidth > maxHeight * 0.9f
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    OrbPanel(vm, Modifier.weight(0.45f).fillMaxHeight())
                    Column(Modifier.weight(0.55f).fillMaxHeight()) {
                        Conversation(vm, Modifier.weight(1f))
                        Controls(vm, withMicPermission)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    val orbWeight by animateFloatAsState(if (vm.messages.isEmpty()) 1f else 0.42f, label = "orbWeight")
                    OrbPanel(vm, Modifier.weight(orbWeight).fillMaxWidth())
                    if (vm.messages.isNotEmpty()) Conversation(vm, Modifier.weight(0.58f))
                    Controls(vm, withMicPermission)
                }
            }
        }
    }
}

@Composable
private fun OrbPanel(vm: JarvisViewModel, modifier: Modifier) {
    Column(modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.weight(1f, fill = false).aspectRatio(1f).heightIn(max = 420.dp), contentAlignment = Alignment.Center) {
            JarvisOrb(vm.phase, vm.audioLevel, Modifier.fillMaxSize())
        }
        Text(
            statusText(vm),
            style = MaterialTheme.typography.titleMedium,
            color = JarvisColors.CyanSoft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        AnimatedVisibility(vm.partialTranscript.isNotBlank()) {
            Text(
                "“${vm.partialTranscript}”",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp),
            )
        }
        if (!vm.settings.isConfigured) {
            Card(
                Modifier.padding(top = 12.dp).widthIn(max = 480.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Connect JARVIS to your backend", fontWeight = FontWeight.Bold)
                    Text(
                        "Enter your backend URL and access token once. Your AI key stays on the server.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { vm.screen = Screen.SETTINGS }) { Text("Open Settings") }
                }
            }
        }
    }
}

private fun statusText(vm: JarvisViewModel): String = when (vm.phase) {
    Phase.IDLE -> if (vm.voiceMode) "Hands-free mode" else "Tap the mic and talk"
    Phase.WAITING_FOR_WAKE_WORD -> "Say \"${vm.settings.wakePhrase.replaceFirstChar { it.uppercase() }}\""
    Phase.LISTENING -> "Listening…"
    Phase.THINKING -> "Thinking…"
    Phase.SPEAKING -> "Speaking… tap the mic to interrupt"
}

@Composable
private fun Conversation(vm: JarvisViewModel, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) listState.animateScrollToItem(vm.messages.size - 1)
    }
    LazyColumn(
        modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(vm.messages, key = { it.id }) { MessageBubble(it) }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val mine = message.role == Role.USER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier
                .padding(start = if (mine) 48.dp else 0.dp, end = if (mine) 0.dp else 48.dp)
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun Controls(vm: JarvisViewModel, withMicPermission: (() -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = vm.voiceMode,
                onClick = { withMicPermission { vm.toggleVoiceMode() } },
                label = { Text("Hands-free") },
                leadingIcon = { Icon(Icons.Filled.RecordVoiceOver, null, Modifier.size(18.dp)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
            )
            FilterChip(
                selected = vm.wakeMode,
                onClick = { withMicPermission { vm.toggleWakeMode() } },
                label = { Text("Wake word") },
                leadingIcon = { Icon(Icons.Filled.Hearing, null, Modifier.size(18.dp)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
            )
            if (vm.phase == Phase.SPEAKING) {
                FilterChip(
                    selected = false,
                    onClick = { vm.stopSpeaking() },
                    label = { Text("Stop") },
                    leadingIcon = { Icon(Icons.Filled.VolumeOff, null, Modifier.size(18.dp)) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        MicButton(vm, withMicPermission)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Type a message") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (text.isNotBlank()) { vm.sendTyped(text); text = "" }
                }),
            )
            IconButton(
                onClick = { if (text.isNotBlank()) { vm.sendTyped(text); text = "" } },
                enabled = text.isNotBlank() && vm.phase != Phase.THINKING,
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Send message") }
        }
    }
}

@Composable
private fun MicButton(vm: JarvisViewModel, withMicPermission: (() -> Unit) -> Unit) {
    val listening = vm.phase == Phase.LISTENING
    val scale by animateFloatAsState(if (listening) 1f + vm.audioLevel * 0.15f else 1f, label = "micScale")
    val (icon, label) = when (vm.phase) {
        Phase.LISTENING -> Icons.Filled.Stop to "Stop listening and send"
        Phase.THINKING -> Icons.Filled.Close to "Cancel"
        Phase.SPEAKING -> Icons.Filled.Mic to "Interrupt and talk"
        else -> Icons.Filled.Mic to "Start talking"
    }
    LargeFloatingActionButton(
        onClick = { withMicPermission { vm.onMicButton() } },
        shape = CircleShape,
        containerColor = if (listening) JarvisColors.Cyan else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (listening) MaterialTheme.colorScheme.onPrimary else JarvisColors.CyanSoft,
        modifier = Modifier.scale(scale).semantics { contentDescription = label },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
    }
}

/** Shared top bar for the secondary screens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreenBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        windowInsets = WindowInsets(0, 0, 0, 0),
    )
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun ConfirmButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick) { Text(text) }
}
