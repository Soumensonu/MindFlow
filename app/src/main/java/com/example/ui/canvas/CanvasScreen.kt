package com.example.ui.canvas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.data.media.ImageAttachmentStorage
import com.example.data.media.VoiceNoteStorage
import com.example.data.network.GeminiApiClient
import com.example.data.network.GeminiResult
import com.example.data.notifications.NodeReminderScheduler
import com.example.data.security.AiChatHistoryStorage
import com.example.domain.ai.AiChatScope
import com.example.domain.ai.AiCopilotHelper
import com.example.domain.content.NodeProgress
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.WorldSizeDp
import com.example.ui.dashboard.MapTitleDialog
import com.example.ui.importexport.ExportMapBottomSheet
import com.example.ui.theme.MindFlowTheme
import com.example.ui.viewmodel.CanvasEvent
import com.example.ui.viewmodel.CanvasViewModel
import com.example.ui.viewmodel.MapSearchFilter
import com.example.ui.viewmodel.MapViewMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MIN_ZOOM = 0.3f
private const val MAX_ZOOM = 2.5f

@Composable
fun CanvasScreen(
    viewModel: CanvasViewModel,
    imageStorage: ImageAttachmentStorage,
    voiceNoteStorage: VoiceNoteStorage,
    geminiClient: GeminiApiClient,
    chatHistoryStorage: AiChatHistoryStorage,
    initialFocusNodeId: Long? = null,
    onBack: () -> Unit,
    onOpenAiImport: (selectedNodeId: Long?, selectedNodeText: String?) -> Unit,
    onJumpToMapNode: (targetMapId: Long, targetNodeId: Long) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val extras = MindFlowTheme.extras
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var panOffsetPx by remember { mutableStateOf(Offset.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var cameraAnimationJob by remember { mutableStateOf<Job?>(null) }
    var hasPerformedInitialFit by remember { mutableStateOf(false) }

    val measuredSizes = remember { mutableStateMapOf<Long, WorldSizeDp>() }

    var showRenameMapDialog by remember { mutableStateOf(false) }
    var showLayoutPicker by remember { mutableStateOf(false) }
    var nodeToEditText by remember { mutableStateOf<NodeEntity?>(null) }
    var noteTargetNode by remember { mutableStateOf<NodeEntity?>(null) }
    var detailsTargetNodeId by remember { mutableStateOf<Long?>(null) }
    var editingLink by remember { mutableStateOf<NodeLinkEntity?>(null) }
    var fullscreenImagePath by remember { mutableStateOf<String?>(null) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showShapeSheet by remember { mutableStateOf(false) }
    var showDeleteNodeDialog by remember { mutableStateOf(false) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var outlineDeleteTarget by remember { mutableStateOf<NodeEntity?>(null) }
    var showMiniMap by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<NodeGroupEntity?>(null) }
    var showReplaceAllConfirm by remember { mutableStateOf(false) }
    var interMapPickerNodeId by remember { mutableStateOf<Long?>(null) }
    var aiExpandTargetNode by remember { mutableStateOf<NodeEntity?>(null) }
    var aiSummarizeTargetNode by remember { mutableStateOf<NodeEntity?>(null) }
    var showStudyMode by remember { mutableStateOf(false) }
    var showBulkTagDialog by remember { mutableStateOf(false) }
    var showMoveParentDialog by remember { mutableStateOf(false) }
    var showRestoreSnapshotDialog by remember { mutableStateOf(false) }
    var showAiChatSheet by remember { mutableStateOf(false) }
    var showClearGhostsDialog by remember { mutableStateOf(false) }

    fun triggerFindGaps(targetNodeId: Long, chatScope: AiChatScope) {
        val activeMap = uiState.map ?: return
        val targetNode = uiState.allNodes.firstOrNull { it.id == targetNodeId }
        val mapContext = AiCopilotHelper.serializeMapContext(
            mapTitle = activeMap.title,
            nodes = uiState.allNodes,
            checklistByNodeId = uiState.checklistByNodeId,
            scope = chatScope,
            selectedNodeId = if (chatScope == AiChatScope.SELECTED_NODE) targetNodeId else null,
        )
        scope.launch {
            viewModel.setFindingGaps(true)
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.ghost_finding_status),
                duration = SnackbarDuration.Short,
            )
            when (
                val res = geminiClient.findMissingGhostNodes(
                    mapTitle = activeMap.title,
                    mapContext = mapContext,
                    targetNodeId = targetNodeId,
                    targetNodeText = if (chatScope == AiChatScope.SELECTED_NODE) targetNode?.text else null,
                )
            ) {
                is GeminiResult.Success -> {
                    viewModel.setFindingGaps(false)
                    if (res.data.isEmpty()) {
                        snackbarHostState.showSnackbar(context.getString(R.string.ghost_none_found))
                    } else {
                        viewModel.showGhostNodes(res.data)
                    }
                }
                is GeminiResult.Error -> {
                    viewModel.setFindingGaps(false)
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    BackHandler(
        enabled = showStudyMode || uiState.isPresentationMode || uiState.isExploreMode ||
            uiState.isZenMode || uiState.isLinkMode || uiState.isMultiSelectMode || uiState.isSearchOpen
    ) {
        when {
            showStudyMode -> showStudyMode = false
            uiState.isPresentationMode -> viewModel.exitPresentationMode()
            uiState.isExploreMode -> viewModel.exitExploreMode()
            uiState.isZenMode -> viewModel.exitZenMode()
            uiState.isLinkMode -> viewModel.cancelLinkMode()
            uiState.isMultiSelectMode -> viewModel.clearSelection()
            uiState.isSearchOpen -> viewModel.closeSearch()
        }
    }

    fun cancelCameraAnimation() {
        cameraAnimationJob?.cancel()
        cameraAnimationJob = null
    }

    fun animateTransformTo(targetPan: Offset, targetScale: Float) {
        cancelCameraAnimation()
        val clampedScale = targetScale.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val startPan = panOffsetPx
        val startScale = scale
        cameraAnimationJob = scope.launch {
            val progress = Animatable(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
            ) {
                val t = value
                panOffsetPx = Offset(
                    x = startPan.x + (targetPan.x - startPan.x) * t,
                    y = startPan.y + (targetPan.y - startPan.y) * t,
                )
                scale = startScale + (clampedScale - startScale) * t
            }
        }
    }

    fun fitVisibleMap(nodesToFit: List<NodeEntity> = uiState.visibleNodes, animated: Boolean = true) {
        if (viewportSize.width == 0 || viewportSize.height == 0 || nodesToFit.isEmpty()) return
        val bounds = NodeGeometry.computeBounds(
            nodes = nodesToFit,
            measuredSizesDp = measuredSizes.toMap(),
            extraPaddingDp = 42f,
        ) ?: return

        val topReservePx = (if (uiState.isSearchOpen) 232f else 132f) * density
        val bottomReservePx = if (uiState.selectedNodeIds.isNotEmpty()) 128f * density else 64f * density
        val availW = (viewportSize.width * 0.90f).coerceAtLeast(100f)
        val availH = (viewportSize.height - topReservePx - bottomReservePx).coerceAtLeast(100f)

        val worldWpx = bounds.width * density
        val worldHpx = bounds.height * density
        val fitScale = if (nodesToFit.size == 1) 1.0f
        else min(availW / worldWpx, availH / worldHpx).coerceIn(MIN_ZOOM, 1.15f)

        val visualCenterOffsetY = (topReservePx - bottomReservePx) / 2f
        val targetPan = Offset(
            x = -bounds.centerX * density * fitScale,
            y = -bounds.centerY * density * fitScale + visualCenterOffsetY,
        )

        if (animated) animateTransformTo(targetPan, fitScale)
        else {
            panOffsetPx = targetPan
            scale = fitScale
        }
    }

    fun resetToRoot() {
        val root = uiState.allNodes.firstOrNull { it.isMainRoot } ?: uiState.visibleNodes.firstOrNull()
        if (root == null) {
            animateTransformTo(Offset.Zero, 1f)
            return
        }
        animateTransformTo(
            targetPan = Offset(-root.posX * density, -root.posY * density),
            targetScale = 1f,
        )
    }

    LaunchedEffect(viewportSize, uiState.visibleNodes.isNotEmpty(), initialFocusNodeId) {
        if (!hasPerformedInitialFit && viewportSize.width > 0 && uiState.visibleNodes.isNotEmpty()) {
            fitVisibleMap(uiState.visibleNodes, animated = false)
            hasPerformedInitialFit = true
            if (initialFocusNodeId != null && initialFocusNodeId > 0L) {
                viewModel.focusDeepLinkNode(initialFocusNodeId)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                CanvasEvent.FitToScreen -> {
                    delay(120)
                    fitVisibleMap(uiState.visibleNodes, animated = true)
                }
                is CanvasEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is CanvasEvent.ShowUndoSnackbar -> {
                    val res = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Long,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undo()
                    }
                }
                is CanvasEvent.SyncReminders -> {
                    val now = System.currentTimeMillis()
                    val activeMapId = uiState.map?.id
                    val activeMapTitle = uiState.map?.title.orEmpty()
                    val currentById = event.currentNodes.associateBy { it.id }
                    val prevById = event.previousNodes.associateBy { it.id }
                    // Cancel alarms for nodes that were removed or cleared in target state
                    event.previousNodes.forEach { prev ->
                        val curr = currentById[prev.id]
                        if (prev.reminderAtMs != null && (curr == null || curr.reminderAtMs != prev.reminderAtMs)) {
                            NodeReminderScheduler.cancelReminder(context, prev.id)
                        }
                    }
                    // Re-schedule future alarms for restored/changed nodes
                    if (activeMapId != null) {
                        event.currentNodes.forEach { curr ->
                            val at = curr.reminderAtMs
                            val prevAt = prevById[curr.id]?.reminderAtMs
                            if (at != null && at > now && at != prevAt) {
                                NodeReminderScheduler.scheduleReminder(
                                    context = context,
                                    mapId = activeMapId,
                                    nodeId = curr.id,
                                    nodeTitle = curr.text,
                                    mapTitle = activeMapTitle,
                                    triggerAtMs = at,
                                )
                            }
                        }
                    }
                }
                is CanvasEvent.CenterOnNode -> {
                    val target = uiState.visibleNodes.firstOrNull { it.id == event.nodeId }
                        ?: uiState.allNodes.firstOrNull { it.id == event.nodeId }
                        ?: return@collect
                    val targetZoom = max(scale, event.minZoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                    animateTransformTo(
                        targetPan = Offset(-target.posX * density * targetZoom, -target.posY * density * targetZoom),
                        targetScale = targetZoom,
                    )
                }
            }
        }
    }

    val searchActive = uiState.isSearchOpen &&
        (uiState.searchQuery.isNotBlank() || uiState.searchFilter != MapSearchFilter.ALL)
    val searchMatchSet = remember(uiState.searchMatchNodeIds) { uiState.searchMatchNodeIds.toSet() }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = uiState.viewMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "canvas_outline_switch",
            modifier = Modifier.fillMaxSize(),
        ) { mode ->
            when (mode) {
                MapViewMode.CANVAS -> {
                    val activePresNodeId = if (uiState.isPresentationMode) {
                        uiState.presentationSlides.getOrNull(uiState.presentationSlideIndex)
                    } else null
                    val presentationFocusIds = remember(
                        uiState.isPresentationMode, activePresNodeId, uiState.allNodes
                    ) {
                        if (!uiState.isPresentationMode || activePresNodeId == null) null
                        else {
                            val sub = NodeGeometry.computeSubtreeIds(activePresNodeId, uiState.allNodes).toSet()
                            val anc = NodeGeometry.collectAncestorIds(activePresNodeId, uiState.allNodes).toSet()
                            sub + anc + activePresNodeId
                        }
                    }

                    if (uiState.layoutType == MapLayoutType.MATRIX && !uiState.isPresentationMode && !uiState.isExploreMode) {
                        MatrixLayoutView(
                            allNodes = uiState.allNodes,
                            selectedNodeId = uiState.selectedNodeId,
                            progressByNodeId = uiState.progressByNodeId,
                            autoNumbering = uiState.map?.autoNumbering ?: false,
                            autoNumbers = uiState.autoNumbers,
                            showSumRollup = uiState.map?.showSumRollup ?: false,
                            sumRollups = uiState.sumRollups,
                            searchActive = searchActive,
                            searchMatchIds = searchMatchSet,
                            highlightedNodeId = uiState.highlightedNodeId,
                            isLayoutLocked = uiState.isLayoutLocked,
                            topContentPaddingDp = when {
                                uiState.isZenMode -> 84f
                                uiState.isSearchOpen -> 268f
                                else -> 132f
                            },
                            onSelectNode = { viewModel.selectNode(it) },
                            onOpenDetails = { id -> detailsTargetNodeId = id },
                            onAddChild = { viewModel.addChildToNode(it, fromOutline = false) },
                            onInterMapLinkTap = onJumpToMapNode,
                        )
                    } else {
                        CanvasViewport(
                            layoutType = uiState.layoutType,
                            visibleNodes = uiState.visibleNodes,
                            links = uiState.links,
                            groups = uiState.groups,
                            linkedNodeIds = uiState.linkedNodeIds,
                            progressByNodeId = uiState.progressByNodeId,
                            autoNumbering = uiState.map?.autoNumbering ?: false,
                            autoNumbers = uiState.autoNumbers,
                            showSumRollup = uiState.map?.showSumRollup ?: false,
                            sumRollups = uiState.sumRollups,
                            handDrawnStyle = uiState.map?.handDrawnStyle ?: false,
                            animatedConnectors = uiState.map?.animatedConnectors ?: false,
                            isLayoutLocked = uiState.isLayoutLocked,
                            isExploreMode = uiState.isExploreMode,
                            nodeIdsWithChildren = uiState.nodeIdsWithChildren,
                            presentationFocusIds = presentationFocusIds,
                            hiddenCounts = uiState.hiddenCounts,
                            selectedNodeIds = uiState.selectedNodeIds,
                            isMultiSelectMode = uiState.isMultiSelectMode,
                            linkSourceNodeId = uiState.linkSourceNodeId,
                            searchActive = searchActive,
                            searchMatchIds = searchMatchSet,
                            highlightedNodeId = uiState.highlightedNodeId,
                            dragOffsetsDp = uiState.dragOffsetsDp,
                            measuredSizesDp = measuredSizes,
                            panOffsetPx = panOffsetPx,
                            scale = scale,
                            viewportSize = viewportSize,
                            showDotGrid = uiState.showDotGrid,
                            connectorStyle = uiState.connectorStyle,
                            imageStorage = imageStorage,
                            onViewportSizeChanged = { viewportSize = it },
                            onUserCameraGesture = { cancelCameraAnimation() },
                            onPanZoom = { panDelta, zoomFactor, centroid ->
                                cancelCameraAnimation()
                                val oldScale = scale
                                val newScale = (oldScale * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                val effectiveZoom = newScale / oldScale
                                val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
                                val focalFromCenter = centroid - center
                                panOffsetPx = if (centroid != Offset.Unspecified && zoomFactor != 1f) {
                                    (panOffsetPx - focalFromCenter) * effectiveZoom + focalFromCenter + panDelta
                                } else {
                                    panOffsetPx + panDelta
                                }
                                scale = newScale
                            },
                            onTapEmptyCanvas = {
                                if (!uiState.isPresentationMode && !uiState.isExploreMode) viewModel.selectNode(null)
                            },
                            onDoubleTapEmptyCanvas = { resetToRoot() },
                            onNodeMeasured = { nodeId, sizeDp ->
                                measuredSizes[nodeId] = sizeDp
                                viewModel.updateMeasuredSize(nodeId, sizeDp)
                            },
                            onNodeTap = { nodeId ->
                                when {
                                    uiState.isExploreMode -> viewModel.onExploreNodeTap(nodeId)
                                    !uiState.isPresentationMode -> viewModel.selectNode(nodeId)
                                }
                            },
                            onNodeDoubleTap = { nodeId ->
                                if (!uiState.isPresentationMode && !uiState.isExploreMode && !uiState.isLayoutLocked &&
                                    !uiState.isMultiSelectMode && !uiState.isLinkMode
                                ) {
                                    viewModel.selectNode(nodeId)
                                    nodeToEditText = uiState.allNodes.firstOrNull { it.id == nodeId }
                                }
                            },
                            onNodeLongPress = { nodeId ->
                                if (!uiState.isPresentationMode && !uiState.isExploreMode && !uiState.isLayoutLocked && !uiState.isLinkMode) {
                                    viewModel.enterMultiSelectWith(nodeId)
                                }
                            },
                            onNodeDragBy = { nodeId, dx, dy ->
                                if (!uiState.isLayoutLocked && !uiState.isExploreMode) viewModel.onNodeDragBy(nodeId, dx, dy)
                            },
                            onNodeDragEnd = { nodeId -> viewModel.onNodeDragEnd(nodeId) },
                            onNodeDragCancel = { viewModel.onNodeDragCancel() },
                            onExpandNode = { nodeId ->
                                if (uiState.isExploreMode) viewModel.onExploreNodeTap(nodeId)
                                else viewModel.toggleCollapse(nodeId)
                            },
                            onLinkClick = { link ->
                                if (!uiState.isLayoutLocked && !uiState.isExploreMode) editingLink = link
                            },
                            onImageClick = { path -> fullscreenImagePath = path },
                            onInterMapLinkTap = onJumpToMapNode,
                            onGroupLabelClick = { group ->
                                if (!uiState.isExploreMode) {
                                    editingGroup = group
                                    showGroupSheet = true
                                }
                            },
                            ghostNodes = if (uiState.isExploreMode) emptyList() else uiState.ghostNodes,
                            onAcceptGhostNode = viewModel::acceptGhostNode,
                            onDismissGhostNode = viewModel::dismissGhostNode,
                        )
                    }
                }

                MapViewMode.OUTLINE -> {
                    OutlineView(
                        rows = uiState.outlineRows,
                        selectedNodeId = uiState.selectedNodeId,
                        searchActive = searchActive,
                        searchMatchIds = searchMatchSet,
                        highlightedNodeId = uiState.highlightedNodeId,
                        topContentPaddingDp = if (uiState.isSearchOpen) 236f else 132f,
                        onSelectNode = { viewModel.selectNode(it) },
                        onToggleCollapse = { viewModel.toggleCollapse(it) },
                        onSaveNodeText = { id, text -> viewModel.updateNodeText(id, text) },
                        onOpenDetails = { id -> detailsTargetNodeId = id },
                        onAddChild = { viewModel.addChildToNode(it, fromOutline = true) },
                        onIndent = { viewModel.indentNode(it) },
                        onOutdent = { viewModel.outdentNode(it) },
                        onMoveUp = { viewModel.moveNodeSibling(it, moveUp = true) },
                        onMoveDown = { viewModel.moveNodeSibling(it, moveUp = false) },
                        onDeleteRequest = { row ->
                            if (!row.node.isMainRoot) {
                                outlineDeleteTarget = row.node
                            }
                        },
                    )
                }
            }
        }

        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (uiState.map == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.canvas_not_found),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Presentation Mode Overlays
        if (uiState.isPresentationMode) {
            val activeSlideNodeId = uiState.presentationSlides.getOrNull(uiState.presentationSlideIndex)
            val activeSlideNode = activeSlideNodeId?.let { id -> uiState.allNodes.firstOrNull { it.id == id } }
            PresentationModeTopBar(
                slideIndex = uiState.presentationSlideIndex,
                slideCount = uiState.presentationSlides.size,
                activeNode = activeSlideNode,
                onExit = viewModel::exitPresentationMode,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            PresentationModeBottomControls(
                slideIndex = uiState.presentationSlideIndex,
                slideCount = uiState.presentationSlides.size,
                activeNote = activeSlideNode?.note,
                onPrev = { viewModel.stepPresentationSlide(-1) },
                onFitAll = { fitVisibleMap(uiState.visibleNodes, animated = true) },
                onNext = { viewModel.stepPresentationSlide(1) },
                onExit = viewModel::exitPresentationMode,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (uiState.isExploreMode) {
            ExploreModeTopBanner(
                revealedCount = uiState.exploreState.revealedCount,
                totalCount = uiState.exploreState.totalCount,
                onExit = viewModel::exitExploreMode,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            ExploreModeBottomHud(
                canStepPrev = uiState.exploreState.canStepPrev,
                canRevealNext = uiState.exploreState.canRevealNext,
                onPrev = viewModel::stepPrevExploreNode,
                onRevealNext = viewModel::revealNextExploreNode,
                onFullView = viewModel::expandAllAndFit,
                onExit = viewModel::exitExploreMode,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (uiState.isZenMode) {
            ZenFocusFloatingBar(
                onTimerComplete = {
                    scope.launch { snackbarHostState.showSnackbar("Focus session complete!") }
                },
                onExitZenMode = viewModel::exitZenMode,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        } else {
            // Top Control Stack
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    uiState.isLinkMode -> {
                        LinkModeBanner(onCancel = viewModel::cancelLinkMode)
                    }

                    uiState.isMultiSelectMode -> {
                        MultiSelectTopBar(
                            selectedCount = uiState.selectedNodeIds.size,
                            onClose = viewModel::clearSelection,
                            onSelectAll = viewModel::selectAllVisible,
                            onClear = viewModel::clearSelection,
                        )
                    }

                    else -> {
                        CanvasPrimaryTopBar(
                            title = uiState.map?.title.orEmpty(),
                            viewMode = uiState.viewMode,
                            isSearchOpen = uiState.isSearchOpen,
                            isFindingGaps = uiState.isFindingGaps,
                            onBack = onBack,
                            onTitleClick = { showRenameMapDialog = true },
                            onOpenAiChat = { showAiChatSheet = true },
                            onToggleSearch = viewModel::toggleSearch,
                            onSelectViewMode = viewModel::setViewMode,
                        )
                        CanvasUtilityBar(
                            layoutType = uiState.layoutType,
                            viewMode = uiState.viewMode,
                            canUndo = uiState.canUndo,
                            canRedo = uiState.canRedo,
                            isLayoutLocked = uiState.isLayoutLocked,
                            autoNumbering = uiState.map?.autoNumbering ?: false,
                            showSumRollup = uiState.map?.showSumRollup ?: false,
                            handDrawnStyle = uiState.map?.handDrawnStyle ?: false,
                            animatedConnectors = uiState.map?.animatedConnectors ?: false,
                            zoomPercent = (scale * 100f).roundToInt(),
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onToggleLock = viewModel::toggleLayoutLock,
                            onAddFloatingNode = {
                                if (!uiState.isLayoutLocked) {
                                    val spawnX = (-panOffsetPx.x / (density * scale)) + 40f
                                    val spawnY = (-panOffsetPx.y / (density * scale)) + 40f
                                    viewModel.addFloatingNode(spawnX, spawnY)
                                }
                            },
                            onEnterMultiSelect = {
                                if (!uiState.isLayoutLocked) viewModel.enterMultiSelectWith(null)
                            },
                            onOpenLayoutPicker = { showLayoutPicker = true },
                            onResetZoom = { fitVisibleMap(uiState.visibleNodes, animated = true) },
                            onOpenAiImport = {
                                val sel = uiState.selectedNode
                                onOpenAiImport(sel?.id, sel?.text)
                            },
                            onOpenAiExpand = {
                                val target = uiState.selectedNode ?: uiState.allNodes.firstOrNull { it.isMainRoot }
                                if (target != null) aiExpandTargetNode = target
                            },
                            onOpenAiSummarize = {
                                val target = uiState.selectedNode ?: uiState.allNodes.firstOrNull { it.isMainRoot }
                                if (target != null) aiSummarizeTargetNode = target
                            },
                            onToggleAutoNumbering = viewModel::toggleAutoNumbering,
                            onToggleShowSumRollup = viewModel::toggleShowSumRollup,
                            onToggleHandDrawnStyle = viewModel::toggleHandDrawnStyle,
                            onToggleAnimatedConnectors = viewModel::toggleAnimatedConnectors,
                            onOpenVisualGroups = {
                                editingGroup = null
                                showGroupSheet = true
                            },
                            onOpenFindReplace = viewModel::openSearchBar,
                            onEnterPresentation = viewModel::enterPresentationMode,
                            onEnterExplore = viewModel::enterExploreMode,
                            onFullView = viewModel::expandAllAndFit,
                            onEnterZenMode = viewModel::enterZenMode,
                            onEnterStudyMode = { showStudyMode = true },
                            hasSafetySnapshot = uiState.lastSnapshotMeta != null,
                            onRestoreSnapshot = { showRestoreSnapshotDialog = true },
                            onExportJson = { showExportSheet = true },
                        )
                        AnimatedVisibility(visible = uiState.isSearchOpen) {
                            InMapSearchBar(
                                query = uiState.searchQuery,
                                replaceQuery = uiState.replaceQuery,
                                caseSensitive = uiState.searchCaseSensitive,
                                selectedFilter = uiState.searchFilter,
                                matchCount = uiState.searchMatchNodeIds.size,
                                activeMatchIndex = uiState.activeSearchMatchIndex,
                                onQueryChanged = viewModel::onSearchQueryChanged,
                                onReplaceQueryChanged = viewModel::onReplaceQueryChanged,
                                onToggleCaseSensitive = viewModel::toggleSearchCaseSensitive,
                                onReplaceOne = { viewModel.replaceInMap(replaceAll = false) },
                                onReplaceAll = {
                                    if (viewModel.countReplaceableNodes() > 0) {
                                        showReplaceAllConfirm = true
                                    }
                                },
                                onFilterSelected = viewModel::onSearchFilterSelected,
                                onPrevMatch = viewModel::jumpToPreviousSearchMatch,
                                onNextMatch = viewModel::jumpToNextSearchMatch,
                                onClose = viewModel::closeSearch,
                            )
                        }
                    }
                }
            }
        }

        // Gesture hint when idle (not in Presentation/Zen)
        AnimatedVisibility(
            visible = !uiState.isPresentationMode &&
                !uiState.isExploreMode &&
                !uiState.isZenMode &&
                uiState.viewMode == MapViewMode.CANVAS &&
                uiState.layoutType != MapLayoutType.MATRIX &&
                uiState.selectedNodeIds.isEmpty() &&
                !uiState.isLinkMode &&
                uiState.visibleNodes.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 16.dp, bottom = 24.dp, end = 84.dp),
        ) {
            com.example.ui.theme.GlassSurface(
                shape = RoundedCornerShape(14.dp),
                borderWidth = 0.75.dp,
                elevation = 6.dp,
            ) {
                Text(
                    text = stringResource(
                        if (uiState.isLayoutLocked) R.string.canvas_locked_hint
                        else R.string.canvas_hint_bar
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        // Fit-to-Screen FAB
        val hasBottomBar = uiState.viewMode == MapViewMode.CANVAS &&
            !uiState.isLinkMode &&
            uiState.selectedNodeIds.isNotEmpty()
        val fitButtonBottomPadding by animateDpAsState(
            targetValue = if (hasBottomBar) 94.dp else 16.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "fit_fab_offset",
        )
        AnimatedVisibility(
            visible = !uiState.isPresentationMode &&
                !uiState.isExploreMode &&
                uiState.viewMode == MapViewMode.CANVAS &&
                uiState.layoutType != MapLayoutType.MATRIX,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = fitButtonBottomPadding),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                MiniMapNavigator(
                    expanded = showMiniMap,
                    nodes = uiState.visibleNodes,
                    measuredSizesDp = measuredSizes,
                    panOffsetPx = panOffsetPx,
                    scale = scale,
                    viewportSize = viewportSize,
                    onToggleExpanded = { showMiniMap = !showMiniMap },
                    onPanToWorldPoint = { wx, wy ->
                        cancelCameraAnimation()
                        panOffsetPx = Offset(-wx * density * scale, -wy * density * scale)
                    },
                )
                if (uiState.allNodes.any { it.isCollapsed }) {
                    com.example.ui.theme.GlassSurface(
                        shape = CircleShape,
                        strong = true,
                        accentColor = MaterialTheme.colorScheme.primary,
                        borderWidth = 0.75.dp,
                        elevation = if (extras.isDark) 12.dp else 6.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = viewModel::expandAllAndFit)
                            .testTag("full_view_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = stringResource(R.string.action_full_view),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.Center),
                        )
                    }
                }
                com.example.ui.theme.GlassSurface(
                    shape = CircleShape,
                    strong = true,
                    borderWidth = 0.75.dp,
                    elevation = if (extras.isDark) 12.dp else 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { fitVisibleMap(uiState.visibleNodes, animated = true) }
                        .testTag("fit_screen_fab"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CenterFocusStrong,
                        contentDescription = stringResource(R.string.action_fit_screen),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .size(21.dp)
                            .align(Alignment.Center),
                    )
                }
            }
        }

        // Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (hasBottomBar) 92.dp else 20.dp, start = 16.dp, end = 16.dp),
        )

        // Single-Select Contextual Bottom Toolbar
        val selectedSingle = if (
            !uiState.isPresentationMode &&
            !uiState.isExploreMode &&
            uiState.viewMode == MapViewMode.CANVAS &&
            !uiState.isMultiSelectMode &&
            !uiState.isLinkMode
        ) uiState.selectedNode else null

        AnimatedVisibility(
            visible = selectedSingle != null,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
            ) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            selectedSingle?.let { node ->
                ContextualToolbar(
                    isMainRootNode = node.isMainRoot,
                    isStandaloneNode = node.parentId == null,
                    hasChildren = node.id in uiState.nodeIdsWithChildren,
                    isCollapsed = node.isCollapsed,
                    hasNote = node.note.isNotBlank(),
                    isLayoutLocked = uiState.isLayoutLocked,
                    onAddChild = viewModel::addChildToSelected,
                    onAddSibling = viewModel::addSiblingToSelected,
                    onEdit = { nodeToEditText = node },
                    onNote = { noteTargetNode = node },
                    onDetails = { detailsTargetNodeId = node.id },
                    onAiExpand = { aiExpandTargetNode = node },
                    onFindGaps = { triggerFindGaps(node.id, AiChatScope.SELECTED_NODE) },
                    onGroup = { showGroupSheet = true },
                    onLink = viewModel::startLinkModeFromSelected,
                    onColor = { showColorSheet = true },
                    onShape = { showShapeSheet = true },
                    onToggleCollapse = { viewModel.toggleCollapse(node.id) },
                    onDelete = { showDeleteNodeDialog = true },
                )
            }
        }

        // Floating Ghost Nodes Action Bar (Accept All / Clear All)
        val ghostBarBottomPadding by animateDpAsState(
            targetValue = if (hasBottomBar) 96.dp else 20.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "ghost_bar_offset",
        )
        AnimatedVisibility(
            visible = uiState.ghostNodes.isNotEmpty() &&
                !uiState.isPresentationMode &&
                !uiState.isExploreMode &&
                uiState.viewMode == MapViewMode.CANVAS,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = ghostBarBottomPadding, start = 12.dp, end = 12.dp),
        ) {
            GhostNodesActionBar(
                count = uiState.ghostNodes.size,
                onAcceptAll = viewModel::acceptAllGhostNodes,
                onClearAll = { showClearGhostsDialog = true },
            )
        }

        // Multi-Select Contextual Bottom Bar
        AnimatedVisibility(
            visible = uiState.viewMode == MapViewMode.CANVAS && uiState.isMultiSelectMode && !uiState.isLinkMode,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
            ) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val deletableCount = uiState.selectedNodes.count { !it.isMainRoot }
            MultiSelectContextualToolbar(
                selectedCount = uiState.selectedNodeIds.size,
                canDeleteAny = deletableCount > 0,
                onColor = { showColorSheet = true },
                onShape = { showShapeSheet = true },
                onTag = { showBulkTagDialog = true },
                onMove = { showMoveParentDialog = true },
                onDuplicate = viewModel::duplicateSelectedNodes,
                onDelete = { showBatchDeleteDialog = true },
            )
        }

        // Full-Screen Study Mode Overlay (Flashcards + AI Quiz)
        AnimatedVisibility(
            visible = showStudyMode && uiState.map != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            uiState.map?.let { activeMap ->
                StudyModeOverlay(
                    mapTitle = activeMap.title,
                    nodes = uiState.allNodes,
                    checklistItems = uiState.allChecklistItems,
                    geminiClient = geminiClient,
                    onExit = { showStudyMode = false },
                )
            }
        }
    }

    // Dialogs & Bottom Sheets
    if (showRenameMapDialog && uiState.map != null) {
        MapTitleDialog(
            dialogTitle = stringResource(R.string.dialog_rename_map_title),
            confirmLabel = stringResource(R.string.action_save),
            initialTitle = uiState.map!!.title,
            onDismiss = { showRenameMapDialog = false },
            onConfirm = { newTitle ->
                showRenameMapDialog = false
                viewModel.renameMap(newTitle)
            },
        )
    }

    if (showLayoutPicker) {
        LayoutPickerBottomSheet(
            currentLayout = uiState.layoutType,
            onSelectLayout = { selected -> viewModel.applyLayout(selected) },
            currentConnectorStyle = uiState.connectorStyle,
            onSelectConnectorStyle = { style -> viewModel.updateConnectorStyle(style) },
            onDismiss = { showLayoutPicker = false },
        )
    }

    nodeToEditText?.let { target ->
        EditNodeTextDialog(
            initialText = target.text,
            onDismiss = { nodeToEditText = null },
            onConfirm = { newText ->
                nodeToEditText = null
                viewModel.updateNodeText(target.id, newText)
            },
        )
    }

    noteTargetNode?.let { target ->
        QuickNoteDialog(
            nodeTitle = target.text,
            initialNote = target.note,
            onDismiss = { noteTargetNode = null },
            onSave = { newNote ->
                noteTargetNode = null
                viewModel.updateNodeNote(target.id, newNote)
            },
        )
    }

    val detailsNode = detailsTargetNodeId?.let { id -> uiState.allNodes.firstOrNull { it.id == id } }
    if (detailsNode != null) {
        NodeDetailsBottomSheet(
            node = detailsNode,
            checklistItems = uiState.checklistByNodeId[detailsNode.id].orEmpty(),
            progress = uiState.progressByNodeId[detailsNode.id] ?: NodeProgress(0, 0, 0, 0),
            imageStorage = imageStorage,
            voiceNoteStorage = voiceNoteStorage,
            onSaveDetails = { emoji, note, url, tags, imgPath ->
                viewModel.updateNodeRichDetails(
                    nodeId = detailsNode.id,
                    iconEmoji = emoji,
                    note = note,
                    url = url,
                    tags = tags,
                    imagePath = imgPath,
                )
            },
            onSaveVoiceNote = { path, durationMs ->
                viewModel.updateNodeVoiceNote(detailsNode.id, path, durationMs)
            },
            onSetReminder = { triggerAtMs ->
                val mapId = uiState.map?.id ?: return@NodeDetailsBottomSheet
                val mapTitle = uiState.map?.title.orEmpty()
                viewModel.updateNodeReminder(detailsNode.id, triggerAtMs)
                val scheduled = NodeReminderScheduler.scheduleReminder(
                    context = context,
                    mapId = mapId,
                    nodeId = detailsNode.id,
                    nodeTitle = detailsNode.text,
                    mapTitle = mapTitle,
                    triggerAtMs = triggerAtMs,
                )
                scope.launch {
                    val msg = if (scheduled) {
                        context.getString(
                            R.string.reminder_scheduled_feedback,
                            NodeReminderScheduler.formatReminderDateTime(triggerAtMs),
                        )
                    } else {
                        context.getString(R.string.reminder_schedule_failed)
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            },
            onClearReminder = {
                NodeReminderScheduler.cancelReminder(context, detailsNode.id)
                viewModel.updateNodeReminder(detailsNode.id, null)
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.reminder_cleared_feedback))
                }
            },
            onSaveMath = { numericVal, unit ->
                viewModel.updateNodeMath(detailsNode.id, numericVal, unit)
            },
            hasChildren = detailsNode.id in uiState.nodeIdsWithChildren,
            onSaveTaskTracking = { priority, manualProgress, dueDateMs, isTaskDone, showSubtaskRollup ->
                viewModel.updateNodeTaskTracking(
                    nodeId = detailsNode.id,
                    priority = priority,
                    manualProgress = manualProgress,
                    dueDateMs = dueDateMs,
                    isTaskDone = isTaskDone,
                    showSubtaskRollup = showSubtaskRollup,
                )
            },
            onOpenInterMapLinkPicker = {
                interMapPickerNodeId = detailsNode.id
            },
            onJumpToLinkedNode = onJumpToMapNode,
            onAddChecklistItem = { text -> viewModel.addChecklistItem(detailsNode.id, text) },
            onToggleChecklistItem = { itemId, isDone -> viewModel.toggleChecklistItem(itemId, isDone) },
            onUpdateChecklistItemText = { itemId, text -> viewModel.updateChecklistItemText(itemId, text) },
            onMoveChecklistItem = { itemId, up -> viewModel.moveChecklistItem(detailsNode.id, itemId, up) },
            onDeleteChecklistItem = { itemId -> viewModel.deleteChecklistItem(itemId) },
            onOpenFullscreenImage = { path -> fullscreenImagePath = path },
            onDismiss = { detailsTargetNodeId = null },
        )
    }

    if (showGroupSheet) {
        VisualGroupSheet(
            selectedNodeIds = uiState.selectedNodeIds,
            allNodes = uiState.allNodes,
            existingGroups = uiState.groups,
            initialEditingGroup = editingGroup,
            onCreateGroup = { type, style, label, colorHex, memberIds ->
                viewModel.createVisualGroup(type, style, label, colorHex, memberIds)
            },
            onUpdateGroup = { groupId, type, style, label, colorHex, memberIds ->
                viewModel.updateVisualGroup(groupId, type, style, label, colorHex, memberIds)
            },
            onDeleteGroup = viewModel::deleteVisualGroup,
            onDismiss = {
                showGroupSheet = false
                editingGroup = null
            },
        )
    }

    if (showReplaceAllConfirm) {
        val affectedCount = remember(
            uiState.allNodes,
            uiState.searchQuery,
            uiState.searchCaseSensitive,
        ) { viewModel.countReplaceableNodes() }
        AlertDialog(
            onDismissRequest = { showReplaceAllConfirm = false },
            title = { Text(stringResource(R.string.dialog_replace_all_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.dialog_replace_all_body,
                        affectedCount,
                        uiState.searchQuery,
                        uiState.replaceQuery,
                    )
                )
            },
            dismissButton = {
                TextButton(onClick = { showReplaceAllConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReplaceAllConfirm = false
                        viewModel.replaceInMap(replaceAll = true)
                    },
                    modifier = Modifier.testTag("confirm_replace_all_button"),
                ) {
                    Text(stringResource(R.string.action_replace_all))
                }
            },
        )
    }

    interMapPickerNodeId?.let { sourceNodeId ->
        val srcNode = uiState.allNodes.firstOrNull { it.id == sourceNodeId }
        InterMapLinkPickerSheet(
            currentLinkedMapId = srcNode?.linkedMapId,
            currentLinkedNodeId = srcNode?.linkedNodeId,
            allMaps = uiState.allMaps,
            loadNodesForMap = { targetMapId -> viewModel.getNodesForMapOnce(targetMapId) },
            onSelectTarget = { targetMapId, targetNodeId ->
                viewModel.updateNodeInterMapLink(sourceNodeId, targetMapId, targetNodeId)
            },
            onClearLink = {
                viewModel.updateNodeInterMapLink(sourceNodeId, null, null)
            },
            onDismiss = { interMapPickerNodeId = null },
        )
    }

    aiExpandTargetNode?.let { target ->
        val parentText = target.parentId?.let { pId -> uiState.allNodes.firstOrNull { it.id == pId }?.text }
        AiExpandNodeSheet(
            nodeText = target.text,
            mapTitle = uiState.map?.title.orEmpty(),
            parentText = parentText,
            geminiClient = geminiClient,
            onAttachSelected = { items ->
                viewModel.attachAiExpandedChildren(target.id, items)
            },
            onDismiss = { aiExpandTargetNode = null },
        )
    }

    aiSummarizeTargetNode?.let { target ->
        val outline = remember(target.id, uiState.allNodes) {
            viewModel.buildBranchOutlineText(target.id)
        }
        AiSummarizeBranchSheet(
            branchTitle = target.text,
            branchOutline = outline,
            geminiClient = geminiClient,
            onSaveToNote = { summary -> viewModel.saveSummaryToNodeNote(target.id, summary) },
            onAddAsCallout = { summary ->
                viewModel.createVisualGroup(
                    type = NodeGroupType.CALLOUT,
                    style = NodeGroupStyle.SPEECH,
                    label = summary.take(80),
                    colorHex = "#6366F1",
                    memberNodeIds = listOf(target.id),
                )
            },
            onDismiss = { aiSummarizeTargetNode = null },
        )
    }

    editingLink?.let { link ->
        EditLinkBottomSheet(
            link = link,
            onSave = { updated -> viewModel.updateLink(updated) },
            onDelete = { viewModel.deleteLink(link.id) },
            onDismiss = { editingLink = null },
        )
    }

    fullscreenImagePath?.let { path ->
        FullScreenImageDialog(
            imagePath = path,
            imageStorage = imageStorage,
            onDismiss = { fullscreenImagePath = null },
        )
    }

    val sampleForSheet = uiState.selectedNodes.firstOrNull()
    if (showColorSheet && sampleForSheet != null) {
        val labelPreview = if (uiState.isMultiSelectMode && uiState.selectedNodeIds.size > 1) {
            "${uiState.selectedNodeIds.size} nodes"
        } else {
            sampleForSheet.text
        }
        ColorPickerBottomSheet(
            currentColorHex = sampleForSheet.colorHex,
            previewText = labelPreview,
            onSelectColor = viewModel::updateSelectedColor,
            onDismiss = { showColorSheet = false },
        )
    }

    if (showShapeSheet && sampleForSheet != null) {
        ShapePickerBottomSheet(
            currentShape = NodeShape.fromKey(sampleForSheet.shape),
            accentColorHex = sampleForSheet.colorHex,
            onSelectShape = viewModel::updateSelectedShape,
            onDismiss = { showShapeSheet = false },
        )
    }

    if (showBulkTagDialog && uiState.selectedNodeIds.isNotEmpty()) {
        BulkTagDialog(
            selectedCount = uiState.selectedNodeIds.size,
            onApplyTag = { tag, add -> viewModel.applyTagToSelected(tag, add) },
            onDismiss = { showBulkTagDialog = false },
        )
    }

    if (showMoveParentDialog && uiState.selectedNodeIds.isNotEmpty()) {
        MoveUnderParentDialog(
            allNodes = uiState.allNodes,
            selectedNodeIds = uiState.selectedNodeIds,
            onSelectParent = { newParentId -> viewModel.moveSelectedUnderParent(newParentId) },
            onDismiss = { showMoveParentDialog = false },
        )
    }

    val snapshotMeta = uiState.lastSnapshotMeta
    if (showRestoreSnapshotDialog && snapshotMeta != null) {
        RestoreSnapshotConfirmDialog(
            meta = snapshotMeta,
            onConfirm = { viewModel.restoreLastSafetySnapshot() },
            onDismiss = { showRestoreSnapshotDialog = false },
        )
    }

    val currentSingle = uiState.selectedNode
    if (showDeleteNodeDialog && currentSingle != null && !currentSingle.isMainRoot) {
        DeleteNodeConfirmDialog(
            nodeText = currentSingle.text,
            descendantCount = uiState.subtreeDescendantCount(currentSingle.id),
            onDismiss = { showDeleteNodeDialog = false },
            onConfirm = {
                showDeleteNodeDialog = false
                NodeGeometry.computeSubtreeIds(currentSingle.id, uiState.allNodes).forEach { id ->
                    NodeReminderScheduler.cancelReminder(context, id)
                }
                viewModel.deleteNode(currentSingle.id, fromOutline = false)
            },
        )
    }

    outlineDeleteTarget?.let { target ->
        DeleteNodeConfirmDialog(
            nodeText = target.text,
            descendantCount = uiState.subtreeDescendantCount(target.id),
            onDismiss = { outlineDeleteTarget = null },
            onConfirm = {
                outlineDeleteTarget = null
                NodeGeometry.computeSubtreeIds(target.id, uiState.allNodes).forEach { id ->
                    NodeReminderScheduler.cancelReminder(context, id)
                }
                viewModel.deleteNode(target.id, fromOutline = true)
            },
        )
    }

    if (showBatchDeleteDialog && uiState.selectedNodeIds.isNotEmpty()) {
        BatchDeleteConfirmDialog(
            deleteCount = uiState.batchDeleteTargetCount(),
            rootIncluded = uiState.selectedContainsMainRoot,
            onDismiss = { showBatchDeleteDialog = false },
            onConfirm = {
                showBatchDeleteDialog = false
                uiState.selectedNodes.filter { !it.isMainRoot }.forEach { node ->
                    NodeGeometry.computeSubtreeIds(node.id, uiState.allNodes).forEach { id ->
                        NodeReminderScheduler.cancelReminder(context, id)
                    }
                }
                viewModel.deleteSelectedNodes()
            },
        )
    }

    if (showExportSheet && uiState.map != null) {
        ExportMapBottomSheet(
            map = uiState.map!!,
            allNodes = uiState.allNodes,
            links = uiState.links,
            progressByNodeId = uiState.progressByNodeId,
            checklistCount = uiState.allChecklistItems.size,
            includeDotGrid = uiState.showDotGrid,
            loadExportJson = { viewModel.buildExportJson() },
            loadExportMarkdown = { options -> viewModel.buildExportMarkdown(options) },
            loadExportSvg = { lightBg -> viewModel.buildExportSvg(lightBg) },
            loadExportCsv = { viewModel.buildExportCsv() },
            loadExportOpml = { viewModel.buildExportOpml() },
            loadExportFreeMind = { viewModel.buildExportFreeMind() },
            onFeedback = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { showExportSheet = false },
        )
    }

    if (showClearGhostsDialog && uiState.ghostNodes.isNotEmpty()) {
        ClearGhostNodesConfirmDialog(
            count = uiState.ghostNodes.size,
            onConfirm = viewModel::clearAllGhostNodes,
            onDismiss = { showClearGhostsDialog = false },
        )
    }

    val chatActiveMap = uiState.map
    if (showAiChatSheet && chatActiveMap != null) {
        AiChatSheet(
            mapId = chatActiveMap.id,
            mapTitle = chatActiveMap.title,
            nodes = uiState.allNodes,
            checklistByNodeId = uiState.checklistByNodeId,
            selectedNode = uiState.selectedNode,
            geminiClient = geminiClient,
            chatHistoryStorage = chatHistoryStorage,
            onApplySuggestedNodes = viewModel::applyChatSuggestedNodes,
            onTriggerFindGaps = { targetNodeId, scopeMode ->
                showAiChatSheet = false
                triggerFindGaps(targetNodeId, scopeMode)
            },
            onDismiss = { showAiChatSheet = false },
        )
    }
}

@Composable
private fun CanvasPrimaryTopBar(
    title: String,
    viewMode: MapViewMode,
    isSearchOpen: Boolean,
    isFindingGaps: Boolean,
    onBack: () -> Unit,
    onTitleClick: () -> Unit,
    onOpenAiChat: () -> Unit,
    onToggleSearch: () -> Unit,
    onSelectViewMode: (MapViewMode) -> Unit,
) {
    val extras = MindFlowTheme.extras

    com.example.ui.theme.GlassSurface(
        shape = RoundedCornerShape(22.dp),
        strong = true,
        borderWidth = 0.75.dp,
        elevation = if (extras.isDark) 14.dp else 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("canvas_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onTitleClick)
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("canvas_title_button"),
            ) {
                Text(
                    text = title.ifBlank { stringResource(R.string.app_name) },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }

            IconButton(
                onClick = onOpenAiChat,
                modifier = Modifier.testTag("canvas_ai_chat_button"),
            ) {
                if (isFindingGaps) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Forum,
                        contentDescription = stringResource(R.string.ai_chat_action_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier.testTag("in_map_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.action_in_map_search),
                    tint = if (isSearchOpen) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp),
                )
            }

            // Segmented Canvas ↔ Outline Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.padding(end = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(2.dp),
                ) {
                    val canvasActive = viewMode == MapViewMode.CANVAS
                    val outlineActive = viewMode == MapViewMode.OUTLINE

                    IconButton(
                        onClick = { onSelectViewMode(MapViewMode.CANVAS) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (canvasActive) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            .testTag("view_toggle_canvas"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Hub,
                            contentDescription = stringResource(R.string.action_view_canvas),
                            tint = if (canvasActive) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = { onSelectViewMode(MapViewMode.OUTLINE) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (outlineActive) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            .testTag("view_toggle_outline"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = stringResource(R.string.action_view_outline),
                            tint = if (outlineActive) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasUtilityBar(
    layoutType: MapLayoutType,
    viewMode: MapViewMode,
    canUndo: Boolean,
    canRedo: Boolean,
    isLayoutLocked: Boolean,
    autoNumbering: Boolean,
    showSumRollup: Boolean,
    handDrawnStyle: Boolean,
    animatedConnectors: Boolean,
    zoomPercent: Int,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleLock: () -> Unit,
    onAddFloatingNode: () -> Unit,
    onEnterMultiSelect: () -> Unit,
    onOpenLayoutPicker: () -> Unit,
    onResetZoom: () -> Unit,
    onOpenAiImport: () -> Unit,
    onOpenAiExpand: () -> Unit,
    onOpenAiSummarize: () -> Unit,
    onToggleAutoNumbering: () -> Unit,
    onToggleShowSumRollup: () -> Unit,
    onToggleHandDrawnStyle: () -> Unit,
    onToggleAnimatedConnectors: () -> Unit,
    onOpenVisualGroups: () -> Unit,
    onOpenFindReplace: () -> Unit,
    onEnterPresentation: () -> Unit,
    onEnterExplore: () -> Unit,
    onFullView: () -> Unit,
    onEnterZenMode: () -> Unit,
    onEnterStudyMode: () -> Unit,
    hasSafetySnapshot: Boolean,
    onRestoreSnapshot: () -> Unit,
    onExportJson: () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val zoomDesc = stringResource(R.string.cd_reset_zoom, zoomPercent)
    var overflowExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.example.ui.theme.GlassSurface(
            shape = RoundedCornerShape(18.dp),
            strong = true,
            borderWidth = 0.75.dp,
            elevation = if (extras.isDark) 10.dp else 6.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo && !isLayoutLocked,
                    modifier = Modifier
                        .alpha(if (canUndo && !isLayoutLocked) 1f else 0.35f)
                        .testTag("undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo && !isLayoutLocked,
                    modifier = Modifier
                        .alpha(if (canRedo && !isLayoutLocked) 1f else 0.35f)
                        .testTag("redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onToggleLock,
                    modifier = Modifier.testTag("lock_layout_button"),
                ) {
                    Icon(
                        imageVector = if (isLayoutLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = stringResource(
                            if (isLayoutLocked) R.string.action_unlock_layout else R.string.action_lock_layout
                        ),
                        tint = if (isLayoutLocked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (viewMode == MapViewMode.CANVAS) {
                    IconButton(
                        onClick = onEnterExplore,
                        modifier = Modifier.testTag("explore_mode_toggle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Explore,
                            contentDescription = stringResource(R.string.cd_enter_explore_mode),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (viewMode == MapViewMode.CANVAS) {
                    IconButton(
                        onClick = onAddFloatingNode,
                        enabled = !isLayoutLocked,
                        modifier = Modifier
                            .alpha(if (isLayoutLocked) 0.35f else 1f)
                            .testTag("add_floating_node_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NoteAdd,
                            contentDescription = stringResource(R.string.action_add_floating),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onEnterMultiSelect,
                        enabled = !isLayoutLocked,
                        modifier = Modifier
                            .alpha(if (isLayoutLocked) 0.35f else 1f)
                            .testTag("multi_select_toggle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Checklist,
                            contentDescription = stringResource(R.string.action_multi_select),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        com.example.ui.theme.GlassSurface(
            shape = RoundedCornerShape(18.dp),
            strong = true,
            borderWidth = 0.75.dp,
            elevation = if (extras.isDark) 10.dp else 6.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenLayoutPicker)
                        .padding(horizontal = 10.dp)
                        .testTag("layout_picker_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountTree,
                        contentDescription = stringResource(R.string.action_layout),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = layoutType.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }

                if (viewMode == MapViewMode.CANVAS && layoutType != MapLayoutType.MATRIX) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(extras.subtleBorder),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onResetZoom)
                            .padding(horizontal = 10.dp)
                            .semantics { contentDescription = zoomDesc }
                            .testTag("zoom_indicator_button"),
                    ) {
                        Text(
                            text = "$zoomPercent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(extras.subtleBorder),
                )

                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.testTag("canvas_overflow_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_canvas_more),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ai_expand_node_title)) },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onOpenAiExpand()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ai_summarize_branch_title)) },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onOpenAiSummarize()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_import_expand)) },
                            leadingIcon = { Icon(Icons.Outlined.DataObject, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onOpenAiImport()
                            },
                            modifier = Modifier.testTag("canvas_menu_ai_import"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_find_replace)) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onOpenFindReplace()
                            },
                            modifier = Modifier.testTag("canvas_menu_find_replace"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sheet_group_title)) },
                            leadingIcon = { Icon(Icons.Outlined.Workspaces, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onOpenVisualGroups()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${if (autoNumbering) "✓ " else ""}${stringResource(R.string.toggle_auto_numbering)}"
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.FormatListNumbered, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onToggleAutoNumbering()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${if (showSumRollup) "✓ " else ""}${stringResource(R.string.toggle_sum_rollup)}"
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Functions, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onToggleShowSumRollup()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${if (handDrawnStyle) "✓ " else ""}${stringResource(R.string.toggle_hand_drawn)}"
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Brush, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onToggleHandDrawnStyle()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${if (animatedConnectors) "✓ " else ""}${stringResource(R.string.toggle_animated_connectors)}"
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Timeline, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onToggleAnimatedConnectors()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_expand_all)) },
                            leadingIcon = { Icon(Icons.Outlined.UnfoldMore, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onFullView()
                            },
                            modifier = Modifier.testTag("canvas_menu_full_view"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mode_explore)) },
                            leadingIcon = { Icon(Icons.Outlined.Explore, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onEnterExplore()
                            },
                            modifier = Modifier.testTag("canvas_menu_explore"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mode_presentation)) },
                            leadingIcon = { Icon(Icons.Outlined.Slideshow, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onEnterPresentation()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mode_zen)) },
                            leadingIcon = { Icon(Icons.Outlined.SelfImprovement, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onEnterZenMode()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.study_mode_title)) },
                            leadingIcon = { Icon(Icons.Outlined.School, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onEnterStudyMode()
                            },
                            modifier = Modifier.testTag("canvas_menu_study_mode"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.snapshot_restore_menu)) },
                            leadingIcon = { Icon(Icons.Outlined.Restore, contentDescription = null) },
                            enabled = hasSafetySnapshot,
                            onClick = {
                                overflowExpanded = false
                                onRestoreSnapshot()
                            },
                            modifier = Modifier.testTag("canvas_menu_restore_snapshot"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export)) },
                            leadingIcon = { Icon(Icons.Outlined.DataObject, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onExportJson()
                            },
                            modifier = Modifier.testTag("canvas_menu_export_json"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InMapSearchBar(
    query: String,
    replaceQuery: String,
    caseSensitive: Boolean,
    selectedFilter: MapSearchFilter,
    matchCount: Int,
    activeMatchIndex: Int,
    onQueryChanged: (String) -> Unit,
    onReplaceQueryChanged: (String) -> Unit,
    onToggleCaseSensitive: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onFilterSelected: (MapSearchFilter) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
) {
    val extras = MindFlowTheme.extras

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = extras.toolbarSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, extras.subtleBorder),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("in_map_search_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChanged,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_in_map_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("in_map_search_input"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (matchCount > 0) "${activeMatchIndex + 1}/$matchCount" else "0/0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(
                    onClick = onPrevMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.testTag("search_prev_match"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_prev_match),
                    )
                }
                IconButton(
                    onClick = onNextMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.testTag("search_next_match"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.action_next_match),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("search_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                    )
                }
            }

            // Find & Replace bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceQueryChanged,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_replace_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("in_map_replace_input"),
                )
                FilterChip(
                    selected = caseSensitive,
                    onClick = onToggleCaseSensitive,
                    label = {
                        Text(
                            text = stringResource(R.string.search_case_sensitive_label),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = Modifier.testTag("search_case_sensitive_chip"),
                )
                TextButton(
                    onClick = onReplaceOne,
                    enabled = query.isNotBlank() && matchCount > 0,
                    modifier = Modifier.testTag("search_replace_one_button"),
                ) {
                    Text(stringResource(R.string.action_replace), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = onReplaceAll,
                    enabled = query.isNotBlank() && matchCount > 0,
                    modifier = Modifier.testTag("search_replace_all_button"),
                ) {
                    Text(stringResource(R.string.action_replace_all), style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapSearchFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = filter == selectedFilter,
                        onClick = { onFilterSelected(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkModeBanner(onCancel: () -> Unit) {
    com.example.ui.theme.GlassSurface(
        shape = RoundedCornerShape(20.dp),
        strong = true,
        accentColor = MaterialTheme.colorScheme.secondary,
        borderWidth = 1.dp,
        elevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("link_mode_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.banner_link_mode),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_link_mode_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun MultiSelectTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
) {
    val extras = MindFlowTheme.extras

    com.example.ui.theme.GlassSurface(
        shape = RoundedCornerShape(22.dp),
        strong = true,
        accentColor = MaterialTheme.colorScheme.primary,
        borderWidth = 1.dp,
        elevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("multiselect_top_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("multiselect_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_clear_selection),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.multi_select_count, selectedCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
                onClick = onSelectAll,
                modifier = Modifier.testTag("multiselect_select_all_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SelectAll,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_select_all))
            }

            TextButton(
                onClick = onClear,
                modifier = Modifier.testTag("multiselect_clear_button"),
            ) {
                Text(stringResource(R.string.action_clear_selection))
            }
        }
    }
}
