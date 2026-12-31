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
import com.devesh.vedahostelwarden.data.util.HostelCodeGenerator
import com.devesh.vedahostelwarden.data.util.RoomUtils
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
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

    private val _hostelCodeActive = MutableStateFlow<Boolean?>(null)
    val hostelCodeActive: StateFlow<Boolean?> = _hostelCodeActive.asStateFlow()

    // Reactive Room queue counters; these do not add Firestore reads.
    val pendingSyncCount: StateFlow<Int> = db.syncQueueDao().getPendingCountFlow()
        .stateIn(scope, SharingStarted.Eagerly, 0)
    val failedSyncCount: StateFlow<Int> = db.syncQueueDao().getFailedCountFlow()
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val retryableFailedSyncCount: StateFlow<Int> = db.syncQueueDao().getRetryableFailedCountFlow()
        .stateIn(scope, SharingStarted.Eagerly, 0)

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
                        hostelCode = snapshot.getString("hostelCode") ?: "",
                        isActive = snapshot.getBoolean("isActive") ?: true,
                        syncState = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    db.hostelDao().insertHostel(hostelEntity)
                    if (hostelEntity.hostelCode.isNotBlank()) {
                        refreshHostelCodeStatusFor(hostelEntity.hostelCode)
                    } else {
                        _hostelCodeActive.value = null
                    }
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
        _hostelCodeActive.value = null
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

        val trimmedName = name.trim()
        val trimmedAddress = address.trim()
        val trimmedCity = city.trim()
        val trimmedState = state.trim()
        val trimmedPin = pinCode.trim()
        if (trimmedName.isBlank()) return@withContext Result.failure(Exception("Hostel name is required."))
        if (floors <= 0 || roomsCount <= 0) return@withContext Result.failure(Exception("Floors and rooms must be greater than 0."))

        try {
            // Check server authoritatively first so we never create duplicate hostels or regenerate codes
            val wardenRef = firestore.collection("wardens").document(user.uid)
            val wardenSnap = wardenRef.get(Source.SERVER).await()
            val existingOwnedQuery = firestore.collection("hostels")
                .whereEqualTo("createdBy", user.uid)
                .limit(1)
                .get(Source.SERVER)
                .await()

            if (!existingOwnedQuery.isEmpty) {
                val doc = existingOwnedQuery.documents[0]
                val existingHostel = Hostel(
                    hostelId = doc.id,
                    name = doc.getString("name") ?: trimmedName,
                    location = doc.getString("location") ?: "",
                    address = doc.getString("address") ?: "",
                    city = doc.getString("city") ?: "",
                    state = doc.getString("state") ?: "",
                    pinCode = doc.getString("pinCode") ?: "",
                    description = doc.getString("description") ?: "",
                    wardenId = doc.getString("createdBy") ?: user.uid,
                    wardenName = doc.getString("wardenName") ?: wardenSnap.getString("name") ?: "Warden",
                    totalFloors = (doc.getLong("totalFloors") ?: 1L).toInt(),
                    totalRooms = (doc.getLong("totalRooms") ?: 0L).toInt(),
                    totalStudents = (doc.getLong("totalStudents") ?: 0L).toInt(),
                    occupancyPercentage = (doc.getLong("occupancyPercentage") ?: 0L).toInt(),
                    hostelCode = doc.getString("hostelCode") ?: "",
                    isActive = doc.getBoolean("isActive") ?: true
                )

                if (wardenSnap.getString("hostelId") != existingHostel.hostelId) {
                    wardenRef.update(
                        mapOf(
                            "hostelId" to existingHostel.hostelId,
                            "hostelName" to existingHostel.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                db.hostelDao().insertHostel(existingHostel.toEntity(syncState = "SYNCED"))
                _currentHostelId.value = existingHostel.hostelId
                startCloudListeners(existingHostel.hostelId)
                FirebaseAuthRepository.onHostelCreated(existingHostel.hostelId, existingHostel.name)
                try {
                    UserPreferencesRepository(context).saveUserSession(user.email ?: "", existingHostel.hostelId)
                } catch (_: Exception) {}
                if (existingHostel.hostelCode.isNotBlank()) {
                    refreshHostelCodeStatusFor(existingHostel.hostelCode)
                }
                return@withContext Result.success(existingHostel)
            }

            val existingLocalWarden = db.wardenDao().getWardenById(user.uid)
            val resolvedWardenName = wardenSnap.getString("name")?.takeIf { it.isNotBlank() }
                ?: existingLocalWarden?.name?.takeIf { it.isNotBlank() }
                ?: user.displayName?.takeIf { it.isNotBlank() }
                ?: "Warden"

            val hostelId = "HOSTEL_${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
            val hostelCode = findAvailableHostelCode(trimmedName)
            val hostelRef = firestore.collection("hostels").document(hostelId)

            val hostelData = hashMapOf<String, Any?>(
                "hostelId" to hostelId,
                "name" to trimmedName,
                "location" to location.trim().ifBlank { trimmedAddress },
                "address" to trimmedAddress,
                "city" to trimmedCity,
                "state" to trimmedState,
                "pinCode" to trimmedPin,
                "description" to description.trim(),
                "createdBy" to user.uid,
                "wardenId" to user.uid,
                "wardenName" to resolvedWardenName,
                "hostelCode" to hostelCode,
                "totalFloors" to floors,
                "totalRooms" to roomsCount,
                "totalStudents" to 0,
                "occupancyPercentage" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "isActive" to true
            )

            // Commit hostel + warden link atomically on server BEFORE updating local Room state
            // so reopening the app never bounces back to the setup screen.
            val batch = firestore.batch()
            batch.set(hostelRef, hostelData)
            batch.update(
                wardenRef,
                mapOf(
                    "hostelId" to hostelId,
                    "hostelName" to trimmedName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Register hostelCodes/{CODE} AFTER hostel creation so isHostelWarden passes
            val codePublished = try {
                firestore.collection("hostelCodes").document(hostelCode).set(
                    hashMapOf<String, Any>(
                        "code" to hostelCode,
                        "hostelId" to hostelId,
                        "hostelName" to trimmedName,
                        "wardenName" to resolvedWardenName,
                        "isActive" to true,
                        "createdBy" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            } catch (codeErr: Exception) {
                android.util.Log.e("LocalFirstHostelRepo", "Failed publishing hostelCodes/$hostelCode: ${codeErr.message}", codeErr)
                false
            }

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
                hostelCode = hostelCode,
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
                db.hostelDao().insertHostel(newHostel.toEntity(syncState = "SYNCED"))
                db.roomDao().insertRooms(roomList)
                if (existingLocalWarden != null) {
                    db.wardenDao().insertWarden(existingLocalWarden.copy(hostelId = hostelId, hostelName = trimmedName))
                }
                for (room in roomList) {
                    SyncManager.enqueueInTransaction(db, "ROOM", room.roomId, "INSERT", hostelId)
                }
            }
            SyncManager.triggerOneTimeSync(context)

            _currentHostelId.value = hostelId
            _hostelCodeActive.value = if (codePublished) true else false
            startCloudListeners(hostelId)
            FirebaseAuthRepository.onHostelCreated(hostelId, trimmedName)
            try {
                UserPreferencesRepository(context).saveUserSession(user.email ?: "", hostelId)
            } catch (_: Exception) {}

            Result.success(newHostel)
        } catch (e: Exception) {
            android.util.Log.e("LocalFirstHostelRepo", "createHostel failed: ${e.message}", e)
            Result.failure(
                Exception(
                    e.message?.takeIf { it.isNotBlank() }
                        ?: "Failed to create hostel. Check your internet connection and try again."
                )
            )
        }
    }

    private suspend fun findAvailableHostelCode(hostelName: String, maxAttempts: Int = 5): String {
        repeat(maxAttempts) {
            val candidate = HostelCodeGenerator.generate(hostelName)
            val snap = firestore.collection("hostelCodes").document(candidate).get().await()
            if (!snap.exists()) return candidate
        }
        throw IllegalStateException("Could not generate a unique hostel code. Please try again.")
    }

    private suspend fun refreshHostelCodeStatusFor(code: String) {
        val normalized = HostelCodeGenerator.normalize(code)
        if (normalized.isBlank()) {
            _hostelCodeActive.value = null
            return
        }
        try {
            val snap = firestore.collection("hostelCodes").document(normalized).get().await()
            _hostelCodeActive.value = if (snap.exists()) {
                snap.getBoolean("isActive") ?: false
            } else {
                false
            }
        } catch (_: Exception) {
            // Leave current cached status unchanged when offline
        }
    }

    suspend fun refreshHostelCodeStatus() = withContext(Dispatchers.IO) {
        val code = hostel.value?.hostelCode.orEmpty()
        refreshHostelCodeStatusFor(code)
    }

    suspend fun generateOrBackfillHostelCode(): Result<String> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext Result.failure(Exception("Not authenticated. Please sign in again."))
        if (user.isAnonymous) return@withContext Result.failure(Exception("Anonymous users cannot manage hostel codes."))

        val current = hostel.value ?: return@withContext Result.failure(Exception("No active hostel found."))
        val existingCode = HostelCodeGenerator.normalize(current.hostelCode)

        return@withContext try {
            if (existingCode.isNotBlank() && HostelCodeGenerator.isValid(existingCode)) {
                val existingRef = firestore.collection("hostelCodes").document(existingCode)
                val existingSnap = existingRef.get().await()
                if (!existingSnap.exists()) {
                    existingRef.set(
                        hashMapOf<String, Any>(
                            "code" to existingCode,
                            "hostelId" to current.hostelId,
                            "hostelName" to current.name,
                            "wardenName" to current.wardenName,
                            "isActive" to true,
                            "createdBy" to user.uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    _hostelCodeActive.value = true
                } else if (existingSnap.getString("hostelId") == current.hostelId) {
                    _hostelCodeActive.value = existingSnap.getBoolean("isActive") ?: true
                } else {
                    // Existing code collides with a different hostel; generate a fresh unique one
                    return@withContext writeNewHostelCode(user.uid, current)
                }
                return@withContext Result.success(existingCode)
            }

            writeNewHostelCode(user.uid, current)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Failed to generate hostel code. Check your internet connection."))
        }
    }

    private suspend fun writeNewHostelCode(ownerUid: String, current: Hostel): Result<String> {
        val newCode = findAvailableHostelCode(current.name)
        val hostelRef = firestore.collection("hostels").document(current.hostelId)
        val codeRef = firestore.collection("hostelCodes").document(newCode)

        val codeData = hashMapOf<String, Any>(
            "code" to newCode,
            "hostelId" to current.hostelId,
            "hostelName" to current.name,
            "wardenName" to current.wardenName,
            "isActive" to true,
            "createdBy" to ownerUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val batch = firestore.batch()
        batch.set(codeRef, codeData)
        batch.update(
            hostelRef,
            mapOf(
                "hostelCode" to newCode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        val updatedLocal = current.copy(hostelCode = newCode)
        db.hostelDao().updateHostel(updatedLocal.toEntity(syncState = "SYNCED"))
        _hostelCodeActive.value = true
        return Result.success(newCode)
    }

    suspend fun setHostelCodeActive(isActive: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext Result.failure(Exception("Not authenticated. Please sign in again."))
        if (user.isAnonymous) return@withContext Result.failure(Exception("Anonymous users cannot manage hostel codes."))

        val current = hostel.value ?: return@withContext Result.failure(Exception("No active hostel found."))
        val code = HostelCodeGenerator.normalize(current.hostelCode)
        if (code.isBlank() || !HostelCodeGenerator.isValid(code)) {
            return@withContext Result.failure(Exception("Generate a hostel code first."))
        }

        return@withContext try {
            firestore.collection("hostelCodes").document(code).set(
                hashMapOf<String, Any>(
                    "code" to code,
                    "hostelId" to current.hostelId,
                    "hostelName" to current.name,
                    "wardenName" to current.wardenName,
                    "isActive" to isActive,
                    "createdBy" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            _hostelCodeActive.value = isActive
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Failed to update hostel code status. Check your internet connection."))
        }
    }

    suspend fun regenerateHostelCode(): Result<String> = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext Result.failure(Exception("Not authenticated. Please sign in again."))
        if (user.isAnonymous) return@withContext Result.failure(Exception("Anonymous users cannot manage hostel codes."))

        val current = hostel.value ?: return@withContext Result.failure(Exception("No active hostel found."))
        val oldCode = HostelCodeGenerator.normalize(current.hostelCode)

        return@withContext try {
            val newCode = findAvailableHostelCode(current.name)
            val hostelRef = firestore.collection("hostels").document(current.hostelId)
            val newCodeRef = firestore.collection("hostelCodes").document(newCode)

            val batch = firestore.batch()
            if (oldCode.isNotBlank() && oldCode != newCode && HostelCodeGenerator.isValid(oldCode)) {
                val oldCodeRef = firestore.collection("hostelCodes").document(oldCode)
                batch.set(
                    oldCodeRef,
                    hashMapOf<String, Any>(
                        "code" to oldCode,
                        "hostelId" to current.hostelId,
                        "hostelName" to current.name,
                        "wardenName" to current.wardenName,
                        "isActive" to false,
                        "createdBy" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                newCodeRef,
                hashMapOf<String, Any>(
                    "code" to newCode,
                    "hostelId" to current.hostelId,
                    "hostelName" to current.name,
                    "wardenName" to current.wardenName,
                    "isActive" to true,
                    "createdBy" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                hostelRef,
                mapOf(
                    "hostelCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val updatedLocal = current.copy(hostelCode = newCode)
            db.hostelDao().updateHostel(updatedLocal.toEntity(syncState = "SYNCED"))
            _hostelCodeActive.value = true
            Result.success(newCode)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Failed to regenerate hostel code. Check your internet connection."))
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
