package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val studentId: String,
    val fullName: String,
    @ColumnInfo(defaultValue = "") val fatherName: String = "",
    val rollNumber: String,
    val email: String = "",
    val phone: String = "",
    val course: String = "B.Tech",
    val branch: String = "General",
    val year: String = "1st Year",
    val hostelId: String,
    val hostelName: String = "",
    @ColumnInfo(defaultValue = "") val hostelCode: String = "",
    val roomId: String = "",
    val roomNumber: String = "",
    val floor: String = "",
    val activationStatus: String = "PENDING_ACTIVATION",
    val activationCode: String = "",
    @ColumnInfo(defaultValue = "") val joinedVia: String = "",
    val activated: Boolean = false,
    val studentUid: String? = null,
    val createdAt: String = "",
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
