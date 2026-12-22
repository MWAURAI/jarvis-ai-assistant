package com.jarvis.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Wraps Android's SpeechRecognizer (speech-to-text). Must be used from the main thread.
 * The microphone is only open between start() and the final result/error.
 */
class SpeechInput(private val context: Context, private val listener: Listener) {

    interface Listener {
        fun onListeningReady()
        fun onAudioLevel(rmsDb: Float)
        fun onPartialTranscript(text: String)
        fun onFinalTranscript(text: String)
        fun onRecognitionError(code: Int)
    }

    private var recognizer: SpeechRecognizer? = null
    private var session = 0
    var isListening = false
        private set

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(languageTag: String) {
        cancel()
        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        val mySession = ++session
        rec.setRecognitionListener(SessionListener(mySession))
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            if (languageTag.isNotBlank()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        }
        isListening = true
        try {
            rec.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            resetRecognizer()
            listener.onRecognitionError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    /** Stops recording and lets the recognizer deliver the final result. */
    fun finish() {
        if (isListening) recognizer?.stopListening()
    }

    /** Stops recording and discards any result. */
    fun cancel() {
        session++
        if (isListening) runCatching { recognizer?.cancel() }
        isListening = false
    }

    fun destroy() {
        cancel()
        resetRecognizer()
    }

    private fun resetRecognizer() {
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private inner class SessionListener(private val id: Int) : RecognitionListener {
        private val current get() = id == session

        override fun onReadyForSpeech(params: Bundle?) {
            if (current) listener.onListeningReady()
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            if (current) listener.onAudioLevel(rmsdB)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (!current) return
            isListening = false
            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT) {
                resetRecognizer()
            }
            listener.onRecognitionError(error)
        }

        override fun onResults(results: Bundle?) {
            if (!current) return
            isListening = false
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            listener.onFinalTranscript(text)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!current) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) listener.onPartialTranscript(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    companion object {
        fun describeError(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is off."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Speech recognition needs a network connection."
            SpeechRecognizer.ERROR_AUDIO -> "The microphone couldn't be opened."
            SpeechRecognizer.ERROR_SERVER -> "The speech service had a problem. Try again."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The speech service is busy. Try again."
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that."
            else -> "Speech recognition stopped (code $code)."
        }

        fun isSilence(code: Int) =
            code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
    }
}
