package com.example.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.media.ImageAttachmentStorage
import com.example.data.media.VoiceNoteStorage
import com.example.data.network.GeminiApiClient
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.repository.MindFlowRepository
import com.example.data.security.AiChatHistoryStorage
import com.example.data.security.AiConfigStorage
import com.example.data.security.AppLockManager
import com.example.data.security.DriveBackupConfigStorage
import com.example.domain.backup.MapSafetySnapshotStorage
import com.example.domain.backup.MindFlowBackupManager
import com.example.domain.backup.MindFlowSyncEngine
import com.example.ui.canvas.CanvasScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.importexport.AiImportHubScreen
import com.example.ui.viewmodel.AiImportHubViewModel
import com.example.ui.viewmodel.AiImportHubViewModelFactory
import com.example.ui.viewmodel.CanvasViewModel
import com.example.ui.viewmodel.CanvasViewModelFactory
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.DashboardViewModelFactory

object MindFlowRoutes {
    const val DASHBOARD = "dashboard"
    const val ARG_MAP_ID = "mapId"
    const val ARG_FOCUS_NODE_ID = "focusNodeId"
    const val CANVAS = "canvas/{$ARG_MAP_ID}?$ARG_FOCUS_NODE_ID={$ARG_FOCUS_NODE_ID}"
    const val ARG_NODE_ID = "nodeId"
    const val ARG_NODE_TEXT = "nodeText"
    const val AI_IMPORT = "ai_import?$ARG_MAP_ID={$ARG_MAP_ID}&$ARG_NODE_ID={$ARG_NODE_ID}&$ARG_NODE_TEXT={$ARG_NODE_TEXT}"

    fun canvasRoute(mapId: Long, focusNodeId: Long? = null): String {
        val focus = focusNodeId ?: -1L
        return "canvas/$mapId?$ARG_FOCUS_NODE_ID=$focus"
    }

    fun aiImportRoute(
        sourceMapId: Long? = null,
        selectedNodeId: Long? = null,
        selectedNodeText: String? = null,
    ): String {
        val mId = sourceMapId ?: -1L
        val nId = selectedNodeId ?: -1L
        val encodedText = Uri.encode(selectedNodeText.orEmpty())
        return "ai_import?$ARG_MAP_ID=$mId&$ARG_NODE_ID=$nId&$ARG_NODE_TEXT=$encodedText"
    }
}

