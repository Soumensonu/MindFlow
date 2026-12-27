package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class OAuthClientIdSource {
    IN_APP,
    BUILD_CONFIG,
    MISSING,
}

data class GoogleAccountSnapshot(
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
) {
    val isSignedIn: Boolean get() = email.isNotBlank()
}

/**
 * Local storage for Google Sign-In, optional Drive `appDataFolder` backup, and multi-device
 * sync metadata (including tombstones so Room v5 schema stays untouched).
 *
 * Never hardcodes OAuth Client IDs or tokens. Any stored OAuth access token is encrypted at
 * rest using Android Keystore AES-256-GCM.
 */
class DriveBackupConfigStorage(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _accountFlow = MutableStateFlow(readAccountSnapshot())
    val accountFlow: StateFlow<GoogleAccountSnapshot> = _accountFlow.asStateFlow()

    private val _connectedEmailFlow = MutableStateFlow(getConnectedEmail())
    val connectedEmailFlow: StateFlow<String> = _connectedEmailFlow.asStateFlow()

    private val _oauthClientIdFlow = MutableStateFlow(getOAuthClientId())
    val oauthClientIdFlow: StateFlow<String> = _oauthClientIdFlow.asStateFlow()

    private val _lastSyncMsFlow = MutableStateFlow(getLastSyncMs())
    val lastSyncMsFlow: StateFlow<Long> = _lastSyncMsFlow.asStateFlow()

    private val _lastSyncSummaryFlow = MutableStateFlow(getLastSyncSummary())
    val lastSyncSummaryFlow: StateFlow<String> = _lastSyncSummaryFlow.asStateFlow()

    private val _hasAccessTokenFlow = MutableStateFlow(getAccessToken().isNotBlank())
    val hasAccessTokenFlow: StateFlow<Boolean> = _hasAccessTokenFlow.asStateFlow()

    private val _autoSyncOnLaunchFlow = MutableStateFlow(isAutoSyncOnLaunchEnabled())
    val autoSyncOnLaunchFlow: StateFlow<Boolean> = _autoSyncOnLaunchFlow.asStateFlow()

    private val _autoSyncAfterEditsFlow = MutableStateFlow(isAutoSyncAfterEditsEnabled())
    val autoSyncAfterEditsFlow: StateFlow<Boolean> = _autoSyncAfterEditsFlow.asStateFlow()

    private val _driveScopeGrantedFlow = MutableStateFlow(isDriveScopeGranted())
    val driveScopeGrantedFlow: StateFlow<Boolean> = _driveScopeGrantedFlow.asStateFlow()

    fun getDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, "")?.trim().orEmpty()
        if (existing.isNotEmpty()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    /** Raw in-app override stored by the user (empty if relying on BuildConfig). */
    fun getOAuthClientId(): String =
        prefs.getString(KEY_OAUTH_CLIENT_ID, "")?.trim().orEmpty()

    /** Effective OAuth Web Client ID: in-app override first, then BuildConfig/gradle.properties. */
    fun getEffectiveOAuthClientId(): String {
        val override = getOAuthClientId()
        if (override.isNotBlank()) return override
        return BuildConfig.GOOGLE_OAUTH_WEB_CLIENT_ID.trim()
    }

    fun getOAuthClientIdSource(): OAuthClientIdSource {
        return when {
            getOAuthClientId().isNotBlank() -> OAuthClientIdSource.IN_APP
            BuildConfig.GOOGLE_OAUTH_WEB_CLIENT_ID.isNotBlank() -> OAuthClientIdSource.BUILD_CONFIG
            else -> OAuthClientIdSource.MISSING
        }
    }

    fun setOAuthClientId(clientId: String) {
        val clean = clientId.trim()
        prefs.edit().putString(KEY_OAUTH_CLIENT_ID, clean).apply()
        _oauthClientIdFlow.value = clean
    }

    private fun readAccountSnapshot(): GoogleAccountSnapshot = GoogleAccountSnapshot(
        email = getConnectedEmail(),
        displayName = prefs.getString(KEY_CONNECTED_DISPLAY_NAME, "")?.trim().orEmpty(),
        photoUrl = prefs.getString(KEY_CONNECTED_PHOTO_URL, "")?.trim().orEmpty(),
    )

    fun getConnectedEmail(): String =
        prefs.getString(KEY_CONNECTED_EMAIL, "")?.trim().orEmpty()

    fun setConnectedEmail(email: String) {
        setConnectedAccount(
            email = email,
            displayName = _accountFlow.value.displayName,
            photoUrl = _accountFlow.value.photoUrl,
        )
    }

    fun setConnectedAccount(email: String, displayName: String, photoUrl: String) {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        val cleanPhoto = photoUrl.trim()
        prefs.edit()
            .putString(KEY_CONNECTED_EMAIL, cleanEmail)
            .putString(KEY_CONNECTED_DISPLAY_NAME, cleanName)
            .putString(KEY_CONNECTED_PHOTO_URL, cleanPhoto)
            .apply()
        _connectedEmailFlow.value = cleanEmail
        _accountFlow.value = GoogleAccountSnapshot(
            email = cleanEmail,
            displayName = cleanName,
            photoUrl = cleanPhoto,
        )
    }

    fun getLastSyncMs(): Long = prefs.getLong(KEY_LAST_SYNC_MS, 0L)

    fun setLastSyncMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_MS, timestampMs).apply()
        _lastSyncMsFlow.value = timestampMs
    }

    fun getLastSyncSummary(): String =
        prefs.getString(KEY_LAST_SYNC_SUMMARY, "")?.trim().orEmpty()

    fun setLastSyncSummary(summary: String) {
        val clean = summary.trim()
        prefs.edit().putString(KEY_LAST_SYNC_SUMMARY, clean).apply()
        _lastSyncSummaryFlow.value = clean
    }

    fun getLastDriveFileId(): String =
        prefs.getString(KEY_LAST_FILE_ID, "")?.trim().orEmpty()

    fun setLastDriveFileId(fileId: String) {
        prefs.edit().putString(KEY_LAST_FILE_ID, fileId.trim()).apply()
    }

    fun isAutoSyncOnLaunchEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_SYNC_ON_LAUNCH, false)

    fun setAutoSyncOnLaunchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC_ON_LAUNCH, enabled).apply()
        _autoSyncOnLaunchFlow.value = enabled
    }

    fun isAutoSyncAfterEditsEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_SYNC_AFTER_EDITS, false)

    fun setAutoSyncAfterEditsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC_AFTER_EDITS, enabled).apply()
        _autoSyncAfterEditsFlow.value = enabled
    }

    fun isDriveScopeGranted(): Boolean =
        prefs.getBoolean(KEY_DRIVE_SCOPE_GRANTED, false) || getAccessToken().isNotBlank()

    fun setDriveScopeGranted(granted: Boolean) {
        prefs.edit().putBoolean(KEY_DRIVE_SCOPE_GRANTED, granted).apply()
        _driveScopeGrantedFlow.value = granted || getAccessToken().isNotBlank()
    }

    fun getAccessTokenSavedAtMs(): Long = prefs.getLong(KEY_ACCESS_TOKEN_SAVED_AT_MS, 0L)

    fun isAccessTokenLikelyExpired(): Boolean {
        val savedAt = getAccessTokenSavedAtMs()
        if (savedAt <= 0L) return false
        return (System.currentTimeMillis() - savedAt) > TOKEN_STALE_MS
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
                .putLong(KEY_ACCESS_TOKEN_SAVED_AT_MS, System.currentTimeMillis())
                .putBoolean(KEY_DRIVE_SCOPE_GRANTED, true)
                .apply()
            _hasAccessTokenFlow.value = true
            _driveScopeGrantedFlow.value = true
        } catch (_: Exception) {
            _hasAccessTokenFlow.value = false
        }
    }

    fun clearAccessToken() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN_ENC)
            .remove(KEY_ACCESS_TOKEN_IV)
            .remove(KEY_ACCESS_TOKEN_SAVED_AT_MS)
            .apply()
        _hasAccessTokenFlow.value = false
        _driveScopeGrantedFlow.value = prefs.getBoolean(KEY_DRIVE_SCOPE_GRANTED, false)
    }

    // -------------------------------------------------------------------------
    // Local Deleted-Map Tombstones (keeps Room v5 schema unchanged)
    // -------------------------------------------------------------------------
    fun getMapTombstones(): Map<Long, Long> {
        val raw = prefs.getString(KEY_MAP_TOMBSTONES_JSON, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Long, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val mapId = k.toLongOrNull() ?: continue
                val deletedAt = obj.optLong(k, 0L)
                if (deletedAt > 0L) result[mapId] = deletedAt
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun recordMapDeleted(mapId: Long, deletedAtMs: Long = System.currentTimeMillis()) {
        if (mapId <= 0L) return
        val updated = getMapTombstones().toMutableMap()
        updated[mapId] = deletedAtMs
        saveTombstones(updated)
    }

    fun clearMapTombstone(mapId: Long) {
        val current = getMapTombstones()
        if (mapId !in current) return
        val updated = current.toMutableMap()
        updated.remove(mapId)
        saveTombstones(updated)
    }

    fun replaceMapTombstones(tombstones: Map<Long, Long>) {
        // Keep tombstones bounded to last 90 days so prefs stay tiny
        val cutoff = System.currentTimeMillis() - TOMBSTONE_RETENTION_MS
        val pruned = tombstones.filterValues { it >= cutoff }
        saveTombstones(pruned)
    }

    private fun saveTombstones(map: Map<Long, Long>) {
        val obj = JSONObject()
        map.forEach { (id, ts) -> obj.put(id.toString(), ts) }
        prefs.edit().putString(KEY_MAP_TOMBSTONES_JSON, obj.toString()).apply()
    }

    fun disconnect() {
        prefs.edit()
            .remove(KEY_CONNECTED_EMAIL)
            .remove(KEY_CONNECTED_DISPLAY_NAME)
            .remove(KEY_CONNECTED_PHOTO_URL)
            .remove(KEY_ACCESS_TOKEN_ENC)
            .remove(KEY_ACCESS_TOKEN_IV)
            .remove(KEY_ACCESS_TOKEN_SAVED_AT_MS)
            .remove(KEY_DRIVE_SCOPE_GRANTED)
            .remove(KEY_LAST_FILE_ID)
            .remove(KEY_LAST_SYNC_SUMMARY)
            .apply()
        _connectedEmailFlow.value = ""
        _accountFlow.value = GoogleAccountSnapshot()
        _hasAccessTokenFlow.value = false
        _driveScopeGrantedFlow.value = false
        _lastSyncSummaryFlow.value = ""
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
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_OAUTH_CLIENT_ID = "oauth_client_id"
        private const val KEY_CONNECTED_EMAIL = "connected_email"
        private const val KEY_CONNECTED_DISPLAY_NAME = "connected_display_name"
        private const val KEY_CONNECTED_PHOTO_URL = "connected_photo_url"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_LAST_SYNC_SUMMARY = "last_sync_summary"
        private const val KEY_LAST_FILE_ID = "last_drive_file_id"
        private const val KEY_ACCESS_TOKEN_ENC = "access_token_enc"
        private const val KEY_ACCESS_TOKEN_IV = "access_token_iv"
        private const val KEY_ACCESS_TOKEN_SAVED_AT_MS = "access_token_saved_at_ms"
        private const val KEY_DRIVE_SCOPE_GRANTED = "drive_scope_granted"
        private const val KEY_AUTO_SYNC_ON_LAUNCH = "auto_sync_on_launch"
        private const val KEY_AUTO_SYNC_AFTER_EDITS = "auto_sync_after_edits"
        private const val KEY_MAP_TOMBSTONES_JSON = "map_tombstones_json"
        private const val TOKEN_STALE_MS = 45L * 60L * 1000L // 45 min proactive refresh window
        private const val TOMBSTONE_RETENTION_MS = 90L * 24L * 60L * 60L * 1000L
    }
}
