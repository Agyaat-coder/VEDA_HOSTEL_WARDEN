package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.devesh.vedahostelwarden.data.local.VedaDatabase
import com.devesh.vedahostelwarden.data.local.entity.HostelContactEntity
import com.devesh.vedahostelwarden.data.local.entity.HostelEntity
import com.devesh.vedahostelwarden.data.local.entity.MessMenuEntity
import com.devesh.vedahostelwarden.data.local.entity.RoomEntity
import com.devesh.vedahostelwarden.data.model.Hostel
import com.devesh.vedahostelwarden.data.model.HostelContact
import com.devesh.vedahostelwarden.data.model.MessMenu
import com.devesh.vedahostelwarden.data.model.Room
import com.devesh.vedahostelwarden.data.sync.SyncManager
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class LocalFirstHostelRepository(private val context: Context) : HostelRepository, MessRepository {

    companion object {
        private val CANONICAL_DAYS = setOf(
            "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"
        )

        private fun timestampToMillis(raw: Any?): Long? {
            return when (raw) {
                is Timestamp -> raw.toDate().time
                is java.util.Date -> raw.time
                is Long -> raw
                is Number -> raw.toLong()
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

    val hostelFlow: StateFlow<Hostel?> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(null)
            else db.hostelDao().getHostelFlow(hostelId).map { it?.toDomain() }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    override val hostel: StateFlow<Hostel?> = hostelFlow

    val roomsFlow: StateFlow<List<Room>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.roomDao().getRoomsFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val rooms: StateFlow<List<Room>> = roomsFlow

    val contactsFlow: StateFlow<List<HostelContact>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.contactDao().getContactsFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val contacts: StateFlow<List<HostelContact>> = contactsFlow

    val messMenuFlow: StateFlow<List<MessMenu>> = _currentHostelId
        .flatMapLatest { hostelId ->
            if (hostelId.isBlank()) flowOf(emptyList())
            else db.messMenuDao().getMessMenuFlow(hostelId).map { list -> list.map { it.toDomain() } }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val messMenu: StateFlow<List<MessMenu>> = messMenuFlow

    private var hostelListener: ListenerRegistration? = null
    private var roomsListener: ListenerRegistration? = null
    private var contactsListener: ListenerRegistration? = null
    private var messListener: ListenerRegistration? = null

    fun setHostelId(hostelId: String) {
        if (hostelId.isBlank() || _currentHostelId.value == hostelId) return
        _currentHostelId.value = hostelId
        startCloudListeners(hostelId)
    }

    private fun startCloudListeners(hostelId: String) {
        if (hostelId.isBlank()) return
        hostelListener?.remove()
        roomsListener?.remove()
        contactsListener?.remove()
        messListener?.remove()

        // 1. Hostel listener
        hostelListener = firestore.collection("hostels")
            .document(hostelId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val local = db.hostelDao().getHostelById(hostelId)
                    if (local != null && local.syncState != "SYNCED") return@launch

                    val hostelEntity = HostelEntity(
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
                        totalStudents = (snapshot.getLong("totalStudents") ?: 0L).toInt(),
                        totalRooms = (snapshot.getLong("totalRooms") ?: 0L).toInt(),
                        totalFloors = (snapshot.getLong("totalFloors") ?: 1L).toInt(),
                        occupancyPercentage = (snapshot.getLong("occupancyPercentage") ?: 0L).toInt(),
                        isActive = snapshot.getBoolean("isActive") ?: true,
                        syncState = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    db.hostelDao().insertHostel(hostelEntity)
                }
            }

        // 2. Rooms listener
        roomsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("rooms")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val existingLocal = db.roomDao().getRoomsForHostel(hostelId).associateBy { it.roomId }
                    val remoteIds = HashSet<String>()
                    val toUpsert = mutableListOf<RoomEntity>()

                    for (doc in snapshot.documents) {
                        val rId = doc.id
                        remoteIds.add(rId)
                        val local = existingLocal[rId]
                        if (local != null && local.syncState != "SYNCED") continue

                        val rNum = doc.getString("roomNumber") ?: ""
                        if (rNum.isBlank()) continue
                        val fl = doc.getString("floor") ?: ""
                        val cap = (doc.getLong("capacity") ?: 4L).toInt()
                        val norm = RoomUtils.normalizeRoomNumber(rNum)

                        toUpsert.add(
                            RoomEntity(
                                roomId = rId,
                                hostelId = hostelId,
                                roomNumber = RoomUtils.formatRoomNumber(rNum),
                                normalizedRoomNumber = norm,
                                floor = fl,
                                capacity = cap,
                                occupied = local?.occupied ?: 0,
                                syncState = "SYNCED",
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                    }

                    db.withTransaction {
                        if (toUpsert.isNotEmpty()) {
                            db.roomDao().insertRooms(toUpsert)
                        }
                        if (!snapshot.metadata.isFromCache) {
                            for ((localId, localRoom) in existingLocal) {
                                if (localId !in remoteIds && localRoom.syncState == "SYNCED") {
                                    db.roomDao().deleteRoom(localId)
                                }
                            }
                        }
                    }
                }
            }

        // 3. Contacts listener
        contactsListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("contacts")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val existingLocal = db.contactDao().getContactsForHostel(hostelId).associateBy { it.contactId }
                    val remoteIds = HashSet<String>()
                    val toUpsert = mutableListOf<HostelContactEntity>()

                    for (doc in snapshot.documents) {
                        val id = doc.id
                        remoteIds.add(id)
                        val local = existingLocal[id]
                        if (local != null && local.syncState != "SYNCED") continue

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
                        val createdAt = timestampToMillis(doc.get("createdAt")) ?: local?.createdAt ?: System.currentTimeMillis()
                        val updatedAt = timestampToMillis(doc.get("updatedAt")) ?: createdAt

                        toUpsert.add(
                            HostelContactEntity(
                                contactId = id,
                                hostelId = hostelId,
                                name = name,
                                title = title,
                                role = role,
                                department = dept,
                                phone = ph,
                                phoneNumber = ph,
                                email = em,
                                description = desc,
                                isEmergency = isEm,
                                isActive = act,
                                priority = prio,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                syncState = "SYNCED",
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                    }

                    db.withTransaction {
                        if (toUpsert.isNotEmpty()) {
                            db.contactDao().insertContacts(toUpsert)
                        }
                        if (!snapshot.metadata.isFromCache) {
                            for ((localId, localContact) in existingLocal) {
                                if (localId !in remoteIds && localContact.syncState == "SYNCED") {
                                    db.contactDao().deleteContact(localId)
                                }
                            }
                        }
                    }
                }
            }

        // 4. Mess Menu listener
        messListener = firestore.collection("hostels")
            .document(hostelId)
            .collection("messMenus")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (_currentHostelId.value != hostelId) return@addSnapshotListener

                scope.launch {
                    val existingLocal = db.messMenuDao().getMessMenuForHostel(hostelId).associateBy { it.menuId }
                    val remoteIds = HashSet<String>()
                    val toUpsert = mutableListOf<MessMenuEntity>()

                    for (doc in snapshot.documents) {
                        val id = doc.id
                        val dayStr = (doc.getString("dayOfWeek") ?: id).trim().uppercase()
                        remoteIds.add(id)
                        remoteIds.add(dayStr)
                        val local = existingLocal[id] ?: existingLocal[dayStr]
                        if (local != null && local.syncState != "SYNCED") continue

                        val b = doc.getString("breakfast") ?: ""
                        val l = doc.getString("lunch") ?: ""
                        val d = doc.getString("dinner") ?: ""
                        val note = doc.getString("specialNote") ?: ""
                        val pub = doc.getBoolean("isPublished") ?: false
                        val creator = doc.getString("createdBy") ?: "Warden"
                        val createdAt = timestampToMillis(doc.get("createdAt")) ?: local?.createdAt ?: System.currentTimeMillis()
                        val updatedAt = timestampToMillis(doc.get("updatedAt")) ?: createdAt

                        toUpsert.add(
                            MessMenuEntity(
                                menuId = dayStr.ifBlank { id },
                                dayOfWeek = dayStr,
                                hostelId = hostelId,
                                breakfast = b,
                                lunch = l,
                                dinner = d,
                                specialNote = note,
                                isPublished = pub,
                                createdBy = creator,
                                createdAt = createdAt,
                                updatedAt = updatedAt,
                                syncState = "SYNCED",
                                lastSyncedAt = System.currentTimeMillis()
                            )
                        )
                    }

                    db.withTransaction {
                        if (toUpsert.isNotEmpty()) {
                            db.messMenuDao().insertMessMenus(toUpsert)
                        }
                        if (!snapshot.metadata.isFromCache) {
                            for ((localId, localMenu) in existingLocal) {
                                if (localId !in remoteIds && localMenu.syncState == "SYNCED") {
                                    db.messMenuDao().deleteMessMenu(localId)
                                }
                            }
                        }
                    }
                }
            }
    }

    fun stopCloudListeners() {
        hostelListener?.remove()
        roomsListener?.remove()
        contactsListener?.remove()
        messListener?.remove()
        hostelListener = null
        roomsListener = null
        contactsListener = null
        messListener = null
        _currentHostelId.value = ""
    }

    override fun getRoomById(roomId: String): Room? {
        return rooms.value.find { it.roomId == roomId }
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
    ): Result<Hostel> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext Result.failure(Exception("Not authenticated."))
        if (user.isAnonymous) return@withContext Result.failure(Exception("Anonymous users cannot create hostels."))

        val existingWarden = db.wardenDao().getWardenById(user.uid)
        if (!existingWarden?.hostelId.isNullOrBlank()) {
            return@withContext Result.failure(Exception("A hostel is already assigned to this account."))
        }

        val trimmedName = name.trim()
        val trimmedAddress = address.trim()
        val trimmedCity = city.trim()
        val trimmedState = state.trim()
        val trimmedPin = pinCode.trim()
        if (trimmedName.isBlank()) return@withContext Result.failure(Exception("Hostel name is required."))
        if (floors <= 0 || roomsCount <= 0) return@withContext Result.failure(Exception("Floors and rooms must be greater than 0."))

        val hostelId = "HOSTEL_${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
        val resolvedWardenName = existingWarden?.name?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: "Warden"

        val newHostel = Hostel(
            hostelId = hostelId,
            name = trimmedName,
            location = location.trim().ifBlank { trimmedAddress },
            address = trimmedAddress,
            city = trimmedCity,
            state = trimmedState,
            pinCode = trimmedPin,
            description = description.trim(),
            wardenId = user.uid,
            wardenName = resolvedWardenName,
            totalFloors = floors,
            totalRooms = roomsCount,
            totalStudents = 0,
            occupancyPercentage = 0,
            isActive = true
        )

        val roomsPerFloor = (roomsCount / floors).coerceAtLeast(1)
        val roomList = mutableListOf<RoomEntity>()
        for (f in 1..floors) {
            for (r in 1..roomsPerFloor) {
                val rNo = "${f}${if (r < 10) "0$r" else "$r"}"
                val norm = RoomUtils.normalizeRoomNumber(rNo)
                roomList.add(
                    RoomEntity(
                        roomId = "ROOM_$norm",
                        hostelId = hostelId,
                        roomNumber = RoomUtils.formatRoomNumber(rNo),
                        normalizedRoomNumber = norm,
                        floor = "Floor $f",
                        capacity = 2,
                        occupied = 0,
                        syncState = "PENDING_INSERT"
                    )
                )
            }
        }

        db.withTransaction {
            db.hostelDao().insertHostel(newHostel.toEntity(syncState = "PENDING_INSERT"))
            db.roomDao().insertRooms(roomList)
            if (existingWarden != null) {
                db.wardenDao().insertWarden(existingWarden.copy(hostelId = hostelId, hostelName = trimmedName))
            }
            SyncManager.enqueueInTransaction(db, "HOSTEL", hostelId, "INSERT", hostelId)
            for (room in roomList) {
                SyncManager.enqueueInTransaction(db, "ROOM", room.roomId, "INSERT", hostelId)
            }
        }
        SyncManager.triggerOneTimeSync(context)

        _currentHostelId.value = hostelId
        FirebaseAuthRepository.onHostelCreated(hostelId)
        try {
            UserPreferencesRepository(context).saveUserSession(user.email ?: "", hostelId)
        } catch (_: Exception) {}

        Result.success(newHostel)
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val current = hostel.value ?: return@withContext Result.failure(Exception("No hostel found."))

        val updated = current.copy(
            name = name.trim(),
            location = location.trim(),
            address = address.trim(),
            city = city.trim(),
            state = state.trim(),
            pinCode = pinCode.trim(),
            description = description.trim()
        )

        db.withTransaction {
            db.hostelDao().updateHostel(updated.toEntity(syncState = "PENDING_UPDATE"))
            SyncManager.enqueueInTransaction(db, "HOSTEL", current.hostelId, "UPDATE", current.hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun loadHostelForWarden(context: Context, hostelId: String): Result<Hostel> = withContext(Dispatchers.IO) {
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Invalid hostel ID."))
        setHostelId(hostelId)

        val localHostel = db.hostelDao().getHostelById(hostelId)
        if (localHostel != null) {
            Result.success(localHostel.toDomain())
        } else {
            Result.failure(Exception("Hostel document not found."))
        }
    }

    override suspend fun addRoom(roomNumber: String, floor: String, capacity: Int): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val valError = RoomUtils.validateRoomAndFloor(roomNumber, floor)
        if (valError != null) return@withContext Result.failure(Exception(valError))
        if (capacity <= 0) return@withContext Result.failure(Exception("Capacity must be greater than 0."))

        val norm = RoomUtils.normalizeRoomNumber(roomNumber)
        val formatted = RoomUtils.formatRoomNumber(roomNumber)
        val roomId = "ROOM_$norm"

        if (db.roomDao().getRoomById(roomId)?.hostelId == hostelId) {
            return@withContext Result.failure(Exception("Room '$formatted' already exists."))
        }

        val newRoom = RoomEntity(
            roomId = roomId,
            hostelId = hostelId,
            roomNumber = formatted,
            normalizedRoomNumber = norm,
            floor = floor.trim(),
            capacity = capacity,
            occupied = 0,
            syncState = "PENDING_INSERT"
        )

        db.withTransaction {
            db.roomDao().insertRoom(newRoom)
            SyncManager.enqueueInTransaction(db, "ROOM", newRoom.roomId, "INSERT", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun updateRoom(
        roomId: String,
        oldRoomNumber: String,
        newRoomNumber: String,
        newFloor: String,
        newCapacity: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        val room = db.roomDao().getRoomById(roomId) ?: return@withContext Result.failure(Exception("Room not found."))
        if (newCapacity <= 0) return@withContext Result.failure(Exception("Capacity must be greater than 0."))

        val norm = RoomUtils.normalizeRoomNumber(newRoomNumber)
        val formatted = RoomUtils.formatRoomNumber(newRoomNumber)

        val occupants = db.studentDao().getStudentsForHostel(hostelId).filter {
            RoomUtils.normalizeRoomNumber(it.roomNumber) == RoomUtils.normalizeRoomNumber(oldRoomNumber)
        }
        if (newCapacity < occupants.size) {
            return@withContext Result.failure(Exception("Cannot reduce capacity below current occupied count (${occupants.size})."))
        }

        val updated = room.copy(
            roomNumber = formatted,
            normalizedRoomNumber = norm,
            floor = newFloor.trim(),
            capacity = newCapacity,
            syncState = "PENDING_UPDATE"
        )

        db.withTransaction {
            db.roomDao().updateRoom(updated)
            SyncManager.enqueueInTransaction(db, "ROOM", roomId, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun deleteRoom(roomId: String, roomNumber: String): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        val norm = RoomUtils.normalizeRoomNumber(roomNumber)
        val occupants = db.studentDao().getStudentsForHostel(hostelId).count {
            RoomUtils.normalizeRoomNumber(it.roomNumber) == norm
        }
        if (occupants > 0) {
            return@withContext Result.failure(Exception("Cannot delete room '$roomNumber' because it has $occupants student(s)."))
        }

        db.withTransaction {
            db.roomDao().deleteRoom(roomId)
            SyncManager.enqueueInTransaction(db, "ROOM", roomId, "DELETE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))
        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        if (trimmedName.isBlank()) return@withContext Result.failure(Exception("Contact name is required."))
        if (trimmedPhone.isBlank()) return@withContext Result.failure(Exception("Phone number is required."))

        val contactId = "C_${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
        val now = System.currentTimeMillis()

        val contact = HostelContactEntity(
            contactId = contactId,
            hostelId = hostelId,
            name = trimmedName,
            role = role.trim(),
            department = department.trim(),
            phone = trimmedPhone,
            phoneNumber = trimmedPhone,
            email = email.trim(),
            isEmergency = isEmergency,
            isActive = isActive,
            createdAt = now,
            updatedAt = now,
            syncState = "PENDING_INSERT"
        )

        db.withTransaction {
            db.contactDao().insertContact(contact)
            SyncManager.enqueueInTransaction(db, "CONTACT", contactId, "INSERT", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun updateContact(contact: HostelContact): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = contact.hostelId.ifBlank { _currentHostelId.value }
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val existing = db.contactDao().getContactById(contact.contactId)
        val phoneVal = contact.phone.ifBlank { contact.phoneNumber }.trim()
        val entity = contact.copy(
            hostelId = hostelId,
            phone = phoneVal,
            phoneNumber = phoneVal,
            createdAt = existing?.createdAt ?: contact.createdAt
        ).toEntity(syncState = "PENDING_UPDATE")

        db.withTransaction {
            db.contactDao().updateContact(entity)
            SyncManager.enqueueInTransaction(db, "CONTACT", contact.contactId, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun deleteContact(contactId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = db.contactDao().getContactById(contactId)
        val hostelId = existing?.hostelId?.ifBlank { _currentHostelId.value } ?: _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        db.withTransaction {
            db.contactDao().deleteContact(contactId)
            SyncManager.enqueueInTransaction(db, "CONTACT", contactId, "DELETE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun updateMenuForDay(
        dayOfWeek: String,
        breakfast: String,
        lunch: String,
        snacks: String,
        dinner: String,
        specialNote: String,
        isPublished: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val dayKey = dayOfWeek.trim().uppercase()
        if (dayKey !in CANONICAL_DAYS) {
            return@withContext Result.failure(Exception("Invalid day of week: $dayOfWeek"))
        }

        val existing = db.messMenuDao().getMessMenuByDay(hostelId, dayKey)
        val now = System.currentTimeMillis()
        val menuEntity = MessMenuEntity(
            menuId = dayKey,
            dayOfWeek = dayKey,
            hostelId = hostelId,
            breakfast = breakfast.trim(),
            lunch = lunch.trim(),
            dinner = dinner.trim(),
            specialNote = specialNote.trim(),
            isPublished = isPublished,
            createdBy = existing?.createdBy?.ifBlank { auth.currentUser?.uid ?: "Warden" } ?: (auth.currentUser?.uid ?: "Warden"),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncState = "PENDING_UPDATE"
        )

        db.withTransaction {
            db.messMenuDao().insertMessMenu(menuEntity)
            SyncManager.enqueueInTransaction(db, "MESS_MENU", dayKey, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun togglePublishMessMenu(menuId: String, publish: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val existing = db.messMenuDao().getMessMenuByDay(hostelId, menuId)
            ?: db.messMenuDao().getMessMenuForHostel(hostelId).find { it.menuId == menuId }
            ?: return@withContext Result.failure(Exception("Mess menu not found."))

        val canonicalDay = existing.dayOfWeek.trim().uppercase().ifBlank { menuId.trim().uppercase() }
        val updated = existing.copy(
            menuId = canonicalDay,
            dayOfWeek = canonicalDay,
            isPublished = publish,
            updatedAt = System.currentTimeMillis(),
            syncState = "PENDING_UPDATE"
        )
        db.withTransaction {
            db.messMenuDao().insertMessMenu(updated)
            SyncManager.enqueueInTransaction(db, "MESS_MENU", canonicalDay, "UPDATE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }

    override suspend fun deleteMessMenu(menuId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val hostelId = _currentHostelId.value
        if (hostelId.isBlank()) return@withContext Result.failure(Exception("Hostel ID missing."))

        val canonicalDay = menuId.trim().uppercase()
        db.withTransaction {
            db.messMenuDao().deleteMessMenu(menuId)
            if (canonicalDay != menuId) {
                db.messMenuDao().deleteMessMenu(canonicalDay)
            }
            SyncManager.enqueueInTransaction(db, "MESS_MENU", canonicalDay, "DELETE", hostelId)
        }
        SyncManager.triggerOneTimeSync(context)
        Result.success(Unit)
    }
}
