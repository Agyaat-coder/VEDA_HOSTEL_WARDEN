package com.devesh.vedahostelwarden.data.repository

import com.devesh.vedahostelwarden.data.model.StudentFeedback
import com.devesh.vedahostelwarden.data.model.SupportReport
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

object FirebaseSupportRepository {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _reports = MutableStateFlow<List<SupportReport>>(emptyList())
    val reports: StateFlow<List<SupportReport>> = _reports.asStateFlow()

    private val _feedbackList = MutableStateFlow<List<StudentFeedback>>(emptyList())
    val feedbackList: StateFlow<List<StudentFeedback>> = _feedbackList.asStateFlow()

    private var reportsListener: ListenerRegistration? = null
    private var feedbackListener: ListenerRegistration? = null
    private var activeHostelId: String? = null

    fun startSupportListeners(hostelId: String) {
        if (hostelId.isBlank() || (activeHostelId == hostelId && reportsListener != null)) return

        stopSupportListeners()
        activeHostelId = hostelId

        // 1. Real-Time Support Reports Listener
        reportsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("supportReports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val list = snapshot.documents.mapNotNull { doc ->
                    val id = doc.id
                    val stId = doc.getString("studentId") ?: ""
                    val stUid = doc.getString("studentUid") ?: ""
                    val cat = doc.getString("category") ?: "General"
                    val desc = doc.getString("description") ?: doc.getString("message") ?: ""
                    val statusStr = doc.getString("status") ?: "OPEN"

                    val studentObj = FirebaseStudentRepository.getStudentById(stId)
                    val stName = studentObj?.fullName ?: doc.getString("studentName") ?: "Student ($stId)"
                    val room = studentObj?.roomNumber ?: doc.getString("roomNumber") ?: ""

                    SupportReport(
                        reportId = id,
                        hostelId = hostelId,
                        studentId = stId,
                        studentUid = stUid,
                        studentName = stName,
                        roomNumber = room,
                        category = cat,
                        description = desc,
                        status = statusStr,
                        createdAt = doc.get("createdAt"),
                        updatedAt = doc.get("updatedAt")
                    )
                }
                _reports.value = list
            }

        // 2. Real-Time Feedback Listener
        feedbackListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("feedback")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val list = snapshot.documents.mapNotNull { doc ->
                    val id = doc.id
                    val stId = doc.getString("studentId") ?: ""
                    val stUid = doc.getString("studentUid") ?: ""
                    val ratingVal = (doc.getLong("rating") ?: 5L).toInt()
                    val msg = doc.getString("message") ?: doc.getString("description") ?: ""

                    val studentObj = FirebaseStudentRepository.getStudentById(stId)
                    val stName = studentObj?.fullName ?: doc.getString("studentName") ?: "Student ($stId)"
                    val room = studentObj?.roomNumber ?: doc.getString("roomNumber") ?: ""

                    StudentFeedback(
                        feedbackId = id,
                        hostelId = hostelId,
                        studentId = stId,
                        studentUid = stUid,
                        studentName = stName,
                        roomNumber = room,
                        rating = ratingVal,
                        message = msg,
                        createdAt = doc.get("createdAt")
                    )
                }
                _feedbackList.value = list
            }
    }

    fun stopSupportListeners() {
        reportsListener?.remove()
        feedbackListener?.remove()
        reportsListener = null
        feedbackListener = null
        activeHostelId = null
        _reports.value = emptyList()
        _feedbackList.value = emptyList()
    }

    suspend fun updateReportStatus(reportId: String, newStatus: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId")
            ?: return Result.failure(Exception("Hostel ID missing."))

        return try {
            val reportRef = firestore.collection("hostels")
                .document(hostelId)
                .collection("supportReports")
                .document(reportId)

            reportRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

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
