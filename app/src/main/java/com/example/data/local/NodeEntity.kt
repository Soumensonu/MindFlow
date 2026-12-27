package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "nodes",
    foreignKeys = [
        ForeignKey(
            entity = MindMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["mapId"]),
        Index(value = ["parentId"]),
    ],
)
data class NodeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mapId: Long,
    val parentId: Long? = null,
    val isFloating: Boolean = false,
    val text: String,
    val note: String = "",
    val posX: Float = 0f,
    val posY: Float = 0f,
    val colorHex: String,
    val textColorHex: String,
    val shape: String = NodeShape.ROUNDED.storageKey,
    val isCollapsed: Boolean = false,
    val orderIndex: Int = 0,
    @ColumnInfo(defaultValue = "")
    val url: String = "",
    val imagePath: String? = null,
    @ColumnInfo(defaultValue = "")
    val iconEmoji: String = "",
    @ColumnInfo(defaultValue = "[]")
    val tagsJson: String = "[]",
) {
    /** True only for the primary Root node (excludes standalone Floating Nodes). */
    val isMainRoot: Boolean get() = parentId == null && !isFloating
}
