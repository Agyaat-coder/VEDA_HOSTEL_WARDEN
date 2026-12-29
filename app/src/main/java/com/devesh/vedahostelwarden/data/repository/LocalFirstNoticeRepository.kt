package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.NoticeEntity
import com.devesh.vedahostelwarden.data.model.Notice
import com.devesh.vedahostelwarden.data.model.NoticeStatus
import com.devesh.vedahostelwarden.data.model.TargetAudience
import com.devesh.vedahostelwarden.data.sync.SyncManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class LocalFirstNoticeRepository(private val context: Context) : NoticeRepository {

    companion object {
        internal fun resolveNoticePublication(
            rawIsActive: Boolean?,
            rawIsPublished: Boolean?,
            rawStatus: String?
        ): Pair<Boolean, String> {
            val normalizedStatus = rawStatus?.trim()?.uppercase() ?: ""
            val published = when {
                rawIsActive != null && rawIsPublished != null ->
                    rawIsActive && rawIsPublished && normalizedStatus != "DRAFT" && normalizedStatus != "ARCHIVED"
                rawIsActive != null ->
                    rawIsActive && normalizedStatus != "DRAFT" && normalizedStatus != "ARCHIVED"
                rawIsPublished != null ->
                    rawIsPublished && normalizedStatus != "DRAFT" && normalizedStatus != "ARCHIVED"
                else -> normalizedStatus == "PUBLISHED"
            }
            val resolvedStatus = when {
                published -> "PUBLISHED"
                normalizedStatus == "ARCHIVED" -> "ARCHIVED"
                else -> "DRAFT"
            }
            return published to resolvedStatus
        }
    }

    private val db = VedaDatabase.getDatabase(context)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _currentHostelId = MutableStateFlow("")

    val noticesFlow: StateFlow<List<Notice>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.noticeDao().getNoticesFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val notices: StateFlow<List<Notice>> = noticesFlow

    private var noticeListener: ListenerRegistration? = null

    fun setHostelId(hostelId: String) {
        if (hostelId.isBlank() || _currentHostelId.value == hostelId) return
        _currentHostelId.value = hostelId
        startCloudListener(hostelId)
    }

    private fun startCloudListener(hostelId: String) {
        if (hostelId.isBlank()) return
        noticeListener?.remove()

        noticeListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("notices")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val wardenName = auth.currentUser?.displayName
                    val existingLocal = db.noticeDao().getNoticesForHostel(hostelId).associateBy { it.noticeId }
                    val remoteIds = HashSet<String>()
                    val toUpsert = mutableListOf<NoticeEntity>()

                    for (doc in snapshot.documents) {
                        val id = doc.id
                        remoteIds.add(id)
                        val local = existingLocal[id]
                        if (local != null && local.syncState != "SYNCED") continue

                        val title = doc.getString("title") ?: ""
                        val msg = doc.getString("message")
                            ?: doc.getString("description")
                            ?: doc.getString("content")
                            ?: doc.getString("body")
                            ?: ""
                        val desc = doc.getString("description") ?: doc.getString("message") ?: msg
                        val category = doc.getString("category")
                            ?: doc.getString("type")
                            ?: doc.getString("noticeCategory")
                            ?: "General"

                        val (isPublished, resolvedStatus) = resolveNoticePublication(
                            rawIsActive = doc.getBoolean("isActive"),
                            rawIsPublished = doc.getBoolean("isPublished") ?: doc.getBoolean("published"),
                            rawStatus = doc.getString("status")
                        )

                        val audienceStr = doc.getString("targetAudience") ?: TargetAudience.ALL_STUDENTS.name
                        val detail = doc.getString("targetDetail") ?: "All Students"
                        val scheduleTime = doc.getString("scheduleTime") ?: "Send Now"
                        val creator = doc.getString("createdBy")
                            ?: doc.getString("authorId")
                            ?: doc.getString("wardenId")
                            ?: "Warden"

                        val rawAuthorName = doc.getString("createdByName")
                            ?: doc.getString("authorName")
                            ?: doc.getString("wardenName")
                            ?: doc.getString("author")

                        val creatorName = formatAuthorDisplayName(rawAuthorName, creator, wardenName)

                        val createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time
                            ?: doc.getLong("createdAt")
                            ?: local?.createdAt
                            ?: doc.getTimestamp("updatedAt")?.toDate()?.time
                            ?: doc.getLong("updatedAt")
                            ?: System.currentTimeMillis()

                        val updatedAtMillis = doc.getTimestamp("updatedAt")?.toDate()?.time
                            ?: doc.getLong("updatedAt")
                            ?: createdAtMillis

                        toUpsert.add(
                            NoticeEntity(
                                noticeId = id,
                                hostelId = hostelId,
                                title = title,
                                message = msg,
                                description = desc,
                                category = category.ifBlank { "General" },
                                targetAudience = audienceStr,
                                targetDetail = detail,
                                scheduleTime = scheduleTime,
                                status = resolvedStatus,
                                isActive = isPublished,
                                createdBy = creator,
                                createdByName = creatorName,
                                createdAt = createdAtMillis,
                                updatedAt = updatedAtMillis,
                                syncState = "SYNCED",
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                    }

                    db.withTransaction {
                        if (toUpsert.isNotEmpty()) {
                            db.noticeDao().insertNotices(toUpsert)
                        }
                        if (!snapshot.metadata.isFromCache) {
                            for ((localId, localNotice) in existingLocal) {
                                if (localId !in remoteIds && localNotice.syncState == "SYNCED") {
                                    db.noticeDao().deleteNotice(localId)
                                }
                            }
                        }
                    }
                }
            }
    }

    fun stopCloudListener() {
        noticeListener?.remove()
        noticeListener = null
        _currentHostelId.value = ""
    }

    override suspend fun createNotice(
        title: String,
        message: String,
        category: String,
        targetAudience: TargetAudience,
        targetDetail: String,
        scheduleTime: String,
        isPublished: Boolean
    ): Result<Notice> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel setup required before publishing notices."))
        if (title.isBlank() || message.isBlank()) return@withContext Result.failure(Exception("Title and message cannot be empty."))

        val noticeId = "N_${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
        val now = System.currentTimeMillis()
        val uid = auth.currentUser?.uid ?: "Warden"
        val localWardenName = auth.currentUser?.let { db.wardenDao().getWardenById(it.uid)?.name }
            ?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Warden"

        val newNotice = Notice(
            noticeId = noticeId,
            title = title.trim(),
            message = message.trim(),
            description = message.trim(),
            category = category.trim().ifBlank { "General" },
            targetAudience = targetAudience,
            targetDetail = targetDetail,
            scheduleTime = scheduleTime,
            status = if (isPublished) NoticeStatus.PUBLISHED else NoticeStatus.DRAFT,
            isActive = isPublished,
            createdBy = uid,
            createdByName = localWardenName,
            createdAt = now,
            updatedAt = now
        )

        db.withTransaction {
            db.noticeDao().insertNotice(newNotice.toEntity(hostelId, syncState = "PENDING_INSERT"))
            SyncManager.enqueueInTransaction(db, "NOTICE", noticeId, "INSERT", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)

        Result.success(newNotice)
    }

    override suspend fun togglePublishNotice(noticeId: String, publish: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = db.noticeDao().getNoticeById(noticeId)
            ?: return@withContext Result.failure(Exception("Notice not found."))
        val hostelId = existing.hostelId.ifBlank { _currentHostelId.value }
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val updated = existing.copy(
            isActive = publish,
            status = if (publish) "PUBLISHED" else "DRAFT",
            updatedAt = System.currentTimeMillis(),
            syncState = "PENDING_UPDATE"
        )
        db.withTransaction {
            db.noticeDao().updateNotice(updated)
            SyncManager.enqueueInTransaction(db, "NOTICE", noticeId, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun deleteNotice(noticeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = db.noticeDao().getNoticeById(noticeId)
        val hostelId = existing?.hostelId?.ifBlank { _currentHostelId.value } ?: _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        db.withTransaction {
            db.noticeDao().deleteNotice(noticeId)
            SyncManager.enqueueInTransaction(db, "NOTICE", noticeId, "DELETE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }
}
