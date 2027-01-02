package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "mind_maps",
    indices = [
        Index(value = ["folderId"]),
    ],
)
data class MindMapEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val layoutType: String = DEFAULT_LAYOUT_TREE_RIGHT,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val folderId: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val autoNumbering: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val showSumRollup: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val handDrawnStyle: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val animatedConnectors: Boolean = false,
    @ColumnInfo(defaultValue = "'CURVED'")
    val connectorStyle: String = ConnectorStyle.CURVED.storageKey,
) {
    companion object {
        const val DEFAULT_LAYOUT_TREE_RIGHT = "TREE_RIGHT"
    }
}
