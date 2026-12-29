package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.MessMenuEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessMenuDao {

    @Query("SELECT * FROM mess_menus WHERE hostelId = :hostelId")
    fun getMessMenuFlow(hostelId: String): Flow<List<MessMenuEntity>>

    @Query("SELECT * FROM mess_menus WHERE hostelId = :hostelId AND UPPER(dayOfWeek) = UPPER(:dayOfWeek)")
    suspend fun getMessMenuByDay(hostelId: String, dayOfWeek: String): MessMenuEntity?

    @Query("SELECT * FROM mess_menus WHERE hostelId = :hostelId")
    suspend fun getMessMenuForHostel(hostelId: String): List<MessMenuEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessMenu(menu: MessMenuEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessMenus(menus: List<MessMenuEntity>)

    @Query("DELETE FROM mess_menus WHERE menuId = :menuId")
    suspend fun deleteMessMenu(menuId: String)
}
