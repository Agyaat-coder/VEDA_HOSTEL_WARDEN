package com.devesh.vedahostelwarden.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devesh.vedahostelwarden.data.model.*
import com.devesh.vedahostelwarden.data.repository.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

private fun userFacingError(error: Throwable, fallback: String): String {
    val message = error.message.orEmpty().lowercase()
    return when {
        "permission_denied" in message || "permission denied" in message -> "You do not have permission to complete this action."
        "unavailable" in message || "network" in message || "timed out" in message -> "Connection problem. Check your internet connection and try again."
        "deadline_exceeded" in message -> "The request took too long. Please try again."
        "already exists" in message -> "This item already exists. Refresh the screen and check the current details."
        else -> fallback
    }
}

class AuthViewModel(
    private val authRepo: AuthRepository = FirebaseAuthRepository
) : ViewModel() {
    val currentWarden: StateFlow<Warden?> = authRepo.currentWarden
    val isAuthenticated: StateFlow<Boolean> = authRepo.isAuthenticated
    val sessionState: StateFlow<AuthSessionState> = authRepo.sessionState

    private val _isInitializingSession = MutableStateFlow(false)
    val isInitializingSession: StateFlow<Boolean> = _isInitializingSession.asStateFlow()

    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating: StateFlow<Boolean> = _isAuthenticating.asStateFlow()

    fun initSession(context: Context, forceRetry: Boolean = false) {
        if (_isInitializingSession.value) return
        if (!forceRetry && sessionState.value is AuthSessionState.AuthenticatedWithHostel) return
        _isInitializingSession.value = true
        viewModelScope.launch {
            try {
                authRepo.initSession(context)
            } finally {
                _isInitializingSession.value = false
            }
        }
    }

    fun login(context: Context, email: String, pass: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (_isAuthenticating.value) return
        _isAuthenticating.value = true
        viewModelScope.launch {
            val result = authRepo.login(context, email, pass)
            _isAuthenticating.value = false
            result.onSuccess { onSuccess() }
                .onFailure { err ->
                    if (err !is FirebaseAuthRepository.MissingWardenProfileException) {
                        onError(userFacingError(err, "Invalid email or password."))
                    }
                }
        }
    }

    fun completeWardenProfile(
        context: Context,
        name: String,
        phone: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isAuthenticating.value) return
        _isAuthenticating.value = true
        viewModelScope.launch {
            val result = FirebaseAuthRepository.completeWardenProfile(context, name, phone)
            _isAuthenticating.value = false
            result.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to initialize warden profile.")) }
        }
    }

    fun register(
        context: Context,
        name: String,
        email: String,
        phone: String,
        pass: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isAuthenticating.value) return
        _isAuthenticating.value = true
        viewModelScope.launch {
            val result = authRepo.register(context, name, email, phone, pass)
            _isAuthenticating.value = false
            result.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Registration failed.")) }
        }
    }

    fun sendPasswordResetEmail(
        email: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = FirebaseAuthRepository.sendPasswordResetEmail(email)
            result.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to send password reset email.")) }
        }
    }

    fun logout(context: Context, onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepo.logout(context)
            onLoggedOut()
        }
    }
}

