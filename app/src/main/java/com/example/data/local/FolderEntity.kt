package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val colorHex: String = "#5B7CFA",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "folder")
    val iconKey: String = FolderIcon.FOLDER.storageKey,
)
