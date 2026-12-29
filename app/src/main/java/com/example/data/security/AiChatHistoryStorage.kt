package com.example.data.security

import android.content.Context
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiChatRole
import com.example.domain.ai.AiSuggestedNodeEdit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight per-map AI Chat history storage in SharedPreferences JSON.
 * Keeps Room v5 schema completely untouched and caps retained history to avoid bloat.
 */
class AiChatHistoryStorage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMessages(mapId: Long): List<AiChatMessage> {
        val raw = prefs.getString(keyForMap(mapId), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "")
                    val suggestionsArr = obj.optJSONArray("suggestedNodes") ?: JSONArray()
                    val suggestions = buildList {
                        for (j in 0 until suggestionsArr.length()) {
                            val s = suggestionsArr.optJSONObject(j) ?: continue
                            val title = s.optString("title", "").trim()
                            if (title.isEmpty()) continue
                            add(
                                AiSuggestedNodeEdit(
                                    parentId = s.optLong("parentId", 0L),
                                    title = title,
                                    note = s.optString("note", ""),
                                    emoji = s.optString("emoji", ""),
                                )
                            )
                        }
                    }
                    if (text.isBlank() && suggestions.isEmpty()) continue
                    add(
                        AiChatMessage(
                            id = obj.optString("id").ifBlank { "${mapId}_$i" },
                            role = AiChatRole.fromKey(obj.optString("role")),
                            text = text,
                            timestampMs = obj.optLong("timestampMs", 0L),
                            suggestedNodes = suggestions,
                            appliedToMap = obj.optBoolean("appliedToMap", false),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMessages(mapId: Long, messages: List<AiChatMessage>) {
        val trimmed = messages.takeLast(MAX_MESSAGES_PER_MAP)
        val arr = JSONArray()
        trimmed.forEach { msg ->
            arr.put(JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role.key)
                put("text", msg.text)
                put("timestampMs", msg.timestampMs)
                put("appliedToMap", msg.appliedToMap)
                if (msg.suggestedNodes.isNotEmpty()) {
                    put("suggestedNodes", JSONArray().apply {
                        msg.suggestedNodes.forEach { edit ->
                            put(JSONObject().apply {
                                put("parentId", edit.parentId)
                                put("title", edit.title)
                                put("note", edit.note)
                                put("emoji", edit.emoji)
                            })
                        }
                    })
                }
            })
        }
        prefs.edit().putString(keyForMap(mapId), arr.toString()).apply()
    }

    fun clearChat(mapId: Long) {
        prefs.edit().remove(keyForMap(mapId)).apply()
    }

    private fun keyForMap(mapId: Long): String = "chat_map_$mapId"

    companion object {
        private const val PREFS_NAME = "mindflow_ai_chat_history"
        private const val MAX_MESSAGES_PER_MAP = 40
    }
}