@Composable
fun MindFlowNavGraph(
    repository: MindFlowRepository,
    imageStorage: ImageAttachmentStorage,
    voiceNoteStorage: VoiceNoteStorage,
    backupManager: MindFlowBackupManager,
    appLockManager: AppLockManager,
    aiConfigStorage: AiConfigStorage,
    aiChatHistoryStorage: AiChatHistoryStorage,
    geminiClient: GeminiApiClient,
    driveBackupConfigStorage: DriveBackupConfigStorage,
    driveBackupClient: GoogleDriveBackupClient,
    syncEngine: MindFlowSyncEngine,
    safetySnapshotStorage: MapSafetySnapshotStorage? = null,
    pendingDeepLink: Pair<Long, Long>? = null,
    onConsumeDeepLink: () -> Unit = {},
    pendingQuickCreate: Boolean = false,
    onConsumeQuickCreate: () -> Unit = {},
) {
    val navController = rememberNavController()

    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        navController.navigate(
            MindFlowRoutes.canvasRoute(
                mapId = target.first,
                focusNodeId = target.second.takeIf { it > 0L },
            )
        ) {
            launchSingleTop = true
        }
        onConsumeDeepLink()
    }

    LaunchedEffect(pendingQuickCreate) {
        if (pendingQuickCreate) {
            navController.popBackStack(MindFlowRoutes.DASHBOARD, inclusive = false)
        }
    }

    NavHost(
        navController = navController,
        startDestination = MindFlowRoutes.DASHBOARD,
    ) {
        composable(route = MindFlowRoutes.DASHBOARD) {
            val dashboardViewModel: DashboardViewModel = viewModel(
                factory = DashboardViewModelFactory(repository),
            )
            DashboardScreen(
                viewModel = dashboardViewModel,
                repository = repository,
                imageStorage = imageStorage,
                backupManager = backupManager,
                appLockManager = appLockManager,
                aiConfigStorage = aiConfigStorage,
                geminiClient = geminiClient,
                driveBackupConfigStorage = driveBackupConfigStorage,
                driveBackupClient = driveBackupClient,
                syncEngine = syncEngine,
                pendingQuickCreate = pendingQuickCreate,
                onConsumeQuickCreate = onConsumeQuickCreate,
                onOpenMap = { mapId ->
                    navController.navigate(MindFlowRoutes.canvasRoute(mapId)) {
                        launchSingleTop = true
                    }
                },
                onOpenMapNode = { mapId, nodeId ->
                    navController.navigate(MindFlowRoutes.canvasRoute(mapId, focusNodeId = nodeId)) {
                        launchSingleTop = true
                    }
                },
                onOpenAiImport = {
                    navController.navigate(MindFlowRoutes.aiImportRoute()) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(
            route = MindFlowRoutes.CANVAS,
            arguments = listOf(
                navArgument(MindFlowRoutes.ARG_MAP_ID) {
                    type = NavType.LongType
                },
                navArgument(MindFlowRoutes.ARG_FOCUS_NODE_ID) {
                    type = NavType.LongType
                    defaultValue = -1L
                },
            ),
        ) { backStackEntry ->
            val mapId = backStackEntry.arguments?.getLong(MindFlowRoutes.ARG_MAP_ID) ?: return@composable
            val rawFocus = backStackEntry.arguments?.getLong(MindFlowRoutes.ARG_FOCUS_NODE_ID) ?: -1L
            val canvasViewModel: CanvasViewModel = viewModel(
                key = "canvas_$mapId",
                factory = CanvasViewModelFactory(mapId, repository, safetySnapshotStorage),
            )
            CanvasScreen(
                viewModel = canvasViewModel,
                imageStorage = imageStorage,
                voiceNoteStorage = voiceNoteStorage,
                geminiClient = geminiClient,
                chatHistoryStorage = aiChatHistoryStorage,
                initialFocusNodeId = rawFocus.takeIf { it > 0L },
                onBack = { navController.popBackStack() },
                onOpenAiImport = { selectedNodeId, selectedNodeText ->
                    navController.navigate(
                        MindFlowRoutes.aiImportRoute(
                            sourceMapId = mapId,
                            selectedNodeId = selectedNodeId,
                            selectedNodeText = selectedNodeText,
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onJumpToMapNode = { targetMapId, targetNodeId ->
                    if (targetMapId == mapId) {
                        canvasViewModel.focusDeepLinkNode(targetNodeId)
                    } else {
                        navController.navigate(
                            MindFlowRoutes.canvasRoute(targetMapId, targetNodeId)
                        ) {
                            launchSingleTop = true
                        }
                    }
                },
            )
        }

        composable(
            route = MindFlowRoutes.AI_IMPORT,
            arguments = listOf(
                navArgument(MindFlowRoutes.ARG_MAP_ID) {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument(MindFlowRoutes.ARG_NODE_ID) {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument(MindFlowRoutes.ARG_NODE_TEXT) {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val rawMapId = backStackEntry.arguments?.getLong(MindFlowRoutes.ARG_MAP_ID) ?: -1L
            val rawNodeId = backStackEntry.arguments?.getLong(MindFlowRoutes.ARG_NODE_ID) ?: -1L
            val rawNodeText = backStackEntry.arguments?.getString(MindFlowRoutes.ARG_NODE_TEXT)
                ?.let { Uri.decode(it) }
                ?.takeIf { it.isNotBlank() }

            val sourceMapId = rawMapId.takeIf { it > 0L }
            val selectedNodeId = rawNodeId.takeIf { it > 0L }

            val aiViewModel: AiImportHubViewModel = viewModel(
                factory = AiImportHubViewModelFactory(
                    repository = repository,
                    sourceMapId = sourceMapId,
                    selectedNodeId = selectedNodeId,
                    selectedNodeText = rawNodeText,
                ),
            )

            val sourceCanvasEntry = remember(backStackEntry, sourceMapId) {
                if (sourceMapId != null) {
                    navController.previousBackStackEntry?.takeIf {
                        it.destination.route?.startsWith("canvas/") == true &&
                            it.arguments?.getLong(MindFlowRoutes.ARG_MAP_ID) == sourceMapId
                    }
                } else {
                    null
                }
            }
            val sourceCanvasViewModel: CanvasViewModel? = if (sourceCanvasEntry != null && sourceMapId != null) {
                viewModel(
                    viewModelStoreOwner = sourceCanvasEntry,
                    key = "canvas_$sourceMapId",
                    factory = CanvasViewModelFactory(sourceMapId, repository, safetySnapshotStorage),
                )
            } else {
                null
            }

            AiImportHubScreen(
                viewModel = aiViewModel,
                geminiClient = geminiClient,
                onImportMultimodalDoc = { doc -> repository.importMindMapAsNewMap(doc) },
                onBack = { navController.popBackStack() },
                onOpenNewMap = { newMapId ->
                    navController.navigate(MindFlowRoutes.canvasRoute(newMapId)) {
                        popUpTo(MindFlowRoutes.AI_IMPORT) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onAttachToCanvas = sourceCanvasViewModel?.let { vm ->
                    { parentNodeId, document ->
                        vm.attachImportedBranch(parentNodeId, document)
                    }
                },
            )
        }
    }
}
