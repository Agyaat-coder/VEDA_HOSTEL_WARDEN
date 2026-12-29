package com.devesh.vedahostelwarden.data.model

data class AttendanceSchedule(
    val hostelId: String = "",
    val morningStart: String = "07:00",
    val morningEnd: String = "09:00",
    val eveningStart: String = "19:00",
    val eveningEnd: String = "21:00",
    val timezone: String = "Asia/Kolkata",
    val isConfigured: Boolean = true,
    val updatedAt: Any? = null,
    val updatedBy: String = ""
)

enum class ResolvedSessionStatus {
    UPCOMING,
    ACTIVE,
    CLOSED
}

enum class CurrentActiveSessionState {
    NO_ACTIVE_SESSION,
    MORNING_ACTIVE,
    EVENING_ACTIVE
}

data class ResolvedSessionInfo(
    val sessionId: String,
    val hostelId: String,
    val dateStr: String,
    val sessionType: SessionType,
    val startTimeStr: String,
    val endTimeStr: String,
    val timezone: String = "Asia/Kolkata",
    val status: ResolvedSessionStatus
)
