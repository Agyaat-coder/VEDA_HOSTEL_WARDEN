package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.StudentFeedbackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentFeedbackDao {

    @Query("SELECT * FROM student_feedback WHERE hostelId = :hostelId ORDER BY createdAt DESC")
    fun getFeedbackFlow(hostelId: String): Flow<List<StudentFeedbackEntity>>

    @Query("SELECT * FROM student_feedback WHERE hostelId = :hostelId")
    suspend fun getFeedbackForHostel(hostelId: String): List<StudentFeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedback(feedback: StudentFeedbackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedbackList(feedbackList: List<StudentFeedbackEntity>)
}
