package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "activation_keys")
data class ActivationKeyEntity(
    @PrimaryKey val keyId: String,
    val studentId: String,
    val hostelId: String,
    val studentName: String = "",
    val rollNumber: String = "",
    val roomNumber: String = "",
    val floor: String = "",
    val plaintextKey: String = "",
    val keyHash: String = "",
    val isUsed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val usedAt: Long? = null,
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
