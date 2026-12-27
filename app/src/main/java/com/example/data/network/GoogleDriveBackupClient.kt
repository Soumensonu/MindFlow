package com.example.data.network

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.security.DriveBackupConfigStorage
import com.example.data.security.GoogleAccountSnapshot
import com.example.data.security.OAuthClientIdSource
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.resume

sealed class DriveBackupResult<out T> {
    data class Success<T>(val data: T) : DriveBackupResult<T>()
    data class Error(
        val message: String,
        val needsConfig: Boolean = false,
        val resolutionIntent: PendingIntent? = null,
    ) : DriveBackupResult<Nothing>()
}

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class ResolutionRequired(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Error(val message: String, val needsConfig: Boolean = false) : DriveAuthOutcome()
}

data class DriveBackupFileInfo(
    val fileId: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long,
)

data class DriveConfigDiagnostics(
    val packageName: String,
    val sha1Fingerprint: String,
    val oauthClientIdSource: OAuthClientIdSource,
    val hasOAuthClientId: Boolean,
    val isOnline: Boolean,
    val isSignedIn: Boolean,
    val hasDriveToken: Boolean,
)

/**
 * Google Sign-In (Credential Manager) + Google Drive `appDataFolder` REST client with
 * automatic silent `drive.appdata` token refresh via Play Services `AuthorizationClient`.
 *
 * All failure modes (missing OAuth Client ID / SHA-1, offline, canceled sign-in, missing Drive
 * permission) return friendly diagnostic errors without crashing so local offline ZIP/JSON
 * backup remains 100% functional.
 */
