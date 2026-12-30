package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.AttendanceRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceRecordDao {

    @Query("SELECT * FROM attendance_records WHERE sessionId = :sessionId")
    fun getRecordsForSessionFlow(sessionId: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId AND sessionId = :sessionId")
    fun getRecordsForSessionFlow(hostelId: String, sessionId: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId AND (sessionId LIKE :today || '_%' OR (:history != '' AND sessionId LIKE :history || '_%'))")
    fun getVisibleRecordsFlow(hostelId: String, today: String, history: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId")
    fun getRecordsForHostelFlow(hostelId: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE sessionId = :sessionId")
    suspend fun getRecordsForSession(sessionId: String): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId AND sessionId = :sessionId")
    suspend fun getRecordsForSession(hostelId: String, sessionId: String): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId")
    suspend fun getRecordsForHostel(hostelId: String): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId AND recordId IN (:recordIds)")
    suspend fun getRecordsByIds(hostelId: String, recordIds: List<String>): List<AttendanceRecordEntity>

    @Query("SELECT * FROM attendance_records WHERE recordId = :recordId")
    suspend fun getRecordById(recordId: String): AttendanceRecordEntity?

    @Delete
    suspend fun deleteRecords(records: List<AttendanceRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: AttendanceRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<AttendanceRecordEntity>)

    @Query("UPDATE attendance_records SET status = :status, markedAt = :markedAt, markedAtTimestamp = :timestamp, syncState = :syncState WHERE recordId = :recordId")
    suspend fun updateRecordStatus(recordId: String, status: String, markedAt: String?, timestamp: Long?, syncState: String)

    @Query("SELECT * FROM attendance_records WHERE hostelId = :hostelId AND sessionId LIKE :datePrefix || '%'")
    suspend fun getRecordsByDate(hostelId: String, datePrefix: String): List<AttendanceRecordEntity>
}
