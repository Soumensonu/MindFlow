package com.example.ui.settings

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.NodeShape
import com.example.data.media.ImageAttachmentStorage
import com.example.data.network.AppReleaseInfo
import com.example.data.network.GeminiApiClient
import com.example.data.network.GeminiModelInfo
import com.example.data.network.GeminiResult
import com.example.data.network.GitHubUpdateChecker
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.network.UpdateCheckResult
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.MindFlowSettings
import com.example.data.preferences.ThemeMode
import com.example.data.repository.MindFlowRepository
import com.example.data.security.AiConfigStorage
import com.example.data.security.AppLockManager
import com.example.data.security.DriveBackupConfigStorage
import com.example.domain.backup.BackupPreview
import com.example.domain.backup.BackupRestoreMode
import com.example.domain.backup.MindFlowBackupManager
import com.example.domain.backup.MindFlowSyncEngine
import com.example.domain.layout.MapLayoutType
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.security.SetupPinDialog
import com.example.ui.theme.GlassAmber
import com.example.ui.theme.GlassAmberLight
import com.example.ui.theme.GlassBlue
import com.example.ui.theme.GlassBlueLight
import com.example.ui.theme.GlassEmerald
import com.example.ui.theme.GlassEmeraldLight
import com.example.ui.theme.GlassSlate
import com.example.ui.theme.GlassSlateLight
import com.example.ui.theme.GlassTeal
import com.example.ui.theme.GlassTealLight
import com.example.ui.theme.GlassViolet
import com.example.ui.theme.MindFlowTheme
import com.example.widget.MindFlowWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: MindFlowRepository,
    imageStorage: ImageAttachmentStorage,
    backupManager: MindFlowBackupManager,
    appLockManager: AppLockManager,
    aiConfigStorage: AiConfigStorage,
    geminiClient: GeminiApiClient,
    driveBackupConfigStorage: DriveBackupConfigStorage,
    driveBackupClient: GoogleDriveBackupClient,
    syncEngine: MindFlowSyncEngine,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val extras = MindFlowTheme.extras

    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = MindFlowSettings())
    val lockEnabled by appLockManager.lockEnabledFlow.collectAsStateWithLifecycle()
    val biometricEnabled by appLockManager.biometricEnabledFlow.collectAsStateWithLifecycle()
    val hasApiKey by aiConfigStorage.hasApiKeyFlow.collectAsStateWithLifecycle()
    val savedModel by aiConfigStorage.modelFlow.collectAsStateWithLifecycle()
    val canBiometrics = remember { appLockManager.canUseBiometrics() }

    // Cloud account & sync flows for the mini-header and live hub subtitles
    val account by driveBackupConfigStorage.accountFlow.collectAsStateWithLifecycle()
    val savedClientId by driveBackupConfigStorage.oauthClientIdFlow.collectAsStateWithLifecycle()
    val hasAccessToken by driveBackupConfigStorage.hasAccessTokenFlow.collectAsStateWithLifecycle()
    val driveScopeGranted by driveBackupConfigStorage.driveScopeGrantedFlow.collectAsStateWithLifecycle()
    val autoSyncOnLaunch by driveBackupConfigStorage.autoSyncOnLaunchFlow.collectAsStateWithLifecycle()
    val autoSyncAfterEdits by driveBackupConfigStorage.autoSyncAfterEditsFlow.collectAsStateWithLifecycle()
    val lastSyncMs by driveBackupConfigStorage.lastSyncMsFlow.collectAsStateWithLifecycle()
    val isSyncing by syncEngine.isSyncing.collectAsStateWithLifecycle()

    val diagnostics = remember(savedClientId, account.email, hasAccessToken, driveScopeGranted) {
        driveBackupClient.diagnoseConfiguration()
    }

    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(account.photoUrl) {
        val url = account.photoUrl.trim()
        avatarBitmap = if (url.startsWith("https://")) {
            loadGoogleAccountAvatarBitmap(url)
        } else {
            null
        }
    }

    var activePage by rememberSaveable { mutableStateOf(SettingsPage.HUB) }
    BackHandler(enabled = activePage != SettingsPage.HUB) {
        activePage = SettingsPage.HUB
    }

    var storageStats by remember { mutableStateOf(ImageAttachmentStorage.ImageStorageStats(0, 0L)) }
    var isBusy by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var confirmReplaceAll by remember { mutableStateOf(false) }

    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var modelDraft by remember(savedModel) { mutableStateOf(savedModel) }
    var availableModels by remember { mutableStateOf<List<GeminiModelInfo>>(emptyList()) }
    var loadingModels by remember { mutableStateOf(false) }
    var modelsMenuExpanded by remember { mutableStateOf(false) }
    var modelsLoadError by remember { mutableStateOf<String?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

    suspend fun refreshStorageStats() {
        storageStats = imageStorage.getStorageStats()
    }

    LaunchedEffect(Unit) {
        refreshStorageStats()
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val summary = withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        backupManager.writeBackupZip(stream)
                    }
                }
                if (summary != null) {
                    onShowMessage(
                        "Backup saved: ${summary.mapCount} maps, ${summary.folderCount} folders, ${summary.imageCount} photos."
                    )
                } else {
                    onShowMessage("Could not open backup destination.")
                }
            } catch (ex: Exception) {
                onShowMessage(ex.message ?: "Backup failed.")
            } finally {
                isBusy = false
            }
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val result = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        backupManager.inspectBackupZip(stream)
                    } ?: Result.failure(IllegalArgumentException("Could not open selected backup file."))
                }
                result
                    .onSuccess { preview -> pendingRestorePreview = preview }
                    .onFailure { err -> onShowMessage(err.message ?: "Invalid backup archive.") }
            } finally {
                isBusy = false
            }
        }
    }

    // Live subtitles for the 6 Hub category cards
    val themeLabel = when (settings.themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
    }
    val shapeLabel = when (settings.defaultNodeShape) {
        NodeShape.ROUNDED -> stringResource(R.string.shape_rounded)
        NodeShape.PILL -> stringResource(R.string.shape_pill)
        NodeShape.RECTANGLE -> stringResource(R.string.shape_rectangle)
        NodeShape.UNDERLINE_LEAF -> stringResource(R.string.shape_underline_leaf)
        NodeShape.CIRCLE -> stringResource(R.string.shape_circle)
        NodeShape.HEXAGON -> stringResource(R.string.shape_hexagon)
    }
    val accountSubtitle = if (account.isSignedIn) {
        val syncTail = if (lastSyncMs > 0L) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastSyncMs))
        } else {
            stringResource(
                if (autoSyncOnLaunch || autoSyncAfterEdits) {
                    R.string.settings_hub_auto_sync_on
                } else {
                    R.string.settings_hub_auto_sync_off
                }
            )
        }
        "${account.email} • $syncTail"
    } else {
        stringResource(R.string.settings_hub_not_signed_in)
    }
    val appearanceSubtitle = "$themeLabel • ${settings.defaultLayout.label} • $shapeLabel"
    val languageSubtitle = settings.language.nativeName
    val aiKeyStatus = stringResource(
        if (hasApiKey) R.string.settings_hub_ai_key_saved else R.string.settings_hub_ai_no_key
    )
    val aiSubtitle = "$aiKeyStatus • $savedModel"
    val pinStatus = stringResource(
        if (lockEnabled) R.string.settings_hub_pin_on else R.string.settings_hub_pin_off
    )
    val photosFormatted = Formatter.formatShortFileSize(context, storageStats.totalBytes)
    val dataSubtitle = "$pinStatus • ${stringResource(R.string.settings_hub_photos_size, photosFormatted)}"
    val aboutSubtitle = stringResource(R.string.settings_hub_about_subtitle, BuildConfig.VERSION_NAME)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = activePage,
            transitionSpec = {
                val enteringSubPage = targetState != SettingsPage.HUB && initialState == SettingsPage.HUB
                val direction = if (enteringSubPage) 1 else -1
                (slideInHorizontally(animationSpec = tween(240)) { width -> direction * (width / 3) } +
                    fadeIn(animationSpec = tween(200))) togetherWith
                    (slideOutHorizontally(animationSpec = tween(220)) { width -> -direction * (width / 4) } +
                        fadeOut(animationSpec = tween(160)))
            },
            label = "settings_hub_transition",
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
        ) { page ->
            val pageScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(pageScroll)
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (page) {
                    SettingsPage.HUB -> {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        )

                        GoogleAccountMiniHeaderCard(
                            displayName = account.displayName,
                            email = account.email,
                            isSignedIn = account.isSignedIn,
                            isSyncing = isSyncing,
                            isConnectedToDrive = driveScopeGranted || hasAccessToken,
                            needsOAuthSetup = !diagnostics.hasOAuthClientId,
                            isOnline = diagnostics.isOnline,
                            avatarBitmap = avatarBitmap,
                            onClick = { activePage = SettingsPage.ACCOUNT_SYNC },
                        )

                        // Semantic glowing glass icon well tints with Light/Dark parity
                        val accountTint = if (extras.isDark) GlassBlue else GlassBlueLight
                        val appearanceTint = if (extras.isDark) GlassViolet else Color(0xFF7C3AED)
                        val languageTint = if (extras.isDark) GlassTeal else GlassTealLight
                        val aiTint = if (extras.isDark) GlassAmber else GlassAmberLight
                        val dataTint = if (extras.isDark) GlassEmerald else GlassEmeraldLight
                        val aboutTint = if (extras.isDark) GlassSlate else GlassSlateLight

                        ElevatedSettingsHubCard(
                            icon = Icons.Outlined.CloudSync,
                            iconTint = accountTint,
                            iconContainerColor = accountTint.copy(alpha = if (extras.isDark) 0.16f else 0.11f),
                            title = stringResource(R.string.settings_hub_account_title),
                            subtitle = accountSubtitle,
                            testTag = "settings_hub_card_account",
                            onClick = { activePage = SettingsPage.ACCOUNT_SYNC },
                        )

                        ElevatedSettingsHubCard(
                            icon = Icons.Outlined.Palette,
                            iconTint = appearanceTint,
                            iconContainerColor = appearanceTint.copy(alpha = if (extras.isDark) 0.16f else 0.11f),
                            title = stringResource(R.string.settings_hub_appearance_title),
                            subtitle = appearanceSubtitle,
                            testTag = "settings_hub_card_appearance",
                            onClick = { activePage = SettingsPage.APPEARANCE },
                        )

                        ElevatedSettingsHubCard(
                            icon = Icons.Outlined.Language,
                            iconTint = languageTint,
                            iconContainerColor = languageTint.copy(alpha = if (extras.isDark) 0.16f else 0.11f),
                            title = stringResource(R.string.settings_hub_language_title),
                            subtitle = languageSubtitle,
                            testTag = "settings_hub_card_language",
                            onClick = { activePage = SettingsPage.LANGUAGE },
                        )

                        ElevatedSettingsHubCard(
                            icon = Icons.Outlined.AutoAwesome,
                            iconTint = aiTint,
                            iconContainerColor = aiTint.copy(alpha = if (extras.isDark) 0.16f else 0.11f),
                            title = stringResource(R.string.settings_hub_ai_title),
                            subtitle = aiSubtitle,
                            testTag = "settings_hub_card_ai",
                            onClick = { activePage = SettingsPage.GEMINI_AI },
                        )

                        ElevatedSettingsHubCard(
                            icon = Icons.Outlined.Lock,
                            iconTint = dataTint,
                            iconContainerColor = dataTint.copy(alpha = if (extras.isDark) 0.16f else 0.11f),
                            title = stringResource(R.string.settings_hub_data_title),
                            subtitle = dataSubtitle,
                            testTag = "settings_hub_card_data",
                            onClick = { activePage = SettingsPage.DATA_SECURITY },
                        )

                        ElevatedSettingsHubCard(
                            icon = Icons.Outlined.Info,
                            iconTint = aboutTint,
                            iconContainerColor = aboutTint.copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                            title = stringResource(R.string.settings_hub_about_title),
                            subtitle = aboutSubtitle,
                            testTag = "settings_hub_card_about",
                            onClick = { activePage = SettingsPage.ABOUT },
                        )
                    }

                    SettingsPage.ACCOUNT_SYNC -> {
                        SettingsSubPageHeader(
                            title = stringResource(R.string.settings_hub_account_title),
                            onBack = { activePage = SettingsPage.HUB },
                        )
                        AccountCloudSyncSubPage(
                            configStorage = driveBackupConfigStorage,
                            driveClient = driveBackupClient,
                            backupManager = backupManager,
                            syncEngine = syncEngine,
                            avatarBitmap = avatarBitmap,
                            parentBusy = isBusy,
                            onBackupDownloaded = { preview -> pendingRestorePreview = preview },
                            onShowMessage = onShowMessage,
                        )
                    }

                    SettingsPage.APPEARANCE -> {
                        SettingsSubPageHeader(
                            title = stringResource(R.string.settings_hub_appearance_title),
                            onBack = { activePage = SettingsPage.HUB },
                        )
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_appearance),
                            icon = Icons.Outlined.Palette,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_theme),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    val labelRes = when (mode) {
                                        ThemeMode.SYSTEM -> R.string.settings_theme_system
                                        ThemeMode.DARK -> R.string.settings_theme_dark
                                        ThemeMode.LIGHT -> R.string.settings_theme_light
                                    }
                                    FilterChip(
                                        selected = settings.themeMode == mode,
                                        onClick = { scope.launch { repository.setThemeMode(mode) } },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_theme_${mode.name.lowercase()}"),
                                    )
                                }
                            }

                            HorizontalDivider(color = extras.subtleBorder)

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
                                        imageVector = Icons.Outlined.GridOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_dot_grid),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_dot_grid_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = settings.showDotGrid,
                                    onCheckedChange = { scope.launch { repository.setShowDotGrid(it) } },
                                    modifier = Modifier.testTag("settings_dot_grid_switch"),
                                )
                            }

                            HorizontalDivider(color = extras.subtleBorder)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.AccountTree,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_default_layout),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MapLayoutType.entries.forEach { layout ->
                                    FilterChip(
                                        selected = settings.defaultLayout == layout,
                                        onClick = { scope.launch { repository.setDefaultLayout(layout) } },
                                        label = { Text(layout.label) },
                                        modifier = Modifier.testTag("settings_layout_${layout.name.lowercase()}"),
                                    )
                                }
                            }

                            HorizontalDivider(color = extras.subtleBorder)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.RoundedCorner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_default_shape),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                NodeShape.entries.chunked(3).forEach { rowShapes ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowShapes.forEach { shape ->
                                            val labelRes = when (shape) {
                                                NodeShape.ROUNDED -> R.string.shape_rounded
                                                NodeShape.PILL -> R.string.shape_pill
                                                NodeShape.RECTANGLE -> R.string.shape_rectangle
                                                NodeShape.UNDERLINE_LEAF -> R.string.shape_underline_leaf
                                                NodeShape.CIRCLE -> R.string.shape_circle
                                                NodeShape.HEXAGON -> R.string.shape_hexagon
                                            }
                                            FilterChip(
                                                selected = settings.defaultNodeShape == shape,
                                                onClick = { scope.launch { repository.setDefaultNodeShape(shape) } },
                                                label = {
                                                    Text(
                                                        text = stringResource(labelRes),
                                                        maxLines = 1,
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("settings_shape_${shape.storageKey.lowercase()}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsPage.LANGUAGE -> {
                        SettingsSubPageHeader(
                            title = stringResource(R.string.settings_hub_language_title),
                            onBack = { activePage = SettingsPage.HUB },
                        )
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_language),
                            icon = Icons.Outlined.Language,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = settings.language == lang,
                                        onClick = {
                                            if (settings.language != lang) {
                                                scope.launch {
                                                    repository.setLanguage(lang)
                                                    activity?.recreate()
                                                }
                                            }
                                        },
                                        label = { Text(lang.nativeName) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_lang_${lang.code}"),
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.GEMINI_AI -> {
                        SettingsSubPageHeader(
                            title = stringResource(R.string.settings_hub_ai_title),
                            onBack = { activePage = SettingsPage.HUB },
                        )
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_ai),
                            icon = Icons.Outlined.AutoAwesome,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_ai_key_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasApiKey) {
                                Text(
                                    text = stringResource(
                                        R.string.settings_ai_key_saved_hint,
                                        aiConfigStorage.getMaskedKeyHint(),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it },
                                label = { Text(stringResource(R.string.settings_ai_key_label)) },
                                placeholder = { Text("AIza...") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = stringResource(R.string.cd_toggle_key_visibility),
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_gemini_key_input"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        aiConfigStorage.setApiKey(apiKeyDraft)
                                        apiKeyDraft = ""
                                        onShowMessage(context.getString(R.string.settings_ai_key_saved_toast))
                                    },
                                    enabled = apiKeyDraft.trim().isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_gemini_key_save"),
                                ) {
                                    Text(stringResource(R.string.action_save))
                                }
                                OutlinedButton(
                                    onClick = {
                                        aiConfigStorage.clearApiKey()
                                        apiKeyDraft = ""
                                        onShowMessage(context.getString(R.string.settings_ai_key_cleared_toast))
                                    },
                                    enabled = hasApiKey,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_gemini_key_clear"),
                                ) {
                                    Text(stringResource(R.string.action_clear_key))
                                }
                            }

                            HorizontalDivider(color = extras.subtleBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ai_model_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = {
                                        val effectiveKey = apiKeyDraft.trim().ifEmpty { aiConfigStorage.getApiKey() }
                                        scope.launch {
                                            loadingModels = true
                                            modelsLoadError = null
                                            when (val result = geminiClient.fetchAvailableModels(effectiveKey)) {
                                                is GeminiResult.Success -> {
                                                    availableModels = result.data
                                                    modelsMenuExpanded = true
                                                    onShowMessage(
                                                        context.getString(
                                                            R.string.settings_ai_models_loaded_toast,
                                                            result.data.size,
                                                        )
                                                    )
                                                }
                                                is GeminiResult.Error -> {
                                                    modelsLoadError = result.message
                                                    onShowMessage(result.message)
                                                }
                                            }
                                            loadingModels = false
                                        }
                                    },
                                    enabled = !loadingModels,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_gemini_load_models"),
                                ) {
                                    if (loadingModels) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.settings_ai_loading_models),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.settings_ai_load_models),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }

                            modelsLoadError?.let { errorText ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = errorText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }

                            if (availableModels.isNotEmpty()) {
                                ExposedDropdownMenuBox(
                                    expanded = modelsMenuExpanded,
                                    onExpandedChange = { modelsMenuExpanded = it },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    val currentDisplay = availableModels
                                        .firstOrNull { it.id == savedModel }
                                        ?.let { "${it.displayName} (${it.id})" }
                                        ?: savedModel
                                    OutlinedTextField(
                                        value = currentDisplay,
                                        onValueChange = {},
                                        readOnly = true,
                                        singleLine = true,
                                        label = {
                                            Text(
                                                stringResource(
                                                    R.string.settings_ai_models_dropdown_label,
                                                    availableModels.size,
                                                )
                                            )
                                        },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelsMenuExpanded)
                                        },
                                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                        modifier = Modifier
                                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                            .testTag("settings_gemini_models_dropdown"),
                                    )
                                    ExposedDropdownMenu(
                                        expanded = modelsMenuExpanded,
                                        onDismissRequest = { modelsMenuExpanded = false },
                                        modifier = Modifier.heightIn(max = 320.dp),
                                    ) {
                                        availableModels.forEach { modelInfo ->
                                            val isSelected = modelInfo.id == savedModel
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = modelInfo.displayName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (isSelected) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            },
                                                        )
                                                        Text(
                                                            text = modelInfo.id,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontFamily = FontFamily.Monospace,
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                },
                                                trailingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    modelDraft = modelInfo.id
                                                    aiConfigStorage.setModel(modelInfo.id)
                                                    modelsMenuExpanded = false
                                                    onShowMessage(
                                                        context.getString(
                                                            R.string.settings_ai_model_saved_toast,
                                                            modelInfo.id,
                                                        )
                                                    )
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AiConfigStorage.MODEL_PRESETS.forEach { preset ->
                                    FilterChip(
                                        selected = savedModel == preset,
                                        onClick = {
                                            modelDraft = preset
                                            aiConfigStorage.setModel(preset)
                                            onShowMessage(
                                                context.getString(R.string.settings_ai_model_saved_toast, preset)
                                            )
                                        },
                                        label = { Text(preset) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = modelDraft,
                                    onValueChange = { modelDraft = it },
                                    label = { Text(stringResource(R.string.settings_ai_model_custom)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_gemini_model_input"),
                                )
                                OutlinedButton(
                                    onClick = {
                                        val trimmed = modelDraft.trim().removePrefix("models/").trim()
                                        if (trimmed.isEmpty()) {
                                            onShowMessage(context.getString(R.string.settings_ai_model_empty_error))
                                        } else {
                                            modelDraft = trimmed
                                            aiConfigStorage.setModel(trimmed)
                                            onShowMessage(
                                                context.getString(R.string.settings_ai_model_saved_toast, trimmed)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_gemini_model_save"),
                                ) {
                                    Text(stringResource(R.string.action_save))
                                }
                            }
                        }
                    }

                    SettingsPage.DATA_SECURITY -> {
                        SettingsSubPageHeader(
                            title = stringResource(R.string.settings_hub_data_title),
                            onBack = { activePage = SettingsPage.HUB },
                        )
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_data),
                            icon = Icons.Outlined.Lock,
                        ) {
                            SettingsActionRow(
                                icon = Icons.Outlined.Archive,
                                title = stringResource(R.string.settings_backup_export),
                                subtitle = stringResource(R.string.settings_backup_export_desc),
                                enabled = !isBusy,
                                testTag = "settings_export_backup_button",
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                    backupExportLauncher.launch("mindflow_backup_$stamp.zip")
                                },
                            )

                            SettingsActionRow(
                                icon = Icons.Outlined.Restore,
                                title = stringResource(R.string.settings_backup_restore),
                                subtitle = stringResource(R.string.settings_backup_restore_desc),
                                enabled = !isBusy,
                                testTag = "settings_restore_backup_button",
                                onClick = {
                                    backupRestoreLauncher.launch(
                                        arrayOf("application/zip", "application/octet-stream", "*/*")
                                    )
                                },
                            )

                            HorizontalDivider(color = extras.subtleBorder)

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
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_app_lock),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_app_lock_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = lockEnabled,
                                    onCheckedChange = { wantEnabled ->
                                        if (wantEnabled) {
                                            if (appLockManager.hasPin()) {
                                                appLockManager.setLockEnabled(true)
                                            } else {
                                                showPinSetupDialog = true
                                            }
                                        } else {
                                            appLockManager.setLockEnabled(false)
                                        }
                                    },
                                    modifier = Modifier.testTag("settings_app_lock_switch"),
                                )
                            }

                            if (lockEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = { showPinSetupDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Password,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.settings_change_pin))
                                    }
                                }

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
                                            imageVector = Icons.Outlined.Fingerprint,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.settings_biometric),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (!canBiometrics) {
                                                Text(
                                                    text = stringResource(R.string.settings_biometric_unavailable),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    Switch(
                                        checked = biometricEnabled && canBiometrics,
                                        enabled = canBiometrics,
                                        onCheckedChange = { appLockManager.setBiometricEnabled(it) },
                                        modifier = Modifier.testTag("settings_biometric_switch"),
                                    )
                                }
                            }

                            HorizontalDivider(color = extras.subtleBorder)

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
                                        imageVector = Icons.Outlined.SdStorage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_storage_title),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${storageStats.fileCount} files • ${Formatter.formatShortFileSize(context, storageStats.totalBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isBusy = true
                                            try {
                                                val refs = repository.getReferencedImagePaths()
                                                val result = imageStorage.deleteUnusedImages(refs)
                                                refreshStorageStats()
                                                val msg = if (result.deletedFiles == 0) {
                                                    "No unused images found."
                                                } else {
                                                    "Cleaned ${result.deletedFiles} unused image(s), freed ${Formatter.formatShortFileSize(context, result.freedBytes)}."
                                                }
                                                onShowMessage(msg)
                                            } finally {
                                                isBusy = false
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_clean_images_button"),
                                ) {
                                    Icon(
                                        Icons.Outlined.CleaningServices,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        stringResource(R.string.settings_clean_images),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.ABOUT -> {
                        SettingsSubPageHeader(
                            title = stringResource(R.string.settings_hub_about_title),
                            onBack = { activePage = SettingsPage.HUB },
                        )
                        SettingsSectionCard(
                            title = stringResource(R.string.settings_section_about),
                            icon = Icons.Outlined.Info,
                        ) {
                            val badgeColor = if (extras.isDark) Color(0xFF34D399) else Color(0xFF059669)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            SettingsActionRow(
                                icon = Icons.Outlined.SystemUpdate,
                                title = stringResource(R.string.settings_check_updates),
                                subtitle = if (checkingUpdate) stringResource(R.string.update_checking)
                                else stringResource(R.string.settings_check_updates_desc),
                                enabled = !checkingUpdate,
                                testTag = "settings_check_updates_button",
                                onClick = {
                                    scope.launch {
                                        checkingUpdate = true
                                        val result = GitHubUpdateChecker.checkLatestRelease(context)
                                        checkingUpdate = false
                                        aiConfigStorage.setLastUpdateCheckMs(System.currentTimeMillis())
                                        when (result) {
                                            is UpdateCheckResult.UpdateAvailable -> availableRelease = result.release
                                            is UpdateCheckResult.UpToDate -> {
                                                onShowMessage(
                                                    context.getString(
                                                        R.string.update_up_to_date,
                                                        result.currentVersion,
                                                    )
                                                )
                                            }
                                            is UpdateCheckResult.Error -> onShowMessage(result.message)
                                        }
                                    }
                                },
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = badgeColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.settings_privacy_badge),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = badgeColor,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Working…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPinSetupDialog) {
        SetupPinDialog(
            onDismiss = { showPinSetupDialog = false },
            onPinConfirmed = { pin ->
                showPinSetupDialog = false
                appLockManager.setPin(pin)
                onShowMessage("Privacy App Lock PIN saved securely.")
            },
        )
    }

    availableRelease?.let { release ->
        UpdateAvailableDialog(
            release = release,
            onMessage = onShowMessage,
            onDismiss = { availableRelease = null },
        )
    }

    pendingRestorePreview?.let { preview ->
        if (!confirmReplaceAll) {
            AlertDialog(
                onDismissRequest = { pendingRestorePreview = null },
                title = { Text(stringResource(R.string.restore_preview_title)) },
                text = {
                    val dateStr = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
                        .format(Date(preview.createdAt))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Backup v${preview.formatVersion} • $dateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "• ${preview.folderCount} folder(s)\n• ${preview.mapCount} mind map(s)\n• ${preview.nodeCount} node(s)\n• ${preview.checklistCount} checklist task(s)\n• ${preview.linkCount} cross-link(s)\n• ${preview.imageCount} attached photo(s)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmReplaceAll = true }) {
                        Text(
                            text = stringResource(R.string.restore_replace_all),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val p = preview
                            pendingRestorePreview = null
                            scope.launch {
                                isBusy = true
                                try {
                                    val summary = backupManager.restoreBackup(p, BackupRestoreMode.MERGE)
                                    MindFlowWidgetProvider.requestRefresh(context)
                                    refreshStorageStats()
                                    onShowMessage("Merged ${summary.mapCount} map(s) and ${summary.imageCount} photo(s).")
                                } catch (ex: Exception) {
                                    onShowMessage(ex.message ?: "Restore failed.")
                                } finally {
                                    isBusy = false
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.restore_merge))
                    }
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = {
                    confirmReplaceAll = false
                    pendingRestorePreview = null
                },
                title = { Text(stringResource(R.string.restore_replace_confirm_title)) },
                text = { Text(stringResource(R.string.restore_replace_confirm_message)) },
                dismissButton = {
                    TextButton(onClick = { confirmReplaceAll = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val p = preview
                            confirmReplaceAll = false
                            pendingRestorePreview = null
                            scope.launch {
                                isBusy = true
                                try {
                                    val summary = backupManager.restoreBackup(p, BackupRestoreMode.REPLACE_ALL)
                                    MindFlowWidgetProvider.requestRefresh(context)
                                    refreshStorageStats()
                                    onShowMessage("Restored ${summary.mapCount} map(s) and ${summary.imageCount} photo(s).")
                                } catch (ex: Exception) {
                                    onShowMessage(ex.message ?: "Restore failed.")
                                } finally {
                                    isBusy = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.restore_replace_all))
                    }
                },
            )
        }
    }
}
