package com.jarvis.assistant.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.data.ChatMessage
import com.jarvis.assistant.data.Conversation
import com.jarvis.assistant.data.ConversationStore
import com.jarvis.assistant.data.ConversationSummary
import com.jarvis.assistant.data.JarvisSettings
import com.jarvis.assistant.data.Memory
import com.jarvis.assistant.data.MemoryStore
import com.jarvis.assistant.data.Role
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.net.JarvisApi
import com.jarvis.assistant.net.JarvisApiException
import com.jarvis.assistant.util.TextUtils
import com.jarvis.assistant.util.WakeWord
import com.jarvis.assistant.voice.SpeechInput
import com.jarvis.assistant.voice.SpeechOutput
import com.jarvis.assistant.voice.VoiceService
import com.jarvis.assistant.voice.VoiceSessionBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class Phase { IDLE, WAITING_FOR_WAKE_WORD, LISTENING, THINKING, SPEAKING }
enum class Screen { MAIN, HISTORY, MEMORY, SETTINGS }

/**
 * The brain of the app: runs the listen -> think -> speak loop, keeps history and memories.
 * All public functions are called from the main thread.
 */
class JarvisViewModel(app: Application) : AndroidViewModel(app), SpeechInput.Listener, SpeechOutput.Listener {

    private val settingsStore = SettingsStore(app)
    private val conversationStore = ConversationStore(app)
    private val memoryStore = MemoryStore(app)
    private val api = JarvisApi()
    private val speechIn = SpeechInput(app, this)
    private val speechOut = SpeechOutput(app, this)

    var settings by mutableStateOf(settingsStore.load())
        private set
    var screen by mutableStateOf(Screen.MAIN)
    var phase by mutableStateOf(Phase.IDLE)
        private set
    var partialTranscript by mutableStateOf("")
        private set
    var audioLevel by mutableFloatStateOf(0f)
        private set
    val messages = mutableStateListOf<ChatMessage>()
    var conversations by mutableStateOf<List<ConversationSummary>>(emptyList())
        private set
    var memories by mutableStateOf<List<Memory>>(emptyList())
        private set

    /** Hands-free mode: after JARVIS speaks it listens again automatically. */
    var voiceMode by mutableStateOf(false)
        private set
    /** Wake word mode: waits for "Jarvis" before listening for a request. */
    var wakeMode by mutableStateOf(false)
        private set
    /** One-off message shown in a snackbar. */
    var notice by mutableStateOf<String?>(null)

    private var conversationId = UUID.randomUUID().toString()
    private var conversationCreatedAt = System.currentTimeMillis()
    private var chatJob: Job? = null
    private var restartJob: Job? = null
    private var listeningForWakeWord = false
    private var listenAfterSpeaking = false
    private var silentTurns = 0

    init {
        viewModelScope.launch {
            val (loadedMemories, list) = withContext(Dispatchers.IO) { memoryStore.load() to conversationStore.list() }
            memories = loadedMemories
            conversations = list
            // Resume the most recent conversation if it was active in the last 6 hours.
            list.firstOrNull()?.takeIf { System.currentTimeMillis() - it.updatedAt < 6 * 3_600_000L }?.let { openConversation(it.id, goToMain = false) }
        }
        viewModelScope.launch {
            VoiceSessionBus.stopRequests.collect { stopHandsFree() }
        }
    }

    // ---------------------------------------------------------------- mic & voice

    /** The big microphone button. Its meaning depends on what JARVIS is doing. */
    fun onMicButton() {
        when (phase) {
            Phase.SPEAKING -> { // interrupt and let the user talk
                speechOut.stop()
                startListening()
            }
            Phase.LISTENING -> speechIn.finish()
            Phase.THINKING -> cancelThinking()
            Phase.WAITING_FOR_WAKE_WORD, Phase.IDLE -> startListening()
        }
    }

    fun stopSpeaking() {
        listenAfterSpeaking = false
        speechOut.stop()
        afterTurn(allowListen = false)
    }

    fun toggleVoiceMode() {
        if (voiceMode) {
            voiceMode = false
            if (phase == Phase.LISTENING) speechIn.cancel()
            if (!wakeMode) VoiceService.stop(getApplication())
            if (phase == Phase.LISTENING) afterTurn(allowListen = false)
        } else {
            voiceMode = true
            silentTurns = 0
            VoiceService.start(getApplication(), "Hands-free conversation is on")
            if (phase == Phase.IDLE || phase == Phase.WAITING_FOR_WAKE_WORD) startListening()
        }
    }

    fun toggleWakeMode() {
        if (wakeMode) {
            wakeMode = false
            if (phase == Phase.WAITING_FOR_WAKE_WORD) {
                speechIn.cancel()
                phase = Phase.IDLE
            }
            if (!voiceMode) VoiceService.stop(getApplication())
        } else {
            if (!speechIn.isAvailable()) {
                notice = NO_RECOGNIZER
                return
            }
            wakeMode = true
            VoiceService.start(getApplication(), "Say \"${settings.wakePhrase.replaceFirstChar { it.uppercase() }}\" to talk")
            if (phase == Phase.IDLE) startWakeListening()
        }
    }

