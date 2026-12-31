package com.devesh.vedahostelwarden.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.devesh.vedahostelwarden.data.repository.ThemeMode
import com.devesh.vedahostelwarden.data.repository.UserPreferencesRepository
import com.devesh.vedahostelwarden.data.repository.WardenNotificationPreferences
import com.devesh.vedahostelwarden.data.repository.RepositoryProvider
import com.devesh.vedahostelwarden.reminder.LocalCheckReminder
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AuthViewModel
import com.devesh.vedahostelwarden.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    profileViewModel: ProfileViewModel,
    authViewModel: AuthViewModel,
    onNavigateToProfile: () -> Unit,
    onNavigateToEditHostel: () -> Unit,
    onNavigateToAttendanceSchedule: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateBack: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userPrefs = remember { UserPreferencesRepository(context.applicationContext) }
    val currentThemeMode by userPrefs.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)

    val warden by profileViewModel.warden.collectAsState()
    val hostel by profileViewModel.hostel.collectAsState()
    val pendingSync by RepositoryProvider.hostelRepository.pendingSyncCount.collectAsState()
    val failedSync by RepositoryProvider.hostelRepository.failedSyncCount.collectAsState()
    val retryableFailedSync by RepositoryProvider.hostelRepository.retryableFailedSyncCount.collectAsState()
    var retryingSync by remember { mutableStateOf(false) }
    var retryMessage by remember { mutableStateOf<String?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Settings",
                subtitle = "Appearance, notifications and account",
                showBackButton = true,
                onBackClick = onNavigateBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
        ) {
            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Account Card
            VedaCard(
                onClick = onNavigateToProfile,
                backgroundColor = MaterialTheme.colorScheme.raisedSurface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val initials = remember(warden?.name) {
                        val parts = (warden?.name?.takeIf { it.isNotBlank() } ?: "Warden").trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                        when {
                            parts.isEmpty() -> "W"
                            parts.size == 1 -> parts[0].take(1).uppercase()
                            else -> "${parts[0].take(1)}${parts.last().take(1)}".uppercase()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(VedaSpacing.md))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = warden?.name ?: "Warden Name",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = warden?.email ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Language Section
            val currentLanguage by userPrefs.languageFlow.collectAsState(initial = com.devesh.vedahostelwarden.data.repository.AppLanguage.ENGLISH)

            VedaSectionHeader(title = "Language / भाषा")
            Spacer(modifier = Modifier.height(VedaSpacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                LanguageOptionCard(
                    modifier = Modifier.weight(1f),
                    title = "English",
                    nativeName = "English",
                    isSelected = currentLanguage == com.devesh.vedahostelwarden.data.repository.AppLanguage.ENGLISH,
                    onClick = {
                        scope.launch { userPrefs.setLanguage(com.devesh.vedahostelwarden.data.repository.AppLanguage.ENGLISH) }
                    }
                )
                LanguageOptionCard(
                    modifier = Modifier.weight(1f),
                    title = "Hindi",
                    nativeName = "हिन्दी",
                    isSelected = currentLanguage == com.devesh.vedahostelwarden.data.repository.AppLanguage.HINDI,
                    onClick = {
                        scope.launch { userPrefs.setLanguage(com.devesh.vedahostelwarden.data.repository.AppLanguage.HINDI) }
                    }
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            // Appearance Section
            VedaSectionHeader(title = "Appearance")
            Spacer(modifier = Modifier.height(VedaSpacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                ThemeOptionCard(
                    modifier = Modifier.weight(1f),
                    title = "System",
                    icon = Icons.Filled.BrightnessAuto,
                    isSelected = currentThemeMode == ThemeMode.SYSTEM,
                    onClick = {
                        scope.launch { userPrefs.setThemeMode(ThemeMode.SYSTEM) }
                    }
                )
                ThemeOptionCard(
                    modifier = Modifier.weight(1f),
                    title = "Light",
                    icon = Icons.Filled.LightMode,
                    isSelected = currentThemeMode == ThemeMode.LIGHT,
                    onClick = {
                        scope.launch { userPrefs.setThemeMode(ThemeMode.LIGHT) }
                    }
                )
                ThemeOptionCard(
                    modifier = Modifier.weight(1f),
                    title = "Dark",
                    icon = Icons.Filled.DarkMode,
                    isSelected = currentThemeMode == ThemeMode.DARK,
                    onClick = {
                        scope.launch { userPrefs.setThemeMode(ThemeMode.DARK) }
                    }
                )
            }

            // Notifications Section
            val newStudentAlerts by WardenNotificationPreferences.newStudentJoinedEnabled.collectAsState()
            val supportReportAlerts by WardenNotificationPreferences.supportReportsEnabled.collectAsState()
            val feedbackAlerts by WardenNotificationPreferences.studentFeedbackEnabled.collectAsState()
            val checkReminderEnabled by LocalCheckReminder.enabled.collectAsState()
            var hasNotifPermission by remember {
                mutableStateOf(
                    NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED)
                )
            }
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) {
                hasNotifPermission = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }

            VedaSectionHeader(title = "Notifications")

            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                SettingsOptionItem(
                    title = if (hasNotifPermission) "Android notifications enabled" else "Enable Android notifications",
                    subtitle = if (hasNotifPermission) "VEDA can display alerts allowed by your preferences." else "Android is blocking VEDA alerts. Open Android settings to allow notifications.",
                    icon = if (hasNotifPermission) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                    onClick = {
                        permissionLauncher.launch(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NotificationToggleItem(
                    title = "New Student Joins",
                    subtitle = "Allow alerts for new student joins when updates are received",
                    icon = Icons.Filled.PersonAdd,
                    checked = newStudentAlerts,
                    onCheckedChange = { WardenNotificationPreferences.setNewStudentJoined(context, it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NotificationToggleItem(
                    title = "Support Reports",
                    subtitle = "Allow alerts for student complaints when updates are received",
                    icon = Icons.Filled.ReportProblem,
                    checked = supportReportAlerts,
                    onCheckedChange = { WardenNotificationPreferences.setSupportReports(context, it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NotificationToggleItem(
                    title = "Student Feedback",
                    subtitle = "Allow alerts for feedback when updates are received",
                    icon = Icons.Filled.RateReview,
                    checked = feedbackAlerts,
                    onCheckedChange = { WardenNotificationPreferences.setStudentFeedback(context, it) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NotificationToggleItem(
                    title = "Check VEDA Reminder",
                    subtitle = "A local reminder around four hours after leaving VEDA (Android may delay it)",
                    icon = Icons.Filled.Notifications,
                    checked = checkReminderEnabled,
                    onCheckedChange = { LocalCheckReminder.setEnabled(context, it) }
                )
            }

            // Local Room queue status; no additional Firestore polling.
            VedaSectionHeader(title = "Data sync")
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (pendingSync == 0 && failedSync == 0) Icons.Filled.CloudDone else Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = if (failedSync > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(VedaSpacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when {
                                failedSync > 0 -> "Some changes need attention"
                                pendingSync > 0 -> "Changes waiting to sync"
                                else -> "No local changes waiting"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = when {
                                failedSync > 0 -> "$failedSync change(s) need attention. $pendingSync waiting to sync."
                                pendingSync > 0 -> "$pendingSync local change(s) will sync when internet is available."
                                else -> "No changes are currently in the local sync queue."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                }
                if (retryableFailedSync > 0) {
                    TextButton(
                        enabled = !retryingSync,
                        onClick = {
                            retryingSync = true
                            retryMessage = null
                            scope.launch {
                                try {
                                    com.devesh.vedahostelwarden.data.sync.SyncManager.retryFailedChanges(context.applicationContext)
                                    retryMessage = "Retry scheduled. Changes will sync when connected."
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    retryMessage = "Could not schedule retry. Please try again."
                                } finally {
                                    retryingSync = false
                                }
                            }
                        }
                    ) { Text(if (retryingSync) "Scheduling…" else "Retry failed changes") }
                }
                if (failedSync > retryableFailedSync) {
                    Text("Some changes require correction before syncing. Review the affected entries or contact support.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                retryMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }

            // Hostel Settings
            VedaSectionHeader(title = "Hostel & Attendance")
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                SettingsOptionItem(
                    title = "Hostel Information",
                    subtitle = hostel?.name ?: "Edit hostel details and address",
                    icon = Icons.Filled.Domain,
                    onClick = onNavigateToEditHostel
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SettingsOptionItem(
                    title = "Attendance Schedule",
                    subtitle = "Configure Morning & Evening timing windows",
                    icon = Icons.Filled.Schedule,
                    onClick = onNavigateToAttendanceSchedule
                )
            }

            // Application
            VedaSectionHeader(title = "Application")

            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                SettingsOptionItem(
                    title = "About VEDA",
                    subtitle = "Version 1.0.0 • Hostel Management System",
                    icon = Icons.Filled.Info,
                    onClick = onNavigateToAbout
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.sm))

            VedaButton(
                text = "Sign Out",
                icon = Icons.AutoMirrored.Filled.Logout,
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                onClick = { showSignOutDialog = true }
            )

            Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = {
                Text(
                    text = "Sign Out?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to sign out?",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        authViewModel.logout(context, onLoggedOut = onLoggedOut)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = VedaShapes.medium
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }
}

@Composable
fun LanguageOptionCard(
    modifier: Modifier = Modifier,
    title: String,
    nativeName: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    VedaCard(
        modifier = modifier,
        onClick = onClick,
        backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.raisedSurface,
        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        shape = VedaShapes.medium,
        contentPadding = VedaSpacing.md
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = nativeName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ThemeOptionCard(
    modifier: Modifier = Modifier,
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    VedaCard(
        modifier = modifier,
        onClick = onClick,
        backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.raisedSurface,
        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        shape = VedaShapes.medium,
        contentPadding = VedaSpacing.md
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(VedaSpacing.xs))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
fun SettingsOptionItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = VedaSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(VedaSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NotificationToggleItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = VedaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(VedaSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Spacer(modifier = Modifier.width(VedaSpacing.sm))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
