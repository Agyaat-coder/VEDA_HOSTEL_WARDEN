package com.devesh.vedahostelwarden.data.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.devesh.vedahostelwarden.MainActivity
import com.devesh.vedahostelwarden.data.repository.WardenNotificationPreferences
import com.devesh.vedahostelwarden.data.repository.WardenNotificationType

/**
 * Local System Notification Manager for VEDA Warden App.
 *
 * Works strictly on the free Firebase Spark plan by firing notifications from
 * real-time Firestore listeners (zero Cloud Functions required).
 */
object WardenNotificationManager {

    const val CHANNEL_STUDENTS = "veda_warden_students"
    const val CHANNEL_REPORTS = "veda_warden_reports"
    const val CHANNEL_FEEDBACK = "veda_warden_feedback"

    private var channelsCreated = false

    fun createNotificationChannels(context: Context) {
        if (channelsCreated) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val studentsChannel = NotificationChannel(
            CHANNEL_STUDENTS,
            "New Student Joins",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when a new student joins your hostel using the hostel code"
        }

        val reportsChannel = NotificationChannel(
            CHANNEL_REPORTS,
            "Support Reports",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when a student submits a new support report or complaint"
        }

        val feedbackChannel = NotificationChannel(
            CHANNEL_FEEDBACK,
            "Student Feedback",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when a student submits hostel or mess feedback"
        }

        notificationManager.createNotificationChannel(studentsChannel)
        notificationManager.createNotificationChannel(reportsChannel)
        notificationManager.createNotificationChannel(feedbackChannel)

        channelsCreated = true
    }

    @SuppressLint("MissingPermission")
    fun postNotification(
        context: Context,
        type: WardenNotificationType,
        title: String,
        message: String,
        notificationId: Int = (System.currentTimeMillis() % 100000).toInt(),
        entityId: String = "",
        hostelId: String = ""
    ): Boolean {
        if (!WardenNotificationPreferences.shouldDeliverNotification(context, type)) {
            return false
        }

        createNotificationChannels(context)

        val channelId = when (type) {
            WardenNotificationType.NEW_STUDENT_JOINED -> CHANNEL_STUDENTS
            WardenNotificationType.SUPPORT_REPORT -> CHANNEL_REPORTS
            WardenNotificationType.STUDENT_FEEDBACK -> CHANNEL_FEEDBACK
        }

        val priority = when (type) {
            WardenNotificationType.STUDENT_FEEDBACK -> NotificationCompat.PRIORITY_DEFAULT
            else -> NotificationCompat.PRIORITY_HIGH
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("notification_type", type.name)
            if (entityId.isNotBlank()) putExtra("entity_id", entityId)
            if (hostelId.isNotBlank()) putExtra("hostel_id", hostelId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(com.devesh.vedahostelwarden.R.drawable.ic_veda_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setPriority(priority)
            .setContentIntent(pendingIntent)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    return false
                }
            }
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelAllNotifications(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancelAll()
        } catch (_: Exception) {
            // Non-critical cleanup
        }
    }
}
