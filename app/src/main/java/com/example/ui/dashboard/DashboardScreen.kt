package com.example.ui.dashboard

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.FolderEntity
import com.example.data.local.FolderIcon
import com.example.data.local.MindMapEntity
import com.example.data.media.ImageAttachmentStorage
import com.example.data.network.GeminiApiClient
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.repository.MindFlowRepository
import com.example.data.repository.MindMapCardSummary
import com.example.data.security.AiConfigStorage
import com.example.data.security.AppLockManager
import com.example.data.security.DriveBackupConfigStorage
import com.example.domain.backup.MindFlowBackupManager
import com.example.domain.backup.MindFlowSyncEngine
import com.example.domain.content.LatexMathHelper
import com.example.domain.export.XMindParseResult
import com.example.domain.export.XMindSheet
import com.example.ui.canvas.AiGenerateMapDialog
import com.example.ui.canvas.MultimodalImportDialog
import com.example.ui.canvas.MultimodalSourceMode
import com.example.ui.importexport.XMindImportPreviewDialog
import com.example.ui.importexport.readAndParseXMindUri
import com.example.ui.importexport.toLocalizedMessage
import com.example.domain.layout.MapLayoutType
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.buildAccountInitials
import com.example.ui.settings.loadGoogleAccountAvatarBitmap
import com.example.ui.theme.GlassCapsuleFab
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassIconWell
import com.example.ui.theme.GlassSearchBar
import com.example.ui.theme.GlassSpecs
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlowingAiPillButton
import com.example.ui.theme.MindFlowTheme
import com.example.ui.theme.spatialAmbientBackdrop
import com.example.ui.viewmodel.DashboardTab
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.GlobalNodeSearchResult
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    repository: MindFlowRepository,
    imageStorage: ImageAttachmentStorage,
    backupManager: MindFlowBackupManager,
    appLockManager: AppLockManager,
    aiConfigStorage: AiConfigStorage,
    geminiClient: GeminiApiClient,
    driveBackupConfigStorage: DriveBackupConfigStorage,
    driveBackupClient: GoogleDriveBackupClient,
    syncEngine: MindFlowSyncEngine,
    pendingQuickCreate: Boolean = false,
    onConsumeQuickCreate: () -> Unit = {},
    onOpenMap: (Long) -> Unit,
    onOpenMapNode: (mapId: Long, nodeId: Long) -> Unit = { mapId, _ -> onOpenMap(mapId) },
    onOpenAiImport: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val account by driveBackupConfigStorage.accountFlow.collectAsStateWithLifecycle()
    val extras = MindFlowTheme.extras
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(account.photoUrl) {
        val url = account.photoUrl.trim()
        avatarBitmap = if (url.startsWith("https://")) {
            loadGoogleAccountAvatarBitmap(url)
        } else {
            null
        }
    }

    var showNewMapDialog by remember { mutableStateOf(false) }
    var showAiGenerateDialog by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }
    var isParsingXMind by remember { mutableStateOf(false) }
    var xmindSheetsToPreview by remember { mutableStateOf<List<XMindSheet>?>(null) }
    var multimodalMode by remember { mutableStateOf<MultimodalSourceMode?>(null) }
    var mapToRename by remember { mutableStateOf<MindMapEntity?>(null) }
    var mapToDelete by remember { mutableStateOf<MindMapEntity?>(null) }
    var mapToMove by remember { mutableStateOf<MindMapEntity?>(null) }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
    var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }

    val xmindOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isParsingXMind = true
            try {
                when (val result = readAndParseXMindUri(context, uri)) {
                    is XMindParseResult.Success -> {
                        xmindSheetsToPreview = result.sheets
                    }
                    is XMindParseResult.Error -> {
                        snackbarHostState.showSnackbar(result.reason.toLocalizedMessage(context))
                    }
                }
            } finally {
                isParsingXMind = false
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.openMapEvent.collect { newMapId ->
            onOpenMap(newMapId)
        }
    }

    LaunchedEffect(pendingQuickCreate) {
        if (pendingQuickCreate) {
            viewModel.onSelectTab(DashboardTab.MY_MAPS)
            showNewMapDialog = true
            onConsumeQuickCreate()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .spatialAmbientBackdrop(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (uiState.selectedTab == DashboardTab.MY_MAPS) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MindFlowBrandMark(modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showImportMenu = true },
                            enabled = !isParsingXMind,
                            modifier = Modifier.testTag("dashboard_import_menu_button"),
                        ) {
                            if (isParsingXMind) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.FileOpen,
                                    contentDescription = stringResource(R.string.dashboard_import_menu_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showImportMenu,
                            onDismissRequest = { showImportMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_import_xmind)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.AccountTree, contentDescription = null)
                                },
                                onClick = {
                                    showImportMenu = false
                                    xmindOpenLauncher.launch(
                                        arrayOf("application/octet-stream", "application/zip", "*/*")
                                    )
                                },
                                modifier = Modifier.testTag("menu_import_xmind"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mm_entry_from_image)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Image, contentDescription = null)
                                },
                                onClick = {
                                    showImportMenu = false
                                    multimodalMode = MultimodalSourceMode.IMAGE
                                },
                                modifier = Modifier.testTag("menu_import_image"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mm_entry_from_pdf)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                },
                                onClick = {
                                    showImportMenu = false
                                    multimodalMode = MultimodalSourceMode.PDF
                                },
                                modifier = Modifier.testTag("menu_import_pdf"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_import_hub_offline)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                                },
                                onClick = {
                                    showImportMenu = false
                                    onOpenAiImport()
                                },
                                modifier = Modifier.testTag("menu_import_hub_offline"),
                            )
                        }
                    }
                    GlowingAiPillButton(
                        label = stringResource(R.string.action_ai_import_hub),
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { showAiGenerateDialog = true },
                        testTag = "dashboard_ai_import_button",
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    IconButton(
                        onClick = viewModel::onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (uiState.isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.action_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (account.isSignedIn) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.onSelectTab(DashboardTab.SETTINGS) }
                                .testTag("dashboard_avatar_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                        shape = CircleShape,
                                    ),
                            ) {
                                if (avatarBitmap != null) {
                                    Image(
                                        bitmap = avatarBitmap!!.asImageBitmap(),
                                        contentDescription = stringResource(R.string.google_account_avatar_cd),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = buildAccountInitials(account.displayName, account.email),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                },
            )
            }
        },
        bottomBar = {
            Floating3DBottomBar(
                selectedTab = uiState.selectedTab,
                onSelectTab = viewModel::onSelectTab,
            )
        },
        floatingActionButton = {
            if (uiState.selectedTab == DashboardTab.MY_MAPS) {
                GlassCapsuleFab(
                    label = stringResource(R.string.dashboard_new_map),
                    icon = Icons.Rounded.Add,
                    onClick = { showNewMapDialog = true },
                    testTag = "new_map_fab",
                )
            }
        },
    ) { innerPadding ->
        when (uiState.selectedTab) {
            DashboardTab.TEMPLATES -> {
                val activeFolderId = (uiState.selectedFolderFilter as? FolderFilter.Folder)?.folderId
                TemplatesTabContent(
                    folders = uiState.folders,
                    initialFolderId = activeFolderId,
                    appLanguage = uiState.appLanguage,
                    isCreating = uiState.isCreatingFromTemplate,
                    onCreateFromTemplate = viewModel::onCreateFromTemplate,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
                return@Scaffold
            }
            DashboardTab.SETTINGS -> {
                SettingsScreen(
                    repository = repository,
                    imageStorage = imageStorage,
                    backupManager = backupManager,
                    appLockManager = appLockManager,
                    aiConfigStorage = aiConfigStorage,
                    geminiClient = geminiClient,
                    driveBackupConfigStorage = driveBackupConfigStorage,
                    driveBackupClient = driveBackupClient,
                    syncEngine = syncEngine,
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
                return@Scaffold
            }
            DashboardTab.MY_MAPS -> Unit
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Command-style Frosted Glass Search Bar
            GlassSearchBar(
                query = uiState.searchQuery,
                onQueryChange = viewModel::onSearchQueryChanged,
                placeholder = stringResource(R.string.dashboard_search_placeholder),
                clearContentDescription = stringResource(R.string.action_clear_search),
                testTag = "dashboard_search_input",
                clearTestTag = "clear_search_button",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // Folder Filter Chip Row
            FolderFilterChipRow(
                folders = uiState.folders,
                totalMapCount = uiState.totalMapCount,
                unfiledMapCount = uiState.unfiledMapCount,
                folderMapCounts = uiState.folderMapCounts,
                selectedFilter = uiState.selectedFolderFilter,
                onSelectFilter = viewModel::onSelectFolderFilter,
                onCreateFolderClick = { showCreateFolderDialog = true },
                onRenameFolder = { folderToRename = it },
                onDeleteFolder = { folderToDelete = it },
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.pinnedMaps.isEmpty() &&
                    uiState.otherMaps.isEmpty() &&
                    (uiState.searchQuery.trim().isEmpty() || uiState.nodeSearchResults.isEmpty()) -> {
                    val isSearching = uiState.searchQuery.trim().isNotEmpty()
                    DashboardEmptyState(
                        title = stringResource(
                            if (isSearching) R.string.dashboard_search_empty_title
                            else R.string.dashboard_empty_title
                        ),
                        subtitle = stringResource(
                            if (isSearching) R.string.dashboard_search_empty_subtitle
                            else R.string.dashboard_empty_subtitle
                        ),
                    )
                }

                else -> {
                    val isSearching = uiState.searchQuery.trim().isNotEmpty()
                    val heroMap = if (!isSearching) {
                        uiState.pinnedMaps.firstOrNull() ?: uiState.otherMaps.firstOrNull()
                    } else {
                        null
                    }
                    val remainingPinned = if (heroMap != null && uiState.pinnedMaps.firstOrNull()?.map?.id == heroMap.map.id) {
                        uiState.pinnedMaps.drop(1)
                    } else {
                        uiState.pinnedMaps
                    }
                    val remainingOther = if (heroMap != null && uiState.pinnedMaps.isEmpty() && uiState.otherMaps.firstOrNull()?.map?.id == heroMap.map.id) {
                        uiState.otherMaps.drop(1)
                    } else {
                        uiState.otherMaps
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val gridColumns = if (maxWidth >= 600.dp) {
                            GridCells.Adaptive(minSize = 188.dp)
                        } else {
                            GridCells.Fixed(2)
                        }
                        LazyVerticalGrid(
                            columns = gridColumns,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 10.dp,
                                bottom = 112.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("maps_grid"),
                        ) {
                            if (isSearching && uiState.nodeSearchResults.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    SectionHeader(
                                        text = stringResource(
                                            R.string.dashboard_matching_nodes_section,
                                            uiState.nodeSearchResults.size,
                                        ),
                                    )
                                }
                                items(
                                    items = uiState.nodeSearchResults,
                                    key = { "node_match_${it.node.id}" },
                                    span = { GridItemSpan(maxLineSpan) },
                                ) { result ->
                                    GlobalNodeSearchCard(
                                        result = result,
                                        query = uiState.searchQuery.trim(),
                                        onClick = { onOpenMapNode(result.map.id, result.node.id) },
                                    )
                                }
                            }

                            // Bento Hero Card for most recent / pinned map
                            if (heroMap != null) {
                                item(
                                    key = "hero_${heroMap.map.id}",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (heroMap.map.isPinned) {
                                            SectionHeader(text = stringResource(R.string.dashboard_pinned_section))
                                        }
                                        MindMapCard(
                                            summary = heroMap,
                                            isHero = true,
                                            onClick = { onOpenMap(heroMap.map.id) },
                                            onRename = { mapToRename = heroMap.map },
                                            onTogglePin = { viewModel.onTogglePin(heroMap.map) },
                                            onMoveToFolder = { mapToMove = heroMap.map },
                                            onDuplicate = { viewModel.onDuplicateMap(heroMap.map.id) },
                                            onDelete = { mapToDelete = heroMap.map },
                                        )
                                    }
                                }
                            }

                            if (remainingPinned.isNotEmpty()) {
                                if (heroMap == null) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        SectionHeader(text = stringResource(R.string.dashboard_pinned_section))
                                    }
                                }
                                items(
                                    items = remainingPinned,
                                    key = { "pinned_${it.map.id}" },
                                ) { summary ->
                                    MindMapCard(
                                        summary = summary,
                                        onClick = { onOpenMap(summary.map.id) },
                                        onRename = { mapToRename = summary.map },
                                        onTogglePin = { viewModel.onTogglePin(summary.map) },
                                        onMoveToFolder = { mapToMove = summary.map },
                                        onDuplicate = { viewModel.onDuplicateMap(summary.map.id) },
                                        onDelete = { mapToDelete = summary.map },
                                    )
                                }
                            }

                            if (remainingOther.isNotEmpty()) {
                                if (heroMap != null || remainingPinned.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        SectionHeader(
                                            text = stringResource(R.string.dashboard_all_section),
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                }
                                items(
                                    items = remainingOther,
                                    key = { "map_${it.map.id}" },
                                ) { summary ->
                                    MindMapCard(
                                        summary = summary,
                                        onClick = { onOpenMap(summary.map.id) },
                                        onRename = { mapToRename = summary.map },
                                        onTogglePin = { viewModel.onTogglePin(summary.map) },
                                        onMoveToFolder = { mapToMove = summary.map },
                                        onDuplicate = { viewModel.onDuplicateMap(summary.map.id) },
                                        onDelete = { mapToDelete = summary.map },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewMapDialog) {
        val initialFolderId = (uiState.selectedFolderFilter as? FolderFilter.Folder)?.folderId
        var selectedNewMapFolderId by remember(showNewMapDialog, initialFolderId) {
            mutableStateOf(initialFolderId)
        }
        MapTitleDialog(
            dialogTitle = stringResource(R.string.dialog_new_map_title),
            confirmLabel = stringResource(R.string.action_create),
            initialTitle = "",
            onDismiss = { showNewMapDialog = false },
            onConfirm = { title ->
                showNewMapDialog = false
                viewModel.onCreateMap(
                    title = title,
                    folderIdOverride = selectedNewMapFolderId,
                    useOverride = true,
                )
            },
            extraContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uiState.folders.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.folder_new_map_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = selectedNewMapFolderId == null,
                                onClick = { selectedNewMapFolderId = null },
                                label = { Text(stringResource(R.string.folder_unfiled)) },
                                modifier = Modifier.testTag("new_map_folder_unfiled"),
                            )
                            uiState.folders.forEach { folder ->
                                FilterChip(
                                    selected = selectedNewMapFolderId == folder.id,
                                    onClick = { selectedNewMapFolderId = folder.id },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = FolderIcon.fromKey(folder.iconKey).icon,
                                            contentDescription = null,
                                            tint = com.example.domain.layout.NodePalette.parseColor(folder.colorHex),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("new_map_folder_${folder.id}"),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                showNewMapDialog = false
                                multimodalMode = MultimodalSourceMode.IMAGE
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_map_from_image_button"),
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.mm_entry_from_image), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                showNewMapDialog = false
                                multimodalMode = MultimodalSourceMode.PDF
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_map_from_pdf_button"),
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.mm_entry_from_pdf), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
        )
    }

    mapToRename?.let { target ->
        MapTitleDialog(
            dialogTitle = stringResource(R.string.dialog_rename_map_title),
            confirmLabel = stringResource(R.string.action_save),
            initialTitle = target.title,
            onDismiss = { mapToRename = null },
            onConfirm = { newTitle ->
                mapToRename = null
                viewModel.onRenameMap(target.id, newTitle)
            },
        )
    }

    mapToDelete?.let { target ->
        DeleteMapConfirmDialog(
            mapTitle = target.title,
            onDismiss = { mapToDelete = null },
            onConfirm = {
                mapToDelete = null
                viewModel.onDeleteMap(target.id)
            },
        )
    }

    mapToMove?.let { target ->
        MoveToFolderDialog(
            mapTitle = target.title,
            currentFolderId = target.folderId,
            folders = uiState.folders,
            folderMapCounts = uiState.folderMapCounts,
            onDismiss = { mapToMove = null },
            onSelectFolder = { folderId ->
                mapToMove = null
                viewModel.onMoveMapToFolder(target.id, folderId)
            },
        )
    }

    if (showCreateFolderDialog) {
        FolderEditorDialog(
            dialogTitle = stringResource(R.string.folder_new),
            initialName = "",
            initialColorHex = "#7C9BFF",
            initialIconKey = FolderIcon.FOLDER.storageKey,
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, colorHex, iconKey ->
                showCreateFolderDialog = false
                viewModel.onCreateFolder(name, colorHex, iconKey)
            },
        )
    }

    folderToRename?.let { folder ->
        FolderEditorDialog(
            dialogTitle = stringResource(R.string.folder_rename),
            initialName = folder.name,
            initialColorHex = folder.colorHex,
            initialIconKey = folder.iconKey,
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { folderToRename = null },
            onConfirm = { name, colorHex, iconKey ->
                folderToRename = null
                viewModel.onRenameFolder(folder.id, name, colorHex, iconKey)
            },
        )
    }

    folderToDelete?.let { folder ->
        DeleteFolderConfirmDialog(
            folderName = folder.name,
            mapCount = uiState.folderMapCounts[folder.id] ?: 0,
            onDismiss = { folderToDelete = null },
            onConfirm = {
                folderToDelete = null
                viewModel.onDeleteFolder(folder.id)
            },
        )
    }

    if (showAiGenerateDialog) {
        AiGenerateMapDialog(
            geminiClient = geminiClient,
            onMapGenerated = { doc ->
                showAiGenerateDialog = false
                scope.launch {
                    val newId = repository.importMindMapAsNewMap(doc)
                    onOpenMap(newId)
                }
            },
            onOpenOfflineImportHub = onOpenAiImport,
            onOpenFromImage = { multimodalMode = MultimodalSourceMode.IMAGE },
            onOpenFromPdf = { multimodalMode = MultimodalSourceMode.PDF },
            onDismiss = { showAiGenerateDialog = false },
        )
    }

    multimodalMode?.let { mode ->
        MultimodalImportDialog(
            initialMode = mode,
            geminiClient = geminiClient,
            onMapCreated = { doc ->
                multimodalMode = null
                scope.launch {
                    val newId = repository.importMindMapAsNewMap(doc)
                    onOpenMap(newId)
                }
            },
            onDismiss = { multimodalMode = null },
        )
    }

    xmindSheetsToPreview?.let { sheets ->
        val initialFolderId = (uiState.selectedFolderFilter as? FolderFilter.Folder)?.folderId
        XMindImportPreviewDialog(
            sheets = sheets,
            folders = uiState.folders,
            initialFolderId = initialFolderId,
            onConfirmImport = { doc, title, folderId ->
                xmindSheetsToPreview = null
                scope.launch {
                    val newId = repository.importMindMapAsNewMap(
                        document = doc,
                        titleOverride = title,
                        folderId = folderId,
                    )
                    onOpenMap(newId)
                }
            },
            onDismiss = { xmindSheetsToPreview = null },
        )
    }
}

@Composable
private fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 2.dp, bottom = 2.dp),
    )
}

@Composable
private fun MindMapCard(
    summary: MindMapCardSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToFolder: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    isHero: Boolean = false,
) {
    val extras = MindFlowTheme.extras
    val layoutLabel = remember(summary.map.layoutType) {
        MapLayoutType.fromKey(summary.map.layoutType).label
    }
    var menuExpanded by remember { mutableStateOf(false) }

    val cardShape = if (isHero) GlassSpecs.HeroCardShape else GlassSpecs.CardShape
    val previewHeight = if (isHero) 168.dp else 112.dp
    val accent = if (isHero || summary.map.isPinned) MaterialTheme.colorScheme.primary else null

    GlassCard(
        onClick = onClick,
        shape = cardShape,
        strong = isHero,
        accentColor = if (isHero) MaterialTheme.colorScheme.primary else null,
        borderWidth = if (isHero) GlassSpecs.RimWidthStrong else GlassSpecs.RimWidthThin,
        elevation = if (extras.isDark) {
            if (isHero) 18.dp else 10.dp
        } else {
            if (isHero) 12.dp else 6.dp
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("map_card_${summary.map.id}"),
    ) {
        Column {
            // Live miniature map preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeight)
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                    .clip(RoundedCornerShape(if (isHero) 18.dp else 14.dp))
                    .border(
                        width = 0.75.dp,
                        color = if (extras.isDark) Color.White.copy(alpha = 0.08f) else extras.subtleBorder.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(if (isHero) 18.dp else 14.dp),
                    ),
            ) {
                MiniMapPreviewCanvas(
                    nodes = summary.previewNodes,
                    layoutTypeKey = summary.map.layoutType,
                )

                if (summary.map.isPinned) {
                    GlassSurface(
                        shape = CircleShape,
                        strong = true,
                        accentColor = MaterialTheme.colorScheme.primary,
                        borderWidth = 0.75.dp,
                        elevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.cd_pinned_badge),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(13.dp),
                        )
                    }
                }

                // Subtle translucent layout pill in top-right of preview
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (extras.isDark) Color(0xAA0B0E14) else Color(0xD9FFFFFF),
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (extras.isDark) Color.White.copy(alpha = 0.16f) else extras.subtleBorder,
                            shape = CircleShape,
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = layoutLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isHero) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            // Title + menu row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (isHero) 16.dp else 12.dp,
                        end = if (isHero) 6.dp else 2.dp,
                        top = if (isHero) 8.dp else 6.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.map.title,
                    style = if (isHero) {
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (isHero) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("map_menu_button_${summary.map.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_map_options, summary.map.title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_rename)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Edit, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (summary.map.isPinned) R.string.action_unpin
                                        else R.string.action_pin
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.PushPin, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_move_to_folder)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DriveFileMove, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onMoveToFolder()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_duplicate)) },
                            leadingIcon = {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_delete),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            // Metadata footer (node count + updated date)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (isHero) 16.dp else 12.dp,
                        end = if (isHero) 16.dp else 12.dp,
                        bottom = if (isHero) 14.dp else 12.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            (accent ?: MaterialTheme.colorScheme.onSurfaceVariant).copy(
                                alpha = if (extras.isDark) 0.14f else 0.10f,
                            ),
                        )
                        .border(
                            width = 0.5.dp,
                            color = (accent ?: MaterialTheme.colorScheme.outline).copy(alpha = 0.28f),
                            shape = CircleShape,
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${summary.nodeCount} ${if (summary.nodeCount == 1) "node" else "nodes"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (accent != null && extras.isDark) Color(0xFFDBEAFE)
                        else accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = formatRelativeTime(summary.map.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DashboardEmptyState(
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlassIconWell(
            icon = Icons.Outlined.Hub,
            tint = MaterialTheme.colorScheme.primary,
            size = 76.dp,
            iconSize = 34.dp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MindFlowBrandMark(modifier: Modifier = Modifier) {
    val extras = MindFlowTheme.extras
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = Color(0xFF10B981)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (extras.isDark) 10.dp else 4.dp,
                shape = RoundedCornerShape(11.dp),
                ambientColor = primary.copy(alpha = 0.45f),
                spotColor = secondary.copy(alpha = 0.35f),
            )
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.linearGradient(
                    colors = if (extras.isDark) {
                        listOf(Color(0xFF1E2947), Color(0xFF121827))
                    } else {
                        listOf(Color(0xFFEFF4FF), Color(0xFFE0E7FF))
                    },
                ),
            )
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = if (extras.isDark) 0.55f else 0.35f),
                        secondary.copy(alpha = if (extras.isDark) 0.22f else 0.16f),
                    ),
                ),
                shape = RoundedCornerShape(11.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            val left = Offset(size.width * 0.2f, size.height * 0.5f)
            val topR = Offset(size.width * 0.8f, size.height * 0.22f)
            val midR = Offset(size.width * 0.8f, size.height * 0.5f)
            val botR = Offset(size.width * 0.8f, size.height * 0.78f)
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)

            val topPath = Path().apply {
                moveTo(left.x, left.y)
                cubicTo(size.width * 0.5f, left.y, size.width * 0.5f, topR.y, topR.x, topR.y)
            }
            val midPath = Path().apply {
                moveTo(left.x, left.y)
                lineTo(midR.x, midR.y)
            }
            val botPath = Path().apply {
                moveTo(left.x, left.y)
                cubicTo(size.width * 0.5f, left.y, size.width * 0.5f, botR.y, botR.x, botR.y)
            }
            drawPath(topPath, secondary, style = stroke)
            drawPath(midPath, primary, style = stroke)
            drawPath(botPath, tertiary, style = stroke)
            drawCircle(primary, radius = 3.2.dp.toPx(), center = left)
            drawCircle(secondary, radius = 2.6.dp.toPx(), center = topR)
            drawCircle(primary, radius = 2.6.dp.toPx(), center = midR)
            drawCircle(tertiary, radius = 2.6.dp.toPx(), center = botR)
        }
    }
}

