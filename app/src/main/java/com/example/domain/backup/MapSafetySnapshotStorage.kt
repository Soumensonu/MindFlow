package com.example.domain.backup

import android.content.Context
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeLinkEntity
import com.example.domain.undo.MapSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SafetySnapshotMeta(
    val mapId: Long,
    val createdAtMs: Long,
    val nodeCount: Int,
    val reason: String,
)

/**
 * Lightweight rolling per-map JSON safety snapshot stored strictly in internal app storage
 * (`filesDir/mindflow_snapshots/`). Requires ZERO Room schema changes and lets users recover
 * from destructive bulk deletes, large imports, or Find & Replace All operations.
 */
class MapSafetySnapshotStorage(context: Context) {

    private val dir = File(context.applicationContext.filesDir, SNAPSHOT_DIR).apply {
        if (!exists()) mkdirs()
    }

    private fun snapshotFile(mapId: Long): File = File(dir, "map_${mapId}_last.json")

    suspend fun saveSnapshot(
        mapId: Long,
        snapshot: MapSnapshot,
        reason: String,
    ): Boolean = withContext(Dispatchers.IO) {
        if (mapId <= 0L) return@withContext false
        try {
            val root = JSONObject().apply {
                put("version", 1)
                put("mapId", mapId)
                put("createdAtMs", System.currentTimeMillis())
                put("reason", reason.take(80))
                put("layoutType", snapshot.layoutType)
                put("connectorStyle", snapshot.connectorStyle)

                put("nodes", JSONArray().apply {
                    snapshot.nodes.forEach { n ->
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
                            if (!n.imagePath.isNullOrBlank()) put("imagePath", n.imagePath)
                            put("iconEmoji", n.iconEmoji)
                            put("tagsJson", n.tagsJson)
                            if (n.numericValue != null) put("numericValue", n.numericValue)
                            put("numericUnit", n.numericUnit)
                            if (n.linkedMapId != null) put("linkedMapId", n.linkedMapId)
                            if (n.linkedNodeId != null) put("linkedNodeId", n.linkedNodeId)
                            if (!n.voiceNotePath.isNullOrBlank()) put("voiceNotePath", n.voiceNotePath)
                            if (n.voiceNoteDurationMs > 0L) put("voiceNoteDurationMs", n.voiceNoteDurationMs)
                            if (n.reminderAtMs != null && n.reminderAtMs > 0L) put("reminderAtMs", n.reminderAtMs)
                        })
                    }
                })

                put("checklists", JSONArray().apply {
                    snapshot.checklistItems.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("nodeId", c.nodeId)
                            put("text", c.text)
                            put("isDone", c.isDone)
                            put("orderIndex", c.orderIndex)
                        })
                    }
                })

                put("links", JSONArray().apply {
                    snapshot.links.forEach { l ->
                        put(JSONObject().apply {
                            put("id", l.id)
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
                    snapshot.groups.forEach { g ->
                        put(JSONObject().apply {
                            put("id", g.id)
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

            val target = snapshotFile(mapId)
            val tmp = File(dir, "map_${mapId}_last.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getSnapshotMeta(mapId: Long): SafetySnapshotMeta? = withContext(Dispatchers.IO) {
        val file = snapshotFile(mapId)
        if (!file.exists() || !file.isFile) return@withContext null
        try {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            SafetySnapshotMeta(
                mapId = mapId,
                createdAtMs = obj.optLong("createdAtMs", file.lastModified()),
                nodeCount = obj.optJSONArray("nodes")?.length() ?: 0,
                reason = obj.optString("reason", ""),
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadSnapshot(mapId: Long): MapSnapshot? = withContext(Dispatchers.IO) {
        val file = snapshotFile(mapId)
        if (!file.exists() || !file.isFile) return@withContext null
        try {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val layoutType = obj.optString("layoutType", "TREE_RIGHT")

            val nodes = mutableListOf<NodeEntity>()
            val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
            for (i in 0 until nodesArr.length()) {
                val n = nodesArr.optJSONObject(i) ?: continue
                nodes.add(
                    NodeEntity(
                        id = n.optLong("id"),
                        mapId = mapId,
                        parentId = if (n.has("parentId") && !n.isNull("parentId")) n.optLong("parentId") else null,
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
                        imagePath = n.optString("imagePath", "").takeIf { it.isNotBlank() },
                        iconEmoji = n.optString("iconEmoji", ""),
                        tagsJson = n.optString("tagsJson", "[]"),
                        numericValue = if (n.has("numericValue") && !n.isNull("numericValue")) n.optDouble("numericValue") else null,
                        numericUnit = n.optString("numericUnit", ""),
                        linkedMapId = if (n.has("linkedMapId") && !n.isNull("linkedMapId")) n.optLong("linkedMapId") else null,
                        linkedNodeId = if (n.has("linkedNodeId") && !n.isNull("linkedNodeId")) n.optLong("linkedNodeId") else null,
                        voiceNotePath = n.optString("voiceNotePath", "").takeIf { it.isNotBlank() },
                        voiceNoteDurationMs = n.optLong("voiceNoteDurationMs", 0L).coerceAtLeast(0L),
                        reminderAtMs = if (n.has("reminderAtMs") && !n.isNull("reminderAtMs")) n.optLong("reminderAtMs").takeIf { it > 0L } else null,
                    )
                )
            }

            val checklists = mutableListOf<NodeChecklistItemEntity>()
            val cArr = obj.optJSONArray("checklists") ?: JSONArray()
            for (i in 0 until cArr.length()) {
                val c = cArr.optJSONObject(i) ?: continue
                checklists.add(
                    NodeChecklistItemEntity(
                        id = c.optLong("id"),
                        nodeId = c.optLong("nodeId"),
                        text = c.optString("text", ""),
                        isDone = c.optBoolean("isDone", false),
                        orderIndex = c.optInt("orderIndex", 0),
                    )
                )
            }

            val links = mutableListOf<NodeLinkEntity>()
            val lArr = obj.optJSONArray("links") ?: JSONArray()
            for (i in 0 until lArr.length()) {
                val l = lArr.optJSONObject(i) ?: continue
                links.add(
                    NodeLinkEntity(
                        id = l.optLong("id"),
                        mapId = mapId,
                        fromNodeId = l.optLong("fromNodeId"),
                        toNodeId = l.optLong("toNodeId"),
                        label = l.optString("label", ""),
                        lineStyle = l.optString("lineStyle", "DASHED"),
                        colorHex = l.optString("colorHex", "#38BDF8"),
                        arrowMode = l.optString("arrowMode", "ONE_WAY").ifBlank { "ONE_WAY" },
                    )
                )
            }

            val groups = mutableListOf<NodeGroupEntity>()
            val gArr = obj.optJSONArray("groups") ?: JSONArray()
            for (i in 0 until gArr.length()) {
                val g = gArr.optJSONObject(i) ?: continue
                groups.add(
                    NodeGroupEntity(
                        id = g.optLong("id"),
                        mapId = mapId,
                        type = g.optString("type", "BOUNDARY"),
                        memberNodeIdsJson = g.optString("memberNodeIdsJson", "[]"),
                        label = g.optString("label", ""),
                        colorHex = g.optString("colorHex", "#6366F1"),
                        style = g.optString("style", "DASHED"),
                    )
                )
            }

            MapSnapshot(
                layoutType = layoutType,
                nodes = nodes,
                checklistItems = checklists,
                links = links,
                groups = groups,
                connectorStyle = obj.optString("connectorStyle", "CURVED").ifBlank { "CURVED" },
            )
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val SNAPSHOT_DIR = "mindflow_snapshots"
    }
}
