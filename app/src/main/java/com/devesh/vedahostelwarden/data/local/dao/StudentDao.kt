package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.StudentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentDao {

    @Query("SELECT * FROM students WHERE hostelId = :hostelId ORDER BY CASE WHEN TRIM(rollNumber) = '' THEN 1 ELSE 0 END ASC, rollNumber ASC, fullName ASC")
    fun getStudentsFlow(hostelId: String): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE studentId = :studentId")
    suspend fun getStudentById(studentId: String): StudentEntity?

    @Query("SELECT * FROM students WHERE studentUid = :studentUid")
    suspend fun getStudentByUid(studentUid: String): StudentEntity?

    @Query("SELECT * FROM students WHERE hostelId = :hostelId AND studentId IN (:studentIds)")
    suspend fun getStudentsByIds(hostelId: String, studentIds: List<String>): List<StudentEntity>

    @Query("SELECT * FROM students WHERE hostelId = :hostelId")
    suspend fun getStudentsForHostel(hostelId: String): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>)

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Query("DELETE FROM students WHERE studentId = :studentId")
    suspend fun deleteStudent(studentId: String)

    @Query("SELECT * FROM students WHERE hostelId = :hostelId AND (fullName LIKE '%' || :query || '%' OR rollNumber LIKE '%' || :query || '%' OR roomNumber LIKE '%' || :query || '%') ORDER BY CASE WHEN TRIM(rollNumber) = '' THEN 1 ELSE 0 END ASC, rollNumber ASC, fullName ASC")
    suspend fun searchStudents(hostelId: String, query: String): List<StudentEntity>

    @Query("SELECT COUNT(*) FROM students WHERE hostelId = :hostelId")
    suspend fun countStudents(hostelId: String): Int

    @Query("SELECT COUNT(*) FROM students WHERE hostelId = :hostelId AND activationStatus IN ('ACTIVE', 'ACTIVATED') OR (hostelId = :hostelId AND activated = 1 AND activationStatus != 'INACTIVE')")
    suspend fun countActivatedStudents(hostelId: String): Int

    @Query("SELECT COUNT(*) FROM students WHERE hostelId = :hostelId AND activationStatus = 'PENDING_ACTIVATION' AND activated = 0")
    suspend fun countPendingStudents(hostelId: String): Int

    @Query("DELETE FROM students WHERE hostelId = :hostelId")
    suspend fun clearStudentsForHostel(hostelId: String)
}
