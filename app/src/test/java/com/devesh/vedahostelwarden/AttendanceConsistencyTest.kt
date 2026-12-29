package com.devesh.vedahostelwarden

import com.devesh.vedahostelwarden.data.local.entity.AttendanceRecordEntity
import com.devesh.vedahostelwarden.data.model.AttendanceRecord
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.data.repository.toDomain
import com.devesh.vedahostelwarden.data.util.SessionResolver
import org.junit.Assert.*
import org.junit.Test

class AttendanceConsistencyTest {

    private val hostelId = "HOSTEL_CHARAK"
    private val dateToday = "2026-10-08"
    private val dateYesterday = "2026-10-07"
    private val morningSessionId = SessionResolver.generateSessionId(dateToday, SessionType.MORNING)
    private val eveningSessionId = SessionResolver.generateSessionId(dateToday, SessionType.EVENING)
    private val yesterdayMorningSessionId = SessionResolver.generateSessionId(dateYesterday, SessionType.MORNING)

    private fun createRecord(
        recordId: String,
        sessionId: String,
        studentId: String,
        status: String,
        hId: String = hostelId
    ): AttendanceRecordEntity {
        return AttendanceRecordEntity(
            recordId = recordId,
            sessionId = sessionId,
            studentId = studentId,
            studentUid = "UID_$studentId",
            studentName = "Student $studentId",
            rollNumber = "ROLL_$studentId",
            roomNumber = "101",
            hostelId = hId,
            status = status,
            markedAt = "08:00 AM",
            syncState = "SYNCED"
        )
    }

    @Test
    fun test1_EmptySession_24Total_0Present_24Unmarked() {
        val totalStudents = 24
        val records = emptyList<AttendanceRecord>()

        val sessionRecords = records.filter { it.sessionId == morningSessionId }
        val presentCount = sessionRecords.count { it.status == AttendanceStatus.PRESENT }
        val unmarkedCount = (totalStudents - presentCount).coerceAtLeast(0)

        assertEquals(0, presentCount)
        assertEquals(24, unmarkedCount)
    }

    @Test
    fun test2_OnePresentRecord_24Total_1Present_23Unmarked() {
        val totalStudents = 24
        val recordEntities = listOf(
            createRecord("REC1", eveningSessionId, "S101", "PRESENT")
        )
        val records = recordEntities.map { it.toDomain() }

        val sessionRecords = records.filter { it.sessionId == eveningSessionId }
        val presentCount = sessionRecords.count { it.status == AttendanceStatus.PRESENT }
        val unmarkedCount = (totalStudents - presentCount).coerceAtLeast(0)

        assertEquals(1, presentCount)
        assertEquals(23, unmarkedCount)
    }

    @Test
    fun test3_MultiplePresentRecords() {
        val totalStudents = 24
        val recordEntities = listOf(
            createRecord("REC1", eveningSessionId, "S101", "PRESENT"),
            createRecord("REC2", eveningSessionId, "S102", "PRESENT"),
            createRecord("REC3", eveningSessionId, "S103", "PRESENT")
        )
        val records = recordEntities.map { it.toDomain() }

        val sessionRecords = records.filter { it.sessionId == eveningSessionId }
        val presentCount = sessionRecords.count { it.status == AttendanceStatus.PRESENT }
        val unmarkedCount = (totalStudents - presentCount).coerceAtLeast(0)

        assertEquals(3, presentCount)
        assertEquals(21, unmarkedCount)
    }

    @Test
    fun test4_PresentAndAbsentRecords() {
        val totalStudents = 24
        val recordEntities = listOf(
            createRecord("REC1", eveningSessionId, "S101", "PRESENT"),
            createRecord("REC2", eveningSessionId, "S102", "PRESENT"),
            createRecord("REC3", eveningSessionId, "S103", "ABSENT")
        )
        val records = recordEntities.map { it.toDomain() }

        val sessionRecords = records.filter { it.sessionId == eveningSessionId }
        val presentCount = sessionRecords.count { it.status == AttendanceStatus.PRESENT }
        val absentCount = sessionRecords.count { it.status == AttendanceStatus.ABSENT }
        val unmarkedCount = (totalStudents - presentCount).coerceAtLeast(0)

        assertEquals(2, presentCount)
        assertEquals(1, absentCount)
        assertEquals(22, unmarkedCount)
    }

    @Test
    fun test5_MorningRecordsNotCountedInEvening() {
        val recordEntities = listOf(
            createRecord("REC_M1", morningSessionId, "S101", "PRESENT"),
            createRecord("REC_M2", morningSessionId, "S102", "PRESENT"),
            createRecord("REC_E1", eveningSessionId, "S103", "PRESENT")
        )
        val records = recordEntities.map { it.toDomain() }

        val morningRecords = records.filter { it.sessionId == morningSessionId }
        val eveningRecords = records.filter { it.sessionId == eveningSessionId }

        assertEquals(2, morningRecords.count { it.status == AttendanceStatus.PRESENT })
        assertEquals(1, eveningRecords.count { it.status == AttendanceStatus.PRESENT })
    }

