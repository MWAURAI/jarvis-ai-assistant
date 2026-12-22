package com.jarvis.assistant.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextUtilsTest {

    @Test
    fun splitsSentencesAndStripsMarkdown() {
        val parts = TextUtils.splitForSpeech("**Hello** there. How are you? Fine!", maxLen = 12)
        assertEquals(listOf("Hello there.", "How are you?", "Fine!"), parts)
    }

    @Test
    fun keepsShortRepliesTogether() {
        assertEquals(listOf("One. Two."), TextUtils.splitForSpeech("One. Two."))
        assertTrue(TextUtils.splitForSpeech("   ").isEmpty())
    }

    @Test
    fun breaksVeryLongSentences() {
        val long = "a".repeat(800)
        val parts = TextUtils.splitForSpeech(long, maxLen = 350)
        assertTrue(parts.all { it.length <= 350 })
        assertEquals(800, parts.sumOf { it.length })
    }

    @Test
    fun titlesAreTrimmed() {
        assertEquals("New conversation", TextUtils.titleFrom(" "))
        assertEquals("Hi", TextUtils.titleFrom("Hi"))
        assertTrue(TextUtils.titleFrom("x".repeat(100)).length <= 48)
    }

    @Test
    fun wakeWordWithCommand() {
        val m = WakeWord.match("Jarvis, what's the weather today")
        assertTrue(m.detected)
        assertEquals("what's the weather today", m.command)
    }

    @Test
    fun wakeWordAlone() {
        val m = WakeWord.match("hey jarvis")
        assertTrue(m.detected)
        assertEquals("", m.command)
    }

    @Test
    fun soundAlikesAndCustomPhrases() {
        assertTrue(WakeWord.match("jervis open settings").detected)
        assertFalse(WakeWord.match("travis scott").detected)
        val custom = WakeWord.match("Hey Friday play music", "friday")
        assertTrue(custom.detected)
        assertEquals("play music", custom.command)
    }
}
