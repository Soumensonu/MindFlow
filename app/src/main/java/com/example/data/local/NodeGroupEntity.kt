package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class NodeGroupType(val storageKey: String, val label: String) {
    BOUNDARY("BOUNDARY", "Boundary"),
    SUMMARY("SUMMARY", "Summary"),
    CALLOUT("CALLOUT", "Callout");

    companion object {
        fun fromKey(key: String?): NodeGroupType =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: BOUNDARY
    }
}

enum class NodeGroupStyle(val storageKey: String, val label: String) {
    ROUNDED("ROUNDED", "Rounded"),
    DASHED("DASHED", "Dashed"),
    BRACE("BRACE", "Brace"),
    SPEECH("SPEECH", "Speech");

    companion object {
        fun fromKey(key: String?): NodeGroupStyle =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DASHED
    }
}

@Entity(
    tableName = "node_groups",
    foreignKeys = [
        ForeignKey(
            entity = MindMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["mapId"]),
    ],
)
data class NodeGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mapId: Long,
    val type: String = NodeGroupType.BOUNDARY.storageKey,
    val memberNodeIdsJson: String = "[]",
    val label: String = "",
    val colorHex: String = "#6366F1",
    val style: String = NodeGroupStyle.DASHED.storageKey,
)
