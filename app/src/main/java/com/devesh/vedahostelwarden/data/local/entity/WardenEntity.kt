package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wardens")
data class WardenEntity(
    @PrimaryKey val uid: String,
    val name: String = "",
    val role: String = "warden",
    val email: String = "",
    val phone: String = "",
    val hostelId: String? = null,
    val hostelName: String = "",
    val profileImageUrl: String? = null,
    val createdAt: Long? = null,
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
