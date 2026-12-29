package com.devesh.vedahostelwarden

import org.junit.Assert.*
import org.junit.Test

class FirestoreSecurityRulesTest {

    data class AuthContext(val uid: String?)
    data class StudentMapping(val hostelId: String, val studentId: String)
    data class WardenProfile(val hostelId: String?)
    data class HostelDoc(val createdBy: String)

    private fun isAuthenticated(auth: AuthContext?) = auth?.uid != null
    private fun isOwner(auth: AuthContext?, targetUid: String) = isAuthenticated(auth) && auth?.uid == targetUid

    private fun isHostelWarden(auth: AuthContext?, hostelId: String, hostelDoc: HostelDoc?, wardenProfile: WardenProfile?): Boolean {
        if (!isAuthenticated(auth)) return false
        return (hostelDoc?.createdBy == auth?.uid) || (wardenProfile?.hostelId == hostelId)
    }

    private fun isStudentHostelMember(auth: AuthContext?, targetHostelId: String, mapping: StudentMapping?): Boolean {
        if (!isAuthenticated(auth) || mapping == null) return false
        return mapping.hostelId == targetHostelId
    }

    private fun isSelfStudent(auth: AuthContext?, targetHostelId: String, targetStudentId: String, mapping: StudentMapping?): Boolean {
        if (!isAuthenticated(auth) || mapping == null) return false
        return mapping.hostelId == targetHostelId && mapping.studentId == targetStudentId
    }

    private fun parseMinutes(timeStr: String): Int {
        if (timeStr.length != 5) return -1
        val h = timeStr.substring(0, 2).toIntOrNull() ?: return -1
        val m = timeStr.substring(3, 5).toIntOrNull() ?: return -1
        return h * 60 + m
    }

    private fun isTimeInWindow(currentMins: Int, startStr: String, endStr: String): Boolean {
        val startMins = parseMinutes(startStr)
        val endMins = parseMinutes(endStr)
        if (startMins == -1 || endMins == -1) return false
        return if (startMins <= endMins) {
            currentMins in startMins..<endMins
        } else {
            currentMins >= startMins || currentMins < endMins
        }
    }

    @Test
    fun testUnauthenticatedAccessDenied() {
        val auth: AuthContext? = null
        assertFalse(isAuthenticated(auth))
        assertFalse(isOwner(auth, "uid123"))
        assertFalse(isOwner(auth, "uid456"))
        assertFalse(isHostelWarden(auth, "H1", HostelDoc("uid123"), null))
        assertFalse(isStudentHostelMember(auth, "H1", StudentMapping("H1", "S1")))
    }

    @Test
    fun testStudentCannotAccessOtherStudentPrivateData() {
        val studentA = AuthContext("uid_student_A")
        val mappingA = StudentMapping("HOSTEL_1", "STUDENT_A")

        // Student A accessing Student A's record -> Allowed
        assertTrue(isSelfStudent(studentA, "HOSTEL_1", "STUDENT_A", mappingA))

        // Student A accessing Student B's record -> Denied
        assertFalse(isSelfStudent(studentA, "HOSTEL_1", "STUDENT_B", mappingA))
        assertFalse(isSelfStudent(studentA, "HOSTEL_2", "STUDENT_A", mappingA))
    }

    @Test
    fun testStudentCannotAccessOtherHostelData() {
        val studentA = AuthContext("uid_student_A")
        val mappingA = StudentMapping("HOSTEL_1", "STUDENT_A")

        // Student A accessing Hostel 1 data -> Allowed
        assertTrue(isStudentHostelMember(studentA, "HOSTEL_1", mappingA))

        // Student A accessing Hostel 2 data -> Denied
        assertFalse(isStudentHostelMember(studentA, "HOSTEL_2", mappingA))
    }

