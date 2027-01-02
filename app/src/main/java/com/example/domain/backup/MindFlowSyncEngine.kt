package com.example.domain.backup

import android.app.PendingIntent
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
import com.example.data.network.DriveBackupResult
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.security.DriveBackupConfigStorage
import com.example.domain.layout.MapLayoutType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

data class SyncManifestMapEntry(
    val mapId: Long,
    val title: String,
    val updatedAt: Long,
    val deletedAt: Long = 0L,
    val deviceId: String = "",
)

data class SyncManifest(
    val updatedAtMs: Long,
    val lastDeviceId: String,
    val maps: List<SyncManifestMapEntry>,
)

data class SyncResultSummary(
    val downloadedCount: Int,
    val uploadedCount: Int,
    val deletedLocallyCount: Int,
    val syncedAtMs: Long,
    val statusLine: String,
)

sealed class SyncOutcome {
    data class Success(val summary: SyncResultSummary) : SyncOutcome()
    data class Error(
        val message: String,
        val needsConfig: Boolean = false,
        val resolutionIntent: PendingIntent? = null,
    ) : SyncOutcome()
}

/**
 * Multi-device cloud sync engine backed by Google Drive `appDataFolder`.
 *
 * Maintains a lightweight `sync_manifest.json` alongside `mindflow_cloud_backup.zip` to track
 * per-map `updatedAt`, `deletedAt` tombstones, and `deviceId` without modifying Room v5 schema.
 *
 * Merge guarantees:
 * - Newer live edits win by `updatedAt` (with a 1s clock-skew tolerance).
 * - Deleted-map tombstones prevent deleted maps from silently resurrecting across devices.
 * - A newer edit after a tombstone wins over the older tombstone so active work is never lost.
 * - Concurrent triggers are serialized with a [Mutex]; edit-triggered auto-sync is debounced.
 */
