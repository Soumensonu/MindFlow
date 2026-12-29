package com.example.domain.ai

import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AiChatRole(val key: String) {
    USER("user"),
    ASSISTANT("assistant");

    companion object {
        fun fromKey(raw: String): AiChatRole =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ASSISTANT
    }
}

enum class AiChatScope {
    WHOLE_MAP,
    SELECTED_NODE,
}

data class AiSuggestedNodeEdit(
    val parentId: Long,
    val title: String,
    val note: String = "",
    val emoji: String = "",
)

data class GhostNodeDraft(
    val parentId: Long,
    val title: String,
    val note: String = "",
    val emoji: String = "",
)

data class GhostNodeItem(
    val id: String = UUID.randomUUID().toString(),
    val parentId: Long,
    val title: String,
    val note: String = "",
    val emoji: String = "",
    val posX: Float = 0f,
    val posY: Float = 0f,
    val colorHex: String = "#6366F1",
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: AiChatRole,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val suggestedNodes: List<AiSuggestedNodeEdit> = emptyList(),
    val appliedToMap: Boolean = false,
)

data class AiChatCopilotReply(
    val replyText: String,
    val suggestedNodes: List<AiSuggestedNodeEdit> = emptyList(),
)

/**
 * Compact map serialization + resilient JSON parsing helpers for AI Chat and Ghost Nodes.
 * Strips markdown fences safely and validates parent node references against the active map.
 */
object AiCopilotHelper {
    private const val MAX_CONTEXT_NODES = 120
    private const val MAX_CONTEXT_CHARS = 9_000

    fun serializeMapContext(
        mapTitle: String,
        nodes: List<NodeEntity>,
        checklistByNodeId: Map<Long, List<NodeChecklistItemEntity>>,
        scope: AiChatScope,
        selectedNodeId: Long?,
    ): String {
        if (nodes.isEmpty()) return "Map: \"$mapTitle\" (empty)"
        val byId = nodes.associateBy { it.id }
        val byParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }

        val startNodes: List<NodeEntity> = when {
            scope == AiChatScope.SELECTED_NODE && selectedNodeId != null && selectedNodeId in byId -> {
                listOf(byId.getValue(selectedNodeId))
            }
            else -> nodes.filter { it.parentId == null }.sortedBy { it.orderIndex }
        }

        val sb = StringBuilder()
        sb.append("Map Title: \"").append(mapTitle.ifBlank { "Untitled" }).append("\"\n")
        sb.append("Scope: ").append(
            if (scope == AiChatScope.SELECTED_NODE && selectedNodeId != null) "Selected Node Subtree"
            else "Whole Map"
        ).append("\nNodes:\n")

        var count = 0
        fun walk(node: NodeEntity, depth: Int) {
            if (count >= MAX_CONTEXT_NODES || sb.length >= MAX_CONTEXT_CHARS) return
            count++
            val indent = "  ".repeat(depth.coerceAtMost(8))
            sb.append(indent)
                .append("[id=").append(node.id).append("] ")
            if (node.iconEmoji.isNotBlank()) sb.append(node.iconEmoji).append(' ')
            sb.append(node.text.trim())
            if (node.note.isNotBlank()) {
                val compactNote = node.note.replace(Regex("\\s+"), " ").trim().take(120)
                sb.append(" | note: ").append(compactNote)
            }
            val tasks = checklistByNodeId[node.id].orEmpty()
            if (tasks.isNotEmpty()) {
                val done = tasks.count { it.isDone }
                sb.append(" | tasks: ").append(done).append('/').append(tasks.size)
            }
            sb.append('\n')
            byParent[node.id].orEmpty().forEach { child -> walk(child, depth + 1) }
        }

