package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConnectorStyle
import com.example.data.local.LinkLineStyle
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.data.network.AiTopicSuggestion
import com.example.data.repository.MindFlowRepository
import com.example.domain.ai.AiSuggestedNodeEdit
import com.example.domain.ai.GhostNodeDraft
import com.example.domain.ai.GhostNodeItem
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.backup.MapSafetySnapshotStorage
import com.example.domain.backup.SafetySnapshotMeta
import com.example.domain.content.NodeGroupIdsCodec
import com.example.domain.content.NodeMathHelper
import com.example.domain.content.NodeMathSummary
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeProgressCalculator
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.ExploreRevealHelper
import com.example.domain.layout.ExploreSessionState
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.WorldPoint
import com.example.domain.layout.WorldSizeDp
import com.example.domain.undo.MapSnapshot
import com.example.domain.undo.UndoRedoManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MapViewMode {
    CANVAS,
    OUTLINE,
}

enum class MapSearchFilter(val label: String) {
    ALL("All"),
    URGENT("Urgent"),
    PENDING("Pending"),
    DONE("Done"),
    HAS_NOTES("Has Notes"),
    HAS_TASKS("Has Tasks"),
}

data class OutlineRow(
    val node: NodeEntity,
    val depth: Int,
    val hasChildren: Boolean,
    val hiddenDescendantCount: Int,
    val canIndent: Boolean,
    val canOutdent: Boolean,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
    val ancestorColors: List<String>,
    val progress: NodeProgress,
    val tags: List<String>,
)

data class CanvasUiState(
    val map: MindMapEntity? = null,
    val layoutType: MapLayoutType = MapLayoutType.TREE_RIGHT,
    val connectorStyle: ConnectorStyle = ConnectorStyle.CURVED,
    val viewMode: MapViewMode = MapViewMode.CANVAS,
    val allNodes: List<NodeEntity> = emptyList(),
    val visibleNodes: List<NodeEntity> = emptyList(),
    val checklistByNodeId: Map<Long, List<NodeChecklistItemEntity>> = emptyMap(),
    val allChecklistItems: List<NodeChecklistItemEntity> = emptyList(),
    val progressByNodeId: Map<Long, NodeProgress> = emptyMap(),
    val links: List<NodeLinkEntity> = emptyList(),
    val groups: List<NodeGroupEntity> = emptyList(),
    val allMaps: List<MindMapEntity> = emptyList(),
    val autoNumbers: Map<Long, String> = emptyMap(),
    val sumRollups: Map<Long, NodeMathSummary> = emptyMap(),
    val linkedNodeIds: Set<Long> = emptySet(),
    val outlineRows: List<OutlineRow> = emptyList(),
    val hiddenCounts: Map<Long, Int> = emptyMap(),
    val nodeIdsWithChildren: Set<Long> = emptySet(),
    val isMultiSelectMode: Boolean = false,
    val selectedNodeIds: Set<Long> = emptySet(),
    val linkSourceNodeId: Long? = null,
    val dragOffsetsDp: Map<Long, WorldPoint> = emptyMap(),
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val replaceQuery: String = "",
    val searchCaseSensitive: Boolean = false,
    val searchFilter: MapSearchFilter = MapSearchFilter.ALL,
    val searchMatchNodeIds: List<Long> = emptyList(),
    val activeSearchMatchIndex: Int = -1,
    val highlightedNodeId: Long? = null,
    val isLayoutLocked: Boolean = false,
    val isPresentationMode: Boolean = false,
    val presentationSlideIndex: Int = 0,
    val presentationSlides: List<Long> = emptyList(),
    val isExploreMode: Boolean = false,
    val exploreState: ExploreSessionState = ExploreSessionState(),
    val isZenMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showDotGrid: Boolean = true,
    val lastSnapshotMeta: SafetySnapshotMeta? = null,
    val ghostNodes: List<GhostNodeItem> = emptyList(),
    val isFindingGaps: Boolean = false,
    val isLoading: Boolean = true,
) {
    val selectedNodeId: Long?
        get() = if (!isMultiSelectMode) selectedNodeIds.firstOrNull() else null

    val selectedNode: NodeEntity?
        get() = selectedNodeId?.let { id -> allNodes.firstOrNull { it.id == id } }

    val selectedNodes: List<NodeEntity>
        get() = allNodes.filter { it.id in selectedNodeIds }

    val selectedContainsMainRoot: Boolean
        get() = selectedNodes.any { it.isMainRoot }

    val isLinkMode: Boolean
        get() = linkSourceNodeId != null

    val activeSearchMatchNodeId: Long?
        get() = searchMatchNodeIds.getOrNull(activeSearchMatchIndex)

    fun subtreeDescendantCount(nodeId: Long): Int {
        return (NodeGeometry.computeSubtreeIds(nodeId, allNodes).size - 1).coerceAtLeast(0)
    }

    fun batchDeleteTargetCount(): Int {
        val deletable = selectedNodes.filter { !it.isMainRoot }
        val unique = mutableSetOf<Long>()
        deletable.forEach { target ->
            unique.addAll(NodeGeometry.computeSubtreeIds(target.id, allNodes))
        }
        return unique.size
    }
}

sealed interface CanvasEvent {
    data object FitToScreen : CanvasEvent
    data class ShowSnackbar(val message: String) : CanvasEvent
    data class ShowUndoSnackbar(val message: String) : CanvasEvent
    data class SyncReminders(val previousNodes: List<NodeEntity>, val currentNodes: List<NodeEntity>) : CanvasEvent
    data class CenterOnNode(val nodeId: Long, val minZoom: Float = 0.9f) : CanvasEvent
}

private data class CanvasControlState(
    val viewMode: MapViewMode = MapViewMode.CANVAS,
    val isMultiSelectMode: Boolean = false,
    val selectedNodeIds: Set<Long> = emptySet(),
    val linkSourceNodeId: Long? = null,
    val dragOffsetsDp: Map<Long, WorldPoint> = emptyMap(),
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val replaceQuery: String = "",
    val searchCaseSensitive: Boolean = false,
    val searchFilter: MapSearchFilter = MapSearchFilter.ALL,
    val activeSearchMatchIndex: Int = 0,
    val highlightedNodeId: Long? = null,
    val isLayoutLocked: Boolean = false,
    val isPresentationMode: Boolean = false,
    val presentationSlideIndex: Int = 0,
    val isExploreMode: Boolean = false,
    val exploreState: ExploreSessionState = ExploreSessionState(),
    val isZenMode: Boolean = false,
    val historyVersion: Int = 0,
    val lastSnapshotMeta: SafetySnapshotMeta? = null,
    val ghostNodes: List<GhostNodeItem> = emptyList(),
    val isFindingGaps: Boolean = false,
)

