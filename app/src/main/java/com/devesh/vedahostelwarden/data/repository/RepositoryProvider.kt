package com.devesh.vedahostelwarden.data.repository

import android.content.Context

object RepositoryProvider {

    private var isInitialized = false

    lateinit var studentRepository: LocalFirstStudentRepository
        private set

    lateinit var attendanceRepository: LocalFirstAttendanceRepository
        private set

    lateinit var hostelRepository: LocalFirstHostelRepository
        private set

    lateinit var noticeRepository: LocalFirstNoticeRepository
        private set

    lateinit var supportRepository: LocalFirstSupportRepository
        private set

    fun init(context: Context) {
        if (isInitialized) return
        val appContext = context.applicationContext

        studentRepository = LocalFirstStudentRepository(appContext)
        attendanceRepository = LocalFirstAttendanceRepository(appContext)
        hostelRepository = LocalFirstHostelRepository(appContext)
        noticeRepository = LocalFirstNoticeRepository(appContext)
        supportRepository = LocalFirstSupportRepository(appContext)

        isInitialized = true
    }

    fun setHostelId(hostelId: String) {
        if (!isInitialized || hostelId.isBlank()) return
        studentRepository.setHostelId(hostelId)
        attendanceRepository.setHostelId(hostelId)
        hostelRepository.setHostelId(hostelId)
        noticeRepository.setHostelId(hostelId)
        supportRepository.setHostelId(hostelId)
    }
}
