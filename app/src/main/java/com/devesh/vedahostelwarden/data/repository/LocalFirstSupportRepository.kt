package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.StudentFeedbackEntity
import com.devesh.vedahostelwarden.data.local.entity.SupportReportEntity
import com.devesh.vedahostelwarden.data.model.StudentFeedback
import com.devesh.vedahostelwarden.data.model.SupportReport
import com.devesh.vedahostelwarden.data.sync.SyncManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LocalFirstSupportRepository(private val context: Context) {

    private val db = VedaDatabase.getDatabase(context)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _currentHostelId = MutableStateFlow("")

    val reportsFlow: StateFlow<List<SupportReport>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.supportReportDao().getReportsFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val feedbackListFlow: StateFlow<List<StudentFeedback>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.studentFeedbackDao().getFeedbackFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private var reportsListener: ListenerRegistration? = null
    private var feedbackListener: ListenerRegistration? = null

    fun setHostelId(hostelId: String) {
        if (hostelId.isBlank() || _currentHostelId.value == hostelId) return
        _currentHostelId.value = hostelId
        startCloudListeners(hostelId)
    }

    private fun extractTimestamp(doc: com.google.firebase.firestore.DocumentSnapshot): Long {
        val createdObj = doc.get("createdAt") ?: doc.get("submittedAt") ?: doc.get("timestamp")
        return when (createdObj) {
            is com.google.firebase.Timestamp -> createdObj.toDate().time
            is Long -> createdObj
            is Double -> createdObj.toLong()
            is java.util.Date -> createdObj.time
            is String -> createdObj.toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    private fun startCloudListeners(hostelId: String) {
        if (hostelId.isBlank()) return
        reportsListener?.remove()
        feedbackListener?.remove()

        // 1. Reports Listener
        reportsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("supportReports")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val existingLocal = db.supportReportDao().getReportsForHostel(hostelId).associateBy { it.reportId }
                    val reportEntities = snapshot.documents.mapNotNull { doc ->
                        val id = doc.id
                        val local = existingLocal[id]
                        if (local != null && local.syncState != "SYNCED") return@mapNotNull null

                        val stId = doc.getString("studentId") ?: ""
                        val stUid = doc.getString("studentUid") ?: ""
                        val cat = doc.getString("category") ?: "General"
                        val desc = doc.getString("description") ?: doc.getString("message") ?: ""
                        val statusStr = doc.getString("status") ?: "OPEN"

                        val studentObj = db.studentDao().getStudentById(stId)
                            ?: if (stUid.isNotBlank()) db.studentDao().getStudentByUid(stUid) else null

                        val stName = doc.getString("studentName")?.takeIf { it.isNotBlank() }
                            ?: studentObj?.fullName ?: "Student ($stId)"
                        val room = doc.getString("roomNumber")?.takeIf { it.isNotBlank() }
                            ?: studentObj?.roomNumber ?: ""
                        val stPhone = studentObj?.phone?.takeIf { it.isNotBlank() }
                            ?: doc.getString("studentPhone") ?: doc.getString("phone") ?: ""
                        val ts = extractTimestamp(doc)

                        SupportReportEntity(
                            reportId = id,
                            hostelId = hostelId,
                            studentId = stId,
                            studentUid = stUid,
                            studentName = stName,
                            roomNumber = room,
                            studentPhone = stPhone,
                            category = cat,
                            description = desc,
                            status = statusStr,
                            createdAt = if (ts > 0L) ts else (local?.createdAt ?: System.currentTimeMillis()),
                            updatedAt = if (ts > 0L) ts else (local?.updatedAt ?: System.currentTimeMillis()),
                            syncState = "SYNCED",
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    }

                    if (reportEntities.isNotEmpty()) {
                        db.supportReportDao().insertReports(reportEntities)
                    }
                }
            }

        // 2. Feedback Listener
        feedbackListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("feedback")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val feedbackEntities = snapshot.documents.mapNotNull { doc ->
                        val id = doc.id
                        val stId = doc.getString("studentId") ?: ""
                        val stUid = doc.getString("studentUid") ?: ""
                        val ratingVal = (doc.getLong("rating") ?: 5L).toInt().coerceIn(1, 5)
                        val msg = doc.getString("message") ?: doc.getString("description") ?: ""

                        val studentObj = db.studentDao().getStudentById(stId)
                            ?: if (stUid.isNotBlank()) db.studentDao().getStudentByUid(stUid) else null

                        val stName = doc.getString("studentName")?.takeIf { it.isNotBlank() }
                            ?: studentObj?.fullName ?: "Student ($stId)"
                        val room = doc.getString("roomNumber")?.takeIf { it.isNotBlank() }
                            ?: studentObj?.roomNumber ?: ""
                        val ts = extractTimestamp(doc)

                        StudentFeedbackEntity(
                            feedbackId = id,
                            hostelId = hostelId,
                            studentId = stId,
                            studentUid = stUid,
                            studentName = stName,
                            roomNumber = room,
                            rating = ratingVal,
                            message = msg,
                            createdAt = if (ts > 0L) ts else System.currentTimeMillis(),
                            syncState = "SYNCED",
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    }

                    if (feedbackEntities.isNotEmpty()) {
                        db.studentFeedbackDao().insertFeedbackList(feedbackEntities)
                    }
                }
            }
    }

    fun stopCloudListeners() {
        reportsListener?.remove()
        feedbackListener?.remove()
        reportsListener = null
        feedbackListener = null
        _currentHostelId.value = ""
    }

    suspend fun updateReportStatus(reportId: String, newStatus: String): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = db.supportReportDao().getReportById(reportId)
            ?: return@withContext Result.failure(Exception("Report not found."))
        val hostelId = existing.hostelId.ifBlank { _currentHostelId.value }
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        db.withTransaction {
            db.supportReportDao().updateReportStatus(
                reportId = reportId,
                status = newStatus,
                updatedAt = System.currentTimeMillis(),
                syncState = "PENDING_UPDATE"
            )
            SyncManager.enqueueInTransaction(db, "SUPPORT_REPORT", reportId, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }
}
