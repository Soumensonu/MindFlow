package com.example.ui.settings

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.network.DriveBackupResult
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.security.DriveBackupConfigStorage
import com.example.domain.backup.BackupPreview
import com.example.domain.backup.MindFlowBackupManager
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleDriveBackupSection(
    configStorage: DriveBackupConfigStorage,
    driveClient: GoogleDriveBackupClient,
    backupManager: MindFlowBackupManager,
    parentBusy: Boolean,
    onBackupDownloaded: (BackupPreview) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val extras = MindFlowTheme.extras

    val connectedEmail by configStorage.connectedEmailFlow.collectAsStateWithLifecycle()
    val savedClientId by configStorage.oauthClientIdFlow.collectAsStateWithLifecycle()
    val lastSyncMs by configStorage.lastSyncMsFlow.collectAsStateWithLifecycle()
    val hasToken by configStorage.hasAccessTokenFlow.collectAsStateWithLifecycle()

    var showSetup by remember { mutableStateOf(false) }
    var clientIdDraft by remember(savedClientId) { mutableStateOf(savedClientId) }
    var tokenDraft by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val busy = parentBusy || isWorking

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.subtleBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.drive_backup_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = { showSetup = !showSetup },
                    modifier = Modifier.testTag("drive_backup_setup_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.drive_backup_configure_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = stringResource(R.string.drive_backup_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Account & sync status banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = if (connectedEmail.isNotBlank() || hasToken) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                connectedEmail.isNotBlank() -> connectedEmail
                                hasToken -> stringResource(R.string.drive_backup_token_ready)
                                else -> stringResource(R.string.drive_backup_not_connected)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val syncText = if (lastSyncMs > 0L) {
                            val formatted = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
                                .format(Date(lastSyncMs))
                            stringResource(R.string.drive_backup_last_synced, formatted)
                        } else {
                            stringResource(R.string.drive_backup_never_synced)
                        }
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (connectedEmail.isNotBlank() || hasToken) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    isWorking = true
                                    driveClient.signOut()
                                    statusNotice = null
                                    onShowMessage(context.getString(R.string.drive_backup_signed_out))
                                    isWorking = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.testTag("drive_backup_signout_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Logout,
                                contentDescription = stringResource(R.string.drive_backup_sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Friendly setup/error notice if any
            statusNotice?.let { notice ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // Optional OAuth setup drawer
            if (showSetup) {
                HorizontalDivider(color = extras.subtleBorder)
                Text(
                    text = stringResource(R.string.drive_backup_setup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = clientIdDraft,
                    onValueChange = { clientIdDraft = it },
                    label = { Text(stringResource(R.string.drive_backup_client_id_label)) },
                    placeholder = { Text("123456-abc.apps.googleusercontent.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_backup_client_id_input"),
                )
                OutlinedTextField(
                    value = tokenDraft,
                    onValueChange = { tokenDraft = it },
                    label = { Text(stringResource(R.string.drive_backup_token_label)) },
                    placeholder = { Text(stringResource(R.string.drive_backup_token_placeholder)) },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_key_visibility),
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_backup_token_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            configStorage.setOAuthClientId(clientIdDraft)
                            if (tokenDraft.trim().isNotEmpty()) {
                                configStorage.setAccessToken(tokenDraft)
                                tokenDraft = ""
                            }
                            statusNotice = null
                            onShowMessage(context.getString(R.string.drive_backup_config_saved))
                        },
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("drive_backup_save_config"),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                    if (hasToken) {
                        OutlinedButton(
                            onClick = {
                                configStorage.clearAccessToken()
                                tokenDraft = ""
                                onShowMessage(context.getString(R.string.drive_backup_token_cleared))
                            },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_clear_key))
                        }
                    }
                }
            }

            // Primary actions
            if (connectedEmail.isBlank()) {
                OutlinedButton(
                    onClick = {
                        val hostActivity = activity
                        if (hostActivity == null) {
                            statusNotice = context.getString(R.string.drive_backup_no_activity_error)
                            return@OutlinedButton
                        }
                        scope.launch {
                            isWorking = true
                            statusNotice = null
                            when (val result = driveClient.signInWithGoogle(hostActivity)) {
                                is DriveBackupResult.Success -> {
                                    onShowMessage(
                                        context.getString(R.string.drive_backup_connected_toast, result.data)
                                    )
                                }
                                is DriveBackupResult.Error -> {
                                    statusNotice = result.message
                                    if (result.needsConfig) showSetup = true
                                    onShowMessage(result.message)
                                }
                            }
                            isWorking = false
                        }
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("drive_backup_signin_button"),
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.drive_backup_sign_in))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            isWorking = true
                            statusNotice = null
                            try {
                                val bytes = withContext(Dispatchers.IO) {
                                    ByteArrayOutputStream().use { out ->
                                        backupManager.writeBackupZip(out)
                                        out.toByteArray()
                                    }
                                }
                                when (val result = driveClient.uploadBackupZip(bytes)) {
                                    is DriveBackupResult.Success -> {
                                        onShowMessage(context.getString(R.string.drive_backup_upload_success))
                                    }
                                    is DriveBackupResult.Error -> {
                                        statusNotice = result.message
                                        if (result.needsConfig) showSetup = true
                                        onShowMessage(result.message)
                                    }
                                }
                            } catch (ex: Exception) {
                                val msg = ex.message ?: context.getString(R.string.drive_backup_upload_failed)
                                statusNotice = msg
                                onShowMessage(msg)
                            } finally {
                                isWorking = false
                            }
                        }
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("drive_backup_upload_button"),
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.drive_backup_upload_now),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isWorking = true
                            statusNotice = null
                            when (val result = driveClient.downloadLatestBackupZip()) {
                                is DriveBackupResult.Success -> {
                                    val previewResult = backupManager.inspectBackupZip(
                                        ByteArrayInputStream(result.data)
                                    )
                                    previewResult
                                        .onSuccess { preview -> onBackupDownloaded(preview) }
                                        .onFailure { err ->
                                            val msg = err.message ?: context.getString(R.string.drive_backup_invalid_archive)
                                            statusNotice = msg
                                            onShowMessage(msg)
                                        }
                                }
                                is DriveBackupResult.Error -> {
                                    statusNotice = result.message
                                    if (result.needsConfig) showSetup = true
                                    onShowMessage(result.message)
                                }
                            }
                            isWorking = false
                        }
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("drive_backup_restore_button"),
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.drive_backup_restore_now),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (!showSetup) {
                TextButton(
                    onClick = { showSetup = true },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.drive_backup_configure_link),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
