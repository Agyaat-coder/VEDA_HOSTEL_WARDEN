package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.SupportReportEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SupportReportDao {

    @Query("SELECT * FROM support_reports WHERE hostelId = :hostelId ORDER BY createdAt DESC")
    fun getReportsFlow(hostelId: String): Flow<List<SupportReportEntity>>

    @Query("SELECT * FROM support_reports WHERE reportId = :reportId")
    suspend fun getReportById(reportId: String): SupportReportEntity?

    @Query("SELECT * FROM support_reports WHERE hostelId = :hostelId")
    suspend fun getReportsForHostel(hostelId: String): List<SupportReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: SupportReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReports(reports: List<SupportReportEntity>)

    @Query("UPDATE support_reports SET status = :status, updatedAt = :updatedAt, syncState = :syncState WHERE reportId = :reportId")
    suspend fun updateReportStatus(reportId: String, status: String, updatedAt: Long, syncState: String)
}
