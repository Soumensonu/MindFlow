package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LinkLineStyle(val storageKey: String, val label: String) {
    SOLID("SOLID", "Solid"),
    DASHED("DASHED", "Dashed"),
    DOTTED("DOTTED", "Dotted");

    companion object {
        fun fromKey(key: String?): LinkLineStyle =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DASHED
    }
}

@Entity(
    tableName = "node_links",
    foreignKeys = [
        ForeignKey(
            entity = MindMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromNodeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["toNodeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["mapId"]),
        Index(value = ["fromNodeId"]),
        Index(value = ["toNodeId"]),
    ],
)
data class NodeLinkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mapId: Long,
    val fromNodeId: Long,
    val toNodeId: Long,
    val label: String = "",
    val lineStyle: String = LinkLineStyle.DASHED.storageKey,
    val colorHex: String = "#38BDF8",
)
