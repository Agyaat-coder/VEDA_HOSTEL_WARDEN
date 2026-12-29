package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.ActivationKeyEntity
import com.devesh.vedahostelwarden.data.local.entity.StudentEntity
import com.devesh.vedahostelwarden.data.model.*
import com.devesh.vedahostelwarden.data.sync.SyncManager
import com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class LocalFirstStudentRepository(private val context: Context) : StudentRepository {

    companion object {
        private val DEACTIVATED_STATUSES = setOf("DEACTIVATED", "DISABLED", "REVOKED", "INACTIVE")

        internal fun resolveActivationState(doc: DocumentSnapshot): Pair<String, Boolean> {
            val isActiveFlag = doc.getBoolean("isActive")
            val deactivatedFlag = doc.getBoolean("deactivated") == true
            val rawActivationStatus = doc.getString("activationStatus")?.trim()?.uppercase() ?: ""
            val rawStatus = doc.getString("status")?.trim()?.uppercase() ?: ""
            val joinedVia = doc.getString("joinedVia")?.trim()?.uppercase() ?: ""
            val docActivated = doc.getBoolean("activated") == true ||
                doc.getBoolean("isActivated") == true ||
                (joinedVia == "HOSTEL_CODE" && rawActivationStatus == "ACTIVATED")

            val isDeactivated = isActiveFlag == false ||
                deactivatedFlag ||
                rawActivationStatus in DEACTIVATED_STATUSES ||
                rawStatus in DEACTIVATED_STATUSES

            return when {
                isDeactivated -> "INACTIVE" to false
                docActivated -> "ACTIVE" to true
                else -> "PENDING_ACTIVATION" to false
            }
        }
    }

    private val db = VedaDatabase.getDatabase(context)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _currentHostelId = MutableStateFlow("")

    val studentsFlow: StateFlow<List<Student>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.studentDao().getStudentsFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val students: StateFlow<List<Student>> = studentsFlow

    private val _isStudentsLoading = MutableStateFlow(false)
    val isStudentsLoading: StateFlow<Boolean> = _isStudentsLoading.asStateFlow()

    private var studentsListener: ListenerRegistration? = null

    fun setHostelId(hostelId: String) {
        if (hostelId.isBlank() || _currentHostelId.value == hostelId) return
        _currentHostelId.value = hostelId
        startCloudListener(hostelId)
    }

    private val _directoryError = MutableStateFlow(false)
    val directoryError: StateFlow<Boolean> = _directoryError.asStateFlow()

    fun retryDirectory() {
        if (!_isStudentsLoading.value) startCloudListener(_currentHostelId.value)
    }

    private fun startCloudListener(hostelId: String) {
        if (hostelId.isBlank()) return
        studentsListener?.remove()
        _directoryError.value = false
        _isStudentsLoading.value = true

        studentsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("students")
            .addSnapshotListener { snapshot, error ->
                if (_currentHostelId.value != hostelId) return@addSnapshotListener
                _directoryError.value = error != null || snapshot == null
                _isStudentsLoading.value = false
                if (error != null || snapshot == null) return@addSnapshotListener

                scope.launch {
                    val existingLocal = db.studentDao().getStudentsForHostel(hostelId).associateBy { it.studentId }
                    val remoteIds = HashSet<String>()
                    val toUpsert = mutableListOf<StudentEntity>()

                    for (doc in snapshot.documents) {
                        val id = doc.id
                        remoteIds.add(id)
                        val local = existingLocal[id]

                        // Do not overwrite un-synced local mutations
                        if (local != null && local.syncState != "SYNCED") {
                            continue
                        }

                        val name = doc.getString("name") ?: doc.getString("fullName") ?: ""
                        val roll = doc.getString("rollNumber") ?: ""
                        val room = doc.getString("roomNumber") ?: ""
                        val fl = doc.getString("floor") ?: ""
                        val ph = doc.getString("phone") ?: ""
                        val em = doc.getString("email") ?: ""
                        val crs = doc.getString("course") ?: "B.Tech"
                        val br = doc.getString("branch") ?: "General"
                        val yr = doc.getString("year") ?: "1st Year"
                        val (resolvedStatus, resolvedActivated) = resolveActivationState(doc)
                        val stUid = doc.getString("studentUid")?.takeIf { it.isNotBlank() }
                        val rawCode = doc.getString("activationCode") ?: ""
                        val fatherName = doc.getString("fatherName") ?: ""
                        val joinedVia = doc.getString("joinedVia") ?: ""
                        val studentHostelCode = doc.getString("hostelCode") ?: ""

                        // Never synthesize fake activation codes; clear local code once activated
                        val code = when {
                            resolvedActivated -> ""
                            rawCode.isNotBlank() -> rawCode
                            else -> local?.activationCode ?: ""
                        }

                        val normRoom = RoomUtils.normalizeRoomNumber(room)
                        val roomId = doc.getString("roomId")?.takeIf { it.isNotBlank() }
                            ?: if (normRoom.isNotBlank()) "ROOM_$normRoom" else ""

                        toUpsert.add(
                            StudentEntity(
                                studentId = id,
                                fullName = name,
                                fatherName = fatherName,
                                rollNumber = roll,
                                email = em,
                                phone = ph,
                                course = crs,
                                branch = br,
                                year = yr,
                                hostelId = hostelId,
                                hostelName = doc.getString("hostelName") ?: local?.hostelName ?: "",
                                hostelCode = studentHostelCode,
                                roomId = roomId,
                                roomNumber = room,
                                floor = fl,
                                activationStatus = resolvedStatus,
                                activationCode = code,
                                joinedVia = joinedVia,
                                studentUid = stUid,
                                activated = resolvedActivated,
                                createdAt = local?.createdAt ?: "",
                                syncState = "SYNCED",
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                    }

                    db.withTransaction {
                        if (toUpsert.isNotEmpty()) {
                            db.studentDao().insertStudents(toUpsert)
                        }
                        // Propagate remote deletions only from authoritative server snapshots
                        if (!snapshot.metadata.isFromCache) {
                            for (local in existingLocal.values) {
                                if (local.syncState == "SYNCED" && local.studentId !in remoteIds) {
                                    db.studentDao().deleteStudent(local.studentId)
                                }
                            }
                        }
                    }

                    // Trigger local system notifications for newly joined/activated students
                    val activatedEntities = toUpsert.filter { it.activated }
                    val newIds = WardenNotificationPreferences.consumeNewIds(
                        context = context,
                        channel = "students",
                        hostelId = hostelId,
                        currentIds = activatedEntities.map { it.studentId }
                    )
                    if (newIds.isNotEmpty()) {
                        val entityById = activatedEntities.associateBy { it.studentId }
                        for (newId in newIds.take(3)) {
                            val st = entityById[newId] ?: continue
                            val name = st.fullName.ifBlank { "A new student" }
                            val message = buildString {
                                append(name)
                                if (st.roomNumber.isNotBlank()) {
                                    append(" joined Room ${st.roomNumber}")
                                } else {
                                    append(" joined your hostel")
                                }
                                if (st.joinedVia.equals("HOSTEL_CODE", ignoreCase = true)) {
                                    append(" via hostel code.")
                                } else {
                                    append(".")
                                }
                            }
                            com.devesh.vedahostelwarden.data.util.WardenNotificationManager.postNotification(
                                context = context,
                                type = WardenNotificationType.NEW_STUDENT_JOINED,
                                title = "New student joined",
                                message = message,
                                notificationId = st.studentId.hashCode(),
                                entityId = st.studentId,
                                hostelId = hostelId
                            )
                        }
                    }
                }
            }
    }

    fun stopCloudListener() {
        studentsListener?.remove()
        studentsListener = null
        _currentHostelId.value = ""
        _isStudentsLoading.value = false
    }

    override fun getStudentById(studentId: String): Student? {
        return students.value.find { it.studentId == studentId }
    }

    private suspend fun generateUniqueKeyPair(reservedHashes: Set<String> = emptySet()): Pair<String, String> {
        repeat(12) {
            val plaintext = ActivationKeyGenerator.generatePlaintextKey()
            val hash = ActivationKeyGenerator.hashKey(plaintext)
            if (hash !in reservedHashes && db.activationKeyDao().getActivationKeyByHash(hash) == null) {
                return plaintext to hash
            }
        }
        throw IllegalStateException("Unable to generate a unique activation key. Please retry.")
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    override suspend fun addStudent(
        fullName: String,
        rollNumber: String,
        email: String,
        phone: String,
        course: String,
        branch: String,
        year: String,
        hostelId: String,
        hostelName: String,
        roomId: String,
        roomNumber: String,
        floor: String
    ): Result<Student> = withContext(Dispatchers.IO) {
        val activeHostel = _currentHostelId.value.ifBlank { hostelId }
        if (activeHostel.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val normalizedRoll = rollNumber.trim().uppercase()
        if (fullName.isBlank() || normalizedRoll.isBlank()) {
            return@withContext Result.failure(Exception("Student name and roll number are required."))
        }

        val existingStudents = db.studentDao().getStudentsForHostel(activeHostel)
        if (existingStudents.any { it.rollNumber.trim().uppercase() == normalizedRoll }) {
            return@withContext Result.failure(Exception("Roll Number '$normalizedRoll' already exists in this hostel."))
        }

        val normRoom = RoomUtils.normalizeRoomNumber(roomNumber)
        val resolvedRoomId = roomId.ifBlank { if (normRoom.isNotBlank()) "ROOM_$normRoom" else "" }
        val targetRoom = if (resolvedRoomId.isNotBlank()) db.roomDao().getRoomById(resolvedRoomId) else null
        if (targetRoom != null) {
            val liveOccupied = existingStudents.count {
                RoomUtils.normalizeRoomNumber(it.roomNumber) == normRoom
            }
            if (liveOccupied >= targetRoom.capacity) {
                return@withContext Result.failure(Exception("Room ${targetRoom.roomNumber} is full (Capacity: ${targetRoom.capacity}). Choose another room."))
            }
        }

        val resolvedHostelName = hostelName.ifBlank {
            db.hostelDao().getHostelById(activeHostel)?.name ?: ""
        }

        val studentId = newId("S")
        val (plaintextKey, keyHash) = try {
            generateUniqueKeyPair()
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        val newStudent = Student(
            studentId = studentId,
            fullName = fullName.trim(),
            rollNumber = normalizedRoll,
            email = email.trim(),
            phone = phone.trim(),
            course = course.trim().ifBlank { "B.Tech" },
            branch = branch.trim().ifBlank { "General" },
            year = year.trim().ifBlank { "1st Year" },
            hostelId = activeHostel,
            hostelName = resolvedHostelName,
            roomId = resolvedRoomId,
            roomNumber = roomNumber.trim(),
            floor = floor.trim(),
            activationStatus = ActivationStatus.PENDING_ACTIVATION,
            activationCode = plaintextKey,
            activated = false
        )

        val studentEntity = newStudent.toEntity(syncState = "PENDING_INSERT")
        val keyEntity = ActivationKeyEntity(
            keyId = "KEY_$studentId",
            studentId = studentId,
            hostelId = activeHostel,
            studentName = fullName.trim(),
            rollNumber = normalizedRoll,
            roomNumber = roomNumber.trim(),
            floor = floor.trim(),
            plaintextKey = plaintextKey,
            keyHash = keyHash,
            isUsed = false,
            createdAt = System.currentTimeMillis(),
            syncState = "PENDING_INSERT"
        )

        db.withTransaction {
            db.studentDao().insertStudent(studentEntity)
            db.activationKeyDao().insertActivationKey(keyEntity)

            if (targetRoom != null) {
                db.roomDao().updateRoom(targetRoom.copy(occupied = targetRoom.occupied + 1))
            }

            SyncManager.enqueueInTransaction(db, "STUDENT", studentId, "INSERT", activeHostel)
            SyncManager.enqueueInTransaction(db, "ACTIVATION_KEY", studentId, "INSERT", activeHostel)
        }
        SyncManager.triggerOneTimeSync(context)

        Result.success(newStudent)
    }

    override suspend fun updateStudent(student: Student): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = db.studentDao().getStudentById(student.studentId)
        val preserved = if (existing != null) {
            student.toEntity(syncState = "PENDING_UPDATE").copy(
                // Never overwrite server-managed activation/join fields via ordinary profile update
                activated = existing.activated,
                activationStatus = existing.activationStatus,
                studentUid = existing.studentUid,
                activationCode = existing.activationCode,
                joinedVia = existing.joinedVia,
                hostelCode = existing.hostelCode,
                createdAt = existing.createdAt
            )
        } else {
            student.toEntity(syncState = "PENDING_UPDATE")
        }

        db.withTransaction {
            db.studentDao().updateStudent(preserved)
            SyncManager.enqueueInTransaction(db, "STUDENT", student.studentId, "UPDATE", preserved.hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun assignStudentToRoom(studentId: String, roomNumber: String, floor: String): Result<Unit> = withContext(Dispatchers.IO) {
        val student = db.studentDao().getStudentById(studentId)
            ?: return@withContext Result.failure(Exception("Student not found."))

        val norm = RoomUtils.normalizeRoomNumber(roomNumber)
        val formatted = RoomUtils.formatRoomNumber(roomNumber)

        val targetRoom = db.roomDao().getRoomById("ROOM_$norm")
        if (targetRoom != null) {
            val currentOccupants = db.studentDao().getStudentsForHostel(student.hostelId).count {
                RoomUtils.normalizeRoomNumber(it.roomNumber) == norm && it.studentId != studentId
            }
            if (currentOccupants >= targetRoom.capacity) {
                return@withContext Result.failure(Exception("Room '${targetRoom.roomNumber}' is full (Capacity: ${targetRoom.capacity})."))
            }
        }

        val updated = student.copy(
            roomNumber = formatted,
            floor = floor.trim(),
            roomId = "ROOM_$norm",
            syncState = "PENDING_UPDATE"
        )

        db.withTransaction {
            db.studentDao().updateStudent(updated)
            SyncManager.enqueueInTransaction(db, "STUDENT", studentId, "UPDATE", student.hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun moveStudent(studentId: String, newRoomNumber: String, newFloor: String): Result<Unit> {
        return assignStudentToRoom(studentId, newRoomNumber, newFloor)
    }

    override suspend fun removeStudentFromRoom(studentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val student = db.studentDao().getStudentById(studentId)
            ?: return@withContext Result.failure(Exception("Student not found."))

        val updated = student.copy(
            roomNumber = "",
            floor = "",
            roomId = "",
            syncState = "PENDING_UPDATE"
        )

        db.withTransaction {
            db.studentDao().updateStudent(updated)
            SyncManager.enqueueInTransaction(db, "STUDENT", studentId, "UPDATE", student.hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    suspend fun setStudentActiveStatus(studentId: String, active: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val student = db.studentDao().getStudentById(studentId)
            ?: return@withContext Result.failure(Exception("Student not found."))

        val newStatus = if (active) {
            if (!student.studentUid.isNullOrBlank()) "ACTIVE" else "PENDING_ACTIVATION"
        } else {
            "INACTIVE"
        }
        val newActivated = active && !student.studentUid.isNullOrBlank()
        val op = if (active) "REACTIVATE" else "DEACTIVATE"

        val updated = student.copy(
            activationStatus = newStatus,
            activated = newActivated,
            syncState = "PENDING_$op"
        )

        db.withTransaction {
            db.studentDao().updateStudent(updated)
            SyncManager.enqueueInTransaction(db, "STUDENT", studentId, op, student.hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun generateActivationCode(studentId: String): String {
        return db.studentDao().getStudentById(studentId)?.activationCode ?: ""
    }

    override suspend fun simulateStudentActivation(studentId: String): Result<Unit> {
        return Result.failure(Exception("Student activation can only be completed through the Student app."))
    }
}
