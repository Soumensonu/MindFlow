package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.ConnectorStyle
import com.example.data.local.FolderEntity
import com.example.data.local.LinkArrowMode
import com.example.data.local.LinkLineStyle
import com.example.data.local.MindFlowDatabase
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.MindFlowSettings
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.domain.ai.MindFlowJsonCodec
import com.example.domain.ai.ParsedMindLink
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.ai.ParsedMindNode
import com.example.domain.content.NodeGroupIdsCodec
import com.example.domain.content.NodeProgressCalculator
import com.example.domain.content.NodeTagsCodec
import com.example.domain.export.MarkdownExportOptions
import com.example.domain.export.MarkdownExporter
import com.example.domain.export.MindMapCsvExporter
import com.example.domain.export.MindMapSvgExporter
import com.example.domain.export.MindMapXmlCodec
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.TreeLayoutEngine
import com.example.domain.layout.WorldPoint
import com.example.domain.layout.WorldSizeDp
import com.example.domain.templates.MindFlowTemplate
import com.example.domain.templates.TemplateGroupSpec
import com.example.domain.undo.MapSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class MindMapCardSummary(
    val map: MindMapEntity,
    val nodeCount: Int,
    val previewNodes: List<NodeEntity>,
)

data class DeleteBatchResult(
    val deletedCount: Int,
    val rootSkipped: Boolean,
)

data class BranchImportResult(
    val branchRootNodeId: Long,
    val insertedNodeCount: Int,
    val insertedChecklistCount: Int,
    val insertedLinkCount: Int,
)

data class MapExportData(
    val map: MindMapEntity,
    val nodes: List<NodeEntity>,
    val checklistItems: List<NodeChecklistItemEntity>,
    val links: List<NodeLinkEntity>,
    val groups: List<NodeGroupEntity> = emptyList(),
    val folderName: String = "",
)

