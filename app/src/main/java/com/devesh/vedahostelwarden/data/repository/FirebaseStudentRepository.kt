package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import com.devesh.vedahostelwarden.data.model.ActivationKeyInfo
import com.devesh.vedahostelwarden.data.model.ActivationStatus
import com.devesh.vedahostelwarden.data.model.Student
import com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.devesh.vedahostelwarden.data.util.StudentImportRow
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

object FirebaseStudentRepository : StudentRepository {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _students = MutableStateFlow<List<Student>>(emptyList())
    override val students: StateFlow<List<Student>> = _students.asStateFlow()

    private val _isStudentsLoading = MutableStateFlow(true)
    val isStudentsLoading: StateFlow<Boolean> = _isStudentsLoading.asStateFlow()

    override fun getStudentById(studentId: String): Student? {
        return _students.value.find { it.studentId == studentId }
    }

    private var studentsListener: ListenerRegistration? = null
    private var activeHostelId: String? = null

    private fun mapDocToStudent(doc: DocumentSnapshot, hostelId: String): Student {
        val id = doc.id
        val name = doc.getString("name") ?: doc.getString("fullName") ?: ""
        val roll = doc.getString("rollNumber") ?: ""
        val room = doc.getString("roomNumber") ?: ""
        val fl = doc.getString("floor") ?: ""
        val ph = doc.getString("phone") ?: ""
        val em = doc.getString("email") ?: ""
        val crs = doc.getString("course") ?: "B.Tech"
        val br = doc.getString("branch") ?: "General"
        val yr = doc.getString("year") ?: "1st Year"
        val (statusStr, isAct) = LocalFirstStudentRepository.resolveActivationState(doc)
        val actStatus = when (statusStr) {
            "ACTIVE" -> ActivationStatus.ACTIVE
            "INACTIVE" -> ActivationStatus.INACTIVE
            else -> ActivationStatus.PENDING_ACTIVATION
        }
        val stUid = doc.getString("studentUid")?.takeIf { it.isNotBlank() }
        val rawCode = if (isAct) "" else (doc.getString("activationCode") ?: "")
        val normRoom = RoomUtils.normalizeRoomNumber(room)

        return Student(
            studentId = id,
            fullName = name,
            rollNumber = roll,
            email = em,
            phone = ph,
            course = crs,
            branch = br,
            year = yr,
            hostelId = hostelId,
            roomId = doc.getString("roomId")?.takeIf { it.isNotBlank() }
                ?: if (normRoom.isNotBlank()) "ROOM_$normRoom" else "",
            roomNumber = room,
            floor = fl,
            activationStatus = actStatus,
            activationCode = rawCode,
            studentUid = stUid,
            activated = isAct
        )
    }

    fun startStudentsListener(hostelId: String) {
        if (hostelId.isBlank() || (activeHostelId == hostelId && studentsListener != null)) return

        studentsListener?.remove()
        activeHostelId = hostelId
        _isStudentsLoading.value = true

        studentsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("students")
            .addSnapshotListener { snapshot, error ->
                _isStudentsLoading.value = false
                if (error != null || snapshot == null) return@addSnapshotListener

                val studentList = snapshot.documents
                    .map { mapDocToStudent(it, hostelId) }
                    .sortedBy { it.rollNumber }

                _students.value = studentList
            }
    }

    fun stopStudentsListener() {
        studentsListener?.remove()
        studentsListener = null
        activeHostelId = null
        _students.value = emptyList()
        _isStudentsLoading.value = true
    }

