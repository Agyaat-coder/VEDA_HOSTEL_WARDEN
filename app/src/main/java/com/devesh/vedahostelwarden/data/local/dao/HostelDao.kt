package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.HostelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HostelDao {

    @Query("SELECT * FROM hostels WHERE hostelId = :hostelId")
    fun getHostelFlow(hostelId: String): Flow<HostelEntity?>

    @Query("SELECT * FROM hostels WHERE hostelId = :hostelId")
    suspend fun getHostelById(hostelId: String): HostelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHostel(hostel: HostelEntity)

    @Update
    suspend fun updateHostel(hostel: HostelEntity)
}
