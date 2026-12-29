package com.devesh.vedahostelwarden.data.local

import androidx.room.TypeConverter
import com.devesh.vedahostelwarden.data.model.*

class Converters {

    @TypeConverter
    fun fromActivationStatus(status: ActivationStatus?): String {
        return status?.name ?: ActivationStatus.PENDING_ACTIVATION.name
    }

    @TypeConverter
    fun toActivationStatus(value: String?): ActivationStatus {
        return try {
            if (value != null) ActivationStatus.valueOf(value) else ActivationStatus.PENDING_ACTIVATION
        } catch (_: Exception) {
            ActivationStatus.PENDING_ACTIVATION
        }
    }

    @TypeConverter
    fun fromSessionType(type: SessionType?): String {
        return type?.name ?: SessionType.MORNING.name
    }

    @TypeConverter
    fun toSessionType(value: String?): SessionType {
        return try {
            if (value != null) SessionType.valueOf(value) else SessionType.MORNING
        } catch (_: Exception) {
            SessionType.MORNING
        }
    }

    @TypeConverter
    fun fromSessionStatus(status: SessionStatus?): String {
        return status?.name ?: SessionStatus.SCHEDULED.name
    }

    @TypeConverter
    fun toSessionStatus(value: String?): SessionStatus {
        return try {
            if (value != null) SessionStatus.valueOf(value) else SessionStatus.SCHEDULED
        } catch (_: Exception) {
            SessionStatus.SCHEDULED
        }
    }

    @TypeConverter
    fun fromAttendanceStatus(status: AttendanceStatus?): String {
        return status?.name ?: AttendanceStatus.NOT_MARKED.name
    }

    @TypeConverter
    fun toAttendanceStatus(value: String?): AttendanceStatus {
        return try {
            if (value != null) AttendanceStatus.valueOf(value) else AttendanceStatus.NOT_MARKED
        } catch (_: Exception) {
            AttendanceStatus.NOT_MARKED
        }
    }

    @TypeConverter
    fun fromTargetAudience(audience: TargetAudience?): String {
        return audience?.name ?: TargetAudience.ALL_STUDENTS.name
    }

    @TypeConverter
    fun toTargetAudience(value: String?): TargetAudience {
        return try {
            if (value != null) TargetAudience.valueOf(value) else TargetAudience.ALL_STUDENTS
        } catch (_: Exception) {
            TargetAudience.ALL_STUDENTS
        }
    }

    @TypeConverter
    fun fromNoticeStatus(status: NoticeStatus?): String {
        return status?.name ?: NoticeStatus.PUBLISHED.name
    }

    @TypeConverter
    fun toNoticeStatus(value: String?): NoticeStatus {
        return try {
            if (value != null) NoticeStatus.valueOf(value) else NoticeStatus.PUBLISHED
        } catch (_: Exception) {
            NoticeStatus.PUBLISHED
        }
    }
}
