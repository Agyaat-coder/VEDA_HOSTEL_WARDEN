package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.ActivationKeyEntity

@Dao
interface ActivationKeyDao {

    @Query("SELECT * FROM activation_keys WHERE keyId = :keyId")
    suspend fun getActivationKeyById(keyId: String): ActivationKeyEntity?

    @Query("SELECT * FROM activation_keys WHERE studentId = :studentId LIMIT 1")
    suspend fun getActivationKeyByStudent(studentId: String): ActivationKeyEntity?

    @Query("SELECT * FROM activation_keys WHERE keyHash = :keyHash LIMIT 1")
    suspend fun getActivationKeyByHash(keyHash: String): ActivationKeyEntity?

    @Query("SELECT * FROM activation_keys WHERE hostelId = :hostelId")
    suspend fun getActivationKeysForHostel(hostelId: String): List<ActivationKeyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivationKey(key: ActivationKeyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivationKeys(keys: List<ActivationKeyEntity>)
}
