package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.AttendanceScheduleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceScheduleDao {

    @Query("SELECT * FROM attendance_schedules WHERE hostelId = :hostelId")
    fun getScheduleFlow(hostelId: String): Flow<AttendanceScheduleEntity?>

    @Query("SELECT * FROM attendance_schedules WHERE hostelId = :hostelId")
    suspend fun getSchedule(hostelId: String): AttendanceScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: AttendanceScheduleEntity)
}