class DashboardViewModel(
    authRepo: AuthRepository = FirebaseAuthRepository,
    studentRepo: StudentRepository = RepositoryProvider.studentRepository,
    private val hostelRepo: HostelRepository = RepositoryProvider.hostelRepository,
    attendanceRepo: AttendanceRepository = RepositoryProvider.attendanceRepository,
    noticeRepo: NoticeRepository = RepositoryProvider.noticeRepository
) : ViewModel() {

    val warden: StateFlow<Warden?> = authRepo.currentWarden
    val hostel: StateFlow<Hostel?> = hostelRepo.hostel
    val hostelCodeActive: StateFlow<Boolean?> =
        (hostelRepo as? LocalFirstHostelRepository)?.hostelCodeActive
            ?: MutableStateFlow<Boolean?>(null).asStateFlow()
    val reports = RepositoryProvider.supportRepository.reportsFlow
    val students: StateFlow<List<Student>> = studentRepo.students
    val sessions: StateFlow<List<AttendanceSession>> = attendanceRepo.sessions
    val activeSession: StateFlow<AttendanceSession?> = attendanceRepo.activeSession
    val currentRecords: StateFlow<List<AttendanceRecord>> = attendanceRepo.currentRecords
    val liveAttendanceReady: StateFlow<Boolean> =
        (attendanceRepo as? LocalFirstAttendanceRepository)?.liveRecordsReady
            ?: MutableStateFlow(false).asStateFlow()
    val notices: StateFlow<List<Notice>> = noticeRepo.notices
    val contacts: StateFlow<List<HostelContact>> = hostelRepo.contacts
    val rooms: StateFlow<List<Room>> = hostelRepo.rooms
    val schedule: StateFlow<AttendanceSchedule?> = attendanceRepo.schedule
    val pendingSyncCount: StateFlow<Int> =
        (hostelRepo as? LocalFirstHostelRepository)?.pendingSyncCount
            ?: MutableStateFlow(0).asStateFlow()
    val failedSyncCount: StateFlow<Int> =
        (hostelRepo as? LocalFirstHostelRepository)?.failedSyncCount
            ?: MutableStateFlow(0).asStateFlow()
    val messMenu: StateFlow<List<MessMenu>> = RepositoryProvider.hostelRepository.messMenu

    fun refreshHostelCodeStatus() {
        viewModelScope.launch {
            (hostelRepo as? LocalFirstHostelRepository)?.refreshHostelCodeStatus()
        }
    }

    fun generateHostelCode(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = (hostelRepo as? LocalFirstHostelRepository)?.generateOrBackfillHostelCode()
                ?: Result.failure(Exception("Hostel code generation unavailable."))
            res.onSuccess { onSuccess(it) }
                .onFailure { onError(userFacingError(it, "Failed to generate hostel code.")) }
        }
    }

    val totalStudentsCount: StateFlow<Int> = students.map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val activatedStudentsCount: StateFlow<Int> = students.map { list ->
        list.count { it.activationStatus == ActivationStatus.ACTIVE || it.activated }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val pendingStudentsCount: StateFlow<Int> = students.map { list ->
        list.count { it.activationStatus == ActivationStatus.PENDING_ACTIVATION && !it.activated }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val studentsCount: StateFlow<Int> = totalStudentsCount
    val pendingCount: StateFlow<Int> = pendingStudentsCount

    val activeSessionsCount: StateFlow<Int> = activeSession.map { if (it != null) 1 else 0 }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val noticesCount: StateFlow<Int> = notices.map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val roomsCount: StateFlow<Int> = hostelRepo.rooms.map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
}

class StudentViewModel(
    private val studentRepo: StudentRepository = RepositoryProvider.studentRepository,
    private val hostelRepo: HostelRepository = RepositoryProvider.hostelRepository
) : ViewModel() {

    val students: StateFlow<List<Student>> = studentRepo.students
    val directoryError = RepositoryProvider.studentRepository.directoryError
    fun retryDirectory() = RepositoryProvider.studentRepository.retryDirectory()
    val isStudentsLoading: StateFlow<Boolean> = RepositoryProvider.studentRepository.isStudentsLoading
    val rooms: StateFlow<List<Room>> = hostelRepo.rooms

    fun getStudentById(studentId: String): Student? = studentRepo.getStudentById(studentId)

    fun addStudent(
        fullName: String,
        rollNumber: String,
        email: String,
        phone: String,
        course: String,
        branch: String,
        year: String,
        hostelId: String,
        hostelName: String,
        roomId: String,
        roomNumber: String,
        floor: String,
        onSuccess: (Student) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = studentRepo.addStudent(
                fullName, rollNumber, email, phone, course, branch, year,
                hostelId, hostelName, roomId, roomNumber, floor
            )
            result.onSuccess { onSuccess(it) }
                .onFailure { onError(userFacingError(it, "Failed to add student")) }
        }
    }

    fun generateNewCode(studentId: String, onGenerated: (String) -> Unit) {
        viewModelScope.launch {
            val newCode = studentRepo.generateActivationCode(studentId)
            onGenerated(newCode)
        }
    }

    fun setStudentActiveStatus(studentId: String, active: Boolean, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = if (studentRepo is LocalFirstStudentRepository) {
                studentRepo.setStudentActiveStatus(studentId, active)
            } else {
                Result.failure(Exception("Status update is unavailable."))
            }
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update student status")) }
        }
    }

    fun assignStudentToRoom(
        studentId: String,
        roomNumber: String,
        floor: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = studentRepo.assignStudentToRoom(studentId, roomNumber, floor)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to assign room")) }
        }
    }

    fun moveStudent(
        studentId: String,
        newRoomNumber: String,
        newFloor: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = studentRepo.moveStudent(studentId, newRoomNumber, newFloor)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to move student")) }
        }
    }

    fun removeStudentFromRoom(
        studentId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = studentRepo.removeStudentFromRoom(studentId)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to remove student from room")) }
        }
    }
}

