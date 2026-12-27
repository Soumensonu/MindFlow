package com.example.ui.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.network.DriveAuthOutcome
import com.example.data.network.DriveBackupResult
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.security.DriveBackupConfigStorage
import com.example.data.security.OAuthClientIdSource
import com.example.domain.backup.BackupPreview
import com.example.domain.backup.MindFlowBackupManager
import com.example.domain.backup.MindFlowSyncEngine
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
    syncEngine: MindFlowSyncEngine,
    parentBusy: Boolean,
    expandSetupSignal: Int = 0,
    onBackupDownloaded: (BackupPreview) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val extras = MindFlowTheme.extras

    val account by configStorage.accountFlow.collectAsStateWithLifecycle()
    val savedClientId by configStorage.oauthClientIdFlow.collectAsStateWithLifecycle()
    val lastSyncMs by configStorage.lastSyncMsFlow.collectAsStateWithLifecycle()
    val lastSyncSummary by configStorage.lastSyncSummaryFlow.collectAsStateWithLifecycle()
    val hasToken by configStorage.hasAccessTokenFlow.collectAsStateWithLifecycle()
    val driveScopeGranted by configStorage.driveScopeGrantedFlow.collectAsStateWithLifecycle()
    val autoSyncOnLaunch by configStorage.autoSyncOnLaunchFlow.collectAsStateWithLifecycle()
    val autoSyncAfterEdits by configStorage.autoSyncAfterEditsFlow.collectAsStateWithLifecycle()
    val isSyncing by syncEngine.isSyncing.collectAsStateWithLifecycle()

    val diagnostics = remember(savedClientId, account.email, hasToken, driveScopeGranted) {
        driveClient.diagnoseConfiguration()
    }

    var showSetup by remember { mutableStateOf(false) }
    var clientIdDraft by remember(savedClientId) { mutableStateOf(savedClientId) }
    var tokenDraft by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var pendingRetrySync by remember { mutableStateOf(false) }

    LaunchedEffect(expandSetupSignal) {
        if (expandSetupSignal > 0) showSetup = true
    }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val retrySync = pendingRetrySync
        pendingRetrySync = false
        when (val outcome = driveClient.handleAuthorizationResult(result.data)) {
            is DriveBackupResult.Success -> {
                statusNotice = null
                onShowMessage(context.getString(R.string.google_account_drive_granted_toast))
                if (retrySync) {
                    scope.launch {
                        handleSyncOutcome(
                            outcome = syncEngine.syncNow(silent = false),
                            context = context,
                            onShowMessage = onShowMessage,
                            onErrorNotice = { statusNotice = it },
                            onLaunchResolution = {},
                        )
                    }
                }
            }
            is DriveBackupResult.Error -> {
                statusNotice = outcome.message
                onShowMessage(outcome.message)
            }
        }
    }

    val busy = parentBusy || isWorking || isSyncing

    fun launchConsent(pendingIntent: android.app.PendingIntent, retrySync: Boolean) {
        pendingRetrySync = retrySync
        try {
            consentLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } catch (ex: Exception) {
            pendingRetrySync = false
            val msg = ex.message ?: context.getString(R.string.google_account_consent_launch_failed)
            statusNotice = msg
            onShowMessage(msg)
        }
    }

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
                        imageVector = if (driveScopeGranted || hasToken) Icons.Outlined.VerifiedUser else Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = if (account.isSignedIn || hasToken) {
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
                                account.email.isNotBlank() -> account.email
                                hasToken -> stringResource(R.string.drive_backup_token_ready)
                                else -> stringResource(R.string.drive_backup_not_connected)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                        if (lastSyncSummary.isNotBlank()) {
                            Text(
                                text = lastSyncSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (account.isSignedIn || hasToken) {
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

            // Primary multi-device Sync Now button
            Button(
                onClick = {
                    scope.launch {
                        statusNotice = null
                        handleSyncOutcome(
                            outcome = syncEngine.syncNow(silent = false),
                            context = context,
                            onShowMessage = onShowMessage,
                            onErrorNotice = { statusNotice = it },
                            onLaunchResolution = { pendingIntent ->
                                launchConsent(pendingIntent, retrySync = true)
                            },
                        )
                    }
                },
                enabled = !busy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("drive_backup_sync_now_button"),
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sync_in_progress))
                } else {
                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sync_now_action))
                }
            }

            // Auto-sync toggles
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.sync_auto_launch_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.sync_auto_launch_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoSyncOnLaunch,
                        onCheckedChange = { configStorage.setAutoSyncOnLaunchEnabled(it) },
                        modifier = Modifier.testTag("sync_auto_launch_switch"),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.sync_auto_edits_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.sync_auto_edits_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoSyncAfterEdits,
                        onCheckedChange = { configStorage.setAutoSyncAfterEditsEnabled(it) },
                        modifier = Modifier.testTag("sync_auto_edits_switch"),
                    )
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

            // Optional OAuth setup & diagnostics drawer
            if (showSetup) {
                HorizontalDivider(color = extras.subtleBorder)
                Text(
                    text = stringResource(R.string.drive_backup_setup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Diagnostics summary box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.sync_diagnostics_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val sourceLabel = when (diagnostics.oauthClientIdSource) {
                            OAuthClientIdSource.BUILD_CONFIG -> stringResource(R.string.oauth_badge_build_config)
                            OAuthClientIdSource.IN_APP -> stringResource(R.string.oauth_badge_in_app)
                            OAuthClientIdSource.MISSING -> stringResource(R.string.oauth_badge_missing)
                        }
                        Text(
                            text = stringResource(R.string.sync_diagnostics_source, sourceLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.sync_diagnostics_package, diagnostics.packageName),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.sync_diagnostics_drive_scope,
                                stringResource(
                                    if (driveScopeGranted || hasToken) {
                                        R.string.drive_scope_badge_connected
                                    } else {
                                        R.string.drive_scope_badge_needed
                                    }
                                ),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (diagnostics.sha1Fingerprint.isNotBlank()) {
                            Text(
                                text = diagnostics.sha1Fingerprint,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            TextButton(
                                onClick = {
                                    copyTextToClipboard(
                                        context = context,
                                        label = "MindFlow SHA-1",
                                        value = diagnostics.sha1Fingerprint,
                                        onShowMessage = onShowMessage,
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_copy_sha1))
                            }
                        }
                    }
                }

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

            // Secondary actions: manual Sign In / Grant Drive / Snapshot Upload / Snapshot Restore
            if (!account.isSignedIn) {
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
                                    val label = result.data.displayName.ifBlank { result.data.email }
                                    onShowMessage(
                                        context.getString(R.string.drive_backup_connected_toast, label)
                                    )
                                    when (val auth = driveClient.authorizeDriveScope(silentOnly = false)) {
                                        is DriveAuthOutcome.Authorized -> {
                                            onShowMessage(context.getString(R.string.google_account_drive_granted_toast))
                                        }
                                        is DriveAuthOutcome.ResolutionRequired -> {
                                            launchConsent(auth.pendingIntent, retrySync = false)
                                        }
                                        is DriveAuthOutcome.Error -> {
                                            statusNotice = auth.message
                                        }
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
                OutlinedButton(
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
                                        val intent = result.resolutionIntent
                                        if (intent != null) {
                                            launchConsent(intent, retrySync = false)
                                        } else {
                                            statusNotice = result.message
                                            if (result.needsConfig) showSetup = true
                                            onShowMessage(result.message)
                                        }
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
                                    val intent = result.resolutionIntent
                                    if (intent != null) {
                                        launchConsent(intent, retrySync = false)
                                    } else {
                                        statusNotice = result.message
                                        if (result.needsConfig) showSetup = true
                                        onShowMessage(result.message)
                                    }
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
