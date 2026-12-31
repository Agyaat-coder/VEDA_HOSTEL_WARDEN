package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.SyncQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncQueueDao {

    @Query("SELECT * FROM sync_queue ORDER BY queueId ASC")
    suspend fun getPendingSyncItems(): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE entityType = :entityType AND entityId = :entityId LIMIT 1")
    suspend fun getPendingItemForEntity(entityType: String, entityId: String): SyncQueueEntity?

    @Query("SELECT COUNT(*) FROM sync_queue WHERE retryCount < 5")
    fun getPendingCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE retryCount >= 5")
    fun getFailedCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE retryCount >= 5 AND (lastError IS NULL OR lastError NOT LIKE 'PERMANENT:%')")
    fun getRetryableFailedCountFlow(): Flow<Int>

    @Query("UPDATE sync_queue SET retryCount = 0, lastError = NULL WHERE retryCount >= 5 AND (lastError IS NULL OR lastError NOT LIKE 'PERMANENT:%')")
    suspend fun resetRetryableFailures(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncItem(item: SyncQueueEntity): Long

    @Query("UPDATE sync_queue SET operation = :operation, payloadJson = :payloadJson, createdAt = :createdAt, retryCount = 0, lastError = NULL WHERE queueId = :queueId")
    suspend fun updateSyncOperation(queueId: Long, operation: String, payloadJson: String, createdAt: Long)

    @Query("DELETE FROM sync_queue WHERE queueId = :queueId")
    suspend fun deleteSyncItem(queueId: Long)

    @Query("UPDATE sync_queue SET retryCount = retryCount + 1, lastError = :error WHERE queueId = :queueId")
    suspend fun incrementRetryCount(queueId: Long, error: String)

    @Query("DELETE FROM sync_queue")
    suspend fun clearQueue()
}
