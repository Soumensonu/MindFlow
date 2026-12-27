package com.example.ui.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.AppReleaseInfo
import com.example.data.network.GitHubUpdateChecker
import kotlinx.coroutines.launch

/**
 * Displays GitHub Release notes, optional APK size, and Download & Install via FileProvider
 * with clean Unknown Sources and browser fallback handling.
 */
@Composable
fun UpdateAvailableDialog(
    release: AppReleaseInfo,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(stringResource(R.string.update_available_title, release.tagName))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = release.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (release.apkSizeBytes > 0L) {
                        Text(
                            text = Formatter.formatShortFileSize(context, release.apkSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = release.releaseNotes.ifBlank { stringResource(R.string.update_no_notes) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                if (isDownloading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.update_downloading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        GitHubUpdateChecker.openUrlInBrowser(context, release.htmlUrl)
                        onDismiss()
                    },
                    enabled = !isDownloading,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.update_open_browser))
                }
                TextButton(onClick = onDismiss, enabled = !isDownloading) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
        confirmButton = {
            val apkUrl = release.apkDownloadUrl
            Button(
                onClick = {
                    if (apkUrl == null) {
                        GitHubUpdateChecker.openUrlInBrowser(context, release.htmlUrl)
                        onDismiss()
                        return@Button
                    }
                    if (!GitHubUpdateChecker.canInstallPackages(context)) {
                        onMessage(context.getString(R.string.update_allow_install_hint))
                        GitHubUpdateChecker.openInstallUnknownAppsSettings(context)
                        return@Button
                    }
                    scope.launch {
                        isDownloading = true
                        errorText = null
                        val result = GitHubUpdateChecker.downloadApkToCache(context, apkUrl, release.tagName)
                        isDownloading = false
                        result
                            .onSuccess { file ->
                                val launched = GitHubUpdateChecker.installApk(context, file)
                                if (!launched) {
                                    GitHubUpdateChecker.openUrlInBrowser(context, release.htmlUrl)
                                }
                                onDismiss()
                            }
                            .onFailure { ex ->
                                errorText = ex.message ?: "Download failed."
                            }
                    }
                },
                enabled = !isDownloading,
                modifier = Modifier.testTag("update_download_install_button"),
            ) {
                Text(
                    stringResource(
                        if (apkUrl != null) R.string.update_download_install
                        else R.string.update_open_browser
                    )
                )
            }
        },
    )
}
