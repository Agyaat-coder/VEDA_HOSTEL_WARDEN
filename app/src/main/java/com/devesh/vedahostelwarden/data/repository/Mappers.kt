package com.devesh.vedahostelwarden.data.repository

import com.devesh.vedahostelwarden.data.local.entity.*
import com.devesh.vedahostelwarden.data.model.*

// --- WARDEN ---
fun WardenEntity.toDomain(): Warden = Warden(
    uid = uid,
    name = name,
    role = role,
    email = email,
    phone = phone,
    hostelId = hostelId,
    hostelName = hostelName,
    profileImageUrl = profileImageUrl,
    createdAt = createdAt
)

fun Warden.toEntity(syncState: String = "SYNCED"): WardenEntity = WardenEntity(
    uid = uid,
    name = name,
    role = role,
    email = email,
    phone = phone,
    hostelId = hostelId,
    hostelName = hostelName,
    profileImageUrl = profileImageUrl,
    createdAt = createdAt as? Long,
    syncState = syncState
)

// --- HOSTEL ---
fun HostelEntity.toDomain(): Hostel = Hostel(
    hostelId = hostelId,
    name = name,
    location = location,
    address = address,
    city = city,
    state = state,
    pinCode = pinCode,
    description = description,
    wardenId = wardenId,
    wardenName = wardenName,
    totalStudents = totalStudents,
    totalRooms = totalRooms,
    totalFloors = totalFloors,
    occupancyPercentage = occupancyPercentage,
    hostelCode = hostelCode,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isActive = isActive
)

fun Hostel.toEntity(syncState: String = "SYNCED"): HostelEntity = HostelEntity(
    hostelId = hostelId,
    name = name,
    location = location,
    address = address,
    city = city,
    state = state,
    pinCode = pinCode,
    description = description,
    wardenId = wardenId,
    wardenName = wardenName,
    totalStudents = totalStudents,
    totalRooms = totalRooms,
    totalFloors = totalFloors,
    occupancyPercentage = occupancyPercentage,
    hostelCode = hostelCode,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isActive = isActive,
    syncState = syncState
)

// --- ROOM ---
fun RoomEntity.toDomain(): Room = Room(
    roomId = roomId,
    hostelId = hostelId,
    roomNumber = roomNumber,
    floor = floor,
    capacity = capacity,
    occupied = occupied
)

fun Room.toEntity(syncState: String = "SYNCED"): RoomEntity = RoomEntity(
    roomId = roomId,
    hostelId = hostelId,
    roomNumber = roomNumber,
    normalizedRoomNumber = com.devesh.vedahostelwarden.data.util.RoomUtils.normalizeRoomNumber(roomNumber),
    floor = floor,
    capacity = capacity,
    occupied = occupied,
    syncState = syncState
)

// --- STUDENT ---
fun StudentEntity.toDomain(): Student = Student(
    studentId = studentId,
    fullName = fullName,
    fatherName = fatherName,
    rollNumber = rollNumber,
    email = email,
    phone = phone,
    course = course,
    branch = branch,
    year = year,
    hostelId = hostelId,
    hostelName = hostelName,
    hostelCode = hostelCode,
    roomId = roomId,
    roomNumber = roomNumber,
    floor = floor,
    activationStatus = try { ActivationStatus.valueOf(activationStatus) } catch (_: Exception) { ActivationStatus.PENDING_ACTIVATION },
    activationCode = activationCode,
    joinedVia = joinedVia,
    createdAt = createdAt,
    activated = activated,
    studentUid = studentUid
)

fun Student.toEntity(syncState: String = "SYNCED"): StudentEntity = StudentEntity(
    studentId = studentId,
    fullName = fullName,
    fatherName = fatherName,
    rollNumber = rollNumber,
    email = email,
    phone = phone,
    course = course,
    branch = branch,
    year = year,
    hostelId = hostelId,
    hostelName = hostelName,
    hostelCode = hostelCode,
    roomId = roomId,
    roomNumber = roomNumber,
    floor = floor,
    activationStatus = activationStatus.name,
    activationCode = activationCode,
    joinedVia = joinedVia,
    activated = activated,
    studentUid = studentUid,
    createdAt = createdAt as? String ?: "",
    syncState = syncState
)

// --- ACTIVATION KEY ---
fun ActivationKeyEntity.toDomain(): ActivationKeyInfo = ActivationKeyInfo(
    studentId = studentId,
    studentName = studentName,
    rollNumber = rollNumber,
    roomNumber = roomNumber,
    floor = floor,
    plaintextKey = plaintextKey,
    keyHash = keyHash,
    isUsed = isUsed,
    excelOrderIndex = 0
)

fun ActivationKeyInfo.toEntity(hostelId: String, syncState: String = "SYNCED"): ActivationKeyEntity = ActivationKeyEntity(
    keyId = "KEY_$studentId",
    studentId = studentId,
    hostelId = hostelId,
    studentName = studentName,
    rollNumber = rollNumber,
    roomNumber = roomNumber,
    floor = floor,
    plaintextKey = plaintextKey,
    keyHash = keyHash,
    isUsed = isUsed,
    createdAt = System.currentTimeMillis(),
    syncState = syncState
)

