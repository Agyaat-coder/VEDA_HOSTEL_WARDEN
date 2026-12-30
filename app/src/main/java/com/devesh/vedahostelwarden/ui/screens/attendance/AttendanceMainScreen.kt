package com.devesh.vedahostelwarden.ui.screens.attendance

import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.AttendanceSession
import com.devesh.vedahostelwarden.data.model.SessionStatus
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.AttendanceViewModel
import java.text.SimpleDateFormat
import java.util.*


@Composable
fun AttendanceMainScreen(
    attendanceViewModel: AttendanceViewModel,
    onConfigureScheduleClick: () -> Unit,
    onLiveAttendanceClick: (String) -> Unit,
    onHistoryClick: () -> Unit
) {
    val context = LocalContext.current
    val allSessions by attendanceViewModel.sessions.collectAsState()
    val students by attendanceViewModel.students.collectAsState()
    val records by attendanceViewModel.currentRecords.collectAsState()
    val liveAttendanceReady by attendanceViewModel.liveAttendanceReady.collectAsState()

    var showMonthPicker by remember { mutableStateOf(false) }
    var isGeneratingPdf by remember { mutableStateOf(false) }

    val dateSdf = remember {
        SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }
    val now by produceState(Date()) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            value = Date()
        }
    }
    val todayDateStr = dateSdf.format(now)
    val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = dateSdf.timeZone }.format(now)
    val sessions = allSessions.filter { it.date == dateKey }.sortedBy { it.startTime }
    val totalStudentsCount = students.size

    Scaffold(
        topBar = {
            VedaTopBar(
                title = "Attendance",
                subtitle = todayDateStr
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                VedaSectionHeader(title = "Today's Sessions")
                if (!liveAttendanceReady) Text("Showing saved records while attendance syncs.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (sessions.isEmpty()) {
                item {
                    VedaEmptyState(
                        title = "No Attendance Sessions",
                        message = "No active or scheduled sessions for today. Configure a recurring schedule to start recording attendance.",
                        icon = Icons.Filled.EventBusy,
                        actionText = "Configure Schedule",
                        onActionClick = onConfigureScheduleClick
                    )
                }
            } else {
                items(sessions.size, key = { index -> sessions[index].sessionId }) { index ->
                    val session = sessions[index]
                    val byStudent = records.filter { it.sessionId == session.sessionId }.associateBy { it.studentId }
                    val presentCount = students.count { byStudent[it.studentId]?.status == com.devesh.vedahostelwarden.data.model.AttendanceStatus.PRESENT }
                    val absentCount = students.count { byStudent[it.studentId]?.status == com.devesh.vedahostelwarden.data.model.AttendanceStatus.ABSENT }
                    val unmarkedCount = (totalStudentsCount - presentCount - absentCount).coerceAtLeast(0)

                    SessionCardItem(
                        session = session,
                        presentCount = presentCount,
                        absentCount = absentCount,
                        totalCount = totalStudentsCount,
                        unmarkedCount = unmarkedCount,
                        onViewClick = { onLiveAttendanceClick(session.sessionId) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VedaOutlinedButton(
                        modifier = Modifier.weight(1f),
                        text = "Schedule",
                        icon = Icons.Filled.Schedule,
                        onClick = onConfigureScheduleClick
                    )
                    VedaOutlinedButton(
                        modifier = Modifier.weight(1f),
                        text = "History",
                        icon = Icons.Filled.History,
                        onClick = onHistoryClick
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                VedaButton(
                    text = if (isGeneratingPdf) "Generating PDF Register..." else "Generate Monthly Register",
                    icon = Icons.Filled.PictureAsPdf,
                    enabled = !isGeneratingPdf,
                    onClick = { showMonthPicker = true }
                )
                Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
            }
        }
    }

    if (showMonthPicker) {
        val istCal = remember { Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")) }
        var selectedYear by remember { mutableStateOf(istCal.get(Calendar.YEAR)) }
        var selectedMonth by remember { mutableStateOf(istCal.get(Calendar.MONTH) + 1) }
        val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

        AlertDialog(
            onDismissRequest = { if (!isGeneratingPdf) showMonthPicker = false },
            title = {
                Text(
                    text = "Attendance Register",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Select month and year for attendance PDF export:",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (selectedMonth > 1) selectedMonth-- else { selectedMonth = 12; selectedYear-- } }) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Month", tint = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "${months[selectedMonth - 1]} $selectedYear",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        IconButton(onClick = { if (selectedMonth < 12) selectedMonth++ else { selectedMonth = 1; selectedYear++ } }) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Next Month", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isGeneratingPdf = true
                        showMonthPicker = false
                        val hId = allSessions.firstOrNull()?.hostelId ?: students.firstOrNull()?.hostelId ?: ""
                        val hName = allSessions.firstOrNull()?.hostelName?.takeIf { it.isNotBlank() } ?: "VEDA Hostel"
                        if (hId.isBlank()) {
                            isGeneratingPdf = false
                            Toast.makeText(context, "No hostel loaded yet.", Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        attendanceViewModel.generateMonthlyRegister(
                            context = context,
                            hostelId = hId,
                            hostelName = hName,
                            year = selectedYear,
                            month = selectedMonth,
                            onSuccess = { file ->
                                isGeneratingPdf = false
                                Toast.makeText(context, "PDF generated successfully!", Toast.LENGTH_SHORT).show()
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/pdf")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Attendance Register PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            onError = { err ->
                                isGeneratingPdf = false
                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Generate PDF")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMonthPicker = false },
                    enabled = !isGeneratingPdf
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = VedaShapes.large
        )
    }
}



@Composable
private fun SessionCardItem(
    session: AttendanceSession,
    presentCount: Int,
    absentCount: Int,
    totalCount: Int,
    unmarkedCount: Int,
    onViewClick: () -> Unit
) {
    val isMorning = session.sessionType == SessionType.MORNING

    val live = session.status == SessionStatus.ACTIVE
    val title = if (isMorning) "Morning attendance" else "Evening attendance"
    val time = "${session.startTime} – ${session.endTime}"
    if (live) {
        PremiumSession(title, time, true) {
            Text("${presentCount + absentCount} of $totalCount marked", fontWeight = FontWeight.Bold)
            AttendanceSplit(presentCount, absentCount, unmarkedCount)
            PremiumAction("View attendance", action = onViewClick)
        }
    } else {
        PremiumGroup(title) {
            val state = session.status.name.lowercase().replaceFirstChar { it.uppercase() }
            val detail = if (session.status == SessionStatus.CLOSED)
                "$presentCount present · $absentCount absent · $unmarkedCount unmarked"
            else "View session"
            PremiumRow(state, time, detail, action = onViewClick)
        }
    }
}
