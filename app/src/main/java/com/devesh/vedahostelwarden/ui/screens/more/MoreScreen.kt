package com.devesh.vedahostelwarden.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AuthViewModel
import com.devesh.vedahostelwarden.viewmodel.ProfileViewModel
import com.devesh.vedahostelwarden.viewmodel.StudentViewModel

@Composable
fun MoreScreen(
    profileViewModel: ProfileViewModel,
    studentViewModel: StudentViewModel,
    authViewModel: AuthViewModel,
    onNavigateToStudents: () -> Unit,
    onNavigateToImportStudents: () -> Unit,
    onNavigateToHostel: () -> Unit,
    onNavigateToRooms: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onNavigateToMessMenu: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToAttendanceSchedule: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val students by studentViewModel.students.collectAsState()
    val totalStudentsCount = students.size

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "More",
                subtitle = "Manage your hostel"
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = VedaSpacing.screenPaddingHorizontal,
                end = VedaSpacing.screenPaddingHorizontal,
                top = VedaSpacing.lg,
                bottom = VedaSpacing.bottomListPadding
            ),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
        ) {

            // SECTION 1: HOSTEL MANAGEMENT
            item {
                Column(verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)) {
                    VedaSectionHeader(title = "Hostel Management")

                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline,
                        contentPadding = 0.dp
                    ) {
                        MoreNavigationRow(
                            title = "Students",
                            icon = Icons.Filled.People,
                            onClick = {
                                if (totalStudentsCount == 0) {
                                    onNavigateToImportStudents()
                                } else {
                                    onNavigateToStudents()
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Rooms & Floors",
                            icon = Icons.Filled.MeetingRoom,
                            onClick = onNavigateToRooms
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Hostel Details",
                            icon = Icons.Filled.Domain,
                            onClick = onNavigateToHostel
                        )
                    }
                }
            }

            // SECTION 2: DAILY OPERATIONS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)) {
                    VedaSectionHeader(title = "Daily Operations")

                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline,
                        contentPadding = 0.dp
                    ) {
                        MoreNavigationRow(
                            title = "Attendance Schedule",
                            icon = Icons.Filled.Event,
                            onClick = onNavigateToAttendanceSchedule
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Mess Menu",
                            icon = Icons.Filled.Restaurant,
                            onClick = onNavigateToMessMenu
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Hostel Contacts",
                            icon = Icons.Filled.Contacts,
                            onClick = onNavigateToContacts
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Reports & Feedback",
                            icon = Icons.Filled.Description,
                            onClick = onNavigateToReports
                        )
                    }
                }
            }

            // SECTION 3: ACCOUNT
            item {
                Column(verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)) {
                    VedaSectionHeader(title = "Account")

                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline,
                        contentPadding = 0.dp
                    ) {
                        MoreNavigationRow(
                            title = "My Profile",
                            icon = Icons.Filled.Person,
                            onClick = onNavigateToProfile
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Settings",
                            icon = Icons.Filled.Settings,
                            onClick = onNavigateToSettings
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "Help & Support",
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            onClick = onNavigateToHelp
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        MoreNavigationRow(
                            title = "About VEDA",
                            icon = Icons.Filled.Info,
                            onClick = onNavigateToAbout
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreNavigationRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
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

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.weight(1f)
        )

        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}