// --- ATTENDANCE SCHEDULE ---
fun AttendanceScheduleEntity.toDomain(): AttendanceSchedule = AttendanceSchedule(
    hostelId = hostelId,
    morningStart = morningStart,
    morningEnd = morningEnd,
    eveningStart = eveningStart,
    eveningEnd = eveningEnd,
    timezone = timezone,
    isConfigured = isConfigured,
    updatedAt = updatedAt,
    updatedBy = updatedBy
)

fun AttendanceSchedule.toEntity(syncState: String = "SYNCED"): AttendanceScheduleEntity = AttendanceScheduleEntity(
    hostelId = hostelId,
    morningStart = morningStart,
    morningEnd = morningEnd,
    eveningStart = eveningStart,
    eveningEnd = eveningEnd,
    timezone = timezone,
    isConfigured = isConfigured,
    updatedAt = System.currentTimeMillis(),
    updatedBy = updatedBy,
    syncState = syncState
)

// --- ATTENDANCE SESSION ---
fun AttendanceSessionEntity.toDomain(): AttendanceSession = AttendanceSession(
    sessionId = sessionId,
    hostelId = hostelId,
    hostelName = hostelName,
    sessionType = try { SessionType.valueOf(sessionType) } catch (_: Exception) { SessionType.MORNING },
    date = date,
    startTime = startTime,
    endTime = endTime,
    status = try { SessionStatus.valueOf(status) } catch (_: Exception) { SessionStatus.SCHEDULED },
    createdBy = createdBy,
    createdAt = createdAt
)

fun AttendanceSession.toEntity(syncState: String = "SYNCED"): AttendanceSessionEntity = AttendanceSessionEntity(
    sessionId = sessionId,
    hostelId = hostelId,
    hostelName = hostelName,
    sessionType = sessionType.name,
    date = date,
    startTime = startTime,
    endTime = endTime,
    status = status.name,
    createdBy = createdBy,
    createdAt = createdAt,
    syncState = syncState
)

// --- ATTENDANCE RECORD ---
fun AttendanceRecordEntity.toDomain(): AttendanceRecord = AttendanceRecord(
    recordId = recordId,
    sessionId = sessionId,
    studentId = studentId,
    studentUid = studentUid,
    studentName = studentName,
    rollNumber = rollNumber,
    roomNumber = roomNumber,
    hostelId = hostelId,
    sessionType = try { SessionType.valueOf(sessionType) } catch (_: Exception) { SessionType.MORNING },
    status = try { AttendanceStatus.valueOf(status) } catch (_: Exception) { AttendanceStatus.NOT_MARKED },
    markedAt = markedAt
)

fun AttendanceRecord.toEntity(syncState: String = "SYNCED"): AttendanceRecordEntity = AttendanceRecordEntity(
    recordId = recordId,
    sessionId = sessionId,
    studentId = studentId,
    studentUid = studentUid,
    studentName = studentName,
    rollNumber = rollNumber,
    roomNumber = roomNumber,
    hostelId = hostelId,
    sessionType = sessionType.name,
    status = status.name,
    markedAt = markedAt as? String,
    markedAtTimestamp = System.currentTimeMillis(),
    syncState = syncState
)

fun formatAuthorDisplayName(rawName: String?, uid: String, fallbackWardenName: String? = null): String {
    val trimmed = rawName?.trim()
    if (!trimmed.isNullOrBlank() && trimmed != uid && !(trimmed.length > 20 && !trimmed.contains(" "))) {
        return trimmed
    }
    if (!fallbackWardenName.isNullOrBlank() && !(fallbackWardenName.length > 20 && !fallbackWardenName.contains(" "))) {
        return fallbackWardenName.trim()
    }
    return "Warden"
}

// --- NOTICE ---
private fun anyToEpochMillis(value: Any?): Long? {
    return when (value) {
        is com.google.firebase.Timestamp -> value.toDate().time
        is java.util.Date -> value.time
        is Long -> value
        is Number -> value.toLong()
        is String -> value.toLongOrNull()
        else -> null
    }
}

