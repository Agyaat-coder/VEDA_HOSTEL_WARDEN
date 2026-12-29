package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey val noticeId: String,
    val hostelId: String,
    val title: String,
    val message: String,
    val description: String = "",
    val category: String = "General",
    val targetAudience: String = "ALL_STUDENTS",
    val targetDetail: String = "All Students",
    val scheduleTime: String = "Send Now",
    val status: String = "PUBLISHED", // "PUBLISHED", "DRAFT"
    val isActive: Boolean = true,
    val createdBy: String = "",
    val createdByName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
