package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "node_checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = NodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["nodeId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["nodeId"]),
    ],
)
data class NodeChecklistItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val nodeId: Long,
    val text: String,
    val isDone: Boolean = false,
    val orderIndex: Int = 0,
)