class GoogleDriveBackupClient(
    private val context: Context,
    private val configStorage: DriveBackupConfigStorage,
) {
    private val appContext = context.applicationContext
    private val credentialManager by lazy { CredentialManager.create(appContext) }
    private val authorizationClient by lazy { Identity.getAuthorizationClient(appContext) }

    fun isOnline(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }

    /** Returns the installed APK's SHA-1 signing certificate fingerprint for Google Cloud Console setup. */
    fun getInstalledSha1Fingerprint(): String {
        return try {
            val pm = appContext.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return ""
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            ""
        }
    }

    fun diagnoseConfiguration(): DriveConfigDiagnostics = DriveConfigDiagnostics(
        packageName = appContext.packageName,
        sha1Fingerprint = getInstalledSha1Fingerprint(),
        oauthClientIdSource = configStorage.getOAuthClientIdSource(),
        hasOAuthClientId = configStorage.getEffectiveOAuthClientId().isNotBlank(),
        isOnline = isOnline(),
        isSignedIn = configStorage.getConnectedEmail().isNotBlank(),
        hasDriveToken = configStorage.getAccessToken().isNotBlank() || configStorage.isDriveScopeGranted(),
    )

    /**
     * Initiates Google Sign-In via Credential Manager using the effective OAuth Web Client ID
     * (in-app override first, then BuildConfig/gradle.properties).
     */
    suspend fun signInWithGoogle(activity: Activity): DriveBackupResult<GoogleAccountSnapshot> {
        val clientId = configStorage.getEffectiveOAuthClientId()
        if (clientId.isBlank()) {
            return DriveBackupResult.Error(
                message = "OAuth 2.0 Web Client ID is not configured yet. Add it in Build/CI (GOOGLE_OAUTH_WEB_CLIENT_ID) or inside Backup & Sync setup.",
                needsConfig = true,
            )
        }
        if (!isOnline()) {
            return DriveBackupResult.Error(
                message = "No internet connection. Google Sign-In requires network access.",
            )
        }

        return try {
            val googleOption = GetSignInWithGoogleOption.Builder(clientId)
                .setNonce(UUID.randomUUID().toString())
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val response = credentialManager.getCredential(
                request = request,
                context = activity,
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val email = googleCred.id.trim()
                val displayName = googleCred.displayName?.trim().orEmpty()
                val photoUrl = googleCred.profilePictureUri?.toString().orEmpty()
                configStorage.setConnectedAccount(email, displayName, photoUrl)
                DriveBackupResult.Success(
                    GoogleAccountSnapshot(
                        email = email,
                        displayName = displayName,
                        photoUrl = photoUrl,
                    )
                )
            } else {
                DriveBackupResult.Error("Unexpected credential type returned by Google Sign-In.")
            }
        } catch (_: GetCredentialCancellationException) {
            DriveBackupResult.Error("Google Sign-In was canceled.")
        } catch (_: NoCredentialException) {
            val sha1 = getInstalledSha1Fingerprint().ifBlank { "unavailable" }
            DriveBackupResult.Error(
                message = "No Google account found, or OAuth Client ID / SHA-1 ($sha1) is not registered in Google Cloud Console.",
                needsConfig = true,
            )
        } catch (ex: GoogleIdTokenParsingException) {
            DriveBackupResult.Error("Could not verify Google ID token: ${ex.message ?: "invalid format"}")
        } catch (ex: GetCredentialException) {
            DriveBackupResult.Error(
                message = ex.errorMessage?.toString()
                    ?: ex.message
                    ?: "Google Sign-In failed. Verify OAuth Client ID, package name, and SHA-1 fingerprint.",
                needsConfig = true,
            )
        } catch (ex: Exception) {
            DriveBackupResult.Error(ex.message ?: "Google Sign-In is unavailable on this device.")
        }
    }

    /**
     * Requests or silently refreshes an OAuth access token scoped specifically to `drive.appdata`.
     * Returns [DriveAuthOutcome.ResolutionRequired] when the user must grant consent once.
     */
    suspend fun authorizeDriveScope(silentOnly: Boolean = false): DriveAuthOutcome {
        if (!isOnline()) {
            return DriveAuthOutcome.Error("No internet connection. Local offline backup remains available.")
        }
        val reqBuilder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
        val request = reqBuilder.build()

        return suspendCancellableCoroutine { cont ->
            authorizationClient.authorize(request)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val token = result.accessToken
                    when {
                        !token.isNullOrBlank() -> {
                            configStorage.setAccessToken(token)
                            cont.resume(DriveAuthOutcome.Authorized(token))
                        }
                        result.hasResolution() && result.pendingIntent != null -> {
                            if (silentOnly) {
                                cont.resume(
                                    DriveAuthOutcome.Error(
                                        message = "Google Drive permission needs to be granted once in Account & Sync.",
                                        needsConfig = true,
                                    )
                                )
                            } else {
                                cont.resume(DriveAuthOutcome.ResolutionRequired(result.pendingIntent!!))
                            }
                        }
                        else -> {
                            cont.resume(
                                DriveAuthOutcome.Error(
                                    message = "Google Drive did not return an authorization token. Check OAuth consent screen & drive.appdata scope.",
                                    needsConfig = true,
                                )
                            )
                        }
                    }
                }
                .addOnFailureListener { ex ->
                    if (!cont.isActive) return@addOnFailureListener
                    val statusHint = if (ex is ApiException) " (code ${ex.statusCode})" else ""
                    val sha1 = getInstalledSha1Fingerprint().ifBlank { "" }
                    val shaHint = if (sha1.isNotBlank()) " Verify SHA-1: $sha1" else ""
                    cont.resume(
                        DriveAuthOutcome.Error(
                            message = "Drive authorization failed$statusHint: ${ex.message ?: "check Google Cloud Console setup."}$shaHint",
                            needsConfig = true,
                        )
                    )
                }
        }
    }

    /** Handles the result intent from Play Services Drive consent resolution UI. */
    fun handleAuthorizationResult(data: Intent?): DriveBackupResult<String> {
        if (data == null) {
            return DriveBackupResult.Error("Drive authorization was canceled.")
        }
        return try {
            val authResult = authorizationClient.getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                configStorage.setAccessToken(token)
                DriveBackupResult.Success(token)
            } else {
                DriveBackupResult.Error(
                    message = "Google Drive access was not granted.",
                    needsConfig = true,
                )
            }
        } catch (ex: ApiException) {
            DriveBackupResult.Error(
                message = "Drive authorization error (code ${ex.statusCode}): ${ex.message ?: "check OAuth configuration."}",
                needsConfig = true,
            )
        } catch (ex: Exception) {
            DriveBackupResult.Error(ex.message ?: "Could not complete Drive authorization.")
        }
    }

    /**
     * Returns a fresh `drive.appdata` bearer token, attempting automatic silent refresh if the
     * cached token is missing or near expiry.
     */
    suspend fun getFreshDriveToken(forceRefresh: Boolean = false): DriveAuthOutcome {
        val cached = configStorage.getAccessToken()
        if (!forceRefresh && cached.isNotBlank() && !configStorage.isAccessTokenLikelyExpired()) {
            return DriveAuthOutcome.Authorized(cached)
        }
        // Attempt silent refresh via Play Services AuthorizationClient
        return when (val refreshed = authorizeDriveScope(silentOnly = true)) {
            is DriveAuthOutcome.Authorized -> refreshed
            is DriveAuthOutcome.ResolutionRequired -> refreshed
            is DriveAuthOutcome.Error -> {
                // If user manually supplied a token and it wasn't explicitly rejected by HTTP 401, keep trying it
                if (!forceRefresh && cached.isNotBlank()) DriveAuthOutcome.Authorized(cached) else refreshed
            }
        }
    }

    suspend fun signOut() {
        configStorage.disconnect()
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    /**
     * Uploads or updates an arbitrary file inside the user's private Drive `appDataFolder`,
     * transparently retrying once with a silently refreshed token on HTTP 401.
     */
    suspend fun uploadAppDataFile(
        fileName: String,
        mimeType: String,
        contentBytes: ByteArray,
    ): DriveBackupResult<DriveBackupFileInfo> = withContext(Dispatchers.IO) {
        if (!isOnline()) {
            return@withContext DriveBackupResult.Error(
                "No internet connection. Local offline ZIP backup is still available."
            )
        }
        executeWithTokenRetry { token ->
            val existing = findFileInAppDataInternal(token, fileName)
            val boundary = "MindFlowBoundary${UUID.randomUUID().toString().replace("-", "")}"
            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", mimeType)
                if (existing == null) {
                    put("parents", JSONArray().put("appDataFolder"))
                }
            }.toString()

            val endpoint = if (existing != null) {
                "$DRIVE_UPLOAD_BASE/files/${URLEncoder.encode(existing.fileId, "UTF-8")}?uploadType=multipart&fields=id,name,modifiedTime,size"
            } else {
                "$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id,name,modifiedTime,size"
            }
            val method = if (existing != null) "PATCH" else "POST"

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            }

            DataOutputStream(conn.outputStream).use { out ->
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                out.write(metadataJson.toByteArray(Charsets.UTF_8))
                out.writeBytes("\r\n--$boundary\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                out.write(contentBytes)
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val body = readResponseBody(conn)
            if (code == 401) {
                return@executeWithTokenRetry HttpCallOutcome.Unauthorized(formatHttpError(code, body))
            }
            if (code !in 200..299) {
                return@executeWithTokenRetry HttpCallOutcome.Failure(formatHttpError(code, body))
            }
            val json = JSONObject(body)
            val info = DriveBackupFileInfo(
                fileId = json.optString("id"),
                name = json.optString("name", fileName),
                modifiedTime = json.optString("modifiedTime"),
                sizeBytes = json.optString("size").toLongOrNull() ?: contentBytes.size.toLong(),
            )
            if (fileName == BACKUP_FILE_NAME) {
                configStorage.setLastDriveFileId(info.fileId)
                configStorage.setLastSyncMs(System.currentTimeMillis())
            }
            HttpCallOutcome.Ok(info)
        }
    }

    /**
     * Downloads a file by name from the user's private Drive `appDataFolder`.
     * Returns `Success(null)` if the file does not exist yet in Drive.
     */
    suspend fun downloadAppDataFile(fileName: String): DriveBackupResult<ByteArray?> =
        withContext(Dispatchers.IO) {
            if (!isOnline()) {
                return@withContext DriveBackupResult.Error(
                    "No internet connection. Restore or continue working offline."
                )
            }
            executeWithTokenRetry { token ->
                val targetFile = try {
                    findFileInAppDataInternal(token, fileName)
                } catch (unauth: UnauthorizedDriveException) {
                    return@executeWithTokenRetry HttpCallOutcome.Unauthorized(unauth.message ?: "HTTP 401")
                }
                    ?: return@executeWithTokenRetry HttpCallOutcome.Ok(null)

                val url = "$DRIVE_API_BASE/files/${URLEncoder.encode(targetFile.fileId, "UTF-8")}?alt=media"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val code = conn.responseCode
                if (code == 401) {
                    val body = readResponseBody(conn)
                    return@executeWithTokenRetry HttpCallOutcome.Unauthorized(formatHttpError(code, body))
                }
                if (code !in 200..299) {
                    val body = readResponseBody(conn)
                    return@executeWithTokenRetry HttpCallOutcome.Failure(formatHttpError(code, body))
                }
                val bytes = conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_DOWNLOAD_BYTES) {
                            throw IllegalArgumentException("Cloud file exceeds safe size limit.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                if (fileName == BACKUP_FILE_NAME) {
                    configStorage.setLastDriveFileId(targetFile.fileId)
                }
                HttpCallOutcome.Ok(bytes)
            }
        }

    suspend fun uploadBackupZip(zipBytes: ByteArray): DriveBackupResult<DriveBackupFileInfo> =
        uploadAppDataFile(BACKUP_FILE_NAME, "application/zip", zipBytes)

    suspend fun downloadLatestBackupZip(): DriveBackupResult<ByteArray> {
        return when (val res = downloadAppDataFile(BACKUP_FILE_NAME)) {
            is DriveBackupResult.Success -> {
                val data = res.data
                if (data == null) {
                    DriveBackupResult.Error("No MindFlow backup found in Google Drive appDataFolder yet.")
                } else {
                    DriveBackupResult.Success(data)
                }
            }
            is DriveBackupResult.Error -> res
        }
    }

    private sealed class HttpCallOutcome<out T> {
        data class Ok<T>(val data: T) : HttpCallOutcome<T>()
        data class Unauthorized(val message: String) : HttpCallOutcome<Nothing>()
        data class Failure(val message: String) : HttpCallOutcome<Nothing>()
    }

    private class UnauthorizedDriveException(message: String) : Exception(message)

    private suspend fun <T> executeWithTokenRetry(
        block: (token: String) -> HttpCallOutcome<T>,
    ): DriveBackupResult<T> {
        val firstTokenOutcome = getFreshDriveToken(forceRefresh = false)
        val initialToken = when (firstTokenOutcome) {
            is DriveAuthOutcome.Authorized -> firstTokenOutcome.accessToken
            is DriveAuthOutcome.ResolutionRequired -> {
                return DriveBackupResult.Error(
                    message = "Grant Google Drive (appDataFolder) permission once to enable cloud sync.",
                    needsConfig = true,
                    resolutionIntent = firstTokenOutcome.pendingIntent,
                )
            }
            is DriveAuthOutcome.Error -> {
                return DriveBackupResult.Error(
                    message = firstTokenOutcome.message,
                    needsConfig = firstTokenOutcome.needsConfig,
                )
            }
        }

        return try {
            when (val attempt1 = block(initialToken)) {
                is HttpCallOutcome.Ok -> DriveBackupResult.Success(attempt1.data)
                is HttpCallOutcome.Failure -> DriveBackupResult.Error(attempt1.message)
                is HttpCallOutcome.Unauthorized -> {
                    // Token expired on server — clear & attempt one automatic silent refresh
                    configStorage.clearAccessToken()
                    when (val refreshed = getFreshDriveToken(forceRefresh = true)) {
                        is DriveAuthOutcome.Authorized -> {
                            when (val attempt2 = block(refreshed.accessToken)) {
                                is HttpCallOutcome.Ok -> DriveBackupResult.Success(attempt2.data)
                                is HttpCallOutcome.Failure -> DriveBackupResult.Error(attempt2.message)
                                is HttpCallOutcome.Unauthorized -> DriveBackupResult.Error(
                                    message = attempt2.message,
                                    needsConfig = true,
                                )
                            }
                        }
                        is DriveAuthOutcome.ResolutionRequired -> {
                            DriveBackupResult.Error(
                                message = "Your Google Drive session expired. Please re-authorize Drive access.",
                                needsConfig = true,
                                resolutionIntent = refreshed.pendingIntent,
                            )
                        }
                        is DriveAuthOutcome.Error -> {
                            DriveBackupResult.Error(
                                message = refreshed.message,
                                needsConfig = true,
                            )
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            DriveBackupResult.Error(ex.message ?: "Google Drive request failed.")
        }
    }

    private fun findFileInAppDataInternal(token: String, fileName: String): DriveBackupFileInfo? {
        val escaped = fileName.replace("'", "\\'")
        val query = URLEncoder.encode("name = '$escaped' and trashed = false", "UTF-8")
        val url = "$DRIVE_API_BASE/files?spaces=appDataFolder&q=$query&orderBy=modifiedTime%20desc&pageSize=1&fields=files(id,name,modifiedTime,size)"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $token")
        }
        val code = conn.responseCode
        if (code == 401) {
            throw UnauthorizedDriveException("Google Drive authorization expired (HTTP 401).")
        }
        if (code !in 200..299) return null
        val body = readResponseBody(conn)
        val files = JSONObject(body).optJSONArray("files") ?: return null
        val first = files.optJSONObject(0) ?: return null
        val id = first.optString("id")
        if (id.isBlank()) return null
        return DriveBackupFileInfo(
            fileId = id,
            name = first.optString("name", fileName),
            modifiedTime = first.optString("modifiedTime"),
            sizeBytes = first.optString("size").toLongOrNull() ?: 0L,
        )
    }

    private fun readResponseBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun formatHttpError(code: Int, rawBody: String): String {
        val apiMsg = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return if (code == 401 || code == 403) {
            "Google Drive authorization failed (HTTP $code). ${apiMsg ?: "Verify drive.appdata permission is enabled in Google Cloud Console."}"
        } else {
            "Google Drive error (HTTP $code): ${apiMsg ?: "Request failed."}"
        }
    }

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_FILE_NAME = "mindflow_cloud_backup.zip"
        const val SYNC_MANIFEST_FILE_NAME = "sync_manifest.json"
        private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val TIMEOUT_MS = 60_000
        private const val MAX_DOWNLOAD_BYTES = 128L * 1024L * 1024L
    }
}
