package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.AttendanceRecordEntity
import com.devesh.vedahostelwarden.data.local.entity.AttendanceScheduleEntity
import com.devesh.vedahostelwarden.data.model.*
import com.devesh.vedahostelwarden.data.sync.SyncManager
import com.devesh.vedahostelwarden.data.util.AttendanceScheduleValidator
import com.devesh.vedahostelwarden.data.util.SessionResolver
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class LocalFirstAttendanceRepository(private val context: Context) : AttendanceRepository {

    companion object {
        private const val IST_ZONE_ID = "Asia/Kolkata"
        private val VALID_SESSION_ID_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}_(MORNING|EVENING)$")

        private fun formatTimestampIst(raw: Any?): String? {
            val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply {
                timeZone = TimeZone.getTimeZone(IST_ZONE_ID)
            }
            return when (raw) {
                is Timestamp -> sdf.format(raw.toDate())
                is Date -> sdf.format(raw)
                is Long -> sdf.format(Date(raw))
                is String -> raw.takeIf { it.isNotBlank() }
                else -> null
            }
        }

        private fun timestampToMillis(raw: Any?): Long? {
            return when (raw) {
                is Timestamp -> raw.toDate().time
                is Date -> raw.time
                is Long -> raw
                else -> null
            }
        }
    }

    private val db = VedaDatabase.getDatabase(context)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _currentHostelId = MutableStateFlow("")

    val scheduleFlow: StateFlow<AttendanceSchedule?> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(null)
            else db.attendanceScheduleDao().getScheduleFlow(hostelId).map { it?.toDomain() }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    override val schedule: StateFlow<AttendanceSchedule?> = scheduleFlow

    val sessionsFlow: StateFlow<List<AttendanceSession>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.attendanceSessionDao().getSessionsFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val sessions: StateFlow<List<AttendanceSession>> = sessionsFlow

    private val _activeSession = MutableStateFlow<AttendanceSession?>(null)
    override val activeSession: StateFlow<AttendanceSession?> = _activeSession.asStateFlow()

    val recordsFlow: StateFlow<List<AttendanceRecord>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.attendanceRecordDao().getRecordsForHostelFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val currentRecords: StateFlow<List<AttendanceRecord>> = recordsFlow

    private var scheduleListener: ListenerRegistration? = null
    private var recordsListener: ListenerRegistration? = null

    fun setHostelId(hostelId: String) {
        if (hostelId.isBlank() || _currentHostelId.value == hostelId) return
        _currentHostelId.value = hostelId
        startCloudListeners(hostelId)
    }

    private fun startCloudListeners(hostelId: String) {
        if (hostelId.isBlank()) return
        scheduleListener?.remove()
        recordsListener?.remove()

        // 1. Schedule Listener
        scheduleListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("attendanceSchedule")
            .document("config")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                val mStart = snapshot.getString("morningStart") ?: "07:00"
                val mEnd = snapshot.getString("morningEnd") ?: "09:00"
                val eStart = snapshot.getString("eveningStart") ?: "19:00"
                val eEnd = snapshot.getString("eveningEnd") ?: "21:00"
                val configured = snapshot.getBoolean("isConfigured") ?: true
                val updatedBy = snapshot.getString("updatedBy") ?: ""
                val updatedAt = timestampToMillis(snapshot.get("updatedAt")) ?: System.currentTimeMillis()

                scope.launch {
                    val localSchedule = db.attendanceScheduleDao().getSchedule(hostelId)
                    if (localSchedule != null && localSchedule.syncState != "SYNCED") {
                        return@launch
                    }

                    val schedEntity = AttendanceScheduleEntity(
                        hostelId = hostelId,
                        morningStart = mStart,
                        morningEnd = mEnd,
                        eveningStart = eStart,
                        eveningEnd = eEnd,
                        timezone = IST_ZONE_ID,
                        isConfigured = configured,
                        updatedAt = updatedAt,
                        updatedBy = updatedBy,
                        syncState = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )

                    db.attendanceScheduleDao().insertSchedule(schedEntity)
                    recalculateCurrentSessionStatus(schedEntity.toDomain())
                }
            }

        // 2. Attendance Records Listener
        recordsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("attendanceRecords")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val existingLocal = db.attendanceRecordDao().getRecordsForHostel(hostelId).associateBy { it.recordId }
                    val studentCache = db.studentDao().getStudentsForHostel(hostelId).associateBy { it.studentId }
                    val toUpsert = mutableListOf<AttendanceRecordEntity>()

                    for (doc in snapshot.documents) {
                        val recId = doc.id
                        val local = existingLocal[recId]
                        if (local != null && local.syncState != "SYNCED") continue

                        val sessId = doc.getString("sessionId") ?: ""
                        val stId = doc.getString("studentId") ?: ""
                        if (!VALID_SESSION_ID_REGEX.matches(sessId) || stId.isBlank()) continue
                        if (recId != "${sessId}_${stId}") continue

                        val stUid = doc.getString("studentUid")
                        val rawStatus = doc.getString("status")?.trim()?.uppercase(Locale.US) ?: ""
                        val resolvedStatus = when (rawStatus) {
                            "PRESENT" -> "PRESENT"
                            "ABSENT" -> "ABSENT"
                            else -> "NOT_MARKED"
                        }
                        val sessType = (doc.getString("sessionType") ?: sessId.substringAfterLast("_"))
                            .trim().uppercase(Locale.US)
                            .let { if (it == "EVENING") "EVENING" else "MORNING" }

                        // Preserve historical snapshot from Firestore doc; only fall back to roster if missing.
                        val studentObj = studentCache[stId]
                        val stName = doc.getString("studentName")?.takeIf { it.isNotBlank() }
                            ?: local?.studentName?.takeIf { it.isNotBlank() }
                            ?: studentObj?.fullName
                            ?: "Student"
                        val roll = doc.getString("rollNumber")?.takeIf { it.isNotBlank() }
                            ?: local?.rollNumber?.takeIf { it.isNotBlank() }
                            ?: studentObj?.rollNumber
                            ?: ""
                        val room = doc.getString("roomNumber")?.takeIf { it.isNotBlank() }
                            ?: local?.roomNumber?.takeIf { it.isNotBlank() }
                            ?: studentObj?.roomNumber
                            ?: ""

                        val rawMarkedAt = doc.get("markedAt")
                        toUpsert.add(
                            AttendanceRecordEntity(
                                recordId = recId,
                                sessionId = sessId,
                                studentId = stId,
                                studentUid = stUid,
                                studentName = stName,
                                rollNumber = roll,
                                roomNumber = room,
                                hostelId = hostelId,
                                sessionType = sessType,
                                status = resolvedStatus,
                                markedAt = formatTimestampIst(rawMarkedAt),
                                markedAtTimestamp = timestampToMillis(rawMarkedAt) ?: System.currentTimeMillis(),
                                syncState = "SYNCED",
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                    }

                    if (toUpsert.isNotEmpty()) {
                        db.attendanceRecordDao().insertRecords(toUpsert)
                    }
                }
            }
    }

    fun stopCloudListeners() {
        scheduleListener?.remove()
        recordsListener?.remove()
        scheduleListener = null
        recordsListener = null
        _currentHostelId.value = ""
        _activeSession.value = null
    }

    suspend fun saveAttendanceSchedule(
        context: Context,
        morningStart: String,
        morningEnd: String,
        eveningStart: String,
        eveningEnd: String
    ): Result<AttendanceSchedule> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val validation = AttendanceScheduleValidator.validateSchedule(
            morningStart, morningEnd, eveningStart, eveningEnd
        )
        if (validation.isFailure) return@withContext validation.map { AttendanceSchedule() }

        val scheduleObj = AttendanceSchedule(
            hostelId = hostelId,
            morningStart = morningStart.trim(),
            morningEnd = morningEnd.trim(),
            eveningStart = eveningStart.trim(),
            eveningEnd = eveningEnd.trim(),
            timezone = IST_ZONE_ID,
            isConfigured = true,
            updatedBy = auth.currentUser?.uid ?: ""
        )

        db.withTransaction {
            db.attendanceScheduleDao().insertSchedule(scheduleObj.toEntity(syncState = "PENDING_UPDATE"))
            SyncManager.enqueueInTransaction(db, "ATTENDANCE_SCHEDULE", hostelId, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        recalculateCurrentSessionStatus(scheduleObj)

        Result.success(scheduleObj)
    }

    fun recalculateCurrentSessionStatus(schedule: AttendanceSchedule) {
        val istZone = TimeZone.getTimeZone(IST_ZONE_ID)
        val cal = Calendar.getInstance(istZone)
        val currentMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = istZone
        }
        val dateStr = sdf.format(Date())

        val (mInfo, eInfo) = SessionResolver.resolveDailySessions(schedule, dateStr, currentMins)

        scope.launch {
            val hostelName = db.hostelDao().getHostelById(schedule.hostelId)?.name?.takeIf { it.isNotBlank() } ?: "Hostel"

            val mSession = AttendanceSession(
                sessionId = mInfo.sessionId,
                hostelId = schedule.hostelId,
                hostelName = hostelName,
                sessionType = SessionType.MORNING,
                date = dateStr,
                startTime = schedule.morningStart,
                endTime = schedule.morningEnd,
                status = when (mInfo.status) {
                    ResolvedSessionStatus.ACTIVE -> SessionStatus.ACTIVE
                    ResolvedSessionStatus.UPCOMING -> SessionStatus.SCHEDULED
                    ResolvedSessionStatus.CLOSED -> SessionStatus.CLOSED
                },
                createdBy = "Schedule",
                createdAt = dateStr
            )

            val eSession = AttendanceSession(
                sessionId = eInfo.sessionId,
                hostelId = schedule.hostelId,
                hostelName = hostelName,
                sessionType = SessionType.EVENING,
                date = dateStr,
                startTime = schedule.eveningStart,
                endTime = schedule.eveningEnd,
                status = when (eInfo.status) {
                    ResolvedSessionStatus.ACTIVE -> SessionStatus.ACTIVE
                    ResolvedSessionStatus.UPCOMING -> SessionStatus.SCHEDULED
                    ResolvedSessionStatus.CLOSED -> SessionStatus.CLOSED
                },
                createdBy = "Schedule",
                createdAt = dateStr
            )

            db.attendanceSessionDao().insertSessions(listOf(mSession.toEntity(), eSession.toEntity()))
            _activeSession.value = when {
                mSession.status == SessionStatus.ACTIVE -> mSession
                eSession.status == SessionStatus.ACTIVE -> eSession
                else -> null
            }
        }
    }

    override suspend fun createSession(
        sessionType: SessionType,
        date: String,
        startTime: String,
        endTime: String
    ): Result<AttendanceSession> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val sessionId = SessionResolver.generateSessionId(date, sessionType)
        if (!VALID_SESSION_ID_REGEX.matches(sessionId)) {
            return@withContext Result.failure(Exception("Invalid session date format. Use yyyy-MM-dd."))
        }

        val hostelName = db.hostelDao().getHostelById(hostelId)?.name?.takeIf { it.isNotBlank() } ?: "Hostel"
        val newSession = AttendanceSession(
            sessionId = sessionId,
            hostelId = hostelId,
            hostelName = hostelName,
            sessionType = sessionType,
            date = date,
            startTime = startTime,
            endTime = endTime,
            status = SessionStatus.ACTIVE,
            createdBy = auth.currentUser?.uid ?: "Warden",
            createdAt = date
        )

        val students = db.studentDao().getStudentsForHostel(hostelId)
        val existingRecords = db.attendanceRecordDao().getRecordsForSession(hostelId, sessionId).associateBy { it.recordId }

        // Only insert display-only NOT_MARKED rows for students without an existing record.
        // Do NOT enqueue NOT_MARKED placeholders to Firestore SyncQueue.
        val missingPlaceholders = students.mapNotNull { student ->
            val recordId = "${sessionId}_${student.studentId}"
            if (existingRecords.containsKey(recordId)) {
                null
            } else {
                AttendanceRecordEntity(
                    recordId = recordId,
                    sessionId = sessionId,
                    studentId = student.studentId,
                    studentUid = student.studentUid,
                    studentName = student.fullName,
                    rollNumber = student.rollNumber,
                    roomNumber = student.roomNumber,
                    hostelId = hostelId,
                    sessionType = sessionType.name,
                    status = "NOT_MARKED",
                    syncState = "SYNCED"
                )
            }
        }

        db.withTransaction {
            db.attendanceSessionDao().insertSession(newSession.toEntity())
            if (missingPlaceholders.isNotEmpty()) {
                db.attendanceRecordDao().insertRecords(missingPlaceholders)
            }
        }

        _activeSession.value = newSession
        Result.success(newSession)
    }

    override suspend fun updateRecordStatus(recordId: String, status: AttendanceStatus): Result<Unit> = withContext(Dispatchers.IO) {
        if (status != AttendanceStatus.PRESENT && status != AttendanceStatus.ABSENT) {
            return@withContext Result.failure(Exception("Attendance status must be PRESENT or ABSENT."))
        }

        val record = db.attendanceRecordDao().getRecordById(recordId)
            ?: return@withContext Result.failure(Exception("Attendance record not found."))

        if (!VALID_SESSION_ID_REGEX.matches(record.sessionId) || record.recordId != "${record.sessionId}_${record.studentId}") {
            return@withContext Result.failure(Exception("Invalid attendance record identifier."))
        }

        val now = System.currentTimeMillis()
        val timeNow = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(IST_ZONE_ID)
        }.format(Date(now))

        db.withTransaction {
            db.attendanceRecordDao().updateRecordStatus(
                recordId = recordId,
                status = status.name,
                markedAt = timeNow,
                timestamp = now,
                syncState = "PENDING_UPDATE"
            )
            SyncManager.enqueueInTransaction(db, "ATTENDANCE_RECORD", recordId, "UPDATE", record.hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun closeActiveSession(): Result<Unit> = withContext(Dispatchers.IO) {
        val active = _activeSession.value
        if (active != null) {
            val closed = active.copy(status = SessionStatus.CLOSED)
            db.attendanceSessionDao().updateSession(closed.toEntity())
            _activeSession.value = null
        }
        Result.success(Unit)
    }
}
