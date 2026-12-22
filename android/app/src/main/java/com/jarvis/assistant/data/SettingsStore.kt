package com.jarvis.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * App settings in private SharedPreferences. The backend access token is
 * encrypted with a key held in the Android Keystore, so it is never stored in plain text.
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("jarvis_settings", Context.MODE_PRIVATE)

    fun load(): JarvisSettings = JarvisSettings(
        backendUrl = prefs.getString(KEY_URL, "") ?: "",
        accessToken = prefs.getString(KEY_TOKEN, null)?.let { TokenCipher.decrypt(it) } ?: "",
        speechRate = prefs.getFloat(KEY_RATE, 1.0f),
        pitch = prefs.getFloat(KEY_PITCH, 1.0f),
        autoSpeakTyped = prefs.getBoolean(KEY_AUTOSPEAK, false),
        keepScreenOn = prefs.getBoolean(KEY_SCREEN, true),
        wakePhrase = prefs.getString(KEY_WAKE, "jarvis") ?: "jarvis",
        languageTag = prefs.getString(KEY_LANG, "") ?: "",
    )

    fun save(s: JarvisSettings) {
        prefs.edit()
            .putString(KEY_URL, s.backendUrl.trim())
            .putString(KEY_TOKEN, if (s.accessToken.isBlank()) null else TokenCipher.encrypt(s.accessToken.trim()))
            .putFloat(KEY_RATE, s.speechRate)
            .putFloat(KEY_PITCH, s.pitch)
            .putBoolean(KEY_AUTOSPEAK, s.autoSpeakTyped)
            .putBoolean(KEY_SCREEN, s.keepScreenOn)
            .putString(KEY_WAKE, s.wakePhrase.trim().ifBlank { "jarvis" })
            .putString(KEY_LANG, s.languageTag.trim())
            .apply()
    }

    private companion object {
        const val KEY_URL = "backend_url"
        const val KEY_TOKEN = "access_token_enc"
        const val KEY_RATE = "speech_rate"
        const val KEY_PITCH = "pitch"
        const val KEY_AUTOSPEAK = "auto_speak_typed"
        const val KEY_SCREEN = "keep_screen_on"
        const val KEY_WAKE = "wake_phrase"
        const val KEY_LANG = "language_tag"
    }
}

private object TokenCipher {
    private const val ALIAS = "jarvis_token_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$body"
    }

    fun decrypt(stored: String): String? = try {
        val parts = stored.split(":", limit = 2)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }
}
