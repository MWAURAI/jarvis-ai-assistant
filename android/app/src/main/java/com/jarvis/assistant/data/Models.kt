package com.jarvis.assistant.data

import java.util.UUID

enum class Role { USER, ASSISTANT }

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: Role,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class Conversation(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<ChatMessage>,
)

data class ConversationSummary(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messageCount: Int,
)

data class Memory(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class JarvisSettings(
    val backendUrl: String = "",
    val accessToken: String = "",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val autoSpeakTyped: Boolean = false,
    val keepScreenOn: Boolean = true,
    val wakePhrase: String = "jarvis",
    val languageTag: String = "",
) {
    val isConfigured: Boolean get() = backendUrl.isNotBlank() && accessToken.isNotBlank()
}
