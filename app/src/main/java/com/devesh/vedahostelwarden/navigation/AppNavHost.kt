package com.devesh.vedahostelwarden.navigation
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.ui.platform.LocalContext
import com.devesh.vedahostelwarden.ui.screens.attendance.*
import com.devesh.vedahostelwarden.ui.screens.auth.LoginScreen
import com.devesh.vedahostelwarden.ui.screens.auth.SplashScreen
import com.devesh.vedahostelwarden.ui.screens.hostel.*
import com.devesh.vedahostelwarden.ui.screens.more.*
import com.devesh.vedahostelwarden.ui.screens.notices.CreateNoticeScreen
import com.devesh.vedahostelwarden.ui.screens.students.StudentDetailsScreen
import com.devesh.vedahostelwarden.viewmodel.*

@Composable
fun AppNavHost(
    onExitApp: () -> Unit,
    notification: android.content.Intent? = null,
    onConsumed: () -> Unit = {},
    authViewModel: AuthViewModel = viewModel(),
    dashboardViewModel: DashboardViewModel = viewModel(),
    studentViewModel: StudentViewModel = viewModel(),
    attendanceViewModel: AttendanceViewModel = viewModel(),
    hostelViewModel: HostelViewModel = viewModel(),
    noticeViewModel: NoticeViewModel = viewModel(),
    messMenuViewModel: MessMenuViewModel = viewModel(),
    profileViewModel: ProfileViewModel = viewModel()
) {
    val context = LocalContext.current
    val rootNavController = rememberNavController()

    val current by rootNavController.currentBackStackEntryAsState()
    val warden by authViewModel.currentWarden.collectAsState()
    val route = current?.destination?.route
    LaunchedEffect(notification, route, warden?.hostelId) {
        val type = notification?.getStringExtra("notification_type") ?: return@LaunchedEffect
        if (route == null || route == ScreenRoute.Splash.route) return@LaunchedEffect
        val hostelId = notification.getStringExtra("hostel_id")
        val id = notification.getStringExtra("entity_id").orEmpty()
        notification.removeExtra("notification_type")
        onConsumed()
        if (route == ScreenRoute.Login.route || hostelId.isNullOrBlank() || hostelId != warden?.hostelId ||
            id.isBlank() || '/' in id) return@LaunchedEffect
        val target = when (type) {
            "NEW_STUDENT_JOINED" -> ScreenRoute.StudentDetails.createRoute(android.net.Uri.encode(id))
            "SUPPORT_REPORT" -> ScreenRoute.ReportDetails.createRoute(android.net.Uri.encode(id))
            "STUDENT_FEEDBACK" -> "feedback_item/${android.net.Uri.encode(id)}"
            else -> return@LaunchedEffect
        }
        rootNavController.navigate(target) { launchSingleTop = true }
    }

    NavHost(
        enterTransition = {
            fadeIn(tween(300)) + slideInHorizontally(tween(380, easing = CubicBezierEasing(.22f, .75f, .18f, 1f))) { it / 3 }
        },
        exitTransition = {
            fadeOut(tween(290)) + slideOutHorizontally(tween(380, easing = CubicBezierEasing(.22f, .75f, .18f, 1f))) { -it / 5 }
        },
        popEnterTransition = {
            fadeIn(tween(300)) + slideInHorizontally(tween(380, easing = CubicBezierEasing(.22f, .75f, .18f, 1f))) { -it / 5 }
        },
        popExitTransition = {
            fadeOut(tween(290)) + slideOutHorizontally(tween(380, easing = CubicBezierEasing(.22f, .75f, .18f, 1f))) { it / 3 }
        },
        navController = rootNavController,
        startDestination = ScreenRoute.Splash.route
    ) {
        composable(ScreenRoute.Splash.route) {
            SplashScreen(
                authViewModel = authViewModel,
                onNavigateToLogin = {
                    rootNavController.navigate(ScreenRoute.Login.route) {
                        popUpTo(ScreenRoute.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToDashboard = {
                    rootNavController.navigate(ScreenRoute.Main.route) {
                        popUpTo(ScreenRoute.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToCreateHostel = {
                    rootNavController.navigate(ScreenRoute.CreateHostel.route) {
                        popUpTo(ScreenRoute.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(ScreenRoute.Login.route) {
            LoginScreen(
                authViewModel = authViewModel,
                onLoginSuccess = {
                    val hostelId = authViewModel.currentWarden.value?.hostelId
                    if (hostelId.isNullOrBlank()) {
                        rootNavController.navigate(ScreenRoute.CreateHostel.route) {
                            popUpTo(ScreenRoute.Login.route) { inclusive = true }
                        }
                    } else {
                        rootNavController.navigate(ScreenRoute.Main.route) {
                            popUpTo(ScreenRoute.Login.route) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(ScreenRoute.Main.route) {
            MainScreen(
                onExitApp = onExitApp,
                authViewModel = authViewModel,
                dashboardViewModel = dashboardViewModel,
                studentViewModel = studentViewModel,
                attendanceViewModel = attendanceViewModel,
                hostelViewModel = hostelViewModel,
                noticeViewModel = noticeViewModel,
                messMenuViewModel = messMenuViewModel,
                profileViewModel = profileViewModel,
                onNavigateToCreateHostel = {
                    rootNavController.navigate(ScreenRoute.CreateHostel.route)
                },
                onNavigateToEditHostel = {
                    rootNavController.navigate(ScreenRoute.EditHostel.route)
                },
                onNavigateToStudentDetails = { studentId ->
                    rootNavController.navigate(ScreenRoute.StudentDetails.createRoute(studentId))
                },
                onNavigateToCreateSession = {
                    rootNavController.navigate(ScreenRoute.AttendanceSchedule.route)
                },
                onReviewUnmarked = { id -> rootNavController.navigate(ScreenRoute.AttendanceDetail.createRoute(id) + "?pending=true") },
                onNavigateToLiveAttendance = { sessionId ->
                    rootNavController.navigate(ScreenRoute.AttendanceDetail.createRoute(sessionId))
                },
                onNavigateToAttendanceHistory = {
                    rootNavController.navigate(ScreenRoute.AttendanceHistory.route)
                },
                onNavigateToCreateNotice = {
                    rootNavController.navigate(ScreenRoute.CreateNotice.route)
                },
                onNavigateToHostel = {
                    rootNavController.navigate(ScreenRoute.HostelDetails.route)
                },
                onNavigateToRooms = {
                    rootNavController.navigate(ScreenRoute.ManageRooms.route)
                },
                onNavigateToContacts = {
                    rootNavController.navigate(ScreenRoute.Contacts.route)
                },
                onNavigateToMessMenu = {
                    rootNavController.navigate(ScreenRoute.MessMenu.route)
                },
                onNavigateToReports = {
                    rootNavController.navigate(ScreenRoute.Reports.route)
                },
                onNavigateToProfile = {
                    rootNavController.navigate(ScreenRoute.Profile.route)
                },
                onNavigateToSettings = {
                    rootNavController.navigate(ScreenRoute.Settings.route)
                },
                onNavigateToHelp = {
                    rootNavController.navigate(ScreenRoute.HelpFeedback.route)
                },
                onNavigateToAbout = {
                    rootNavController.navigate(ScreenRoute.AboutVeda.route)
                },
                onLoggedOut = {
                    rootNavController.navigate(ScreenRoute.Login.route) {
                        popUpTo(ScreenRoute.Main.route) { inclusive = true }
                    }
                }
            )
        }

        // Sub-route composables
        composable(ScreenRoute.CreateHostel.route) {
            CreateHostelScreen(
                hostelViewModel = hostelViewModel,
                onNavigateBack = {
                    val currentHId = authViewModel.currentWarden.value?.hostelId
                    if (currentHId.isNullOrBlank()) {
                        authViewModel.logout(context) {
                            rootNavController.navigate(ScreenRoute.Login.route) {
                                popUpTo(ScreenRoute.CreateHostel.route) { inclusive = true }
                            }
                        }
                    } else {
                        rootNavController.popBackStack()
                    }
                },
                onNavigateToLogin = {
                    authViewModel.logout(context) {
                        rootNavController.navigate(ScreenRoute.Login.route) {
                            popUpTo(ScreenRoute.CreateHostel.route) { inclusive = true }
                        }
                    }
                },
                onHostelCreated = {
                    rootNavController.navigate(ScreenRoute.Main.route) {
                        popUpTo(ScreenRoute.CreateHostel.route) { inclusive = true }
                    }
                }
            )
        }

        composable(ScreenRoute.EditHostel.route) {
            EditHostelScreen(
                hostelViewModel = hostelViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(
            route = ScreenRoute.StudentDetails.route,
            arguments = listOf(navArgument("studentId") { type = NavType.StringType })
        ) { backStackEntry ->
            val studentId = backStackEntry.arguments?.getString("studentId") ?: ""
            StudentDetailsScreen(
                studentId = studentId,
                studentViewModel = studentViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.AttendanceSchedule.route) {
            AttendanceScheduleScreen(
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(
            route = ScreenRoute.AttendanceDetail.route,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType }, navArgument("pending") { type = NavType.BoolType; defaultValue = false })
        ) { backStackEntry ->
            val sessionId = backStackEntry.arguments?.getString("sessionId") ?: ""
            AttendanceDetailScreen(
                startPending = backStackEntry.arguments?.getBoolean("pending") == true,
                sessionId = sessionId,
                attendanceViewModel = attendanceViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.AttendanceHistory.route) {
            AttendanceHistoryScreen(
                attendanceViewModel = attendanceViewModel,
                onSessionClick = { sessionId ->
                    rootNavController.navigate(ScreenRoute.AttendanceDetail.createRoute(sessionId))
                },
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.CreateNotice.route) {
            CreateNoticeScreen(
                noticeViewModel = noticeViewModel,
                onNavigateBack = { rootNavController.popBackStack() },
                onNoticePublished = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.HostelDetails.route) {
            HostelManagementScreen(
                hostelViewModel = hostelViewModel,
                onNavigateToCreateHostel = { rootNavController.navigate(ScreenRoute.CreateHostel.route) },
                onNavigateToEditHostel = { rootNavController.navigate(ScreenRoute.EditHostel.route) },
                onNavigateToRooms = { rootNavController.navigate(ScreenRoute.ManageRooms.route) },
                onNavigateToContacts = { rootNavController.navigate(ScreenRoute.Contacts.route) },
                onNavigateToMessMenu = { rootNavController.navigate(ScreenRoute.MessMenu.route) },
                onNavigateToReports = { rootNavController.navigate(ScreenRoute.Reports.route) }
            )
        }

        composable(ScreenRoute.ManageRooms.route) {
            ManageRoomsScreen(
                hostelViewModel = hostelViewModel,
                studentViewModel = studentViewModel,
                onNavigateBack = { rootNavController.popBackStack() },
                onNavigateToRoomDetails = { roomId ->
                    rootNavController.navigate(ScreenRoute.RoomDetails.createRoute(roomId))
                }
            )
        }

        composable(
            route = ScreenRoute.RoomDetails.route,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString("roomId") ?: ""
            RoomDetailsScreen(
                roomId = roomId,
                hostelViewModel = hostelViewModel,
                studentViewModel = studentViewModel,
                onNavigateBack = { rootNavController.popBackStack() },
                onNavigateToStudentDetails = { studentId ->
                    rootNavController.navigate(ScreenRoute.StudentDetails.createRoute(studentId))
                }
            )
        }

        composable(ScreenRoute.Contacts.route) {
            ContactsScreen(
                hostelViewModel = hostelViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.MessMenu.route) {
            val warden = authViewModel.currentWarden.collectAsState().value
            val students = studentViewModel.students.collectAsState().value
            MessMenuScreen(
                hostelId = warden?.hostelId.orEmpty(),
                students = students,
                messMenuViewModel = messMenuViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable("feedback_item/{feedbackId}") { entry ->
            ReportsScreen(
                requestedFeedback = entry.arguments?.getString("feedbackId"),
                onNavigateBack = { rootNavController.popBackStack() },
                onNavigateToReportDetails = { id -> rootNavController.navigate(ScreenRoute.ReportDetails.createRoute(id)) }
            )
        }

        composable(ScreenRoute.Reports.route) {
            val supportViewModel: SupportViewModel = viewModel()
            ReportsScreen(
                supportViewModel = supportViewModel,
                onNavigateBack = { rootNavController.popBackStack() },
                onNavigateToReportDetails = { reportId ->
                    rootNavController.navigate(ScreenRoute.ReportDetails.createRoute(reportId))
                }
            )
        }

        composable(
            route = ScreenRoute.ReportDetails.route,
            arguments = listOf(navArgument("reportId") { type = NavType.StringType })
        ) { backStackEntry ->
            val reportId = backStackEntry.arguments?.getString("reportId") ?: ""
            val supportViewModel: SupportViewModel = viewModel()
            ReportDetailsScreen(
                reportId = reportId,
                supportViewModel = supportViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.Profile.route) {
            ProfileScreen(
                profileViewModel = profileViewModel,
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.Settings.route) {
            SettingsScreen(
                profileViewModel = profileViewModel,
                authViewModel = authViewModel,
                onNavigateToProfile = { rootNavController.navigate(ScreenRoute.Profile.route) },
                onNavigateToEditHostel = { rootNavController.navigate(ScreenRoute.EditHostel.route) },
                onNavigateToAttendanceSchedule = { rootNavController.navigate(ScreenRoute.AttendanceSchedule.route) },
                onNavigateToAbout = { rootNavController.navigate(ScreenRoute.AboutVeda.route) },
                onNavigateBack = { rootNavController.popBackStack() },
                onLoggedOut = {
                    rootNavController.navigate(ScreenRoute.Login.route) {
                        popUpTo(ScreenRoute.Main.route) { inclusive = true }
                    }
                }
            )
        }

        composable(ScreenRoute.HelpFeedback.route) {
            HelpFeedbackScreen(
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }

        composable(ScreenRoute.AboutVeda.route) {
            AboutVedaScreen(
                onNavigateBack = { rootNavController.popBackStack() }
            )
        }
    }
}
