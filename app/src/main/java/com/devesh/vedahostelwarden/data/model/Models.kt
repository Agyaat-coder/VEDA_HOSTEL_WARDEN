package com.devesh.vedahostelwarden.data.model

enum class ActivationStatus {
    ACTIVE,
    PENDING_ACTIVATION,
    INACTIVE
}

enum class SessionType {
    MORNING,
    EVENING
}

enum class SessionStatus {
    SCHEDULED,
    ACTIVE,
    CLOSED,
    CANCELLED
}

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    NOT_MARKED
}

enum class TargetAudience {
    ALL_STUDENTS,
    SPECIFIC_HOSTEL,
    SPECIFIC_ROOM
}

enum class NoticeStatus {
    PUBLISHED,
    SCHEDULED,
    DRAFT,
    ARCHIVED
}

data class Warden(
    val uid: String = "",
    val name: String = "",
    val role: String = "warden",
    val email: String = "",
    val phone: String = "",
    val hostelId: String? = null,
    val hostelName: String = "",
    val profileImageUrl: String? = null,
    val createdAt: Any? = null
) {
    val wardenId: String
        get() = uid
}

data class Student(
    val studentId: String = "",
    val fullName: String = "",
    val rollNumber: String = "",
    val email: String = "",
    val phone: String = "",
    val course: String = "B.Tech",
    val branch: String = "General",
    val year: String = "1st Year",
    val hostelId: String = "",
    val hostelName: String = "",
    val roomId: String = "",
    val roomNumber: String = "",
    val floor: String = "",
    val activationStatus: ActivationStatus = ActivationStatus.PENDING_ACTIVATION,
    val activationCode: String = "",
    val createdAt: Any? = null,
    val activated: Boolean = false,
    val studentUid: String? = null,
    val fatherName: String = "",
    val joinedVia: String = "",
    val hostelCode: String = ""
) {
    val name: String
        get() = fullName
}

data class ActivationKeyInfo(
    val studentId: String,
    val studentName: String,
    val rollNumber: String,
    val roomNumber: String,
    val floor: String,
    val plaintextKey: String,
    val keyHash: String,
    val isUsed: Boolean = false,
    val excelOrderIndex: Int
)

data class Hostel(
    val hostelId: String = "",
    val name: String = "",
    val location: String = "",
    val address: String = "Block A, Campus Area",
    val city: String = "New Delhi",
    val state: String = "Delhi",
    val pinCode: String = "110001",
    val description: String = "",
    val wardenId: String = "",
    val wardenName: String = "",
    val totalStudents: Int = 0,
    val totalRooms: Int = 0,
    val totalFloors: Int = 1,
    val occupancyPercentage: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
    val isActive: Boolean = true,
    val hostelCode: String = ""
) {
    val createdBy: String
        get() = wardenId
}

data class Room(
    val roomId: String,
    val hostelId: String,
    val roomNumber: String,
    val floor: String,
    val capacity: Int,
    val occupied: Int
) {
    val available: Int
        get() = (capacity - occupied).coerceAtLeast(0)
    val isFull: Boolean
        get() = occupied >= capacity
}

data class AttendanceSession(
    val sessionId: String,
    val hostelId: String,
    val hostelName: String,
    val sessionType: SessionType,
    val date: String,
    val startTime: String,
    val endTime: String,
    val status: SessionStatus,
    val createdBy: String,
    val createdAt: String
)

data class AttendanceRecord(
    val recordId: String = "",
    val sessionId: String = "",
    val studentId: String = "",
    val studentUid: String? = null,
    val studentName: String = "",
    val rollNumber: String = "",
    val roomNumber: String = "",
    val hostelId: String = "",
    val sessionType: SessionType = SessionType.MORNING,
    val status: AttendanceStatus = AttendanceStatus.PRESENT,
    val markedAt: Any? = null
)

data class AttendanceRowItem(
    val studentId: String,
    val fullName: String,
    val rollNumber: String,
    val roomNumber: String,
    val floor: String,
    val isPresent: Boolean,
    val markedAtText: String? = null
)

data class Notice(
    val noticeId: String = "",
    val title: String = "",
    val message: String = "",
    val targetAudience: TargetAudience = TargetAudience.ALL_STUDENTS,
    val targetDetail: String = "All Students",
    val scheduleTime: String = "Send Now",
    val status: NoticeStatus = NoticeStatus.PUBLISHED,
    val createdBy: String = "",
    val createdAt: Any? = null,
    val description: String = message,
    val category: String = "General",
    val isActive: Boolean = true,
    val createdByName: String = createdBy,
    val updatedAt: Any? = null
)

data class MessMenu(
    val dayOfWeek: String = "MONDAY",
    val hostelId: String = "",
    val menuId: String = dayOfWeek,
    val breakfast: String = "",
    val lunch: String = "",
    val dinner: String = "",
    val specialNote: String = "",
    val isPublished: Boolean = true,
    val createdBy: String = "",
    val createdAt: Any? = null,
    val updatedAt: Any? = null
) {
    val displayDayName: String
        get() = when (dayOfWeek.trim().uppercase()) {
            "SUNDAY" -> "Sunday"
            "MONDAY" -> "Monday"
            "TUESDAY" -> "Tuesday"
            "WEDNESDAY" -> "Wednesday"
            "THURSDAY" -> "Thursday"
            "FRIDAY" -> "Friday"
            "SATURDAY" -> "Saturday"
            else -> dayOfWeek.lowercase().replaceFirstChar { it.uppercase() }
        }
}

data class HostelContact(
    val contactId: String = "",
    val hostelId: String = "",
    val name: String = "",
    val role: String = "",
    val phone: String = "",
    val isEmergency: Boolean = false,
    val title: String = "",
    val department: String = "",
    val phoneNumber: String = phone,
    val email: String = "",
    val description: String = "",
    val isActive: Boolean = true,
    val priority: Int = 1,
    val createdAt: Any? = null,
    val updatedAt: Any? = null
)

data class SupportReport(
    val reportId: String = "",
    val hostelId: String = "",
    val studentId: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val roomNumber: String = "",
    val studentPhone: String = "",
    val category: String = "General",
    val description: String = "",
    val status: String = "OPEN",
    val createdAt: Any? = null,
    val updatedAt: Any? = null
) {
    val createdAtMillis: Long
        get() = when (val c = createdAt) {
            is com.google.firebase.Timestamp -> c.toDate().time
            is java.util.Date -> c.time
            is Long -> c
            is Number -> c.toLong()
            is String -> c.toLongOrNull() ?: 0L
            else -> 0L
        }
}

data class StudentFeedback(
    val feedbackId: String = "",
    val hostelId: String = "",
    val studentId: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val roomNumber: String = "",
    val rating: Int = 5,
    val message: String = "",
    val createdAt: Any? = null
) {
    val createdAtMillis: Long
        get() = when (val c = createdAt) {
            is com.google.firebase.Timestamp -> c.toDate().time
            is java.util.Date -> c.time
            is Long -> c
            is Number -> c.toLong()
            is String -> c.toLongOrNull() ?: 0L
            else -> 0L
        }
}

data class ActivationCode(
    val codeId: String,
    val code: String,
    val studentId: String,
    val studentName: String,
    val hostelId: String,
    val createdBy: String,
    val createdAt: String,
    val isUsed: Boolean
)