class AttendanceViewModel(
    private val attendanceRepo: AttendanceRepository = RepositoryProvider.attendanceRepository,
    private val studentRepo: StudentRepository = RepositoryProvider.studentRepository
) : ViewModel() {

    val sessions: StateFlow<List<AttendanceSession>> = attendanceRepo.sessions
    val activeSession: StateFlow<AttendanceSession?> = attendanceRepo.activeSession
    val currentRecords: StateFlow<List<AttendanceRecord>> = attendanceRepo.currentRecords
    val liveAttendanceReady: StateFlow<Boolean> =
        (attendanceRepo as? LocalFirstAttendanceRepository)?.liveRecordsReady
            ?: MutableStateFlow(false).asStateFlow()
    val schedule: StateFlow<AttendanceSchedule?> = attendanceRepo.schedule
    val students: StateFlow<List<Student>> = studentRepo.students

    suspend fun loadHistory(prefix: String, reuseRecent: Boolean = false): List<AttendanceRecord> {
        val repo = attendanceRepo as? LocalFirstAttendanceRepository
            ?: error("Attendance history unavailable.")
        return repo.loadHistory(prefix, reuseRecent)
    }

    fun getAttendanceRowsForSession(
        sessionId: String,
        studentsList: List<Student>,
        recordsList: List<AttendanceRecord>
    ): List<AttendanceRowItem> {
        val recordMap = recordsList.filter { it.sessionId == sessionId }.associateBy { it.studentId }
        return studentsList.map { student ->
            val record = recordMap[student.studentId]
            val status = record?.status ?: AttendanceStatus.NOT_MARKED
            val isPresent = status == AttendanceStatus.PRESENT
            AttendanceRowItem(
                studentId = student.studentId,
                fullName = student.fullName,
                rollNumber = student.rollNumber,
                roomNumber = record?.roomNumber?.ifBlank { student.roomNumber } ?: student.roomNumber,
                floor = student.floor,
                isPresent = isPresent,
                markedAtText = when (status) {
                    AttendanceStatus.PRESENT -> "Present"
                    AttendanceStatus.ABSENT -> "Absent"
                    AttendanceStatus.NOT_MARKED -> null
                }
            )
        }
    }

    fun createSession(
        sessionType: SessionType,
        date: String,
        startTime: String,
        endTime: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = attendanceRepo.createSession(sessionType, date, startTime, endTime)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to create session")) }
        }
    }

    fun toggleRecordStatus(recordId: String, currentStatus: AttendanceStatus) {
        val nextStatus = when (currentStatus) {
            AttendanceStatus.NOT_MARKED -> AttendanceStatus.PRESENT
            AttendanceStatus.PRESENT -> AttendanceStatus.ABSENT
            AttendanceStatus.ABSENT -> AttendanceStatus.PRESENT
        }
        viewModelScope.launch {
            attendanceRepo.updateRecordStatus(recordId, nextStatus)
        }
    }

    fun markRecordStatus(recordId: String, status: AttendanceStatus) {
        viewModelScope.launch {
            attendanceRepo.updateRecordStatus(recordId, status)
        }
    }

    fun closeActiveSession(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = attendanceRepo.closeActiveSession()
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to close session")) }
        }
    }

    fun generateMonthlyRegister(
        context: Context,
        hostelId: String,
        hostelName: String,
        year: Int,
        month: Int,
        onSuccess: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val studentsList = studentRepo.students.value
                val recordsList = loadHistory(String.format(java.util.Locale.US, "%04d-%02d", year, month))

                val file = com.devesh.vedahostelwarden.data.util.AttendancePdfGenerator.generateMonthlyRegister(
                    context = context,
                    hostelName = hostelName,
                    year = year,
                    month = month,
                    students = studentsList,
                    records = recordsList
                )
                onSuccess(file)
            } catch (e: Exception) {
                onError(e.message ?: "Failed to generate monthly register")
            }
        }
    }
}

