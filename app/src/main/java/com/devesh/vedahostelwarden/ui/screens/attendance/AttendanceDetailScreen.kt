package com.devesh.vedahostelwarden.ui.screens.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.devesh.vedahostelwarden.data.model.AttendanceRowItem
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AttendanceViewModel

enum class DetailFilterTab {
    ALL,
    PRESENT,
    ABSENT,
    NOT_MARKED
}

@Composable
fun AttendanceDetailScreen(
    startPending: Boolean = false,
    sessionId: String,
    attendanceViewModel: AttendanceViewModel,
    onNavigateBack: () -> Unit
) {
    val students by attendanceViewModel.students.collectAsState()
    val currentRecords by attendanceViewModel.currentRecords.collectAsState()
    val liveAttendanceReady by attendanceViewModel.liveAttendanceReady.collectAsState()
    val sessions by attendanceViewModel.sessions.collectAsState()

    var historicalError by remember(sessionId) { mutableStateOf<String?>(null) }
    var historicalLoading by remember(sessionId) { mutableStateOf(true) }
    val day = sessionId.substringBeforeLast("_")
    LaunchedEffect(sessionId) {
        try {
            attendanceViewModel.loadHistory(day, reuseRecent = true)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            historicalError = "Could not refresh. Showing saved attendance, which may be incomplete."
        } finally {
            historicalLoading = false
        }
    }
    val currentSession = remember(sessionId, sessions) {
        sessions.find { it.sessionId == sessionId }
    }

    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable(sessionId) { mutableStateOf(if (startPending) DetailFilterTab.NOT_MARKED else DetailFilterTab.ALL) }
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable(sessionId) { mutableStateOf("") }

    val rows = remember(sessionId, students, currentRecords) {
        attendanceViewModel.getAttendanceRowsForSession(sessionId, students, currentRecords)
    }

    val presentCount = remember(rows) { rows.count { it.isPresent } }
    val absentCount = remember(rows) { rows.count { !it.isPresent && it.markedAtText == "Absent" } }
    val totalCount = remember(rows) { rows.size }
    val notMarkedCount = remember(presentCount, absentCount, totalCount) { (totalCount - presentCount - absentCount).coerceAtLeast(0) }
    val presentPercentage = remember(presentCount, totalCount) {
        if (totalCount > 0) ((presentCount.toDouble() / totalCount) * 100).toInt() else 0
    }

    val filteredRows = remember(rows, selectedTab, searchQuery) {
        rows.filter { row ->
            val isAbsent = !row.isPresent && row.markedAtText == "Absent"
            val matchesTab = when (selectedTab) {
                DetailFilterTab.ALL -> true
                DetailFilterTab.PRESENT -> row.isPresent
                DetailFilterTab.ABSENT -> isAbsent
                DetailFilterTab.NOT_MARKED -> !row.isPresent && !isAbsent
            }
            val matchesSearch = searchQuery.isBlank() ||
                    row.fullName.contains(searchQuery, ignoreCase = true) ||
                    row.rollNumber.contains(searchQuery, ignoreCase = true) ||
                    row.roomNumber.contains(searchQuery, ignoreCase = true)
            matchesTab && matchesSearch
        }
    }

    val sessionTitle = currentSession?.let { "${it.sessionType.name.lowercase().replaceFirstChar { c -> c.uppercase() }} attendance" } ?: if (sessionId.endsWith("_EVENING")) "Evening attendance" else "Morning attendance"
    val sessionTimeText = currentSession?.let { "${it.date} · ${it.startTime} – ${it.endTime} · ${it.status.name.lowercase()}" } ?: day

    Scaffold(
        topBar = {
            VedaTopBar(
                title = sessionTitle,
                subtitle = sessionTimeText,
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

            if (historicalLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Loading attendance…", style = MaterialTheme.typography.bodySmall)
            } else if (historicalError != null) {
                Text(historicalError.orEmpty(), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            } else if (day == java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
                }.format(java.util.Date()) && !liveAttendanceReady) {
                Text("Showing saved records while attendance syncs.", style = MaterialTheme.typography.bodySmall)
            }
            Surface(shape = VedaShapes.card, color = androidx.compose.ui.graphics.Color(0xFF101451),
                contentColor = androidx.compose.ui.graphics.Color.White) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp)) {
                    Text("${presentCount + absentCount} of $totalCount marked · $presentPercentage% present",
                        fontWeight = FontWeight.SemiBold)
                    AttendanceSplit(presentCount, absentCount, notMarkedCount)
                }
            }
            Spacer(Modifier.height(10.dp))

            // Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
            ) {
                DetailFilterTab.values().forEach { tab ->
                    val isSelected = selectedTab == tab
                    val count = when (tab) {
                        DetailFilterTab.ALL -> totalCount
                        DetailFilterTab.PRESENT -> presentCount
                        DetailFilterTab.ABSENT -> absentCount
                        DetailFilterTab.NOT_MARKED -> notMarkedCount
                    }
                    val label = when (tab) {
                        DetailFilterTab.ALL -> "All ($count)"
                        DetailFilterTab.PRESENT -> "Present ($count)"
                        DetailFilterTab.ABSENT -> "Absent ($count)"
                        DetailFilterTab.NOT_MARKED -> "Unmarked ($count)"
                    }

                    Box(
                        modifier = Modifier
                            .clip(VedaShapes.small)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { selectedTab = tab }
                            .padding(horizontal = VedaSpacing.md, vertical = VedaSpacing.sm),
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

            // Search Input
            VedaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "",
                placeholder = "Name, roll number or room",
                leadingIcon = Icons.Filled.Search
            )

            Spacer(modifier = Modifier.height(VedaSpacing.md))

            if (filteredRows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    VedaEmptyState(
                        title = if (rows.isEmpty()) "No students" else if (selectedTab == DetailFilterTab.NOT_MARKED && notMarkedCount == 0) "Everyone is marked" else "No matches",
                        message = if (rows.isEmpty()) "No students are listed for this session." else if (selectedTab == DetailFilterTab.NOT_MARKED && notMarkedCount == 0) "Select All to review attendance." else "Try a different name, room or filter.",
                        icon = Icons.Filled.PersonSearch
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = VedaSpacing.bottomListPadding),
                    verticalArrangement = Arrangement.spacedBy(VedaSpacing.sm)
                ) {
                    items(filteredRows, key = { it.studentId }) { rowItem ->
                        StudentAttendanceRow(item = rowItem)
                    }
                }
            }
        }
    }
}

@Composable
fun StudentAttendanceRow(item: AttendanceRowItem) {
    val isAbsent = !item.isPresent && item.markedAtText == "Absent"
    val chipText = when {
        item.isPresent -> "PRESENT"
        isAbsent -> "ABSENT"
        else -> "NOT MARKED"
    }
    val statusColor = when {
        item.isPresent -> MaterialTheme.colorScheme.success
        isAbsent -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.warning
    }
    val statusBg = when {
        item.isPresent -> MaterialTheme.colorScheme.successSoft
        isAbsent -> MaterialTheme.colorScheme.errorSoft
        else -> MaterialTheme.colorScheme.warningSoft
    }

    VedaCard(backgroundColor = MaterialTheme.colorScheme.raisedSurface) {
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
                        .background(statusBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.fullName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = Modifier.width(VedaSpacing.md))

                Column {
                    Text(
                        text = item.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${item.rollNumber} • Room ${item.roomNumber}${if (item.floor.isNotBlank()) " (${item.floor})" else ""}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            VedaStatusChip(
                statusText = chipText,
                textColor = statusColor,
                backgroundColor = statusBg
            )
        }
    }
}
