package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.NoticeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoticeDao {

    @Query("SELECT * FROM notices WHERE hostelId = :hostelId ORDER BY createdAt DESC")
    fun getNoticesFlow(hostelId: String): Flow<List<NoticeEntity>>

    @Query("SELECT * FROM notices WHERE noticeId = :noticeId")
    suspend fun getNoticeById(noticeId: String): NoticeEntity?

    @Query("SELECT * FROM notices WHERE hostelId = :hostelId")
    suspend fun getNoticesForHostel(hostelId: String): List<NoticeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotice(notice: NoticeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotices(notices: List<NoticeEntity>)

    @Update
    suspend fun updateNotice(notice: NoticeEntity)

    @Query("DELETE FROM notices WHERE noticeId = :noticeId")
    suspend fun deleteNotice(noticeId: String)
}
