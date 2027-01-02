package com.example.domain.backup

import androidx.room.withTransaction
import com.example.data.local.FolderEntity
import com.example.data.local.MindFlowDatabase
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.data.media.ImageAttachmentStorage
import com.example.data.media.VoiceNoteStorage
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.domain.layout.MapLayoutType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class BackupRestoreMode {
    MERGE,
    REPLACE_ALL,
}

data class BackupPreview(
    val formatVersion: Int,
    val createdAt: Long,
    val folderCount: Int,
    val mapCount: Int,
    val nodeCount: Int,
    val checklistCount: Int,
    val linkCount: Int,
    val imageCount: Int,
    internal val rawManifestJson: String,
    internal val imageBytesByArchiveName: Map<String, ByteArray>,
)

data class BackupExportSummary(
    val folderCount: Int,
    val mapCount: Int,
    val nodeCount: Int,
    val imageCount: Int,
)

data class BackupRestoreSummary(
    val folderCount: Int,
    val mapCount: Int,
    val nodeCount: Int,
    val imageCount: Int,
)

/**
 * Full offline `.zip` backup & restore engine covering folders, mind maps, nodes,
 * checklists, relationship cross-links, and attached offline images.
 * Enforces safe Zip entry path sanitization and atomic Room transactions on restore.
 */
