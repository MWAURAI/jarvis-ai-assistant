package com.jarvis.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Stores each conversation as a JSON file in the app's private storage.
 * Nothing leaves the phone except the messages sent to your own backend.
 */
class ConversationStore(context: Context) {
    private val dir = File(context.filesDir, "conversations").apply { mkdirs() }

    @Synchronized
    fun list(): List<ConversationSummary> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            .orEmpty()
            .mapNotNull { file -> runCatching { summaryOf(JSONObject(file.readText())) }.getOrNull() }
            .sortedByDescending { it.updatedAt }

    @Synchronized
    fun load(id: String): Conversation? {
        val file = fileFor(id)
        if (!file.exists()) return null
        return runCatching { fromJson(JSONObject(file.readText())) }.getOrNull()
    }

    @Synchronized
    fun save(conversation: Conversation) {
        if (conversation.messages.isEmpty()) return
        val target = fileFor(conversation.id)
        val tmp = File(dir, "${conversation.id}.tmp")
        tmp.writeText(toJson(conversation).toString())
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
    }

    @Synchronized
    fun delete(id: String) {
        fileFor(id).delete()
    }

    @Synchronized
    fun deleteAll() {
        dir.listFiles().orEmpty().forEach { it.delete() }
    }

    private fun fileFor(id: String): File {
        val safe = id.filter { it.isLetterOrDigit() || it == '-' }
        return File(dir, "$safe.json")
    }

    private fun summaryOf(json: JSONObject) = ConversationSummary(
        id = json.getString("id"),
        title = json.optString("title", "Conversation"),
        updatedAt = json.optLong("updatedAt"),
        messageCount = json.optJSONArray("messages")?.length() ?: 0,
    )

    private fun toJson(c: Conversation): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("title", c.title)
        put("createdAt", c.createdAt)
        put("updatedAt", c.updatedAt)
        put("messages", JSONArray().apply {
            c.messages.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("role", m.role.name)
                    put("text", m.text)
                    put("timestamp", m.timestamp)
                })
            }
        })
    }

    private fun fromJson(json: JSONObject): Conversation {
        val arr = json.optJSONArray("messages") ?: JSONArray()
        val messages = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ChatMessage(
                id = o.getString("id"),
                role = if (o.optString("role") == Role.ASSISTANT.name) Role.ASSISTANT else Role.USER,
                text = o.optString("text"),
                timestamp = o.optLong("timestamp"),
            )
        }
        return Conversation(
            id = json.getString("id"),
            title = json.optString("title", "Conversation"),
            createdAt = json.optLong("createdAt"),
            updatedAt = json.optLong("updatedAt"),
            messages = messages,
        )
    }
}
