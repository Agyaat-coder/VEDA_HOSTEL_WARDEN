package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attendance_records",
    indices = [
        Index(value = ["sessionId", "studentId"], unique = true),
        Index(value = ["hostelId"]),
        Index(value = ["studentId"])
    ]
)
data class AttendanceRecordEntity(
    @PrimaryKey val recordId: String,
    val sessionId: String,
    val studentId: String,
    val studentUid: String? = null,
    val studentName: String = "",
    val rollNumber: String = "",
    val roomNumber: String = "",
    val hostelId: String,
    val sessionType: String = "MORNING",
    val status: String = "NOT_MARKED", // "PRESENT", "ABSENT", "NOT_MARKED"
    val markedAt: String? = null,
    val markedAtTimestamp: Long? = null,
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
