package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hostels")
data class HostelEntity(
    @PrimaryKey val hostelId: String,
    val name: String = "",
    val location: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val description: String = "",
    val wardenId: String = "",
    val wardenName: String = "",
    val totalStudents: Int = 0,
    val totalRooms: Int = 0,
    val totalFloors: Int = 1,
    val occupancyPercentage: Int = 0,
    @ColumnInfo(defaultValue = "") val hostelCode: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val isActive: Boolean = true,
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
