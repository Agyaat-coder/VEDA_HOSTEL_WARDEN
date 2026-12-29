package com.devesh.vedahostelwarden

import com.devesh.vedahostelwarden.data.local.entity.AttendanceRecordEntity
import com.devesh.vedahostelwarden.data.local.entity.NoticeEntity
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.data.model.MessMenu
import com.devesh.vedahostelwarden.data.model.NoticeStatus
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.data.repository.LocalFirstNoticeRepository
import com.devesh.vedahostelwarden.data.repository.toDomain
import com.devesh.vedahostelwarden.data.repository.toEntity
import com.devesh.vedahostelwarden.data.sync.SyncManager
import com.devesh.vedahostelwarden.data.util.ActivationKeyGenerator
import com.devesh.vedahostelwarden.data.util.AttendanceScheduleValidator
import com.devesh.vedahostelwarden.data.util.SessionResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionReadinessRegressionTest {

    @Test
    fun syncCoalescing_handlesOfflineLifecycleCorrectly() {
        // Offline INSERT followed by DELETE cancels out (never existed on server)
        assertNull(SyncManager.coalesceOperation("INSERT", "DELETE"))
        // Offline INSERT followed by UPDATE remains INSERT
        assertEquals("INSERT", SyncManager.coalesceOperation("INSERT", "UPDATE"))
        // UPDATE superseded by DEACTIVATE / REACTIVATE / DELETE
        assertEquals("DEACTIVATE", SyncManager.coalesceOperation("UPDATE", "DEACTIVATE"))
        assertEquals("REACTIVATE", SyncManager.coalesceOperation("UPDATE", "REACTIVATE"))
        assertEquals("DELETE", SyncManager.coalesceOperation("UPDATE", "DELETE"))
        // DEACTIVATE followed by roster UPDATE must NOT downgrade back to UPDATE
        assertEquals("DEACTIVATE", SyncManager.coalesceOperation("DEACTIVATE", "UPDATE"))
        // DEACTIVATE followed by REACTIVATE transitions to REACTIVATE
        assertEquals("REACTIVATE", SyncManager.coalesceOperation("DEACTIVATE", "REACTIVATE"))
        // REACTIVATE followed by roster UPDATE must NOT downgrade back to UPDATE
        assertEquals("REACTIVATE", SyncManager.coalesceOperation("REACTIVATE", "UPDATE"))
        // REACTIVATE followed by DEACTIVATE transitions to DEACTIVATE
        assertEquals("DEACTIVATE", SyncManager.coalesceOperation("REACTIVATE", "DEACTIVATE"))
        // DELETE followed by UPDATE stays DELETE; DELETE followed by INSERT becomes INSERT
        assertEquals("DELETE", SyncManager.coalesceOperation("DELETE", "UPDATE"))
        assertEquals("INSERT", SyncManager.coalesceOperation("DELETE", "INSERT"))
    }

    @Test
    fun noticePublication_requiresStrictConsistency() {
        assertEquals(
            true to "PUBLISHED",
            LocalFirstNoticeRepository.resolveNoticePublication(true, true, "PUBLISHED")
        )
        // Conflicting active/published flags fail closed to DRAFT
        assertEquals(
            false to "DRAFT",
            LocalFirstNoticeRepository.resolveNoticePublication(true, false, "PUBLISHED")
        )
        assertEquals(
            false to "DRAFT",
            LocalFirstNoticeRepository.resolveNoticePublication(false, true, "PUBLISHED")
        )
        // ARCHIVED always resolves unpublished & ARCHIVED
        assertEquals(
            false to "ARCHIVED",
            LocalFirstNoticeRepository.resolveNoticePublication(true, true, "ARCHIVED")
        )
        // DRAFT status overrides true flags
        assertEquals(
            false to "DRAFT",
            LocalFirstNoticeRepository.resolveNoticePublication(true, true, "DRAFT")
        )
        // Missing all flags defaults safely to DRAFT (never accidentally published)
        assertEquals(
            false to "DRAFT",
            LocalFirstNoticeRepository.resolveNoticePublication(null, null, null)
        )
    }

    @Test
    fun noticeMapper_normalizesConsistencyAndPreservesTimestamps() {
        val draftEntity = NoticeEntity(
            noticeId = "n1",
            title = "Draft",
            message = "Body",
            description = "Body",
            category = "GENERAL",
            targetAudience = "ALL",
            targetDetail = "",
            scheduleTime = "",
            status = "DRAFT",
            isActive = true, // inconsistent stale flag
            createdBy = "w1",
            createdByName = "Warden",
            hostelId = "h1",
            createdAt = 1700000000000L,
            updatedAt = 1700000005000L
        )
        val domain = draftEntity.toDomain()
        assertEquals(false, domain.isActive)
        assertEquals(NoticeStatus.DRAFT, domain.status)
        assertEquals(1700000000000L, domain.createdAt)
    }

    @Test
    fun messMenuMapper_normalizesCanonicalUppercaseDayId() {
        val menu = MessMenu(
            menuId = "monday",
            dayOfWeek = "monday",
            breakfast = "Poha",
            lunch = "Dal Rice",
            dinner = "Roti Sabzi",
            specialNote = "",
            hostelId = "h1",
            isPublished = false,
            updatedAt = 1700000001000L,
            createdBy = "w1"
        )
        val entity = menu.toEntity()
        assertEquals("MONDAY", entity.menuId)
        assertEquals("MONDAY", entity.dayOfWeek)
        assertEquals(false, entity.isPublished)
        assertEquals(1700000001000L, entity.updatedAt)
    }

    @Test
    fun activationKeyGenerator_preservesContractAndEntropy() {
        val generated = mutableSetOf<String>()
        val sha256Regex = Regex("^[0-9a-f]{64}$")
        val keyRegex = Regex("^VEDA[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{6}$")

        repeat(100) {
            val key = ActivationKeyGenerator.generatePlaintextKey()
            assertTrue("Unexpected key format: $key", keyRegex.matches(key))
            generated.add(key)

            val hash = ActivationKeyGenerator.hashKey(key)
            assertTrue("Unexpected hash format: $hash", sha256Regex.matches(hash))
            assertEquals(hash, ActivationKeyGenerator.hashKey("  ${key.lowercase()}  "))
            assertNotEquals(key, hash)
        }
        assertEquals(100, generated.size)
    }

    @Test
    fun attendanceStatus_preservesPresentAbsentAndNotMarkedDistinctly() {
        val base = AttendanceRecordEntity(
            recordId = "2026-10-08_MORNING_S1",
            sessionId = "2026-10-08_MORNING",
            studentId = "S1",
            studentUid = "U1",
            studentName = "Student One",
            rollNumber = "R1",
            roomNumber = "101",
            hostelId = "H1",
            status = "PRESENT",
            markedAt = "08:00 AM"
        )
        assertEquals(AttendanceStatus.PRESENT, base.toDomain().status)
        assertEquals(AttendanceStatus.ABSENT, base.copy(status = "ABSENT").toDomain().status)
        assertEquals(AttendanceStatus.NOT_MARKED, base.copy(status = "NOT_MARKED").toDomain().status)
    }

    @Test
    fun sessionAndScheduleValidation_enforceMorningEveningAndNoOverlap() {
        assertEquals("2026-10-08_MORNING", SessionResolver.generateSessionId("2026-10-08", SessionType.MORNING))
        assertEquals("2026-10-08_EVENING", SessionResolver.generateSessionId("2026-10-08", SessionType.EVENING))

        assertTrue(AttendanceScheduleValidator.validateSchedule("07:00", "09:00", "19:00", "21:00").isSuccess)
        assertTrue(AttendanceScheduleValidator.validateSchedule("09:00", "07:00", "19:00", "21:00").isFailure)
        assertTrue(AttendanceScheduleValidator.validateSchedule("07:00", "19:30", "19:00", "21:00").isFailure)
        assertTrue(AttendanceScheduleValidator.validateSchedule("25:00", "26:00", "19:00", "21:00").isFailure)
    }
}
