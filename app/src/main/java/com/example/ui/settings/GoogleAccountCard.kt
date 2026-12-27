package com.example.ui.settings

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.network.DriveAuthOutcome
import com.example.data.network.DriveBackupResult
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.security.DriveBackupConfigStorage
import com.example.data.security.OAuthClientIdSource
import com.example.domain.backup.MindFlowSyncEngine
import com.example.domain.backup.SyncOutcome
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleAccountCard(
    configStorage: DriveBackupConfigStorage,
    driveClient: GoogleDriveBackupClient,
    syncEngine: MindFlowSyncEngine,
    parentBusy: Boolean,
    onOpenBackupConfig: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val extras = MindFlowTheme.extras

    val account by configStorage.accountFlow.collectAsStateWithLifecycle()
    val savedClientIdOverride by configStorage.oauthClientIdFlow.collectAsStateWithLifecycle()
    val hasDriveToken by configStorage.hasAccessTokenFlow.collectAsStateWithLifecycle()
    val driveScopeGranted by configStorage.driveScopeGrantedFlow.collectAsStateWithLifecycle()
    val isSyncing by syncEngine.isSyncing.collectAsStateWithLifecycle()
    val lastSyncSummary by configStorage.lastSyncSummaryFlow.collectAsStateWithLifecycle()

    val diagnostics = remember(savedClientIdOverride, account.email, hasDriveToken, driveScopeGranted) {
        driveClient.diagnoseConfiguration()
    }

    var isAuthorizing by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var pendingSyncAfterConsent by remember { mutableStateOf(false) }
    var avatarBitmap by remember(account.photoUrl) { mutableStateOf<Bitmap?>(null) }

    val busy = parentBusy || isAuthorizing || isSyncing

    LaunchedEffect(account.photoUrl) {
        val url = account.photoUrl
        if (url.isBlank() || !url.startsWith("https://")) {
            avatarBitmap = null
            return@LaunchedEffect
        }
        avatarBitmap = fetchGoogleAvatarBitmap(url)
    }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val shouldRetrySync = pendingSyncAfterConsent
        pendingSyncAfterConsent = false
        val outcome = driveClient.handleAuthorizationResult(result.data)
        when (outcome) {
            is DriveBackupResult.Success -> {
                statusNotice = null
                onShowMessage(context.getString(R.string.google_account_drive_granted_toast))
                if (shouldRetrySync) {
                    scope.launch {
                        handleSyncOutcome(
                            outcome = syncEngine.syncNow(silent = false),
                            context = context,
                            onShowMessage = onShowMessage,
                            onErrorNotice = { statusNotice = it },
                            onLaunchResolution = { /* Avoid recursive consent loops */ },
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

    fun launchDriveConsent(retrySyncAfter: Boolean) {
        scope.launch {
            isAuthorizing = true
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
                            onLaunchResolution = { /* Already authorized */ },
                        )
                    }
                }
                is DriveAuthOutcome.ResolutionRequired -> {
                    pendingSyncAfterConsent = retrySyncAfter
                    try {
                        consentLauncher.launch(
                            IntentSenderRequest.Builder(auth.pendingIntent.intentSender).build()
                        )
                    } catch (ex: Exception) {
                        pendingSyncAfterConsent = false
                        val msg = ex.message ?: context.getString(R.string.google_account_consent_launch_failed)
                        statusNotice = msg
                        onShowMessage(msg)
                    }
                }
                is DriveAuthOutcome.Error -> {
                    statusNotice = auth.message
                    onShowMessage(auth.message)
                }
            }
            isAuthorizing = false
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (account.isSignedIn && driveScopeGranted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                extras.subtleBorder
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_account_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Avatar circle (photo with crisp monogram initials fallback)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (account.isSignedIn) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                ) {
                    val bmp = avatarBitmap
                    when {
                        bmp != null -> {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.google_account_avatar_cd),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        account.isSignedIn -> {
                            Text(
                                text = accountInitials(account.displayName, account.email),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = stringResource(R.string.google_account_avatar_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            account.displayName.isNotBlank() -> account.displayName
                            account.email.isNotBlank() -> account.email
                            else -> stringResource(R.string.google_account_title)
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (account.isSignedIn) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                isAuthorizing = true
                                driveClient.signOut()
                                statusNotice = null
                                onShowMessage(context.getString(R.string.drive_backup_signed_out))
                                isAuthorizing = false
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
            }

            // Compact status chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val (oauthText, oauthPositive) = when (diagnostics.oauthClientIdSource) {
                    OAuthClientIdSource.BUILD_CONFIG -> stringResource(R.string.oauth_badge_build_config) to true
                    OAuthClientIdSource.IN_APP -> stringResource(R.string.oauth_badge_in_app) to true
                    OAuthClientIdSource.MISSING -> stringResource(R.string.oauth_badge_missing) to false
                }
                StatusChip(
                    label = oauthText,
                    icon = if (oauthPositive) Icons.Outlined.VerifiedUser else Icons.Outlined.WarningAmber,
                    isPositive = oauthPositive,
                )

                if (account.isSignedIn) {
                    val hasDrive = driveScopeGranted || hasDriveToken
                    StatusChip(
                        label = stringResource(
                            if (hasDrive) R.string.drive_scope_badge_connected else R.string.drive_scope_badge_needed
                        ),
                        icon = if (hasDrive) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                        isPositive = hasDrive,
                    )
                }
            }

            if (lastSyncSummary.isNotBlank() && account.isSignedIn) {
                Text(
                    text = lastSyncSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            statusNotice?.let { notice ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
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

            // Action row
            if (!account.isSignedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val host = activity
                            if (host == null) {
                                statusNotice = context.getString(R.string.drive_backup_no_activity_error)
                                return@Button
                            }
                            scope.launch {
                                isAuthorizing = true
                                statusNotice = null
                                when (val res = driveClient.signInWithGoogle(host)) {
                                    is DriveBackupResult.Success -> {
                                        val label = res.data.displayName.ifBlank { res.data.email }
                                        onShowMessage(
                                            context.getString(R.string.drive_backup_connected_toast, label)
                                        )
                                        isAuthorizing = false
                                        // Smoothly request drive.appdata consent right after sign-in
                                        launchDriveConsent(retrySyncAfter = false)
                                        return@launch
                                    }
                                    is DriveBackupResult.Error -> {
                                        statusNotice = res.message
                                        onShowMessage(res.message)
                                        if (res.needsConfig) onOpenBackupConfig()
                                    }
                                }
                                isAuthorizing = false
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("account_card_signin_button"),
                    ) {
                        if (isAuthorizing) {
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
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!(driveScopeGranted || hasDriveToken)) {
                        Button(
                            onClick = { launchDriveConsent(retrySyncAfter = true) },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("account_card_grant_drive_button"),
                        ) {
                            if (isAuthorizing) {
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
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.google_account_grant_drive),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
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
                                            pendingSyncAfterConsent = true
                                            try {
                                                consentLauncher.launch(
                                                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                                )
                                            } catch (ex: Exception) {
                                                pendingSyncAfterConsent = false
                                                val msg = ex.message
                                                    ?: context.getString(R.string.google_account_consent_launch_failed)
                                                statusNotice = msg
                                                onShowMessage(msg)
                                            }
                                        },
                                    )
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("account_card_sync_now_button"),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isSyncing) R.string.sync_in_progress else R.string.sync_now_action
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenBackupConfig,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("account_card_configure_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.google_account_setup_button),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (diagnostics.sha1Fingerprint.isNotBlank()) {
                HorizontalDivider(color = extras.subtleBorder)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.oauth_sha1_preview, diagnostics.sha1Fingerprint.take(17) + "…"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { copyTextToClipboard(context, "MindFlow SHA-1", diagnostics.sha1Fingerprint, onShowMessage) },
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
                        Text(
                            text = stringResource(R.string.action_copy_sha1),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

internal fun copyTextToClipboard(
    context: Context,
    label: String,
    value: String,
    onShowMessage: (String) -> Unit,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        onShowMessage(context.getString(R.string.oauth_sha1_copied_toast))
    }
}

internal fun handleSyncOutcome(
    outcome: SyncOutcome,
    context: Context,
    onShowMessage: (String) -> Unit,
    onErrorNotice: (String) -> Unit,
    onLaunchResolution: (android.app.PendingIntent) -> Unit,
) {
    when (outcome) {
        is SyncOutcome.Success -> {
            onShowMessage(outcome.summary.statusLine.ifBlank { context.getString(R.string.sync_complete_toast) })
        }
        is SyncOutcome.Error -> {
            val intent = outcome.resolutionIntent
            if (intent != null) {
                onLaunchResolution(intent)
            } else {
                onErrorNotice(outcome.message)
                onShowMessage(outcome.message)
            }
        }
    }
}

private fun accountInitials(displayName: String, email: String): String {
    val source = displayName.trim().ifBlank { email.substringBefore("@") }
    val parts = source.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        parts.isNotEmpty() -> parts[0].take(2).uppercase()
        else -> "M"
    }
}

private suspend fun fetchGoogleAvatarBitmap(urlString: String): Bitmap? = withContext(Dispatchers.IO) {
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
