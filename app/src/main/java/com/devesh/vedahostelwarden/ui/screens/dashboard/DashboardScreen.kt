package com.devesh.vedahostelwarden.ui.screens.dashboard

import android.widget.Toast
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.AttendanceStatus
import com.devesh.vedahostelwarden.data.model.SessionStatus
import com.devesh.vedahostelwarden.data.model.SessionType
import com.devesh.vedahostelwarden.ui.components.*
import com.devesh.vedahostelwarden.ui.theme.*
import com.devesh.vedahostelwarden.viewmodel.DashboardViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    dashboardViewModel: DashboardViewModel,
    onNavigateToCreateHostel: () -> Unit,
    onNavigateToHostelManagement: () -> Unit,
    onNavigateToStudents: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToAttendanceSchedule: () -> Unit,
    onNavigateToLiveAttendance: (String) -> Unit,
    onReviewUnmarked: (String) -> Unit,
    onRooms: () -> Unit,
    onReports: () -> Unit,
    onNavigateToNotices: () -> Unit,
    onNavigateToMessMenu: () -> Unit,
    onNavigateToContacts: () -> Unit
) {
    val context = LocalContext.current
    val hostel by dashboardViewModel.hostel.collectAsState()
    val hostelCodeActive by dashboardViewModel.hostelCodeActive.collectAsState()
    var isCodeActionRunning by remember { mutableStateOf(false) }

    val students by dashboardViewModel.students.collectAsState()
    val totalStudentsCount = students.size
    val reports by dashboardViewModel.reports.collectAsState()
    val pendingCount by dashboardViewModel.pendingStudentsCount.collectAsState()

    val sessions by dashboardViewModel.sessions.collectAsState()
    val activeSession by dashboardViewModel.activeSession.collectAsState()
    val currentRecords by dashboardViewModel.currentRecords.collectAsState()
    val liveAttendanceReady by dashboardViewModel.liveAttendanceReady.collectAsState()
    val notices by dashboardViewModel.notices.collectAsState()
    val rooms by dashboardViewModel.rooms.collectAsState()
    val schedule by dashboardViewModel.schedule.collectAsState()
    val contacts by dashboardViewModel.contacts.collectAsState()
    val pendingSync by dashboardViewModel.pendingSyncCount.collectAsState()
    val failedSync by dashboardViewModel.failedSyncCount.collectAsState()
    val messMenuList by dashboardViewModel.messMenu.collectAsState()
    val recentActiveNotices = notices.filter { it.isActive }.take(3)

    LaunchedEffect(hostel?.hostelId, hostel?.hostelCode) {
        if (hostel != null) {
            dashboardViewModel.refreshHostelCodeStatus()
        }
    }
    val tz = remember { TimeZone.getTimeZone("Asia/Kolkata") }
    val now by produceState(Date()) {
        while (true) {
            delay(60_000L)
            value = Date()
        }
    }
    val date = remember(now) { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(now) }
    val day = SimpleDateFormat("EEEE", Locale.US).apply { timeZone = tz }.format(now)
    val todayPublishedMess = messMenuList.find { it.isPublished && (it.dayOfWeek.trim().equals(day, true) || it.menuId.equals(day, true)) }
    val today = sessions.filter { it.date == date && it.status != SessionStatus.CANCELLED }
    val session = activeSession?.takeIf { it.status == SessionStatus.ACTIVE && it.date == date }
        ?: today.find { it.status == SessionStatus.ACTIVE }
        ?: today.filter { it.status == SessionStatus.SCHEDULED }.minByOrNull { it.startTime }
        ?: today.maxByOrNull { it.startTime }
    val records = currentRecords.filter { it.sessionId == session?.sessionId }.associateBy { it.studentId }
    val present = students.count { records[it.studentId]?.status == AttendanceStatus.PRESENT }
    val absent = students.count { records[it.studentId]?.status == AttendanceStatus.ABSENT }
    val pending = totalStudentsCount - present - absent
    val open = reports.count { it.hostelId == hostel?.hostelId && it.status == "OPEN" }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            PremiumBrand {
                IconButton(onClick = onNavigateToNotices) {
                    Icon(Icons.Filled.NotificationsNone, "Notices")
                }
            }
            Text(hostel?.name?.ifBlank { "VEDA Hostel" } ?: "VEDA Hostel",
                fontSize = 29.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold)
            Text(SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).apply { timeZone = tz }.format(now),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = .72f))
        }
        if (pendingSync > 0 || failedSync > 0) {
            item {
                PremiumGroup(if (failedSync > 0) "Sync needs attention" else "Saved locally · waiting to sync") {
                    Text(
                        if (failedSync > 0) "$failedSync change(s) need attention. Open Settings → Data sync for next steps."
                        else "$pendingSync change(s) are saved on this device and will sync when internet is available.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (hostel == null) {
            item {
                PremiumGroup("Set up your hostel") {
                    Text("Create a hostel to manage rooms, students and attendance.")
                    Button(onClick = onNavigateToCreateHostel) { Text("Create hostel") }
                }
            }
        } else {
            val setupTasks = listOf(
                Triple("Configure attendance schedule", schedule?.isConfigured == true, onNavigateToAttendanceSchedule),
                Triple("Add hostel rooms", rooms.isNotEmpty(), onRooms),
                Triple("Activate student join code", !hostel?.hostelCode.isNullOrBlank() && hostelCodeActive == true, onNavigateToHostelManagement),
                Triple("Add hostel contacts", contacts.isNotEmpty(), onNavigateToContacts),
                Triple("Publish a mess menu", messMenuList.any { it.isPublished }, onNavigateToMessMenu)
            )
            val remainingTasks = setupTasks.filterNot { it.second }
            if (remainingTasks.isNotEmpty()) {
                item {
                    PremiumGroup("Finish setting up VEDA") {
                        Text("${setupTasks.size - remainingTasks.size} of ${setupTasks.size} setup steps completed",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        remainingTasks.forEachIndexed { index, task ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(task.first, modifier = Modifier.weight(1f))
                                TextButton(onClick = task.third) { Text("Set up") }
                            }
                            if (index != remainingTasks.lastIndex) HorizontalDivider()
                        }
                    }
                }
            }
        }
        if (hostel != null && totalStudentsCount > 0) {
            item {
                val live = session?.status == SessionStatus.ACTIVE
                val title = when (session?.sessionType) {
                    SessionType.MORNING -> "Morning attendance"
                    SessionType.EVENING -> "Evening attendance"
                    null -> "Attendance"
                }
                PremiumSession(title, session?.let { "${it.startTime} – ${it.endTime}" }.orEmpty(), live) {
                    if (session == null || session.status == SessionStatus.SCHEDULED) {
                        Text(if (session == null) "No session today" else "Upcoming session")
                        Spacer(Modifier.height(12.dp))
                        PremiumAction("Manage attendance", action = onNavigateToAttendance)
                    } else {
                        if (!live) Text("Closed", color = Color.White)
                        if (!liveAttendanceReady) Text("Showing saved records · syncing", color = Color.White,
                            fontSize = 13.sp)
                        val markedCount by androidx.compose.animation.core.animateIntAsState(
                            present + absent, label = "Marked students"
                        )
                        Text("$markedCount of $totalStudentsCount marked", fontSize = 22.sp,
                            lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
                        AttendanceSplit(present, absent, pending)
                        if (pending > 0) PremiumAction("Review $pending unmarked") {
                            onReviewUnmarked(session.sessionId)
                        } else PremiumAction("View attendance") { onNavigateToLiveAttendance(session.sessionId) }
                    }
                }
            }
            item {
                PremiumGroup("Needs attention") {
                    PremiumRow("Open reports", open.toString(), leading = {
                        Icon(Icons.Filled.Description, null)
                    }, action = onReports)
                    HorizontalDivider()
                    PremiumRow("Pending activations", pendingCount.toString(), leading = {
                        Icon(Icons.Filled.PeopleOutline, null)
                    }, action = onNavigateToStudents)
                }
            }
            item {
                PremiumGroup("Hostel tools") {
                    Row(Modifier.fillMaxWidth()) {
                        listOf(Triple("Rooms", Icons.Filled.Hotel, onRooms),
                            Triple("Mess menu", Icons.Filled.Restaurant, onNavigateToMessMenu),
                            Triple("Contacts", Icons.Filled.Contacts, onNavigateToContacts)).forEach { (label, icon, go) ->
                            TextButton(onClick = go, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(icon, null)
                                    Text(label, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (hostel != null) {
            item {
                val h = hostel!!
                HostelJoinCodeCard(
                    hostel = h,
                    isCodeActive = hostelCodeActive,
                    isBusy = isCodeActionRunning,
                    onGenerateCode = {
                        isCodeActionRunning = true
                        dashboardViewModel.generateHostelCode(
                            onSuccess = { code ->
                                isCodeActionRunning = false
                                Toast.makeText(context, "Hostel Code generated: $code", Toast.LENGTH_SHORT).show()
                            },
                            onError = { err ->
                                isCodeActionRunning = false
                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                            }
                        )
                    },
                    onCopyCode = { copyHostelCode(context, h.hostelCode) },
                    onShareCode = { shareHostelCode(context, h.name, h.hostelCode) },
                    showManagementControls = false,
                    onManageClick = onNavigateToHostelManagement
                )
            }
        }

        // 7. TODAY'S MESS MENU
        item {
            VedaSectionHeader(
                title = "Today's Mess Menu",
                actionText = "Weekly Schedule →",
                onActionClick = onNavigateToMessMenu
            )
            Spacer(modifier = Modifier.height(6.dp))

            VedaCard(
                onClick = onNavigateToMessMenu,
                backgroundColor = MaterialTheme.colorScheme.surface
            ) {
                if (todayPublishedMess != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${todayPublishedMess.dayOfWeek.ifBlank { "Today" }}'s Meals",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        VedaStatusPip(statusText = "PUBLISHED", status = "PUBLISHED")
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    MealPreviewRow(label = "Breakfast", menuText = todayPublishedMess.breakfast)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outline)
                    MealPreviewRow(label = "Lunch", menuText = todayPublishedMess.lunch)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outline)
                    MealPreviewRow(label = "Dinner", menuText = todayPublishedMess.dinner)
                } else {
                    Text(
                        text = "No published menu for today.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        // 8. RECENT NOTICES
        item {
            VedaSectionHeader(
                title = "Recent Notices",
                actionText = "View All →",
                onActionClick = onNavigateToNotices
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (recentActiveNotices.isEmpty()) {
                VedaCard(
                    onClick = onNavigateToNotices,
                    backgroundColor = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = "No recent active notices.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentActiveNotices.forEach { notice ->
                        VedaCard(
                            onClick = onNavigateToNotices,
                            backgroundColor = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = notice.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = notice.message,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(VedaSpacing.bottomListPadding))
        }
    }
}

@Composable
private fun MealPreviewRow(
    label: String,
    menuText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = menuText.ifBlank { "N/A" },
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
