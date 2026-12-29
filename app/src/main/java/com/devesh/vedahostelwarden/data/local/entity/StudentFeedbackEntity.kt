package com.devesh.vedahostelwarden.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "student_feedback")
data class StudentFeedbackEntity(
    @PrimaryKey val feedbackId: String,
    val hostelId: String,
    val studentId: String,
    val studentUid: String = "",
    val studentName: String = "",
    val roomNumber: String = "",
    val rating: Int = 5,
    val message: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val syncState: String = "SYNCED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)
