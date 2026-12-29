package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendance_sessions")
data class AttendanceSessionEntity(
    @PrimaryKey val sessionId: String,
    val hostelId: String,
    val hostelName: String = "",
    val sessionType: String = "MORNING", // "MORNING", "EVENING"
    val date: String,
    val startTime: String,
    val endTime: String,
    val status: String = "SCHEDULED", // "SCHEDULED", "ACTIVE", "CLOSED", "CANCELLED"
    val createdBy: String = "",
    val createdAt: String = "",
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
