package com.devesh.vedahostelwarden.data.util

import com.devesh.vedahostelwarden.data.model.AttendanceSchedule
import com.devesh.vedahostelwarden.data.model.CurrentActiveSessionState
import com.devesh.vedahostelwarden.data.model.ResolvedSessionInfo
import com.devesh.vedahostelwarden.data.model.ResolvedSessionStatus
import com.devesh.vedahostelwarden.data.model.SessionType

object SessionResolver {

    fun generateSessionId(dateStr: String, sessionType: SessionType): String {
        val typeStr = when (sessionType) {
            SessionType.MORNING -> "MORNING"
            SessionType.EVENING -> "EVENING"
        }
        return "${dateStr.trim()}_$typeStr"
    }

    fun resolveSessionStatus(
        currentMinutes: Int,
        startTimeMinutes: Int,
        endTimeMinutes: Int
    ): ResolvedSessionStatus {
        return when {
            currentMinutes < startTimeMinutes -> ResolvedSessionStatus.UPCOMING
            currentMinutes in startTimeMinutes until endTimeMinutes -> ResolvedSessionStatus.ACTIVE
            else -> ResolvedSessionStatus.CLOSED
        }
    }

    fun resolveCurrentActiveState(
        schedule: AttendanceSchedule,
        currentMinutes: Int
    ): CurrentActiveSessionState {
        val mStart = AttendanceScheduleValidator.parseTimeToMinutes(schedule.morningStart)
        val mEnd = AttendanceScheduleValidator.parseTimeToMinutes(schedule.morningEnd)
        val eStart = AttendanceScheduleValidator.parseTimeToMinutes(schedule.eveningStart)
        val eEnd = AttendanceScheduleValidator.parseTimeToMinutes(schedule.eveningEnd)

        return when {
            currentMinutes in mStart until mEnd -> CurrentActiveSessionState.MORNING_ACTIVE
            currentMinutes in eStart until eEnd -> CurrentActiveSessionState.EVENING_ACTIVE
            else -> CurrentActiveSessionState.NO_ACTIVE_SESSION
        }
    }

    fun resolveDailySessions(
        schedule: AttendanceSchedule,
        dateStr: String,
        currentMinutes: Int
    ): Pair<ResolvedSessionInfo, ResolvedSessionInfo> {
        val mStartMins = AttendanceScheduleValidator.parseTimeToMinutes(schedule.morningStart)
        val mEndMins = AttendanceScheduleValidator.parseTimeToMinutes(schedule.morningEnd)
        val eStartMins = AttendanceScheduleValidator.parseTimeToMinutes(schedule.eveningStart)
        val eEndMins = AttendanceScheduleValidator.parseTimeToMinutes(schedule.eveningEnd)

        val morningStatus = resolveSessionStatus(currentMinutes, mStartMins, mEndMins)
        val eveningStatus = resolveSessionStatus(currentMinutes, eStartMins, eEndMins)

        val morningInfo = ResolvedSessionInfo(
            sessionId = generateSessionId(dateStr, SessionType.MORNING),
            hostelId = schedule.hostelId,
            dateStr = dateStr,
            sessionType = SessionType.MORNING,
            startTimeStr = schedule.morningStart,
            endTimeStr = schedule.morningEnd,
            timezone = schedule.timezone,
            status = morningStatus
        )

        val eveningInfo = ResolvedSessionInfo(
            sessionId = generateSessionId(dateStr, SessionType.EVENING),
            hostelId = schedule.hostelId,
            dateStr = dateStr,
            sessionType = SessionType.EVENING,
            startTimeStr = schedule.eveningStart,
            endTimeStr = schedule.eveningEnd,
            timezone = schedule.timezone,
            status = eveningStatus
        )

        return Pair(morningInfo, eveningInfo)
    }
}
