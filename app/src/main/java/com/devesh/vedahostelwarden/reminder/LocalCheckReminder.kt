package com.devesh.vedahostelwarden.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.devesh.vedahostelwarden.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

object LocalCheckReminder {
    private const val WORK = "veda_inactivity_reminder"
    private const val PREFS = "veda_inactivity_reminder"
    private const val WAIT_MS = 4 * 60 * 60 * 1000L
    private const val KEY_ENABLED = "enabled"

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        _enabled.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }

    @Synchronized
    fun setEnabled(context: Context, enabled: Boolean) {
        _enabled.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled).apply()
        if (!enabled) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove("uid").remove("token").apply()
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(42109)
        }
    }

    @Synchronized
    fun onOpened(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("uid").remove("token").apply()
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(42109)
    }

    @Synchronized
    fun onClosed(context: Context) {
        if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (user.isAnonymous) return
        val uid = user.uid
        val token = java.util.UUID.randomUUID().toString()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("uid", uid).putString("token", token).apply()
        val request = OneTimeWorkRequestBuilder<LocalCheckReminderWorker>()
            .setInputData(workDataOf("token" to token))
            .setInitialDelay(WAIT_MS, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    @Synchronized
    fun postIfDue(context: Context, token: String?): Result {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, true)) return Result.SKIP
        val uid = prefs.getString("uid", null) ?: return Result.SKIP
        if (token == null || token != prefs.getString("token", null)) return Result.SKIP
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return Result.SKIP
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.SKIP
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!manager.areNotificationsEnabled()) return Result.SKIP
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("veda_check_reminders", "Check-in reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, 42109, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, "veda_check_reminders")
            .setSmallIcon(com.devesh.vedahostelwarden.R.drawable.ic_veda_notification)
            .setContentTitle("Check VEDA")
            .setContentText("Open VEDA to check for updates.")
            .setContentIntent(pending).setAutoCancel(true).build()
        manager.notify(42109, notification)
        prefs.edit().remove("uid").remove("token").apply()
        return Result.POSTED
    }

    enum class Result { POSTED, SKIP, RETRY }
}

class LocalCheckReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = when (LocalCheckReminder.postIfDue(applicationContext, inputData.getString("token"))) {
        LocalCheckReminder.Result.RETRY -> Result.retry()
        else -> Result.success()
    }
}