    suspend fun loadStudentsForHostel(hostelId: String): Result<List<Student>> {
        if (hostelId.isBlank()) return Result.success(emptyList())

        startStudentsListener(hostelId)

        return try {
            val querySnap = firestore.collection("hostels")
                .document(hostelId)
                .collection("students")
                .get()
                .await()

            val studentList = querySnap.documents
                .map { mapDocToStudent(it, hostelId) }
                .sortedBy { it.rollNumber }

            _students.value = studentList
            Result.success(studentList)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    suspend fun importStudentsFromExcel(
        context: Context,
        validRows: List<StudentImportRow>
    ): Result<List<ActivationKeyInfo>> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired. Please log in again."))

        if (validRows.isEmpty()) {
            return Result.failure(Exception("No valid student rows to import."))
        }

        try {
            val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
            val hostelId = wardenDoc.getString("hostelId")
            if (hostelId.isNullOrBlank()) {
                return Result.failure(Exception("Hostel setup required before importing students."))
            }

            val existingDocs = firestore.collection("hostels")
                .document(hostelId)
                .collection("students")
                .get()
                .await()

            val existingRollNumbers = existingDocs.documents.mapNotNull {
                it.getString("rollNumber")?.trim()?.uppercase()
            }.toSet()

            val seenInBatch = HashSet<String>()
            for (row in validRows) {
                val normRoll = row.rollNumber.trim().uppercase()
                if (!seenInBatch.add(normRoll)) {
                    return Result.failure(Exception("Duplicate Roll Number '$normRoll' found in import batch."))
                }
                if (existingRollNumbers.contains(normRoll)) {
                    return Result.failure(Exception("Roll Number '$normRoll' already exists in hostel database."))
                }
            }

            val existingKeyHashes = firestore.collection("hostels")
                .document(hostelId)
                .collection("activationKeys")
                .get()
                .await()
                .documents
                .mapNotNull { it.getString("keyHash") }
                .toHashSet()

            val generatedKeysList = mutableListOf<ActivationKeyInfo>()
            val preparedStudentDocs = mutableListOf<Pair<String, HashMap<String, Any?>>>()
            val preparedKeyDocs = mutableListOf<Pair<String, HashMap<String, Any?>>>()

            val studentsColRef = firestore.collection("hostels").document(hostelId).collection("students")
            val keysColRef = firestore.collection("hostels").document(hostelId).collection("activationKeys")

            for ((index, row) in validRows.withIndex()) {
                val studentRef = studentsColRef.document()
                val keyRef = keysColRef.document()
                val studentId = studentRef.id

                var plaintextKey: String
                var keyHash: String
                var attempts = 0
                do {
                    if (attempts++ > 12) {
                        return Result.failure(Exception("Could not generate a unique activation key."))
                    }
                    plaintextKey = ActivationKeyGenerator.generatePlaintextKey()
                    keyHash = ActivationKeyGenerator.hashKey(plaintextKey)
                } while (!existingKeyHashes.add(keyHash))

                val keyInfo = ActivationKeyInfo(
                    studentId = studentId,
                    studentName = row.name.trim(),
                    rollNumber = row.rollNumber.trim().uppercase(),
                    roomNumber = row.roomNumber.trim(),
                    floor = row.floor.trim(),
                    plaintextKey = plaintextKey,
                    keyHash = keyHash,
                    isUsed = false,
                    excelOrderIndex = index
                )
                generatedKeysList.add(keyInfo)

                val studentData = hashMapOf<String, Any?>(
                    "studentId" to studentId,
                    "name" to row.name.trim(),
                    "fullName" to row.name.trim(),
                    "rollNumber" to row.rollNumber.trim().uppercase(),
                    "roomNumber" to row.roomNumber.trim(),
                    "floor" to row.floor.trim(),
                    "phone" to row.phone.trim(),
                    "email" to row.email.trim(),
                    "course" to row.course,
                    "year" to row.year,
                    "branch" to row.branch,
                    "hostelId" to hostelId,
                    "activated" to false,
                    "isActivated" to false,
                    "isActive" to true,
                    "deactivated" to false,
                    "activationStatus" to "PENDING_ACTIVATION",
                    "studentUid" to null,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                preparedStudentDocs.add(studentId to studentData)

                // Store only keyHash in Firestore; never persist plaintext activation code in cloud
                val keyData = hashMapOf<String, Any?>(
                    "keyId" to keyRef.id,
                    "studentId" to studentId,
                    "hostelId" to hostelId,
                    "keyHash" to keyHash,
                    "used" to false,
                    "isUsed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "usedAt" to null
                )
                preparedKeyDocs.add(keyRef.id to keyData)
            }

            val chunkSize = 100
            for (i in 0 until validRows.size step chunkSize) {
                val batch = firestore.batch()
                val end = minOf(i + chunkSize, validRows.size)

                for (idx in i until end) {
                    val (studentId, studentMap) = preparedStudentDocs[idx]
                    val (keyId, keyMap) = preparedKeyDocs[idx]

                    batch.set(studentsColRef.document(studentId), studentMap)
                    batch.set(keysColRef.document(keyId), keyMap)
                }

                batch.commit().await()
            }

            val newTotalCount = existingRollNumbers.size + validRows.size
            try {
                firestore.collection("hostels").document(hostelId).update("totalStudents", newTotalCount).await()
            } catch (_: Exception) {}

            loadStudentsForHostel(hostelId)

            return Result.success(generatedKeysList)
        } catch (e: Exception) {
            return Result.failure(Exception(mapFirebaseException(e)))
        }
    }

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
    ): Result<Student> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired."))

        val targetHostelId = if (hostelId.isNotBlank()) hostelId else {
            val wDoc = firestore.collection("wardens").document(user.uid).get().await()
            wDoc.getString("hostelId") ?: ""
        }

        if (targetHostelId.isBlank()) {
            return Result.failure(Exception("Hostel ID is missing."))
        }

        val normRoll = rollNumber.trim().uppercase()
        if (fullName.isBlank() || normRoll.isBlank()) {
            return Result.failure(Exception("Student name and roll number are required."))
        }

        try {
            val existingDup = firestore.collection("hostels").document(targetHostelId)
                .collection("students")
                .whereEqualTo("rollNumber", normRoll)
                .limit(1)
                .get()
                .await()
            if (!existingDup.isEmpty) {
                return Result.failure(Exception("Roll Number '$normRoll' already exists in this hostel."))
            }

            val studentRef = firestore.collection("hostels").document(targetHostelId).collection("students").document()
            val keyRef = firestore.collection("hostels").document(targetHostelId).collection("activationKeys").document()

            val plaintextKey = ActivationKeyGenerator.generatePlaintextKey()
            val keyHash = ActivationKeyGenerator.hashKey(plaintextKey)

            val studentData = hashMapOf<String, Any?>(
                "studentId" to studentRef.id,
                "name" to fullName.trim(),
                "fullName" to fullName.trim(),
                "rollNumber" to normRoll,
                "roomNumber" to roomNumber.trim(),
                "floor" to floor.trim(),
                "phone" to phone.trim(),
                "email" to email.trim(),
                "course" to course,
                "year" to year,
                "branch" to branch,
                "hostelId" to targetHostelId,
                "activated" to false,
                "isActivated" to false,
                "isActive" to true,
                "deactivated" to false,
                "activationStatus" to "PENDING_ACTIVATION",
                "studentUid" to null,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val keyData = hashMapOf<String, Any?>(
                "keyId" to keyRef.id,
                "studentId" to studentRef.id,
                "hostelId" to targetHostelId,
                "keyHash" to keyHash,
                "used" to false,
                "isUsed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "usedAt" to null
            )

            val batch = firestore.batch()
            batch.set(studentRef, studentData)
            batch.set(keyRef, keyData)
            batch.commit().await()

            val newStudent = Student(
                studentId = studentRef.id,
                fullName = fullName.trim(),
                rollNumber = normRoll,
                email = email.trim(),
                phone = phone.trim(),
                course = course,
                branch = branch,
                year = year,
                hostelId = targetHostelId,
                roomId = roomId,
                roomNumber = roomNumber.trim(),
                floor = floor.trim(),
                activationStatus = ActivationStatus.PENDING_ACTIVATION,
                activationCode = plaintextKey,
                activated = false
            )

            _students.value = _students.value + newStudent
            return Result.success(newStudent)
        } catch (e: Exception) {
            return Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun assignStudentToRoom(studentId: String, roomNumber: String, floor: String): Result<Unit> {
        if (auth.currentUser == null) return Result.failure(Exception("Authentication session expired."))
        val student = getStudentById(studentId) ?: return Result.failure(Exception("Student not found."))

        val targetHostelId = student.hostelId.ifBlank { activeHostelId ?: "" }
        if (targetHostelId.isBlank()) return Result.failure(Exception("Hostel ID missing."))

        val norm = RoomUtils.normalizeRoomNumber(roomNumber)
        val targetRoom = FirebaseHostelRepository.rooms.value.find {
            RoomUtils.normalizeRoomNumber(it.roomNumber) == norm
        } ?: return Result.failure(Exception("Room '$roomNumber' is not configured for this hostel."))

        val currentOccupants = _students.value.count {
            RoomUtils.normalizeRoomNumber(it.roomNumber) == norm && it.studentId != studentId
        }

        if (currentOccupants >= targetRoom.capacity) {
            return Result.failure(Exception("Room '${targetRoom.roomNumber}' is full (Capacity: ${targetRoom.capacity})."))
        }

        val formattedRoom = RoomUtils.formatRoomNumber(roomNumber)

        return try {
            firestore.collection("hostels")
                .document(targetHostelId)
                .collection("students")
                .document(studentId)
                .update(
                    mapOf(
                        "roomNumber" to formattedRoom,
                        "floor" to floor.trim(),
                        "roomId" to "ROOM_$norm"
                    )
                )
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun moveStudent(studentId: String, newRoomNumber: String, newFloor: String): Result<Unit> {
        return assignStudentToRoom(studentId, newRoomNumber, newFloor)
    }

    override suspend fun removeStudentFromRoom(studentId: String): Result<Unit> {
        if (auth.currentUser == null) return Result.failure(Exception("Authentication session expired."))
        val student = getStudentById(studentId) ?: return Result.failure(Exception("Student not found."))

        val targetHostelId = student.hostelId.ifBlank { activeHostelId ?: "" }
        if (targetHostelId.isBlank()) return Result.failure(Exception("Hostel ID missing."))

        return try {
            firestore.collection("hostels")
                .document(targetHostelId)
                .collection("students")
                .document(studentId)
                .update(
                    mapOf(
                        "roomNumber" to "",
                        "floor" to "",
                        "roomId" to ""
                    )
                )
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun updateStudent(student: Student): Result<Unit> {
        _students.value = _students.value.map { if (it.studentId == student.studentId) student else it }
        return Result.success(Unit)
    }

    override suspend fun generateActivationCode(studentId: String): String {
        return _students.value.find { it.studentId == studentId }?.activationCode ?: ""
    }

    override suspend fun simulateStudentActivation(studentId: String): Result<Unit> {
        return Result.failure(Exception("Student activation can only be completed through the Student app."))
    }

    private fun mapFirebaseException(e: Exception): String {
        return when (e) {
            is FirebaseNetworkException -> "Network error. Please check your internet connection."
            else -> e.message?.takeIf { !it.contains("com.google.firebase") } ?: "Operation failed. Please try again."
        }
    }
}
