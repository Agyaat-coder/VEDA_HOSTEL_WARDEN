package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey val roomId: String,
    val hostelId: String,
    val roomNumber: String,
    val normalizedRoomNumber: String,
    val floor: String,
    val capacity: Int,
    val occupied: Int,
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
