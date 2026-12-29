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

    // ===== Spark-Safe Hostel Code Lookup & Self-Join Rules =====

    data class HostelCodeDoc(
        val code: String,
        val hostelId: String,
        val isActive: Boolean,
        val createdBy: String
    )

    data class SelfJoinMappingDoc(
        val studentUid: String,
        val studentId: String,
        val hostelId: String,
        val hostelCode: String,
        val isActivated: Boolean,
        val isActive: Boolean
    )

    data class SelfJoinStudentDoc(
        val studentUid: String,
        val studentId: String,
        val hostelId: String,
        val hostelCode: String,
        val activated: Boolean,
        val isActivated: Boolean,
        val isActive: Boolean,
        val deactivated: Boolean,
        val activationStatus: String,
        val joinedVia: String,
        val fullName: String,
        val fatherName: String,
        val branch: String,
        val roomNumber: String,
        val phone: String
    )

    private fun canGetHostelCode(auth: AuthContext?) = isAuthenticated(auth)

    private fun canListHostelCode(
        auth: AuthContext?,
        isAnonymous: Boolean,
        hasStudentMapping: Boolean,
        doc: HostelCodeDoc
    ): Boolean {
        return isAuthenticated(auth) && !isAnonymous && !hasStudentMapping && doc.createdBy == auth?.uid
    }

    private fun canWriteHostelCode(
        auth: AuthContext?,
        docId: String,
        req: HostelCodeDoc,
        hostelDoc: HostelDoc?,
        wardenProfile: WardenProfile?
    ): Boolean {
        return isHostelWarden(auth, req.hostelId, hostelDoc, wardenProfile) &&
            req.createdBy == auth?.uid &&
            req.code == docId &&
            req.hostelId.isNotEmpty()
    }

    private fun canCreateStudentUserSelfJoin(
        auth: AuthContext?,
        userUid: String,
        isWarden: Boolean,
        hasExistingMapping: Boolean,
        req: SelfJoinMappingDoc,
        codeDoc: HostelCodeDoc?,
        studentDocExistsAfter: Boolean
    ): Boolean {
        return isOwner(auth, userUid) &&
            !isWarden &&
            !hasExistingMapping &&
            req.studentUid == userUid &&
            req.studentId == userUid &&
            req.isActivated &&
            req.isActive &&
            req.hostelId.isNotEmpty() &&
            req.hostelCode.length >= 4 &&
            codeDoc != null &&
            codeDoc.hostelId == req.hostelId &&
            codeDoc.isActive &&
            studentDocExistsAfter
    }

    private fun canCreateStudentSelfJoin(
        auth: AuthContext?,
        hostelId: String,
        studentId: String,
        isWarden: Boolean,
        hasExistingMapping: Boolean,
        req: SelfJoinStudentDoc,
        codeDoc: HostelCodeDoc?,
        mappingAfter: StudentMapping?
    ): Boolean {
        return isOwner(auth, studentId) &&
            !isWarden &&
            !hasExistingMapping &&
            req.studentUid == auth?.uid &&
            req.studentId == studentId &&
            req.hostelId == hostelId &&
            req.hostelCode.length >= 4 &&
            codeDoc != null &&
            codeDoc.hostelId == hostelId &&
            codeDoc.isActive &&
            req.activated &&
            req.isActivated &&
            req.isActive &&
            !req.deactivated &&
            req.activationStatus == "ACTIVATED" &&
            req.joinedVia == "HOSTEL_CODE" &&
            req.fullName.length >= 2 &&
            req.fatherName.length >= 2 &&
            req.branch.isNotEmpty() &&
            req.roomNumber.isNotEmpty() &&
            req.phone.length >= 10 &&
            mappingAfter != null &&
            mappingAfter.hostelId == hostelId &&
            mappingAfter.studentId == studentId
    }

    @Test
    fun testHostelCodeAccessRules() {
        val wardenA = AuthContext("uid_warden_A")
        val wardenB = AuthContext("uid_warden_B")
        val student = AuthContext("uid_student_1")
        val hostelA = HostelDoc("uid_warden_A")
        val codeDoc = HostelCodeDoc("CHARAK4829", "HOSTEL_A", true, "uid_warden_A")

        // Authenticated get allowed; unauthenticated denied
        assertTrue(canGetHostelCode(student))
        assertTrue(canGetHostelCode(wardenA))
        assertFalse(canGetHostelCode(null))

        // List restricted to owning warden (no student or anonymous enumeration)
        assertTrue(canListHostelCode(wardenA, isAnonymous = false, hasStudentMapping = false, doc = codeDoc))
        assertFalse(canListHostelCode(wardenB, isAnonymous = false, hasStudentMapping = false, doc = codeDoc))
        assertFalse(canListHostelCode(student, isAnonymous = false, hasStudentMapping = true, doc = codeDoc))
        assertFalse(canListHostelCode(wardenA, isAnonymous = true, hasStudentMapping = false, doc = codeDoc))

        // Write restricted to hostel warden with matching code ID & createdBy
        assertTrue(canWriteHostelCode(wardenA, "CHARAK4829", codeDoc, hostelA, WardenProfile("HOSTEL_A")))
        assertFalse(canWriteHostelCode(wardenA, "WRONG9999", codeDoc, hostelA, WardenProfile("HOSTEL_A")))
        assertFalse(canWriteHostelCode(wardenB, "CHARAK4829", codeDoc, hostelA, WardenProfile("HOSTEL_B")))
    }

    @Test
    fun testStudentSelfJoinAtomicBatchRules() {
        val studentAuth = AuthContext("uid_s1")
        val activeCode = HostelCodeDoc("CHARAK4829", "HOSTEL_A", true, "uid_warden_A")
        val disabledCode = HostelCodeDoc("CHARAK4829", "HOSTEL_A", false, "uid_warden_A")

        val validMapping = SelfJoinMappingDoc("uid_s1", "uid_s1", "HOSTEL_A", "CHARAK4829", isActivated = true, isActive = true)
        val validStudent = SelfJoinStudentDoc(
            studentUid = "uid_s1",
            studentId = "uid_s1",
            hostelId = "HOSTEL_A",
            hostelCode = "CHARAK4829",
            activated = true,
            isActivated = true,
            isActive = true,
            deactivated = false,
            activationStatus = "ACTIVATED",
            joinedVia = "HOSTEL_CODE",
            fullName = "Aarav Sharma",
            fatherName = "Rajesh Sharma",
            branch = "CSE",
            roomNumber = "101",
            phone = "9876543210"
        )
        val mappingAfter = StudentMapping("HOSTEL_A", "uid_s1")

        // Valid atomic batch -> Allowed
        assertTrue(canCreateStudentUserSelfJoin(studentAuth, "uid_s1", false, false, validMapping, activeCode, true))
        assertTrue(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, false, validStudent, activeCode, mappingAfter))

        // Disabled hostel code -> Denied
        assertFalse(canCreateStudentUserSelfJoin(studentAuth, "uid_s1", false, false, validMapping, disabledCode, true))
        assertFalse(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, false, validStudent, disabledCode, mappingAfter))

        // Missing atomic counterpart -> Denied
        assertFalse(canCreateStudentUserSelfJoin(studentAuth, "uid_s1", false, false, validMapping, activeCode, false))
        assertFalse(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, false, validStudent, activeCode, null))

        // Warden UID or existing mapping -> Denied
        assertFalse(canCreateStudentUserSelfJoin(studentAuth, "uid_s1", true, false, validMapping, activeCode, true))
        assertFalse(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, true, validStudent, activeCode, mappingAfter))

        // Invalid fields (missing fatherName / short phone / wrong joinedVia) -> Denied
        assertFalse(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, false, validStudent.copy(fatherName = "R"), activeCode, mappingAfter))
        assertFalse(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, false, validStudent.copy(phone = "12345"), activeCode, mappingAfter))
        assertFalse(canCreateStudentSelfJoin(studentAuth, "HOSTEL_A", "uid_s1", false, false, validStudent.copy(joinedVia = "LEGACY"), activeCode, mappingAfter))
    }
}