class MindFlowSyncEngine(
    private val database: MindFlowDatabase,
    private val imageStorage: ImageAttachmentStorage,
    private val voiceNoteStorage: VoiceNoteStorage,
    private val themePreferences: ThemePreferences,
    private val backupManager: MindFlowBackupManager,
    private val configStorage: DriveBackupConfigStorage,
    private val driveClient: GoogleDriveBackupClient,
    private val onMapsChanged: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var debounceJob: Job? = null

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun scheduleDebouncedAutoSync() {
        if (!configStorage.isAutoSyncAfterEditsEnabled()) return
        if (configStorage.getConnectedEmail().isBlank() && configStorage.getAccessToken().isBlank()) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(AUTO_SYNC_DEBOUNCE_MS)
            syncNow(silent = true)
        }
    }

    fun triggerLaunchAutoSync() {
        if (!configStorage.isAutoSyncOnLaunchEnabled()) return
        if (configStorage.getConnectedEmail().isBlank() && configStorage.getAccessToken().isBlank()) return
        if (!driveClient.isOnline()) return
        scope.launch {
            delay(LAUNCH_SYNC_DELAY_MS)
            syncNow(silent = true)
        }
    }

    suspend fun syncNow(silent: Boolean = false): SyncOutcome = withContext(Dispatchers.IO) {
        if (!syncMutex.tryLock()) {
            return@withContext SyncOutcome.Error("Sync is already in progress.")
        }
        _isSyncing.value = true
        try {
            if (!driveClient.isOnline()) {
                return@withContext SyncOutcome.Error(
                    "No internet connection. Your maps are safely saved offline."
                )
            }
            if (configStorage.getConnectedEmail().isBlank() && configStorage.getAccessToken().isBlank()) {
                return@withContext SyncOutcome.Error(
                    message = "Sign in with Google and grant Drive permission to sync across devices.",
                    needsConfig = true,
                )
            }

            val deviceId = configStorage.getDeviceId()
            val localMaps = database.mindMapDao().getAllMaps()
            val localMapById = localMaps.associateBy { it.id }
            val localTombstones = configStorage.getMapTombstones().toMutableMap()

            // 1. Download remote sync_manifest.json (null if first cloud sync on this account)
            val remoteManifestResult = driveClient.downloadAppDataFile(GoogleDriveBackupClient.SYNC_MANIFEST_FILE_NAME)
            val remoteManifest: SyncManifest? = when (remoteManifestResult) {
                is DriveBackupResult.Error -> {
                    if (!silent) configStorage.setLastSyncSummary(remoteManifestResult.message)
                    return@withContext SyncOutcome.Error(
                        message = remoteManifestResult.message,
                        needsConfig = remoteManifestResult.needsConfig,
                        resolutionIntent = remoteManifestResult.resolutionIntent,
                    )
                }
                is DriveBackupResult.Success -> {
                    val bytes = remoteManifestResult.data
                    if (bytes != null && bytes.isNotEmpty()) parseManifest(bytes.toString(Charsets.UTF_8)) else null
                }
            }

            val remoteEntriesById = remoteManifest?.maps?.associateBy { it.mapId }.orEmpty()
            val allIds = buildSet {
                addAll(localMapById.keys)
                addAll(remoteEntriesById.keys)
                addAll(localTombstones.keys)
            }

            val mapIdsToDownload = mutableSetOf<Long>()
            val mapIdsToDeleteLocally = mutableListOf<Long>()
            val finalTombstones = mutableMapOf<Long, Long>()
            var needUploadArchive = remoteManifest == null && localMaps.isNotEmpty()
            var needUploadManifest = false

            for (mapId in allIds) {
                val localMap = localMapById[mapId]
                val remote = remoteEntriesById[mapId]
                val localDeletedAt = localTombstones[mapId] ?: 0L
                val remoteDeletedAt = remote?.deletedAt ?: 0L

                when {
                    // Remote carries a tombstone
                    remoteDeletedAt > 0L -> {
                        if (localMap != null && localMap.updatedAt > remoteDeletedAt + CLOCK_SKEW_MS) {
                            // Local edit is newer than remote deletion -> local wins, clear tombstone
                            needUploadArchive = true
                            needUploadManifest = true
                        } else {
                            if (localMap != null) mapIdsToDeleteLocally.add(mapId)
                            finalTombstones[mapId] = maxOf(localDeletedAt, remoteDeletedAt)
                            if (localDeletedAt > remoteDeletedAt) needUploadManifest = true
                        }
                    }

                    // Local carries a tombstone (and remote is not tombstoned)
                    localDeletedAt > 0L -> {
                        if (remote != null && remote.updatedAt > localDeletedAt + CLOCK_SKEW_MS) {
                            // Remote edit is newer than local deletion -> cloud wins, resurrect cleanly
                            mapIdsToDownload.add(mapId)
                        } else {
                            // Local deletion wins -> publish tombstone so other devices delete it too
                            finalTombstones[mapId] = localDeletedAt
                            needUploadManifest = true
                            if (remote != null) needUploadArchive = true
                        }
                    }

                    // Both live
                    localMap != null && remote != null -> {
                        when {
                            remote.updatedAt > localMap.updatedAt + CLOCK_SKEW_MS -> {
                                mapIdsToDownload.add(mapId)
                            }
                            localMap.updatedAt > remote.updatedAt + CLOCK_SKEW_MS -> {
                                needUploadArchive = true
                                needUploadManifest = true
                            }
                        }
                    }

                    // Only exists on cloud
                    localMap == null && remote != null -> {
                        mapIdsToDownload.add(mapId)
                    }

                    // Only exists locally
                    localMap != null && remote == null -> {
                        needUploadArchive = true
                        needUploadManifest = true
                    }
                }
            }

            // 2. If remote has no sync_manifest.json yet, check if a legacy backup ZIP exists on Drive
            var legacyZipDownloaded: ByteArray? = null
            if (remoteManifest == null && localMaps.isEmpty()) {
                val legacyRes = driveClient.downloadAppDataFile(GoogleDriveBackupClient.BACKUP_FILE_NAME)
                if (legacyRes is DriveBackupResult.Success && legacyRes.data != null) {
                    legacyZipDownloaded = legacyRes.data
                }
            }

            var downloadedCount = 0
            var deletedLocallyCount = 0

            // 3. Apply remote deletions locally
            if (mapIdsToDeleteLocally.isNotEmpty()) {
                database.withTransaction {
                    mapIdsToDeleteLocally.forEach { id ->
                        database.mindMapDao().deleteMapById(id)
                        deletedLocallyCount++
                    }
                }
            }

            // 4. Download & apply new/newer maps from cloud archive
            if (mapIdsToDownload.isNotEmpty() || legacyZipDownloaded != null) {
                val zipBytes = legacyZipDownloaded ?: when (val dl = driveClient.downloadLatestBackupZip()) {
                    is DriveBackupResult.Success -> dl.data
                    is DriveBackupResult.Error -> {
                        if (!silent) configStorage.setLastSyncSummary(dl.message)
                        return@withContext SyncOutcome.Error(
                            message = dl.message,
                            needsConfig = dl.needsConfig,
                            resolutionIntent = dl.resolutionIntent,
                        )
                    }
                }
                val preview = backupManager.inspectBackupZip(ByteArrayInputStream(zipBytes))
                    .getOrElse { err ->
                        val msg = err.message ?: "Cloud archive could not be parsed."
                        if (!silent) configStorage.setLastSyncSummary(msg)
                        return@withContext SyncOutcome.Error(msg)
                    }
                downloadedCount = applySelectedMapsFromBackup(
                    preview = preview,
                    targetMapIds = if (legacyZipDownloaded != null) null else mapIdsToDownload,
                    restoreSettingsIfEmpty = localMaps.isEmpty(),
                )
            }

            // Persist merged tombstones
            configStorage.replaceMapTombstones(finalTombstones)

            // 5. Upload fresh archive + manifest if local had newer/new maps or new tombstones
            var uploadedCount = 0
            val refreshedLocalMaps = database.mindMapDao().getAllMaps()
            val refreshedById = refreshedLocalMaps.associateBy { it.id }

            if (needUploadArchive) {
                val zipBytes = ByteArrayOutputStream().use { out ->
                    backupManager.writeBackupZip(out)
                    out.toByteArray()
                }
                when (val up = driveClient.uploadBackupZip(zipBytes)) {
                    is DriveBackupResult.Success -> {
                        uploadedCount = refreshedLocalMaps.count { local ->
                            val remote = remoteEntriesById[local.id]
                            remote == null || remote.deletedAt > 0L || local.updatedAt > remote.updatedAt + CLOCK_SKEW_MS
                        }
                    }
                    is DriveBackupResult.Error -> {
                        if (!silent) configStorage.setLastSyncSummary(up.message)
                        return@withContext SyncOutcome.Error(
                            message = up.message,
                            needsConfig = up.needsConfig,
                            resolutionIntent = up.resolutionIntent,
                        )
                    }
                }
            }

            if (needUploadArchive || needUploadManifest || remoteManifest == null) {
                val mergedEntries = mutableListOf<SyncManifestMapEntry>()
                val mergedIds = buildSet {
                    addAll(refreshedById.keys)
                    addAll(finalTombstones.keys)
                }
                for (id in mergedIds) {
                    val tombTs = finalTombstones[id] ?: 0L
                    val local = refreshedById[id]
                    if (local != null && (tombTs == 0L || local.updatedAt > tombTs + CLOCK_SKEW_MS)) {
                        val originDevice = if (id in mapIdsToDownload) {
                            remoteEntriesById[id]?.deviceId.orEmpty().ifBlank { deviceId }
                        } else {
                            deviceId
                        }
                        mergedEntries.add(
                            SyncManifestMapEntry(
                                mapId = local.id,
                                title = local.title,
                                updatedAt = local.updatedAt,
                                deletedAt = 0L,
                                deviceId = originDevice,
                            )
                        )
                    } else if (tombTs > 0L) {
                        mergedEntries.add(
                            SyncManifestMapEntry(
                                mapId = id,
                                title = remoteEntriesById[id]?.title.orEmpty(),
                                updatedAt = tombTs,
                                deletedAt = tombTs,
                                deviceId = remoteEntriesById[id]?.deviceId.orEmpty().ifBlank { deviceId },
                            )
                        )
                    }
                }

                val manifestBytes = serializeManifest(
                    SyncManifest(
                        updatedAtMs = System.currentTimeMillis(),
                        lastDeviceId = deviceId,
                        maps = mergedEntries,
                    )
                ).toByteArray(Charsets.UTF_8)

                when (val upManifest = driveClient.uploadAppDataFile(
                    fileName = GoogleDriveBackupClient.SYNC_MANIFEST_FILE_NAME,
                    mimeType = "application/json",
                    contentBytes = manifestBytes,
                )) {
                    is DriveBackupResult.Error -> {
                        if (!silent) configStorage.setLastSyncSummary(upManifest.message)
                        return@withContext SyncOutcome.Error(
                            message = upManifest.message,
                            needsConfig = upManifest.needsConfig,
                            resolutionIntent = upManifest.resolutionIntent,
                        )
                    }
                    is DriveBackupResult.Success -> Unit
                }
            }

            val now = System.currentTimeMillis()
            configStorage.setLastSyncMs(now)
            val statusLine = buildStatusLine(downloadedCount, uploadedCount, deletedLocallyCount)
            configStorage.setLastSyncSummary(statusLine)

            if (downloadedCount > 0 || deletedLocallyCount > 0) {
                onMapsChanged()
            }

            SyncOutcome.Success(
                SyncResultSummary(
                    downloadedCount = downloadedCount,
                    uploadedCount = uploadedCount,
                    deletedLocallyCount = deletedLocallyCount,
                    syncedAtMs = now,
                    statusLine = statusLine,
                )
            )
        } catch (ex: Exception) {
            val msg = ex.message ?: "Cloud sync failed."
            if (!silent) configStorage.setLastSyncSummary(msg)
            SyncOutcome.Error(msg)
        } finally {
            _isSyncing.value = false
            syncMutex.unlock()
        }
    }

    private suspend fun applySelectedMapsFromBackup(
        preview: BackupPreview,
        targetMapIds: Set<Long>?,
        restoreSettingsIfEmpty: Boolean,
    ): Int {
        val manifest = JSONObject(preview.rawManifestJson)
        val foldersArr = manifest.optJSONArray("folders") ?: JSONArray()
        val mapsArr = manifest.optJSONArray("maps") ?: JSONArray()
        val nodesArr = manifest.optJSONArray("nodes") ?: JSONArray()
        val checklistsArr = manifest.optJSONArray("checklists") ?: JSONArray()
        val linksArr = manifest.optJSONArray("links") ?: JSONArray()
        val groupsArr = manifest.optJSONArray("groups") ?: JSONArray()

        // Restore image & audio files referenced by the archive
        val newPathByArchiveName = mutableMapOf<String, String>()
        preview.imageBytesByArchiveName.forEach { (archiveName, bytes) ->
            val ext = File(archiveName).extension.ifEmpty { if (archiveName.startsWith("audio/")) "m4a" else "jpg" }
            val savedPath = if (archiveName.startsWith("audio/")) {
                voiceNoteStorage.saveRestoredVoiceBytes(ext, bytes)
            } else {
                imageStorage.saveRestoredImageBytes(ext, bytes)
            }
            if (savedPath != null) {
                newPathByArchiveName[archiveName] = savedPath
            }
        }

        val appliedMapIds = mutableSetOf<Long>()
        database.withTransaction {
            val folderDao = database.folderDao()
            val mapDao = database.mindMapDao()
            val nodeDao = database.nodeDao()
            val checklistDao = database.nodeChecklistDao()
            val linkDao = database.nodeLinkDao()
            val groupDao = database.nodeGroupDao()

            // Match folders by name to avoid duplicating folders across repeated syncs
            val existingFoldersByName = folderDao.getAllFolders()
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()
            val folderIdMap = mutableMapOf<Long, Long>()
            for (i in 0 until foldersArr.length()) {
                val f = foldersArr.optJSONObject(i) ?: continue
                val oldId = f.optLong("id")
                val name = f.optString("name", "Folder").trim()
                val existing = existingFoldersByName[name.lowercase()]
                val iconKey = f.optString("iconKey", "folder").ifBlank { "folder" }
                val resolvedId = existing?.id ?: folderDao.insertFolder(
                    FolderEntity(
                        id = 0L,
                        name = name,
                        colorHex = f.optString("colorHex", "#5B7CFA"),
                        createdAt = f.optLong("createdAt", System.currentTimeMillis()),
                        iconKey = iconKey,
                    )
                ).also { newId ->
                    existingFoldersByName[name.lowercase()] = FolderEntity(
                        id = newId,
                        name = name,
                        colorHex = f.optString("colorHex", "#5B7CFA"),
                        createdAt = f.optLong("createdAt", System.currentTimeMillis()),
                        iconKey = iconKey,
                    )
                }
                folderIdMap[oldId] = resolvedId
            }

            // Upsert only selected maps (preserving exact mapId for future sync comparisons)
            for (i in 0 until mapsArr.length()) {
                val m = mapsArr.optJSONObject(i) ?: continue
                val mapId = m.optLong("id")
                if (targetMapIds != null && mapId !in targetMapIds) continue
                val oldFolderId = if (m.has("folderId") && !m.isNull("folderId")) m.optLong("folderId") else null
                val mappedFolderId = oldFolderId?.let { folderIdMap[it] }

                // Replace map row + clear its child rows cleanly (foreign keys cascade)
                mapDao.deleteMapById(mapId)
                mapDao.insertMap(
                    MindMapEntity(
                        id = mapId,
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
                appliedMapIds.add(mapId)
            }

            if (appliedMapIds.isEmpty()) return@withTransaction

            // Insert nodes parent-before-child cleanly with fresh auto-IDs inside applied maps
            data class RawNode(
                val oldId: Long,
                val oldParentId: Long?,
                val oldLinkedMapId: Long?,
                val oldLinkedNodeId: Long?,
                val entity: NodeEntity,
            )

            val rawNodes = mutableListOf<RawNode>()
            for (i in 0 until nodesArr.length()) {
                val n = nodesArr.optJSONObject(i) ?: continue
                val mapId = n.optLong("mapId")
                if (mapId !in appliedMapIds) continue
                val oldId = n.optLong("id")
                val oldParentId = if (n.has("parentId") && !n.isNull("parentId")) n.optLong("parentId") else null
                val imgArchive = n.optString("imageArchiveName", "").takeIf { it.isNotEmpty() }
                val voiceArchive = n.optString("voiceArchiveName", "").takeIf { it.isNotEmpty() }
                val restoredVoice = voiceArchive?.let { newPathByArchiveName[it] }
                rawNodes.add(
                    RawNode(
                        oldId = oldId,
                        oldParentId = oldParentId,
                        oldLinkedMapId = if (n.has("linkedMapId") && !n.isNull("linkedMapId")) n.optLong("linkedMapId") else null,
                        oldLinkedNodeId = if (n.has("linkedNodeId") && !n.isNull("linkedNodeId")) n.optLong("linkedNodeId") else null,
                        entity = NodeEntity(
                            id = 0L,
                            mapId = mapId,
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
                            imagePath = imgArchive?.let { newPathByArchiveName[it] },
                            iconEmoji = n.optString("iconEmoji", ""),
                            tagsJson = n.optString("tagsJson", "[]"),
                            numericValue = if (n.has("numericValue") && !n.isNull("numericValue")) n.optDouble("numericValue") else null,
                            numericUnit = n.optString("numericUnit", ""),
                            voiceNotePath = restoredVoice,
                            voiceNoteDurationMs = if (restoredVoice != null) n.optLong("voiceNoteDurationMs", 0L).coerceAtLeast(0L) else 0L,
                            reminderAtMs = if (n.has("reminderAtMs") && !n.isNull("reminderAtMs")) n.optLong("reminderAtMs").takeIf { it > 0L } else null,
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
            val queue = ArrayDeque<RawNode>()
            rawNodes
                .filter { it.oldParentId == null || it.oldParentId !in nodesByOldId }
                .forEach { queue.add(it) }
            val visited = mutableSetOf<Long>()
            while (queue.isNotEmpty()) {
                val rec = queue.removeFirst()
                if (!visited.add(rec.oldId)) continue
                val mappedParent = rec.oldParentId?.let { nodeIdMap[it] }
                val newId = nodeDao.insertNode(rec.entity.copy(parentId = mappedParent))
                nodeIdMap[rec.oldId] = newId
                childrenByOldParent[rec.oldId].orEmpty().forEach { queue.add(it) }
            }

            rawNodes.forEach { rec ->
                val selfId = nodeIdMap[rec.oldId] ?: return@forEach
                val targetMap = rec.oldLinkedMapId
                val targetNode = rec.oldLinkedNodeId?.let { nodeIdMap[it] }
                if (targetMap != null && targetNode != null) {
                    nodeDao.getNodeById(selfId)?.let { inserted ->
                        nodeDao.updateNode(inserted.copy(linkedMapId = targetMap, linkedNodeId = targetNode))
                    }
                }
            }

            val checklists = mutableListOf<NodeChecklistItemEntity>()
            for (i in 0 until checklistsArr.length()) {
                val c = checklistsArr.optJSONObject(i) ?: continue
                val mappedNodeId = nodeIdMap[c.optLong("nodeId")] ?: continue
                checklists.add(
                    NodeChecklistItemEntity(
                        id = 0L,
                        nodeId = mappedNodeId,
                        text = c.optString("text", ""),
                        isDone = c.optBoolean("isDone", false),
                        orderIndex = c.optInt("orderIndex", 0),
                    )
                )
            }
            if (checklists.isNotEmpty()) checklistDao.insertItems(checklists)

            val links = mutableListOf<NodeLinkEntity>()
            for (i in 0 until linksArr.length()) {
                val l = linksArr.optJSONObject(i) ?: continue
                val mapId = l.optLong("mapId")
                if (mapId !in appliedMapIds) continue
                val fromId = nodeIdMap[l.optLong("fromNodeId")] ?: continue
                val toId = nodeIdMap[l.optLong("toNodeId")] ?: continue
                if (fromId == toId) continue
                links.add(
                    NodeLinkEntity(
                        id = 0L,
                        mapId = mapId,
                        fromNodeId = fromId,
                        toNodeId = toId,
                        label = l.optString("label", ""),
                        lineStyle = l.optString("lineStyle", "DASHED"),
                        colorHex = l.optString("colorHex", "#38BDF8"),
                        arrowMode = l.optString("arrowMode", "ONE_WAY").ifBlank { "ONE_WAY" },
                    )
                )
            }
            if (links.isNotEmpty()) linkDao.insertLinks(links)

            val groups = mutableListOf<NodeGroupEntity>()
            for (i in 0 until groupsArr.length()) {
                val g = groupsArr.optJSONObject(i) ?: continue
                val mapId = g.optLong("mapId")
                if (mapId !in appliedMapIds) continue
                val rawIds = g.optString("memberNodeIdsJson", "[]")
                val mappedIds = JSONArray()
                runCatching { JSONArray(rawIds) }.getOrNull()?.let { arr ->
                    for (j in 0 until arr.length()) {
                        nodeIdMap[arr.optLong(j)]?.let { mappedIds.put(it) }
                    }
                }
                if (mappedIds.length() > 0) {
                    groups.add(
                        NodeGroupEntity(
                            id = 0L,
                            mapId = mapId,
                            type = g.optString("type", "BOUNDARY"),
                            memberNodeIdsJson = mappedIds.toString(),
                            label = g.optString("label", ""),
                            colorHex = g.optString("colorHex", "#6366F1"),
                            style = g.optString("style", "DASHED"),
                        )
                    )
                }
            }
            if (groups.isNotEmpty()) groupDao.insertGroups(groups)
        }

        if (restoreSettingsIfEmpty && appliedMapIds.isNotEmpty()) {
            val settingsObj = manifest.optJSONObject("settings")
            if (settingsObj != null) {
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
        return appliedMapIds.size
    }

    private fun parseManifest(raw: String): SyncManifest? {
        return try {
            val obj = JSONObject(raw)
            if (obj.optString("format") != MANIFEST_FORMAT_TAG) return null
            val maps = mutableListOf<SyncManifestMapEntry>()
            val arr = obj.optJSONArray("maps") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val mapId = m.optLong("mapId")
                if (mapId <= 0L) continue
                maps.add(
                    SyncManifestMapEntry(
                        mapId = mapId,
                        title = m.optString("title", ""),
                        updatedAt = m.optLong("updatedAt", 0L),
                        deletedAt = m.optLong("deletedAt", 0L),
                        deviceId = m.optString("deviceId", ""),
                    )
                )
            }
            SyncManifest(
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
                lastDeviceId = obj.optString("lastDeviceId", ""),
                maps = maps,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeManifest(manifest: SyncManifest): String {
        val obj = JSONObject().apply {
            put("format", MANIFEST_FORMAT_TAG)
            put("version", MANIFEST_VERSION)
            put("updatedAtMs", manifest.updatedAtMs)
            put("lastDeviceId", manifest.lastDeviceId)
            put("maps", JSONArray().apply {
                manifest.maps.sortedBy { it.mapId }.forEach { entry ->
                    put(JSONObject().apply {
                        put("mapId", entry.mapId)
                        put("title", entry.title)
                        put("updatedAt", entry.updatedAt)
                        if (entry.deletedAt > 0L) put("deletedAt", entry.deletedAt)
                        put("deviceId", entry.deviceId)
                    })
                }
            })
        }
        return obj.toString(2)
    }

    private fun buildStatusLine(downloaded: Int, uploaded: Int, deleted: Int): String {
        val parts = mutableListOf<String>()
        if (downloaded > 0) parts.add("$downloaded downloaded")
        if (uploaded > 0) parts.add("$uploaded uploaded")
        if (deleted > 0) parts.add("$deleted removed")
        return if (parts.isEmpty()) "All maps up to date" else "Synced: ${parts.joinToString(", ")}"
    }

    companion object {
        private const val MANIFEST_FORMAT_TAG = "mindflow_sync_manifest"
        private const val MANIFEST_VERSION = 1
        private const val CLOCK_SKEW_MS = 1_000L
        private const val AUTO_SYNC_DEBOUNCE_MS = 12_000L
        private const val LAUNCH_SYNC_DELAY_MS = 2_500L
    }
}
