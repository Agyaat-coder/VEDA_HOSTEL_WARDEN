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

@Composable
fun DashboardScreen(
    dashboardViewModel: DashboardViewModel,
    onNavigateToCreateHostel: () -> Unit,
    onNavigateToHostelManagement: () -> Unit,
    onNavigateToStudents: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToLiveAttendance: (String) -> Unit,
    onNavigateToNotices: () -> Unit,
    onNavigateToMessMenu: () -> Unit,
    onNavigateToContacts: () -> Unit
) {
    val context = LocalContext.current
    val warden by dashboardViewModel.warden.collectAsState()
    val hostel by dashboardViewModel.hostel.collectAsState()
    val hostelCodeActive by dashboardViewModel.hostelCodeActive.collectAsState()
    var isCodeActionRunning by remember { mutableStateOf(false) }

    val totalStudentsCount by dashboardViewModel.totalStudentsCount.collectAsState()
    val activatedCount by dashboardViewModel.activatedStudentsCount.collectAsState()
    val pendingCount by dashboardViewModel.pendingStudentsCount.collectAsState()

    val sessions by dashboardViewModel.sessions.collectAsState()
    val activeSession by dashboardViewModel.activeSession.collectAsState()
    val currentRecords by dashboardViewModel.currentRecords.collectAsState()
    val notices by dashboardViewModel.notices.collectAsState()
    val messMenuList by dashboardViewModel.messMenu.collectAsState()

    LaunchedEffect(hostel?.hostelId, hostel?.hostelCode) {
        if (hostel != null) {
            dashboardViewModel.refreshHostelCodeStatus()
        }
    }

    val tz = remember { TimeZone.getTimeZone("Asia/Kolkata") }
    val headerDateSdf = remember { SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).apply { timeZone = tz } }
    val todayHeaderDateStr = remember { headerDateSdf.format(Date()) }

    val greeting = remember {
        val cal = Calendar.getInstance(tz)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val todayDayOfWeekUpper = remember {
        SimpleDateFormat("EEEE", Locale.US).apply { timeZone = tz }.format(Date()).uppercase()
    }

    val todayPublishedMess = remember(messMenuList, todayDayOfWeekUpper) {
        messMenuList.find {
            val dUpper = it.dayOfWeek.trim().uppercase()
            it.isPublished && (dUpper == todayDayOfWeekUpper || it.menuId.uppercase() == todayDayOfWeekUpper)
        }
    }

    val recentActiveNotices = remember(notices) {
        notices.filter { it.isActive }.take(3)
    }

    val todayYmdSdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz } }
    val todayYmdStr = remember { todayYmdSdf.format(Date()) }

    val todaySessions = remember(sessions, todayYmdStr) {
        sessions.filter { it.date == todayYmdStr }
    }

    val targetSession = remember(activeSession, todaySessions, sessions, currentRecords) {
        val active = activeSession
        val activeInToday = todaySessions.firstOrNull { it.status == SessionStatus.ACTIVE }
        val eveningSession = todaySessions.firstOrNull { it.sessionType == SessionType.EVENING && (it.status == SessionStatus.CLOSED || currentRecords.any { r -> r.sessionId == it.sessionId }) }
        val morningSession = todaySessions.firstOrNull { it.sessionType == SessionType.MORNING }

        active ?: activeInToday ?: eveningSession ?: morningSession ?: sessions.firstOrNull()
    }

    val targetSessionRecords = remember(currentRecords, targetSession) {
        if (targetSession != null) {
            currentRecords.filter { it.sessionId == targetSession.sessionId }
        } else emptyList()
    }

    val totalPresent = remember(targetSessionRecords) {
        targetSessionRecords.count { it.status == AttendanceStatus.PRESENT }
    }
    val totalAbsent = remember(targetSessionRecords) {
        targetSessionRecords.count { it.status == AttendanceStatus.ABSENT }
    }
    val totalUnmarked = (totalStudentsCount - totalPresent - totalAbsent).coerceAtLeast(0)
    val publishedNoticesCount = remember(notices) { notices.count { it.isActive } }

    Scaffold(
        topBar = {
            VedaTopBar(
                title = hostel?.name?.takeIf { it.isNotBlank() } ?: "VEDA Hostel",
                subtitle = "Warden ${warden?.name?.takeIf { it.isNotBlank() } ?: "Account"}"
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            // 1. WARDEN GREETING
            item {
                VedaCard(
                    backgroundColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline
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
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$greeting,",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Text(
                                text = "Warden ${warden?.name?.takeIf { it.isNotBlank() } ?: ""}".trim(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${hostel?.name?.takeIf { it.isNotBlank() } ?: "VEDA Hostel"} • $todayHeaderDateStr",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            // 2. HOSTEL JOIN CODE CARD (Right after greeting when hostel exists)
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

            // 3. NO HOSTEL SETUP BANNER
            if (hostel == null) {
                item {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = MaterialTheme.colorScheme.warning
                    ) {
                        Text(
                            text = "Set Up Your Hostel",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.warning,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Create your hostel to start managing students, rooms, notices, and attendance.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        VedaButton(
                            text = "Create Hostel Now",
                            icon = Icons.Filled.Add,
                            onClick = onNavigateToCreateHostel
                        )
                    }
                }
            }

            // 4. FIRST-USE HOSTEL CODE NOTE vs TRANSFORMED COMPACT ROSTER
            if (hostel != null && totalStudentsCount == 0) {
                item {
                    VedaCard(
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.PeopleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.get_started_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.get_started_desc),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            } else if (hostel != null && totalStudentsCount > 0) {
                // STUDENTS EXIST: TRANSFORMED COMPACT STATE
                item {
                    VedaCard(
                        onClick = onNavigateToStudents,
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.student_roster),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$totalStudentsCount ${androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.enrolled_students)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val rosterBreakdown = if (pendingCount > 0) {
                                    "$activatedCount Active • $pendingCount ${androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.pending)}"
                                } else {
                                    "$activatedCount Active"
                                }
                                Text(
                                    text = rosterBreakdown,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "View Students",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. TOP KPI SUMMARY ROW
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VedaStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Enrolled Students",
                        value = "$totalStudentsCount",
                        icon = Icons.Filled.People,
                        badgeColor = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToStudents
                    )
                    VedaStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Floors Managed",
                        value = "${hostel?.totalFloors ?: 0}",
                        icon = Icons.Filled.Domain,
                        badgeColor = MaterialTheme.colorScheme.primary
                    )
                    VedaStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Total Rooms",
                        value = "${hostel?.totalRooms ?: 0}",
                        icon = Icons.Filled.MeetingRoom,
                        badgeColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 5. TODAY'S ATTENDANCE
            item {
                VedaSectionHeader(
                    title = "Today's Attendance",
                    actionText = "View Attendance →",
                    onActionClick = onNavigateToAttendance
                )
                Spacer(modifier = Modifier.height(6.dp))

                VedaCard(
                    onClick = onNavigateToAttendance,
                    backgroundColor = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalPresent",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = EmeraldGreen,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Present",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(36.dp),
                            color = MaterialTheme.colorScheme.outline
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalAbsent",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = if (totalAbsent > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Absent",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(36.dp),
                            color = MaterialTheme.colorScheme.outline
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalUnmarked",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = if (totalUnmarked > 0) AmberWarning else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Unmarked",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(36.dp),
                            color = MaterialTheme.colorScheme.outline
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalStudentsCount",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    if (totalStudentsCount > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        VedaButton(
                            text = "Take Attendance",
                            icon = Icons.Filled.CheckCircle,
                            onClick = onNavigateToAttendance
                        )
                    }

                    if (sessions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Spacer(modifier = Modifier.height(10.dp))

                        sessions.take(2).forEach { session ->
                            val isMorning = session.sessionType == SessionType.MORNING
                            val presentCount = currentRecords.count { it.sessionId == session.sessionId && it.status.name == "PRESENT" }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isMorning) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${if (isMorning) "Morning" else "Evening"} (${session.startTime}–${session.endTime})",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$presentCount / $totalStudentsCount Marked",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 6. QUICK ACTIONS GRID
            item {
                VedaSectionHeader(title = "Quick Actions")
                Spacer(modifier = Modifier.height(6.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            modifier = Modifier.weight(1f),
                            title = "Attendance",
                            subtitle = "Mark & Live Roll Call",
                            icon = Icons.Filled.CheckCircle,
                            onClick = onNavigateToAttendance
                        )
                        QuickActionTile(
                            modifier = Modifier.weight(1f),
                            title = "Students",
                            subtitle = "$totalStudentsCount Enrolled",
                            icon = Icons.Filled.People,
                            onClick = onNavigateToStudents
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            modifier = Modifier.weight(1f),
                            title = "Hostel Code",
                            subtitle = "Share & Manage",
                            icon = Icons.Filled.Key,
                            onClick = onNavigateToHostelManagement
                        )
                        QuickActionTile(
                            modifier = Modifier.weight(1f),
                            title = "Notices",
                            subtitle = "$publishedNoticesCount Published",
                            icon = Icons.Filled.Campaign,
                            onClick = onNavigateToNotices
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            modifier = Modifier.weight(1f),
                            title = "Mess Menu",
                            subtitle = "Daily & Weekly",
                            icon = Icons.Filled.Restaurant,
                            onClick = onNavigateToMessMenu
                        )
                        QuickActionTile(
                            modifier = Modifier.weight(1f),
                            title = "Contacts",
                            subtitle = "Directory & Emergency",
                            icon = Icons.Filled.Contacts,
                            onClick = onNavigateToContacts
                        )
                    }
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
}

@Composable
private fun QuickActionTile(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    VedaCard(
        modifier = modifier,
        onClick = onClick,
        backgroundColor = MaterialTheme.colorScheme.surface,
        contentPadding = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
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
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
