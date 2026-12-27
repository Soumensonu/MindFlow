package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NodeGroupDao {

    @Query("SELECT * FROM node_groups WHERE mapId = :mapId ORDER BY id ASC")
    fun observeGroupsForMap(mapId: Long): Flow<List<NodeGroupEntity>>

    @Query("SELECT * FROM node_groups WHERE mapId = :mapId ORDER BY id ASC")
    suspend fun getGroupsForMap(mapId: Long): List<NodeGroupEntity>

    @Query("SELECT * FROM node_groups ORDER BY mapId ASC, id ASC")
    suspend fun getAllGroups(): List<NodeGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: NodeGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<NodeGroupEntity>): List<Long>

    @Update
    suspend fun updateGroup(group: NodeGroupEntity)

    @Query("DELETE FROM node_groups WHERE id = :groupId")
    suspend fun deleteGroupById(groupId: Long)

    @Query("DELETE FROM node_groups WHERE mapId = :mapId")
    suspend fun deleteAllGroupsForMap(mapId: Long)
}