fun NoticeEntity.toDomain(currentWardenName: String? = null): Notice {
    val normalizedStatus = status.trim().uppercase()
    val published = isActive && normalizedStatus != "DRAFT" && normalizedStatus != "ARCHIVED"
    val domainStatus = when {
        published -> NoticeStatus.PUBLISHED
        normalizedStatus == "ARCHIVED" -> NoticeStatus.ARCHIVED
        else -> NoticeStatus.DRAFT
    }
    return Notice(
        noticeId = noticeId,
        title = title,
        message = message.ifBlank { description },
        description = description.ifBlank { message },
        category = category.ifBlank { "General" },
        targetAudience = try { TargetAudience.valueOf(targetAudience) } catch (_: Exception) { TargetAudience.ALL_STUDENTS },
        targetDetail = targetDetail,
        scheduleTime = scheduleTime,
        status = domainStatus,
        isActive = published,
        createdBy = createdBy,
        createdByName = formatAuthorDisplayName(createdByName, createdBy, currentWardenName),
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun Notice.toEntity(hostelId: String, syncState: String = "SYNCED"): NoticeEntity {
    val now = System.currentTimeMillis()
    val preservedCreatedAt = anyToEpochMillis(createdAt) ?: now
    val preservedUpdatedAt = anyToEpochMillis(updatedAt) ?: now
    val published = isActive && status != NoticeStatus.DRAFT && status != NoticeStatus.ARCHIVED
    return NoticeEntity(
        noticeId = noticeId,
        hostelId = hostelId,
        title = title,
        message = message,
        description = description,
        category = category,
        targetAudience = targetAudience.name,
        targetDetail = targetDetail,
        scheduleTime = scheduleTime,
        status = if (published) NoticeStatus.PUBLISHED.name else if (status == NoticeStatus.ARCHIVED) NoticeStatus.ARCHIVED.name else NoticeStatus.DRAFT.name,
        isActive = published,
        createdBy = createdBy,
        createdByName = createdByName,
        createdAt = preservedCreatedAt,
        updatedAt = preservedUpdatedAt,
        syncState = syncState
    )
}

// --- MESS MENU ---
fun MessMenuEntity.toDomain(): MessMenu = MessMenu(
    dayOfWeek = dayOfWeek,
    hostelId = hostelId,
    menuId = menuId,
    breakfast = breakfast,
    lunch = lunch,
    dinner = dinner,
    specialNote = specialNote,
    isPublished = isPublished,
    createdBy = createdBy,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun MessMenu.toEntity(syncState: String = "SYNCED"): MessMenuEntity {
    val now = System.currentTimeMillis()
    val canonicalDay = dayOfWeek.trim().uppercase()
    return MessMenuEntity(
        menuId = canonicalDay.ifBlank { menuId },
        dayOfWeek = canonicalDay,
        hostelId = hostelId,
        breakfast = breakfast,
        lunch = lunch,
        dinner = dinner,
        specialNote = specialNote,
        isPublished = isPublished,
        createdBy = createdBy,
        createdAt = anyToEpochMillis(createdAt) ?: now,
        updatedAt = anyToEpochMillis(updatedAt) ?: now,
        syncState = syncState
    )
}

// --- HOSTEL CONTACT ---
fun HostelContactEntity.toDomain(): HostelContact = HostelContact(
    contactId = contactId,
    hostelId = hostelId,
    name = name,
    role = role,
    title = title,
    department = department,
    phone = phone,
    phoneNumber = phoneNumber,
    email = email,
    description = description,
    isEmergency = isEmergency,
    isActive = isActive,
    priority = priority,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun HostelContact.toEntity(syncState: String = "SYNCED"): HostelContactEntity {
    val now = System.currentTimeMillis()
    return HostelContactEntity(
        contactId = contactId,
        hostelId = hostelId,
        name = name,
        role = role,
        title = title,
        department = department,
        phone = phone,
        phoneNumber = phoneNumber,
        email = email,
        description = description,
        isEmergency = isEmergency,
        isActive = isActive,
        priority = priority,
        createdAt = anyToEpochMillis(createdAt) ?: now,
        updatedAt = now,
        syncState = syncState
    )
}

// --- SUPPORT REPORT ---
fun SupportReportEntity.toDomain(): SupportReport = SupportReport(
    reportId = reportId,
    hostelId = hostelId,
    studentId = studentId,
    studentUid = studentUid,
    studentName = studentName,
    roomNumber = roomNumber,
    studentPhone = studentPhone,
    category = category,
    description = description,
    status = status,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun SupportReport.toEntity(syncState: String = "SYNCED"): SupportReportEntity = SupportReportEntity(
    reportId = reportId,
    hostelId = hostelId,
    studentId = studentId,
    studentUid = studentUid,
    studentName = studentName,
    roomNumber = roomNumber,
    studentPhone = studentPhone,
    category = category,
    description = description,
    status = status,
    createdAt = createdAtMillis,
    updatedAt = System.currentTimeMillis(),
    syncState = syncState
)

// --- STUDENT FEEDBACK ---
fun StudentFeedbackEntity.toDomain(): StudentFeedback = StudentFeedback(
    feedbackId = feedbackId,
    hostelId = hostelId,
    studentId = studentId,
    studentUid = studentUid,
    studentName = studentName,
    roomNumber = roomNumber,
    rating = rating,
    message = message,
    createdAt = createdAt
)

fun StudentFeedback.toEntity(syncState: String = "SYNCED"): StudentFeedbackEntity = StudentFeedbackEntity(
    feedbackId = feedbackId,
    hostelId = hostelId,
    studentId = studentId,
    studentUid = studentUid,
    studentName = studentName,
    roomNumber = roomNumber,
    rating = rating,
    message = message,
    createdAt = System.currentTimeMillis(),
    syncState = syncState
)
