package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import com.devesh.vedahostelwarden.data.model.Hostel
import com.devesh.vedahostelwarden.data.model.HostelContact
import com.devesh.vedahostelwarden.data.model.MessMenu
import com.devesh.vedahostelwarden.data.model.Room
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

object FirebaseHostelRepository : HostelRepository, MessRepository {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val _hostel = MutableStateFlow<Hostel?>(null)
    override val hostel: StateFlow<Hostel?> = _hostel.asStateFlow()

    private val _rooms = MutableStateFlow<List<Room>>(emptyList())
    override val rooms: StateFlow<List<Room>> = _rooms.asStateFlow()

    private val _contacts = MutableStateFlow<List<HostelContact>>(emptyList())
    override val contacts: StateFlow<List<HostelContact>> = _contacts.asStateFlow()

    private val _messMenu = MutableStateFlow<List<MessMenu>>(emptyList())
    override val messMenu: StateFlow<List<MessMenu>> = _messMenu.asStateFlow()

    private var hostelListener: ListenerRegistration? = null
    private var roomsListener: ListenerRegistration? = null
    private var contactsListener: ListenerRegistration? = null
    private var messListener: ListenerRegistration? = null
    private var studentJob: kotlinx.coroutines.Job? = null

    private var activeHostelId: String? = null
    private var activeContactsHostelId: String? = null
    private var activeMessHostelId: String? = null

    private var firestoreRooms = mutableListOf<Room>()

    private fun updateRoomsAndOccupancy() {
        val students = FirebaseStudentRepository.students.value
        val roomMap = firestoreRooms.associateBy { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) }.toMutableMap()

        for (student in students) {
            val rNum = student.roomNumber.trim()
            val norm = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(rNum)
            if (rNum.isNotBlank() && !roomMap.containsKey(norm)) {
                val fName = student.floor.ifBlank { com.devesh.vedahostelwarden.data.util.RoomUtils.deriveFloorFromPrefix(rNum) ?: "Floor 1" }
                val formatted = com.devesh.vedahostelwarden.data.util.RoomUtils.formatRoomNumber(rNum)
                roomMap[norm] = Room(
                    roomId = "ROOM_$norm",
                    hostelId = activeHostelId ?: "",
                    roomNumber = formatted,
                    floor = fName,
                    capacity = 4,
                    occupied = 0
                )
            }
        }