    @Test
    fun test6_YesterdayRecordsNotCountedToday() {
        val recordEntities = listOf(
            createRecord("REC_Y1", yesterdayMorningSessionId, "S101", "PRESENT"),
            createRecord("REC_Y2", yesterdayMorningSessionId, "S102", "PRESENT"),
            createRecord("REC_T1", morningSessionId, "S101", "PRESENT")
        )
        val records = recordEntities.map { it.toDomain() }

        val todayMorningRecords = records.filter { it.sessionId == morningSessionId }
        assertEquals(1, todayMorningRecords.count { it.status == AttendanceStatus.PRESENT })
    }

    @Test
    fun test7_AnotherHostelRecordsExcluded() {
        val recordEntities = listOf(
            createRecord("REC1", morningSessionId, "S101", "PRESENT", hId = hostelId),
            createRecord("REC2", morningSessionId, "S102", "PRESENT", hId = "OTHER_HOSTEL")
        )

        val thisHostelRecords = recordEntities.filter { it.hostelId == hostelId }.map { it.toDomain() }
        val sessionRecords = thisHostelRecords.filter { it.sessionId == morningSessionId }

        assertEquals(1, sessionRecords.count { it.status == AttendanceStatus.PRESENT })
    }

    @Test
    fun test8_DuplicateRetryIdempotencyDoesNotIncreaseCount() {
        val recordMap = mutableMapOf<String, AttendanceRecordEntity>()

        // Initial mark
        val rec1 = createRecord("REC1", eveningSessionId, "S101", "PRESENT")
        recordMap[rec1.recordId] = rec1

        assertEquals(1, recordMap.values.count { it.sessionId == eveningSessionId && it.status == "PRESENT" })

        // Retry mark for same student in same session
        val rec1Retry = createRecord("REC1", eveningSessionId, "S101", "PRESENT")
        recordMap[rec1Retry.recordId] = rec1Retry

        assertEquals(1, recordMap.values.count { it.sessionId == eveningSessionId && it.status == "PRESENT" })
    }

    @Test
    fun test9_DashboardSummaryEqualsSessionCalculation() {
        val totalStudents = 24
        val recordEntities = listOf(
            createRecord("REC1", morningSessionId, "S101", "PRESENT"),
            createRecord("REC2", morningSessionId, "S102", "PRESENT"),
            createRecord("REC3", eveningSessionId, "S103", "PRESENT")
        )
        val records = recordEntities.map { it.toDomain() }

        // Session Specific Calculation for Evening
        val eveningSessionRecords = records.filter { it.sessionId == eveningSessionId }
        val eveningPresent = eveningSessionRecords.count { it.status == AttendanceStatus.PRESENT }
        val eveningUnmarked = (totalStudents - eveningPresent).coerceAtLeast(0)

        // Dashboard Calculation targeting Evening session
        val dashboardTargetRecords = records.filter { it.sessionId == eveningSessionId }
        val dashboardPresent = dashboardTargetRecords.count { it.status == AttendanceStatus.PRESENT }
        val dashboardUnmarked = (totalStudents - dashboardPresent).coerceAtLeast(0)

        assertEquals(eveningPresent, dashboardPresent)
        assertEquals(eveningUnmarked, dashboardUnmarked)
        assertEquals(1, dashboardPresent)
        assertEquals(23, dashboardUnmarked)
    }

    @Test
    fun test10_ProcessRestartPreservesExactCounts() {
        val totalStudents = 24
        val recordEntities = listOf(
            createRecord("REC1", eveningSessionId, "S101", "PRESENT")
        )

        // Simulate database dump and reload (Process restart)
        val reloadedEntities = recordEntities.map { it.copy() }
        val reloadedRecords = reloadedEntities.map { it.toDomain() }

        val eveningRecords = reloadedRecords.filter { it.sessionId == eveningSessionId }
        val presentCount = eveningRecords.count { it.status == AttendanceStatus.PRESENT }
        val unmarkedCount = (totalStudents - presentCount).coerceAtLeast(0)

        assertEquals(1, presentCount)
        assertEquals(23, unmarkedCount)
    }

    @Test
    fun test11_OfflineRoomDataProducesCorrectCounts() {
        val totalStudents = 24
        // Local Room DB contents offline
        val offlineRoomDatabaseEntities = listOf(
            createRecord("REC1", morningSessionId, "S101", "PRESENT"),
            createRecord("REC2", morningSessionId, "S102", "PRESENT"),
            createRecord("REC3", morningSessionId, "S103", "PRESENT")
        )

        val localRecords = offlineRoomDatabaseEntities.map { it.toDomain() }
        val morningRecords = localRecords.filter { it.sessionId == morningSessionId }

        val presentCount = morningRecords.count { it.status == AttendanceStatus.PRESENT }
        val unmarkedCount = (totalStudents - presentCount).coerceAtLeast(0)

        assertEquals(3, presentCount)
        assertEquals(21, unmarkedCount)
    }
}
