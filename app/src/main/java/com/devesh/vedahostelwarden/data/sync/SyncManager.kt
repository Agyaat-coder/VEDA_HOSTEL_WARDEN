package com.devesh.vedahostelwarden.data.sync

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import androidx.work.*
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.SyncQueueEntity
import java.util.concurrent.TimeUnit

object SyncManager {

    private const val TAG = "VedaSyncManager"
    const val SYNC_WORK_NAME = "VedaDatabaseSyncWork"

    /**
     * Inserts or coalesces a sync queue entry inside an already-open Room transaction.
     * Call [triggerOneTimeSync] ONLY AFTER the enclosing transaction commits.
     */
    suspend fun enqueueInTransaction(
        db: VedaDatabase,
        entityType: String,
        entityId: String,
        operation: String,
        payloadJson: String = ""
    ) {
        val existingItem = db.syncQueueDao().getPendingItemForEntity(entityType, entityId)

        if (existingItem == null) {
            val newItem = SyncQueueEntity(
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payloadJson,
                createdAt = System.currentTimeMillis()
            )
            db.syncQueueDao().insertSyncItem(newItem)
            Log.d(TAG, "SYNC: Queued new $operation for $entityType ($entityId)")
            return
        }

        val mergedOperation = coalesceOperation(existingItem.operation, operation)
        if (mergedOperation == null) {
            db.syncQueueDao().deleteSyncItem(existingItem.queueId)
            Log.d(TAG, "SYNC: Coalesced ${existingItem.operation} + $operation for $entityType ($entityId) -> Removed from queue")
        } else {
            db.syncQueueDao().updateSyncOperation(
                queueId = existingItem.queueId,
                operation = mergedOperation,
                payloadJson = payloadJson.ifBlank { existingItem.payloadJson },
                createdAt = System.currentTimeMillis()
            )
            Log.d(TAG, "SYNC: Coalesced ${existingItem.operation} + $operation for $entityType ($entityId) -> $mergedOperation")
        }
    }

    /**
     * Determines the resulting queue operation when a new operation arrives for an entity
     * that already has a pending queue operation. Returns null if the pair cancels out.
     */
    fun coalesceOperation(existing: String, incoming: String): String? {
        return when (existing) {
            "INSERT" -> when (incoming) {
                "DELETE" -> null // Never reached server; cancel out
                else -> "INSERT" // Keep INSERT (also preserves DEACTIVATE/REACTIVATE state read from DB)
            }
            "UPDATE" -> when (incoming) {
                "DELETE" -> "DELETE"
                "DEACTIVATE", "REACTIVATE" -> incoming
                else -> "UPDATE"
            }
            "DEACTIVATE" -> when (incoming) {
                "DELETE" -> "DELETE"
                "REACTIVATE" -> "REACTIVATE"
                else -> "DEACTIVATE"
            }
            "REACTIVATE" -> when (incoming) {
                "DELETE" -> "DELETE"
                "DEACTIVATE" -> "DEACTIVATE"
                else -> "REACTIVATE"
            }
            "DELETE" -> when (incoming) {
                "INSERT" -> "INSERT"
                else -> "DELETE"
            }
            else -> incoming
        }
    }

    /** Retry exhausted transient failures only; permanent errors require correction. */
    suspend fun retryFailedChanges(context: Context): Int {
        val resetCount = VedaDatabase.getDatabase(context).syncQueueDao().resetRetryableFailures()
        if (resetCount > 0) triggerOneTimeSync(context)
        return resetCount
    }

    suspend fun enqueueSync(
        context: Context,
        entityType: String,
        entityId: String,
        operation: String,
        payloadJson: String = ""
    ) {
        val db = VedaDatabase.getDatabase(context)
        db.withTransaction {
            enqueueInTransaction(db, entityType, entityId, operation, payloadJson)
        }
        triggerOneTimeSync(context)
    }

    /**
     * Schedules one-time background sync without cancelling an actively running worker.
     * Uses APPEND_OR_REPLACE when already enqueued/running; VedaSyncWorker re-polls the queue in a loop
     * until no eligible pending items remain.
     */
    fun triggerOneTimeSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = OneTimeWorkRequestBuilder<VedaSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                10,
                TimeUnit.SECONDS
            )
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            SYNC_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            syncWorkRequest
        )
    }
}
