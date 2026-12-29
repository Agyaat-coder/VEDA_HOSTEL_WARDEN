package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.WardenEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WardenDao {

    @Query("SELECT * FROM wardens WHERE uid = :uid")
    fun getWardenFlow(uid: String): Flow<WardenEntity?>

    @Query("SELECT * FROM wardens WHERE uid = :uid")
    suspend fun getWardenById(uid: String): WardenEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWarden(warden: WardenEntity)

    @Update
    suspend fun updateWarden(warden: WardenEntity)
}
