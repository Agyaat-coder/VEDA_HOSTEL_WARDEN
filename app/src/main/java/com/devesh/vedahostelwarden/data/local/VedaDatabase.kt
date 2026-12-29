package com.devesh.vedahostelwarden.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.devesh.vedahostelwarden.data.local.dao.*
import com.devesh.vedahostelwarden.data.local.entity.*

@Database(
    entities = [
        WardenEntity::class,
        HostelEntity::class,
        RoomEntity::class,
        StudentEntity::class,
        ActivationKeyEntity::class,
        AttendanceScheduleEntity::class,
        AttendanceSessionEntity::class,
        AttendanceRecordEntity::class,
        NoticeEntity::class,
        MessMenuEntity::class,
        HostelContactEntity::class,
        SupportReportEntity::class,
        StudentFeedbackEntity::class,
        SyncQueueEntity::class,
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class VedaDatabase : RoomDatabase() {

    abstract fun wardenDao(): WardenDao
    abstract fun hostelDao(): HostelDao
    abstract fun roomDao(): RoomDao
    abstract fun studentDao(): StudentDao
    abstract fun activationKeyDao(): ActivationKeyDao
    abstract fun attendanceScheduleDao(): AttendanceScheduleDao
    abstract fun attendanceSessionDao(): AttendanceSessionDao
    abstract fun attendanceRecordDao(): AttendanceRecordDao
    abstract fun noticeDao(): NoticeDao
    abstract fun messMenuDao(): MessMenuDao
    abstract fun contactDao(): HostelContactDao
    abstract fun supportReportDao(): SupportReportDao
    abstract fun studentFeedbackDao(): StudentFeedbackDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        @Volatile
        private var INSTANCE: VedaDatabase? = null

        fun getDatabase(context: Context): VedaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VedaDatabase::class.java,
                    "veda_warden_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
