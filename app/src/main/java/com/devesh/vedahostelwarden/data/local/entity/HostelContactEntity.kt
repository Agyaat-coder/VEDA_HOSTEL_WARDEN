package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class HostelContactEntity(
    @PrimaryKey val contactId: String,
    val hostelId: String,
    val name: String,
    val role: String = "",
    val title: String = "",
    val department: String = "",
    val phone: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val description: String = "",
    val isEmergency: Boolean = false,
    val isActive: Boolean = true,
    val priority: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
