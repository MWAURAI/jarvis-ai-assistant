package com.jarvis.assistant.util

/** Pure helpers (no Android APIs) so they can be unit tested on the JVM. */
object TextUtils {

    /** Splits a reply into sentence-sized chunks so speech starts fast and stays under TTS limits. */
    fun splitForSpeech(text: String, maxLen: Int = 350): List<String> {
        val clean = text
            .replace(Regex("[*_#`>]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return emptyList()
        val sentences = Regex("(?<=[.!?;:])\\s+").split(clean).filter { it.isNotBlank() }
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (s in sentences) {
            if (current.isNotEmpty() && current.length + s.length + 1 > maxLen) {
                chunks += current.toString()
                current.clear()
            }
            if (s.length > maxLen) {
                s.chunked(maxLen).forEach { chunks += it }
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(s)
            }
        }
        if (current.isNotEmpty()) chunks += current.toString()
        return chunks
    }

    /** Short conversation title from the first user message. */
    fun titleFrom(text: String, max: Int = 48): String {
        val t = text.replace(Regex("\\s+"), " ").trim()
        if (t.isEmpty()) return "New conversation"
        return if (t.length <= max) t else t.take(max - 1).trimEnd() + "…"
    }
}

data class WakeMatch(val detected: Boolean, val command: String)

object WakeWord {
    private val jarvisSoundsLike = listOf("jarvis", "jervis", "javis", "jarvas", "jarvice", "jarviss", "service jarvis")

    /**
     * Looks for the wake phrase in a transcript. Returns whatever was said after it
     * as the command ("Jarvis, what's the time" -> "what's the time").
     */
    fun match(transcript: String, phrase: String = "jarvis"): WakeMatch {
        val phraseTokens = tokens(phrase)
        if (phraseTokens.isEmpty()) return WakeMatch(false, "")
        val variants = if (phraseTokens == listOf("jarvis")) {
            jarvisSoundsLike.map { tokens(it) }
        } else {
            listOf(phraseTokens)
        }
        val original = transcript.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val normalised = original.map { normaliseWord(it) }
        for (variant in variants) {
            val n = variant.size
            for (i in 0..(normalised.size - n)) {
                if (normalised.subList(i, i + n) == variant) {
                    val command = original.drop(i + n)
                        .joinToString(" ")
                        .trimStart(',', '.', '!', '?', ':', ';', ' ')
                        .trim()
                    return WakeMatch(true, command)
                }
            }
        }
        return WakeMatch(false, "")
    }

    private fun normaliseWord(w: String): String = w.lowercase().filter { it.isLetterOrDigit() }

    private fun tokens(s: String): List<String> =
        s.trim().split(Regex("\\s+")).map { normaliseWord(it) }.filter { it.isNotEmpty() }
}
