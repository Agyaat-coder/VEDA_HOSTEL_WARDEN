package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Canonical Notification Types for the VEDA Warden App (Spark-plan friendly local alerts).
 */
enum class WardenNotificationType {
    NEW_STUDENT_JOINED,
    SUPPORT_REPORT,
    STUDENT_FEEDBACK
}

/**
 * Persists notification toggles and deduplication seen-ID state across app restarts.
 */
object WardenNotificationPreferences {

    const val PREFS_NAME = "veda_warden_notification_prefs"

    const val KEY_NEW_STUDENT_JOINED = "NEW_STUDENT_JOINED"
    const val KEY_SUPPORT_REPORTS = "SUPPORT_REPORTS"
    const val KEY_STUDENT_FEEDBACK = "STUDENT_FEEDBACK"

    private const val PREFIX_SEEN_IDS = "seen_ids_"
    private const val PREFIX_SEEDED_HOSTEL = "seeded_hostel_"

    private val _newStudentJoinedEnabled = MutableStateFlow(true)
    val newStudentJoinedEnabled: StateFlow<Boolean> = _newStudentJoinedEnabled.asStateFlow()

    private val _supportReportsEnabled = MutableStateFlow(true)
    val supportReportsEnabled: StateFlow<Boolean> = _supportReportsEnabled.asStateFlow()

    private val _studentFeedbackEnabled = MutableStateFlow(true)
    val studentFeedbackEnabled: StateFlow<Boolean> = _studentFeedbackEnabled.asStateFlow()

    private var cachedPrefs: SharedPreferences? = null

    fun init(context: Context) {
        val prefs = getPrefs(context) ?: return
        _newStudentJoinedEnabled.value = prefs.getBoolean(KEY_NEW_STUDENT_JOINED, true)
        _supportReportsEnabled.value = prefs.getBoolean(KEY_SUPPORT_REPORTS, true)
        _studentFeedbackEnabled.value = prefs.getBoolean(KEY_STUDENT_FEEDBACK, true)
    }

    fun setNewStudentJoined(context: Context?, enabled: Boolean) {
        _newStudentJoinedEnabled.value = enabled
        getPrefs(context)?.edit()?.putBoolean(KEY_NEW_STUDENT_JOINED, enabled)?.apply()
    }

    fun setSupportReports(context: Context?, enabled: Boolean) {
        _supportReportsEnabled.value = enabled
        getPrefs(context)?.edit()?.putBoolean(KEY_SUPPORT_REPORTS, enabled)?.apply()
    }

    fun setStudentFeedback(context: Context?, enabled: Boolean) {
        _studentFeedbackEnabled.value = enabled
        getPrefs(context)?.edit()?.putBoolean(KEY_STUDENT_FEEDBACK, enabled)?.apply()
    }

    fun shouldDeliverNotification(context: Context?, type: WardenNotificationType): Boolean {
        val prefs = getPrefs(context)
        return when (type) {
            WardenNotificationType.NEW_STUDENT_JOINED ->
                prefs?.getBoolean(KEY_NEW_STUDENT_JOINED, _newStudentJoinedEnabled.value)
                    ?: _newStudentJoinedEnabled.value
            WardenNotificationType.SUPPORT_REPORT ->
                prefs?.getBoolean(KEY_SUPPORT_REPORTS, _supportReportsEnabled.value)
                    ?: _supportReportsEnabled.value
            WardenNotificationType.STUDENT_FEEDBACK ->
                prefs?.getBoolean(KEY_STUDENT_FEEDBACK, _studentFeedbackEnabled.value)
                    ?: _studentFeedbackEnabled.value
        }
    }

    /**
     * Returns newly unseen IDs for [channel] under [hostelId], or seeds the current snapshot
     * on first load for that hostel without triggering notifications.
     */
    @Synchronized
    fun consumeNewIds(
        context: Context,
        channel: String,
        hostelId: String,
        currentIds: Collection<String>
    ): List<String> {
        val prefs = getPrefs(context) ?: return emptyList()
        val seededKey = PREFIX_SEEDED_HOSTEL + channel
        val seenKey = PREFIX_SEEN_IDS + channel

        val seededHostel = prefs.getString(seededKey, "") ?: ""
        if (seededHostel != hostelId) {
            prefs.edit()
                .putString(seededKey, hostelId)
                .putStringSet(seenKey, HashSet(currentIds))
                .apply()
            return emptyList()
        }

        val existingSeen = prefs.getStringSet(seenKey, emptySet()).orEmpty().toMutableSet()
        val newIds = currentIds.filter { it.isNotBlank() && it !in existingSeen }
        if (newIds.isNotEmpty()) {
            existingSeen.addAll(newIds)
            prefs.edit()
                .putStringSet(seenKey, HashSet(existingSeen))
                .apply()
        }
        return newIds
    }

    /**
     * Clears deduplication history on sign-out so a different warden account starts cleanly.
     */
    @Synchronized
    fun clearSeenState(context: Context) {
        val prefs = getPrefs(context) ?: return
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith(PREFIX_SEEN_IDS) || it.startsWith(PREFIX_SEEDED_HOSTEL) }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    private fun getPrefs(context: Context?): SharedPreferences? {
        if (cachedPrefs == null && context != null) {
            cachedPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
        return cachedPrefs
    }
}
