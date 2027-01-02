package com.example.data.local

import androidx.room.ColumnInfo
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

enum class LinkArrowMode(val storageKey: String) {
    ONE_WAY("ONE_WAY"),
    TWO_WAY("TWO_WAY"),
    NONE("NONE");

    companion object {
        fun fromKey(key: String?): LinkArrowMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ONE_WAY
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
    @ColumnInfo(defaultValue = "'ONE_WAY'")
    val arrowMode: String = LinkArrowMode.ONE_WAY.storageKey,
)
