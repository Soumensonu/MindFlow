package com.example.data.local

import androidx.compose.ui.graphics.Color

enum class NodePriority(
    val storageKey: String,
    val label: String,
    val badgeColor: Color,
    val rank: Int,
) {
    NONE("NONE", "None", Color.Transparent, 0),
    LOW("LOW", "Low", Color(0xFF38BDF8), 1),
    MEDIUM("MEDIUM", "Medium", Color(0xFFF59E0B), 2),
    HIGH("HIGH", "High", Color(0xFFF97316), 3),
    URGENT("URGENT", "Urgent", Color(0xFFEF4444), 4);

    val isVisibleBadge: Boolean get() = this != NONE

    companion object {
        fun fromKey(key: String?): NodePriority =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: NONE
    }
}
