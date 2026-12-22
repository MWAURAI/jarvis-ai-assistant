package com.jarvis.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.jarvis.assistant.util.TextUtils
import java.util.Locale
import java.util.UUID

/**
 * Text-to-speech through the phone speaker. Replies are spoken sentence by sentence
 * and can be interrupted at any moment with [stop].
 */
class SpeechOutput(context: Context, private val listener: Listener) : TextToSpeech.OnInitListener {

    interface Listener {
        fun onSpeakingStarted()
        /** Called once per reply. [interrupted] is true when [stop] cut it short. */
        fun onSpeakingFinished(interrupted: Boolean)
        fun onSpeechError()
    }

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    private val tts = TextToSpeech(appContext, this)
    private var ready = false
    private var pending: (() -> Unit)? = null
    private var batchId: String? = null
    private var lastUtteranceId: String? = null

    var isSpeaking = false
        private set

    override fun onInit(status: Int) {
        main.post {
            ready = status == TextToSpeech.SUCCESS
            if (!ready) {
                pending = null
                listener.onSpeechError()
                return@post
            }
            tts.setAudioAttributes(attributes)
            tts.setOnUtteranceProgressListener(progress)
            pending?.invoke()
            pending = null
        }
    }

    fun speak(text: String, rate: Float, pitch: Float, languageTag: String) {
        if (!ready) {
            pending = { speak(text, rate, pitch, languageTag) }
            return
        }
        stopInternal(notify = false)
        val parts = TextUtils.splitForSpeech(text)
        if (parts.isEmpty()) {
            listener.onSpeakingFinished(false)
            return
        }
        tts.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        tts.setPitch(pitch.coerceIn(0.5f, 2.0f))
        applyLanguage(languageTag)

        val batch = UUID.randomUUID().toString()
        batchId = batch
        lastUtteranceId = "$batch-${parts.size - 1}"
        isSpeaking = true
        audioManager.requestAudioFocus(focusRequest)
        parts.forEachIndexed { i, part ->
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(part, mode, null, "$batch-$i")
        }
    }

    /** Interrupts speech immediately. */
    fun stop() = stopInternal(notify = true)

    fun shutdown() {
        stopInternal(notify = false)
        runCatching { tts.shutdown() }
    }

    private fun stopInternal(notify: Boolean) {
        pending = null
        val wasSpeaking = isSpeaking
        batchId = null
        lastUtteranceId = null
        isSpeaking = false
        if (ready) runCatching { tts.stop() }
        audioManager.abandonAudioFocusRequest(focusRequest)
        if (wasSpeaking && notify) listener.onSpeakingFinished(true)
    }

    private fun applyLanguage(tag: String) {
        val locale = if (tag.isBlank()) Locale.getDefault() else Locale.forLanguageTag(tag)
        val available = tts.isLanguageAvailable(locale)
        if (available >= TextToSpeech.LANG_AVAILABLE) {
            tts.setLanguage(locale)
            pickBestVoice(locale)
        }
    }

    /** Prefers a high-quality, offline voice for the language when the engine offers one. */
    private fun pickBestVoice(locale: Locale) {
        val voices: Set<Voice> = runCatching { tts.voices }.getOrNull() ?: return
        val best = voices
            .filter { it.locale.language == locale.language && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .sortedWith(
                compareByDescending<Voice> { it.locale.country == locale.country }
                    .thenByDescending { it.quality }
                    .thenBy { it.isNetworkConnectionRequired }
            )
            .firstOrNull()
        if (best != null) runCatching { tts.setVoice(best) }
    }

    private fun finishBatch(id: String?) {
        if (id == null || id != lastUtteranceId) return
        batchId = null
        lastUtteranceId = null
        isSpeaking = false
        audioManager.abandonAudioFocusRequest(focusRequest)
        listener.onSpeakingFinished(false)
    }

    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            main.post {
                val batch = batchId ?: return@post
                if (utteranceId == "$batch-0") listener.onSpeakingStarted()
            }
        }

        override fun onDone(utteranceId: String?) {
            main.post { finishBatch(utteranceId) }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            main.post {
                if (utteranceId != null && batchId != null && utteranceId.startsWith(batchId!!)) {
                    stopInternal(notify = false)
                    listener.onSpeechError()
                }
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            @Suppress("DEPRECATION")
            onError(utteranceId)
        }
    }
}