@Composable
private fun GlobalNodeSearchCard(
    result: GlobalNodeSearchResult,
    query: String,
    onClick: () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val displayTitle = remember(result.node.text, result.node.iconEmoji) {
        val plain = LatexMathHelper.toPlainDisplayString(result.node.text.ifBlank { "Untitled" })
        if (result.node.iconEmoji.isNotBlank()) "${result.node.iconEmoji} $plain" else plain
    }
    val noteSnippet = remember(result.node.note, query) {
        val plainNote = LatexMathHelper.toPlainDisplayString(result.node.note.replace("\n", " ").trim())
        if (plainNote.isEmpty()) return@remember null
        val matchIdx = plainNote.indexOf(query, ignoreCase = true)
        if (matchIdx < 0 || plainNote.length <= 100) {
            plainNote.take(100)
        } else {
            val start = (matchIdx - 28).coerceAtLeast(0)
            val end = (matchIdx + query.length + 52).coerceAtMost(plainNote.length)
            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < plainNote.length) "…" else ""
            "$prefix${plainNote.substring(start, end)}$suffix"
        }
    }

    GlassCard(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        borderWidth = GlassSpecs.RimWidthThin,
        elevation = if (extras.isDark) 8.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("global_node_match_${result.node.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassIconWell(
                icon = Icons.Outlined.Hub,
                tint = MaterialTheme.colorScheme.primary,
                size = 38.dp,
                iconSize = 18.dp,
                shape = CircleShape,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    result.matchedTag?.let { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (result.matchedInNote && noteSnippet != null) {
                    Text(
                        text = noteSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(R.string.dashboard_in_map_label, result.map.title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestampMs).coerceAtLeast(0L)
    return when {
        diff < DateUtils.MINUTE_IN_MILLIS -> "Just now"
        diff < DateUtils.HOUR_IN_MILLIS -> "${diff / DateUtils.MINUTE_IN_MILLIS}m ago"
        diff < DateUtils.DAY_IN_MILLIS -> "${diff / DateUtils.HOUR_IN_MILLIS}h ago"
        diff < 7 * DateUtils.DAY_IN_MILLIS -> "${diff / DateUtils.DAY_IN_MILLIS}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
    }
}
