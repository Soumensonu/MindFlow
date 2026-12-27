package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Secure local storage for the user's own Gemini API key (encrypted at rest using
 * Android Keystore AES-256-GCM — never hardcoded, never logged), selected model name,
 * and last daily OTA update check timestamp.
 */
class AiConfigStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _hasApiKeyFlow = MutableStateFlow(getApiKey().isNotBlank())
    val hasApiKeyFlow: StateFlow<Boolean> = _hasApiKeyFlow.asStateFlow()

    private val _modelFlow = MutableStateFlow(getModel())
    val modelFlow: StateFlow<String> = _modelFlow.asStateFlow()

    fun getApiKey(): String {
        val enc = prefs.getString(KEY_API_KEY_ENC, null) ?: return ""
        val iv = prefs.getString(KEY_API_KEY_IV, null) ?: return ""
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_BITS, Base64.decode(iv, Base64.NO_WRAP)),
            )
            cipher.doFinal(Base64.decode(enc, Base64.NO_WRAP)).toString(Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun setApiKey(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearApiKey()
            return
        }
        try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            prefs.edit()
                .putString(KEY_API_KEY_ENC, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_API_KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
            _hasApiKeyFlow.value = true
        } catch (_: Exception) {
            // Keystore unavailable on rare emulated ROMs: never fall back to logging
            _hasApiKeyFlow.value = false
        }
    }

    fun clearApiKey() {
        prefs.edit()
            .remove(KEY_API_KEY_ENC)
            .remove(KEY_API_KEY_IV)
            .apply()
        _hasApiKeyFlow.value = false
    }

    fun getMaskedKeyHint(): String {
        val key = getApiKey()
        if (key.length <= 8) return if (key.isEmpty()) "" else "••••"
        return "${key.take(4)}••••${key.takeLast(4)}"
    }

    fun getModel(): String =
        prefs.getString(KEY_MODEL, DEFAULT_MODEL)?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL

    fun setModel(model: String) {
        val clean = model.trim().ifEmpty { DEFAULT_MODEL }
        prefs.edit().putString(KEY_MODEL, clean).apply()
        _modelFlow.value = clean
    }

    fun getLastUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)

    fun setLastUpdateCheckMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MS, timestampMs).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "mindflow_ai_config_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "mindflow_gemini_api_key_aes"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val KEY_API_KEY_ENC = "api_key_enc"
        private const val KEY_API_KEY_IV = "api_key_iv"
        private const val KEY_MODEL = "gemini_model"
        private const val KEY_LAST_UPDATE_CHECK_MS = "last_ota_check_ms"

        const val DEFAULT_MODEL = "gemini-2.5-flash"
        val MODEL_PRESETS = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash",
        )
    }
}
