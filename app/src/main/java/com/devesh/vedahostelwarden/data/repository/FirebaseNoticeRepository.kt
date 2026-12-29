package com.devesh.vedahostelwarden.data.repository

import com.devesh.vedahostelwarden.data.model.Notice
import com.devesh.vedahostelwarden.data.model.NoticeStatus
import com.devesh.vedahostelwarden.data.model.TargetAudience
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

object FirebaseNoticeRepository : NoticeRepository {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _notices = MutableStateFlow<List<Notice>>(emptyList())
    override val notices: StateFlow<List<Notice>> = _notices.asStateFlow()

    private var noticeListener: ListenerRegistration? = null
    private var currentHostelId: String? = null

    fun startNoticesListener(hostelId: String) {
        if (hostelId.isBlank() || (currentHostelId == hostelId && noticeListener != null)) return

        noticeListener?.remove()
        currentHostelId = hostelId

        noticeListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("notices")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val wardenName = auth.currentUser?.displayName
                val list = snapshot.documents.mapNotNull { doc ->
                    val id = doc.id
                    val title = doc.getString("title") ?: ""
                    val msg = doc.getString("message") ?: doc.getString("description") ?: doc.getString("content") ?: doc.getString("body") ?: ""
                    val desc = doc.getString("description") ?: doc.getString("message") ?: msg
                    val category = doc.getString("category") ?: doc.getString("type") ?: doc.getString("noticeCategory") ?: "General"
                    val rawIsActive = doc.getBoolean("isActive")
                    val rawIsPublished = doc.getBoolean("isPublished") ?: doc.getBoolean("published")
                    val rawStatus = doc.getString("status")?.trim()?.uppercase()
                    val isActive = when {
                        rawIsActive != null && rawIsPublished != null -> rawIsActive && rawIsPublished && rawStatus != "DRAFT" && rawStatus != "ARCHIVED"
                        rawIsActive != null -> rawIsActive && rawStatus != "DRAFT" && rawStatus != "ARCHIVED"
                        rawIsPublished != null -> rawIsPublished && rawStatus != "DRAFT" && rawStatus != "ARCHIVED"
                        else -> rawStatus == "PUBLISHED"
                    }
                    val audienceStr = doc.getString("targetAudience") ?: TargetAudience.ALL_STUDENTS.name
                    val targetAudience = try {
                        TargetAudience.valueOf(audienceStr)
                    } catch (_: Exception) {
                        TargetAudience.ALL_STUDENTS
                    }
                    val detail = doc.getString("targetDetail") ?: "All Students"
                    val creator = doc.getString("createdBy") ?: doc.getString("authorId") ?: doc.getString("wardenId") ?: "Warden"
                    val rawAuthorName = doc.getString("createdByName") ?: doc.getString("authorName") ?: doc.getString("wardenName") ?: doc.getString("author")
                    val creatorName = formatAuthorDisplayName(rawAuthorName, creator, wardenName)

                    Notice(
                        noticeId = id,
                        title = title,
                        message = msg,
                        description = desc,
                        category = category.ifBlank { "General" },
                        targetAudience = targetAudience,
                        targetDetail = detail,
                        scheduleTime = "Send Now",
                        status = if (isActive) NoticeStatus.PUBLISHED else NoticeStatus.DRAFT,
                        isActive = isActive,
                        createdBy = creator,
                        createdByName = creatorName,
                        createdAt = doc.get("createdAt"),
                        updatedAt = doc.get("updatedAt")
                    )
                }
                _notices.value = list
            }
    }

    fun stopNoticesListener() {
        noticeListener?.remove()
        noticeListener = null
        currentHostelId = null
        _notices.value = emptyList()
    }

    override suspend fun createNotice(
        title: String,
        message: String,
        category: String,
        targetAudience: TargetAudience,
        targetDetail: String,
        scheduleTime: String,
        isPublished: Boolean
    ): Result<Notice> {
        return createNoticeWithCategory(
            title = title,
            message = message,
            category = category,
            targetAudience = targetAudience,
            targetDetail = targetDetail,
            isPublished = isPublished
        )
    }

    suspend fun createNoticeWithCategory(
        title: String,
        message: String,
        category: String,
        targetAudience: TargetAudience = TargetAudience.ALL_STUDENTS,
        targetDetail: String = "All Students",
        isPublished: Boolean = true
    ): Result<Notice> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId")
        if (hostelId.isNullOrBlank()) {
            return Result.failure(Exception("Hostel setup required before publishing notices."))
        }

        startNoticesListener(hostelId)

        val trimmedTitle = title.trim()
        val trimmedMsg = message.trim()

        if (trimmedTitle.isBlank() || trimmedMsg.isBlank()) {
            return Result.failure(Exception("Title and message cannot be empty."))
        }

        return try {
            val noticeRef = firestore.collection("hostels").document(hostelId).collection("notices").document()
            val noticeId = noticeRef.id
            val wardenName = wardenDoc.getString("name") ?: "Warden"

            val noticeData = hashMapOf(
                "noticeId" to noticeId,
                "title" to trimmedTitle,
                "message" to trimmedMsg,
                "description" to trimmedMsg,
                "category" to category.trim().ifBlank { "General" },
                "targetAudience" to targetAudience.name,
                "targetDetail" to targetDetail,
                "scheduleTime" to "Send Now",
                "status" to if (isPublished) "PUBLISHED" else "DRAFT",
                "isActive" to isPublished,
                "isPublished" to isPublished,
                "createdBy" to user.uid,
                "createdByName" to wardenName,
                "hostelId" to hostelId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            noticeRef.set(noticeData).await()

            val newNotice = Notice(
                noticeId = noticeId,
                title = trimmedTitle,
                message = trimmedMsg,
                description = trimmedMsg,
                category = category,
                targetAudience = targetAudience,
                targetDetail = targetDetail,
                status = if (isPublished) NoticeStatus.PUBLISHED else NoticeStatus.DRAFT,
                isActive = isPublished,
                createdBy = user.uid,
                createdByName = wardenName
            )

            Result.success(newNotice)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    suspend fun updateNotice(
        noticeId: String,
        title: String,
        message: String,
        category: String,
        isPublished: Boolean
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId")
        if (hostelId.isNullOrBlank()) {
            return Result.failure(Exception("Hostel ID missing."))
        }

        val trimmedTitle = title.trim()
        val trimmedMsg = message.trim()

        if (trimmedTitle.isBlank() || trimmedMsg.isBlank()) {
            return Result.failure(Exception("Title and message cannot be empty."))
        }

        return try {
            val noticeRef = firestore.collection("hostels").document(hostelId).collection("notices").document(noticeId)
            val updateData = hashMapOf<String, Any?>(
                "title" to trimmedTitle,
                "message" to trimmedMsg,
                "description" to trimmedMsg,
                "category" to category.trim().ifBlank { "General" },
                "isActive" to isPublished,
                "isPublished" to isPublished,
                "status" to if (isPublished) "PUBLISHED" else "DRAFT",
                "updatedAt" to FieldValue.serverTimestamp()
            )

            noticeRef.update(updateData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun togglePublishNotice(noticeId: String, publish: Boolean): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId")
        if (hostelId.isNullOrBlank()) {
            return Result.failure(Exception("Hostel ID missing."))
        }

        return try {
            val noticeRef = firestore.collection("hostels").document(hostelId).collection("notices").document(noticeId)
            val updateData = hashMapOf<String, Any?>(
                "isActive" to publish,
                "isPublished" to publish,
                "status" to if (publish) "PUBLISHED" else "DRAFT",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            noticeRef.update(updateData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun deleteNotice(noticeId: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId")
        if (hostelId.isNullOrBlank()) {
            return Result.failure(Exception("Hostel ID missing."))
        }

        return try {
            val noticeRef = firestore.collection("hostels").document(hostelId).collection("notices").document(noticeId)
            noticeRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    private fun mapFirebaseException(e: Exception): String {
        return when (e) {
            is FirebaseNetworkException -> "Network error. Please check your internet connection."
            else -> e.message?.takeIf { !it.contains("com.google.firebase") } ?: "Operation failed. Please try again."
        }
    }
}
