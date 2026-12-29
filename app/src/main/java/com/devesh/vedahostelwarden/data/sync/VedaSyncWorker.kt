package com.devesh.vedahostelwarden.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.SyncQueueEntity
import com.devesh.vedahostelwarden.data.util.AttendanceScheduleValidator
import com.devesh.vedahostelwarden.data.util.HostelCodeGenerator
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

class VedaSyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val db = VedaDatabase.getDatabase(context)
    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    companion object {
        private const val TAG = "VedaSyncWorker"
        const val MAX_RETRIES = 5
        private const val MAX_DRAIN_PASSES = 5

        private val VALID_SESSION_ID_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}_(MORNING|EVENING)$")
        private val CANONICAL_DAYS = setOf(
            "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"
        )
    }

    private sealed class SyncOutcome {
        object Success : SyncOutcome()
        data class RetryableFailure(val reason: String) : SyncOutcome()
        data class PermanentFailure(val reason: String) : SyncOutcome()
    }

    override suspend fun doWork(): Result {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Log.d(TAG, "SYNC: Skipped sync because user is not authenticated in Firebase.")
            return Result.success()
        }
        if (currentUser.isAnonymous) {
            Log.w(TAG, "SYNC: Skipped sync for anonymous user.")
            return Result.success()
        }

        val failedIdsThisRun = HashSet<Long>()
        var hasRetryableFailure = false
        var pass = 0

        while (pass < MAX_DRAIN_PASSES) {
            pass++
            val pendingItems = db.syncQueueDao().getPendingSyncItems()
                .filter { it.retryCount < MAX_RETRIES && it.queueId !in failedIdsThisRun }
                .sortedBy { if (it.entityType == "HOSTEL") 0 else 1 }

            if (pendingItems.isEmpty()) {
                if (pass == 1) {
                    Log.d(TAG, "SYNC: No eligible pending items in queue.")
                }
                break
            }

            Log.d(TAG, "SYNC: Pass $pass processing ${pendingItems.size} pending queue items...")

            for (item in pendingItems) {
                val outcome = try {
                    processSyncItem(item)
                } catch (e: Exception) {
                    classifyException(e, "Error processing ${item.entityType}:${item.entityId}")
                }

                when (outcome) {
                    is SyncOutcome.Success -> {
                        db.syncQueueDao().deleteSyncItem(item.queueId)
                        Log.d(TAG, "SYNC: Synced and removed queue item #${item.queueId} (${item.entityType}:${item.entityId})")
                    }
                    is SyncOutcome.RetryableFailure -> {
                        hasRetryableFailure = true
                        failedIdsThisRun.add(item.queueId)
                        db.syncQueueDao().incrementRetryCount(item.queueId, outcome.reason)
                        Log.w(TAG, "SYNC: Retryable failure #${item.queueId} (${item.entityType}:${item.entityId}): ${outcome.reason}")
                    }
                    is SyncOutcome.PermanentFailure -> {
                        failedIdsThisRun.add(item.queueId)
                        // Push retryCount to MAX_RETRIES so it stays visible for diagnostics without infinite retries
                        repeat((MAX_RETRIES - item.retryCount).coerceAtLeast(1)) {
                            db.syncQueueDao().incrementRetryCount(item.queueId, "PERMANENT: ${outcome.reason}")
                        }
                        Log.e(TAG, "SYNC: Permanent failure #${item.queueId} (${item.entityType}:${item.entityId}): ${outcome.reason}")
                    }
                }
            }
        }

        return if (hasRetryableFailure) Result.retry() else Result.success()
    }

    private fun classifyException(e: Exception, prefix: String): SyncOutcome {
        val message = e.message ?: e::class.java.simpleName
        return if (e is FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> {
                    SyncOutcome.PermanentFailure("$prefix (${e.code}): $message")
                }
                else -> SyncOutcome.RetryableFailure("$prefix (${e.code}): $message")
            }
        } else {
            SyncOutcome.RetryableFailure("$prefix: $message")
        }
    }

    private suspend fun processSyncItem(item: SyncQueueEntity): SyncOutcome {
        val hostelId = item.payloadJson.ifBlank {
            val warden = auth.currentUser?.let { db.wardenDao().getWardenById(it.uid) }
            warden?.hostelId ?: ""
        }

        // Safeguard against recreating data for deleted/reset cloud hostels.
        // Only discard when the server definitively confirms the hostel document does not exist.
        if (item.entityType != "HOSTEL" && hostelId.isNotBlank()) {
            try {
                val hostelSnap = firestore.collection("hostels").document(hostelId).get().await()
                if (!hostelSnap.exists() && !hostelSnap.metadata.isFromCache) {
                    Log.w(TAG, "SYNC: Hostel $hostelId definitively does not exist in Firestore. Discarding stale queue item #${item.queueId} (${item.entityType}:${item.entityId})")
                    return SyncOutcome.Success
                }
            } catch (e: Exception) {
                Log.d(TAG, "SYNC: Hostel existence check deferred (offline/transient) for $hostelId: ${e.message}")
            }
        }

        return when (item.entityType) {
            "STUDENT" -> syncStudent(item, hostelId)
            "ACTIVATION_KEY" -> syncActivationKey(item, hostelId)
            "ATTENDANCE_RECORD" -> syncAttendanceRecord(item, hostelId)
            "ATTENDANCE_SCHEDULE" -> syncAttendanceSchedule(item, hostelId)
            "ROOM" -> syncRoom(item, hostelId)
            "HOSTEL" -> syncHostel(item, hostelId)
            "NOTICE" -> syncNotice(item, hostelId)
            "MESS_MENU" -> syncMessMenu(item, hostelId)
            "CONTACT" -> syncContact(item, hostelId)
            "SUPPORT_REPORT" -> syncSupportReport(item, hostelId)
            else -> SyncOutcome.PermanentFailure("Unknown entityType: ${item.entityType}")
        }
    }

    private suspend fun syncStudent(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val student = db.studentDao().getStudentById(item.entityId)
        val hostelId = student?.hostelId?.ifBlank { defaultHostelId } ?: defaultHostelId
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for student ${item.entityId}")

        val studentRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("students")
            .document(item.entityId)

        return try {
            val normalizedRoomId = if (student != null && student.roomNumber.isNotBlank()) {
                student.roomId.ifBlank { "ROOM_${RoomUtils.normalizeRoomNumber(student.roomNumber)}" }
            } else {
                ""
            }

            when (item.operation) {
                "DELETE" -> {
                    studentRef.delete().await()
                    return SyncOutcome.Success
                }
                "DEACTIVATE" -> {
                    if (student == null) return SyncOutcome.Success
                    studentRef.update(
                        mapOf(
                            "isActive" to false,
                            "deactivated" to true,
                            "activationStatus" to "DEACTIVATED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                "REACTIVATE" -> {
                    if (student == null) return SyncOutcome.Success
                    var resolvedUid: String? = null
                    firestore.runTransaction { tx ->
                        val snap = tx.get(studentRef)
                        if (!snap.exists()) {
                            throw FirebaseFirestoreException(
                                "Student document not found for reactivation",
                                FirebaseFirestoreException.Code.NOT_FOUND
                            )
                        }
                        val existingUid = snap.getString("studentUid")?.takeIf { it.isNotBlank() }
                        resolvedUid = existingUid
                        val updates = if (existingUid != null) {
                            mapOf(
                                "isActive" to true,
                                "deactivated" to false,
                                "activationStatus" to "ACTIVATED",
                                "activated" to true,
                                "isActivated" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        } else {
                            mapOf(
                                "isActive" to true,
                                "deactivated" to false,
                                "activationStatus" to "PENDING_ACTIVATION",
                                "activated" to false,
                                "isActivated" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        tx.update(studentRef, updates)
                    }.await()
                    val refreshed = student.copy(
                        activationStatus = if (resolvedUid != null) "ACTIVE" else "PENDING_ACTIVATION",
                        activated = resolvedUid != null,
                        studentUid = resolvedUid,
                        syncState = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    db.studentDao().insertStudent(refreshed)
                    return SyncOutcome.Success
                }
                "INSERT" -> {
                    if (student == null) return SyncOutcome.Success
                    firestore.runTransaction { tx ->
                        val snap = tx.get(studentRef)
                        if (!snap.exists()) {
                            // Never write plaintext activationCode to Firestore.
                            val data = hashMapOf<String, Any?>(
                                "studentId" to student.studentId,
                                "name" to student.fullName,
                                "fullName" to student.fullName,
                                "rollNumber" to student.rollNumber,
                                "roomId" to normalizedRoomId,
                                "roomNumber" to student.roomNumber,
                                "floor" to student.floor,
                                "phone" to student.phone,
                                "email" to student.email,
                                "course" to student.course,
                                "year" to student.year,
                                "branch" to student.branch,
                                "hostelId" to hostelId,
                                "activated" to false,
                                "isActivated" to false,
                                "isActive" to true,
                                "deactivated" to false,
                                "activationStatus" to "PENDING_ACTIVATION",
                                "studentUid" to null,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            tx.set(studentRef, data)
                        } else {
                            // Retry safety: document already exists; only update non-activation roster fields.
                            tx.update(
                                studentRef,
                                mapOf(
                                    "name" to student.fullName,
                                    "fullName" to student.fullName,
                                    "rollNumber" to student.rollNumber,
                                    "roomId" to normalizedRoomId,
                                    "roomNumber" to student.roomNumber,
                                    "floor" to student.floor,
                                    "phone" to student.phone,
                                    "email" to student.email,
                                    "course" to student.course,
                                    "year" to student.year,
                                    "branch" to student.branch,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }.await()
                }
                else -> { // UPDATE: roster & room fields ONLY; NEVER overwrite server-managed activation fields
                    if (student == null) return SyncOutcome.Success
                    studentRef.update(
                        mapOf(
                            "name" to student.fullName,
                            "fullName" to student.fullName,
                            "rollNumber" to student.rollNumber,
                            "roomId" to normalizedRoomId,
                            "roomNumber" to student.roomNumber,
                            "floor" to student.floor,
                            "phone" to student.phone,
                            "email" to student.email,
                            "course" to student.course,
                            "year" to student.year,
                            "branch" to student.branch,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            db.studentDao().insertStudent(
                student.copy(
                    syncState = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing student ${item.entityId}")
        }
    }

    private suspend fun syncActivationKey(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val key = db.activationKeyDao().getActivationKeyById(item.entityId)
            ?: db.activationKeyDao().getActivationKeyByStudent(item.entityId)
            ?: return SyncOutcome.Success

        val hostelId = key.hostelId.ifBlank { defaultHostelId }
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for activation key ${key.keyId}")

        val keyRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("activationKeys")
            .document(key.keyId)

        return try {
            var remoteUsed = false
            var remoteUsedAtMillis: Long? = null

            firestore.runTransaction { tx ->
                val snap = tx.get(keyRef)
                if (snap.exists()) {
                    // Never reopen or overwrite an existing activation key document.
                    val used = snap.getBoolean("used") == true ||
                        snap.getBoolean("isUsed") == true ||
                        snap.get("usedAt") != null
                    remoteUsed = used
                    remoteUsedAtMillis = when (val usedAt = snap.get("usedAt")) {
                        is Timestamp -> usedAt.toDate().time
                        is Long -> usedAt
                        else -> null
                    }
                } else {
                    // Never write plaintext activationCode to Firestore.
                    val data = hashMapOf<String, Any?>(
                        "keyId" to key.keyId,
                        "studentId" to key.studentId,
                        "hostelId" to hostelId,
                        "keyHash" to key.keyHash,
                        "used" to false,
                        "isUsed" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "usedAt" to null
                    )
                    tx.set(keyRef, data)
                }
            }.await()

            db.activationKeyDao().insertActivationKey(
                key.copy(
                    isUsed = key.isUsed || remoteUsed,
                    usedAt = remoteUsedAtMillis ?: key.usedAt,
                    syncState = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing activation key ${key.keyId}")
        }
    }

    private suspend fun syncAttendanceRecord(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val record = db.attendanceRecordDao().getRecordById(item.entityId) ?: return SyncOutcome.Success
        val hostelId = record.hostelId.ifBlank { defaultHostelId }
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for attendance record ${record.recordId}")

        // Display-only placeholder records must never be synced to Firestore.
        if (record.status != "PRESENT" && record.status != "ABSENT") {
            return SyncOutcome.Success
        }

        if (!VALID_SESSION_ID_REGEX.matches(record.sessionId)) {
            return SyncOutcome.PermanentFailure("Invalid sessionId format: ${record.sessionId}")
        }

        val expectedRecordId = "${record.sessionId}_${record.studentId}"
        if (record.recordId != expectedRecordId) {
            return SyncOutcome.PermanentFailure("Non-deterministic attendance recordId: ${record.recordId}")
        }

        val sessionType = record.sessionId.substringAfterLast("_")
        val recordRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("attendanceRecords")
            .document(record.recordId)

        return try {
            firestore.runTransaction { tx ->
                val snap = tx.get(recordRef)
                val existingStatus = snap.getString("status")
                val data = hashMapOf<String, Any?>(
                    "recordId" to record.recordId,
                    "sessionId" to record.sessionId,
                    "studentId" to record.studentId,
                    "studentUid" to record.studentUid,
                    "studentName" to record.studentName,
                    "rollNumber" to record.rollNumber,
                    "roomNumber" to record.roomNumber,
                    "hostelId" to hostelId,
                    "sessionType" to sessionType,
                    "status" to record.status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!snap.exists() || existingStatus != record.status) {
                    data["markedAt"] = FieldValue.serverTimestamp()
                }
                tx.set(recordRef, data, SetOptions.merge())
            }.await()

            db.attendanceRecordDao().insertRecord(
                record.copy(
                    sessionType = sessionType,
                    syncState = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing attendance record ${record.recordId}")
        }
    }

    private suspend fun syncAttendanceSchedule(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val schedule = db.attendanceScheduleDao().getSchedule(item.entityId) ?: return SyncOutcome.Success
        val hostelId = schedule.hostelId.ifBlank { defaultHostelId }
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for schedule")

        val validation = AttendanceScheduleValidator.validateSchedule(
            schedule.morningStart, schedule.morningEnd, schedule.eveningStart, schedule.eveningEnd
        )
        if (validation.isFailure) {
            return SyncOutcome.PermanentFailure("Invalid attendance schedule: ${validation.exceptionOrNull()?.message}")
        }

        val schedRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("attendanceSchedule")
            .document("config")

        return try {
            val data = hashMapOf<String, Any?>(
                "hostelId" to hostelId,
                "morningStart" to schedule.morningStart,
                "morningEnd" to schedule.morningEnd,
                "eveningStart" to schedule.eveningStart,
                "eveningEnd" to schedule.eveningEnd,
                "timezone" to "Asia/Kolkata",
                "isConfigured" to schedule.isConfigured,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to schedule.updatedBy.ifBlank { auth.currentUser?.uid ?: "" }
            )
            schedRef.set(data, SetOptions.merge()).await()
            db.attendanceScheduleDao().insertSchedule(
                schedule.copy(
                    timezone = "Asia/Kolkata",
                    syncState = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing attendance schedule for hostel $hostelId")
        }
    }

    private suspend fun syncRoom(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val room = db.roomDao().getRoomById(item.entityId)
        val hostelId = room?.hostelId?.ifBlank { defaultHostelId } ?: defaultHostelId
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for room ${item.entityId}")

        val roomRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("rooms")
            .document(item.entityId)

        return try {
            if (item.operation == "DELETE" || room == null) {
                roomRef.delete().await()
            } else {
                val data = hashMapOf<String, Any?>(
                    "roomId" to room.roomId,
                    "hostelId" to hostelId,
                    "roomNumber" to room.roomNumber,
                    "normalizedRoomNumber" to room.normalizedRoomNumber,
                    "floor" to room.floor,
                    "capacity" to room.capacity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.operation == "INSERT") {
                    data["createdAt"] = FieldValue.serverTimestamp()
                }
                roomRef.set(data, SetOptions.merge()).await()
                db.roomDao().insertRoom(room.copy(syncState = "SYNCED", lastSyncedAt = System.currentTimeMillis()))
            }
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing room ${item.entityId}")
        }
    }

    private suspend fun syncHostel(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val hostel = db.hostelDao().getHostelById(item.entityId) ?: return SyncOutcome.Success
        val hostelId = hostel.hostelId.ifBlank { defaultHostelId }
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for hostel sync")

        val currentUid = auth.currentUser?.uid ?: return SyncOutcome.RetryableFailure("Not authenticated")
        val hostelRef = firestore.collection("hostels").document(hostelId)

        return try {
            var targetHostelId = hostelId
            var targetHostelRef = hostelRef
            var resolvedHostelCode = HostelCodeGenerator.normalize(hostel.hostelCode)
            if (item.operation == "INSERT") {
                val ownerUid = hostel.wardenId.ifBlank { currentUid }
                val wardenRef = firestore.collection("wardens").document(ownerUid)
                if (resolvedHostelCode.isBlank()) {
                    resolvedHostelCode = HostelCodeGenerator.generate(hostel.name)
                }

                // Do NOT call tx.get(hostelRef) before creation: firestore.rules denies GET on
                // non-existent hostel docs because isHostelWarden(hostelId) checks exists(hostel).
                // Use the rule-allowed list query (whereEqualTo("createdBy", ownerUid)) instead.
                val existingQuery = firestore.collection("hostels")
                    .whereEqualTo("createdBy", ownerUid)
                    .limit(1)
                    .get(Source.SERVER)
                    .await()

                val batch = firestore.batch()
                if (existingQuery.isEmpty) {
                    val createData = hashMapOf<String, Any?>(
                        "hostelId" to targetHostelId,
                        "name" to hostel.name,
                        "location" to hostel.location,
                        "address" to hostel.address,
                        "city" to hostel.city,
                        "state" to hostel.state,
                        "pinCode" to hostel.pinCode,
                        "description" to hostel.description,
                        "createdBy" to ownerUid,
                        "wardenId" to ownerUid,
                        "wardenName" to hostel.wardenName,
                        "hostelCode" to resolvedHostelCode,
                        "totalFloors" to hostel.totalFloors,
                        "totalRooms" to hostel.totalRooms,
                        "totalStudents" to hostel.totalStudents,
                        "occupancyPercentage" to hostel.occupancyPercentage,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "isActive" to hostel.isActive
                    )
                    batch.set(targetHostelRef, createData)
                } else {
                    // Retry safety: reuse existing owned hostel and preserve immutable ownership fields
                    val snap = existingQuery.documents[0]
                    targetHostelId = snap.id
                    targetHostelRef = firestore.collection("hostels").document(targetHostelId)
                    val existingCode = snap.getString("hostelCode")?.trim()?.uppercase().orEmpty()
                    if (existingCode.isNotBlank()) {
                        resolvedHostelCode = existingCode
                    }
                    val updateData = hashMapOf<String, Any?>(
                        "name" to hostel.name,
                        "location" to hostel.location,
                        "address" to hostel.address,
                        "city" to hostel.city,
                        "state" to hostel.state,
                        "pinCode" to hostel.pinCode,
                        "description" to hostel.description,
                        "wardenName" to hostel.wardenName,
                        "totalFloors" to hostel.totalFloors,
                        "totalRooms" to hostel.totalRooms,
                        "totalStudents" to hostel.totalStudents,
                        "occupancyPercentage" to hostel.occupancyPercentage,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "isActive" to hostel.isActive
                    )
                    if (resolvedHostelCode.isNotBlank() && existingCode.isBlank()) {
                        updateData["hostelCode"] = resolvedHostelCode
                    }
                    batch.update(targetHostelRef, updateData)
                }
                batch.update(
                    wardenRef,
                    mapOf(
                        "hostelId" to targetHostelId,
                        "hostelName" to hostel.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()

                // Ensure hostelCodes/{CODE} exists AFTER hostel creation so isHostelWarden passes
                if (resolvedHostelCode.isNotBlank()) {
                    var candidate = resolvedHostelCode
                    var registered = false
                    repeat(5) {
                        if (registered) return@repeat
                        val codeRef = firestore.collection("hostelCodes").document(candidate)
                        val codeSnap = codeRef.get().await()
                        if (!codeSnap.exists()) {
                            codeRef.set(
                                hashMapOf<String, Any>(
                                    "code" to candidate,
                                    "hostelId" to targetHostelId,
                                    "hostelName" to hostel.name,
                                    "wardenName" to hostel.wardenName,
                                    "isActive" to true,
                                    "createdBy" to ownerUid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            if (candidate != resolvedHostelCode) {
                                targetHostelRef.update("hostelCode", candidate).await()
                            }
                            resolvedHostelCode = candidate
                            registered = true
                        } else if (codeSnap.getString("hostelId") == targetHostelId) {
                            // Already registered for this hostel; do not overwrite isActive
                            registered = true
                        } else {
                            candidate = HostelCodeGenerator.generate(hostel.name)
                        }
                    }
                    if (!registered) {
                        return SyncOutcome.RetryableFailure("Unable to register a unique hostel code")
                    }
                }
            } else {
                // UPDATE: NEVER overwrite immutable ownership fields (createdBy, wardenId, hostelId, createdAt)
                val updateData = hashMapOf<String, Any?>(
                    "name" to hostel.name,
                    "location" to hostel.location,
                    "address" to hostel.address,
                    "city" to hostel.city,
                    "state" to hostel.state,
                    "pinCode" to hostel.pinCode,
                    "description" to hostel.description,
                    "wardenName" to hostel.wardenName,
                    "totalFloors" to hostel.totalFloors,
                    "totalRooms" to hostel.totalRooms,
                    "totalStudents" to hostel.totalStudents,
                    "occupancyPercentage" to hostel.occupancyPercentage,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "isActive" to hostel.isActive
                )
                if (resolvedHostelCode.isNotBlank()) {
                    updateData["hostelCode"] = resolvedHostelCode
                }
                targetHostelRef.update(updateData).await()
            }

            db.hostelDao().insertHostel(
                hostel.copy(
                    hostelId = targetHostelId,
                    hostelCode = resolvedHostelCode,
                    syncState = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing hostel $hostelId")
        }
    }

    private suspend fun syncNotice(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val notice = db.noticeDao().getNoticeById(item.entityId)
        val hostelId = notice?.hostelId?.ifBlank { defaultHostelId } ?: defaultHostelId
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for notice ${item.entityId}")

        val noticeRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("notices")
            .document(item.entityId)

        return try {
            if (item.operation == "DELETE" || notice == null) {
                noticeRef.delete().await()
            } else {
                val normalizedStatus = notice.status.trim().uppercase()
                val isPublished = notice.isActive && normalizedStatus != "DRAFT" && normalizedStatus != "ARCHIVED"
                val finalStatus = when {
                    isPublished -> "PUBLISHED"
                    normalizedStatus == "ARCHIVED" -> "ARCHIVED"
                    else -> "DRAFT"
                }

                firestore.runTransaction { tx ->
                    val snap = tx.get(noticeRef)
                    if (!snap.exists()) {
                        val createData = hashMapOf<String, Any?>(
                            "noticeId" to notice.noticeId,
                            "title" to notice.title,
                            "message" to notice.message,
                            "description" to notice.description,
                            "category" to notice.category,
                            "targetAudience" to notice.targetAudience,
                            "targetDetail" to notice.targetDetail,
                            "scheduleTime" to notice.scheduleTime,
                            "status" to finalStatus,
                            "isActive" to isPublished,
                            "isPublished" to isPublished,
                            "createdBy" to notice.createdBy,
                            "createdByName" to notice.createdByName,
                            "hostelId" to hostelId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.set(noticeRef, createData)
                    } else {
                        // Preserve createdAt and createdBy on updates
                        val updateData = mapOf<String, Any?>(
                            "title" to notice.title,
                            "message" to notice.message,
                            "description" to notice.description,
                            "category" to notice.category,
                            "targetAudience" to notice.targetAudience,
                            "targetDetail" to notice.targetDetail,
                            "scheduleTime" to notice.scheduleTime,
                            "status" to finalStatus,
                            "isActive" to isPublished,
                            "isPublished" to isPublished,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.update(noticeRef, updateData)
                    }
                }.await()

                db.noticeDao().insertNotice(
                    notice.copy(
                        isActive = isPublished,
                        status = finalStatus,
                        syncState = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            }
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing notice ${item.entityId}")
        }
    }

    private suspend fun syncMessMenu(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val menu = db.messMenuDao().getMessMenuByDay(defaultHostelId, item.entityId)
            ?: db.messMenuDao().getMessMenuForHostel(defaultHostelId).find { it.menuId == item.entityId }

        val hostelId = menu?.hostelId?.ifBlank { defaultHostelId } ?: defaultHostelId
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for mess menu ${item.entityId}")

        val canonicalDay = (menu?.dayOfWeek ?: item.entityId).trim().uppercase()
        if (canonicalDay !in CANONICAL_DAYS) {
            return SyncOutcome.PermanentFailure("Invalid mess menu day-of-week: $canonicalDay")
        }

        val menuRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("messMenus")
            .document(canonicalDay)

        return try {
            if (item.operation == "DELETE" || menu == null) {
                menuRef.delete().await()
            } else {
                // Merge without writing snacks/eveningSnacks/*Time so Student-expected fields are preserved.
                firestore.runTransaction { tx ->
                    val snap = tx.get(menuRef)
                    val data = hashMapOf<String, Any?>(
                        "menuId" to canonicalDay,
                        "dayOfWeek" to canonicalDay,
                        "hostelId" to hostelId,
                        "breakfast" to menu.breakfast,
                        "lunch" to menu.lunch,
                        "dinner" to menu.dinner,
                        "specialNote" to menu.specialNote,
                        "isPublished" to menu.isPublished,
                        "createdBy" to menu.createdBy.ifBlank { auth.currentUser?.uid ?: "Warden" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!snap.exists()) {
                        data["createdAt"] = FieldValue.serverTimestamp()
                    }
                    tx.set(menuRef, data, SetOptions.merge())
                }.await()

                db.messMenuDao().insertMessMenu(
                    menu.copy(
                        menuId = canonicalDay,
                        dayOfWeek = canonicalDay,
                        syncState = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            }
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing mess menu $canonicalDay")
        }
    }

    private suspend fun syncContact(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val contact = db.contactDao().getContactById(item.entityId)
        val hostelId = contact?.hostelId?.ifBlank { defaultHostelId } ?: defaultHostelId
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for contact ${item.entityId}")

        val contactRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("contacts")
            .document(item.entityId)

        return try {
            if (item.operation == "DELETE" || contact == null) {
                contactRef.delete().await()
            } else {
                val phoneValue = contact.phone.ifBlank { contact.phoneNumber }.trim()
                firestore.runTransaction { tx ->
                    val snap = tx.get(contactRef)
                    if (!snap.exists()) {
                        val createData = hashMapOf<String, Any?>(
                            "contactId" to contact.contactId,
                            "hostelId" to hostelId,
                            "name" to contact.name,
                            "title" to contact.title,
                            "role" to contact.role,
                            "department" to contact.department,
                            "phone" to phoneValue,
                            "phoneNumber" to phoneValue,
                            "email" to contact.email,
                            "description" to contact.description,
                            "isEmergency" to contact.isEmergency,
                            "isActive" to contact.isActive,
                            "priority" to contact.priority,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.set(contactRef, createData)
                    } else {
                        // Preserve createdAt on updates
                        val updateData = mapOf<String, Any?>(
                            "name" to contact.name,
                            "title" to contact.title,
                            "role" to contact.role,
                            "department" to contact.department,
                            "phone" to phoneValue,
                            "phoneNumber" to phoneValue,
                            "email" to contact.email,
                            "description" to contact.description,
                            "isEmergency" to contact.isEmergency,
                            "isActive" to contact.isActive,
                            "priority" to contact.priority,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.update(contactRef, updateData)
                    }
                }.await()
                db.contactDao().insertContact(contact.copy(syncState = "SYNCED", lastSyncedAt = System.currentTimeMillis()))
            }
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing contact ${item.entityId}")
        }
    }

    private suspend fun syncSupportReport(item: SyncQueueEntity, defaultHostelId: String): SyncOutcome {
        val report = db.supportReportDao().getReportById(item.entityId) ?: return SyncOutcome.Success
        val hostelId = report.hostelId.ifBlank { defaultHostelId }
        if (hostelId.isBlank()) return SyncOutcome.PermanentFailure("Missing hostelId for support report ${report.reportId}")

        val reportRef = firestore.collection("hostels")
            .document(hostelId)
            .collection("supportReports")
            .document(report.reportId)

        return try {
            val data = hashMapOf<String, Any?>(
                "status" to report.status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            reportRef.update(data).await()
            db.supportReportDao().insertReport(report.copy(syncState = "SYNCED", lastSyncedAt = System.currentTimeMillis()))
            SyncOutcome.Success
        } catch (e: Exception) {
            classifyException(e, "Error syncing support report ${report.reportId}")
        }
    }
}
