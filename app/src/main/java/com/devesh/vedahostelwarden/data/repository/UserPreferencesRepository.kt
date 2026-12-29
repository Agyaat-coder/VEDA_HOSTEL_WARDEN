package com.devesh.vedahostelwarden.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.devesh.vedahostelwarden.data.util.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    HINDI("hi", "Hindi", "हिन्दी")
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "veda_warden_prefs")

class UserPreferencesRepository(private val context: Context) {

    companion object {
        private val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val LOGGED_IN_EMAIL = stringPreferencesKey("logged_in_email")
        private val ASSIGNED_HOSTEL_ID = stringPreferencesKey("assigned_hostel_id")
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val LANGUAGE_CODE = stringPreferencesKey("language_code")
    }

    val isLoggedInFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IS_LOGGED_IN] ?: false
    }

    val loggedInEmailFlow: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[LOGGED_IN_EMAIL]
    }

    val assignedHostelIdFlow: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[ASSIGNED_HOSTEL_ID]
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val modeStr = preferences[THEME_MODE] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(modeStr)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { preferences ->
        val defaultLangCode = LocaleHelper.getDeviceLanguageCode()
        val langCode = preferences[LANGUAGE_CODE] ?: defaultLangCode
        if (langCode.equals("hi", ignoreCase = true)) AppLanguage.HINDI else AppLanguage.ENGLISH
    }

    suspend fun isLoggedIn(): Boolean {
        return context.dataStore.data.map { it[IS_LOGGED_IN] ?: false }.first()
    }

    suspend fun getLoggedInEmail(): String? {
        return context.dataStore.data.map { it[LOGGED_IN_EMAIL] }.first()
    }

    suspend fun getAssignedHostelId(): String? {
        return context.dataStore.data.map { it[ASSIGNED_HOSTEL_ID] }.first()
    }

    suspend fun getThemeMode(): ThemeMode {
        val modeStr = context.dataStore.data.map { it[THEME_MODE] ?: ThemeMode.SYSTEM.name }.first()
        return try {
            ThemeMode.valueOf(modeStr)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode.name
        }
    }

    suspend fun getLanguage(): AppLanguage {
        val defaultLangCode = LocaleHelper.getDeviceLanguageCode()
        val langCode = context.dataStore.data.map { it[LANGUAGE_CODE] ?: defaultLangCode }.first()
        return if (langCode.equals("hi", ignoreCase = true)) AppLanguage.HINDI else AppLanguage.ENGLISH
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { preferences ->
            preferences[LANGUAGE_CODE] = language.code
        }
    }

    suspend fun saveUserSession(email: String, hostelId: String? = null) {
        context.dataStore.edit { preferences ->
            preferences[IS_LOGGED_IN] = true
            preferences[LOGGED_IN_EMAIL] = email
            if (hostelId != null) {
                preferences[ASSIGNED_HOSTEL_ID] = hostelId
            }
        }
    }

    suspend fun updateAssignedHostelId(hostelId: String) {
        context.dataStore.edit { preferences ->
            preferences[ASSIGNED_HOSTEL_ID] = hostelId
        }
    }

    suspend fun clearUserSession() {
        context.dataStore.edit { preferences ->
            preferences[IS_LOGGED_IN] = false
            preferences[LOGGED_IN_EMAIL] = ""
            preferences[ASSIGNED_HOSTEL_ID] = ""
        }
    }
}
