package com.example.ui.settings

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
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
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Consolidated Account & Cloud Sync sub-page combining Google Sign-In/Sign-Out,
 * Drive scope consent, multi-device Sync Now, auto-sync toggles, manual snapshot
 * upload/restore, and OAuth/SHA-1 diagnostics with zero duplicated UI.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountCloudSyncSubPage(
    configStorage: DriveBackupConfigStorage,
    driveClient: GoogleDriveBackupClient,
    backupManager: MindFlowBackupManager,
    syncEngine: MindFlowSyncEngine,
    avatarBitmap: Bitmap?,
    parentBusy: Boolean,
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

    var showSetup by remember { mutableStateOf(!diagnostics.hasOAuthClientId) }
    var clientIdDraft by remember(savedClientId) { mutableStateOf(savedClientId) }
    var tokenDraft by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var pendingRetrySync by remember { mutableStateOf(false) }

    val busy = parentBusy || isWorking || isSyncing
    val driveConnected = driveScopeGranted || hasToken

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

    fun launchDriveScopeAuthorization(retrySyncAfter: Boolean) {
        scope.launch {
            isWorking = true
            statusNotice = null
            when (val auth = driveClient.authorizeDriveScope(silentOnly = false)) {
                is DriveAuthOutcome.Authorized -> {
                    onShowMessage(context.getString(R.string.google_account_drive_granted_toast))
                    if (retrySyncAfter) {
                        handleSyncOutcome(
                            outcome = syncEngine.syncNow(silent = false),
                            context = context,
                            onShowMessage = onShowMessage,
                            onErrorNotice = { statusNotice = it },
                            onLaunchResolution = {},
                        )
                    }
                }
                is DriveAuthOutcome.ResolutionRequired -> {
                    launchConsent(auth.pendingIntent, retrySync = retrySyncAfter)
                }
                is DriveAuthOutcome.Error -> {
                    statusNotice = auth.message
                    onShowMessage(auth.message)
                }
            }
            isWorking = false
        }
    }

    // 1. Unified Google Account Profile Card
    SettingsSectionCard(
        title = stringResource(R.string.settings_account_profile_section),
        icon = Icons.Outlined.PersonOutline,
        trailing = if (account.isSignedIn || hasToken) {
            {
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
                    modifier = Modifier.testTag("account_card_signout_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Logout,
                        contentDescription = stringResource(R.string.drive_backup_sign_out),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.testTag("google_account_card"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (account.isSignedIn) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (account.isSignedIn) 0.42f else 0.14f),
                        shape = CircleShape,
                    ),
            ) {
                when {
                    avatarBitmap != null -> Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.google_account_avatar_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    account.isSignedIn -> Text(
                        text = buildAccountInitials(account.displayName, account.email),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    else -> Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = stringResource(R.string.google_account_avatar_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        account.displayName.isNotBlank() -> account.displayName
                        account.email.isNotBlank() -> account.email
                        hasToken -> stringResource(R.string.drive_backup_token_ready)
                        else -> stringResource(R.string.drive_backup_not_connected)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        account.isSignedIn -> account.email
                        !diagnostics.hasOAuthClientId -> stringResource(R.string.google_account_missing_client_id)
                        !diagnostics.isOnline -> stringResource(R.string.google_account_offline_subtitle)
                        else -> stringResource(R.string.google_account_signed_out_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Status chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val (oauthText, oauthPositive) = when (diagnostics.oauthClientIdSource) {
                OAuthClientIdSource.BUILD_CONFIG -> stringResource(R.string.oauth_badge_build_config) to true
                OAuthClientIdSource.IN_APP -> stringResource(R.string.oauth_badge_in_app) to true
                OAuthClientIdSource.MISSING -> stringResource(R.string.oauth_badge_missing) to false
            }
            AccountStatusChip(
                label = oauthText,
                icon = if (oauthPositive) Icons.Outlined.VerifiedUser else Icons.Outlined.WarningAmber,
                isPositive = oauthPositive,
            )

            if (account.isSignedIn || hasToken) {
                AccountStatusChip(
                    label = stringResource(
                        if (driveConnected) R.string.drive_scope_badge_connected else R.string.drive_scope_badge_needed
                    ),
                    icon = if (driveConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                    isPositive = driveConnected,
                )
            }
        }

        // Account primary action button (Sign In or Grant Drive)
        if (!account.isSignedIn) {
            Button(
                onClick = {
                    val host = activity
                    if (host == null) {
                        statusNotice = context.getString(R.string.drive_backup_no_activity_error)
                        return@Button
                    }
                    scope.launch {
                        isWorking = true
                        statusNotice = null
                        when (val res = driveClient.signInWithGoogle(host)) {
                            is DriveBackupResult.Success -> {
                                val label = res.data.displayName.ifBlank { res.data.email }
                                onShowMessage(
                                    context.getString(R.string.drive_backup_connected_toast, label)
                                )
                                isWorking = false
                                launchDriveScopeAuthorization(retrySyncAfter = false)
                                return@launch
                            }
                            is DriveBackupResult.Error -> {
                                statusNotice = res.message
                                onShowMessage(res.message)
                                if (res.needsConfig) showSetup = true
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
                    .testTag("account_card_signin_button"),
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.drive_backup_sign_in))
            }
        } else if (!driveConnected) {
            Button(
                onClick = { launchDriveScopeAuthorization(retrySyncAfter = true) },
                enabled = !busy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("account_card_grant_drive_button"),
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.google_account_grant_drive))
            }
        }

        statusNotice?.let { notice ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(11.dp),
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
    }

    // 2. Consolidated Cloud Sync & Drive Backup Controls
    SettingsSectionCard(
        title = stringResource(R.string.settings_account_sync_section),
        icon = Icons.Outlined.CloudQueue,
    ) {
        Text(
            text = stringResource(R.string.drive_backup_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val syncText = if (lastSyncMs > 0L) {
            val formatted = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
                .format(Date(lastSyncMs))
            stringResource(R.string.drive_backup_last_synced, formatted)
        } else {
            stringResource(R.string.drive_backup_never_synced)
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = syncText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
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
        }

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

        HorizontalDivider(color = extras.subtleBorder)

        // Auto-sync toggles
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                ) {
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                ) {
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

        HorizontalDivider(color = extras.subtleBorder)

        // Manual Snapshot Upload / Restore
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    // 3. OAuth Setup & SHA-1 Diagnostics Card (expandable, zero duplication)
    SettingsSectionCard(
        title = stringResource(R.string.settings_account_oauth_section),
        icon = Icons.Outlined.Settings,
        trailing = {
            TextButton(
                onClick = { showSetup = !showSetup },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("drive_backup_setup_toggle"),
            ) {
                Text(
                    text = stringResource(
                        if (showSetup) R.string.action_close else R.string.google_account_setup_button
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    ) {
        if (!showSetup) {
            Text(
                text = stringResource(R.string.settings_account_oauth_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (diagnostics.sha1Fingerprint.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.oauth_sha1_preview, diagnostics.sha1Fingerprint.take(17) + "…"),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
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
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("account_card_copy_sha1_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_copy_sha1))
                    }
                }
            }
        }

        AnimatedVisibility(visible = showSetup) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.drive_backup_setup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                                    if (driveConnected) R.string.drive_scope_badge_connected
                                    else R.string.drive_scope_badge_needed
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
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("account_card_copy_sha1_button"),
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
        }
    }
}

@Composable
private fun AccountStatusChip(
    label: String,
    icon: ImageVector,
    isPositive: Boolean,
) {
    val bg = if (isPositive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    }
    val fg = if (isPositive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal suspend fun loadGoogleAccountAvatarBitmap(urlString: String): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
        }
        if (conn.responseCode !in 200..299) return@withContext null
        val bytes = conn.inputStream.use { input ->
            val data = input.readBytes()
            if (data.size > 2 * 1024 * 1024) return@withContext null
            data
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