class HostelViewModel(
    private val hostelRepo: HostelRepository = RepositoryProvider.hostelRepository
) : ViewModel() {

    val hostel: StateFlow<Hostel?> = hostelRepo.hostel
    val rooms: StateFlow<List<Room>> = hostelRepo.rooms
    val contacts: StateFlow<List<HostelContact>> = hostelRepo.contacts
    val hostelCodeActive: StateFlow<Boolean?> =
        (hostelRepo as? LocalFirstHostelRepository)?.hostelCodeActive
            ?: MutableStateFlow<Boolean?>(null).asStateFlow()

    fun loadHostelForWarden(context: Context, hostelId: String) {
        viewModelScope.launch {
            hostelRepo.loadHostelForWarden(context, hostelId)
        }
    }

    fun refreshHostelCodeStatus() {
        viewModelScope.launch {
            (hostelRepo as? LocalFirstHostelRepository)?.refreshHostelCodeStatus()
        }
    }

    fun generateHostelCode(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = (hostelRepo as? LocalFirstHostelRepository)?.generateOrBackfillHostelCode()
                ?: Result.failure(Exception("Hostel code generation unavailable."))
            res.onSuccess { onSuccess(it) }
                .onFailure { onError(userFacingError(it, "Failed to generate hostel code.")) }
        }
    }

    fun setHostelCodeActive(
        isActive: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = (hostelRepo as? LocalFirstHostelRepository)?.setHostelCodeActive(isActive)
                ?: Result.failure(Exception("Hostel code toggle unavailable."))
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update hostel code status.")) }
        }
    }

    fun regenerateHostelCode(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = (hostelRepo as? LocalFirstHostelRepository)?.regenerateHostelCode()
                ?: Result.failure(Exception("Hostel code regeneration unavailable."))
            res.onSuccess { onSuccess(it) }
                .onFailure { onError(userFacingError(it, "Failed to regenerate hostel code.")) }
        }
    }

    fun createHostel(
        context: Context,
        name: String,
        location: String,
        address: String,
        city: String,
        state: String,
        pinCode: String,
        floors: Int,
        roomsCount: Int,
        description: String,
        onSuccess: (Hostel) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = hostelRepo.createHostel(context, name, location, address, city, state, pinCode, floors, roomsCount, description)
            res.onSuccess { onSuccess(it) }
                .onFailure { onError(userFacingError(it, "Failed to create hostel.")) }
        }
    }

    fun updateHostel(
        context: Context,
        name: String,
        location: String,
        address: String,
        city: String,
        state: String,
        pinCode: String,
        description: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = hostelRepo.updateHostel(context, name, location, address, city, state, pinCode, description)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update hostel.")) }
        }
    }

    fun addRoom(
        roomNumber: String,
        floor: String,
        capacity: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = hostelRepo.addRoom(roomNumber, floor, capacity)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to add room")) }
        }
    }

    fun updateRoom(
        roomId: String,
        oldRoomNumber: String,
        newRoomNumber: String,
        newFloor: String,
        newCapacity: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = hostelRepo.updateRoom(roomId, oldRoomNumber, newRoomNumber, newFloor, newCapacity)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update room")) }
        }
    }

    fun deleteRoom(
        roomId: String,
        roomNumber: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = hostelRepo.deleteRoom(roomId, roomNumber)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to delete room")) }
        }
    }

    fun addContact(name: String, role: String, phone: String, isEmergency: Boolean, onSuccess: () -> Unit) {
        viewModelScope.launch {
            hostelRepo.addContact(name, role, phone, isEmergency)
            onSuccess()
        }
    }

    fun addContactWithDetails(
        name: String,
        role: String,
        department: String = "",
        phone: String,
        email: String = "",
        isEmergency: Boolean = false,
        isActive: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = hostelRepo.addContactWithDetails(
                name = name,
                role = role,
                department = department,
                phone = phone,
                email = email,
                isEmergency = isEmergency,
                isActive = isActive
            )
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to add contact")) }
        }
    }

    fun updateContact(contact: HostelContact, onSuccess: () -> Unit) {
        viewModelScope.launch {
            hostelRepo.updateContact(contact)
            onSuccess()
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            hostelRepo.deleteContact(contactId)
        }
    }
}