        val updatedRooms = roomMap.values.map { room ->
            val normRoom = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(room.roomNumber)
            val occ = students.count { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) == normRoom }
            room.copy(occupied = occ)
        }.sortedWith(
            compareBy<Room> { com.devesh.vedahostelwarden.data.util.RoomUtils.compareFloors(it.floor, "") }
                .thenBy { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) }
        )

        _rooms.value = updatedRooms
    }

    private fun startRoomsListener(hostelId: String) {
        if (hostelId.isBlank()) return
        roomsListener?.remove()

        roomsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("rooms")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                if (snapshot.isEmpty) {
                    firestoreRooms = mutableListOf()
                    _rooms.value = emptyList()
                    updateRoomsAndOccupancy()
                    return@addSnapshotListener
                }

                firestoreRooms = snapshot.documents.mapNotNull { doc ->
                    val rId = doc.id
                    val rNum = doc.getString("roomNumber") ?: ""
                    val fl = doc.getString("floor") ?: ""
                    val cap = (doc.getLong("capacity") ?: 4L).toInt()
                    if (rNum.isBlank()) null else Room(
                        roomId = rId,
                        hostelId = hostelId,
                        roomNumber = com.devesh.vedahostelwarden.data.util.RoomUtils.formatRoomNumber(rNum),
                        floor = fl,
                        capacity = cap,
                        occupied = 0
                    )
                }.toMutableList()

                updateRoomsAndOccupancy()
            }
    }



    fun startHostelListener(hostelId: String) {
        if (hostelId.isBlank() || (activeHostelId == hostelId && hostelListener != null)) return

        hostelListener?.remove()
        roomsListener?.remove()
        studentJob?.cancel()
        activeHostelId = hostelId

        studentJob = CoroutineScope(Dispatchers.Default).launch {
            FirebaseStudentRepository.students.collect {
                updateRoomsAndOccupancy()
            }
        }

        hostelListener = firestore.collection("hostels")
            .document(hostelId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val docTotalStudents = (snapshot.getLong("totalStudents") ?: 0L).toInt()
                val currentStudentCount = FirebaseStudentRepository.students.value.size
                val effectiveTotalStudents = if (currentStudentCount > 0) currentStudentCount else docTotalStudents

                val hostel = Hostel(
                    hostelId = hostelId,
                    name = snapshot.getString("name") ?: "My Hostel",
                    location = snapshot.getString("location") ?: "",
                    address = snapshot.getString("address") ?: "",
                    city = snapshot.getString("city") ?: "",
                    state = snapshot.getString("state") ?: "",
                    pinCode = snapshot.getString("pinCode") ?: "",
                    description = snapshot.getString("description") ?: "",
                    wardenId = snapshot.getString("createdBy") ?: snapshot.getString("wardenId") ?: "",
                    wardenName = snapshot.getString("wardenName") ?: "",
                    totalStudents = effectiveTotalStudents,
                    totalRooms = (snapshot.getLong("totalRooms") ?: 0L).toInt(),
                    totalFloors = (snapshot.getLong("totalFloors") ?: 1L).toInt(),
                    occupancyPercentage = (snapshot.getLong("occupancyPercentage") ?: 0L).toInt(),
                    isActive = snapshot.getBoolean("isActive") ?: true
                )
                _hostel.value = hostel
                updateRoomsAndOccupancy()
            }

        startRoomsListener(hostelId)
        startContactsListener(hostelId)
        startMessListener(hostelId)
    }

    fun stopHostelListener() {
        hostelListener?.remove()
        hostelListener = null
        roomsListener?.remove()
        roomsListener = null
        studentJob?.cancel()
        studentJob = null
        activeHostelId = null
        _hostel.value = null
        _rooms.value = emptyList()
        firestoreRooms.clear()
        stopContactsListener()
        stopMessListener()
    }


    fun startContactsListener(hostelId: String) {
        if (hostelId.isBlank() || (activeContactsHostelId == hostelId && contactsListener != null)) return

        contactsListener?.remove()
        activeContactsHostelId = hostelId

        contactsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("contacts")
            .orderBy("priority", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val contactList = snapshot.documents.mapNotNull { doc ->
                    val id = doc.id
                    val name = doc.getString("name") ?: ""
                    val title = doc.getString("title") ?: ""
                    val role = doc.getString("role") ?: ""
                    val dept = doc.getString("department") ?: ""
                    val ph = doc.getString("phone") ?: doc.getString("phoneNumber") ?: ""
                    val em = doc.getString("email") ?: ""
                    val desc = doc.getString("description") ?: ""
                    val isEm = doc.getBoolean("isEmergency") ?: false
                    val act = doc.getBoolean("isActive") ?: true
                    val prio = (doc.getLong("priority") ?: 1L).toInt()

                    HostelContact(
                        contactId = id,
                        hostelId = hostelId,
                        title = title,
                        name = name,
                        role = role,
                        department = dept,
                        phone = ph,
                        phoneNumber = ph,
                        email = em,
                        description = desc,
                        isEmergency = isEm,
                        isActive = act,
                        priority = prio,
                        createdAt = doc.get("createdAt"),
                        updatedAt = doc.get("updatedAt")
                    )
                }.sortedWith(compareBy({ it.priority }, { it.name }))

                _contacts.value = contactList
            }
    }

    fun stopContactsListener() {
        contactsListener?.remove()
        contactsListener = null
        activeContactsHostelId = null
        _contacts.value = emptyList()
    }

    fun startMessListener(hostelId: String) {
        if (hostelId.isBlank() || (activeMessHostelId == hostelId && messListener != null)) return

        messListener?.remove()
        activeMessHostelId = hostelId

        messListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("messMenus")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val menuList = snapshot.documents.mapNotNull { doc ->
                    val id = doc.id
                    val dayStr = (doc.getString("dayOfWeek") ?: id).trim().uppercase()
                    val b = doc.getString("breakfast") ?: ""
                    val l = doc.getString("lunch") ?: ""
                    val d = doc.getString("dinner") ?: ""
                    val note = doc.getString("specialNote") ?: ""
                    val pub = doc.getBoolean("isPublished") ?: true
                    val creator = doc.getString("createdBy") ?: "Warden"

                    MessMenu(
                        dayOfWeek = dayStr,
                        hostelId = hostelId,
                        menuId = id,
                        breakfast = b,
                        lunch = l,
                        dinner = d,
                        specialNote = note,
                        isPublished = pub,
                        createdBy = creator,
                        createdAt = doc.get("createdAt"),
                        updatedAt = doc.get("updatedAt")
                    )
                }

                _messMenu.value = menuList
            }
    }

    fun stopMessListener() {
        messListener?.remove()
        messListener = null
        activeMessHostelId = null
        _messMenu.value = emptyList()
    }

    override fun getRoomById(roomId: String): Room? = _rooms.value.find { it.roomId == roomId }

    override suspend fun addRoom(roomNumber: String, floor: String, capacity: Int): Result<Unit> {
        val hostelId = activeHostelId ?: _hostel.value?.hostelId
            ?: return Result.failure(Exception("Hostel session missing."))

        val valError = com.devesh.vedahostelwarden.data.util.RoomUtils.validateRoomAndFloor(roomNumber, floor)
        if (valError != null) return Result.failure(Exception(valError))
        if (capacity <= 0) return Result.failure(Exception("Capacity must be greater than 0."))

        val formattedNumber = com.devesh.vedahostelwarden.data.util.RoomUtils.formatRoomNumber(roomNumber)
        val norm = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(roomNumber)

        if (_rooms.value.any { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) == norm }) {
            return Result.failure(Exception("Room '$formattedNumber' already exists in this hostel."))
        }

        return try {
            val roomRef = firestore.collection("hostels").document(hostelId).collection("rooms").document("ROOM_$norm")
            val roomData = hashMapOf(
                "roomId" to "ROOM_$norm",
                "hostelId" to hostelId,
                "roomNumber" to formattedNumber,
                "normalizedRoomNumber" to norm,
                "floor" to floor.trim(),
                "capacity" to capacity,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            roomRef.set(roomData).await()
            firestore.collection("hostels").document(hostelId).update("totalRooms", FieldValue.increment(1)).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun updateRoom(
        roomId: String,
        oldRoomNumber: String,
        newRoomNumber: String,
        newFloor: String,
        newCapacity: Int
    ): Result<Unit> {
        val hostelId = activeHostelId ?: _hostel.value?.hostelId
            ?: return Result.failure(Exception("Hostel session missing."))

        val valError = com.devesh.vedahostelwarden.data.util.RoomUtils.validateRoomAndFloor(newRoomNumber, newFloor)
        if (valError != null) return Result.failure(Exception(valError))
        if (newCapacity <= 0) return Result.failure(Exception("Capacity must be greater than 0."))

        val formattedNew = com.devesh.vedahostelwarden.data.util.RoomUtils.formatRoomNumber(newRoomNumber)
        val oldNorm = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(oldRoomNumber)
        val newNorm = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(newRoomNumber)

        val occupants = FirebaseStudentRepository.students.value.filter { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) == oldNorm }
        if (newCapacity < occupants.size) {
            return Result.failure(Exception("Cannot reduce capacity below current occupied count (${occupants.size})."))
        }

        if (oldNorm != newNorm && _rooms.value.any { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) == newNorm }) {
            return Result.failure(Exception("Room '$formattedNew' already exists in this hostel."))
        }

        return try {
            val batch = firestore.batch()

            for (student in occupants) {
                val studentRef = firestore.collection("hostels").document(hostelId).collection("students").document(student.studentId)
                batch.update(
                    studentRef,
                    mapOf(
                        "roomNumber" to formattedNew,
                        "floor" to newFloor.trim(),
                        "roomId" to "ROOM_$newNorm"
                    )
                )
            }

            if (oldNorm != newNorm) {
                val oldRoomRef = firestore.collection("hostels").document(hostelId).collection("rooms").document(roomId)
                batch.delete(oldRoomRef)

                val newRoomRef = firestore.collection("hostels").document(hostelId).collection("rooms").document("ROOM_$newNorm")
                batch.set(
                    newRoomRef,
                    hashMapOf(
                        "roomId" to "ROOM_$newNorm",
                        "hostelId" to hostelId,
                        "roomNumber" to formattedNew,
                        "normalizedRoomNumber" to newNorm,
                        "floor" to newFloor.trim(),
                        "capacity" to newCapacity,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val roomRef = firestore.collection("hostels").document(hostelId).collection("rooms").document(roomId)
                batch.update(
                    roomRef,
                    mapOf(
                        "roomNumber" to formattedNew,
                        "floor" to newFloor.trim(),
                        "capacity" to newCapacity,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun deleteRoom(roomId: String, roomNumber: String): Result<Unit> {
        val hostelId = activeHostelId ?: _hostel.value?.hostelId
            ?: return Result.failure(Exception("Hostel session missing."))

        val norm = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(roomNumber)
        val occupantsCount = FirebaseStudentRepository.students.value.count { com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(it.roomNumber) == norm }

        if (occupantsCount > 0) {
            return Result.failure(Exception("Cannot delete room '$roomNumber' because it currently has $occupantsCount student(s). Unassign or move students first."))
        }

        return try {
            firestore.collection("hostels").document(hostelId).collection("rooms").document(roomId).delete().await()
            firestore.collection("hostels").document(hostelId).update("totalRooms", FieldValue.increment(-1)).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun createHostel(
        context: Context,
        name: String,
        location: String,
        address: String,
        city: String,
        state: String,
        pinCode: String,
        floors: Int,
        roomsCount: Int,
        description: String
    ): Result<Hostel> {
        val user = auth.currentUser
            ?: return Result.failure(Exception("Authentication session expired. Please log in again."))

        val trimmedName = name.trim()
        val trimmedLocation = location.trim()
        val trimmedAddress = address.trim()
        val trimmedCity = city.trim()
        val trimmedState = state.trim()
        val trimmedPinCode = pinCode.trim()
        val trimmedDesc = description.trim()

        if (trimmedName.isBlank()) {
            return Result.failure(Exception("Hostel name is required."))
        }
        if (trimmedAddress.isBlank()) {
            return Result.failure(Exception("Street address is required."))
        }
        if (trimmedCity.isBlank()) {
            return Result.failure(Exception("City is required."))
        }
        if (trimmedState.isBlank()) {
            return Result.failure(Exception("State is required."))
        }
        if (trimmedPinCode.length != 6 || !trimmedPinCode.all { it.isDigit() }) {
            return Result.failure(Exception("Enter a valid 6-digit Indian PIN code."))
        }
        if (floors <= 0) {
            return Result.failure(Exception("Number of floors must be greater than 0."))
        }
        if (roomsCount <= 0) {
            return Result.failure(Exception("Total rooms must be greater than 0."))
        }

        try {
            val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
            val existingHostelId = wardenDoc.getString("hostelId")
            if (!existingHostelId.isNullOrBlank()) {
                loadHostelForWarden(context, existingHostelId)
                FirebaseAuthRepository.initSession(context)
                return Result.failure(Exception("A hostel has already been created for this account."))
            }

            val hostelRef = firestore.collection("hostels").document()
            val hostelId = hostelRef.id
            val wardenName = wardenDoc.getString("name") ?: "Warden"

            val hostelData = hashMapOf(
                "hostelId" to hostelId,
                "name" to trimmedName,
                "location" to trimmedLocation.ifBlank { trimmedAddress },
                "address" to trimmedAddress,
                "city" to trimmedCity,
                "state" to trimmedState,
                "pinCode" to trimmedPinCode,
                "description" to trimmedDesc,
                "createdBy" to user.uid,
                "wardenId" to user.uid,
                "wardenName" to wardenName,
                "totalFloors" to floors,
                "totalRooms" to roomsCount,
                "totalStudents" to 0,
                "occupancyPercentage" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "isActive" to true
            )

            val wardenRef = firestore.collection("wardens").document(user.uid)

            val batch = firestore.batch()
            batch.set(hostelRef, hostelData)
            batch.update(wardenRef, "hostelId", hostelId)
            batch.update(wardenRef, "hostelName", trimmedName)
            batch.commit().await()

            val newHostel = Hostel(
                hostelId = hostelId,
                name = trimmedName,
                location = trimmedLocation.ifBlank { trimmedAddress },
                address = trimmedAddress,
                city = trimmedCity,
                state = trimmedState,
                pinCode = trimmedPinCode,
                description = trimmedDesc,
                wardenId = user.uid,
                wardenName = wardenName,
                totalFloors = floors,
                totalRooms = roomsCount,
                totalStudents = 0,
                occupancyPercentage = 0,
                isActive = true
            )

            _hostel.value = newHostel

            FirebaseAuthRepository.onHostelCreated(hostelId, trimmedName)

            try {
                UserPreferencesRepository(context).updateAssignedHostelId(hostelId)
            } catch (_: Exception) {}

            return Result.success(newHostel)
        } catch (e: Exception) {
            return Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun loadHostelForWarden(context: Context, hostelId: String): Result<Hostel> {
        if (hostelId.isBlank()) {
            return Result.failure(Exception("Invalid hostel ID."))
        }

        FirebaseAuthRepository.startAllListeners(hostelId)

        return try {
            val docSnap = firestore.collection("hostels").document(hostelId).get().await()
            if (docSnap.exists()) {
                val docTotalStudents = (docSnap.getLong("totalStudents") ?: 0L).toInt()
                val currentStudentCount = FirebaseStudentRepository.students.value.size
                val effectiveTotalStudents = if (currentStudentCount > 0) currentStudentCount else docTotalStudents

                val hostel = Hostel(
                    hostelId = hostelId,
                    name = docSnap.getString("name") ?: "My Hostel",
                    location = docSnap.getString("location") ?: "",
                    address = docSnap.getString("address") ?: "",
                    city = docSnap.getString("city") ?: "",
                    state = docSnap.getString("state") ?: "",
                    pinCode = docSnap.getString("pinCode") ?: "",
                    description = docSnap.getString("description") ?: "",
                    wardenId = docSnap.getString("createdBy") ?: docSnap.getString("wardenId") ?: "",
                    wardenName = docSnap.getString("wardenName") ?: "",
                    totalStudents = effectiveTotalStudents,
                    totalRooms = (docSnap.getLong("totalRooms") ?: 0L).toInt(),
                    totalFloors = (docSnap.getLong("totalFloors") ?: 1L).toInt(),
                    occupancyPercentage = (docSnap.getLong("occupancyPercentage") ?: 0L).toInt(),
                    isActive = docSnap.getBoolean("isActive") ?: true
                )
                _hostel.value = hostel
                Result.success(hostel)
            } else {
                Result.failure(Exception("Hostel document not found in Firestore."))
            }
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun updateHostel(
        context: Context,
        name: String,
        location: String,
        address: String,
        city: String,
        state: String,
        pinCode: String,
        description: String
    ): Result<Unit> {
        val current = _hostel.value ?: return Result.failure(Exception("No active hostel found to edit."))

        return try {
            val updateData = hashMapOf<String, Any>(
                "name" to name.trim(),
                "location" to location.trim(),
                "address" to address.trim(),
                "city" to city.trim(),
                "state" to state.trim(),
                "pinCode" to pinCode.trim(),
                "description" to description.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            firestore.collection("hostels").document(current.hostelId).update(updateData).await()

            val updatedHostel = current.copy(
                name = name.trim(),
                location = location.trim(),
                address = address.trim(),
                city = city.trim(),
                state = state.trim(),
                pinCode = pinCode.trim(),
                description = description.trim()
            )
            _hostel.value = updatedHostel

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun addContact(name: String, role: String, phone: String, isEmergency: Boolean): Result<Unit> {
        return addContactWithDetails(
            name = name,
            role = role,
            department = "Administration",
            phone = phone,
            email = "",
            isEmergency = isEmergency,
            isActive = true
        )
    }

    override suspend fun addContactWithDetails(
        name: String,
        role: String,
        department: String,
        phone: String,
        email: String,
        isEmergency: Boolean,
        isActive: Boolean
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId") ?: return Result.failure(Exception("Hostel ID missing."))

        startContactsListener(hostelId)

        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()

        if (trimmedName.isBlank()) {
            return Result.failure(Exception("Contact name is required."))
        }

        return try {
            val contactRef = firestore.collection("hostels").document(hostelId).collection("contacts").document()
            val contactData = hashMapOf(
                "contactId" to contactRef.id,
                "hostelId" to hostelId,
                "name" to trimmedName,
                "title" to "",
                "role" to role.trim(),
                "department" to department.trim(),
                "phone" to trimmedPhone,
                "phoneNumber" to trimmedPhone,
                "email" to email.trim(),
                "description" to "",
                "isEmergency" to isEmergency,
                "isActive" to isActive,
                "priority" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            contactRef.set(contactData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun updateContact(contact: HostelContact): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId") ?: return Result.failure(Exception("Hostel ID missing."))

        return try {
            val contactRef = firestore.collection("hostels").document(hostelId).collection("contacts").document(contact.contactId)
            val updateData = hashMapOf<String, Any?>(
                "name" to contact.name.trim(),
                "title" to contact.title.trim(),
                "role" to contact.role.trim(),
                "department" to contact.department.trim(),
                "phone" to contact.phone.trim(),
                "phoneNumber" to contact.phone.trim(),
                "email" to contact.email.trim(),
                "description" to contact.description.trim(),
                "isEmergency" to contact.isEmergency,
                "isActive" to contact.isActive,
                "priority" to contact.priority,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            contactRef.update(updateData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun deleteContact(contactId: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId") ?: return Result.failure(Exception("Hostel ID missing."))

        return try {
            val contactRef = firestore.collection("hostels").document(hostelId).collection("contacts").document(contactId)
            contactRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    suspend fun saveMessMenu(
        date: String,
        dayOfWeek: String,
        breakfast: String,
        lunch: String,
        eveningSnacks: String,
        dinner: String,
        specialNote: String,
        isPublished: Boolean
    ): Result<Unit> {
        val targetDay = if (dayOfWeek.isNotBlank()) dayOfWeek else date
        return saveDayMessMenu(
            dayOfWeek = targetDay,
            breakfast = breakfast,
            lunch = lunch,
            dinner = dinner,
            specialNote = specialNote,
            isPublished = isPublished
        )
    }

    override suspend fun updateMenuForDay(
        dayOfWeek: String,
        breakfast: String,
        lunch: String,
        snacks: String,
        dinner: String,
        specialNote: String,
        isPublished: Boolean
    ): Result<Unit> {
        return saveDayMessMenu(
            dayOfWeek = dayOfWeek,
            breakfast = breakfast,
            lunch = lunch,
            dinner = dinner,
            specialNote = specialNote,
            isPublished = isPublished
        )
    }

    suspend fun saveDayMessMenu(
        dayOfWeek: String,
        breakfast: String,
        lunch: String,
        dinner: String,
        specialNote: String = "",
        isPublished: Boolean = true
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId") ?: return Result.failure(Exception("Hostel ID missing."))

        startMessListener(hostelId)

        val normalizedDay = dayOfWeek.trim().uppercase()
        if (normalizedDay.isBlank()) {
            return Result.failure(Exception("Day of week is required for mess menu."))
        }

        return try {
            val menuRef = firestore.collection("hostels")
                .document(hostelId)
                .collection("messMenus")
                .document(normalizedDay)

            val menuData = hashMapOf(
                "dayOfWeek" to normalizedDay,
                "menuId" to normalizedDay,
                "hostelId" to hostelId,
                "breakfast" to breakfast.trim(),
                "lunch" to lunch.trim(),
                "dinner" to dinner.trim(),
                "specialNote" to specialNote.trim(),
                "isPublished" to isPublished,
                "createdBy" to user.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            menuRef.set(menuData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun togglePublishMessMenu(menuId: String, publish: Boolean): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId") ?: return Result.failure(Exception("Hostel ID missing."))

        return try {
            val menuRef = firestore.collection("hostels").document(hostelId).collection("messMenus").document(menuId)
            val updateData = hashMapOf<String, Any?>(
                "isPublished" to publish,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            menuRef.update(updateData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseException(e)))
        }
    }

    override suspend fun deleteMessMenu(menuId: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Authentication session expired."))

        val wardenDoc = firestore.collection("wardens").document(user.uid).get().await()
        val hostelId = wardenDoc.getString("hostelId") ?: return Result.failure(Exception("Hostel ID missing."))

        return try {
            val menuRef = firestore.collection("hostels").document(hostelId).collection("messMenus").document(menuId)
            menuRef.delete().await()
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