    /** Ends every hands-free mode (also used by the notification's Stop button). */
    fun stopHandsFree() {
        voiceMode = false
        wakeMode = false
        restartJob?.cancel()
        listenAfterSpeaking = false
        speechIn.cancel()
        speechOut.stop()
        VoiceService.stop(getApplication())
        if (phase != Phase.THINKING) phase = Phase.IDLE
        partialTranscript = ""
        audioLevel = 0f
    }

    private fun startListening() {
        restartJob?.cancel()
        if (!speechIn.isAvailable()) {
            notice = NO_RECOGNIZER
            phase = Phase.IDLE
            return
        }
        listeningForWakeWord = false
        partialTranscript = ""
        phase = Phase.LISTENING
        speechIn.start(settings.languageTag)
    }

    private fun startWakeListening() {
        if (!wakeMode) return
        restartJob?.cancel()
        listeningForWakeWord = true
        partialTranscript = ""
        phase = Phase.WAITING_FOR_WAKE_WORD
        speechIn.start(settings.languageTag)
    }

    private fun scheduleWakeRestart(delayMs: Long) {
        restartJob?.cancel()
        restartJob = viewModelScope.launch {
            delay(delayMs)
            if (wakeMode && phase == Phase.WAITING_FOR_WAKE_WORD) startWakeListening()
        }
    }

    /** Decides what happens once a turn is complete. */
    private fun afterTurn(allowListen: Boolean = true) {
        audioLevel = 0f
        when {
            allowListen && voiceMode -> startListening()
            wakeMode -> startWakeListening()
            else -> phase = Phase.IDLE
        }
    }

    override fun onListeningReady() {}

    override fun onAudioLevel(rmsDb: Float) {
        // RMS is roughly -2..10 dB; map to 0..1 for the orb animation.
        audioLevel = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
    }

    override fun onPartialTranscript(text: String) {
        if (listeningForWakeWord) {
            if (WakeWord.match(text, settings.wakePhrase).detected) partialTranscript = text
        } else {
            partialTranscript = text
        }
    }

    override fun onFinalTranscript(text: String) {
        audioLevel = 0f
        if (listeningForWakeWord) {
            val match = WakeWord.match(text, settings.wakePhrase)
            when {
                !match.detected -> scheduleWakeRestart(150)
                match.command.isNotBlank() -> send(match.command, fromVoice = true)
                else -> { // "Jarvis" on its own: acknowledge, then listen for the request
                    listeningForWakeWord = false
                    listenAfterSpeaking = true
                    speak("Yes?")
                }
            }
            return
        }
        if (text.isBlank()) {
            onRecognitionError(android.speech.SpeechRecognizer.ERROR_NO_MATCH)
        } else {
            silentTurns = 0
            send(text, fromVoice = true)
        }
    }

    override fun onRecognitionError(code: Int) {
        audioLevel = 0f
        if (listeningForWakeWord) {
            if (!wakeMode) return
            if (code == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                notice = SpeechInput.describeError(code)
                stopHandsFree()
            } else {
                // Silence or a hiccup: keep waiting for the wake word.
                scheduleWakeRestart(if (SpeechInput.isSilence(code)) 150 else 1500)
            }
            return
        }
        partialTranscript = ""
        if (SpeechInput.isSilence(code) && voiceMode) {
            silentTurns++
            if (silentTurns >= 2) {
                // Nobody is talking: leave hands-free mode instead of listening forever.
                voiceMode = false
                if (!wakeMode) VoiceService.stop(getApplication())
                notice = "Hands-free mode paused after a quiet moment. Tap the mic to talk again."
                afterTurn(allowListen = false)
            } else {
                startListening()
            }
            return
        }
        notice = SpeechInput.describeError(code)
        afterTurn(allowListen = false)
    }

    // ---------------------------------------------------------------- chat

    fun sendTyped(text: String) {
        send(text, fromVoice = false)
    }

