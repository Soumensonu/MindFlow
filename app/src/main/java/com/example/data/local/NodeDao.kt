package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NodeDao {

    @Query("SELECT * FROM nodes ORDER BY mapId ASC, orderIndex ASC, id ASC")
    fun observeAllNodes(): Flow<List<NodeEntity>>

    @Query("SELECT * FROM nodes WHERE mapId = :mapId ORDER BY orderIndex ASC, id ASC")
    fun observeNodesForMap(mapId: Long): Flow<List<NodeEntity>>

    @Query("SELECT * FROM nodes WHERE mapId = :mapId ORDER BY orderIndex ASC, id ASC")
    suspend fun getNodesForMap(mapId: Long): List<NodeEntity>

    @Query("SELECT * FROM nodes ORDER BY mapId ASC, orderIndex ASC, id ASC")
    suspend fun getAllNodes(): List<NodeEntity>

    @Query("SELECT * FROM nodes WHERE id = :nodeId LIMIT 1")
    suspend fun getNodeById(nodeId: Long): NodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNode(node: NodeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNodes(nodes: List<NodeEntity>): List<Long>

    @Update
    suspend fun updateNode(node: NodeEntity)

    @Update
    suspend fun updateNodes(nodes: List<NodeEntity>)

    @Query("UPDATE nodes SET posX = :posX, posY = :posY WHERE id = :nodeId")
    suspend fun updatePosition(nodeId: Long, posX: Float, posY: Float)

    @Query("UPDATE nodes SET text = :text WHERE id = :nodeId")
    suspend fun updateText(nodeId: Long, text: String)

    @Query("UPDATE nodes SET colorHex = :colorHex, textColorHex = :textColorHex WHERE id = :nodeId")
    suspend fun updateColors(nodeId: Long, colorHex: String, textColorHex: String)

    @Query("UPDATE nodes SET shape = :shape WHERE id = :nodeId")
    suspend fun updateShape(nodeId: Long, shape: String)

    @Query("UPDATE nodes SET isCollapsed = :isCollapsed WHERE id = :nodeId")
    suspend fun updateCollapsed(nodeId: Long, isCollapsed: Boolean)

    @Query("UPDATE nodes SET isCollapsed = 0 WHERE mapId = :mapId AND isCollapsed = 1")
    suspend fun expandAllForMap(mapId: Long): Int

    @Query("DELETE FROM nodes WHERE id IN (:nodeIds)")
    suspend fun deleteNodesByIds(nodeIds: List<Long>)

    @Query("DELETE FROM nodes WHERE mapId = :mapId")
    suspend fun deleteAllNodesForMap(mapId: Long)

    @Query(
        """
        SELECT * FROM nodes
        WHERE LOWER(text) LIKE '%' || LOWER(:query) || '%'
           OR LOWER(note) LIKE '%' || LOWER(:query) || '%'
           OR LOWER(tagsJson) LIKE '%' || LOWER(:query) || '%'
        ORDER BY mapId ASC, orderIndex ASC, id ASC
        LIMIT 80
        """
    )
    suspend fun searchNodesAcrossMaps(query: String): List<NodeEntity>
}
