package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.RoomEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {

    @Query("SELECT * FROM rooms WHERE hostelId = :hostelId")
    fun getRoomsFlow(hostelId: String): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE hostelId = :hostelId")
    suspend fun getRoomsForHostel(hostelId: String): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE roomId = :roomId")
    suspend fun getRoomById(roomId: String): RoomEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: RoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(rooms: List<RoomEntity>)

    @Update
    suspend fun updateRoom(room: RoomEntity)

    @Query("DELETE FROM rooms WHERE roomId = :roomId")
    suspend fun deleteRoom(roomId: String)

    @Query("DELETE FROM rooms WHERE hostelId = :hostelId")
    suspend fun clearRoomsForHostel(hostelId: String)
}
