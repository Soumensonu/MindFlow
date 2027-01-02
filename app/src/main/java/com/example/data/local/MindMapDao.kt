package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MindMapDao {

    @Query("SELECT * FROM mind_maps ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllMaps(): Flow<List<MindMapEntity>>

    @Query("SELECT * FROM mind_maps WHERE id = :mapId LIMIT 1")
    fun observeMapById(mapId: Long): Flow<MindMapEntity?>

    @Query("SELECT * FROM mind_maps WHERE id = :mapId LIMIT 1")
    suspend fun getMapById(mapId: Long): MindMapEntity?

    @Query("SELECT COUNT(*) FROM mind_maps")
    suspend fun getMapCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMap(mindMap: MindMapEntity): Long

    @Update
    suspend fun updateMap(mindMap: MindMapEntity)

    @Delete
    suspend fun deleteMap(mindMap: MindMapEntity)

    @Query("DELETE FROM mind_maps WHERE id = :mapId")
    suspend fun deleteMapById(mapId: Long)

    @Query("UPDATE mind_maps SET title = :title, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun renameMap(mapId: Long, title: String, updatedAt: Long)

    @Query("UPDATE mind_maps SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updatePinned(mapId: Long, isPinned: Boolean, updatedAt: Long)

    @Query("UPDATE mind_maps SET layoutType = :layoutType, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateLayoutType(mapId: Long, layoutType: String, updatedAt: Long)

    @Query("UPDATE mind_maps SET updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun touchMap(mapId: Long, updatedAt: Long)

    @Query("SELECT * FROM mind_maps ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllMaps(): List<MindMapEntity>

    @Query("DELETE FROM mind_maps")
    suspend fun deleteAllMaps()

    @Query("UPDATE mind_maps SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateFolderId(mapId: Long, folderId: Long?, updatedAt: Long)

    @Query("UPDATE mind_maps SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderForMaps(folderId: Long)

    @Query("UPDATE mind_maps SET autoNumbering = :enabled, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateAutoNumbering(mapId: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE mind_maps SET showSumRollup = :enabled, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateShowSumRollup(mapId: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE mind_maps SET handDrawnStyle = :enabled, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateHandDrawnStyle(mapId: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE mind_maps SET animatedConnectors = :enabled, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateAnimatedConnectors(mapId: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE mind_maps SET connectorStyle = :connectorStyle, updatedAt = :updatedAt WHERE id = :mapId")
    suspend fun updateConnectorStyle(mapId: Long, connectorStyle: String, updatedAt: Long)
}
