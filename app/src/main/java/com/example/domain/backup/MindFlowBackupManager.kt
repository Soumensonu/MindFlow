package com.example.domain.backup

import androidx.room.withTransaction
import com.example.data.local.FolderEntity
import com.example.data.local.MindFlowDatabase
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.media.ImageAttachmentStorage
import kotlinx.coroutines.Dispatchers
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
) {
    private val folderDao = database.folderDao()
    private val mapDao = database.mindMapDao()
    private val nodeDao = database.nodeDao()
    private val checklistDao = database.nodeChecklistDao()
    private val linkDao = database.nodeLinkDao()

    suspend fun writeBackupZip(outputStream: OutputStream): BackupExportSummary =
        withContext(Dispatchers.IO) {
            data class ExportSnapshot(
                val folders: List<FolderEntity>,
                val maps: List<MindMapEntity>,
                val nodes: List<NodeEntity>,
                val checklists: List<NodeChecklistItemEntity>,
                val links: List<NodeLinkEntity>,
            )

            val (folders, maps, nodes, checklists, links) = database.withTransaction {
                ExportSnapshot(
                    folders = folderDao.getAllFolders(),
                    maps = mapDao.getAllMaps(),
                    nodes = nodeDao.getAllNodes(),
                    checklists = checklistDao.getAllChecklistItems(),
                    links = linkDao.getAllLinks(),
                )
            }

            // Deduplicate & map existing local image files to clean archive names under images/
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

            val manifest = JSONObject().apply {
                put("format", BACKUP_FORMAT_TAG)
                put("version", BACKUP_FORMAT_VERSION)
                put("createdAt", System.currentTimeMillis())

                put("folders", JSONArray().apply {
                    folders.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("name", f.name)
                            put("colorHex", f.colorHex)
                            put("createdAt", f.createdAt)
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

        // First write restored image files with fresh UUID names into internal filesDir/mindflow_images/
        val newPathByArchiveName = mutableMapOf<String, String>()
        preview.imageBytesByArchiveName.forEach { (archiveName, bytes) ->
            val ext = File(archiveName).extension.ifEmpty { "jpg" }
            val savedPath = imageStorage.saveRestoredImageBytes(ext, bytes)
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
                    )
                )
                mapIdMap[oldId] = newId
            }

            // Parse nodes into memory so we insert parents before children cleanly (FK safe)
            data class RawNodeRecord(
                val oldId: Long,
                val oldMapId: Long,
                val oldParentId: Long?,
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

                rawNodes.add(
                    RawNodeRecord(
                        oldId = oldId,
                        oldMapId = oldMapId,
                        oldParentId = oldParentId,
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
                    )
                )
            }
            if (linkBatch.isNotEmpty()) {
                linkDao.insertLinks(linkBatch)
            }

            BackupRestoreSummary(
                folderCount = folderIdMap.size,
                mapCount = mapIdMap.size,
                nodeCount = nodeIdMap.size,
                imageCount = newPathByArchiveName.size,
            )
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
        private const val BACKUP_FORMAT_VERSION = 1
        private const val MANIFEST_ENTRY_NAME = "backup_manifest.json"
        private const val MAX_SINGLE_ENTRY_BYTES = 16L * 1024L * 1024L // 16 MB per entry
        private const val MAX_TOTAL_BACKUP_BYTES = 128L * 1024L * 1024L // 128 MB archive cap
    }
}
