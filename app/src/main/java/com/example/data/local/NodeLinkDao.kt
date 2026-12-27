package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NodeLinkDao {

    @Query("SELECT * FROM node_links WHERE mapId = :mapId ORDER BY id ASC")
    fun observeLinksForMap(mapId: Long): Flow<List<NodeLinkEntity>>

    @Query("SELECT * FROM node_links WHERE mapId = :mapId ORDER BY id ASC")
    suspend fun getLinksForMap(mapId: Long): List<NodeLinkEntity>

    @Query("SELECT * FROM node_links ORDER BY mapId ASC, id ASC")
    suspend fun getAllLinks(): List<NodeLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: NodeLinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<NodeLinkEntity>)

    @Update
    suspend fun updateLink(link: NodeLinkEntity)

    @Query("DELETE FROM node_links WHERE id = :linkId")
    suspend fun deleteLinkById(linkId: Long)
}