        startNodes.forEach { walk(it, 0) }
        if (count >= MAX_CONTEXT_NODES || sb.length >= MAX_CONTEXT_CHARS) {
            sb.append("... (truncated for brevity)\n")
        }
        return sb.toString().trim()
    }

    fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        val fenceRegex = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)\\s*```")
        val match = fenceRegex.find(trimmed)
        return match?.groupValues?.get(1)?.trim() ?: trimmed
    }

    /**
     * Parses Gemini's strict JSON response for Ghost Nodes.
     * Supports either a top-level array `[{ "parentId": "...", "title": "...", "note": "..." }]`
     * or a wrapper object `{ "suggestions": [...] }` / `{ "ghostNodes": [...] }`.
     */
    fun parseGhostNodesJson(
        raw: String,
        fallbackParentId: Long,
        validParentIds: Set<Long>,
    ): Result<List<GhostNodeDraft>> {
        val cleaned = stripMarkdownFences(raw)
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Empty AI response."))
        }

        return try {
            val array = extractJsonArray(cleaned)
                ?: return Result.failure(IllegalArgumentException("Could not find a JSON array of suggestions."))

            val drafts = buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val title = item.optString("title", "")
                        .ifBlank { item.optString("text", "") }
                        .trim()
                    if (title.isEmpty()) continue
                    val note = item.optString("note", "").trim().take(260)
                    val emoji = item.optString("emoji", "").trim().take(6)
                    val parsedParentId = parseFlexibleLong(item.opt("parentId"))
                    val resolvedParentId = if (parsedParentId != null && parsedParentId in validParentIds) {
                        parsedParentId
                    } else {
                        fallbackParentId
                    }
                    add(
                        GhostNodeDraft(
                            parentId = resolvedParentId,
                            title = title.take(90),
                            note = note,
                            emoji = emoji,
                        )
                    )
                }
            }.take(6)

            if (drafts.isEmpty()) {
                Result.failure(IllegalArgumentException("No valid missing sub-topics were returned."))
            } else {
                Result.success(drafts)
            }
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    /**
     * Parses an AI Chat Copilot response into readable reply text plus optional approved node suggestions.
     */
    fun parseChatCopilotReply(
        raw: String,
        fallbackParentId: Long,
        validParentIds: Set<Long>,
    ): AiChatCopilotReply {
        val cleaned = stripMarkdownFences(raw)
        val startObj = cleaned.indexOf('{')
        val endObj = cleaned.lastIndexOf('}')
        if (startObj >= 0 && endObj > startObj) {
            val jsonCandidate = cleaned.substring(startObj, endObj + 1)
            val parsed = runCatching {
                val obj = JSONObject(jsonCandidate)
                val reply = obj.optString("reply", "")
                    .ifBlank { obj.optString("message", "") }
                    .ifBlank { obj.optString("answer", "") }
                    .trim()
                val rawArr = obj.optJSONArray("suggestedNodes")
                    ?: obj.optJSONArray("nodes")
                    ?: obj.optJSONArray("suggestions")
                val edits = buildList {
                    if (rawArr != null) {
                        for (i in 0 until rawArr.length()) {
                            val item = rawArr.optJSONObject(i) ?: continue
                            val title = item.optString("title", "")
                                .ifBlank { item.optString("text", "") }
                                .trim()
                            if (title.isEmpty()) continue
                            val parentCandidate = parseFlexibleLong(item.opt("parentId"))
                            val resolvedParent = if (parentCandidate != null && parentCandidate in validParentIds) {
                                parentCandidate
                            } else {
                                fallbackParentId
                            }
                            add(
                                AiSuggestedNodeEdit(
                                    parentId = resolvedParent,
                                    title = title.take(90),
                                    note = item.optString("note", "").trim().take(260),
                                    emoji = item.optString("emoji", "").trim().take(6),
                                )
                            )
                        }
                    }
                }.take(8)
                if (reply.isNotBlank() || edits.isNotEmpty()) {
                    AiChatCopilotReply(
                        replyText = reply.ifBlank { "Here are suggested nodes you can add to your map:" },
                        suggestedNodes = edits,
                    )
                } else {
                    null
                }
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return AiChatCopilotReply(replyText = raw.trim())
    }

    private fun extractJsonArray(cleaned: String): JSONArray? {
        if (cleaned.startsWith("[")) {
            val end = cleaned.lastIndexOf(']')
            if (end > 0) return JSONArray(cleaned.substring(0, end + 1))
        }
        val objStart = cleaned.indexOf('{')
        val objEnd = cleaned.lastIndexOf('}')
        if (objStart >= 0 && objEnd > objStart) {
            val obj = runCatching { JSONObject(cleaned.substring(objStart, objEnd + 1)) }.getOrNull()
            if (obj != null) {
                listOf("suggestions", "ghostNodes", "nodes", "items", "gaps").forEach { key ->
                    obj.optJSONArray(key)?.let { return it }
                }
            }
        }
        val arrStart = cleaned.indexOf('[')
        val arrEnd = cleaned.lastIndexOf(']')
        if (arrStart >= 0 && arrEnd > arrStart) {
            return JSONArray(cleaned.substring(arrStart, arrEnd + 1))
        }
        return null
    }

    private fun parseFlexibleLong(value: Any?): Long? {
        return when (value) {
            is Number -> value.toLong()
            is String -> value.trim().removePrefix("id=").toLongOrNull()
            else -> null
        }
    }
}
