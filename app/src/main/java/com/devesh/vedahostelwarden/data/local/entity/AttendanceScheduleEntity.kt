package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendance_schedules")
data class AttendanceScheduleEntity(
    @PrimaryKey val hostelId: String,
    val morningStart: String = "07:00",
    val morningEnd: String = "09:00",
    val eveningStart: String = "19:00",
    val eveningEnd: String = "21:00",
    val timezone: String = "Asia/Kolkata",
    val isConfigured: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
