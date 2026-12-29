package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val studentId: String,
    val fullName: String,
    val rollNumber: String,
    val email: String = "",
    val phone: String = "",
    val course: String = "B.Tech",
    val branch: String = "General",
    val year: String = "1st Year",
    val hostelId: String,
    val hostelName: String = "",
    val roomId: String = "",
    val roomNumber: String = "",
    val floor: String = "",
    val activationStatus: String = "PENDING_ACTIVATION",
    val activationCode: String = "",
    val activated: Boolean = false,
    val studentUid: String? = null,
    val createdAt: String = "",
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
