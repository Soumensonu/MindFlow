package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NodeChecklistDao {

    @Query(
        """
        SELECT c.* FROM node_checklist_items c
        INNER JOIN nodes n ON c.nodeId = n.id
        WHERE n.mapId = :mapId
        ORDER BY c.nodeId ASC, c.orderIndex ASC, c.id ASC
        """
    )
    fun observeChecklistItemsForMap(mapId: Long): Flow<List<NodeChecklistItemEntity>>

    @Query(
        """
        SELECT c.* FROM node_checklist_items c
        INNER JOIN nodes n ON c.nodeId = n.id
        WHERE n.mapId = :mapId
        ORDER BY c.nodeId ASC, c.orderIndex ASC, c.id ASC
        """
    )
    suspend fun getChecklistItemsForMap(mapId: Long): List<NodeChecklistItemEntity>

    @Query("SELECT * FROM node_checklist_items WHERE nodeId = :nodeId ORDER BY orderIndex ASC, id ASC")
    suspend fun getItemsForNode(nodeId: Long): List<NodeChecklistItemEntity>

    @Query("SELECT * FROM node_checklist_items ORDER BY nodeId ASC, orderIndex ASC, id ASC")
    suspend fun getAllChecklistItems(): List<NodeChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: NodeChecklistItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<NodeChecklistItemEntity>)

    @Update
    suspend fun updateItem(item: NodeChecklistItemEntity)

    @Update
    suspend fun updateItems(items: List<NodeChecklistItemEntity>)

    @Query("UPDATE node_checklist_items SET isDone = :isDone WHERE id = :itemId")
    suspend fun updateDone(itemId: Long, isDone: Boolean)

    @Query("UPDATE node_checklist_items SET text = :text WHERE id = :itemId")
    suspend fun updateText(itemId: Long, text: String)

    @Query("DELETE FROM node_checklist_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)
}
