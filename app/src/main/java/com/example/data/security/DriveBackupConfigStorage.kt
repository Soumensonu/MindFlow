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
 * Local storage for optional Google Drive cloud backup configuration.
 * Never hardcodes OAuth client IDs or tokens. Any stored OAuth access token is
 * encrypted at rest using Android Keystore AES-256-GCM.
 */
class DriveBackupConfigStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _connectedEmailFlow = MutableStateFlow(getConnectedEmail())
    val connectedEmailFlow: StateFlow<String> = _connectedEmailFlow.asStateFlow()

    private val _oauthClientIdFlow = MutableStateFlow(getOAuthClientId())
    val oauthClientIdFlow: StateFlow<String> = _oauthClientIdFlow.asStateFlow()

    private val _lastSyncMsFlow = MutableStateFlow(getLastSyncMs())
    val lastSyncMsFlow: StateFlow<Long> = _lastSyncMsFlow.asStateFlow()

    private val _hasAccessTokenFlow = MutableStateFlow(getAccessToken().isNotBlank())
    val hasAccessTokenFlow: StateFlow<Boolean> = _hasAccessTokenFlow.asStateFlow()

    fun getOAuthClientId(): String =
        prefs.getString(KEY_OAUTH_CLIENT_ID, "")?.trim().orEmpty()

    fun setOAuthClientId(clientId: String) {
        val clean = clientId.trim()
        prefs.edit().putString(KEY_OAUTH_CLIENT_ID, clean).apply()
        _oauthClientIdFlow.value = clean
    }

    fun getConnectedEmail(): String =
        prefs.getString(KEY_CONNECTED_EMAIL, "")?.trim().orEmpty()

    fun setConnectedEmail(email: String) {
        val clean = email.trim()
        prefs.edit().putString(KEY_CONNECTED_EMAIL, clean).apply()
        _connectedEmailFlow.value = clean
    }

    fun getLastSyncMs(): Long = prefs.getLong(KEY_LAST_SYNC_MS, 0L)

    fun setLastSyncMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_MS, timestampMs).apply()
        _lastSyncMsFlow.value = timestampMs
    }

    fun getLastDriveFileId(): String =
        prefs.getString(KEY_LAST_FILE_ID, "")?.trim().orEmpty()

    fun setLastDriveFileId(fileId: String) {
        prefs.edit().putString(KEY_LAST_FILE_ID, fileId.trim()).apply()
    }

    fun getAccessToken(): String {
        val enc = prefs.getString(KEY_ACCESS_TOKEN_ENC, null) ?: return ""
        val iv = prefs.getString(KEY_ACCESS_TOKEN_IV, null) ?: return ""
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

    fun setAccessToken(rawToken: String) {
        val clean = rawToken.trim().removePrefix("Bearer ").trim()
        if (clean.isEmpty()) {
            clearAccessToken()
            return
        }
        try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            prefs.edit()
                .putString(KEY_ACCESS_TOKEN_ENC, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_ACCESS_TOKEN_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply()
            _hasAccessTokenFlow.value = true
        } catch (_: Exception) {
            _hasAccessTokenFlow.value = false
        }
    }

    fun clearAccessToken() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN_ENC)
            .remove(KEY_ACCESS_TOKEN_IV)
            .apply()
        _hasAccessTokenFlow.value = false
    }

    fun disconnect() {
        prefs.edit()
            .remove(KEY_CONNECTED_EMAIL)
            .remove(KEY_ACCESS_TOKEN_ENC)
            .remove(KEY_ACCESS_TOKEN_IV)
            .remove(KEY_LAST_FILE_ID)
            .apply()
        _connectedEmailFlow.value = ""
        _hasAccessTokenFlow.value = false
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
        private const val PREFS_NAME = "mindflow_drive_backup_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "mindflow_drive_token_aes"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val KEY_OAUTH_CLIENT_ID = "oauth_client_id"
        private const val KEY_CONNECTED_EMAIL = "connected_email"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_LAST_FILE_ID = "last_drive_file_id"
        private const val KEY_ACCESS_TOKEN_ENC = "access_token_enc"
        private const val KEY_ACCESS_TOKEN_IV = "access_token_iv"
    }
}
