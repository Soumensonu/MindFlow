package com.example.data.network

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.security.DriveBackupConfigStorage
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

sealed class DriveBackupResult<out T> {
    data class Success<T>(val data: T) : DriveBackupResult<T>()
    data class Error(val message: String, val needsConfig: Boolean = false) : DriveBackupResult<Nothing>()
}

data class DriveBackupFileInfo(
    val fileId: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long,
)

/**
 * Optional Google Drive cloud backup & restore client targeting the private
 * `appDataFolder` scope (`drive.appdata`).
 *
 * Uses Jetpack Credential Manager for Google Sign-In and Drive REST v3 APIs over HTTPS
 * with 60-second timeouts. Every failure mode (missing OAuth Client ID / SHA-1, offline,
 * canceled sign-in, missing Drive scope token) returns a friendly non-crashing error so
 * MindFlow's local offline ZIP/JSON backup always remains 100% functional.
 */
class GoogleDriveBackupClient(
    private val context: Context,
    private val configStorage: DriveBackupConfigStorage,
) {
    private val credentialManager by lazy { CredentialManager.create(context) }

    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Initiates Google Sign-In via Credential Manager using the user-supplied OAuth Web Client ID.
     * Gracefully reports missing configuration (Client ID / SHA-1) without throwing.
     */
    suspend fun signInWithGoogle(activity: Activity): DriveBackupResult<String> {
        val clientId = configStorage.getOAuthClientId()
        if (clientId.isBlank()) {
            return DriveBackupResult.Error(
                message = "Enter your Google Cloud OAuth 2.0 Web Client ID first, or continue using local offline ZIP backup.",
                needsConfig = true,
            )
        }
        if (!isOnline()) {
            return DriveBackupResult.Error(
                message = "No internet connection. Google Drive sign-in requires network access.",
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
                val email = googleCred.id.ifBlank { googleCred.displayName.orEmpty() }
                configStorage.setConnectedEmail(email)
                DriveBackupResult.Success(email)
            } else {
                DriveBackupResult.Error("Unexpected credential type returned by Google Sign-In.")
            }
        } catch (_: GetCredentialCancellationException) {
            DriveBackupResult.Error("Google Sign-In was canceled.")
        } catch (_: NoCredentialException) {
            DriveBackupResult.Error(
                message = "No Google account available or OAuth Client ID / SHA-1 fingerprint is not registered in Google Cloud Console.",
                needsConfig = true,
            )
        } catch (ex: GoogleIdTokenParsingException) {
            DriveBackupResult.Error("Could not verify Google account token: ${ex.message ?: "invalid format"}")
        } catch (ex: GetCredentialException) {
            DriveBackupResult.Error(
                message = ex.errorMessage?.toString()
                    ?: ex.message
                    ?: "Google Sign-In failed. Check your OAuth Client ID and SHA-1 fingerprint.",
                needsConfig = true,
            )
        } catch (ex: Exception) {
            DriveBackupResult.Error(ex.message ?: "Google Sign-In is unavailable on this device.")
        }
    }

    suspend fun signOut() {
        configStorage.disconnect()
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    /**
     * Uploads or updates `mindflow_cloud_backup.zip` inside the user's private Drive `appDataFolder`.
     * Requires a valid OAuth bearer token authorized with the `drive.appdata` scope.
     */
    suspend fun uploadBackupZip(zipBytes: ByteArray): DriveBackupResult<DriveBackupFileInfo> =
        withContext(Dispatchers.IO) {
            if (!isOnline()) {
                return@withContext DriveBackupResult.Error(
                    "No internet connection. Local offline ZIP backup is still available."
                )
            }
            val token = configStorage.getAccessToken()
            if (token.isBlank()) {
                return@withContext DriveBackupResult.Error(
                    message = "Google Drive authorization token required (scope: drive.appdata). Sign in and add a Drive OAuth token, or use local ZIP backup.",
                    needsConfig = true,
                )
            }

            try {
                val existingFile = findExistingBackupFileInternal(token)
                val boundary = "MindFlowBoundary${UUID.randomUUID().toString().replace("-", "")}"
                val metadataJson = JSONObject().apply {
                    put("name", BACKUP_FILE_NAME)
                    put("mimeType", "application/zip")
                    if (existingFile == null) {
                        put("parents", org.json.JSONArray().put("appDataFolder"))
                    }
                }.toString()

                val endpoint = if (existingFile != null) {
                    "$DRIVE_UPLOAD_BASE/files/${URLEncoder.encode(existingFile.fileId, "UTF-8")}?uploadType=multipart&fields=id,name,modifiedTime,size"
                } else {
                    "$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id,name,modifiedTime,size"
                }
                val method = if (existingFile != null) "PATCH" else "POST"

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
                    out.writeBytes("Content-Type: application/zip\r\n\r\n")
                    out.write(zipBytes)
                    out.writeBytes("\r\n--$boundary--\r\n")
                    out.flush()
                }

                val code = conn.responseCode
                val body = readResponseBody(conn)
                if (code !in 200..299) {
                    return@withContext DriveBackupResult.Error(formatHttpError(code, body))
                }

                val json = JSONObject(body)
                val info = DriveBackupFileInfo(
                    fileId = json.optString("id"),
                    name = json.optString("name", BACKUP_FILE_NAME),
                    modifiedTime = json.optString("modifiedTime"),
                    sizeBytes = json.optString("size").toLongOrNull() ?: zipBytes.size.toLong(),
                )
                configStorage.setLastDriveFileId(info.fileId)
                configStorage.setLastSyncMs(System.currentTimeMillis())
                DriveBackupResult.Success(info)
            } catch (ex: Exception) {
                DriveBackupResult.Error(ex.message ?: "Google Drive upload failed.")
            }
        }

    /**
     * Downloads the latest MindFlow backup ZIP from the user's private Drive `appDataFolder`.
     */
    suspend fun downloadLatestBackupZip(): DriveBackupResult<ByteArray> =
        withContext(Dispatchers.IO) {
            if (!isOnline()) {
                return@withContext DriveBackupResult.Error(
                    "No internet connection. Restore from a local ZIP file instead."
                )
            }
            val token = configStorage.getAccessToken()
            if (token.isBlank()) {
                return@withContext DriveBackupResult.Error(
                    message = "Google Drive authorization token required (scope: drive.appdata). Sign in and add a Drive OAuth token, or restore a local ZIP backup.",
                    needsConfig = true,
                )
            }

            try {
                val targetFile = findExistingBackupFileInternal(token)
                    ?: return@withContext DriveBackupResult.Error(
                        "No MindFlow backup found in Google Drive appDataFolder yet."
                    )

                val url = "$DRIVE_API_BASE/files/${URLEncoder.encode(targetFile.fileId, "UTF-8")}?alt=media"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val body = readResponseBody(conn)
                    return@withContext DriveBackupResult.Error(formatHttpError(code, body))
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
                            throw IllegalArgumentException("Cloud backup exceeds safe size limit.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                configStorage.setLastDriveFileId(targetFile.fileId)
                DriveBackupResult.Success(bytes)
            } catch (ex: Exception) {
                DriveBackupResult.Error(ex.message ?: "Could not download backup from Google Drive.")
            }
        }

    private fun findExistingBackupFileInternal(token: String): DriveBackupFileInfo? {
        val query = URLEncoder.encode("name = '$BACKUP_FILE_NAME' and trashed = false", "UTF-8")
        val url = "$DRIVE_API_BASE/files?spaces=appDataFolder&q=$query&orderBy=modifiedTime%20desc&pageSize=1&fields=files(id,name,modifiedTime,size)"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $token")
        }
        if (conn.responseCode !in 200..299) return null
        val body = readResponseBody(conn)
        val files = JSONObject(body).optJSONArray("files") ?: return null
        val first = files.optJSONObject(0) ?: return null
        val id = first.optString("id")
        if (id.isBlank()) return null
        return DriveBackupFileInfo(
            fileId = id,
            name = first.optString("name", BACKUP_FILE_NAME),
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
            "Google Drive authorization failed (HTTP $code). ${apiMsg ?: "Verify your drive.appdata OAuth token is valid and not expired."}"
        } else {
            "Google Drive error (HTTP $code): ${apiMsg ?: "Request failed."}"
        }
    }

    companion object {
        const val BACKUP_FILE_NAME = "mindflow_cloud_backup.zip"
        private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val TIMEOUT_MS = 60_000
        private const val MAX_DOWNLOAD_BYTES = 128L * 1024L * 1024L
    }
}
