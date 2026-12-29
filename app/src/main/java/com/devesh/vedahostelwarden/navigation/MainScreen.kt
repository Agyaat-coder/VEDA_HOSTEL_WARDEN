package com.devesh.vedahostelwarden.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.devesh.vedahostelwarden.data.util.findActivity
import androidx.compose.ui.text.font.FontWeight
import com.devesh.vedahostelwarden.ui.components.VedaFab
import com.devesh.vedahostelwarden.ui.components.VedaFloatingBottomNavigation
import com.devesh.vedahostelwarden.ui.screens.attendance.AttendanceMainScreen
import com.devesh.vedahostelwarden.ui.screens.dashboard.DashboardScreen
import com.devesh.vedahostelwarden.ui.screens.more.MoreScreen
import com.devesh.vedahostelwarden.ui.screens.notices.NoticesScreen
import com.devesh.vedahostelwarden.ui.screens.students.StudentListScreen
import com.devesh.vedahostelwarden.viewmodel.*
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    authViewModel: AuthViewModel,
    dashboardViewModel: DashboardViewModel,
    studentViewModel: StudentViewModel,
    attendanceViewModel: AttendanceViewModel,
    hostelViewModel: HostelViewModel,
    noticeViewModel: NoticeViewModel,
    messMenuViewModel: MessMenuViewModel,
    profileViewModel: ProfileViewModel,
    onNavigateToCreateHostel: () -> Unit,
    onNavigateToEditHostel: () -> Unit,
    onNavigateToAddStudent: () -> Unit,
    onNavigateToImportStudents: () -> Unit,
    onNavigateToStudentDetails: (String) -> Unit,
    onNavigateToCreateSession: () -> Unit,
    onNavigateToLiveAttendance: (String) -> Unit,
    onNavigateToAttendanceHistory: () -> Unit,
    onNavigateToCreateNotice: () -> Unit,
    onNavigateToHostel: () -> Unit,
    onNavigateToRooms: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onNavigateToMessMenu: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val primaryTabs = remember { bottomNavItems }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { primaryTabs.size })
    val coroutineScope = rememberCoroutineScope()

    val currentRoute = primaryTabs[pagerState.currentPage].route

    var showExitDialog by remember { mutableStateOf(false) }
    val activity = LocalContext.current.findActivity()

    BackHandler {
        if (pagerState.currentPage == 0) {
            showExitDialog = true
        } else {
            coroutineScope.launch {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.exit_veda_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.exit_veda_message),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        activity?.finish()
                    }
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.exit_app),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.devesh.vedahostelwarden.R.string.cancel),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            VedaFloatingBottomNavigation(
                items = bottomNavItems,
                currentRoute = currentRoute,
                onItemSelect = { route ->
                    val pageIndex = primaryTabs.indexOfFirst { it.route == route }
                    if (pageIndex >= 0 && pageIndex != pagerState.currentPage) {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pageIndex)
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            when (currentRoute) {
                BottomNavItem.Students.route -> {
                    VedaFab(
                        onClick = onNavigateToAddStudent,
                        contentDescription = "Add Student"
                    )
                }
                BottomNavItem.Notices.route -> {
                    VedaFab(
                        onClick = onNavigateToCreateNotice,
                        contentDescription = "Create Notice"
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
            key = { primaryTabs[it].route }
        ) { page ->
            when (page) {
                0 -> DashboardScreen(
                    dashboardViewModel = dashboardViewModel,
                    onNavigateToCreateHostel = onNavigateToCreateHostel,
                    onNavigateToStudents = {
                        coroutineScope.launch { pagerState.animateScrollToPage(1) }
                    },
                    onNavigateToImportStudents = onNavigateToImportStudents,
                    onNavigateToAddStudent = onNavigateToAddStudent,
                    onNavigateToAttendance = {
                        coroutineScope.launch { pagerState.animateScrollToPage(2) }
                    },
                    onNavigateToLiveAttendance = onNavigateToLiveAttendance,
                    onNavigateToNotices = {
                        coroutineScope.launch { pagerState.animateScrollToPage(3) }
                    },
                    onNavigateToMessMenu = onNavigateToMessMenu,
                    onNavigateToContacts = onNavigateToContacts
                )
                1 -> StudentListScreen(
                    studentViewModel = studentViewModel,
                    onNavigateToAddStudent = onNavigateToAddStudent,
                    onNavigateToImportStudents = onNavigateToImportStudents,
                    onNavigateToStudentDetails = onNavigateToStudentDetails
                )
                2 -> AttendanceMainScreen(
                    attendanceViewModel = attendanceViewModel,
                    onConfigureScheduleClick = onNavigateToCreateSession,
                    onLiveAttendanceClick = onNavigateToLiveAttendance,
                    onHistoryClick = onNavigateToAttendanceHistory
                )
                3 -> NoticesScreen(
                    noticeViewModel = noticeViewModel,
                    onCreateNoticeClick = onNavigateToCreateNotice
                )
                4 -> MoreScreen(
                    profileViewModel = profileViewModel,
                    studentViewModel = studentViewModel,
                    authViewModel = authViewModel,
                    onNavigateToStudents = {
                        coroutineScope.launch { pagerState.animateScrollToPage(1) }
                    },
                    onNavigateToImportStudents = onNavigateToImportStudents,
                    onNavigateToHostel = onNavigateToHostel,
                    onNavigateToRooms = onNavigateToRooms,
                    onNavigateToContacts = onNavigateToContacts,
                    onNavigateToMessMenu = onNavigateToMessMenu,
                    onNavigateToReports = onNavigateToReports,
                    onNavigateToAttendanceSchedule = onNavigateToCreateSession,
                    onNavigateToProfile = onNavigateToProfile,
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToHelp = onNavigateToHelp,
                    onNavigateToAbout = onNavigateToAbout,
                    onLoggedOut = onLoggedOut
                )
            }
        }
    }
}