class MindFlowBackupManager(
    private val database: MindFlowDatabase,
    private val imageStorage: ImageAttachmentStorage,
    private val voiceNoteStorage: VoiceNoteStorage? = null,
    private val themePreferences: ThemePreferences? = null,
) {
    private val folderDao = database.folderDao()
    private val mapDao = database.mindMapDao()
    private val nodeDao = database.nodeDao()
    private val checklistDao = database.nodeChecklistDao()
    private val linkDao = database.nodeLinkDao()
    private val groupDao = database.nodeGroupDao()

    suspend fun writeBackupZip(outputStream: OutputStream): BackupExportSummary =
        withContext(Dispatchers.IO) {
            data class ExportSnapshot(
                val folders: List<FolderEntity>,
                val maps: List<MindMapEntity>,
                val nodes: List<NodeEntity>,
                val checklists: List<NodeChecklistItemEntity>,
                val links: List<NodeLinkEntity>,
                val groups: List<NodeGroupEntity>,
            )

            val (folders, maps, nodes, checklists, links, groups) = database.withTransaction {
                ExportSnapshot(
                    folders = folderDao.getAllFolders(),
                    maps = mapDao.getAllMaps(),
                    nodes = nodeDao.getAllNodes(),
                    checklists = checklistDao.getAllChecklistItems(),
                    links = linkDao.getAllLinks(),
                    groups = groupDao.getAllGroups(),
                )
            }

            // Deduplicate & map existing local image & audio files to clean archive names
            val archiveNameByPath = mutableMapOf<String, String>()
            val imageFilesToWrite = mutableListOf<Pair<String, File>>()
            var imgIdx = 0
            nodes.forEach { node ->
                val p = node.imagePath ?: return@forEach
                if (p in archiveNameByPath) return@forEach
                val file = File(p)
                if (file.exists() && file.isFile) {
                    val ext = file.extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "jpg" }
                    val safeName = "images/img_${imgIdx++}.$ext"
                    archiveNameByPath[p] = safeName
                    imageFilesToWrite.add(safeName to file)
                }
            }
            val voiceArchiveByPath = mutableMapOf<String, String>()
            val voiceFilesToWrite = mutableListOf<Pair<String, File>>()
            var voiceIdx = 0
            nodes.forEach { node ->
                val p = node.voiceNotePath ?: return@forEach
                if (p in voiceArchiveByPath) return@forEach
                val file = File(p)
                if (file.exists() && file.isFile) {
                    val ext = file.extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "m4a" }
                    val safeName = "audio/voice_${voiceIdx++}.$ext"
                    voiceArchiveByPath[p] = safeName
                    voiceFilesToWrite.add(safeName to file)
                }
            }

            val settingsSnapshot = themePreferences?.settingsFlow?.first()

            val manifest = JSONObject().apply {
                put("format", BACKUP_FORMAT_TAG)
                put("version", BACKUP_FORMAT_VERSION)
                put("createdAt", System.currentTimeMillis())

                if (settingsSnapshot != null) {
                    put("settings", JSONObject().apply {
                        put("themeMode", settingsSnapshot.themeMode.storageKey)
                        put("defaultLayout", settingsSnapshot.defaultLayout.storageKey)
                        put("showDotGrid", settingsSnapshot.showDotGrid)
                        put("defaultNodeShape", settingsSnapshot.defaultNodeShape.storageKey)
                        put("language", settingsSnapshot.language.code)
                    })
                }

                put("folders", JSONArray().apply {
                    folders.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("name", f.name)
                            put("colorHex", f.colorHex)
                            put("createdAt", f.createdAt)
                            put("iconKey", f.iconKey)
                        })
                    }
                })

                put("maps", JSONArray().apply {
                    maps.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("title", m.title)
                            put("layoutType", m.layoutType)
                            put("isPinned", m.isPinned)
                            put("createdAt", m.createdAt)
                            put("updatedAt", m.updatedAt)
                            if (m.folderId != null) put("folderId", m.folderId)
                            put("autoNumbering", m.autoNumbering)
                            put("showSumRollup", m.showSumRollup)
                            put("handDrawnStyle", m.handDrawnStyle)
                            put("animatedConnectors", m.animatedConnectors)
                            put("connectorStyle", m.connectorStyle)
                        })
                    }
                })

                put("nodes", JSONArray().apply {
                    nodes.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id)
                            put("mapId", n.mapId)
                            if (n.parentId != null) put("parentId", n.parentId)
                            put("isFloating", n.isFloating)
                            put("text", n.text)
                            put("note", n.note)
                            put("posX", n.posX.toDouble())
                            put("posY", n.posY.toDouble())
                            put("colorHex", n.colorHex)
                            put("textColorHex", n.textColorHex)
                            put("shape", n.shape)
                            put("isCollapsed", n.isCollapsed)
                            put("orderIndex", n.orderIndex)
                            put("url", n.url)
                            n.imagePath?.let { archiveNameByPath[it] }?.let { put("imageArchiveName", it) }
                            put("iconEmoji", n.iconEmoji)
                            put("tagsJson", n.tagsJson)
                            if (n.numericValue != null) put("numericValue", n.numericValue)
                            put("numericUnit", n.numericUnit)
                            if (n.linkedMapId != null) put("linkedMapId", n.linkedMapId)
                            if (n.linkedNodeId != null) put("linkedNodeId", n.linkedNodeId)
                            n.voiceNotePath?.let { voiceArchiveByPath[it] }?.let { put("voiceArchiveName", it) }
                            if (n.voiceNoteDurationMs > 0L) put("voiceNoteDurationMs", n.voiceNoteDurationMs)
                            if (n.reminderAtMs != null && n.reminderAtMs > 0L) put("reminderAtMs", n.reminderAtMs)
                            put("priority", n.priority)
                            if (n.manualProgress != null) put("manualProgress", n.manualProgress)
                            if (n.dueDateMs != null && n.dueDateMs > 0L) put("dueDateMs", n.dueDateMs)
                            put("isTaskDone", n.isTaskDone)
                            put("showSubtaskRollup", n.showSubtaskRollup)
                        })
                    }
                })

                put("checklists", JSONArray().apply {
                    checklists.forEach { c ->
                        put(JSONObject().apply {
                            put("nodeId", c.nodeId)
                            put("text", c.text)
                            put("isDone", c.isDone)
                            put("orderIndex", c.orderIndex)
                        })
                    }
                })

                put("links", JSONArray().apply {
                    links.forEach { l ->
                        put(JSONObject().apply {
                            put("mapId", l.mapId)
                            put("fromNodeId", l.fromNodeId)
                            put("toNodeId", l.toNodeId)
                            put("label", l.label)
                            put("lineStyle", l.lineStyle)
                            put("colorHex", l.colorHex)
                            put("arrowMode", l.arrowMode)
                        })
                    }
                })

                put("groups", JSONArray().apply {
                    groups.forEach { g ->
                        put(JSONObject().apply {
                            put("mapId", g.mapId)
                            put("type", g.type)
                            put("memberNodeIdsJson", g.memberNodeIdsJson)
                            put("label", g.label)
                            put("colorHex", g.colorHex)
                            put("style", g.style)
                        })
                    }
                })
            }

            ZipOutputStream(outputStream).use { zip ->
                val manifestBytes = manifest.toString(2).toByteArray(Charsets.UTF_8)
                zip.putNextEntry(ZipEntry(MANIFEST_ENTRY_NAME))
                zip.write(manifestBytes)
                zip.closeEntry()

                imageFilesToWrite.forEach { (archiveName, file) ->
                    zip.putNextEntry(ZipEntry(archiveName))
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
                voiceFilesToWrite.forEach { (archiveName, file) ->
                    zip.putNextEntry(ZipEntry(archiveName))
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
                zip.finish()
            }

            BackupExportSummary(
                folderCount = folders.size,
                mapCount = maps.size,
                nodeCount = nodes.size,
                imageCount = imageFilesToWrite.size,
            )
        }

    suspend fun inspectBackupZip(inputStream: InputStream): Result<BackupPreview> =
        withContext(Dispatchers.IO) {
            try {
                var manifestJson: String? = null
                val imageBytesMap = mutableMapOf<String, ByteArray>()
                var totalReadBytes = 0L

                ZipInputStream(inputStream).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory) {
                            zip.closeEntry()
                            continue
                        }
                        val safeName = entry.name.replace('\\', '/')
                        if (safeName.contains("..") || safeName.startsWith("/")) {
                            zip.closeEntry()
                            continue
                        }

                        val bytes = readBoundedBytes(zip, MAX_SINGLE_ENTRY_BYTES)
                        totalReadBytes += bytes.size
                        if (totalReadBytes > MAX_TOTAL_BACKUP_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Backup archive exceeds safe size limit.")
                            )
                        }

                        when {
                            safeName == MANIFEST_ENTRY_NAME -> {
                                manifestJson = bytes.toString(Charsets.UTF_8)
                            }
                            safeName.startsWith("images/") -> {
                                val fileNameOnly = File(safeName).name
                                if (fileNameOnly.isNotEmpty()) {
                                    imageBytesMap["images/$fileNameOnly"] = bytes
                                }
                            }
                            safeName.startsWith("audio/") -> {
                                val fileNameOnly = File(safeName).name
                                if (fileNameOnly.isNotEmpty()) {
                                    imageBytesMap["audio/$fileNameOnly"] = bytes
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }

                val raw = manifestJson
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Not a valid MindFlow backup (.zip missing backup_manifest.json).")
                    )

                val obj = JSONObject(raw)
                val format = obj.optString("format", "")
                if (format != BACKUP_FORMAT_TAG) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Unsupported backup format.")
                    )
                }

                val version = obj.optInt("version", 1)
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val foldersArr = obj.optJSONArray("folders") ?: JSONArray()
                val mapsArr = obj.optJSONArray("maps") ?: JSONArray()
                val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
                val checklistsArr = obj.optJSONArray("checklists") ?: JSONArray()
                val linksArr = obj.optJSONArray("links") ?: JSONArray()

                Result.success(
                    BackupPreview(
                        formatVersion = version,
                        createdAt = createdAt,
                        folderCount = foldersArr.length(),
                        mapCount = mapsArr.length(),
                        nodeCount = nodesArr.length(),
                        checklistCount = checklistsArr.length(),
                        linkCount = linksArr.length(),
                        imageCount = imageBytesMap.size,
                        rawManifestJson = raw,
                        imageBytesByArchiveName = imageBytesMap,
                    )
                )
            } catch (ex: Exception) {
                Result.failure(
                    IllegalArgumentException(ex.message ?: "Could not read backup archive.")
                )
            }
        }

    suspend fun restoreBackup(
        preview: BackupPreview,
        mode: BackupRestoreMode,
    ): BackupRestoreSummary = withContext(Dispatchers.IO) {
        val manifest = JSONObject(preview.rawManifestJson)
        val foldersArr = manifest.optJSONArray("folders") ?: JSONArray()
        val mapsArr = manifest.optJSONArray("maps") ?: JSONArray()
        val nodesArr = manifest.optJSONArray("nodes") ?: JSONArray()
        val checklistsArr = manifest.optJSONArray("checklists") ?: JSONArray()
        val linksArr = manifest.optJSONArray("links") ?: JSONArray()
        val groupsArr = manifest.optJSONArray("groups") ?: JSONArray()

        // First write restored image & audio files with fresh UUID names into internal storage
        val newPathByArchiveName = mutableMapOf<String, String>()
        preview.imageBytesByArchiveName.forEach { (archiveName, bytes) ->
            val ext = File(archiveName).extension.ifEmpty { if (archiveName.startsWith("audio/")) "m4a" else "jpg" }
            val savedPath = if (archiveName.startsWith("audio/")) {
                voiceNoteStorage?.saveRestoredVoiceBytes(ext, bytes)
            } else {
                imageStorage.saveRestoredImageBytes(ext, bytes)
            }
            if (savedPath != null) {
                newPathByArchiveName[archiveName] = savedPath
            }
        }

        database.withTransaction {
            if (mode == BackupRestoreMode.REPLACE_ALL) {
                mapDao.deleteAllMaps()
                folderDao.deleteAllFolders()
            }

            val folderIdMap = mutableMapOf<Long, Long>()
            for (i in 0 until foldersArr.length()) {
                val f = foldersArr.optJSONObject(i) ?: continue
                val oldId = f.optLong("id")
                val newId = folderDao.insertFolder(
                    FolderEntity(
                        id = 0L,
                        name = f.optString("name", "Folder"),
                        colorHex = f.optString("colorHex", "#5B7CFA"),
                        createdAt = f.optLong("createdAt", System.currentTimeMillis()),
                        iconKey = f.optString("iconKey", "folder").ifBlank { "folder" },
                    )
                )
                folderIdMap[oldId] = newId
            }

            val mapIdMap = mutableMapOf<Long, Long>()
            for (i in 0 until mapsArr.length()) {
                val m = mapsArr.optJSONObject(i) ?: continue
                val oldId = m.optLong("id")
                val oldFolderId = if (m.has("folderId") && !m.isNull("folderId")) m.optLong("folderId") else null
                val mappedFolderId = oldFolderId?.let { folderIdMap[it] }
                val newId = mapDao.insertMap(
                    MindMapEntity(
                        id = 0L,
                        title = m.optString("title", "Untitled Mind Map"),
                        layoutType = m.optString("layoutType", MindMapEntity.DEFAULT_LAYOUT_TREE_RIGHT),
                        isPinned = m.optBoolean("isPinned", false),
                        createdAt = m.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = m.optLong("updatedAt", System.currentTimeMillis()),
                        folderId = mappedFolderId,
                        autoNumbering = m.optBoolean("autoNumbering", false),
                        showSumRollup = m.optBoolean("showSumRollup", false),
                        handDrawnStyle = m.optBoolean("handDrawnStyle", false),
                        animatedConnectors = m.optBoolean("animatedConnectors", false),
                        connectorStyle = m.optString("connectorStyle", "CURVED").ifBlank { "CURVED" },
                    )
                )
                mapIdMap[oldId] = newId
            }

            // Parse nodes into memory so we insert parents before children cleanly (FK safe)
            data class RawNodeRecord(
                val oldId: Long,
                val oldMapId: Long,
                val oldParentId: Long?,
                val oldLinkedMapId: Long?,
                val oldLinkedNodeId: Long?,
                val entity: NodeEntity,
            )

            val rawNodes = mutableListOf<RawNodeRecord>()
            for (i in 0 until nodesArr.length()) {
                val n = nodesArr.optJSONObject(i) ?: continue
                val oldId = n.optLong("id")
                val oldMapId = n.optLong("mapId")
                val newMapId = mapIdMap[oldMapId] ?: continue
                val oldParentId = if (n.has("parentId") && !n.isNull("parentId")) n.optLong("parentId") else null
                val imgArchive = n.optString("imageArchiveName", "").takeIf { it.isNotEmpty() }
                val restoredImagePath = imgArchive?.let { newPathByArchiveName[it] }
                val numericVal = if (n.has("numericValue") && !n.isNull("numericValue")) n.optDouble("numericValue") else null
                val oldLinkedMap = if (n.has("linkedMapId") && !n.isNull("linkedMapId")) n.optLong("linkedMapId") else null
                val oldLinkedNode = if (n.has("linkedNodeId") && !n.isNull("linkedNodeId")) n.optLong("linkedNodeId") else null
                val voiceArchive = n.optString("voiceArchiveName", "").takeIf { it.isNotEmpty() }
                val restoredVoicePath = voiceArchive?.let { newPathByArchiveName[it] }
                val voiceDuration = n.optLong("voiceNoteDurationMs", 0L).coerceAtLeast(0L)
                val reminderAt = if (n.has("reminderAtMs") && !n.isNull("reminderAtMs")) n.optLong("reminderAtMs").takeIf { it > 0L } else null

                rawNodes.add(
                    RawNodeRecord(
                        oldId = oldId,
                        oldMapId = oldMapId,
                        oldParentId = oldParentId,
                        oldLinkedMapId = oldLinkedMap,
                        oldLinkedNodeId = oldLinkedNode,
                        entity = NodeEntity(
                            id = 0L,
                            mapId = newMapId,
                            parentId = null,
                            isFloating = n.optBoolean("isFloating", false),
                            text = n.optString("text", "Idea"),
                            note = n.optString("note", ""),
                            posX = n.optDouble("posX", 0.0).toFloat(),
                            posY = n.optDouble("posY", 0.0).toFloat(),
                            colorHex = n.optString("colorHex", "#5B7CFA"),
                            textColorHex = n.optString("textColorHex", "#FFFFFF"),
                            shape = n.optString("shape", "ROUNDED"),
                            isCollapsed = n.optBoolean("isCollapsed", false),
                            orderIndex = n.optInt("orderIndex", 0),
                            url = n.optString("url", ""),
                            imagePath = restoredImagePath,
                            iconEmoji = n.optString("iconEmoji", ""),
                            tagsJson = n.optString("tagsJson", "[]"),
                            numericValue = numericVal,
                            numericUnit = n.optString("numericUnit", ""),
                            voiceNotePath = restoredVoicePath,
                            voiceNoteDurationMs = if (restoredVoicePath != null) voiceDuration else 0L,
                            reminderAtMs = reminderAt,
                            priority = n.optString("priority", "NONE").ifBlank { "NONE" },
                            manualProgress = if (n.has("manualProgress") && !n.isNull("manualProgress")) {
                                n.optInt("manualProgress").coerceIn(0, 100)
                            } else null,
                            dueDateMs = if (n.has("dueDateMs") && !n.isNull("dueDateMs")) {
                                n.optLong("dueDateMs").takeIf { it > 0L }
                            } else null,
                            isTaskDone = n.optBoolean("isTaskDone", false),
                            showSubtaskRollup = n.optBoolean("showSubtaskRollup", true),
                        ),
                    )
                )
            }

            val nodeIdMap = mutableMapOf<Long, Long>()
            val nodesByOldId = rawNodes.associateBy { it.oldId }
            val childrenByOldParent = rawNodes.groupBy { it.oldParentId }
            val queue = ArrayDeque<RawNodeRecord>()
            rawNodes
                .filter { it.oldParentId == null || it.oldParentId !in nodesByOldId }
                .forEach { queue.add(it) }
            val visited = mutableSetOf<Long>()

            while (queue.isNotEmpty()) {
                val rec = queue.removeFirst()
                if (!visited.add(rec.oldId)) continue
                val mappedParentId = rec.oldParentId?.let { nodeIdMap[it] }
                val newId = nodeDao.insertNode(rec.entity.copy(parentId = mappedParentId))
                nodeIdMap[rec.oldId] = newId
                childrenByOldParent[rec.oldId].orEmpty().forEach { queue.add(it) }
            }

            // Remap inter-map deep-link targets once every map & node has its new ID
            rawNodes.forEach { rec ->
                val newSelfId = nodeIdMap[rec.oldId] ?: return@forEach
                val newTargetMap = rec.oldLinkedMapId?.let { mapIdMap[it] }
                val newTargetNode = rec.oldLinkedNodeId?.let { nodeIdMap[it] }
                if (newTargetMap != null && newTargetNode != null) {
                    nodeDao.getNodeById(newSelfId)?.let { inserted ->
                        nodeDao.updateNode(
                            inserted.copy(linkedMapId = newTargetMap, linkedNodeId = newTargetNode)
                        )
                    }
                }
            }

            val checklistBatch = mutableListOf<NodeChecklistItemEntity>()
            for (i in 0 until checklistsArr.length()) {
                val c = checklistsArr.optJSONObject(i) ?: continue
                val newNodeId = nodeIdMap[c.optLong("nodeId")] ?: continue
                checklistBatch.add(
                    NodeChecklistItemEntity(
                        id = 0L,
                        nodeId = newNodeId,
                        text = c.optString("text", ""),
                        isDone = c.optBoolean("isDone", false),
                        orderIndex = c.optInt("orderIndex", 0),
                    )
                )
            }
            if (checklistBatch.isNotEmpty()) {
                checklistDao.insertItems(checklistBatch)
            }

            val linkBatch = mutableListOf<NodeLinkEntity>()
            for (i in 0 until linksArr.length()) {
                val l = linksArr.optJSONObject(i) ?: continue
                val newMapId = mapIdMap[l.optLong("mapId")] ?: continue
                val fromId = nodeIdMap[l.optLong("fromNodeId")] ?: continue
                val toId = nodeIdMap[l.optLong("toNodeId")] ?: continue
                if (fromId == toId) continue
                linkBatch.add(
                    NodeLinkEntity(
                        id = 0L,
                        mapId = newMapId,
                        fromNodeId = fromId,
                        toNodeId = toId,
                        label = l.optString("label", ""),
                        lineStyle = l.optString("lineStyle", "DASHED"),
                        colorHex = l.optString("colorHex", "#38BDF8"),
                        arrowMode = l.optString("arrowMode", "ONE_WAY").ifBlank { "ONE_WAY" },
                    )
                )
            }
            if (linkBatch.isNotEmpty()) {
                linkDao.insertLinks(linkBatch)
            }

            val groupBatch = mutableListOf<NodeGroupEntity>()
            for (i in 0 until groupsArr.length()) {
                val g = groupsArr.optJSONObject(i) ?: continue
                val newMapId = mapIdMap[g.optLong("mapId")] ?: continue
                val rawIds = g.optString("memberNodeIdsJson", "[]")
                val mappedIds = JSONArray()
                runCatching { JSONArray(rawIds) }.getOrNull()?.let { arr ->
                    for (j in 0 until arr.length()) {
                        nodeIdMap[arr.optLong(j)]?.let { mappedIds.put(it) }
                    }
                }
                if (mappedIds.length() > 0) {
                    groupBatch.add(
                        NodeGroupEntity(
                            id = 0L,
                            mapId = newMapId,
                            type = g.optString("type", "BOUNDARY"),
                            memberNodeIdsJson = mappedIds.toString(),
                            label = g.optString("label", ""),
                            colorHex = g.optString("colorHex", "#6366F1"),
                            style = g.optString("style", "DASHED"),
                        )
                    )
                }
            }
            if (groupBatch.isNotEmpty()) {
                groupDao.insertGroups(groupBatch)
            }

            BackupRestoreSummary(
                folderCount = folderIdMap.size,
                mapCount = mapIdMap.size,
                nodeCount = nodeIdMap.size,
                imageCount = newPathByArchiveName.size,
            )
        }.also {
            val settingsObj = manifest.optJSONObject("settings")
            if (settingsObj != null && themePreferences != null) {
                runCatching {
                    themePreferences.setThemeMode(ThemeMode.fromKey(settingsObj.optString("themeMode")))
                    themePreferences.setDefaultLayout(MapLayoutType.fromKey(settingsObj.optString("defaultLayout")))
                    if (settingsObj.has("showDotGrid")) {
                        themePreferences.setShowDotGrid(settingsObj.optBoolean("showDotGrid", true))
                    }
                    themePreferences.setDefaultNodeShape(NodeShape.fromKey(settingsObj.optString("defaultNodeShape")))
                    themePreferences.setLanguage(AppLanguage.fromCode(settingsObj.optString("language")))
                }
            }
        }
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Backup file entry exceeds safe size limit.")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        private const val BACKUP_FORMAT_TAG = "mindflow_backup"
        private const val BACKUP_FORMAT_VERSION = 3
        private const val MANIFEST_ENTRY_NAME = "backup_manifest.json"
        private const val MAX_SINGLE_ENTRY_BYTES = 16L * 1024L * 1024L // 16 MB per entry
        private const val MAX_TOTAL_BACKUP_BYTES = 128L * 1024L * 1024L // 128 MB archive cap
    }
}
