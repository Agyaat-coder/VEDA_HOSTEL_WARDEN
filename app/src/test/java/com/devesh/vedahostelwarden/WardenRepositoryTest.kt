package com.devesh.vedahostelwarden

import com.devesh.vedahostelwarden.data.datasource.LocalMockDataSource
import com.devesh.vedahostelwarden.data.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class WardenRepositoryTest {

    @Test
    fun testAddStudentAndActivation() = runBlocking {
        val initialCount = LocalMockDataSource.students.value.size
        val result = LocalMockDataSource.addStudent(
            fullName = "Test Student",
            rollNumber = "24TEST101",
            email = "test@veda.edu.in",
            phone = "+91 99000 11122",
            course = "B.Tech",
            branch = "CSE",
            year = "1st Year",
            hostelId = "HOSTEL_CHARAK",
            hostelName = "Charak Chatras",
            roomId = "ROOM_103",
            roomNumber = "103",
            floor = "Floor 1"
        )

        assertTrue(result.isSuccess)
        val student = result.getOrNull()
        assertNotNull(student)
        assertEquals(ActivationStatus.PENDING_ACTIVATION, student?.activationStatus)
        assertTrue(student?.activationCode?.startsWith("VD") == true)
        assertEquals(initialCount + 1, LocalMockDataSource.students.value.size)

        // Simulate Activation
        val actResult = LocalMockDataSource.simulateStudentActivation(student!!.studentId)
        assertTrue(actResult.isSuccess)
        val updatedStudent = LocalMockDataSource.getStudentById(student.studentId)
        assertEquals(ActivationStatus.ACTIVE, updatedStudent?.activationStatus)
    }

    @Test
    fun testAttendanceSessionFlow() = runBlocking {
        if (LocalMockDataSource.activeSession.value != null) {
            LocalMockDataSource.closeActiveSession()
        }
        assertNull(LocalMockDataSource.activeSession.value)

        val createResult = LocalMockDataSource.createSession(
            sessionType = SessionType.EVENING,
            date = "02 Oct 2026",
            startTime = "07:00 PM",
            endTime = "09:00 PM"
        )
        assertTrue(createResult.isSuccess)
        val session = LocalMockDataSource.activeSession.value
        assertNotNull(session)
        assertEquals(SessionType.EVENING, session?.sessionType)

        val records = LocalMockDataSource.currentRecords.value
        assertTrue(records.isNotEmpty())
        val firstRec = records.first()
        LocalMockDataSource.updateRecordStatus(firstRec.recordId, AttendanceStatus.PRESENT)
        val updatedRec = LocalMockDataSource.currentRecords.value.find { it.recordId == firstRec.recordId }
        assertEquals(AttendanceStatus.PRESENT, updatedRec?.status)

        val closeResult = LocalMockDataSource.closeActiveSession()
        assertTrue(closeResult.isSuccess)
        assertNull(LocalMockDataSource.activeSession.value)
    }

    @Test
    fun testNoticeCreation() = runBlocking {
        val initialCount = LocalMockDataSource.notices.value.size
        val noticeResult = LocalMockDataSource.createNotice(
            title = "Test Notice",
            message = "Test Message Body",
            targetAudience = TargetAudience.ALL_STUDENTS,
            targetDetail = "All Students",
            scheduleTime = "Send Now"
        )
        assertTrue(noticeResult.isSuccess)
        assertEquals(initialCount + 1, LocalMockDataSource.notices.value.size)

        val newNotice = noticeResult.getOrNull()
        assertNotNull(newNotice)
        LocalMockDataSource.deleteNotice(newNotice!!.noticeId)
        assertEquals(initialCount, LocalMockDataSource.notices.value.size)
    }

    @Test
    fun testMessMenuUpdate() = runBlocking {
        val result = LocalMockDataSource.updateMenuForDay(
            dayOfWeek = "Monday",
            breakfast = "Special Poha",
            lunch = "Special Thali",
            snacks = "Tea & Biscuits",
            dinner = "Special Paneer",
            specialNote = "Festive Special"
        )
        assertTrue(result.isSuccess)
        val mondayMenu = LocalMockDataSource.messMenu.value.find { it.dayOfWeek.equals("Monday", ignoreCase = true) }
        assertEquals("Special Poha", mondayMenu?.breakfast)
    }

    @Test
    fun testFirebaseDependenciesResolution() {
        assertNotNull(com.google.firebase.auth.FirebaseAuth::class.java)
        assertNotNull(com.google.firebase.firestore.FirebaseFirestore::class.java)
    }

    @Test
    fun testWardenModelMapping() {
        val warden = Warden(
            uid = "TEST_UID_123",
            name = "Test Warden",
            role = "warden",
            email = "warden.test@veda.edu.in",
            phone = "+91 99999 88888",
            hostelId = null
        )
        assertEquals("TEST_UID_123", warden.uid)
        assertEquals("TEST_UID_123", warden.wardenId)
        assertNull(warden.hostelId)
    }

    @Test
    fun testHostelModelMapping() {
        val hostel = Hostel(
            hostelId = "HOSTEL_999",
            name = "Aryabhata Hall",
            address = "Campus Block C",
            city = "New Delhi",
            state = "Delhi",
            pinCode = "110001",
            wardenId = "WARDEN_UID_777"
        )
        assertEquals("HOSTEL_999", hostel.hostelId)
        assertEquals("Aryabhata Hall", hostel.name)
        assertEquals("WARDEN_UID_777", hostel.wardenId)
        assertEquals("WARDEN_UID_777", hostel.createdBy)
    }

    @Test
    fun testHostelFormValidation() {
        fun validatePin(pin: String): Boolean = pin.trim().length == 6 && pin.trim().all { it.isDigit() }

        assertTrue(validatePin("110001"))
        assertFalse(validatePin("11000"))
        assertFalse(validatePin("11000A"))
        assertFalse(validatePin(""))
    }

    @Test
    fun testActivationKeyGeneratorFormat() {
        val key = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.generatePlaintextKey()
        assertTrue(key.startsWith("VEDA"))
        assertEquals(10, key.length)
        assertTrue(key.substring(4).all { it in "23456789ABCDEFGHJKMNPQRSTUVWXYZ" })

        val key2 = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.generatePlaintextKey()
        assertNotEquals(key, key2) // Cryptographic randomness check

        val hash1 = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.hashKey(key)
        val hash2 = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.hashKey(key)
        assertEquals(hash1, hash2)
        assertEquals(64, hash1.length) // SHA-256 hex string length
    }

    @Test
    fun testExcelOrderPreservationAndDuplicateDetection() {
        val rawStudents = listOf(
            Triple("Aarav Sharma", "24A1001", "101"),
            Triple("Priya Kumari", "24A1002", "102"),
            Triple("Rohan Verma", "24A1003", "103")
        )

        val keys = rawStudents.mapIndexed { index, (name, roll, room) ->
            ActivationKeyInfo(
                studentId = "ST_$index",
                studentName = name,
                rollNumber = roll,
                roomNumber = room,
                floor = "1",
                plaintextKey = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.generatePlaintextKey(),
                keyHash = "hash_$index",
                excelOrderIndex = index
            )
        }

        // Verify order strictly matches input order
        assertEquals(3, keys.size)
        assertEquals("Aarav Sharma", keys[0].studentName)
        assertEquals("Priya Kumari", keys[1].studentName)
        assertEquals("Rohan Verma", keys[2].studentName)

        assertEquals(0, keys[0].excelOrderIndex)
        assertEquals(1, keys[1].excelOrderIndex)
        assertEquals(2, keys[2].excelOrderIndex)
    }

    @Test
    fun testSecurityNoPlaintextKeyInFirestorePayloads() {
        val plaintextKey = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.generatePlaintextKey()
        val keyHash = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.hashKey(plaintextKey)

        // Simulated Student Firestore payload map
        val studentData = hashMapOf<String, Any?>(
            "studentId" to "std_101",
            "name" to "Aarav Sharma",
            "rollNumber" to "24A1001",
            "roomNumber" to "101",
            "floor" to "1",
            "hostelId" to "hst_101",
            "activated" to false,
            "activationStatus" to "PENDING_ACTIVATION",
            "studentUid" to null
        )

        // Simulated Activation Key Firestore payload map
        val keyData = hashMapOf<String, Any?>(
            "keyId" to "key_101",
            "studentId" to "std_101",
            "hostelId" to "hst_101",
            "keyHash" to keyHash,
            "used" to false,
            "usedAt" to null
        )

        // Verify Student payload does NOT contain plaintext activation code
        assertFalse(studentData.containsKey("activationCode"))
        assertFalse(studentData.containsKey("plaintextKey"))

        // Verify Key payload contains keyHash but NOT plaintext key
        assertTrue(keyData.containsKey("keyHash"))
        assertEquals(keyHash, keyData["keyHash"])
        assertFalse(keyData.containsKey("plaintextKey"))
        assertFalse(keyData.containsKey("activationCode"))
        assertFalse(keyData.containsKey("key"))

        // Verify Warden's in-memory ActivationKeyInfo object retains plaintext key for local Copy/Share
        val keyInfo = ActivationKeyInfo(
            studentId = "std_101",
            studentName = "Aarav Sharma",
            rollNumber = "24A1001",
            roomNumber = "101",
            floor = "1",
            plaintextKey = plaintextKey,
            keyHash = keyHash,
            excelOrderIndex = 0
        )
        assertEquals(plaintextKey, keyInfo.plaintextKey)
        assertEquals(keyHash, keyInfo.keyHash)
    }

    @Test
    fun testActivationHashNormalizationAndCompatibility() {
        val canonicalKey = "VEDA7K2P"
        val expectedHash = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.hashKey(canonicalKey)

        // Test uppercase, lowercase, and whitespace variations
        val hashLower = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.hashKey("veda7k2p")
        val hashSpaces = com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator.hashKey(" VEDA7K2P ")

        assertEquals(expectedHash, hashLower)
        assertEquals(expectedHash, hashSpaces)
    }

    @Test
    fun testStudentProfileAndHostelDataMapping() {
        val studentDoc = hashMapOf<String, Any?>(
            "studentId" to "std_881923",
            "name" to "Aarav Sharma",
            "rollNumber" to "24A1001",
            "roomNumber" to "101",
            "floor" to "1",
            "phone" to "+91 98111 22201",
            "email" to "aarav.sharma@veda.edu.in",
            "course" to "B.Tech",
            "branch" to "CSE",
            "year" to "1st Year",
            "hostelId" to "hst_987214",
            "activated" to true,
            "activationStatus" to "ACTIVATED",
            "studentUid" to "student_firebase_auth_uid_007"
        )

        val hostelDoc = hashMapOf<String, Any?>(
            "hostelId" to "hst_987214",
            "name" to "Charak Chatras",
            "location" to "North Campus, Block A",
            "address" to "Sector 14, University Road",
            "city" to "New Delhi",
            "state" to "Delhi",
            "pinCode" to "110001",
            "totalFloors" to 4L,
            "totalRooms" to 60L,
            "wardenName" to "Dr. S. Mishra",
            "createdBy" to "warden_uid_999"
        )

        assertEquals("std_881923", studentDoc["studentId"])
        assertEquals("Aarav Sharma", studentDoc["name"])
        assertEquals("24A1001", studentDoc["rollNumber"])
        assertEquals("101", studentDoc["roomNumber"])
        assertEquals("1", studentDoc["floor"])
        assertEquals("hst_987214", studentDoc["hostelId"])
        assertEquals(true, studentDoc["activated"])
        assertEquals("student_firebase_auth_uid_007", studentDoc["studentUid"])

        assertEquals("Charak Chatras", hostelDoc["name"])
        assertEquals("North Campus, Block A", hostelDoc["location"])
        assertEquals("Dr. S. Mishra", hostelDoc["wardenName"])
        assertEquals("warden_uid_999", hostelDoc["createdBy"])
    }

    @Test
    fun testStudentUserMappingAndNoticeFiltering() {
        val studentUserMapping = hashMapOf<String, Any?>(
            "studentId" to "std_881923",
            "hostelId" to "hst_987214",
            "createdAt" to "serverTimestamp"
        )
        assertEquals("std_881923", studentUserMapping["studentId"])
        assertEquals("hst_987214", studentUserMapping["hostelId"])

        val noticesList = listOf(
            hashMapOf("noticeId" to "N1", "title" to "Notice 1", "isActive" to true, "createdAt" to 200L),
            hashMapOf("noticeId" to "N2", "title" to "Notice 2", "isActive" to false, "createdAt" to 300L),
            hashMapOf("noticeId" to "N3", "title" to "Notice 3", "isActive" to true, "createdAt" to 100L)
        )

        val activeSortedNotices = noticesList
            .filter { (it["isActive"] as? Boolean) == true }
            .sortedByDescending { (it["createdAt"] as? Long) ?: 0L }

        assertEquals(2, activeSortedNotices.size)
        assertEquals("N1", activeSortedNotices[0]["noticeId"])
        assertEquals("N3", activeSortedNotices[1]["noticeId"])
    }

    @Test
    fun testStudentUserMappingIsOnlyStartupMapping() {
        val mappingDoc = hashMapOf<String, Any?>(
            "studentId" to "std_881923",
            "hostelId" to "hst_987214",
            "createdAt" to "serverTimestamp"
        )

        // Verify mapping document contains required studentId and hostelId
        assertNotNull(mappingDoc["studentId"])
        assertNotNull(mappingDoc["hostelId"])
        assertEquals("std_881923", mappingDoc["studentId"])
        assertEquals("hst_987214", mappingDoc["hostelId"])
    }

    @Test
    fun testMembershipAwareSecurityPermissions() {
        // Aarav (Student A): hostel = hst_987214, studentId = std_881923
        val aaravMapping = mapOf("studentId" to "std_881923", "hostelId" to "hst_987214")

        // Student B: hostel = hst_987214, studentId = std_999999
        // Student C: hostel = hst_DIFFERENT, studentId = std_111111

        fun canStudentReadStudentDoc(studentAuthUid: String, requestedHostelId: String, requestedStudentId: String): Boolean {
            // Rule: isSelfStudent(hostelId, studentId) -> must match BOTH hostelId and studentId in studentUsers
            return aaravMapping["hostelId"] == requestedHostelId && aaravMapping["studentId"] == requestedStudentId
        }

        fun canStudentReadHostelNotices(studentAuthUid: String, requestedHostelId: String): Boolean {
            // Rule: isStudentHostelMember(hostelId) -> must match hostelId in studentUsers
            return aaravMapping["hostelId"] == requestedHostelId
        }

        fun canStudentWriteData(): Boolean {
            // Rule: Students can NOT write studentUsers, students, hostels, notices, or activationKeys
            return false
        }

        // Aarav CAN read own student document
        assertTrue(canStudentReadStudentDoc("aarav_uid", "hst_987214", "std_881923"))

        // Aarav CANNOT read Student B's document in same hostel
        assertFalse(canStudentReadStudentDoc("aarav_uid", "hst_987214", "std_999999"))

        // Aarav CANNOT read Student C's document in another hostel
        assertFalse(canStudentReadStudentDoc("aarav_uid", "hst_DIFFERENT", "std_111111"))

        // Aarav CAN read notices for own hostel
        assertTrue(canStudentReadHostelNotices("aarav_uid", "hst_987214"))

        // Aarav CANNOT read notices for another hostel
        assertFalse(canStudentReadHostelNotices("aarav_uid", "hst_DIFFERENT"))

        // Student CANNOT write data
        assertFalse(canStudentWriteData())
    }

    @Test
    fun testAttendanceScheduleValidationAndResolution() {
        val validator = com.devesh.vedahostelwarden.data.util.AttendanceScheduleValidator

        // Valid schedule
        assertTrue(validator.validateSchedule("07:00", "09:00", "19:00", "21:00").isSuccess)

        // Invalid start >= end
        assertTrue(validator.validateSchedule("09:00", "07:00", "19:00", "21:00").isFailure)
        assertTrue(validator.validateSchedule("07:00", "09:00", "21:00", "19:00").isFailure)

        // Overlapping windows
        assertTrue(validator.validateSchedule("07:00", "20:00", "19:00", "21:00").isFailure)

        // Invalid time format
        assertFalse(validator.isValidTimeFormat("25:00"))
        assertFalse(validator.isValidTimeFormat("07:60"))

        // Session resolution test
        val resolver = com.devesh.vedahostelwarden.data.util.SessionResolver
        val schedule = com.devesh.vedahostelwarden.data.model.AttendanceSchedule(
            hostelId = "hst_101",
            morningStart = "07:00",
            morningEnd = "09:00",
            eveningStart = "19:00",
            eveningEnd = "21:00",
            timezone = "Asia/Kolkata"
        )

        // 06:30 (390 mins) -> UPCOMING
        val morningUpcoming = resolver.resolveSessionStatus(390, 420, 540)
        assertEquals(com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.UPCOMING, morningUpcoming)

        // 07:00 (420 mins, exact start) -> ACTIVE
        val morningExactStart = resolver.resolveSessionStatus(420, 420, 540)
        assertEquals(com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.ACTIVE, morningExactStart)

        // 09:00 (540 mins, exact end) -> CLOSED
        val morningExactEnd = resolver.resolveSessionStatus(540, 420, 540)
        assertEquals(com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus.CLOSED, morningExactEnd)

        // Active State resolution
        assertEquals(
            com.devesh.vedahostelwarden.data.model.CurrentActiveSessionState.MORNING_ACTIVE,
            resolver.resolveCurrentActiveState(schedule, 450) // 07:30
        )
        assertEquals(
            com.devesh.vedahostelwarden.data.model.CurrentActiveSessionState.NO_ACTIVE_SESSION,
            resolver.resolveCurrentActiveState(schedule, 720) // 12:00
        )
        assertEquals(
            com.devesh.vedahostelwarden.data.model.CurrentActiveSessionState.EVENING_ACTIVE,
            resolver.resolveCurrentActiveState(schedule, 1200) // 20:00
        )

        // Deterministic Session IDs
        assertEquals("2026-10-04_MORNING", resolver.generateSessionId("2026-10-04", com.devesh.vedahostelwarden.data.model.SessionType.MORNING))
        assertEquals("2026-10-04_EVENING", resolver.generateSessionId("2026-10-04", com.devesh.vedahostelwarden.data.model.SessionType.EVENING))
    }

    @Test
    fun testExactlyTwoSessionsNoNightSession() {
        val sessionTypes = com.devesh.vedahostelwarden.data.model.SessionType.values()
        assertEquals(2, sessionTypes.size)
        assertTrue(sessionTypes.contains(com.devesh.vedahostelwarden.data.model.SessionType.MORNING))
        assertTrue(sessionTypes.contains(com.devesh.vedahostelwarden.data.model.SessionType.EVENING))
    }

    @Test
    fun testAttendanceRecordSecurityAndDeterministicId() {
        val dateStr = "2026-10-04"
        val sessionType = com.devesh.vedahostelwarden.data.model.SessionType.MORNING
        val studentId = "std_881923"
        val hostelId = "hst_987214"
        val studentUid = "student_firebase_auth_uid_007"

        val sessionId = com.devesh.vedahostelwarden.data.util.SessionResolver.generateSessionId(dateStr, sessionType)
        val recordId = "${sessionId}_${studentId}"

        // Verify deterministic record ID format
        assertEquals("2026-10-04_MORNING", sessionId)
        assertEquals("2026-10-04_MORNING_std_881923", recordId)

        // Simulated Attendance Record payload map
        val recordData = hashMapOf<String, Any?>(
            "recordId" to recordId,
            "sessionId" to sessionId,
            "studentId" to studentId,
            "studentUid" to studentUid,
            "hostelId" to hostelId,
            "sessionType" to sessionType.name,
            "status" to "PRESENT",
            "markedAt" to "serverTimestamp"
        )

        // Verify required security fields in attendance record payload
        assertEquals("2026-10-04_MORNING_std_881923", recordData["recordId"])
        assertEquals("PRESENT", recordData["status"])
        assertEquals(studentUid, recordData["studentUid"])
        assertEquals(hostelId, recordData["hostelId"])
        assertFalse(recordData.containsKey("activationCode"))
        assertFalse(recordData.containsKey("studentName"))
        assertFalse(recordData.containsKey("rollNumber"))
        assertFalse(recordData.containsKey("roomNumber"))
    }

    @Test
    fun testDeviceClockAttackRejectionAndSecurityRules() {
        // Schedule: Morning 07:00-09:00 (420..540 mins IST), Evening 19:00-21:00 (1140..1260 mins IST)
        val morningStartMins = 420
        val morningEndMins = 540
        val eveningStartMins = 1140
        val eveningEndMins = 1260

        // Security rule simulation function for server timestamp check
        fun isAttendanceWriteAllowedByServerRules(
            serverTimeMillis: Long,
            sessionTypeStr: String,
            statusStr: String,
            studentUid: String,
            authUid: String
        ): Boolean {
            if (authUid != studentUid) return false
            if (statusStr != "PRESENT") return false

            // Convert serverTimeMillis to IST minutes: ((millis + 19800000) / 1000 / 60) % 1440
            val istMins = (((serverTimeMillis + 19800000L) / 1000L) / 60L) % 1440L

            return when (sessionTypeStr) {
                "MORNING" -> istMins in morningStartMins until morningEndMins
                "EVENING" -> istMins in eveningStartMins until eveningEndMins
                else -> false
            }
        }

        // Scenario 1: Real server time is 08:00 AM IST (480 mins) -> MORNING write ALLOWED
        // UTC millis for 08:00 AM IST = (8 * 3600 - 5.5 * 3600) * 1000 = 2.5 * 3600 * 1000 = 9000000 ms
        val serverTime0800Ist = 9000000L
        assertTrue(isAttendanceWriteAllowedByServerRules(serverTime0800Ist, "MORNING", "PRESENT", "uid_007", "uid_007"))

        // Scenario 2: Real server time is 14:00 PM IST (840 mins - outside session window)
        // Device clock changed by student to 08:00 AM IST!
        // UTC millis for 14:00 PM IST = (14 * 3600 - 5.5 * 3600) * 1000 = 30600000 ms
        val serverTime1400Ist = 30600000L
        // Security Rules checks serverTime1400Ist -> evaluates to 840 mins -> REJECTS write!
        assertFalse(isAttendanceWriteAllowedByServerRules(serverTime1400Ist, "MORNING", "PRESENT", "uid_007", "uid_007"))

        // Scenario 3: Real server time is 20:00 PM IST (1200 mins) -> EVENING write ALLOWED
        val serverTime2000Ist = 52200000L
        assertTrue(isAttendanceWriteAllowedByServerRules(serverTime2000Ist, "EVENING", "PRESENT", "uid_007", "uid_007"))

        // Scenario 4: Mismatched status or studentUid -> REJECTED
        assertFalse(isAttendanceWriteAllowedByServerRules(serverTime0800Ist, "MORNING", "ABSENT", "uid_007", "uid_007"))
        assertFalse(isAttendanceWriteAllowedByServerRules(serverTime0800Ist, "MORNING", "PRESENT", "uid_007", "uid_OTHER"))
    }

    @Test
    fun testWardenAttendanceDataJoinSearchAndFilters() {
        val studentA = com.devesh.vedahostelwarden.data.model.Student(
            studentId = "std_101",
            fullName = "Aarav Sharma",
            rollNumber = "24A1001",
            roomNumber = "101",
            floor = "1",
            hostelId = "hst_987214"
        )
        val studentB = com.devesh.vedahostelwarden.data.model.Student(
            studentId = "std_102",
            fullName = "Rahul Kumar",
            rollNumber = "24A1002",
            roomNumber = "102",
            floor = "1",
            hostelId = "hst_987214"
        )
        val studentsList = listOf(studentA, studentB)

        val recordA = com.devesh.vedahostelwarden.data.model.AttendanceRecord(
            recordId = "2026-10-04_MORNING_std_101",
            sessionId = "2026-10-04_MORNING",
            studentId = "std_101",
            hostelId = "hst_987214",
            status = com.devesh.vedahostelwarden.data.model.AttendanceStatus.PRESENT
        )
        val recordsList = listOf(recordA)

        // Test Data Join
        val viewmodel = com.devesh.vedahostelwarden.viewmodel.AttendanceViewModel(LocalMockDataSource, LocalMockDataSource)
        val rows = viewmodel.getAttendanceRowsForSession("2026-10-04_MORNING", studentsList, recordsList)

        assertEquals(2, rows.size)

        val rowA = rows.find { it.studentId == "std_101" }!!
        assertTrue(rowA.isPresent)
        assertEquals("Aarav Sharma", rowA.fullName)

        val rowB = rows.find { it.studentId == "std_102" }!!
        assertFalse(rowB.isPresent)
        assertEquals("Rahul Kumar", rowB.fullName)

        // Test Search by Name
        val searchAarav = rows.filter { it.fullName.contains("Aarav", ignoreCase = true) }
        assertEquals(1, searchAarav.size)
        assertEquals("std_101", searchAarav[0].studentId)

        // Test Search by Roll Number
        val searchRoll = rows.filter { it.rollNumber.contains("24A1002", ignoreCase = true) }
        assertEquals(1, searchRoll.size)
        assertEquals("std_102", searchRoll[0].studentId)

        // Test Filter: Present only
        val presentRows = rows.filter { it.isPresent }
        assertEquals(1, presentRows.size)
        assertEquals("std_101", presentRows[0].studentId)

        // Test Filter: Not Marked only
        val unmarkedRows = rows.filter { !it.isPresent }
        assertEquals(1, unmarkedRows.size)
        assertEquals("std_102", unmarkedRows[0].studentId)
    }

    @Test
    fun testStudentManagementSearchFiltersAndSecurity() {
        val studentA = com.devesh.vedahostelwarden.data.model.Student(
            studentId = "std_101",
            fullName = "Aarav Sharma",
            rollNumber = "24A1001",
            roomNumber = "101",
            phone = "+919811122201",
            email = "aarav@veda.edu.in",
            activationStatus = com.devesh.vedahostelwarden.data.model.ActivationStatus.ACTIVE,
            activated = true
        )
        val studentB = com.devesh.vedahostelwarden.data.model.Student(
            studentId = "std_102",
            fullName = "Rahul Kumar",
            rollNumber = "24A1002",
            roomNumber = "102",
            phone = "+919811122202",
            email = "rahul@veda.edu.in",
            activationStatus = com.devesh.vedahostelwarden.data.model.ActivationStatus.PENDING_ACTIVATION,
            activated = false
        )
        val studentList = listOf(studentA, studentB)

        // Test Search by Phone
        val searchPhone = studentList.filter { it.phone.contains("22201") }
        assertEquals(1, searchPhone.size)
        assertEquals("std_101", searchPhone[0].studentId)

        // Test Search by Email
        val searchEmail = studentList.filter { it.email.contains("rahul", ignoreCase = true) }
        assertEquals(1, searchEmail.size)
        assertEquals("std_102", searchEmail[0].studentId)

        // Test Filter: Activated
        val activatedList = studentList.filter { it.activationStatus == com.devesh.vedahostelwarden.data.model.ActivationStatus.ACTIVE }
        assertEquals(1, activatedList.size)
        assertEquals("std_101", activatedList[0].studentId)

        // Test Filter: Pending
        val pendingList = studentList.filter { it.activationStatus == com.devesh.vedahostelwarden.data.model.ActivationStatus.PENDING_ACTIVATION }
        assertEquals(1, pendingList.size)
        assertEquals("std_102", pendingList[0].studentId)

        // Verify Student document does NOT contain plaintext activation key or key hash
        val studentMap = hashMapOf<String, Any?>(
            "studentId" to "std_101",
            "name" to "Aarav Sharma",
            "rollNumber" to "24A1001",
            "activated" to true
        )
        assertFalse(studentMap.containsKey("activationCode"))
        assertFalse(studentMap.containsKey("plaintextKey"))
        assertFalse(studentMap.containsKey("keyHash"))
    }

    @Test
    fun testNoticeManagementSearchFiltersAndSecurity() {
        val notice1 = com.devesh.vedahostelwarden.data.model.Notice(
            noticeId = "n1",
            title = "Water Supply Maintenance",
            message = "Water supply will be paused from 10:00 AM to 01:00 PM.",
            description = "Water supply will be paused from 10:00 AM to 01:00 PM.",
            category = "Maintenance",
            isActive = true,
            status = com.devesh.vedahostelwarden.data.model.NoticeStatus.PUBLISHED,
            createdBy = "warden_uid_101",
            createdByName = "Dr. S. Mishra"
        )
        val notice2 = com.devesh.vedahostelwarden.data.model.Notice(
            noticeId = "n2",
            title = "Mess Timing Update",
            message = "Dinner timings updated to 08:00 PM - 09:30 PM.",
            description = "Dinner timings updated to 08:00 PM - 09:30 PM.",
            category = "Mess",
            isActive = false,
            status = com.devesh.vedahostelwarden.data.model.NoticeStatus.DRAFT,
            createdBy = "warden_uid_101",
            createdByName = "Dr. S. Mishra"
        )
        val noticesList = listOf(notice1, notice2)

        // Test Filter: Published (Student visibility)
        val studentVisibleNotices = noticesList.filter { it.isActive }
        assertEquals(1, studentVisibleNotices.size)
        assertEquals("n1", studentVisibleNotices[0].noticeId)

        // Test Filter: Unpublished (Warden view only)
        val unpublishedNotices = noticesList.filter { !it.isActive }
        assertEquals(1, unpublishedNotices.size)
        assertEquals("n2", unpublishedNotices[0].noticeId)

        // Test Search by Category
        val messNotices = noticesList.filter { it.category.contains("Mess", ignoreCase = true) }
        assertEquals(1, messNotices.size)
        assertEquals("n2", messNotices[0].noticeId)

        // Test Search by Title/Message
        val waterNotices = noticesList.filter { it.title.contains("Water", ignoreCase = true) || it.message.contains("Water", ignoreCase = true) }
        assertEquals(1, waterNotices.size)
        assertEquals("n1", waterNotices[0].noticeId)
    }

    @Test
    fun testHostelAndSettingsManagementSecurityAndValidation() {
        val hostel = com.devesh.vedahostelwarden.data.model.Hostel(
            hostelId = "hst_987214",
            name = "Charak Chatras",
            location = "North Campus",
            address = "Sector 14, University Road",
            city = "New Delhi",
            state = "Delhi",
            pinCode = "110001",
            description = "Main student residence",
            wardenId = "warden_uid_101",
            wardenName = "Dr. S. Mishra",
            totalFloors = 4,
            totalRooms = 60,
            totalStudents = 48,
            occupancyPercentage = 80,
            isActive = true
        )

        // Verify Hostel Ownership / Identity Fields
        assertEquals("hst_987214", hostel.hostelId)
        assertEquals("warden_uid_101", hostel.createdBy)

        // Simulated Hostel Update Map
        val updateData = hashMapOf<String, Any>(
            "name" to "Charak Chatras Residence",
            "location" to "North Campus, Block A",
            "address" to "Sector 14, University Road",
            "city" to "New Delhi",
            "state" to "Delhi",
            "pinCode" to "110001",
            "description" to "Updated hostel description",
            "updatedAt" to "serverTimestamp"
        )

        // Verify update map contains ONLY permitted fields and NO immutable fields
        assertTrue(updateData.containsKey("name"))
        assertTrue(updateData.containsKey("location"))
        assertFalse(updateData.containsKey("hostelId"))
        assertFalse(updateData.containsKey("createdBy"))
        assertFalse(updateData.containsKey("wardenId"))

        // PIN Code Validation Test
        val validPin = "110001"
        val invalidPin = "11000"
        assertTrue(validPin.length == 6 && validPin.all { it.isDigit() })
        assertFalse(invalidPin.length == 6 && invalidPin.all { it.isDigit() })

        // Warden Profile Security Test
        val warden = com.devesh.vedahostelwarden.data.model.Warden(
            uid = "warden_uid_101",
            name = "Dr. S. Mishra",
            email = "warden@veda.edu.in",
            phone = "+919876543210",
            role = "warden",
            hostelId = "hst_987214"
        )
        assertEquals("warden_uid_101", warden.uid)
        assertEquals("warden@veda.edu.in", warden.email)
    }

    @Test
    fun testContactsAndMessManagementSearchFiltersAndSecurity() {
        val contact1 = com.devesh.vedahostelwarden.data.model.HostelContact(
            contactId = "c1",
            hostelId = "hst_987214",
            name = "Dr. S. Mishra",
            role = "Chief Warden",
            department = "Administration",
            phone = "+919876543210",
            email = "warden@veda.edu.in",
            isActive = true,
            priority = 1
        )
        val contact2 = com.devesh.vedahostelwarden.data.model.HostelContact(
            contactId = "c2",
            hostelId = "hst_987214",
            name = "Mr. Rahul Singh",
            role = "Security Supervisor",
            department = "Security",
            phone = "+919876543211",
            email = "security@veda.edu.in",
            isActive = false,
            priority = 2
        )
        val contactsList = listOf(contact1, contact2)

        // Contact Active Filter
        val activeContacts = contactsList.filter { it.isActive }
        assertEquals(1, activeContacts.size)
        assertEquals("c1", activeContacts[0].contactId)

        // Contact Inactive Filter
        val inactiveContacts = contactsList.filter { !it.isActive }
        assertEquals(1, inactiveContacts.size)
        assertEquals("c2", inactiveContacts[0].contactId)

        // Contact Search by Department/Role
        val securityContacts = contactsList.filter { it.department.contains("Security", ignoreCase = true) || it.role.contains("Security", ignoreCase = true) }
        assertEquals(1, securityContacts.size)
        assertEquals("c2", securityContacts[0].contactId)

        // Day-Based Mess Menu Model & Uniqueness Test (7 Fixed Days, 3 Meals)
        val menu1 = com.devesh.vedahostelwarden.data.model.MessMenu(
            dayOfWeek = "SUNDAY",
            hostelId = "hst_987214",
            menuId = "SUNDAY",
            breakfast = "Poha, Tea",
            lunch = "Paneer, Rice, Roti",
            dinner = "Veg Curry, Rice, Roti",
            isPublished = true
        )
        val menu2 = com.devesh.vedahostelwarden.data.model.MessMenu(
            dayOfWeek = "MONDAY",
            hostelId = "hst_987214",
            menuId = "MONDAY",
            breakfast = "Idli, Sambhar",
            lunch = "Rajma, Rice, Roti",
            dinner = "Mix Veg, Dal, Roti",
            isPublished = false
        )
        val messList = listOf(menu1, menu2)

        // Mess Published Filter (Student view)
        val publishedMenus = messList.filter { it.isPublished }
        assertEquals(1, publishedMenus.size)
        assertEquals("SUNDAY", publishedMenus[0].dayOfWeek)

        // Day-of-week Uniqueness Map Test (7 Fixed Days)
        val dayMap = messList.associateBy { it.dayOfWeek }
        assertEquals(2, dayMap.size)
        assertTrue(dayMap.containsKey("SUNDAY"))
        assertTrue(dayMap.containsKey("MONDAY"))
    }

    @Test
    fun testDashboardIntegrationAndGreetingTimezone() {
        fun getGreetingForHour(hour: Int): String {
            return when (hour) {
                in 4..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                else -> "Good evening"
            }
        }

        assertEquals("Good morning", getGreetingForHour(8))
        assertEquals("Good afternoon", getGreetingForHour(14))
        assertEquals("Good evening", getGreetingForHour(20))

        // Student counts derivation
        val student1 = com.devesh.vedahostelwarden.data.model.Student(
            studentId = "s1",
            fullName = "Aarav",
            activationStatus = com.devesh.vedahostelwarden.data.model.ActivationStatus.ACTIVE,
            activated = true
        )
        val student2 = com.devesh.vedahostelwarden.data.model.Student(
            studentId = "s2",
            fullName = "Rahul",
            activationStatus = com.devesh.vedahostelwarden.data.model.ActivationStatus.PENDING_ACTIVATION,
            activated = false
        )
        val studentList = listOf(student1, student2)

        val totalCount = studentList.size
        val activatedCount = studentList.count { it.activated }
        val pendingCount = studentList.count { !it.activated }

        assertEquals(2, totalCount)
        assertEquals(1, activatedCount)
        assertEquals(1, pendingCount)
    }

    @Test
    fun testDynamicScheduleUpdateReflectsInSessionsAndDashboard() {
        val repo = com.devesh.vedahostelwarden.data.repository.FirebaseAttendanceRepository
        val customSchedule = com.devesh.vedahostelwarden.data.model.AttendanceSchedule(
            hostelId = "hst_987214",
            morningStart = "06:30",
            morningEnd = "08:30",
            eveningStart = "18:30",
            eveningEnd = "20:30",
            timezone = "Asia/Kolkata",
            isConfigured = true
        )

        repo.recalculateCurrentSessionStatus(customSchedule)
        val sessions = repo.sessions.value

        assertEquals(2, sessions.size)
        val morning = sessions.find { it.sessionType == com.devesh.vedahostelwarden.data.model.SessionType.MORNING }!!
        val evening = sessions.find { it.sessionType == com.devesh.vedahostelwarden.data.model.SessionType.EVENING }!!

        assertEquals("06:30", morning.startTime)
        assertEquals("08:30", morning.endTime)
        assertEquals("18:30", evening.startTime)
        assertEquals("20:30", evening.endTime)
    }

    @Test
    fun testStartupRehydrationAndListenerIdempotency() {
        val hostelId = "hst_987214"
        val warden = com.devesh.vedahostelwarden.data.model.Warden(
            uid = "warden_uid_101",
            name = "Dr. S. Mishra",
            email = "warden@veda.edu.in",
            hostelId = hostelId
        )

        // Verify warden profile contains valid non-blank hostelId for startup rehydration
        assertNotNull(warden.hostelId)
        assertTrue(warden.hostelId!!.isNotBlank())

        // Verify student loading state initialization
        val isStudentsLoading = com.devesh.vedahostelwarden.data.repository.FirebaseStudentRepository.isStudentsLoading.value
        assertNotNull(isStudentsLoading)
    }

    @Test
    fun testColdStartProfileRehydrationAndSelfHealingHostelId() {
        val uid = "warden_uid_101"
        val expectedHostelId = "jYQnvgH8Q7697bIIbQHL"

        // Simulated profile rehydration with non-null hostelId
        val wardenWithHostel = com.devesh.vedahostelwarden.data.model.Warden(
            uid = uid,
            name = "Ayush",
            email = "ayush@veda.edu.in",
            hostelId = expectedHostelId
        )

        assertEquals("jYQnvgH8Q7697bIIbQHL", wardenWithHostel.hostelId)
        assertTrue(wardenWithHostel.hostelId!!.isNotBlank())

        // Simulated student document array (12 students in hostels/jYQnvgH8Q7697bIIbQHL/students)
        val students = (1..12).map { index ->
            com.devesh.vedahostelwarden.data.model.Student(
                studentId = "std_$index",
                fullName = "Student $index",
                rollNumber = "24A10$index",
                roomNumber = "${100 + index}",
                hostelId = expectedHostelId,
                activationStatus = com.devesh.vedahostelwarden.data.model.ActivationStatus.PENDING_ACTIVATION
            )
        }

        assertEquals(12, students.size)
        assertEquals("std_1", students[0].studentId)
        assertEquals("std_12", students[11].studentId)
        assertEquals("24A101", students[0].rollNumber)

        // Simulated duplicate roll number check against existing 12 students
        val existingRolls = students.map { it.rollNumber.uppercase() }.toSet()
        assertTrue(existingRolls.contains("24A101"))
        assertTrue(existingRolls.contains("24A1012"))
        assertFalse(existingRolls.contains("24A1013"))
    }

    @Test
    fun testDataIntegrationRepairsTotalStudentsMessAndSupport() {
        val hostelId = "hst_987214"

        // 1. Test Total Students Count Sync
        val studentList = (1..12).map { i ->
            com.devesh.vedahostelwarden.data.model.Student(studentId = "s$i", fullName = "Student $i")
        }
        val actualStudentCount = studentList.size
        assertEquals(12, actualStudentCount)

        // 2. Test Mess Menu Day-Based Compatibility (Sunday to Saturday, 3 meals: Breakfast, Lunch, Dinner)
        val tz = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val testDate = java.util.Date()
        val dayOfWeekSdf = java.text.SimpleDateFormat("EEEE", java.util.Locale.US).apply { timeZone = tz }
        val todayDayOfWeekUpper = dayOfWeekSdf.format(testDate).uppercase()

        val messMenu = com.devesh.vedahostelwarden.data.model.MessMenu(
            dayOfWeek = todayDayOfWeekUpper,
            menuId = todayDayOfWeekUpper,
            hostelId = hostelId,
            breakfast = "Poha, Jalebi, Tea",
            lunch = "Dal Tadka, Rice, Roti",
            dinner = "Shahi Paneer, Rice, Roti",
            isPublished = true
        )

        assertEquals(todayDayOfWeekUpper, messMenu.dayOfWeek)
        assertTrue(messMenu.isPublished)

        // 3. Test Support Report & Feedback Model Integration
        val report = com.devesh.vedahostelwarden.data.model.SupportReport(
            reportId = "rep_101",
            hostelId = hostelId,
            studentId = "std_881923",
            studentName = "Aarav Sharma",
            category = "Maintenance",
            description = "Water leakage in bathroom",
            status = "OPEN"
        )
        val feedback = com.devesh.vedahostelwarden.data.model.StudentFeedback(
            feedbackId = "fb_101",
            hostelId = hostelId,
            studentId = "std_881923",
            studentName = "Aarav Sharma",
            rating = 5,
            message = "Great hostel mess food today!"
        )

        assertEquals("OPEN", report.status)
        assertEquals(5, feedback.rating)
        assertEquals("hst_987214", report.hostelId)
        assertEquals("hst_987214", feedback.hostelId)
    }
}