class CanvasViewModel(
    private val mapId: Long,
    private val repository: MindFlowRepository,
    private val safetySnapshotStorage: MapSafetySnapshotStorage? = null,
) : ViewModel() {

    private val undoManager = UndoRedoManager(maxHistory = 30)
    private val _controlState = MutableStateFlow(CanvasControlState())
    private val _measuredSizesDp = mutableMapOf<Long, WorldSizeDp>()

    private var preDragSnapshot: MapSnapshot? = null
    private var needsRelayoutOnCanvasReturn: Boolean = false

    private val _events = MutableSharedFlow<CanvasEvent>(extraBufferCapacity = 10)
    val events: SharedFlow<CanvasEvent> = _events.asSharedFlow()

    init {
        if (safetySnapshotStorage != null) {
            viewModelScope.launch {
                val meta = safetySnapshotStorage.getSnapshotMeta(mapId)
                _controlState.update { it.copy(lastSnapshotMeta = meta) }
            }
        }
    }

    private val extraMetaFlow = combine(
        repository.observeGroups(mapId),
        repository.observeAllMaps(),
        repository.settingsFlow,
    ) { groups, allMaps, settings -> Triple(groups, allMaps, settings.showDotGrid) }

    val uiState: StateFlow<CanvasUiState> = combine(
        repository.observeMap(mapId),
        repository.observeNodes(mapId),
        repository.observeChecklistItems(mapId),
        repository.observeLinks(mapId),
        combine(_controlState, extraMetaFlow) { control, meta -> control to meta },
    ) { map, nodes, checklistItems, links, (control, meta) ->
        val (groups, allMaps, showDotGrid) = meta
        val layoutType = MapLayoutType.fromKey(map?.layoutType)
        val connectorStyle = ConnectorStyle.fromKey(map?.connectorStyle)
        val reconciledExplore = if (control.isExploreMode) {
            ExploreRevealHelper.reconcileWithNodes(control.exploreState, nodes)
        } else {
            control.exploreState
        }
        val (visibleNodes, hiddenCounts) = if (control.isExploreMode) {
            val proj = ExploreRevealHelper.project(
                allNodes = nodes,
                revealedIds = reconciledExplore.revealedIds,
                layoutType = layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            proj.visibleNodes to proj.hiddenCounts
        } else {
            val visibleIds = NodeGeometry.computeVisibleNodeIds(nodes)
            nodes.filter { it.id in visibleIds } to NodeGeometry.computeHiddenDescendantCounts(nodes)
        }
        val withChildren = nodes.mapNotNull { it.parentId }.toSet()
        val checklistByNodeId = checklistItems.groupBy { it.nodeId }
        val progressByNodeId = NodeProgressCalculator.compute(nodes, checklistByNodeId)
        val autoNumbers = NodeMathHelper.computeAutoNumbers(nodes)
        val sumRollups = NodeMathHelper.computeSumRollups(nodes)
        val presentationSlides = buildPresentationSlideOrder(nodes)
        val linkedIds = buildSet {
            links.forEach {
                add(it.fromNodeId)
                add(it.toNodeId)
            }
        }

        val effectiveSelected = control.selectedNodeIds.filterTo(mutableSetOf()) { id ->
            visibleNodes.any { it.id == id }
        }
        val effectiveMulti = control.isMultiSelectMode && effectiveSelected.isNotEmpty()
        val effectiveLinkSource = control.linkSourceNodeId?.takeIf { id -> nodes.any { it.id == id } }

        val matchIds = if (control.isSearchOpen &&
            (control.searchQuery.isNotBlank() || control.searchFilter != MapSearchFilter.ALL)
        ) {
            computeSearchMatches(
                nodes = nodes,
                checklistByNodeId = checklistByNodeId,
                query = control.searchQuery,
                filter = control.searchFilter,
                caseSensitive = control.searchCaseSensitive,
            )
        } else {
            emptyList()
        }
        val clampedMatchIdx = if (matchIds.isEmpty()) -1
        else control.activeSearchMatchIndex.coerceIn(0, matchIds.lastIndex)

        val outlineRows = buildOutlineRows(
            nodes = nodes,
            withChildren = withChildren,
            hiddenCounts = hiddenCounts,
            progressByNodeId = progressByNodeId,
        )

        val clampedSlide = if (presentationSlides.isEmpty()) 0
        else control.presentationSlideIndex.coerceIn(0, presentationSlides.lastIndex)

        CanvasUiState(
            map = map,
            layoutType = layoutType,
            connectorStyle = connectorStyle,
            viewMode = control.viewMode,
            allNodes = nodes,
            visibleNodes = visibleNodes,
            checklistByNodeId = checklistByNodeId,
            allChecklistItems = checklistItems,
            progressByNodeId = progressByNodeId,
            links = links,
            groups = groups,
            allMaps = allMaps,
            autoNumbers = autoNumbers,
            sumRollups = sumRollups,
            linkedNodeIds = linkedIds,
            outlineRows = outlineRows,
            hiddenCounts = hiddenCounts,
            nodeIdsWithChildren = withChildren,
            isMultiSelectMode = effectiveMulti,
            selectedNodeIds = effectiveSelected,
            linkSourceNodeId = effectiveLinkSource,
            dragOffsetsDp = control.dragOffsetsDp,
            isSearchOpen = control.isSearchOpen,
            searchQuery = control.searchQuery,
            replaceQuery = control.replaceQuery,
            searchCaseSensitive = control.searchCaseSensitive,
            searchFilter = control.searchFilter,
            searchMatchNodeIds = matchIds,
            activeSearchMatchIndex = clampedMatchIdx,
            highlightedNodeId = control.highlightedNodeId,
            isLayoutLocked = control.isLayoutLocked,
            isPresentationMode = control.isPresentationMode,
            presentationSlideIndex = clampedSlide,
            presentationSlides = presentationSlides,
            isExploreMode = control.isExploreMode,
            exploreState = reconciledExplore,
            isZenMode = control.isZenMode,
            canUndo = undoManager.canUndo,
            canRedo = undoManager.canRedo,
            showDotGrid = showDotGrid,
            lastSnapshotMeta = control.lastSnapshotMeta,
            ghostNodes = control.ghostNodes,
            isFindingGaps = control.isFindingGaps,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CanvasUiState(isLoading = true),
    )

    private fun currentSnapshot(): MapSnapshot? {
        val state = uiState.value
        val map = state.map ?: return null
        return MapSnapshot(
            layoutType = map.layoutType,
            nodes = state.allNodes,
            checklistItems = state.allChecklistItems,
            links = state.links,
            groups = state.groups,
            connectorStyle = map.connectorStyle,
        )
    }

    private fun recordUndoPoint() {
        currentSnapshot()?.let { snap ->
            undoManager.recordBeforeMutation(snap)
            bumpHistory()
        }
    }

    private fun bumpHistory() {
        _controlState.update { it.copy(historyVersion = it.historyVersion + 1) }
    }

    fun updateMeasuredSize(nodeId: Long, sizeDp: WorldSizeDp) {
        if (sizeDp.widthDp > 0f && sizeDp.heightDp > 0f) {
            _measuredSizesDp[nodeId] = sizeDp
        }
    }

    fun setViewMode(mode: MapViewMode) {
        if (_controlState.value.viewMode == mode) return
        _controlState.update {
            it.copy(
                viewMode = mode,
                isMultiSelectMode = if (mode == MapViewMode.OUTLINE) false else it.isMultiSelectMode,
                linkSourceNodeId = if (mode == MapViewMode.OUTLINE) null else it.linkSourceNodeId,
            )
        }
        if (mode == MapViewMode.CANVAS && needsRelayoutOnCanvasReturn) {
            needsRelayoutOnCanvasReturn = false
            val layout = uiState.value.layoutType
            viewModelScope.launch {
                repository.applyLayout(mapId, layout, _measuredSizesDp.toMap())
                _events.tryEmit(CanvasEvent.FitToScreen)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Selection & Cross-Link Target Picking
    // -------------------------------------------------------------------------
    fun selectNode(nodeId: Long?) {
        val currentLinkSource = _controlState.value.linkSourceNodeId
        if (currentLinkSource != null) {
            if (nodeId == null) {
                cancelLinkMode()
            } else if (nodeId == currentLinkSource) {
                _events.tryEmit(CanvasEvent.ShowSnackbar("Select a different node to link."))
            } else {
                createLink(currentLinkSource, nodeId)
            }
            return
        }

        _controlState.update { state ->
            if (nodeId == null) {
                state.copy(isMultiSelectMode = false, selectedNodeIds = emptySet())
            } else if (state.isMultiSelectMode) {
                val updated = state.selectedNodeIds.toMutableSet()
                if (!updated.add(nodeId)) updated.remove(nodeId)
                state.copy(
                    selectedNodeIds = updated,
                    isMultiSelectMode = updated.isNotEmpty(),
                )
            } else {
                state.copy(selectedNodeIds = setOf(nodeId))
            }
        }
    }

    fun startLinkModeFromSelected() {
        val sourceId = uiState.value.selectedNodeId ?: return
        _controlState.update {
            it.copy(
                isMultiSelectMode = false,
                linkSourceNodeId = sourceId,
            )
        }
    }

    fun cancelLinkMode() {
        _controlState.update { it.copy(linkSourceNodeId = null) }
    }

    private fun createLink(fromNodeId: Long, toNodeId: Long) {
        recordUndoPoint()
        _controlState.update { it.copy(linkSourceNodeId = null, selectedNodeIds = setOf(toNodeId)) }
        viewModelScope.launch {
            val id = repository.addLink(
                mapId = mapId,
                fromNodeId = fromNodeId,
                toNodeId = toNodeId,
                label = "",
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#38BDF8",
            )
            if (id == null) {
                undoManager.discardLastUndo()
                bumpHistory()
                _events.tryEmit(CanvasEvent.ShowSnackbar("These nodes are already linked."))
            } else {
                _events.tryEmit(CanvasEvent.ShowSnackbar("Link created. Tap its midpoint pill to edit."))
            }
        }
    }

    fun updateLink(link: NodeLinkEntity) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateLink(link)
        }
    }

    fun deleteLink(linkId: Long) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.deleteLink(mapId, linkId)
        }
    }

    fun enterMultiSelectWith(nodeId: Long? = null) {
        _controlState.update { state ->
            if (state.isMultiSelectMode && nodeId == null) {
                state.copy(isMultiSelectMode = false, selectedNodeIds = emptySet())
            } else {
                val seed = when {
                    nodeId != null -> setOf(nodeId)
                    state.selectedNodeIds.isNotEmpty() -> state.selectedNodeIds
                    else -> uiState.value.visibleNodes.firstOrNull()?.id?.let(::setOf) ?: emptySet()
                }
                state.copy(
                    isMultiSelectMode = seed.isNotEmpty(),
                    selectedNodeIds = seed,
                    linkSourceNodeId = null,
                )
            }
        }
    }

    fun selectAllVisible() {
        val allVisibleIds = uiState.value.visibleNodes.mapTo(mutableSetOf()) { it.id }
        _controlState.update {
            it.copy(
                isMultiSelectMode = allVisibleIds.isNotEmpty(),
                selectedNodeIds = allVisibleIds,
            )
        }
    }

    fun clearSelection() {
        _controlState.update {
            it.copy(isMultiSelectMode = false, selectedNodeIds = emptySet(), linkSourceNodeId = null)
        }
    }

    // -------------------------------------------------------------------------
    // In-Map Search & Filter
    // -------------------------------------------------------------------------
    fun toggleSearch() {
        _controlState.update { state ->
            val nextOpen = !state.isSearchOpen
            state.copy(
                isSearchOpen = nextOpen,
                searchQuery = if (!nextOpen) "" else state.searchQuery,
                searchFilter = if (!nextOpen) MapSearchFilter.ALL else state.searchFilter,
                activeSearchMatchIndex = 0,
                highlightedNodeId = null,
            )
        }
    }

    fun closeSearch() {
        _controlState.update {
            it.copy(
                isSearchOpen = false,
                searchQuery = "",
                searchFilter = MapSearchFilter.ALL,
                activeSearchMatchIndex = 0,
                highlightedNodeId = null,
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _controlState.update { it.copy(searchQuery = query, activeSearchMatchIndex = 0) }
    }

    fun openSearchBar() {
        _controlState.update { it.copy(isSearchOpen = true) }
    }

    fun toggleSearchCaseSensitive() {
        _controlState.update {
            it.copy(searchCaseSensitive = !it.searchCaseSensitive, activeSearchMatchIndex = 0)
        }
    }

    fun onSearchFilterSelected(filter: MapSearchFilter) {
        _controlState.update { it.copy(searchFilter = filter, activeSearchMatchIndex = 0) }
    }

    fun jumpToNextSearchMatch() {
        val matches = uiState.value.searchMatchNodeIds
        if (matches.isEmpty()) return
        val nextIndex = (uiState.value.activeSearchMatchIndex + 1).mod(matches.size)
        focusSearchMatch(nextIndex, matches[nextIndex])
    }

    fun jumpToPreviousSearchMatch() {
        val matches = uiState.value.searchMatchNodeIds
        if (matches.isEmpty()) return
        val prevIndex = (uiState.value.activeSearchMatchIndex - 1).mod(matches.size)
        focusSearchMatch(prevIndex, matches[prevIndex])
    }

    private fun focusSearchMatch(index: Int, nodeId: Long) {
        _controlState.update {
            it.copy(
                activeSearchMatchIndex = index,
                selectedNodeIds = setOf(nodeId),
                isMultiSelectMode = false,
                highlightedNodeId = nodeId,
            )
        }
        viewModelScope.launch {
            repository.expandAncestorsOf(mapId, nodeId)
            delay(80)
            _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = nodeId, minZoom = 0.9f))
            delay(1800)
            _controlState.update { state ->
                if (state.highlightedNodeId == nodeId) state.copy(highlightedNodeId = null) else state
            }
        }
    }

    private fun computeSearchMatches(
        nodes: List<NodeEntity>,
        checklistByNodeId: Map<Long, List<NodeChecklistItemEntity>>,
        query: String,
        filter: MapSearchFilter,
        caseSensitive: Boolean = false,
    ): List<Long> {
        val q = query.trim()
        val ignoreCase = !caseSensitive
        return nodes.filter { node ->
            val tags = NodeTagsCodec.decode(node.tagsJson)
            val tagsLower = tags.map { it.lowercase() }
            val items = checklistByNodeId[node.id].orEmpty()

            val passesFilter = when (filter) {
                MapSearchFilter.ALL -> true
                MapSearchFilter.URGENT -> "urgent" in tagsLower || node.priorityEnum == com.example.data.local.NodePriority.URGENT
                MapSearchFilter.PENDING -> "pending" in tagsLower || (!node.isTaskDone && node.manualProgress != null && node.manualProgress < 100)
                MapSearchFilter.DONE -> "done" in tagsLower || node.isTaskDone || (node.manualProgress == 100)
                MapSearchFilter.HAS_NOTES -> node.note.isNotBlank()
                MapSearchFilter.HAS_TASKS -> items.isNotEmpty() || node.priorityEnum.isVisibleBadge || node.hasDueDate || node.manualProgress != null || node.isTaskDone
            }
            if (!passesFilter) return@filter false

            if (q.isEmpty()) return@filter true

            node.text.contains(q, ignoreCase = ignoreCase) ||
                node.note.contains(q, ignoreCase = ignoreCase) ||
                node.iconEmoji.contains(q, ignoreCase = ignoreCase) ||
                tags.any { it.contains(q, ignoreCase = ignoreCase) } ||
                items.any { it.text.contains(q, ignoreCase = ignoreCase) }
        }.map { it.id }
    }

    // -------------------------------------------------------------------------
    // Drag (single node OR multi-select group drag moving all together)
    // -------------------------------------------------------------------------
    fun onNodeDragBy(draggedNodeId: Long, deltaWorldX: Float, deltaWorldY: Float) {
        val state = uiState.value
        if (preDragSnapshot == null) {
            preDragSnapshot = currentSnapshot()
        }
        val targets = if (state.isMultiSelectMode && draggedNodeId in state.selectedNodeIds) {
            state.selectedNodeIds
        } else {
            setOf(draggedNodeId)
        }
        _controlState.update { control ->
            val updated = control.dragOffsetsDp.toMutableMap()
            targets.forEach { id ->
                val prev = updated[id] ?: WorldPoint(0f, 0f)
                updated[id] = WorldPoint(prev.x + deltaWorldX, prev.y + deltaWorldY)
            }
            control.copy(dragOffsetsDp = updated)
        }
    }

    fun onNodeDragEnd(@Suppress("UNUSED_PARAMETER") draggedNodeId: Long) {
        val state = uiState.value
        val dragMap = state.dragOffsetsDp
        if (dragMap.isEmpty()) {
            preDragSnapshot = null
            return
        }

        val updates = mutableMapOf<Long, WorldPoint>()
        var movedAny = false
        for ((id, delta) in dragMap) {
            if (delta.x != 0f || delta.y != 0f) {
                val node = state.allNodes.firstOrNull { it.id == id } ?: continue
                updates[id] = WorldPoint(node.posX + delta.x, node.posY + delta.y)
                movedAny = true
            }
        }

        val snapshotToRecord = preDragSnapshot
        preDragSnapshot = null
        _controlState.update { it.copy(dragOffsetsDp = emptyMap()) }

        if (movedAny && updates.isNotEmpty()) {
            snapshotToRecord?.let {
                undoManager.recordBeforeMutation(it)
                bumpHistory()
            }
            viewModelScope.launch {
                if (updates.size == 1) {
                    val (id, pos) = updates.entries.first()
                    repository.updateNodePosition(mapId, id, pos.x, pos.y)
                } else {
                    repository.updateNodePositionsBatch(mapId, updates)
                }
            }
        }
    }

    fun onNodeDragCancel() {
        preDragSnapshot = null
        _controlState.update { it.copy(dragOffsetsDp = emptyMap()) }
    }

    // -------------------------------------------------------------------------
    // Safety Snapshot (internal rolling JSON, no Room schema change)
    // -------------------------------------------------------------------------
    private fun saveSafetySnapshot(reason: String, explicitSnapshot: MapSnapshot? = null) {
        val storage = safetySnapshotStorage ?: return
        val snap = explicitSnapshot ?: currentSnapshot() ?: return
        viewModelScope.launch {
            val saved = storage.saveSnapshot(mapId, snap, reason)
            if (saved) {
                val meta = storage.getSnapshotMeta(mapId)
                _controlState.update { it.copy(lastSnapshotMeta = meta) }
            }
        }
    }

    fun restoreLastSafetySnapshot() {
        val storage = safetySnapshotStorage ?: return
        viewModelScope.launch {
            val restored = storage.loadSnapshot(mapId)
            if (restored == null) {
                _events.tryEmit(CanvasEvent.ShowSnackbar("No safety snapshot available for this map."))
                return@launch
            }
            val current = currentSnapshot()
            if (current != null) {
                undoManager.recordBeforeMutation(current)
                bumpHistory()
            }
            repository.restoreMapSnapshot(mapId, restored)
            _controlState.update {
                it.copy(isMultiSelectMode = false, selectedNodeIds = emptySet(), linkSourceNodeId = null)
            }
            _events.tryEmit(
                CanvasEvent.SyncReminders(
                    previousNodes = current?.nodes.orEmpty(),
                    currentNodes = restored.nodes,
                )
            )
            _events.tryEmit(CanvasEvent.FitToScreen)
            _events.tryEmit(
                CanvasEvent.ShowUndoSnackbar("Restored snapshot (${restored.nodes.size} nodes).")
            )
        }
    }

    // -------------------------------------------------------------------------
    // Undo / Redo (reminder-safe & voice-note preserving)
    // -------------------------------------------------------------------------
    fun undo() {
        val current = currentSnapshot() ?: return
        val previous = undoManager.undo(current) ?: return
        bumpHistory()
        val layoutChanged = previous.layoutType != current.layoutType
        viewModelScope.launch {
            repository.restoreMapSnapshot(mapId, previous)
            _events.tryEmit(CanvasEvent.SyncReminders(previousNodes = current.nodes, currentNodes = previous.nodes))
            if (layoutChanged) {
                _events.tryEmit(CanvasEvent.FitToScreen)
            }
        }
    }

    fun redo() {
        val current = currentSnapshot() ?: return
        val next = undoManager.redo(current) ?: return
        bumpHistory()
        val layoutChanged = next.layoutType != current.layoutType
        viewModelScope.launch {
            repository.restoreMapSnapshot(mapId, next)
            _events.tryEmit(CanvasEvent.SyncReminders(previousNodes = current.nodes, currentNodes = next.nodes))
            if (layoutChanged) {
                _events.tryEmit(CanvasEvent.FitToScreen)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Map, Floating Node & Node Mutations
    // -------------------------------------------------------------------------
    fun renameMap(newTitle: String) {
        viewModelScope.launch {
            repository.renameMap(mapId, newTitle)
        }
    }

    fun addFloatingNode(worldPosX: Float, worldPosY: Float) {
        recordUndoPoint()
        viewModelScope.launch {
            val newId = repository.addFloatingNode(
                mapId = mapId,
                posX = worldPosX,
                posY = worldPosY,
                text = "Floating Note",
            )
            _controlState.update {
                it.copy(
                    isMultiSelectMode = false,
                    selectedNodeIds = setOf(newId),
                    linkSourceNodeId = null,
                )
            }
            _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = newId, minZoom = 0.85f))
        }
    }

    fun addChildToNode(parentId: Long, fromOutline: Boolean = false) {
        val state = uiState.value
        val parent = state.allNodes.firstOrNull { it.id == parentId } ?: return
        recordUndoPoint()
        if (fromOutline && !parent.isFloating) needsRelayoutOnCanvasReturn = true
        viewModelScope.launch {
            val newId = repository.addChildNode(
                mapId = mapId,
                parent = parent,
                text = "New Idea",
                layoutType = state.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            _controlState.update {
                it.copy(isMultiSelectMode = false, selectedNodeIds = setOf(newId))
            }
        }
    }

    fun addChildToSelected() {
        val parentId = uiState.value.selectedNode?.id ?: return
        addChildToNode(parentId, fromOutline = false)
    }

    fun addSiblingToSelected() {
        val state = uiState.value
        val selected = state.selectedNode ?: return
        if (selected.parentId == null) return
        recordUndoPoint()
        viewModelScope.launch {
            val newId = repository.addSiblingNode(
                mapId = mapId,
                selectedNode = selected,
                text = "New Idea",
                layoutType = state.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            if (newId != null) {
                _controlState.update {
                    it.copy(isMultiSelectMode = false, selectedNodeIds = setOf(newId))
                }
            }
        }
    }

    fun updateNodeText(nodeId: Long, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val existing = uiState.value.allNodes.firstOrNull { it.id == nodeId } ?: return
        if (existing.text == clean) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateNodeText(mapId, nodeId, clean)
        }
    }

    fun updateNodeRichDetails(
        nodeId: Long,
        iconEmoji: String,
        note: String,
        url: String,
        tags: List<String>,
        imagePath: String?,
    ) {
        val existing = uiState.value.allNodes.firstOrNull { it.id == nodeId } ?: return
        val nextTagsJson = NodeTagsCodec.encode(tags)
        if (existing.iconEmoji == iconEmoji.trim() &&
            existing.note == note &&
            existing.url == url.trim() &&
            existing.tagsJson == nextTagsJson &&
            existing.imagePath == imagePath
        ) {
            return
        }
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateNodeRichDetails(
                mapId = mapId,
                nodeId = nodeId,
                iconEmoji = iconEmoji,
                note = note,
                url = url,
                tagsJson = nextTagsJson,
                imagePath = imagePath,
            )
        }
    }

    fun updateNodeNote(nodeId: Long, note: String) {
        val existing = uiState.value.allNodes.firstOrNull { it.id == nodeId } ?: return
        if (existing.note == note) return
        updateNodeRichDetails(
            nodeId = nodeId,
            iconEmoji = existing.iconEmoji,
            note = note,
            url = existing.url,
            tags = NodeTagsCodec.decode(existing.tagsJson),
            imagePath = existing.imagePath,
        )
    }

    // Checklist actions
    fun addChecklistItem(nodeId: Long, text: String) {
        if (text.trim().isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.addChecklistItem(mapId, nodeId, text)
        }
    }

    fun toggleChecklistItem(itemId: Long, isDone: Boolean) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.toggleChecklistDone(mapId, itemId, isDone)
        }
    }

    fun updateChecklistItemText(itemId: Long, text: String) {
        if (text.trim().isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateChecklistText(mapId, itemId, text)
        }
    }

    fun moveChecklistItem(nodeId: Long, itemId: Long, moveUp: Boolean) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.moveChecklistItem(mapId, nodeId, itemId, moveUp)
        }
    }

    fun deleteChecklistItem(itemId: Long) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.deleteChecklistItem(mapId, itemId)
        }
    }

    fun updateSelectedColor(colorHex: String) {
        val targets = uiState.value.selectedNodeIds
        if (targets.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            if (targets.size == 1) {
                repository.updateNodeColor(mapId, targets.first(), colorHex)
            } else {
                repository.updateNodesColorBatch(mapId, targets, colorHex)
            }
        }
    }

    fun updateSelectedShape(shape: NodeShape) {
        val targets = uiState.value.selectedNodeIds
        if (targets.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            if (targets.size == 1) {
                repository.updateNodeShape(mapId, targets.first(), shape)
            } else {
                repository.updateNodesShapeBatch(mapId, targets, shape)
            }
        }
    }

    fun toggleCollapse(nodeId: Long) {
        if (_controlState.value.isExploreMode) {
            onExploreNodeTap(nodeId)
            return
        }
        val state = uiState.value
        val node = state.allNodes.firstOrNull { it.id == nodeId } ?: return
        if (node.id !in state.nodeIdsWithChildren) return
        recordUndoPoint()
        val activeLayout = if (state.viewMode == MapViewMode.CANVAS) state.layoutType else null
        viewModelScope.launch {
            repository.toggleNodeCollapsed(
                mapId = mapId,
                node = node,
                layoutType = activeLayout,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
        }
    }

    /**
     * Full View: expands all collapsed branches (or reveals all nodes in Explore Mode without
     * modifying Room) and animates the camera to fit the entire map on screen.
     */
    fun expandAllAndFit() {
        val state = uiState.value
        if (state.isExploreMode) {
            val nextExplore = ExploreRevealHelper.revealAll(state.exploreState, state.allNodes)
            _controlState.update { it.copy(exploreState = nextExplore) }
            _events.tryEmit(CanvasEvent.FitToScreen)
            return
        }
        val hasCollapsed = state.allNodes.any { it.isCollapsed }
        if (!hasCollapsed) {
            _events.tryEmit(CanvasEvent.FitToScreen)
            return
        }
        recordUndoPoint()
        viewModelScope.launch {
            repository.expandAllNodes(
                mapId = mapId,
                layoutType = state.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            _events.tryEmit(CanvasEvent.FitToScreen)
        }
    }

    fun deleteNode(nodeId: Long, fromOutline: Boolean = false) {
        val state = uiState.value
        val node = state.allNodes.firstOrNull { it.id == nodeId } ?: return
        if (node.isMainRoot) {
            _events.tryEmit(CanvasEvent.ShowSnackbar("Root node cannot be deleted."))
            return
        }
        val parentId = node.parentId
        val subtreeCount = NodeGeometry.computeSubtreeIds(nodeId, state.allNodes).size
        if (subtreeCount >= 3) {
            saveSafetySnapshot("Delete branch ($subtreeCount nodes)")
        }
        recordUndoPoint()
        if (fromOutline && !node.isFloating) needsRelayoutOnCanvasReturn = true
        viewModelScope.launch {
            repository.deleteNodeSubtree(mapId, nodeId)
            _controlState.update {
                it.copy(
                    isMultiSelectMode = false,
                    selectedNodeIds = parentId?.let(::setOf) ?: emptySet(),
                )
            }
            _events.tryEmit(
                CanvasEvent.ShowUndoSnackbar(
                    if (subtreeCount > 1) "Deleted $subtreeCount nodes." else "Node deleted."
                )
            )
        }
    }

    fun deleteSelectedNodes() {
        val targets = uiState.value.selectedNodeIds
        if (targets.isEmpty()) return
        val totalImpact = uiState.value.batchDeleteTargetCount()
        if (totalImpact > 0) {
            saveSafetySnapshot("Bulk delete ($totalImpact nodes)")
        }
        recordUndoPoint()
        viewModelScope.launch {
            val result = repository.deleteNodesBatch(mapId, targets)
            _controlState.update {
                it.copy(isMultiSelectMode = false, selectedNodeIds = emptySet())
            }
            when {
                result.rootSkipped && result.deletedCount > 0 -> {
                    _events.tryEmit(
                        CanvasEvent.ShowUndoSnackbar("Deleted ${result.deletedCount} node(s). Root was protected.")
                    )
                }
                result.rootSkipped && result.deletedCount == 0 -> {
                    _events.tryEmit(
                        CanvasEvent.ShowSnackbar("Root node cannot be deleted.")
                    )
                }
                result.deletedCount > 0 -> {
                    _events.tryEmit(
                        CanvasEvent.ShowUndoSnackbar("Deleted ${result.deletedCount} node(s).")
                    )
                }
            }
        }
    }

    fun applyTagToSelected(rawTag: String, add: Boolean) {
        val targets = uiState.value.selectedNodeIds
        val clean = rawTag.trim().removePrefix("#").trim()
        if (targets.isEmpty() || clean.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            val updated = repository.addOrRemoveTagBatch(mapId, targets, clean, add)
            if (updated == 0) {
                undoManager.discardLastUndo()
                bumpHistory()
                _events.tryEmit(CanvasEvent.ShowSnackbar("No nodes needed tag update."))
            } else {
                val verb = if (add) "Added #$clean to" else "Removed #$clean from"
                _events.tryEmit(CanvasEvent.ShowUndoSnackbar("$verb $updated node(s)."))
            }
        }
    }

    fun moveSelectedUnderParent(newParentId: Long) {
        val state = uiState.value
        val targets = state.selectedNodeIds
        if (targets.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            val moved = repository.moveNodesUnderParent(
                mapId = mapId,
                nodeIds = targets,
                newParentId = newParentId,
                layoutType = state.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            if (moved == 0) {
                undoManager.discardLastUndo()
                bumpHistory()
                _events.tryEmit(CanvasEvent.ShowSnackbar("Could not move selection under that node."))
            } else {
                _controlState.update { it.copy(isMultiSelectMode = false, selectedNodeIds = setOf(newParentId)) }
                _events.tryEmit(CanvasEvent.ShowUndoSnackbar("Moved $moved node(s)."))
            }
        }
    }

    fun duplicateSelectedNodes() {
        val state = uiState.value
        val targets = state.selectedNodeIds
        if (targets.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            val createdIds = repository.duplicateSelectedSubtrees(
                mapId = mapId,
                nodeIds = targets,
                layoutType = state.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            if (createdIds.isEmpty()) {
                undoManager.discardLastUndo()
                bumpHistory()
                _events.tryEmit(CanvasEvent.ShowSnackbar("Select a non-root node to duplicate."))
            } else {
                _controlState.update {
                    it.copy(
                        isMultiSelectMode = createdIds.size > 1,
                        selectedNodeIds = createdIds.toSet(),
                    )
                }
                _events.tryEmit(CanvasEvent.ShowUndoSnackbar("Duplicated ${createdIds.size} branch(es)."))
            }
        }
    }

    fun applyLayout(layoutType: MapLayoutType) {
        recordUndoPoint()
        needsRelayoutOnCanvasReturn = false
        viewModelScope.launch {
            repository.applyLayout(mapId, layoutType, _measuredSizesDp.toMap())
            _events.tryEmit(CanvasEvent.FitToScreen)
        }
    }

    // -------------------------------------------------------------------------
    // Group 4: Branch Import (1-step Undo) & JSON Export
    // -------------------------------------------------------------------------
    suspend fun buildExportJson(): String? = repository.buildMapExportJson(mapId)

    suspend fun buildExportMarkdown(
        options: com.example.domain.export.MarkdownExportOptions = com.example.domain.export.MarkdownExportOptions(),
    ): String? = repository.buildMapMarkdown(mapId, options)

    suspend fun buildExportSvg(lightBackground: Boolean): String? = repository.buildMapSvg(mapId, lightBackground)

    suspend fun buildExportCsv(): String? = repository.buildMapCsv(mapId)

    suspend fun buildExportOpml(): String? = repository.buildMapOpml(mapId)

    suspend fun buildExportFreeMind(): String? = repository.buildMapFreeMind(mapId)

    /**
     * Attaches a validated JSON branch under [parentNodeId], capturing the full pre-import
     * map snapshot (nodes, checklists, cross-links, layout) inside UndoRedoManager so one tap
     * on Undo cleanly reverts the entire imported branch.
     */
    suspend fun attachImportedBranch(
        parentNodeId: Long,
        document: ParsedMindMapDocument,
    ): Boolean {
        val snapshot = currentSnapshot() ?: run {
            val exportData = repository.getMapExportData(mapId) ?: return false
            MapSnapshot(
                layoutType = exportData.map.layoutType,
                nodes = exportData.nodes,
                checklistItems = exportData.checklistItems,
                links = exportData.links,
            )
        }
        undoManager.recordBeforeMutation(snapshot)
        saveSafetySnapshot("Import JSON branch", explicitSnapshot = snapshot)
        bumpHistory()

        val result = repository.importBranchUnderNode(
            mapId = mapId,
            parentNodeId = parentNodeId,
            document = document,
        )
        return if (result != null) {
            _controlState.update {
                it.copy(
                    isMultiSelectMode = false,
                    selectedNodeIds = setOf(result.branchRootNodeId),
                    linkSourceNodeId = null,
                )
            }
            _events.tryEmit(
                CanvasEvent.ShowSnackbar(
                    "Attached ${result.insertedNodeCount} node(s) — tap Undo anytime to revert."
                )
            )
            _events.tryEmit(CanvasEvent.FitToScreen)
            true
        } else {
            undoManager.discardLastUndo()
            bumpHistory()
            _events.tryEmit(CanvasEvent.ShowSnackbar("Could not attach branch to selected node."))
            false
        }
    }

    // -------------------------------------------------------------------------
    // Outline Hierarchy Actions
    // -------------------------------------------------------------------------
    fun indentNode(nodeId: Long) {
        val row = uiState.value.outlineRows.firstOrNull { it.node.id == nodeId } ?: return
        if (!row.canIndent) return
        recordUndoPoint()
        needsRelayoutOnCanvasReturn = true
        viewModelScope.launch {
            val changed = repository.indentNode(mapId, nodeId)
            if (!changed) {
                undoManager.discardLastUndo()
                bumpHistory()
            }
        }
    }

    fun outdentNode(nodeId: Long) {
        val row = uiState.value.outlineRows.firstOrNull { it.node.id == nodeId } ?: return
        if (!row.canOutdent) return
        recordUndoPoint()
        needsRelayoutOnCanvasReturn = true
        viewModelScope.launch {
            val changed = repository.outdentNode(mapId, nodeId)
            if (!changed) {
                undoManager.discardLastUndo()
                bumpHistory()
            }
        }
    }

    fun moveNodeSibling(nodeId: Long, moveUp: Boolean) {
        val row = uiState.value.outlineRows.firstOrNull { it.node.id == nodeId } ?: return
        val allowed = if (moveUp) row.canMoveUp else row.canMoveDown
        if (!allowed) return
        recordUndoPoint()
        needsRelayoutOnCanvasReturn = true
        viewModelScope.launch {
            val changed = repository.moveNodeSibling(mapId, nodeId, moveUp)
            if (!changed) {
                undoManager.discardLastUndo()
                bumpHistory()
            }
        }
    }

    private fun buildOutlineRows(
        nodes: List<NodeEntity>,
        withChildren: Set<Long>,
        hiddenCounts: Map<Long, Int>,
        progressByNodeId: Map<Long, NodeProgress>,
    ): List<OutlineRow> {
        if (nodes.isEmpty()) return emptyList()
        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val roots = nodes
            .filter { it.parentId == null || it.parentId !in nodeById }
            .sortedWith(
                compareBy<NodeEntity> { it.isFloating }
                    .thenBy { it.parentId != null }
                    .thenBy { it.orderIndex }
                    .thenBy { it.id }
            )

        val rows = mutableListOf<OutlineRow>()
        val visited = mutableSetOf<Long>()

        fun visit(
            node: NodeEntity,
            depth: Int,
            siblingIndex: Int,
            siblingCount: Int,
            ancestorColors: List<String>,
        ) {
            if (!visited.add(node.id)) return
            val parent = node.parentId?.let { nodeById[it] }
            rows.add(
                OutlineRow(
                    node = node,
                    depth = depth,
                    hasChildren = node.id in withChildren,
                    hiddenDescendantCount = hiddenCounts[node.id] ?: 0,
                    canIndent = node.parentId != null && siblingIndex > 0,
                    canOutdent = parent?.parentId != null,
                    canMoveUp = node.parentId != null && siblingIndex > 0,
                    canMoveDown = node.parentId != null && siblingIndex < siblingCount - 1,
                    ancestorColors = ancestorColors,
                    progress = progressByNodeId[node.id] ?: NodeProgress(0, 0, 0, 0),
                    tags = NodeTagsCodec.decode(node.tagsJson),
                )
            )
            if (!node.isCollapsed) {
                val kids = childrenByParent[node.id].orEmpty()
                val nextColors = ancestorColors + node.colorHex
                kids.forEachIndexed { idx, child ->
                    visit(child, depth + 1, idx, kids.size, nextColors)
                }
            }
        }

        roots.forEachIndexed { idx, root ->
            visit(root, depth = 0, siblingIndex = idx, siblingCount = roots.size, ancestorColors = emptyList())
        }
        return rows
    }

    // -------------------------------------------------------------------------
    // Group 6: Pro Controls, Visual Groups, Math, Deep Links, AI & Modes
    // -------------------------------------------------------------------------
    fun toggleLayoutLock() {
        _controlState.update {
            it.copy(
                isLayoutLocked = !it.isLayoutLocked,
                linkSourceNodeId = if (!it.isLayoutLocked) null else it.linkSourceNodeId,
            )
        }
    }

    fun onReplaceQueryChanged(query: String) {
        _controlState.update { it.copy(replaceQuery = query) }
    }

    fun replaceInMap(replaceAll: Boolean) {
        val state = uiState.value
        val q = state.searchQuery.trim()
        if (q.isEmpty()) return
        val r = state.replaceQuery
        val targetId = if (!replaceAll) state.activeSearchMatchNodeId else null
        if (replaceAll) {
            saveSafetySnapshot("Replace all: \"$q\"")
        }
        recordUndoPoint()
        viewModelScope.launch {
            val count = repository.replaceTextInMap(
                mapId = mapId,
                query = q,
                replacement = r,
                replaceAll = replaceAll,
                targetNodeId = targetId,
                caseSensitive = state.searchCaseSensitive,
            )
            if (count == 0) {
                undoManager.discardLastUndo()
                bumpHistory()
                _events.tryEmit(CanvasEvent.ShowSnackbar("No matching text to replace."))
            } else {
                _events.tryEmit(CanvasEvent.ShowSnackbar("Replaced in $count node(s) — Undo reverts."))
            }
        }
    }

    fun countReplaceableNodes(): Int {
        val state = uiState.value
        val q = state.searchQuery.trim()
        if (q.isEmpty()) return 0
        val ignoreCase = !state.searchCaseSensitive
        return state.allNodes.count { node ->
            node.text.contains(q, ignoreCase = ignoreCase) ||
                node.note.contains(q, ignoreCase = ignoreCase)
        }
    }

    fun toggleAutoNumbering() {
        val next = !(uiState.value.map?.autoNumbering ?: false)
        viewModelScope.launch { repository.updateAutoNumbering(mapId, next) }
    }

    fun toggleShowSumRollup() {
        val next = !(uiState.value.map?.showSumRollup ?: false)
        viewModelScope.launch { repository.updateShowSumRollup(mapId, next) }
    }

    fun toggleHandDrawnStyle() {
        val next = !(uiState.value.map?.handDrawnStyle ?: false)
        viewModelScope.launch { repository.updateHandDrawnStyle(mapId, next) }
    }

    fun toggleAnimatedConnectors() {
        val next = !(uiState.value.map?.animatedConnectors ?: false)
        viewModelScope.launch { repository.updateAnimatedConnectors(mapId, next) }
    }

    fun updateConnectorStyle(style: ConnectorStyle) {
        val current = ConnectorStyle.fromKey(uiState.value.map?.connectorStyle)
        if (current == style) return
        recordUndoPoint()
        viewModelScope.launch { repository.updateConnectorStyle(mapId, style) }
    }

    fun updateNodeMath(nodeId: Long, numericValue: Double?, numericUnit: String) {
        val existing = uiState.value.allNodes.firstOrNull { it.id == nodeId } ?: return
        if (existing.numericValue == numericValue && existing.numericUnit == numericUnit.trim()) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateNodeMath(mapId, nodeId, numericValue, numericUnit)
        }
    }

    fun updateNodeTaskTracking(
        nodeId: Long,
        priority: String,
        manualProgress: Int?,
        dueDateMs: Long?,
        isTaskDone: Boolean,
        showSubtaskRollup: Boolean,
    ) {
        val existing = uiState.value.allNodes.firstOrNull { it.id == nodeId } ?: return
        val normalizedProgress = manualProgress?.coerceIn(0, 100)
        val normalizedDue = dueDateMs?.takeIf { it > 0L }
        if (existing.priority == priority &&
            existing.manualProgress == normalizedProgress &&
            existing.dueDateMs == normalizedDue &&
            existing.isTaskDone == isTaskDone &&
            existing.showSubtaskRollup == showSubtaskRollup
        ) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateNodeTaskTracking(
                mapId = mapId,
                nodeId = nodeId,
                priority = priority,
                manualProgress = normalizedProgress,
                dueDateMs = normalizedDue,
                isTaskDone = isTaskDone,
                showSubtaskRollup = showSubtaskRollup,
            )
        }
    }

    fun updateNodeInterMapLink(nodeId: Long, targetMapId: Long?, targetNodeId: Long?) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateNodeInterMapLink(mapId, nodeId, targetMapId, targetNodeId)
        }
    }

    fun updateNodeVoiceNote(nodeId: Long, voiceNotePath: String?, durationMs: Long) {
        viewModelScope.launch {
            repository.updateNodeVoiceNote(mapId, nodeId, voiceNotePath, durationMs)
        }
    }

    fun updateNodeReminder(nodeId: Long, reminderAtMs: Long?) {
        viewModelScope.launch {
            repository.updateNodeReminder(mapId, nodeId, reminderAtMs)
        }
    }

    suspend fun getNodesForMapOnce(targetMapId: Long): List<NodeEntity> =
        repository.getNodesForMapOnce(targetMapId)

    fun createVisualGroup(
        type: NodeGroupType,
        style: NodeGroupStyle,
        label: String,
        colorHex: String,
        memberNodeIds: List<Long>,
    ) {
        if (memberNodeIds.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.addGroup(
                NodeGroupEntity(
                    mapId = mapId,
                    type = type.storageKey,
                    memberNodeIdsJson = NodeGroupIdsCodec.encode(memberNodeIds),
                    label = label.trim(),
                    colorHex = colorHex,
                    style = style.storageKey,
                )
            )
            _events.tryEmit(CanvasEvent.ShowSnackbar("${type.label} created."))
        }
    }

    fun updateVisualGroup(
        groupId: Long,
        type: NodeGroupType,
        style: NodeGroupStyle,
        label: String,
        colorHex: String,
        memberNodeIds: List<Long>,
    ) {
        val existing = uiState.value.groups.firstOrNull { it.id == groupId } ?: return
        if (memberNodeIds.isEmpty()) return
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateGroup(
                existing.copy(
                    type = type.storageKey,
                    style = style.storageKey,
                    label = label.trim(),
                    colorHex = colorHex,
                    memberNodeIdsJson = NodeGroupIdsCodec.encode(memberNodeIds),
                )
            )
            _events.tryEmit(CanvasEvent.ShowSnackbar("${type.label} updated."))
        }
    }

    fun deleteVisualGroup(groupId: Long) {
        recordUndoPoint()
        viewModelScope.launch {
            repository.deleteGroup(mapId, groupId)
        }
    }

    fun attachAiExpandedChildren(parentId: Long, items: List<AiTopicSuggestion>) {
        val parent = uiState.value.allNodes.firstOrNull { it.id == parentId } ?: return
        if (items.isEmpty()) return
        saveSafetySnapshot("AI expand (${items.size} topics)")
        recordUndoPoint()
        viewModelScope.launch {
            val inserted = repository.addAiExpandedChildren(
                mapId = mapId,
                parent = parent,
                items = items,
                layoutType = uiState.value.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            if (inserted.isNotEmpty()) {
                _events.tryEmit(CanvasEvent.ShowSnackbar("Added ${inserted.size} AI sub-topic(s) — Undo reverts."))
            }
        }
    }

    fun buildBranchOutlineText(rootNodeId: Long): String {
        val nodes = uiState.value.allNodes
        val byParent = nodes.groupBy { it.parentId }
        val sb = StringBuilder()
        fun walk(id: Long, depth: Int) {
            val n = nodes.firstOrNull { it.id == id } ?: return
            sb.append("  ".repeat(depth)).append("- ").append(n.text)
            if (n.note.isNotBlank()) sb.append(" (").append(n.note.replace("\n", " ")).append(")")
            sb.append('\n')
            byParent[id].orEmpty().forEach { walk(it.id, depth + 1) }
        }
        walk(rootNodeId, 0)
        return sb.toString().trim()
    }

    fun saveSummaryToNodeNote(nodeId: Long, summary: String) {
        val node = uiState.value.allNodes.firstOrNull { it.id == nodeId } ?: return
        val combined = if (node.note.isBlank()) summary else "${node.note.trim()}\n\nSummary:\n$summary"
        recordUndoPoint()
        viewModelScope.launch {
            repository.updateNodeRichDetails(
                mapId = mapId,
                nodeId = nodeId,
                iconEmoji = node.iconEmoji,
                note = combined,
                url = node.url,
                tagsJson = node.tagsJson,
                imagePath = node.imagePath,
            )
            _events.tryEmit(CanvasEvent.ShowSnackbar("Summary saved to node notes."))
        }
    }

    // -------------------------------------------------------------------------
    // Group 9: Ghost Nodes ("What am I missing?") — transient until accepted
    // -------------------------------------------------------------------------
    fun setFindingGaps(loading: Boolean) {
        _controlState.update { it.copy(isFindingGaps = loading) }
    }

    fun showGhostNodes(drafts: List<GhostNodeDraft>) {
        val allNodes = uiState.value.allNodes
        if (allNodes.isEmpty() || drafts.isEmpty()) return
        val fallbackParent = allNodes.firstOrNull { it.isMainRoot } ?: allNodes.first()
        val existingByParent = allNodes.groupBy { it.parentId }
        val existingGhosts = _controlState.value.ghostNodes.toMutableList()

        val layoutDirection = if (uiState.value.layoutType == MapLayoutType.TREE_LEFT) -1f else 1f
        val cycleColors = com.example.domain.layout.NodePalette.branchCycleHexes

        val newItems = mutableListOf<GhostNodeItem>()
        val placedCountByParent = existingGhosts.groupingBy { it.parentId }.eachCount().toMutableMap()

        drafts.forEachIndexed { idx, draft ->
            val parent = allNodes.firstOrNull { it.id == draft.parentId } ?: fallbackParent
            val existingTitleMatch = existingGhosts.any {
                it.parentId == parent.id && it.title.equals(draft.title, ignoreCase = true)
            }
            if (existingTitleMatch) return@forEachIndexed

            val siblingCount = existingByParent[parent.id]?.size ?: 0
            val ghostIdx = placedCountByParent.getOrDefault(parent.id, 0)
            placedCountByParent[parent.id] = ghostIdx + 1

            val offsetX = layoutDirection * 255f
            val totalOffsetSlot = ghostIdx - 1
            val offsetY = ((siblingCount.coerceAtMost(3) * 14f) + totalOffsetSlot * 92f)
            val colorHex = if (parent.isMainRoot) {
                cycleColors[(siblingCount + idx) % cycleColors.size]
            } else {
                parent.colorHex
            }

            newItems.add(
                GhostNodeItem(
                    parentId = parent.id,
                    title = draft.title.trim(),
                    note = draft.note.trim(),
                    emoji = draft.emoji.trim(),
                    posX = parent.posX + offsetX,
                    posY = parent.posY + offsetY,
                    colorHex = colorHex,
                )
            )
        }

        if (newItems.isNotEmpty()) {
            _controlState.update { state ->
                state.copy(ghostNodes = state.ghostNodes + newItems)
            }
            _events.tryEmit(CanvasEvent.FitToScreen)
        }
    }

    fun dismissGhostNode(ghostId: String) {
        _controlState.update { state ->
            state.copy(ghostNodes = state.ghostNodes.filterNot { it.id == ghostId })
        }
    }

    fun clearAllGhostNodes() {
        _controlState.update { it.copy(ghostNodes = emptyList()) }
    }

    fun acceptGhostNode(ghostId: String) {
        val ghost = _controlState.value.ghostNodes.firstOrNull { it.id == ghostId } ?: return
        val allNodes = uiState.value.allNodes
        val parent = allNodes.firstOrNull { it.id == ghost.parentId }
            ?: allNodes.firstOrNull { it.isMainRoot }
            ?: return
        recordUndoPoint()
        _controlState.update { state ->
            state.copy(ghostNodes = state.ghostNodes.filterNot { it.id == ghostId })
        }
        viewModelScope.launch {
            val inserted = repository.addAiExpandedChildren(
                mapId = mapId,
                parent = parent,
                items = listOf(
                    AiTopicSuggestion(
                        text = ghost.title,
                        emoji = ghost.emoji,
                        note = ghost.note,
                        selected = true,
                    )
                ),
                layoutType = uiState.value.layoutType,
                measuredSizesDp = _measuredSizesDp.toMap(),
            )
            if (inserted.isNotEmpty()) {
                _events.tryEmit(CanvasEvent.ShowUndoSnackbar("Accepted \"${ghost.title}\""))
            }
        }
    }

    fun acceptAllGhostNodes() {
        val pending = _controlState.value.ghostNodes
        if (pending.isEmpty()) return
        val allNodes = uiState.value.allNodes
        val fallbackParent = allNodes.firstOrNull { it.isMainRoot } ?: return
        saveSafetySnapshot("Accept ${pending.size} AI Ghost Nodes")
        recordUndoPoint()
        _controlState.update { it.copy(ghostNodes = emptyList()) }

        viewModelScope.launch {
            var acceptedCount = 0
            val grouped = pending.groupBy { it.parentId }
            for ((parentId, items) in grouped) {
                val parent = allNodes.firstOrNull { it.id == parentId } ?: fallbackParent
                val inserted = repository.addAiExpandedChildren(
                    mapId = mapId,
                    parent = parent,
                    items = items.map { g ->
                        AiTopicSuggestion(text = g.title, emoji = g.emoji, note = g.note, selected = true)
                    },
                    layoutType = uiState.value.layoutType,
                    measuredSizesDp = _measuredSizesDp.toMap(),
                )
                acceptedCount += inserted.size
            }
            if (acceptedCount > 0) {
                _events.tryEmit(CanvasEvent.ShowUndoSnackbar("Added $acceptedCount AI node(s)"))
            }
        }
    }

    fun applyChatSuggestedNodes(edits: List<AiSuggestedNodeEdit>) {
        if (edits.isEmpty()) return
        val allNodes = uiState.value.allNodes
        val fallbackParent = allNodes.firstOrNull { it.isMainRoot } ?: return
        saveSafetySnapshot("AI Chat apply (${edits.size} nodes)")
        recordUndoPoint()

        viewModelScope.launch {
            var addedCount = 0
            val grouped = edits.groupBy { it.parentId }
            for ((parentId, items) in grouped) {
                val parent = allNodes.firstOrNull { it.id == parentId } ?: fallbackParent
                val inserted = repository.addAiExpandedChildren(
                    mapId = mapId,
                    parent = parent,
                    items = items.map { e ->
                        AiTopicSuggestion(text = e.title, emoji = e.emoji, note = e.note, selected = true)
                    },
                    layoutType = uiState.value.layoutType,
                    measuredSizesDp = _measuredSizesDp.toMap(),
                )
                addedCount += inserted.size
            }
            if (addedCount > 0) {
                _events.tryEmit(CanvasEvent.ShowUndoSnackbar("Added $addedCount node(s) from AI Chat"))
            }
        }
    }

    fun enterPresentationMode() {
        val slides = uiState.value.presentationSlides
        if (slides.isEmpty()) return
        _controlState.update {
            it.copy(
                isPresentationMode = true,
                isZenMode = false,
                isSearchOpen = false,
                isMultiSelectMode = false,
                selectedNodeIds = emptySet(),
                presentationSlideIndex = 0,
            )
        }
        focusNodeForSlide(slides.first())
    }

    fun exitPresentationMode() {
        _controlState.update { it.copy(isPresentationMode = false) }
        _events.tryEmit(CanvasEvent.FitToScreen)
    }

    fun stepPresentationSlide(delta: Int) {
        val slides = uiState.value.presentationSlides
        if (slides.isEmpty()) return
        val next = (uiState.value.presentationSlideIndex + delta).coerceIn(0, slides.lastIndex)
        _controlState.update { it.copy(presentationSlideIndex = next) }
        focusNodeForSlide(slides[next])
    }

    private fun focusNodeForSlide(nodeId: Long) {
        viewModelScope.launch {
            repository.expandAncestorsOf(mapId, nodeId)
            delay(60)
            _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = nodeId, minZoom = 1.05f))
        }
    }

    fun enterExploreMode() {
        val nodes = uiState.value.allNodes
        if (nodes.isEmpty()) return
        val initial = ExploreRevealHelper.initialState(nodes)
        _controlState.update {
            it.copy(
                viewMode = MapViewMode.CANVAS,
                isExploreMode = true,
                exploreState = initial,
                isPresentationMode = false,
                isZenMode = false,
                isSearchOpen = false,
                isMultiSelectMode = false,
                linkSourceNodeId = null,
                selectedNodeIds = emptySet(),
            )
        }
        initial.focusedNodeId?.let { rootId ->
            viewModelScope.launch {
                delay(60)
                _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = rootId, minZoom = 1.0f))
            }
        }
    }

    fun exitExploreMode() {
        _controlState.update {
            it.copy(
                isExploreMode = false,
                exploreState = ExploreSessionState(),
            )
        }
        _events.tryEmit(CanvasEvent.FitToScreen)
    }

    fun onExploreNodeTap(nodeId: Long) {
        val state = uiState.value
        if (!state.isExploreMode) return
        val next = ExploreRevealHelper.toggleNodeChildren(state.exploreState, nodeId, state.allNodes)
        _controlState.update { it.copy(exploreState = next) }
        next.focusedNodeId?.let { focusId ->
            viewModelScope.launch {
                delay(70)
                _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = focusId, minZoom = 0.85f))
            }
        }
    }

    fun revealNextExploreNode() {
        val state = uiState.value
        if (!state.isExploreMode) return
        val next = ExploreRevealHelper.revealNext(state.exploreState, state.allNodes)
        if (next == state.exploreState) return
        _controlState.update { it.copy(exploreState = next) }
        next.focusedNodeId?.let { focusId ->
            viewModelScope.launch {
                delay(70)
                _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = focusId, minZoom = 0.9f))
            }
        }
    }

    fun stepPrevExploreNode() {
        val state = uiState.value
        if (!state.isExploreMode) return
        val prev = ExploreRevealHelper.stepPrevious(state.exploreState)
        if (prev == state.exploreState) return
        _controlState.update { it.copy(exploreState = prev) }
        prev.focusedNodeId?.let { focusId ->
            viewModelScope.launch {
                delay(70)
                _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = focusId, minZoom = 0.9f))
            }
        }
    }

    fun enterZenMode() {
        _controlState.update {
            it.copy(
                isZenMode = true,
                isPresentationMode = false,
                isExploreMode = false,
                isSearchOpen = false,
                isMultiSelectMode = false,
            )
        }
    }

    fun exitZenMode() {
        _controlState.update { it.copy(isZenMode = false) }
    }

    fun focusDeepLinkNode(nodeId: Long) {
        if (nodeId <= 0L) return
        viewModelScope.launch {
            repository.expandAncestorsOf(mapId, nodeId)
            delay(140)
            _controlState.update {
                it.copy(
                    selectedNodeIds = setOf(nodeId),
                    highlightedNodeId = nodeId,
                )
            }
            _events.tryEmit(CanvasEvent.CenterOnNode(nodeId = nodeId, minZoom = 1.0f))
            delay(2000)
            _controlState.update { state ->
                if (state.highlightedNodeId == nodeId) state.copy(highlightedNodeId = null) else state
            }
        }
    }

    private fun buildPresentationSlideOrder(nodes: List<NodeEntity>): List<Long> {
        if (nodes.isEmpty()) return emptyList()
        val root = nodes.firstOrNull { it.isMainRoot } ?: return nodes.map { it.id }
        val byParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val order = mutableListOf(root.id)
        val topChildren = byParent[root.id].orEmpty()
        for (branch in topChildren) {
            order.add(branch.id)
            byParent[branch.id].orEmpty().forEach { sub -> order.add(sub.id) }
        }
        return order
    }
}
