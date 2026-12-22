package com.jarvis.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Long-term facts JARVIS knows about you. Sent with each request so the AI can use them. */
class MemoryStore(context: Context) {
    private val file = File(context.filesDir, "memories.json")

    @Synchronized
    fun load(): List<Memory> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Memory(id = o.getString("id"), text = o.getString("text"), createdAt = o.optLong("createdAt"))
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun save(memories: List<Memory>) {
        val arr = JSONArray()
        memories.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("text", m.text)
                put("createdAt", m.createdAt)
            })
        }
        file.writeText(arr.toString())
    }
}
