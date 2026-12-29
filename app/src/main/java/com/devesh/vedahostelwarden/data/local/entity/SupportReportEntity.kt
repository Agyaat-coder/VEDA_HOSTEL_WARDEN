package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "support_reports")
data class SupportReportEntity(
    @PrimaryKey val reportId: String,
    val hostelId: String,
    val studentId: String,
    val studentUid: String = "",
    val studentName: String = "",
    val roomNumber: String = "",
    val studentPhone: String = "",
    val category: String = "General",
    val description: String = "",
    val status: String = "OPEN", // "OPEN", "IN_PROGRESS", "RESOLVED"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
