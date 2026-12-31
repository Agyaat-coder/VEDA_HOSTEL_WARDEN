package com.devesh.vedahostelwarden

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.devesh.vedahostelwarden.data.repository.AppLanguage
import com.devesh.vedahostelwarden.data.repository.ThemeMode
import com.devesh.vedahostelwarden.data.repository.UserPreferencesRepository
import com.devesh.vedahostelwarden.data.repository.WardenNotificationPreferences
import com.devesh.vedahostelwarden.data.util.LocaleHelper
import com.devesh.vedahostelwarden.data.util.WardenNotificationManager
import com.devesh.vedahostelwarden.navigation.AppNavHost
import com.devesh.vedahostelwarden.ui.theme.VEDAHOSTELWARDENTheme

class MainActivity : ComponentActivity() {

    private val notification = androidx.compose.runtime.mutableStateOf<android.content.Intent?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notification.value = intent
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notification.value = intent
        enableEdgeToEdge()
        WardenNotificationPreferences.init(applicationContext)
        com.devesh.vedahostelwarden.reminder.LocalCheckReminder.init(applicationContext)
        WardenNotificationManager.createNotificationChannels(applicationContext)
        requestNotificationPermissionIfNeeded()
        com.devesh.vedahostelwarden.data.repository.RepositoryProvider.init(applicationContext)
        val userPrefs = UserPreferencesRepository(applicationContext)
        setContent {
            val themeMode by userPrefs.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            val currentLanguage by userPrefs.languageFlow.collectAsState(initial = AppLanguage.ENGLISH)

            val localizedContext = remember(currentLanguage) {
                LocaleHelper.setLocale(this@MainActivity, currentLanguage.code)
            }
            val localizedConfiguration = remember(currentLanguage, localizedContext) {
                Configuration(localizedContext.resources.configuration)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfiguration,
                LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                VEDAHOSTELWARDENTheme(themeMode = themeMode) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        AppNavHost(
                            onExitApp = { this@MainActivity.finish() },
                            notification = notification.value,
                            onConsumed = { notification.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        com.devesh.vedahostelwarden.reminder.LocalCheckReminder.onOpened(applicationContext)
    }

    override fun onStop() {
        com.devesh.vedahostelwarden.reminder.LocalCheckReminder.onClosed(applicationContext)
        super.onStop()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
