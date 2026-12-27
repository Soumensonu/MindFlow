package com.example.domain.content

import androidx.compose.ui.graphics.Color
import org.json.JSONArray

object NodeTagsCodec {
    val presetTags: List<String> = listOf(
        "Done",
        "In Progress",
        "Pending",
        "Urgent",
        "Idea",
    )

    val quickEmojis: List<String> = listOf(
        "💡", "🎯", "🔥", "✅", "⏳", "📌",
        "🚀", "🧠", "⭐", "⚠️", "📎", "📝",
        "📊", "💰", "🛠️", "🔗", "❓", "🎉",
    )

    fun decode(tagsJson: String): List<String> {
        if (tagsJson.isBlank() || tagsJson == "[]") return emptyList()
        return try {
            val array = JSONArray(tagsJson)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optString(i).trim()
                    if (item.isNotEmpty() && !contains(item)) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encode(tags: List<String>): String {
        val cleaned = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val array = JSONArray()
        cleaned.forEach { array.put(it) }
        return array.toString()
    }

    fun tagColor(tag: String): Color = when (tag.trim().lowercase()) {
        "done" -> Color(0xFF10B981)
        "in progress" -> Color(0xFF0EA5E9)
        "pending" -> Color(0xFFF59E0B)
        "urgent" -> Color(0xFFF43F5E)
        "idea" -> Color(0xFFA78BFA)
        else -> Color(0xFF7C9BFF)
    }
}
