package com.devesh.vedahostelwarden.data.util

object AttendanceScheduleValidator {

    private val TIME_24HR_REGEX = Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$")

    fun isValidTimeFormat(time: String): Boolean {
        return time.trim().matches(TIME_24HR_REGEX)
    }

    fun parseTimeToMinutes(time: String): Int {
        if (!isValidTimeFormat(time)) return -1
        val parts = time.trim().split(":")
        val hours = parts.getOrNull(0)?.toIntOrNull() ?: return -1
        val minutes = parts.getOrNull(1)?.toIntOrNull() ?: return -1
        return hours * 60 + minutes
    }

    fun validateSchedule(
        morningStart: String,
        morningEnd: String,
        eveningStart: String,
        eveningEnd: String
    ): Result<Unit> {
        val trimmedMStart = morningStart.trim()
        val trimmedMEnd = morningEnd.trim()
        val trimmedEStart = eveningStart.trim()
        val trimmedEEnd = eveningEnd.trim()

        if (!isValidTimeFormat(trimmedMStart)) {
            return Result.failure(Exception("Invalid Morning Start Time format '$morningStart'. Use HH:mm (00:00 to 23:59)."))
        }
        if (!isValidTimeFormat(trimmedMEnd)) {
            return Result.failure(Exception("Invalid Morning End Time format '$morningEnd'. Use HH:mm (00:00 to 23:59)."))
        }
        if (!isValidTimeFormat(trimmedEStart)) {
            return Result.failure(Exception("Invalid Evening Start Time format '$eveningStart'. Use HH:mm (00:00 to 23:59)."))
        }
        if (!isValidTimeFormat(trimmedEEnd)) {
            return Result.failure(Exception("Invalid Evening End Time format '$eveningEnd'. Use HH:mm (00:00 to 23:59)."))
        }

        val mStartMins = parseTimeToMinutes(trimmedMStart)
        val mEndMins = parseTimeToMinutes(trimmedMEnd)
        val eStartMins = parseTimeToMinutes(trimmedEStart)
        val eEndMins = parseTimeToMinutes(trimmedEEnd)

        if (mStartMins >= mEndMins) {
            return Result.failure(Exception("Morning Start Time ($trimmedMStart) must be earlier than Morning End Time ($trimmedMEnd)."))
        }
        if (eStartMins >= eEndMins) {
            return Result.failure(Exception("Evening Start Time ($trimmedEStart) must be earlier than Evening End Time ($trimmedEEnd)."))
        }

        if (mEndMins > eStartMins) {
            return Result.failure(Exception("Morning and Evening attendance windows must not overlap. Morning ends at $trimmedMEnd but Evening starts at $trimmedEStart."))
        }

        return Result.success(Unit)
    }
}
