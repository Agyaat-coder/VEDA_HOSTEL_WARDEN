package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mess_menus")
data class MessMenuEntity(
    @PrimaryKey val menuId: String,
    val dayOfWeek: String,
    val hostelId: String,
    val breakfast: String = "",
    val lunch: String = "",
    val dinner: String = "",
    val specialNote: String = "",
    val isPublished: Boolean = true,
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
