package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.HostelViewModel

@Composable
fun HostelManagementScreen(
    hostelViewModel: HostelViewModel,
    onNavigateToCreateHostel: () -> Unit,
    onNavigateToEditHostel: () -> Unit,
    onNavigateToRooms: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onNavigateToMessMenu: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val hostel by hostelViewModel.hostel.collectAsState()

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Hostel Management",
                subtitle = hostel?.name ?: "Hostel Overview"
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = VedaSpacing.screenPaddingHorizontal,
                vertical = VedaSpacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(VedaSpacing.sectionSpacing)
        ) {
            item {
                if (hostel == null) {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                        borderColor = MaterialTheme.colorScheme.warning
                    ) {
                        Text(
                            text = "No Hostel Created",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = MaterialTheme.colorScheme.warning,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(VedaSpacing.xs))
                        Text(
                            text = "Create your hostel to begin managing students, rooms, notices, and attendance.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Spacer(modifier = Modifier.height(VedaSpacing.md))
                        VedaButton(
                            text = "Create Hostel",
                            icon = Icons.Filled.Add,
                            onClick = onNavigateToCreateHostel
                        )
                    }
                } else {
                    val h = hostel!!
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = h.name,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${h.location.ifBlank { "Main Campus" }} • ${h.address}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                                VedaStatusChip(
                                    statusText = "${h.occupancyPercentage}% Occupied",
                                    textColor = MaterialTheme.colorScheme.success,
                                    backgroundColor = MaterialTheme.colorScheme.successSoft
                                )
                            }

                            Spacer(modifier = Modifier.height(VedaSpacing.md))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(modifier = Modifier.height(VedaSpacing.md))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                HostelStatItem("Total Students", "${h.totalStudents}", Icons.Filled.People)
                                HostelStatItem("Total Rooms", "${h.totalRooms}", Icons.Filled.Bed)
                                HostelStatItem("Total Floors", "${h.totalFloors}", Icons.Filled.Layers)
                            }
                        }
                    }
                }
            }

            // Management Action Tiles
            item {
                VedaSectionHeader(title = "Management Modules")
                Spacer(modifier = Modifier.height(VedaSpacing.xs))

                Column(verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)) {
                    if (hostel != null) {
                        ManagementTile(
                            title = "Edit Hostel Information",
                            subtitle = "Update name, address, location, and description",
                            icon = Icons.Filled.Edit,
                            onClick = onNavigateToEditHostel
                        )
                    }

                    ManagementTile(
                        title = "Manage Rooms & Occupancy",
                        subtitle = "View floor plans, room capacities, and open slots",
                        icon = Icons.Filled.MeetingRoom,
                        onClick = onNavigateToRooms
                    )

                    ManagementTile(
                        title = "Important Hostel Contacts",
                        subtitle = "Manage Warden Office, Security Desk, Mess numbers",
                        icon = Icons.Filled.Contacts,
                        onClick = onNavigateToContacts
                    )

                    ManagementTile(
                        title = "Weekly Mess Menu",
                        subtitle = "Update Breakfast, Lunch & Dinner schedule",
                        icon = Icons.Filled.Restaurant,
                        onClick = onNavigateToMessMenu
                    )

                    ManagementTile(
                        title = "Reports & Analytics",
                        subtitle = "Attendance logs, occupancy trends, and reports",
                        icon = Icons.Filled.BarChart,
                        onClick = onNavigateToReports
                    )
                }

                Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
            }
        }
    }
}

@Composable
private fun HostelStatItem(label: String, value: String, icon: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
private fun ManagementTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    VedaCard(
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(VedaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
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
}
