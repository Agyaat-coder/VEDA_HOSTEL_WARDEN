package com.devesh.vedahostelwarden.ui.screens.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.AttendanceRecord
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AttendanceViewModel

enum class AttendanceFilterTab {
    ALL,
    PRESENT,
    ABSENT,
    NOT_MARKED
}

@Composable
fun LiveAttendanceScreen(
    sessionId: String,
    attendanceViewModel: AttendanceViewModel,
    onNavigateBack: () -> Unit
) {
    val activeSession by attendanceViewModel.activeSession.collectAsState()
    val records by attendanceViewModel.currentRecords.collectAsState()

    var selectedTab by remember { mutableStateOf(AttendanceFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showCloseConfirmDialog by remember { mutableStateOf(false) }

    val sessionRecords = remember(records, sessionId) {
        if (sessionId.isNotBlank()) records.filter { it.sessionId == sessionId }
        else records
    }

    val presentCount = remember(sessionRecords) { sessionRecords.count { it.status == AttendanceStatus.PRESENT } }
    val absentCount = remember(sessionRecords) { sessionRecords.count { it.status == AttendanceStatus.ABSENT } }
    val notMarkedCount = remember(sessionRecords) { sessionRecords.count { it.status == AttendanceStatus.NOT_MARKED } }
    val totalCount = remember(sessionRecords) { sessionRecords.size }
    val presentPercentage = remember(presentCount, totalCount) {
        if (totalCount > 0) ((presentCount.toDouble() / totalCount) * 100).toInt() else 0
    }

    val filteredRecords = remember(sessionRecords, selectedTab, searchQuery) {
        sessionRecords.filter { rec ->
            val matchesTab = when (selectedTab) {
                AttendanceFilterTab.ALL -> true
                AttendanceFilterTab.PRESENT -> rec.status == AttendanceStatus.PRESENT
                AttendanceFilterTab.ABSENT -> rec.status == AttendanceStatus.ABSENT
                AttendanceFilterTab.NOT_MARKED -> rec.status == AttendanceStatus.NOT_MARKED
            }
            val matchesSearch = searchQuery.isBlank() ||
                    rec.studentName.contains(searchQuery, ignoreCase = true) ||
                    rec.rollNumber.contains(searchQuery, ignoreCase = true) ||
                    rec.roomNumber.contains(searchQuery, ignoreCase = true)
            matchesTab && matchesSearch
        }
    }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = if (activeSession != null) "${activeSession!!.sessionType.name} ATTENDANCE" else "LIVE ATTENDANCE",
                subtitle = if (activeSession != null) "${activeSession!!.date} • ${activeSession!!.startTime} – ${activeSession!!.endTime}" else "",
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
                .padding(horizontal = VedaSpacing.screenPaddingHorizontal)
        ) {
            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Stats & Progress Banner
            VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "$presentPercentage% Present",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.success,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Present: $presentCount  •  Absent: $absentCount  •  Unmarked: $notMarkedCount",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    if (activeSession != null) {
                        Button(
                            onClick = { showCloseConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = VedaShapes.medium,
                            contentPadding = PaddingValues(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs)
                        ) {
                            Text(
                                text = "Close Session",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(VedaSpacing.md))

                // Progress Bar
                LinearProgressIndicator(
                    progress = { if (totalCount > 0) presentCount.toFloat() / totalCount else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.success,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                AttendanceFilterTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    val count = when (tab) {
                        AttendanceFilterTab.ALL -> totalCount
                        AttendanceFilterTab.PRESENT -> presentCount
                        AttendanceFilterTab.ABSENT -> absentCount
                        AttendanceFilterTab.NOT_MARKED -> notMarkedCount
                    }
                    val label = "${tab.name.lowercase().replaceFirstChar { it.uppercase() }} ($count)"

                    Box(
                        modifier = Modifier
                            .clip(VedaShapes.small)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { selectedTab = tab }
                            .padding(horizontal = VedaSpacing.sm, vertical = VedaSpacing.xs),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Search Bar
            VedaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "",
                placeholder = "Search student by name, roll, or room...",
                leadingIcon = Icons.Filled.Search
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            // Student Record List
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = VedaSpacing.bottomListPadding),
                verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                items(filteredRecords, key = { it.recordId }) { record ->
                    AttendanceRecordRow(
                        record = record,
                        onToggle = {
                            attendanceViewModel.toggleRecordStatus(record.recordId, record.status)
                        }
                    )
                }
            }
        }
    }

    if (showCloseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCloseConfirmDialog = false },
            title = {
                Text(
                    text = "Close Attendance Session?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = "Students will no longer be able to mark attendance for this session.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloseConfirmDialog = false
                        attendanceViewModel.closeActiveSession(
                            onSuccess = onNavigateBack,
                            onError = {}
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = VedaShapes.medium
                ) {
                    Text("Close Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirmDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }
}

@Composable
fun AttendanceRecordRow(
    record: AttendanceRecord,
    onToggle: () -> Unit
) {
    VedaCard(
        onClick = onToggle,
        backgroundColor = MaterialTheme.colorScheme.raisedSurface,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            when (record.status) {
                                AttendanceStatus.PRESENT -> MaterialTheme.colorScheme.successSoft
                                AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.errorSoft
                                AttendanceStatus.NOT_MARKED -> MaterialTheme.colorScheme.warningSoft
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = record.studentName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = when (record.status) {
                                AttendanceStatus.PRESENT -> MaterialTheme.colorScheme.success
                                AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.error
                                AttendanceStatus.NOT_MARKED -> MaterialTheme.colorScheme.warning
                            },
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = Modifier.width(VedaSpacing.md))

                Column {
                    Text(
                        text = record.studentName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${record.rollNumber} • Room ${record.roomNumber}${if (record.markedAt != null) " • ${record.markedAt}" else ""}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            AttendanceStatusChip(status = record.status)
        }
    }
}
