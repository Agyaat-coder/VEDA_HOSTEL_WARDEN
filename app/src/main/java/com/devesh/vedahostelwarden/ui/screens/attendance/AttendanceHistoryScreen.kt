package com.devesh.vedahostelwarden.ui.screens.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AttendanceViewModel

@Composable
fun AttendanceHistoryScreen(
    attendanceViewModel: AttendanceViewModel,
    onSessionClick: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    val sessions by attendanceViewModel.sessions.collectAsState()
    val students by attendanceViewModel.students.collectAsState()
    val currentRecords by attendanceViewModel.currentRecords.collectAsState()

    val totalStudentsCount = students.size

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Attendance History",
                subtitle = "Browse recorded sessions",
                showBackButton = true,
                onBackClick = onNavigateBack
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
                VedaSectionHeader(title = "Sessions")
            }

            if (sessions.isEmpty()) {
                item {
                    VedaEmptyState(
                        title = "No sessions yet",
                        message = "Your sessions will appear here once attendance begins.",
                        icon = Icons.Filled.HistoryToggleOff
                    )
                }
            } else {
                items(sessions, key = { it.sessionId }) { sess ->
                    val byStudent = currentRecords.filter { it.sessionId == sess.sessionId }.associateBy { it.studentId }
                    val presentCount = students.count { byStudent[it.studentId]?.status?.name == "PRESENT" }

                    VedaCard(
                        onClick = { onSessionClick(sess.sessionId) },
                        backgroundColor = MaterialTheme.colorScheme.raisedSurface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (sess.sessionType == SessionType.MORNING) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.warning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(VedaSpacing.md))
                                Column {
                                    Text(
                                        text = "${if (sess.sessionType == SessionType.MORNING) "Morning" else "Evening"} Session",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${sess.date} • ${sess.startTime} – ${sess.endTime}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                VedaStatusChip(
                                    statusText = sess.status.name,
                                    textColor = if (sess.status.name == "ACTIVE") MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                    backgroundColor = if (sess.status.name == "ACTIVE") MaterialTheme.colorScheme.successSoft else MaterialTheme.colorScheme.surfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$presentCount / $totalStudentsCount Present",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