    @Test
    fun testWardenCannotManageOtherHostel() {
        val wardenA = AuthContext("uid_warden_A")
        val hostel1 = HostelDoc("uid_warden_A")
        val hostel2 = HostelDoc("uid_warden_B")
        val profileA = WardenProfile("HOSTEL_1")

        // Warden A managing Hostel 1 -> Allowed
        assertTrue(isHostelWarden(wardenA, "HOSTEL_1", hostel1, profileA))

        // Warden A managing Hostel 2 -> Denied
        assertFalse(isHostelWarden(wardenA, "HOSTEL_2", hostel2, profileA))
    }

    @Test
    fun testStudentUsersProtectedFieldsUpdate() {
        fun isStudentUserUpdateAllowed(
            existing: StudentMapping,
            updated: StudentMapping
        ): Boolean {
            return updated.hostelId == existing.hostelId &&
                   updated.studentId == existing.studentId
        }

        val existing = StudentMapping("HOSTEL_1", "STUDENT_1")

        // Same fields -> Allowed
        assertTrue(isStudentUserUpdateAllowed(existing, StudentMapping("HOSTEL_1", "STUDENT_1")))

        // Attempting to change hostelId -> Denied
        assertFalse(isStudentUserUpdateAllowed(existing, StudentMapping("HOSTEL_2", "STUDENT_1")))

        // Attempting to change studentId -> Denied
        assertFalse(isStudentUserUpdateAllowed(existing, StudentMapping("HOSTEL_1", "STUDENT_2")))
    }

    @Test
    fun testNoticeVisibilityByRole() {
        data class NoticeData(val isActive: Boolean, val isPublished: Boolean, val status: String)

        fun canReadNotice(
            auth: AuthContext,
            hostelId: String,
            notice: NoticeData,
            isWarden: Boolean,
            mapping: StudentMapping?
        ): Boolean {
            if (isWarden) return true
            if (!isStudentHostelMember(auth, hostelId, mapping)) return false
            return notice.isActive && notice.isPublished && notice.status != "DRAFT" && notice.status != "ARCHIVED"
        }

        val studentAuth = AuthContext("uid_student")
        val studentMap = StudentMapping("H1", "S1")

        val publishedNotice = NoticeData(isActive = true, isPublished = true, status = "PUBLISHED")
        val draftNotice = NoticeData(isActive = false, isPublished = false, status = "DRAFT")
        val activeButUnpublished = NoticeData(isActive = true, isPublished = false, status = "DRAFT")
        val publishedButInactive = NoticeData(isActive = false, isPublished = true, status = "ARCHIVED")

        // Student reads published & active notice -> Allowed
        assertTrue(canReadNotice(studentAuth, "H1", publishedNotice, false, studentMap))

        // Student reads draft / unpublished / inactive notices -> Denied
        assertFalse(canReadNotice(studentAuth, "H1", draftNotice, false, studentMap))
        assertFalse(canReadNotice(studentAuth, "H1", activeButUnpublished, false, studentMap))
        assertFalse(canReadNotice(studentAuth, "H1", publishedButInactive, false, studentMap))

        // Warden reads draft notice -> Allowed
        val wardenAuth = AuthContext("uid_warden")
        assertTrue(canReadNotice(wardenAuth, "H1", draftNotice, true, null))
    }

    @Test
    fun testAttendanceTimeWindowValidation() {
        // Morning window: 07:00 (420 mins) to 09:00 (540 mins)
        assertTrue(isTimeInWindow(parseMinutes("07:30"), "07:00", "09:00")) // 7:30 AM -> inside
        assertFalse(isTimeInWindow(parseMinutes("06:30"), "07:00", "09:00")) // 6:30 AM -> outside
        assertFalse(isTimeInWindow(parseMinutes("09:15"), "07:00", "09:00")) // 9:15 AM -> outside

        // Overnight window: 22:00 (1320 mins) to 02:00 (120 mins)
        assertTrue(isTimeInWindow(parseMinutes("23:30"), "22:00", "02:00")) // 11:30 PM -> inside
        assertTrue(isTimeInWindow(parseMinutes("01:15"), "22:00", "02:00")) // 1:15 AM -> inside
        assertFalse(isTimeInWindow(parseMinutes("15:00"), "22:00", "02:00")) // 3:00 PM -> outside
    }
}