    private fun send(raw: String, fromVoice: Boolean) {
        val text = raw.trim()
        if (text.isEmpty()) return
        if (!settings.isConfigured) {
            notice = "Add your backend URL and access token in Settings first."
            phase = Phase.IDLE
            return
        }
        speechIn.cancel()
        speechOut.stop()
        listeningForWakeWord = false
        partialTranscript = ""
        messages.add(ChatMessage(role = Role.USER, text = text))
        persist()
        phase = Phase.THINKING

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            try {
                val result = api.chat(settings, messages.toList(), memories.map { it.text })
                messages.add(ChatMessage(role = Role.ASSISTANT, text = result.reply))
                persist()
                if (result.memories.isNotEmpty()) addMemories(result.memories)
                if (fromVoice || voiceMode || settings.autoSpeakTyped) {
                    speak(result.reply)
                } else {
                    afterTurn(allowListen = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = (e as? JarvisApiException)?.message ?: "Something went wrong: ${e.message}"
                notice = message
                if (fromVoice) {
                    listenAfterSpeaking = false
                    speak("Sorry, I couldn't reach my server. $message")
                    if (voiceMode) {
                        voiceMode = false
                        if (!wakeMode) VoiceService.stop(getApplication())
                    }
                } else {
                    afterTurn(allowListen = false)
                }
            }
        }
    }

    private fun cancelThinking() {
        chatJob?.cancel()
        chatJob = null
        afterTurn(allowListen = false)
    }

    private fun speak(text: String) {
        phase = Phase.SPEAKING
        speechOut.speak(text, settings.speechRate, settings.pitch, settings.languageTag)
    }

    override fun onSpeakingStarted() {
        phase = Phase.SPEAKING
    }

    override fun onSpeakingFinished(interrupted: Boolean) {
        if (interrupted) return // whoever interrupted decides what comes next
        if (listenAfterSpeaking) {
            listenAfterSpeaking = false
            startListening()
        } else {
            afterTurn()
        }
    }

    override fun onSpeechError() {
        notice = "Text-to-speech isn't working. Check that a speech engine is installed (Settings > Accessibility > Text-to-speech)."
        afterTurn(allowListen = false)
    }

    // ---------------------------------------------------------------- history

    fun newConversation() {
        chatJob?.cancel()
        speechOut.stop()
        messages.clear()
        conversationId = UUID.randomUUID().toString()
        conversationCreatedAt = System.currentTimeMillis()
        if (phase == Phase.THINKING || phase == Phase.SPEAKING) afterTurn(allowListen = false)
        screen = Screen.MAIN
    }

    fun openConversation(id: String, goToMain: Boolean = true) {
        viewModelScope.launch {
            val conversation = withContext(Dispatchers.IO) { conversationStore.load(id) } ?: return@launch
            speechOut.stop()
            messages.clear()
            messages.addAll(conversation.messages)
            conversationId = conversation.id
            conversationCreatedAt = conversation.createdAt
            if (goToMain) screen = Screen.MAIN
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            conversations = withContext(Dispatchers.IO) {
                conversationStore.delete(id)
                conversationStore.list()
            }
            if (id == conversationId) {
                newConversation()
                screen = Screen.HISTORY
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            conversations = withContext(Dispatchers.IO) {
                conversationStore.deleteAll()
                conversationStore.list()
            }
            newConversation()
            screen = Screen.HISTORY
        }
    }

    private fun persist() {
        val snapshot = Conversation(
            id = conversationId,
            title = TextUtils.titleFrom(messages.firstOrNull { it.role == Role.USER }?.text.orEmpty()),
            createdAt = conversationCreatedAt,
            updatedAt = System.currentTimeMillis(),
            messages = messages.toList(),
        )
        viewModelScope.launch {
            conversations = withContext(Dispatchers.IO) {
                conversationStore.save(snapshot)
                conversationStore.list()
            }
        }
    }

    // ---------------------------------------------------------------- memory

    fun addMemory(text: String) {
        val t = text.trim()
        if (t.isNotEmpty()) addMemories(listOf(t))
    }

    private fun addMemories(texts: List<String>) {
        val existing = memories.map { it.text.lowercase() }.toSet()
        val fresh = texts.map { it.trim() }.filter { it.isNotEmpty() && it.lowercase() !in existing }
        if (fresh.isEmpty()) return
        saveMemories(memories + fresh.map { Memory(text = it) })
        notice = if (fresh.size == 1) "Remembered: ${fresh.first()}" else "Remembered ${fresh.size} new things."
    }

    fun deleteMemory(id: String) = saveMemories(memories.filterNot { it.id == id })

    fun clearMemories() = saveMemories(emptyList())

    private fun saveMemories(list: List<Memory>) {
        memories = list
        viewModelScope.launch(Dispatchers.IO) { memoryStore.save(list) }
    }

    // ---------------------------------------------------------------- settings

    fun saveSettings(newSettings: JarvisSettings) {
        settings = newSettings
        settingsStore.save(newSettings)
        notice = "Settings saved."
    }

    fun testConnection(candidate: JarvisSettings) {
        viewModelScope.launch {
            notice = "Testing connection… (a sleeping free server can take up to a minute)"
            notice = try {
                api.ping(candidate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Connection failed."
            }
        }
    }

    override fun onCleared() {
        speechIn.destroy()
        speechOut.shutdown()
        VoiceService.stop(getApplication())
        super.onCleared()
    }

    private companion object {
        const val NO_RECOGNIZER =
            "Speech recognition isn't available. Install or update the Google app, or enable voice typing on this phone."
    }
}
