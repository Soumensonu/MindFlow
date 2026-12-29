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
    val numericValue: Double? = null,
    @ColumnInfo(defaultValue = "")
    val numericUnit: String = "",
    val linkedMapId: Long? = null,
    val linkedNodeId: Long? = null,
    val voiceNotePath: String? = null,
    @ColumnInfo(defaultValue = "0")
    val voiceNoteDurationMs: Long = 0L,
    val reminderAtMs: Long? = null,
    @ColumnInfo(defaultValue = "NONE")
    val priority: String = NodePriority.NONE.storageKey,
    val manualProgress: Int? = null,
    val dueDateMs: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val isTaskDone: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val showSubtaskRollup: Boolean = true,
) {
    /** True only for the primary Root node (excludes standalone Floating Nodes). */
    val isMainRoot: Boolean get() = parentId == null && !isFloating

    val hasInterMapLink: Boolean get() = linkedMapId != null && linkedNodeId != null

    val hasVoiceNote: Boolean get() = !voiceNotePath.isNullOrBlank()

    val hasReminder: Boolean get() = reminderAtMs != null && reminderAtMs > 0L

    val priorityEnum: NodePriority get() = NodePriority.fromKey(priority)

    val hasDueDate: Boolean get() = dueDateMs != null && dueDateMs > 0L

    val isOverdue: Boolean
        get() = dueDateMs != null && dueDateMs > 0L && !isTaskDone && dueDateMs < System.currentTimeMillis()

    val interMapDeepLinkUri: String?
        get() = if (linkedMapId != null && linkedNodeId != null) {
            "mindflow://map/$linkedMapId/node/$linkedNodeId"
        } else null
}
