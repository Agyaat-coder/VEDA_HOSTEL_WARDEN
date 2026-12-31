package com.devesh.vedahostelwarden.navigation
import com.devesh.vedahostelwarden.ui.components.OfflineStatus
import com.devesh.vedahostelwarden.ui.components.rememberTabFeedback
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import com.devesh.vedahostelwarden.ui.components.fluidPageDepth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.devesh.vedahostelwarden.ui.components.WardenExitDialog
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
    onExitApp: () -> Unit,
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
    onNavigateToStudentDetails: (String) -> Unit,
    onNavigateToCreateSession: () -> Unit,
    onNavigateToLiveAttendance: (String) -> Unit,
    onReviewUnmarked: (String) -> Unit,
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
    val tabFeedback = rememberTabFeedback()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { primaryTabs.size })
    val coroutineScope = rememberCoroutineScope()

    var openPending by remember { mutableStateOf(false) }
    val currentRoute = primaryTabs[pagerState.currentPage].route

    var showExitDialog by remember { mutableStateOf(false) }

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
        WardenExitDialog(
            onStay = { showExitDialog = false },
            onExit = {
                showExitDialog = false
                onExitApp()
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                OfflineStatus()
                VedaFloatingBottomNavigation(
                    items = bottomNavItems,
                    currentRoute = currentRoute,
                    pagerPosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                    onItemSelect = { route ->
                        val pageIndex = primaryTabs.indexOfFirst { it.route == route }
                        if (pageIndex >= 0 && pageIndex != pagerState.currentPage) {
                            coroutineScope.launch {
                                tabFeedback()
                                pagerState.animateScrollToPage(pageIndex)
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (currentRoute == BottomNavItem.Notices.route) {
                VedaFab(
                    onClick = onNavigateToCreateNotice,
                    contentDescription = "Create Notice"
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.padding(innerPadding),
            key = { primaryTabs[it].route }
        ) { page ->
            Box(Modifier.fillMaxSize().fluidPageDepth {
                pagerState.currentPage + pagerState.currentPageOffsetFraction - page
            }) {
                when (page) {
                    0 -> DashboardScreen(
                        dashboardViewModel = dashboardViewModel,
                        onNavigateToCreateHostel = onNavigateToCreateHostel,
                        onNavigateToHostelManagement = onNavigateToHostel,
                        onNavigateToStudents = {
                            openPending = true
                            coroutineScope.launch { pagerState.animateScrollToPage(1) }
                        },
                        onNavigateToAttendance = {
                            coroutineScope.launch { pagerState.animateScrollToPage(2) }
                        },
                        onNavigateToAttendanceSchedule = onNavigateToCreateSession,
                        onNavigateToLiveAttendance = onNavigateToLiveAttendance,
                        onReviewUnmarked = onReviewUnmarked,
                        onRooms = onNavigateToRooms,
                        onReports = onNavigateToReports,
                        onNavigateToNotices = {
                            coroutineScope.launch { pagerState.animateScrollToPage(3) }
                        },
                        onNavigateToMessMenu = onNavigateToMessMenu,
                        onNavigateToContacts = onNavigateToContacts
                    )
                    1 -> StudentListScreen(
                        openPending = openPending,
                        onPendingOpened = { openPending = false },
                        studentViewModel = studentViewModel,
                        hostelViewModel = hostelViewModel,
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
}
