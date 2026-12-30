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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val todayDisplay = MutableStateFlow(todayKey())
    private val selectedHistoryDay = MutableStateFlow("")
    val recordsFlow: StateFlow<List<AttendanceRecord>> = combine(
        _currentHostelId, todayDisplay, selectedHistoryDay
    ) { hostel, today, history -> Triple(hostel, today, history) }
        .flatMapLatest { (hostelId, today, history) ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.attendanceRecordDao().getVisibleRecordsFlow(hostelId, today, history)
                .map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val currentRecords: StateFlow<List<AttendanceRecord>> = recordsFlow

    private var scheduleListener: ListenerRegistration? = null
    private var recordsListener: ListenerRegistration? = null
    private var rolloverJob: Job? = null
    private var liveDate = ""
    private val recordsMutex = Mutex()
    private val verifiedDays = mutableMapOf<String, Long>()
    private val _liveRecordsReady = MutableStateFlow(false)
    val liveRecordsReady = _liveRecordsReady.asStateFlow()

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone(IST_ZONE_ID)
    }.format(Date())

    private fun attendanceRange(hostelId: String, prefix: String) =
        firestore.collection("hostels").document(hostelId).collection("attendanceRecords")
            .whereGreaterThanOrEqualTo("sessionId", prefix)
            .whereLessThan("sessionId", prefix + "\uf8ff")
            .orderBy("sessionId")

    fun setHostelId(hostelId: String) {
        if (hostelId.isBlank() || _currentHostelId.value == hostelId) return
        _currentHostelId.value = hostelId
        selectedHistoryDay.value = ""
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

        // Live attendance is bounded to the current IST date.
        rolloverJob?.cancel()
        startCurrentDayListener(hostelId, todayKey())
        rolloverJob = scope.launch {
            while (_currentHostelId.value == hostelId) {
                delay(60_000L)
                val today = todayKey()
                if (liveDate != today) {
                    startCurrentDayListener(hostelId, today)
                    db.attendanceScheduleDao().getSchedule(hostelId)?.let {
                        recalculateCurrentSessionStatus(it.toDomain())
                    }
                }
            }
        }
    }

    private fun startCurrentDayListener(hostelId: String, date: String) {
        recordsListener?.remove()
        liveDate = date
        todayDisplay.value = date
        _liveRecordsReady.value = false
        recordsListener = attendanceRange(hostelId, date).addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null || snapshot == null || _currentHostelId.value != hostelId || liveDate != date) {
                if (_currentHostelId.value == hostelId && liveDate == date) _liveRecordsReady.value = false
                return@addSnapshotListener
            }
            // Reconcile the bounded day against the server, preserving queued local changes.
            scope.launch(Dispatchers.Main.immediate) {
                recordsMutex.withLock {
                    if (_currentHostelId.value != hostelId || liveDate != date) return@withLock
                    val initialServer = !_liveRecordsReady.value && !snapshot.metadata.isFromCache
                    if (initialServer || snapshot.metadata.isFromCache) {
                        mergeRecords(hostelId, date, snapshot.documents, initialServer)
                    } else {
                        val changes = snapshot.documentChanges
                        val upserts = changes.filter { it.type != com.google.firebase.firestore.DocumentChange.Type.REMOVED }
                            .map { it.document }
                        val removedIds = changes.filter { it.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED }
                            .map { it.document.id }
                        if (upserts.isNotEmpty()) mergeRecords(hostelId, date, upserts, false)
                        if (removedIds.isNotEmpty()) db.withTransaction {
                            val removed = removedIds.mapNotNull { db.attendanceRecordDao().getRecordById(it) }
                                .filter { it.hostelId == hostelId && it.syncState == "SYNCED" && it.status != "NOT_MARKED" }
                            if (removed.isNotEmpty()) db.attendanceRecordDao().deleteRecords(removed)
                        }
                    }
                    _liveRecordsReady.value = !snapshot.metadata.isFromCache
                }
            }
        }
    }

    private suspend fun mergeRecords(
        hostelId: String, prefix: String, documents: List<DocumentSnapshot>, authoritative: Boolean
    ) {
        db.withTransaction {
            val existingLocal = if (authoritative) {
                db.attendanceRecordDao().getRecordsByDate(hostelId, prefix).associateBy { it.recordId }
            } else {
                documents.map { it.id }.distinct().chunked(400).flatMap { ids ->
                    db.attendanceRecordDao().getRecordsByIds(hostelId, ids)
                }.associateBy { it.recordId }
            }
            // Never scan the entire hostel roster on every streamed attendance change.
            // Batch the affected IDs, below SQLite's conservative bind-parameter limit.
            val studentCache = documents.mapNotNull { it.getString("studentId") }
                .filter { it.isNotBlank() }.distinct().chunked(400).flatMap { ids ->
                    db.studentDao().getStudentsByIds(hostelId, ids)
                }.associateBy { it.studentId }
            val toUpsert = mutableListOf<AttendanceRecordEntity>()

        for (doc in documents) {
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
                    markedAtTimestamp = timestampToMillis(rawMarkedAt) ?: local?.markedAtTimestamp,
                    syncState = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
        }

            if (authoritative) {
                val serverIds = documents.mapTo(hashSetOf()) { it.id }
                val removed = existingLocal.values.filter {
                    it.syncState == "SYNCED" && it.status != "NOT_MARKED" && it.recordId !in serverIds
                }
                if (removed.isNotEmpty()) db.attendanceRecordDao().deleteRecords(removed)
            }
            val changed = toUpsert.filter { record ->
                val old = existingLocal[record.recordId]
                old == null || old.copy(lastSyncedAt = record.lastSyncedAt) != record
            }
            if (changed.isNotEmpty()) db.attendanceRecordDao().insertRecords(changed)
        }
    }

    // Explicit historical queries are date-scoped and paged. Never produce a register from
    // a partial cloud result; preserve pending local changes during merge.
    suspend fun loadHistory(prefix: String, reuseRecent: Boolean = false): List<AttendanceRecord> = withContext(Dispatchers.IO) {
        require(Regex("^\\d{4}-\\d{2}(-\\d{2})?$").matches(prefix)) { "Choose a valid date or month." }
        val hostelId = _currentHostelId.value
        check(hostelId.isNotBlank()) { "Hostel not selected." }
        if (prefix.length == 10) selectedHistoryDay.value = prefix
        recordsMutex.withLock {
            if (reuseRecent && prefix.length == 10 &&
                (prefix == liveDate && recordsListener != null ||
                    System.currentTimeMillis() - (verifiedDays["$hostelId/$prefix"] ?: 0L) < 60_000L)) {
                return@withLock db.attendanceRecordDao().getRecordsByDate(hostelId, prefix).map { it.toDomain() }
            }
            val collected = mutableListOf<DocumentSnapshot>()
            val query = attendanceRange(hostelId, prefix).limit(500)
            var cursor: DocumentSnapshot? = null
            do {
                val page = (cursor?.let { query.startAfter(it) } ?: query).get(Source.SERVER).await()
                check(_currentHostelId.value == hostelId) { "Hostel changed during attendance loading." }
                collected.addAll(page.documents)
                cursor = page.documents.lastOrNull()
            } while (page.size() == 500)
            mergeRecords(hostelId, prefix, collected, true)
            if (prefix.length == 10) verifiedDays["$hostelId/$prefix"] = System.currentTimeMillis()
            db.attendanceRecordDao().getRecordsByDate(hostelId, prefix).map { it.toDomain() }
        }
    }

    fun stopCloudListeners() {
        scheduleListener?.remove()
        recordsListener?.remove()
        scheduleListener = null
        recordsListener = null
        rolloverJob?.cancel()
        rolloverJob = null
        liveDate = ""
        _liveRecordsReady.value = false
        _currentHostelId.value = ""
        selectedHistoryDay.value = ""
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
