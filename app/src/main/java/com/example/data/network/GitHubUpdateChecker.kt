package com.example.data.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val tagName: String,
    val cleanVersion: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val isNewerThanCurrent: Boolean,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Error(val message: String, val isOffline: Boolean = false) : UpdateCheckResult
}

/**
 * Checks GitHub Releases (`Soumensonu/MindFlow`) using semantic version comparison,
 * downloads release APKs safely into cacheDir/mindflow_updates/, and installs via FileProvider
 * with clean browser and Unknown Sources fallback handling.
 */
object GitHubUpdateChecker {

    private const val RELEASES_LATEST_URL = "https://api.github.com/repos/Soumensonu/MindFlow/releases/latest"
    private const val UPDATES_SUBDIR = "mindflow_updates"
    const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    suspend fun checkLatestRelease(
        context: Context,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (!NetworkStatusHelper.isOnline(context)) {
            return@withContext UpdateCheckResult.Error(
                message = "No internet connection. Updates can be checked when online.",
                isOffline = true,
            )
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASES_LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MindFlow-Android/$currentVersionName")
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code == 404) {
                return@withContext UpdateCheckResult.UpToDate(currentVersionName)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub update check failed (HTTP $code).")
            }

            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            if (tag.isEmpty()) {
                return@withContext UpdateCheckResult.UpToDate(currentVersionName)
            }

            val cleanRemote = normalizeVersion(tag)
            val isNewer = compareSemVer(cleanRemote, normalizeVersion(currentVersionName)) > 0

            var apkUrl: String? = null
            var apkSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        val candidate = asset.optString("browser_download_url", "")
                        if (isSafeHttpsUrl(candidate)) {
                            apkUrl = candidate
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }
            }

            val rawHtmlUrl = json.optString("html_url", "https://github.com/Soumensonu/MindFlow/releases")
            val safeHtmlUrl = if (isSafeHttpsUrl(rawHtmlUrl)) rawHtmlUrl
            else "https://github.com/Soumensonu/MindFlow/releases"

            val info = AppReleaseInfo(
                tagName = tag,
                cleanVersion = cleanRemote,
                title = json.optString("name", tag).ifBlank { tag },
                releaseNotes = json.optString("body", "").trim(),
                htmlUrl = safeHtmlUrl,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize,
                isNewerThanCurrent = isNewer,
            )

            if (isNewer) {
                UpdateCheckResult.UpdateAvailable(info)
            } else {
                UpdateCheckResult.UpToDate(currentVersionName)
            }
        } catch (ex: Exception) {
            UpdateCheckResult.Error(ex.message ?: "Could not check for updates.")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApkToCache(
        context: Context,
        apkUrl: String,
        versionTag: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isSafeHttpsUrl(apkUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Unsupported download URL."))
        }
        var connection: HttpURLConnection? = null
        try {
            val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
            // Keep only the latest downloaded APK to conserve cache space
            updatesDir.listFiles()?.forEach { it.delete() }
            val safeName = "mindflow_${versionTag.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk"
            val targetFile = File(updatesDir, safeName)

            connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "MindFlow-Android/${BuildConfig.VERSION_NAME}")
            }

            if (connection.responseCode !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Download failed (HTTP ${connection.responseCode}).")
                )
            }

            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
            Result.success(targetFile)
        } catch (ex: Exception) {
            Result.failure(ex)
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openUrlInBrowser(context: Context, url: String) {
        if (!isSafeHttpsUrl(url)) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private fun isSafeHttpsUrl(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        return parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
    }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

    /** Returns >0 if [a] > [b], 0 if equal, <0 if [a] < [b]. */
    fun compareSemVer(a: String, b: String): Int {
        val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size, 3)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