class NoticeViewModel(
    private val noticeRepo: NoticeRepository = RepositoryProvider.noticeRepository
) : ViewModel() {

    val notices: StateFlow<List<Notice>> = noticeRepo.notices

    fun createNotice(
        title: String,
        message: String,
        category: String = "General",
        targetAudience: TargetAudience = TargetAudience.ALL_STUDENTS,
        targetDetail: String = "All Students",
        isPublished: Boolean = true,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = noticeRepo.createNotice(
                title = title,
                message = message,
                category = category,
                targetAudience = targetAudience,
                targetDetail = targetDetail,
                scheduleTime = "Send Now",
                isPublished = isPublished
            )
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to publish notice")) }
        }
    }

    fun togglePublishNotice(
        noticeId: String,
        publish: Boolean,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = noticeRepo.togglePublishNotice(noticeId, publish)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update notice")) }
        }
    }

    fun deleteNotice(noticeId: String) {
        viewModelScope.launch {
            noticeRepo.deleteNotice(noticeId)
        }
    }
}

class MessMenuViewModel(
    private val messRepo: MessRepository = RepositoryProvider.hostelRepository
) : ViewModel() {

    val messMenu: StateFlow<List<MessMenu>> = messRepo.messMenu

    fun saveDayMessMenu(
        dayOfWeek: String,
        breakfast: String,
        lunch: String,
        dinner: String,
        specialNote: String = "",
        isPublished: Boolean = true,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = messRepo.updateMenuForDay(
                dayOfWeek = dayOfWeek,
                breakfast = breakfast,
                lunch = lunch,
                snacks = "",
                dinner = dinner,
                specialNote = specialNote,
                isPublished = isPublished
            )
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to save mess menu.")) }
        }
    }

    fun togglePublishMessMenu(
        menuId: String,
        publish: Boolean,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = messRepo.togglePublishMessMenu(menuId, publish)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update mess menu")) }
        }
    }

    fun deleteMessMenu(
        menuId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = messRepo.deleteMessMenu(menuId)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to delete mess menu")) }
        }
    }
}

class SupportViewModel(
    private val supportRepo: LocalFirstSupportRepository = RepositoryProvider.supportRepository,
    private val studentRepo: StudentRepository = RepositoryProvider.studentRepository
) : ViewModel() {

    val reports: StateFlow<List<SupportReport>> = supportRepo.reportsFlow
    val feedbackList: StateFlow<List<StudentFeedback>> = supportRepo.feedbackListFlow
    val students: StateFlow<List<Student>> = studentRepo.students

    fun getReportById(reportId: String): SupportReport? {
        return reports.value.find { it.reportId == reportId }
    }

    fun getStudentPhoneForReport(report: SupportReport): String {
        if (report.studentPhone.isNotBlank()) return report.studentPhone
        val student = students.value.find { it.studentId == report.studentId || it.studentUid == report.studentUid }
        return student?.phone ?: ""
    }

    fun updateReportStatus(
        reportId: String,
        newStatus: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = supportRepo.updateReportStatus(reportId, newStatus)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update report status")) }
        }
    }
}

class ProfileViewModel(
    private val authRepo: AuthRepository = FirebaseAuthRepository,
    private val hostelRepo: HostelRepository = RepositoryProvider.hostelRepository
) : ViewModel() {

    val warden: StateFlow<Warden?> = authRepo.currentWarden
    val hostel: StateFlow<Hostel?> = hostelRepo.hostel

    fun updateWardenProfile(name: String, phone: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = authRepo.updateWardenProfile(name, phone)
            res.onSuccess { onSuccess() }
                .onFailure { onError(userFacingError(it, "Failed to update profile")) }
        }
    }
}
