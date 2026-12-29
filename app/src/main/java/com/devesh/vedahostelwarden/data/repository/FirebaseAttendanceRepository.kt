package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import com.devesh.vedahostelwarden.data.model.AttendanceRecord
import com.devesh.vedahostelwarden.data.model.AttendanceSchedule
import com.devesh.vedahostelwarden.data.model.AttendanceSession
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.data.model.SessionStatus
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.data.util.AttendanceScheduleValidator
import com.devesh.vedahostelwarden.data.util.SessionResolver
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object FirebaseAttendanceRepository : AttendanceRepository {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _schedule = MutableStateFlow<AttendanceSchedule?>(null)
    override val schedule: StateFlow<AttendanceSchedule?> = _schedule.asStateFlow()

    private val _sessions = MutableStateFlow<List<AttendanceSession>>(emptyList())
    override val sessions: StateFlow<List<AttendanceSession>> = _sessions.asStateFlow()

    private val _activeSession = MutableStateFlow<AttendanceSession?>(null)
    override val activeSession: StateFlow<AttendanceSession?> = _activeSession.asStateFlow()

    private val _currentRecords = MutableStateFlow<List<AttendanceRecord>>(emptyList())
    override val currentRecords: StateFlow<List<AttendanceRecord>> = _currentRecords.asStateFlow()

    private var scheduleListener: ListenerRegistration? = null
    private var recordsListener: ListenerRegistration? = null
    private var activeHostelId: String? = null

    fun stopAttendanceListeners() {
        scheduleListener?.remove()
        recordsListener?.remove()
        scheduleListener = null
        recordsListener = null
        activeHostelId = null
        _schedule.value = null
        _sessions.value = emptyList()
        _activeSession.value = null
        _currentRecords.value = emptyList()
    }

    fun startScheduleListener(hostelId: String) {
        if (hostelId.isBlank() || (activeHostelId == hostelId && scheduleListener != null)) return

        scheduleListener?.remove()
        recordsListener?.remove()
        activeHostelId = hostelId

        scheduleListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("attendanceSchedule")
            .document("config")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val mStart = snapshot.getString("morningStart") ?: "07:00"
                val mEnd = snapshot.getString("morningEnd") ?: "09:00"
                val eStart = snapshot.getString("eveningStart") ?: "19:00"
                val eEnd = snapshot.getString("eveningEnd") ?: "21:00"
                val tz = snapshot.getString("timezone") ?: "Asia/Kolkata"
                val configured = snapshot.getBoolean("isConfigured") ?: true

                val sched = AttendanceSchedule(
                    hostelId = hostelId,
                    morningStart = mStart,
                    morningEnd = mEnd,
                    eveningStart = eStart,
                    eveningEnd = eEnd,
                    timezone = tz,
                    isConfigured = configured
                )
                _schedule.value = sched
                recalculateCurrentSessionStatus(sched)
            }

        // Real-Time Attendance Records Listener for Warden Dashboard
        recordsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("attendanceRecords")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val recordList = snapshot.documents.mapNotNull { doc ->
                    val recId = doc.id
                    val sessId = doc.getString("sessionId") ?: ""
                    val stId = doc.getString("studentId") ?: ""
                    val stUid = doc.getString("studentUid")
                    val hId = doc.getString("hostelId") ?: hostelId
                    val statusStr = doc.getString("status") ?: "PRESENT"

                    val docName = doc.getString("studentName") ?: doc.getString("name")
                    val docRoll = doc.getString("rollNumber")
                    val docRoom = doc.getString("roomNumber")
                    val studentObj = FirebaseStudentRepository.getStudentById(stId)
                    val stName = docName?.takeIf { it.isNotBlank() } ?: studentObj?.fullName ?: "Student"
                    val roll = docRoll?.takeIf { it.isNotBlank() } ?: studentObj?.rollNumber ?: ""
                    val room = docRoom?.takeIf { it.isNotBlank() } ?: studentObj?.roomNumber ?: ""
                    val sessTypeStr = doc.getString("sessionType") ?: sessId.substringAfterLast("_", "MORNING")
                    val sessType = try { SessionType.valueOf(sessTypeStr.uppercase(Locale.US)) } catch (_: Exception) { SessionType.MORNING }
                    val parsedStatus = when (statusStr.trim().uppercase(Locale.US)) {
                        "PRESENT" -> AttendanceStatus.PRESENT
                        "ABSENT" -> AttendanceStatus.ABSENT
                        else -> AttendanceStatus.NOT_MARKED
                    }
                    val formattedMarkedAt = when (val raw = doc.get("markedAt")) {
                        is com.google.firebase.Timestamp -> SimpleDateFormat("hh:mm a", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                        }.format(raw.toDate())
                        is String -> raw
                        else -> null
                    }

                    AttendanceRecord(
                        recordId = recId,
                        sessionId = sessId,
                        studentId = stId,
                        studentUid = stUid,
                        studentName = stName,
                        rollNumber = roll,
                        roomNumber = room,
                        hostelId = hId,
                        sessionType = sessType,
                        status = parsedStatus,
                        markedAt = formattedMarkedAt
                    )
                }
                _currentRecords.value = recordList
            }
    }

    suspend fun saveAttendanceSchedule(
        context: Context,
        morningStart: String,
        morningEnd: String,
        eveningStart: String,
        eveningEnd: String
    ): Result<AttendanceSchedule> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val validationResult = AttendanceScheduleValidator.validateSchedule(
            morningStart, morningEnd, eveningStart, eveningEnd
        )
        if (validationResult.isFailure) {
            return validationResult.map { AttendanceSchedule() }
        }

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId")
        if (hostelId.isNullOrBlank()) {
            return Result.failure(Exception("Hostel setup required before configuring attendance schedule."))
        }

        return try {
            val scheduleData = hashMapOf(
                "hostelId" to hostelId,
                "morningStart" to morningStart.trim(),
                "morningEnd" to morningEnd.trim(),
                "eveningStart" to eveningStart.trim(),
                "eveningEnd" to eveningEnd.trim(),
                "timezone" to "Asia/Kolkata",
                "isConfigured" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to user.uid
            )

            firestore.collection("hostels")
                .document(hostelId)
                .collection("attendanceSchedule")
                .document("config")
                .set(scheduleData)
                .await()

            val newSchedule = AttendanceSchedule(
                hostelId = hostelId,
                morningStart = morningStart.trim(),
                morningEnd = morningEnd.trim(),
                eveningStart = eveningStart.trim(),
                eveningEnd = eveningEnd.trim(),
                timezone = "Asia/Kolkata",
                isConfigured = true
            )

            _schedule.value = newSchedule
            startScheduleListener(hostelId)
            recalculateCurrentSessionStatus(newSchedule)

            Result.success(newSchedule)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    fun recalculateCurrentSessionStatus(schedule: AttendanceSchedule) {
        val istZone = TimeZone.getTimeZone("Asia/Kolkata")
        val cal = Calendar.getInstance(istZone)
        val currentMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = istZone
        }
        val dateStr = sdf.format(Date())

        val (mInfo, eInfo) = SessionResolver.resolveDailySessions(schedule, dateStr, currentMins)

        val mSession = AttendanceSession(
            sessionId = mInfo.sessionId,
            hostelId = schedule.hostelId,
            hostelName = "My Hostel",
            sessionType = SessionType.MORNING,
            date = dateStr,
            startTime = schedule.morningStart,
            endTime = schedule.morningEnd,
            status = when (mInfo.status) {
                com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.ACTIVE -> SessionStatus.ACTIVE
                com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.UPCOMING -> SessionStatus.SCHEDULED
                com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.CLOSED -> SessionStatus.CLOSED
            },
            createdBy = "Schedule",
            createdAt = dateStr
        )

        val eSession = AttendanceSession(
            sessionId = eInfo.sessionId,
            hostelId = schedule.hostelId,
            hostelName = "My Hostel",
            sessionType = SessionType.EVENING,
            date = dateStr,
            startTime = schedule.eveningStart,
            endTime = schedule.eveningEnd,
            status = when (eInfo.status) {
                com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.ACTIVE -> SessionStatus.ACTIVE
                com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.UPCOMING -> SessionStatus.SCHEDULED
                com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.CLOSED -> SessionStatus.CLOSED
            },
            createdBy = "Schedule",
            createdAt = dateStr
        )

        _sessions.value = listOf(mSession, eSession)
        _activeSession.value = when {
            mSession.status == SessionStatus.ACTIVE -> mSession
            eSession.status == SessionStatus.ACTIVE -> eSession
            else -> null
        }
    }

    override suspend fun createSession(
        sessionType: SessionType,
        date: String,
        startTime: String,
        endTime: String
    ): Result<AttendanceSession> {
        val currentSched = _schedule.value ?: AttendanceSchedule()
        val mSession = AttendanceSession(
            sessionId = SessionResolver.generateSessionId(date, sessionType),
            hostelId = currentSched.hostelId,
            hostelName = "My Hostel",
            sessionType = sessionType,
            date = date,
            startTime = startTime,
            endTime = endTime,
            status = SessionStatus.ACTIVE,
            createdBy = "Warden",
            createdAt = date
        )
        return Result.success(mSession)
    }

    override suspend fun updateRecordStatus(recordId: String, status: AttendanceStatus): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun closeActiveSession(): Result<Unit> {
        _activeSession.value = null
        return Result.success(Unit)
    }

    private fun mapFirebaseException(e: Exception): String {
        return when (e) {
            is FirebaseNetworkException -> "Network error. Please check your internet connection."
            else -> e.message?.takeIf { !it.contains("com.google.firebase") } ?: "Operation failed. Please try again."
        }
    }
}