class MindFlowRepository(
    private val database: MindFlowDatabase,
    private val themePreferences: ThemePreferences,
    private val onMapsChanged: (() -> Unit)? = null,
    private val onMapDeleted: ((Long) -> Unit)? = null,
    private val onDataMutated: (() -> Unit)? = null,
) {
    private val mapDao = database.mindMapDao()
    private val nodeDao = database.nodeDao()
    private val checklistDao = database.nodeChecklistDao()
    private val linkDao = database.nodeLinkDao()
    private val folderDao = database.folderDao()
    private val groupDao = database.nodeGroupDao()

    private suspend fun touchMapAndNotify(mapId: Long) {
        mapDao.touchMap(mapId, System.currentTimeMillis())
        onDataMutated?.invoke()
    }

    val settingsFlow: Flow<MindFlowSettings> = themePreferences.settingsFlow
    val darkModeEnabled: Flow<Boolean> = themePreferences.darkModeEnabled

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        themePreferences.setDarkModeEnabled(enabled)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        themePreferences.setThemeMode(mode)
    }

    suspend fun setDefaultLayout(layout: MapLayoutType) {
        themePreferences.setDefaultLayout(layout)
    }

    suspend fun setShowDotGrid(enabled: Boolean) {
        themePreferences.setShowDotGrid(enabled)
    }

    suspend fun setDefaultNodeShape(shape: NodeShape) {
        themePreferences.setDefaultNodeShape(shape)
    }

    suspend fun setLanguage(language: AppLanguage) {
        themePreferences.setLanguage(language)
    }

    fun observeFolders(): Flow<List<FolderEntity>> = folderDao.observeAllFolders()

    suspend fun createFolder(name: String, colorHex: String, iconKey: String = "folder"): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        return folderDao.insertFolder(
            FolderEntity(
                name = clean,
                colorHex = colorHex,
                createdAt = System.currentTimeMillis(),
                iconKey = iconKey.ifBlank { "folder" },
            )
        )
    }

    suspend fun renameFolder(folderId: Long, name: String, colorHex: String, iconKey: String = "folder") {
        val clean = name.trim()
        if (clean.isEmpty()) return
        folderDao.renameFolder(folderId, clean, colorHex, iconKey.ifBlank { "folder" })
    }

    /** Safely deletes a folder while unfiling its maps instead of deleting user data. */
    suspend fun deleteFolderSafely(folderId: Long) {
        database.withTransaction {
            mapDao.clearFolderForMaps(folderId)
            folderDao.deleteFolderById(folderId)
        }
    }

    suspend fun moveMapToFolder(mapId: Long, folderId: Long?) {
        mapDao.updateFolderId(mapId, folderId, System.currentTimeMillis())
    }

    suspend fun getReferencedImagePaths(): Set<String> = withContext(Dispatchers.IO) {
        nodeDao.getAllNodes().mapNotNull { it.imagePath }.filter { it.isNotBlank() }.toSet()
    }

    fun observeMapSummaries(): Flow<List<MindMapCardSummary>> {
        return combine(
            mapDao.observeAllMaps(),
            nodeDao.observeAllNodes(),
        ) { maps, allNodes ->
            val nodesByMap = allNodes.groupBy { it.mapId }
            maps.map { map ->
                val mapNodes = nodesByMap[map.id].orEmpty()
                MindMapCardSummary(
                    map = map,
                    nodeCount = mapNodes.size,
                    previewNodes = mapNodes,
                )
            }
        }
    }

    fun observeMap(mapId: Long): Flow<MindMapEntity?> = mapDao.observeMapById(mapId)

    fun observeNodes(mapId: Long): Flow<List<NodeEntity>> = nodeDao.observeNodesForMap(mapId)

    fun observeChecklistItems(mapId: Long): Flow<List<NodeChecklistItemEntity>> =
        checklistDao.observeChecklistItemsForMap(mapId)

    fun observeLinks(mapId: Long): Flow<List<NodeLinkEntity>> =
        linkDao.observeLinksForMap(mapId)

    fun observeGroups(mapId: Long): Flow<List<com.example.data.local.NodeGroupEntity>> =
        groupDao.observeGroupsForMap(mapId)

    fun observeAllMaps(): Flow<List<MindMapEntity>> =
        mapDao.observeAllMaps()

    suspend fun getNodesForMapOnce(mapId: Long): List<NodeEntity> =
        nodeDao.getNodesForMap(mapId)

    suspend fun addGroup(group: com.example.data.local.NodeGroupEntity): Long =
        database.withTransaction {
            val id = groupDao.insertGroup(group)
            touchMapAndNotify(group.mapId)
            id
        }

    suspend fun updateGroup(group: com.example.data.local.NodeGroupEntity) {
        database.withTransaction {
            groupDao.updateGroup(group)
            touchMapAndNotify(group.mapId)
        }
    }

    suspend fun deleteGroup(mapId: Long, groupId: Long) {
        database.withTransaction {
            groupDao.deleteGroupById(groupId)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateAutoNumbering(mapId: Long, enabled: Boolean) {
        mapDao.updateAutoNumbering(mapId, enabled, System.currentTimeMillis())
    }

    suspend fun updateShowSumRollup(mapId: Long, enabled: Boolean) {
        mapDao.updateShowSumRollup(mapId, enabled, System.currentTimeMillis())
    }

    suspend fun updateHandDrawnStyle(mapId: Long, enabled: Boolean) {
        mapDao.updateHandDrawnStyle(mapId, enabled, System.currentTimeMillis())
    }

    suspend fun updateAnimatedConnectors(mapId: Long, enabled: Boolean) {
        mapDao.updateAnimatedConnectors(mapId, enabled, System.currentTimeMillis())
    }

    suspend fun updateConnectorStyle(mapId: Long, style: ConnectorStyle) {
        mapDao.updateConnectorStyle(mapId, style.storageKey, System.currentTimeMillis())
    }

    suspend fun updateNodeMath(mapId: Long, nodeId: Long, numericValue: Double?, numericUnit: String) {
        database.withTransaction {
            val node = nodeDao.getNodeById(nodeId) ?: return@withTransaction
            nodeDao.updateNode(node.copy(numericValue = numericValue, numericUnit = numericUnit.trim()))
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodeInterMapLink(mapId: Long, nodeId: Long, targetMapId: Long?, targetNodeId: Long?) {
        database.withTransaction {
            val node = nodeDao.getNodeById(nodeId) ?: return@withTransaction
            nodeDao.updateNode(node.copy(linkedMapId = targetMapId, linkedNodeId = targetNodeId))
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodeVoiceNote(
        mapId: Long,
        nodeId: Long,
        voiceNotePath: String?,
        voiceNoteDurationMs: Long,
    ) {
        database.withTransaction {
            val node = nodeDao.getNodeById(nodeId) ?: return@withTransaction
            nodeDao.updateNode(
                node.copy(
                    voiceNotePath = voiceNotePath,
                    voiceNoteDurationMs = if (voiceNotePath.isNullOrBlank()) 0L else voiceNoteDurationMs.coerceAtLeast(0L),
                )
            )
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodeReminder(
        mapId: Long,
        nodeId: Long,
        reminderAtMs: Long?,
    ) {
        database.withTransaction {
            val node = nodeDao.getNodeById(nodeId) ?: return@withTransaction
            nodeDao.updateNode(
                node.copy(reminderAtMs = reminderAtMs?.takeIf { it > 0L })
            )
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodeTaskTracking(
        mapId: Long,
        nodeId: Long,
        priority: String,
        manualProgress: Int?,
        dueDateMs: Long?,
        isTaskDone: Boolean,
        showSubtaskRollup: Boolean,
    ) {
        database.withTransaction {
            val node = nodeDao.getNodeById(nodeId) ?: return@withTransaction
            nodeDao.updateNode(
                node.copy(
                    priority = priority.ifBlank { "NONE" },
                    manualProgress = manualProgress?.coerceIn(0, 100),
                    dueDateMs = dueDateMs?.takeIf { it > 0L },
                    isTaskDone = isTaskDone,
                    showSubtaskRollup = showSubtaskRollup,
                )
            )
            touchMapAndNotify(mapId)
        }
    }

    suspend fun replaceTextInMap(
        mapId: Long,
        query: String,
        replacement: String,
        replaceAll: Boolean,
        targetNodeId: Long? = null,
        caseSensitive: Boolean = false,
    ): Int {
        if (query.isBlank()) return 0
        return database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId)
            var count = 0
            val updated = mutableListOf<NodeEntity>()
            val ignoreCase = !caseSensitive
            for (node in nodes) {
                if (!replaceAll && targetNodeId != null && node.id != targetNodeId) continue
                val newText = node.text.replace(query, replacement, ignoreCase = ignoreCase)
                val newNote = node.note.replace(query, replacement, ignoreCase = ignoreCase)
                if (newText != node.text || newNote != node.note) {
                    updated.add(node.copy(text = newText, note = newNote))
                    count++
                    if (!replaceAll) break
                }
            }
            if (updated.isNotEmpty()) {
                nodeDao.updateNodes(updated)
                touchMapAndNotify(mapId)
            }
            count
        }
    }

    suspend fun addAiExpandedChildren(
        mapId: Long,
        parent: NodeEntity,
        items: List<com.example.data.network.AiTopicSuggestion>,
        layoutType: MapLayoutType,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<Long> = database.withTransaction {
        val allNodes = nodeDao.getNodesForMap(mapId)
        val siblings = allNodes.filter { it.parentId == parent.id }.toMutableList()
        var nextOrder = (siblings.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val insertedIds = mutableListOf<Long>()
        val colorCycle = NodePalette.branchCycleHexes

        items.forEachIndexed { idx, item ->
            val pos = TreeLayoutEngine.suggestNewChildPosition(
                parent = parent,
                existingSiblings = siblings,
                newNodeText = item.text,
                layoutType = layoutType,
                measuredSizesDp = measuredSizesDp,
            )
            val colorHex = if (parent.parentId == null) {
                colorCycle[(nextOrder + idx) % colorCycle.size]
            } else {
                parent.colorHex
            }
            val newNode = NodeEntity(
                mapId = mapId,
                parentId = parent.id,
                isFloating = false,
                text = item.text.trim(),
                note = item.note.trim(),
                posX = pos.x,
                posY = pos.y,
                colorHex = colorHex,
                textColorHex = NodePalette.readableTextHex(colorHex),
                shape = NodeShape.ROUNDED.storageKey,
                orderIndex = nextOrder++,
                iconEmoji = item.emoji.trim(),
            )
            val newId = nodeDao.insertNode(newNode)
            insertedIds.add(newId)
            siblings.add(newNode.copy(id = newId))
        }
        if (parent.isCollapsed && insertedIds.isNotEmpty()) {
            nodeDao.updateCollapsed(parent.id, false)
        }
        if (insertedIds.isNotEmpty()) {
            touchMapAndNotify(mapId)
        }
        insertedIds
    }

    suspend fun ensureWelcomeMapSeeded() {
        if (themePreferences.hasSeededWelcomeMap()) return
        if (mapDao.getMapCount() == 0) {
            database.withTransaction {
                val mapId = mapDao.insertMap(WelcomeMapSeeder.buildWelcomeMap())
                val insertedByKey = mutableMapOf<String, Long>()
                val allSpecs = WelcomeMapSeeder.buildWelcomeNodes()
                for (spec in allSpecs) {
                    val parentId = spec.parentKey?.let { insertedByKey[it] }
                    val nodeId = nodeDao.insertNode(
                        WelcomeMapSeeder.toNodeEntity(mapId, parentId, spec)
                    )
                    insertedByKey[spec.key] = nodeId
                }
                val insertedNodes = nodeDao.getNodesForMap(mapId)
                val arranged = TreeLayoutEngine.arrange(insertedNodes, MapLayoutType.TREE_RIGHT)
                nodeDao.updateNodes(arranged)

                // Seed a couple of sample checklist items & a note so Progress Roll-up shines on first launch
                val o1Id = insertedByKey["o1"]
                val o2Id = insertedByKey["o2"]
                val organizeId = insertedByKey["organize"]
                if (o1Id != null && o2Id != null) {
                    checklistDao.insertItems(
                        listOf(
                            NodeChecklistItemEntity(nodeId = o1Id, text = "Add a child branch", isDone = true, orderIndex = 0),
                            NodeChecklistItemEntity(nodeId = o1Id, text = "Try adding a sibling node", isDone = false, orderIndex = 1),
                            NodeChecklistItemEntity(nodeId = o2Id, text = "Explore all 5 layouts", isDone = true, orderIndex = 0),
                        )
                    )
                }
                if (organizeId != null && insertedByKey["gestures"] != null) {
                    linkDao.insertLink(
                        NodeLinkEntity(
                            mapId = mapId,
                            fromNodeId = insertedByKey.getValue("gestures"),
                            toNodeId = organizeId,
                            label = "Flows into",
                            lineStyle = LinkLineStyle.DASHED.storageKey,
                            colorHex = "#38BDF8",
                        )
                    )
                }
            }
        }
        themePreferences.markWelcomeMapSeeded()
        onMapsChanged?.invoke()
    }

    suspend fun createMapWithRoot(title: String, folderId: Long? = null): Long {
        val cleanTitle = title.trim().ifEmpty { "Untitled Mind Map" }
        val settings = themePreferences.settingsFlow.first()
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val mapId = mapDao.insertMap(
                MindMapEntity(
                    title = cleanTitle,
                    layoutType = settings.defaultLayout.storageKey,
                    isPinned = false,
                    createdAt = now,
                    updatedAt = now,
                    folderId = folderId,
                )
            )
            nodeDao.insertNode(
                NodeEntity(
                    mapId = mapId,
                    parentId = null,
                    isFloating = false,
                    text = cleanTitle,
                    posX = 0f,
                    posY = 0f,
                    colorHex = NodePalette.ROOT_DEFAULT_HEX,
                    textColorHex = NodePalette.ROOT_TEXT_HEX,
                    shape = settings.defaultNodeShape.storageKey,
                    isCollapsed = false,
                    orderIndex = 0,
                )
            )
            mapId
        }.also {
            onMapsChanged?.invoke()
            onDataMutated?.invoke()
        }
    }

    suspend fun renameMap(mapId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        mapDao.renameMap(mapId, clean, System.currentTimeMillis())
        onMapsChanged?.invoke()
        onDataMutated?.invoke()
    }

    suspend fun togglePinned(map: MindMapEntity) {
        mapDao.updatePinned(map.id, !map.isPinned, System.currentTimeMillis())
        onMapsChanged?.invoke()
        onDataMutated?.invoke()
    }

    suspend fun deleteMap(mapId: Long) {
        mapDao.deleteMapById(mapId)
        onMapDeleted?.invoke(mapId)
        onMapsChanged?.invoke()
        onDataMutated?.invoke()
    }

    suspend fun duplicateMap(sourceMapId: Long): Long? {
        return database.withTransaction {
            val source = mapDao.getMapById(sourceMapId) ?: return@withTransaction null
            val sourceNodes = nodeDao.getNodesForMap(sourceMapId)
            val sourceChecklists = checklistDao.getChecklistItemsForMap(sourceMapId)
            val sourceLinks = linkDao.getLinksForMap(sourceMapId)
            val now = System.currentTimeMillis()

            val newMapId = mapDao.insertMap(
                source.copy(
                    id = 0L,
                    title = "${source.title} (Copy)",
                    isPinned = false,
                    createdAt = now,
                    updatedAt = now,
                )
            )

            val oldToNewId = mutableMapOf<Long, Long>()
            val childrenByParent = sourceNodes.groupBy { it.parentId }
            val queue = ArrayDeque<NodeEntity>()
            val sourceIds = sourceNodes.map { it.id }.toSet()
            sourceNodes
                .filter { it.parentId == null || it.parentId !in sourceIds }
                .forEach { queue.add(it) }

            val visited = mutableSetOf<Long>()
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                if (!visited.add(node.id)) continue
                val mappedParentId = node.parentId?.let { oldToNewId[it] }
                val newId = nodeDao.insertNode(
                    node.copy(
                        id = 0L,
                        mapId = newMapId,
                        parentId = mappedParentId,
                    )
                )
                oldToNewId[node.id] = newId
                childrenByParent[node.id].orEmpty().forEach { queue.add(it) }
            }

            // Copy checklists with remapped node IDs
            val newChecklists = sourceChecklists.mapNotNull { item ->
                val newNodeId = oldToNewId[item.nodeId] ?: return@mapNotNull null
                item.copy(id = 0L, nodeId = newNodeId)
            }
            if (newChecklists.isNotEmpty()) {
                checklistDao.insertItems(newChecklists)
            }

            // Copy cross-links with remapped node IDs
            val newLinks = sourceLinks.mapNotNull { link ->
                val fromId = oldToNewId[link.fromNodeId] ?: return@mapNotNull null
                val toId = oldToNewId[link.toNodeId] ?: return@mapNotNull null
                link.copy(id = 0L, mapId = newMapId, fromNodeId = fromId, toNodeId = toId)
            }
            if (newLinks.isNotEmpty()) {
                linkDao.insertLinks(newLinks)
            }
            newMapId
        }?.also {
            onMapsChanged?.invoke()
            onDataMutated?.invoke()
        }
    }

    suspend fun addFloatingNode(
        mapId: Long,
        posX: Float,
        posY: Float,
        text: String = "Floating Note",
    ): Long {
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val floatingCount = allNodes.count { it.isFloating }
            val (colorHex, textHex) = NodePalette.nextBranchColor(floatingCount + 2)
            val newId = nodeDao.insertNode(
                NodeEntity(
                    mapId = mapId,
                    parentId = null,
                    isFloating = true,
                    text = text,
                    posX = posX,
                    posY = posY,
                    colorHex = colorHex,
                    textColorHex = textHex,
                    shape = NodeShape.ROUNDED.storageKey,
                    isCollapsed = false,
                    orderIndex = floatingCount,
                )
            )
            touchMapAndNotify(mapId)
            newId
        }
    }

    suspend fun addChildNode(
        mapId: Long,
        parent: NodeEntity,
        text: String = "New Idea",
        layoutType: MapLayoutType = MapLayoutType.TREE_RIGHT,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): Long {
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val siblings = allNodes.filter { it.parentId == parent.id }
            val nextOrder = (siblings.maxOfOrNull { it.orderIndex } ?: -1) + 1

            val (colorHex, textHex) = if (parent.isMainRoot) {
                NodePalette.nextBranchColor(siblings.size)
            } else {
                parent.colorHex to parent.textColorHex
            }

            val effectiveLayout = if (parent.isFloating) MapLayoutType.TREE_RIGHT else layoutType
            val suggested = TreeLayoutEngine.suggestNewChildPosition(
                parent = parent,
                existingSiblings = siblings,
                newNodeText = text,
                layoutType = effectiveLayout,
                measuredSizesDp = measuredSizesDp,
            )

            if (parent.isCollapsed) {
                nodeDao.updateCollapsed(parent.id, false)
            }

            val newId = nodeDao.insertNode(
                NodeEntity(
                    mapId = mapId,
                    parentId = parent.id,
                    isFloating = false,
                    text = text,
                    posX = suggested.x,
                    posY = suggested.y,
                    colorHex = colorHex,
                    textColorHex = textHex,
                    shape = if (parent.parentId == null) NodeShape.ROUNDED.storageKey else parent.shape,
                    isCollapsed = false,
                    orderIndex = nextOrder,
                )
            )
            touchMapAndNotify(mapId)
            newId
        }
    }

    suspend fun addSiblingNode(
        mapId: Long,
        selectedNode: NodeEntity,
        text: String = "New Idea",
        layoutType: MapLayoutType = MapLayoutType.TREE_RIGHT,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): Long? {
        val parentId = selectedNode.parentId ?: return null
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val parent = allNodes.firstOrNull { it.id == parentId } ?: return@withTransaction null
            val siblings = allNodes.filter { it.parentId == parentId }
            val nextOrder = (siblings.maxOfOrNull { it.orderIndex } ?: -1) + 1

            val (colorHex, textHex) = if (parent.isMainRoot) {
                NodePalette.nextBranchColor(siblings.size)
            } else {
                selectedNode.colorHex to selectedNode.textColorHex
            }

            val suggested = TreeLayoutEngine.suggestNewChildPosition(
                parent = parent,
                existingSiblings = siblings,
                newNodeText = text,
                layoutType = layoutType,
                measuredSizesDp = measuredSizesDp,
            )

            val newId = nodeDao.insertNode(
                NodeEntity(
                    mapId = mapId,
                    parentId = parentId,
                    isFloating = false,
                    text = text,
                    posX = suggested.x,
                    posY = suggested.y,
                    colorHex = colorHex,
                    textColorHex = textHex,
                    shape = selectedNode.shape,
                    isCollapsed = false,
                    orderIndex = nextOrder,
                )
            )
            touchMapAndNotify(mapId)
            newId
        }
    }

    suspend fun updateNodePosition(mapId: Long, nodeId: Long, posX: Float, posY: Float) {
        database.withTransaction {
            nodeDao.updatePosition(nodeId, posX, posY)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodePositionsBatch(mapId: Long, newPositions: Map<Long, WorldPoint>) {
        if (newPositions.isEmpty()) return
        database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId)
            val updated = nodes.mapNotNull { node ->
                val p = newPositions[node.id] ?: return@mapNotNull null
                node.copy(posX = p.x, posY = p.y)
            }
            if (updated.isNotEmpty()) {
                nodeDao.updateNodes(updated)
                touchMapAndNotify(mapId)
            }
        }
    }

    suspend fun updateNodeText(mapId: Long, nodeId: Long, text: String) {
        val clean = text.trim().ifEmpty { "Idea" }
        database.withTransaction {
            nodeDao.updateText(nodeId, clean)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodeRichDetails(
        mapId: Long,
        nodeId: Long,
        iconEmoji: String,
        note: String,
        url: String,
        tagsJson: String,
        imagePath: String?,
    ) {
        database.withTransaction {
            val existing = nodeDao.getNodeById(nodeId) ?: return@withTransaction
            nodeDao.updateNode(
                existing.copy(
                    iconEmoji = iconEmoji.trim(),
                    note = note,
                    url = url.trim(),
                    tagsJson = tagsJson,
                    imagePath = imagePath,
                )
            )
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodeColor(mapId: Long, nodeId: Long, colorHex: String) {
        val textHex = NodePalette.readableTextHex(colorHex)
        database.withTransaction {
            nodeDao.updateColors(nodeId, colorHex, textHex)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodesColorBatch(mapId: Long, nodeIds: Collection<Long>, colorHex: String) {
        if (nodeIds.isEmpty()) return
        val idSet = nodeIds.toSet()
        val textHex = NodePalette.readableTextHex(colorHex)
        database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId)
            val updated = nodes
                .filter { it.id in idSet }
                .map { it.copy(colorHex = colorHex, textColorHex = textHex) }
            if (updated.isNotEmpty()) {
                nodeDao.updateNodes(updated)
                touchMapAndNotify(mapId)
            }
        }
    }

    suspend fun updateNodeShape(mapId: Long, nodeId: Long, shape: NodeShape) {
        database.withTransaction {
            nodeDao.updateShape(nodeId, shape.storageKey)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateNodesShapeBatch(mapId: Long, nodeIds: Collection<Long>, shape: NodeShape) {
        if (nodeIds.isEmpty()) return
        val idSet = nodeIds.toSet()
        database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId)
            val updated = nodes
                .filter { it.id in idSet }
                .map { it.copy(shape = shape.storageKey) }
            if (updated.isNotEmpty()) {
                nodeDao.updateNodes(updated)
                touchMapAndNotify(mapId)
            }
        }
    }

    suspend fun toggleNodeCollapsed(
        mapId: Long,
        node: NodeEntity,
        layoutType: MapLayoutType? = null,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): Boolean {
        return database.withTransaction {
            val nextCollapsed = !node.isCollapsed
            nodeDao.updateCollapsed(node.id, nextCollapsed)
            if (layoutType != null) {
                val updatedNodes = nodeDao.getNodesForMap(mapId)
                val arranged = TreeLayoutEngine.arrange(updatedNodes, layoutType, measuredSizesDp)
                if (arranged.isNotEmpty()) {
                    nodeDao.updateNodes(arranged)
                }
            }
            touchMapAndNotify(mapId)
            nextCollapsed
        }
    }

    suspend fun expandAllNodes(
        mapId: Long,
        layoutType: MapLayoutType? = null,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): Int {
        return database.withTransaction {
            val expandedCount = nodeDao.expandAllForMap(mapId)
            if (expandedCount > 0 && layoutType != null) {
                val updatedNodes = nodeDao.getNodesForMap(mapId)
                val arranged = TreeLayoutEngine.arrange(updatedNodes, layoutType, measuredSizesDp)
                if (arranged.isNotEmpty()) {
                    nodeDao.updateNodes(arranged)
                }
            }
            if (expandedCount > 0) {
                touchMapAndNotify(mapId)
            }
            expandedCount
        }
    }

    suspend fun expandAncestorsOf(mapId: Long, nodeId: Long) {
        database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId)
            val ancestorIds = NodeGeometry.collectAncestorIds(nodeId, nodes).toSet()
            val toExpand = nodes
                .filter { it.id in ancestorIds && it.isCollapsed }
                .map { it.copy(isCollapsed = false) }
            if (toExpand.isNotEmpty()) {
                nodeDao.updateNodes(toExpand)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Checklists
    // -------------------------------------------------------------------------
    suspend fun addChecklistItem(mapId: Long, nodeId: Long, text: String): Long? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        return database.withTransaction {
            val items = checklistDao.getItemsForNode(nodeId)
            val nextOrder = (items.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val id = checklistDao.insertItem(
                NodeChecklistItemEntity(
                    nodeId = nodeId,
                    text = clean,
                    isDone = false,
                    orderIndex = nextOrder,
                )
            )
            touchMapAndNotify(mapId)
            id
        }
    }

    suspend fun toggleChecklistDone(mapId: Long, itemId: Long, isDone: Boolean) {
        database.withTransaction {
            checklistDao.updateDone(itemId, isDone)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun updateChecklistText(mapId: Long, itemId: Long, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        database.withTransaction {
            checklistDao.updateText(itemId, clean)
            touchMapAndNotify(mapId)
        }
    }

    suspend fun moveChecklistItem(mapId: Long, nodeId: Long, itemId: Long, moveUp: Boolean) {
        database.withTransaction {
            val items = checklistDao.getItemsForNode(nodeId).toMutableList()
            val idx = items.indexOfFirst { it.id == itemId }
            val targetIdx = if (moveUp) idx - 1 else idx + 1
            if (idx < 0 || targetIdx !in items.indices) return@withTransaction
            val moved = items.removeAt(idx)
            items.add(targetIdx, moved)
            checklistDao.updateItems(items.mapIndexed { i, it -> it.copy(orderIndex = i) })
            touchMapAndNotify(mapId)
        }
    }

    suspend fun deleteChecklistItem(mapId: Long, itemId: Long) {
        database.withTransaction {
            checklistDao.deleteItemById(itemId)
            touchMapAndNotify(mapId)
        }
    }

    // -------------------------------------------------------------------------
    // Cross-Links (Relationship Arrows)
    // -------------------------------------------------------------------------
    suspend fun addLink(
        mapId: Long,
        fromNodeId: Long,
        toNodeId: Long,
        label: String = "",
        lineStyle: LinkLineStyle = LinkLineStyle.DASHED,
        colorHex: String = "#38BDF8",
        arrowMode: LinkArrowMode = LinkArrowMode.ONE_WAY,
    ): Long? {
        if (fromNodeId == toNodeId) return null
        return database.withTransaction {
            val existing = linkDao.getLinksForMap(mapId)
            val duplicate = existing.any {
                (it.fromNodeId == fromNodeId && it.toNodeId == toNodeId) ||
                    (it.fromNodeId == toNodeId && it.toNodeId == fromNodeId)
            }
            if (duplicate) return@withTransaction null
            val id = linkDao.insertLink(
                NodeLinkEntity(
                    mapId = mapId,
                    fromNodeId = fromNodeId,
                    toNodeId = toNodeId,
                    label = label.trim(),
                    lineStyle = lineStyle.storageKey,
                    colorHex = colorHex,
                    arrowMode = arrowMode.storageKey,
                )
            )
            touchMapAndNotify(mapId)
            id
        }
    }

    suspend fun updateLink(link: NodeLinkEntity) {
        database.withTransaction {
            linkDao.updateLink(link.copy(label = link.label.trim()))
            touchMapAndNotify(link.mapId)
        }
    }

    suspend fun deleteLink(mapId: Long, linkId: Long) {
        database.withTransaction {
            linkDao.deleteLinkById(linkId)
            touchMapAndNotify(mapId)
        }
    }

    // -------------------------------------------------------------------------
    // Deletions (main Root protected; Floating Nodes deletable)
    // -------------------------------------------------------------------------
    suspend fun deleteNodeSubtree(mapId: Long, nodeId: Long): Int {
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val target = allNodes.firstOrNull { it.id == nodeId } ?: return@withTransaction 0
            if (target.isMainRoot) return@withTransaction 0
            val idsToDelete = NodeGeometry.computeSubtreeIds(nodeId, allNodes)
            nodeDao.deleteNodesByIds(idsToDelete)
            touchMapAndNotify(mapId)
            idsToDelete.size
        }
    }

    suspend fun deleteNodesBatch(mapId: Long, selectedIds: Collection<Long>): DeleteBatchResult {
        if (selectedIds.isEmpty()) return DeleteBatchResult(0, false)
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val selectedSet = selectedIds.toSet()
            val rootNode = allNodes.firstOrNull { it.isMainRoot }
            val rootSkipped = rootNode != null && rootNode.id in selectedSet

            val deletableTargets = allNodes.filter { it.id in selectedSet && !it.isMainRoot }
            val allIdsToDelete = mutableSetOf<Long>()
            for (target in deletableTargets) {
                allIdsToDelete.addAll(NodeGeometry.computeSubtreeIds(target.id, allNodes))
            }
            if (rootNode != null) {
                allIdsToDelete.remove(rootNode.id)
            }
            if (allIdsToDelete.isNotEmpty()) {
                nodeDao.deleteNodesByIds(allIdsToDelete.toList())
                touchMapAndNotify(mapId)
            }
            DeleteBatchResult(deletedCount = allIdsToDelete.size, rootSkipped = rootSkipped)
        }
    }

    suspend fun applyLayout(
        mapId: Long,
        layoutType: MapLayoutType,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<NodeEntity> {
        return database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId)
            val arranged = TreeLayoutEngine.arrange(nodes, layoutType, measuredSizesDp)
            nodeDao.updateNodes(arranged)
            mapDao.updateLayoutType(mapId, layoutType.storageKey, System.currentTimeMillis())
            arranged
        }
    }

    // -------------------------------------------------------------------------
    // Outline Hierarchy Actions
    // -------------------------------------------------------------------------
    suspend fun indentNode(mapId: Long, nodeId: Long): Boolean {
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val node = allNodes.firstOrNull { it.id == nodeId } ?: return@withTransaction false
            val parentId = node.parentId ?: return@withTransaction false
            val siblings = allNodes
                .filter { it.parentId == parentId }
                .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            val index = siblings.indexOfFirst { it.id == nodeId }
            if (index <= 0) return@withTransaction false

            val newParent = siblings[index - 1]
            val newParentKids = allNodes.filter { it.parentId == newParent.id }
            val nextOrder = (newParentKids.maxOfOrNull { it.orderIndex } ?: -1) + 1

            val updatedList = mutableListOf<NodeEntity>()
            updatedList.add(node.copy(parentId = newParent.id, orderIndex = nextOrder, isFloating = false))
            if (newParent.isCollapsed) {
                updatedList.add(newParent.copy(isCollapsed = false))
            }
            siblings.filter { it.id != nodeId }.forEachIndexed { i, sib ->
                if (sib.orderIndex != i) {
                    updatedList.add(sib.copy(orderIndex = i))
                }
            }
            nodeDao.updateNodes(updatedList)
            touchMapAndNotify(mapId)
            true
        }
    }

    suspend fun outdentNode(mapId: Long, nodeId: Long): Boolean {
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val node = allNodes.firstOrNull { it.id == nodeId } ?: return@withTransaction false
            val parentId = node.parentId ?: return@withTransaction false
            val parent = allNodes.firstOrNull { it.id == parentId } ?: return@withTransaction false
            val grandParentId = parent.parentId ?: return@withTransaction false

            val parentSiblings = allNodes
                .filter { it.parentId == grandParentId }
                .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
                .toMutableList()
            val parentIndex = parentSiblings.indexOfFirst { it.id == parentId }
            val insertIndex = if (parentIndex >= 0) parentIndex + 1 else parentSiblings.size

            parentSiblings.add(insertIndex, node.copy(parentId = grandParentId, isFloating = false))

            val updatedList = mutableListOf<NodeEntity>()
            parentSiblings.forEachIndexed { i, sib ->
                updatedList.add(sib.copy(orderIndex = i))
            }
            allNodes
                .filter { it.parentId == parentId && it.id != nodeId }
                .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
                .forEachIndexed { i, sib ->
                    if (sib.orderIndex != i) {
                        updatedList.add(sib.copy(orderIndex = i))
                    }
                }
            nodeDao.updateNodes(updatedList)
            touchMapAndNotify(mapId)
            true
        }
    }

    suspend fun moveNodeSibling(mapId: Long, nodeId: Long, moveUp: Boolean): Boolean {
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val node = allNodes.firstOrNull { it.id == nodeId } ?: return@withTransaction false
            val parentId = node.parentId ?: return@withTransaction false

            val siblings = allNodes
                .filter { it.parentId == parentId }
                .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
                .toMutableList()
            val index = siblings.indexOfFirst { it.id == nodeId }
            val targetIndex = if (moveUp) index - 1 else index + 1
            if (index < 0 || targetIndex !in siblings.indices) return@withTransaction false

            val item = siblings.removeAt(index)
            siblings.add(targetIndex, item)
            nodeDao.updateNodes(siblings.mapIndexed { i, sib -> sib.copy(orderIndex = i) })
            touchMapAndNotify(mapId)
            true
        }
    }

    /**
     * Transactional snapshot restore for Undo/Redo (preserves exact node IDs, checklists, and cross-links).
     */
    suspend fun restoreMapSnapshot(mapId: Long, snapshot: MapSnapshot) {
        database.withTransaction {
            val map = mapDao.getMapById(mapId) ?: return@withTransaction
            nodeDao.deleteAllNodesForMap(mapId)

            val byParent = snapshot.nodes.groupBy { it.parentId }
            val ids = snapshot.nodes.map { it.id }.toSet()
            val queue = ArrayDeque<NodeEntity>()
            snapshot.nodes
                .filter { it.parentId == null || it.parentId !in ids }
                .forEach { queue.add(it) }
            val ordered = mutableListOf<NodeEntity>()
            val visited = mutableSetOf<Long>()
            while (queue.isNotEmpty()) {
                val n = queue.removeFirst()
                if (!visited.add(n.id)) continue
                ordered.add(n.copy(mapId = mapId))
                byParent[n.id].orEmpty().forEach { queue.add(it) }
            }
            if (ordered.isNotEmpty()) {
                nodeDao.insertNodes(ordered)
            }
            val validIds = ordered.map { it.id }.toSet()
            val validChecklists = snapshot.checklistItems.filter { it.nodeId in validIds }
            if (validChecklists.isNotEmpty()) {
                checklistDao.insertItems(validChecklists)
            }
            val validLinks = snapshot.links.filter { it.fromNodeId in validIds && it.toNodeId in validIds }
            if (validLinks.isNotEmpty()) {
                linkDao.insertLinks(validLinks.map { it.copy(mapId = mapId) })
            }
            groupDao.deleteAllGroupsForMap(mapId)
            if (snapshot.groups.isNotEmpty()) {
                groupDao.insertGroups(snapshot.groups.map { it.copy(mapId = mapId) })
            }
            val now = System.currentTimeMillis()
            mapDao.updateLayoutType(map.id, snapshot.layoutType, now)
            mapDao.updateConnectorStyle(map.id, snapshot.connectorStyle, now)
        }
    }

    // -------------------------------------------------------------------------
    // Group 4: Atomic JSON Import, Branch Attachment, Templates & Export
    // -------------------------------------------------------------------------
    suspend fun createMapFromTemplate(
        template: MindFlowTemplate,
        titleOverride: String? = null,
        layoutOverride: MapLayoutType? = null,
        folderId: Long? = null,
        language: AppLanguage = AppLanguage.ENGLISH,
    ): Long {
        val localizedDefaultTitle = template.localizedTitle(language)
        return importMindMapAsNewMap(
            document = template.toDocument(language),
            titleOverride = titleOverride?.trim()?.ifEmpty { localizedDefaultTitle } ?: localizedDefaultTitle,
            layoutOverride = layoutOverride ?: template.layout,
            folderId = folderId,
            starterGroups = template.groups,
            language = language,
        )
    }

    suspend fun importMindMapAsNewMap(
        document: ParsedMindMapDocument,
        titleOverride: String? = null,
        layoutOverride: MapLayoutType? = null,
        folderId: Long? = null,
        starterGroups: List<TemplateGroupSpec> = emptyList(),
        language: AppLanguage = AppLanguage.ENGLISH,
    ): Long = withContext(Dispatchers.IO) {
        val finalTitle = titleOverride?.trim()?.ifEmpty { document.title } ?: document.title
        val finalLayout = layoutOverride ?: document.layout
        val now = System.currentTimeMillis()

        database.withTransaction {
            val mapId = mapDao.insertMap(
                MindMapEntity(
                    title = finalTitle,
                    layoutType = finalLayout.storageKey,
                    isPinned = false,
                    createdAt = now,
                    updatedAt = now,
                    folderId = folderId,
                )
            )

            val idByTempId = mutableMapOf<String, Long>()
            val idByTextLower = mutableMapOf<String, Long>()
            val checklistBatch = mutableListOf<NodeChecklistItemEntity>()

            suspend fun insertSubtree(
                spec: ParsedMindNode,
                parentId: Long?,
                orderIndex: Int,
                isFloating: Boolean,
                inheritedColor: String?,
            ): Long {
                val colorHex = when {
                    parentId == null && !isFloating -> spec.colorHex ?: NodePalette.ROOT_DEFAULT_HEX
                    spec.colorHex != null -> spec.colorHex
                    inheritedColor != null -> inheritedColor
                    else -> NodePalette.nextBranchColor(orderIndex).first
                }
                val shapeKey = if (parentId == null && !isFloating && spec.shape == NodeShape.ROUNDED) {
                    NodeShape.PILL.storageKey
                } else {
                    spec.shape.storageKey
                }

                val nodeId = nodeDao.insertNode(
                    NodeEntity(
                        mapId = mapId,
                        parentId = parentId,
                        isFloating = isFloating,
                        text = spec.text,
                        note = spec.note,
                        posX = if (isFloating) 320f + orderIndex * 60f else 0f,
                        posY = if (isFloating) 220f + orderIndex * 110f else 0f,
                        colorHex = colorHex,
                        textColorHex = NodePalette.readableTextHex(colorHex),
                        shape = shapeKey,
                        isCollapsed = spec.isCollapsed,
                        orderIndex = orderIndex,
                        url = spec.url,
                        iconEmoji = spec.emoji,
                        tagsJson = NodeTagsCodec.encode(spec.tags),
                        priority = spec.priority,
                        manualProgress = spec.manualProgress,
                        isTaskDone = spec.isTaskDone,
                    )
                )

                spec.tempId?.let { idByTempId.putIfAbsent(it, nodeId) }
                idByTextLower.putIfAbsent(spec.text.lowercase(), nodeId)

                spec.checklist.forEachIndexed { idx, itemText ->
                    val done = spec.checklistDoneFlags.getOrElse(idx) { false }
                    checklistBatch.add(
                        NodeChecklistItemEntity(
                            nodeId = nodeId,
                            text = itemText,
                            isDone = done,
                            orderIndex = idx,
                        )
                    )
                }

                spec.children.forEachIndexed { idx, child ->
                    val nextInherited = if (parentId == null && !isFloating) {
                        child.colorHex ?: NodePalette.nextBranchColor(idx).first
                    } else {
                        colorHex
                    }
                    insertSubtree(
                        spec = child,
                        parentId = nodeId,
                        orderIndex = idx,
                        isFloating = false,
                        inheritedColor = nextInherited,
                    )
                }
                return nodeId
            }

            insertSubtree(
                spec = document.root,
                parentId = null,
                orderIndex = 0,
                isFloating = false,
                inheritedColor = null,
            )

            document.floatingRoots.forEachIndexed { idx, fSpec ->
                insertSubtree(
                    spec = fSpec,
                    parentId = null,
                    orderIndex = idx,
                    isFloating = true,
                    inheritedColor = NodePalette.nextBranchColor(idx + 2).first,
                )
            }

            if (checklistBatch.isNotEmpty()) {
                checklistDao.insertItems(checklistBatch)
            }

            val linksToInsert = resolveParsedLinks(mapId, document.links, idByTempId, idByTextLower)
            if (linksToInsert.isNotEmpty()) {
                linkDao.insertLinks(linksToInsert)
            }

            if (starterGroups.isNotEmpty()) {
                val groupEntities = starterGroups.mapNotNull { spec ->
                    val resolvedMemberIds = spec.memberTempIds
                        .mapNotNull { idByTempId[it] }
                        .distinct()
                    if (resolvedMemberIds.isEmpty()) return@mapNotNull null
                    NodeGroupEntity(
                        mapId = mapId,
                        type = spec.type.storageKey,
                        memberNodeIdsJson = NodeGroupIdsCodec.encode(resolvedMemberIds),
                        label = spec.label.resolve(language),
                        colorHex = spec.colorHex,
                        style = spec.style.storageKey,
                    )
                }
                if (groupEntities.isNotEmpty()) {
                    groupDao.insertGroups(groupEntities)
                }
            }

            val allNodes = nodeDao.getNodesForMap(mapId)
            val arranged = TreeLayoutEngine.arrange(allNodes, finalLayout)
            nodeDao.updateNodes(arranged)
            mapId
        }.also { onMapsChanged?.invoke() }
    }

    suspend fun importBranchUnderNode(
        mapId: Long,
        parentNodeId: Long,
        document: ParsedMindMapDocument,
    ): BranchImportResult? = withContext(Dispatchers.IO) {
        database.withTransaction {
            val map = mapDao.getMapById(mapId) ?: return@withTransaction null
            val existingNodes = nodeDao.getNodesForMap(mapId)
            val parent = existingNodes.firstOrNull { it.id == parentNodeId } ?: return@withTransaction null
            val existingSiblings = existingNodes.filter { it.parentId == parentNodeId }
            val startOrderIndex = (existingSiblings.maxOfOrNull { it.orderIndex } ?: -1) + 1

            if (parent.isCollapsed) {
                nodeDao.updateCollapsed(parent.id, false)
            }

            val baseBranchColor = if (parent.isMainRoot) {
                document.root.colorHex ?: NodePalette.nextBranchColor(existingSiblings.size).first
            } else {
                document.root.colorHex ?: parent.colorHex
            }

            val idByTempId = mutableMapOf<String, Long>()
            val idByTextLower = existingNodes.associate { it.text.lowercase() to it.id }.toMutableMap()
            val checklistBatch = mutableListOf<NodeChecklistItemEntity>()
            var insertedNodes = 0

            suspend fun insertBranchSubtree(
                spec: ParsedMindNode,
                targetParentId: Long,
                orderIndex: Int,
                inheritedColor: String,
                isBranchRoot: Boolean,
            ): Long {
                val colorHex = spec.colorHex ?: inheritedColor
                val nodeId = nodeDao.insertNode(
                    NodeEntity(
                        mapId = mapId,
                        parentId = targetParentId,
                        isFloating = false,
                        text = spec.text,
                        note = spec.note,
                        posX = parent.posX + 200f,
                        posY = parent.posY,
                        colorHex = colorHex,
                        textColorHex = NodePalette.readableTextHex(colorHex),
                        shape = if (isBranchRoot && parent.isMainRoot && spec.shape == NodeShape.PILL) {
                            NodeShape.ROUNDED.storageKey
                        } else {
                            spec.shape.storageKey
                        },
                        isCollapsed = spec.isCollapsed,
                        orderIndex = orderIndex,
                        url = spec.url,
                        iconEmoji = spec.emoji,
                        tagsJson = NodeTagsCodec.encode(spec.tags),
                    )
                )
                insertedNodes++
                spec.tempId?.let { idByTempId.putIfAbsent(it, nodeId) }
                idByTextLower[spec.text.lowercase()] = nodeId

                spec.checklist.forEachIndexed { idx, itemText ->
                    val done = spec.checklistDoneFlags.getOrElse(idx) { false }
                    checklistBatch.add(
                        NodeChecklistItemEntity(
                            nodeId = nodeId,
                            text = itemText,
                            isDone = done,
                            orderIndex = idx,
                        )
                    )
                }

                spec.children.forEachIndexed { idx, child ->
                    insertBranchSubtree(
                        spec = child,
                        targetParentId = nodeId,
                        orderIndex = idx,
                        inheritedColor = colorHex,
                        isBranchRoot = false,
                    )
                }
                return nodeId
            }

            val branchRootId = insertBranchSubtree(
                spec = document.root,
                targetParentId = parent.id,
                orderIndex = startOrderIndex,
                inheritedColor = baseBranchColor,
                isBranchRoot = true,
            )

            if (checklistBatch.isNotEmpty()) {
                checklistDao.insertItems(checklistBatch)
            }

            val linksToInsert = resolveParsedLinks(mapId, document.links, idByTempId, idByTextLower)
            if (linksToInsert.isNotEmpty()) {
                linkDao.insertLinks(linksToInsert)
            }

            // Re-arrange cleanly so the newly attached branch has zero overlap (floating nodes preserved!)
            val layoutType = MapLayoutType.fromKey(map.layoutType)
            val allNodesAfter = nodeDao.getNodesForMap(mapId)
            val arranged = TreeLayoutEngine.arrange(allNodesAfter, layoutType)
            nodeDao.updateNodes(arranged)
            touchMapAndNotify(mapId)

            BranchImportResult(
                branchRootNodeId = branchRootId,
                insertedNodeCount = insertedNodes,
                insertedChecklistCount = checklistBatch.size,
                insertedLinkCount = linksToInsert.size,
            )
        }
    }

    private fun resolveParsedLinks(
        mapId: Long,
        parsedLinks: List<ParsedMindLink>,
        idByTempId: Map<String, Long>,
        idByTextLower: Map<String, Long>,
    ): List<NodeLinkEntity> {
        val seenPairs = mutableSetOf<Pair<Long, Long>>()
        return parsedLinks.mapNotNull { link ->
            val fromId = idByTempId[link.fromRef] ?: idByTextLower[link.fromRef.lowercase()] ?: return@mapNotNull null
            val toId = idByTempId[link.toRef] ?: idByTextLower[link.toRef.lowercase()] ?: return@mapNotNull null
            if (fromId == toId) return@mapNotNull null
            val canonical = if (fromId < toId) fromId to toId else toId to fromId
            if (!seenPairs.add(canonical)) return@mapNotNull null
            NodeLinkEntity(
                mapId = mapId,
                fromNodeId = fromId,
                toNodeId = toId,
                label = link.label,
                lineStyle = link.lineStyle.storageKey,
                colorHex = link.colorHex,
            )
        }
    }

    suspend fun getMapExportData(mapId: Long): MapExportData? = withContext(Dispatchers.IO) {
        database.withTransaction {
            val map = mapDao.getMapById(mapId) ?: return@withTransaction null
            val folderName = map.folderId?.let { fId -> folderDao.getFolderById(fId)?.name }.orEmpty()
            MapExportData(
                map = map,
                nodes = nodeDao.getNodesForMap(mapId),
                checklistItems = checklistDao.getChecklistItemsForMap(mapId),
                links = linkDao.getLinksForMap(mapId),
                groups = groupDao.getGroupsForMap(mapId),
                folderName = folderName,
            )
        }
    }

    suspend fun buildMapExportJson(mapId: Long): String? = withContext(Dispatchers.Default) {
        val data = getMapExportData(mapId) ?: return@withContext null
        MindFlowJsonCodec.exportToJson(
            map = data.map,
            nodes = data.nodes,
            checklistItems = data.checklistItems,
            links = data.links,
        )
    }

    suspend fun buildMapMarkdown(
        mapId: Long,
        options: MarkdownExportOptions = MarkdownExportOptions(),
    ): String? = withContext(Dispatchers.Default) {
        val data = getMapExportData(mapId) ?: return@withContext null
        MarkdownExporter.export(
            map = data.map,
            nodes = data.nodes,
            checklistItems = data.checklistItems,
            links = data.links,
            options = options,
        )
    }

    suspend fun buildMapSvg(
        mapId: Long,
        lightBackground: Boolean,
    ): String? = withContext(Dispatchers.Default) {
        val data = getMapExportData(mapId) ?: return@withContext null
        val checklistByNodeId = data.checklistItems.groupBy { it.nodeId }
        val progressMap = NodeProgressCalculator.compute(data.nodes, checklistByNodeId)
        MindMapSvgExporter.export(
            map = data.map,
            allNodes = data.nodes,
            links = data.links,
            groups = data.groups,
            progressByNodeId = progressMap,
            lightBackground = lightBackground,
        )
    }

    suspend fun buildMapCsv(mapId: Long): String? = withContext(Dispatchers.Default) {
        val data = getMapExportData(mapId) ?: return@withContext null
        MindMapCsvExporter.export(
            map = data.map,
            nodes = data.nodes,
            checklistItems = data.checklistItems,
            folderName = data.folderName,
        )
    }

    suspend fun buildMapOpml(mapId: Long): String? = withContext(Dispatchers.Default) {
        val data = getMapExportData(mapId) ?: return@withContext null
        MindMapXmlCodec.exportOpml(
            map = data.map,
            nodes = data.nodes,
            checklistItems = data.checklistItems,
        )
    }

    suspend fun buildMapFreeMind(mapId: Long): String? = withContext(Dispatchers.Default) {
        val data = getMapExportData(mapId) ?: return@withContext null
        MindMapXmlCodec.exportFreeMind(
            map = data.map,
            nodes = data.nodes,
            checklistItems = data.checklistItems,
        )
    }

    // -------------------------------------------------------------------------
    // Group 8: Global Search & Multi-Select Bulk Node Actions
    // -------------------------------------------------------------------------
    suspend fun searchNodesAcrossMaps(query: String): List<NodeEntity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        nodeDao.searchNodesAcrossMaps(clean)
    }

    suspend fun addOrRemoveTagBatch(
        mapId: Long,
        nodeIds: Collection<Long>,
        rawTag: String,
        add: Boolean,
    ): Int {
        val cleanTag = rawTag.trim().removePrefix("#").trim()
        if (cleanTag.isEmpty() || nodeIds.isEmpty()) return 0
        val idSet = nodeIds.toSet()
        return database.withTransaction {
            val nodes = nodeDao.getNodesForMap(mapId).filter { it.id in idSet }
            val updated = mutableListOf<NodeEntity>()
            for (node in nodes) {
                val current = NodeTagsCodec.decode(node.tagsJson).toMutableList()
                val changed = if (add) {
                    if (current.any { it.equals(cleanTag, ignoreCase = true) }) false
                    else current.add(cleanTag)
                } else {
                    current.removeAll { it.equals(cleanTag, ignoreCase = true) }
                }
                if (changed) {
                    updated.add(node.copy(tagsJson = NodeTagsCodec.encode(current)))
                }
            }
            if (updated.isNotEmpty()) {
                nodeDao.updateNodes(updated)
                touchMapAndNotify(mapId)
            }
            updated.size
        }
    }

    suspend fun moveNodesUnderParent(
        mapId: Long,
        nodeIds: Collection<Long>,
        newParentId: Long,
        layoutType: MapLayoutType,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): Int {
        val idSet = nodeIds.toSet()
        if (idSet.isEmpty()) return 0
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val newParent = allNodes.firstOrNull { it.id == newParentId } ?: return@withTransaction 0
            val existingChildren = allNodes.filter { it.parentId == newParentId }
            var nextOrder = (existingChildren.maxOfOrNull { it.orderIndex } ?: -1) + 1

            // Filter out main root, self, and any node whose subtree contains newParentId (prevents cycles)
            val movable = allNodes.filter { candidate ->
                candidate.id in idSet &&
                    !candidate.isMainRoot &&
                    candidate.id != newParentId &&
                    candidate.parentId != newParentId &&
                    newParentId !in NodeGeometry.computeSubtreeIds(candidate.id, allNodes)
            }
            if (movable.isEmpty()) return@withTransaction 0

            val movableSet = movable.map { it.id }.toSet()
            // Keep only top-most selected roots so parent+child selected together remain nested
            val topMovable = movable.filter { it.parentId == null || it.parentId !in movableSet }
            val updatedList = topMovable.map { node ->
                node.copy(
                    parentId = newParentId,
                    isFloating = false,
                    orderIndex = nextOrder++,
                )
            }.toMutableList()
            if (newParent.isCollapsed) {
                updatedList.add(newParent.copy(isCollapsed = false))
            }
            nodeDao.updateNodes(updatedList)
            val after = nodeDao.getNodesForMap(mapId)
            val arranged = TreeLayoutEngine.arrange(after, layoutType, measuredSizesDp)
            nodeDao.updateNodes(arranged)
            touchMapAndNotify(mapId)
            topMovable.size
        }
    }

    suspend fun duplicateSelectedSubtrees(
        mapId: Long,
        nodeIds: Collection<Long>,
        layoutType: MapLayoutType,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<Long> {
        val idSet = nodeIds.toSet()
        if (idSet.isEmpty()) return emptyList()
        return database.withTransaction {
            val allNodes = nodeDao.getNodesForMap(mapId)
            val allChecklists = checklistDao.getChecklistItemsForMap(mapId)
            val allLinks = linkDao.getLinksForMap(mapId)

            val selectedNonRoot = allNodes.filter { it.id in idSet && !it.isMainRoot }
            if (selectedNonRoot.isEmpty()) return@withTransaction emptyList()

            // Collect top-most roots among selected nodes to avoid double-cloning nested selections
            val allSelectedDescendants = mutableSetOf<Long>()
            for (n in selectedNonRoot) {
                val kids = NodeGeometry.computeSubtreeIds(n.id, allNodes).filter { it != n.id }
                allSelectedDescendants.addAll(kids)
            }
            val topRoots = selectedNonRoot.filter { it.id !in allSelectedDescendants }
            val childrenByParent = allNodes.groupBy { it.parentId }

            val oldToNewId = mutableMapOf<Long, Long>()
            val newTopIds = mutableListOf<Long>()
            val checklistBatch = mutableListOf<NodeChecklistItemEntity>()

            suspend fun cloneSubtree(node: NodeEntity, targetParentId: Long?, orderIndex: Int, isTop: Boolean) {
                val newId = nodeDao.insertNode(
                    node.copy(
                        id = 0L,
                        parentId = targetParentId,
                        text = if (isTop) "${node.text} (Copy)" else node.text,
                        posX = if (node.isFloating && isTop) node.posX + 48f else node.posX,
                        posY = if (node.isFloating && isTop) node.posY + 48f else node.posY,
                        orderIndex = orderIndex,
                        // Clear reminder timestamp on duplicates to avoid duplicate alarm notifications
                        reminderAtMs = null,
                    )
                )
                oldToNewId[node.id] = newId
                if (isTop) newTopIds.add(newId)
                allChecklists
                    .filter { it.nodeId == node.id }
                    .forEach { item -> checklistBatch.add(item.copy(id = 0L, nodeId = newId)) }
                childrenByParent[node.id].orEmpty()
                    .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
                    .forEachIndexed { idx, child ->
                        cloneSubtree(child, newId, idx, isTop = false)
                    }
            }

            topRoots.forEachIndexed { idx, rootNode ->
                val siblingMax = allNodes
                    .filter { it.parentId == rootNode.parentId }
                    .maxOfOrNull { it.orderIndex } ?: 0
                cloneSubtree(
                    node = rootNode,
                    targetParentId = rootNode.parentId,
                    orderIndex = siblingMax + 1 + idx,
                    isTop = true,
                )
            }

            if (checklistBatch.isNotEmpty()) {
                checklistDao.insertItems(checklistBatch)
            }
            val newLinks = allLinks.mapNotNull { link ->
                val fromId = oldToNewId[link.fromNodeId] ?: return@mapNotNull null
                val toId = oldToNewId[link.toNodeId] ?: return@mapNotNull null
                if (fromId == toId) return@mapNotNull null
                link.copy(id = 0L, mapId = mapId, fromNodeId = fromId, toNodeId = toId)
            }
            if (newLinks.isNotEmpty()) {
                linkDao.insertLinks(newLinks)
            }

            val after = nodeDao.getNodesForMap(mapId)
            val arranged = TreeLayoutEngine.arrange(after, layoutType, measuredSizesDp)
            nodeDao.updateNodes(arranged)
            touchMapAndNotify(mapId)
            newTopIds
        }
    }
}
