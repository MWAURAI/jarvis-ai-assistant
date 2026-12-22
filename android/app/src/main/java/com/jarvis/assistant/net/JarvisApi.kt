package com.jarvis.assistant.net

import com.jarvis.assistant.data.ChatMessage
import com.jarvis.assistant.data.JarvisSettings
import com.jarvis.assistant.data.Role
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class JarvisApiException(message: String) : Exception(message)

data class ChatResult(val reply: String, val memories: List<String>)

/**
 * Talks to YOUR backend over HTTPS. The AI provider key lives only on the backend;
 * the app sends a personal access token you set in Settings.
 */
class JarvisApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        // Free hosting tiers can take ~50s to wake up, so be patient.
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun chat(settings: JarvisSettings, history: List<ChatMessage>, memories: List<String>): ChatResult {
        val messages = JSONArray()
        history.takeLast(MAX_HISTORY).forEach { m ->
            messages.put(JSONObject().apply {
                put("role", if (m.role == Role.USER) "user" else "assistant")
                put("content", m.text)
            })
        }
        val body = JSONObject().apply {
            put("messages", messages)
            put("memories", JSONArray(memories))
            put("timezone", TimeZone.getDefault().id)
        }
        val request = Request.Builder()
            .url(endpoint(settings, "/api/chat"))
            .header("Authorization", "Bearer ${settings.accessToken.trim()}")
            .post(body.toString().toRequestBody(jsonType))
            .build()

        val json = execute(request)
        val reply = json.optString("reply").trim()
        if (reply.isEmpty()) throw JarvisApiException("The backend returned an empty reply.")
        val newMemories = json.optJSONArray("memories")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } ?: emptyList()
        return ChatResult(reply, newMemories)
    }

    /** Checks URL + token without calling the AI. Returns a short status line. */
    suspend fun ping(settings: JarvisSettings): String {
        val request = Request.Builder()
            .url(endpoint(settings, "/api/ping"))
            .header("Authorization", "Bearer ${settings.accessToken.trim()}")
            .get()
            .build()
        val json = execute(request)
        return "Connected. Backend is using ${json.optString("provider", "an AI provider")}."
    }

    private fun endpoint(settings: JarvisSettings, path: String): String {
        val base = settings.backendUrl.trim().trimEnd('/')
        if (base.isEmpty() || settings.accessToken.isBlank()) {
            throw JarvisApiException("Add your backend URL and access token in Settings first.")
        }
        if (!base.startsWith("https://")) {
            throw JarvisApiException("The backend URL must start with https:// so your conversation is encrypted.")
        }
        return base + path
    }

    private suspend fun execute(request: Request): JSONObject {
        val response = try {
            client.newCall(request).await()
        } catch (e: UnknownHostException) {
            throw JarvisApiException("No internet connection, or the backend address is wrong.")
        } catch (e: SocketTimeoutException) {
            throw JarvisApiException("The backend took too long to answer. If it's on a free tier it may be waking up; try again.")
        } catch (e: IOException) {
            throw JarvisApiException("Couldn't reach the backend (${e.message ?: "network error"}).")
        }
        response.use { res ->
            val text = res.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (!res.isSuccessful) {
                val serverMessage = json?.optString("error")?.takeIf { it.isNotBlank() }
                throw JarvisApiException(
                    when (res.code) {
                        401 -> "The backend rejected the access token. Check it in Settings."
                        404 -> "Backend not found at that URL. Check the address in Settings."
                        429 -> serverMessage ?: "Too many requests. Please wait a moment."
                        else -> serverMessage ?: "Backend error ${res.code}."
                    }
                )
            }
            return json ?: throw JarvisApiException("The backend sent an unexpected response.")
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) cont.resume(response) else response.close()
            }
        })
    }

    private companion object {
        const val MAX_HISTORY = 30
    }
}
