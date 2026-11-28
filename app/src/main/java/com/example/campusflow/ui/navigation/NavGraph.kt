package com.example.campusflow.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.campusflow.BuildConfig
import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.ui.assignments.AssignmentEntryScreen
import com.example.campusflow.ui.assignments.AssignmentsScreen
import com.example.campusflow.ui.attendance.AttendanceHistoryScreen
import com.example.campusflow.ui.attendance.AttendanceScreen
import com.example.campusflow.ui.attendance.MarkAttendanceScreen
import com.example.campusflow.ui.attendance.SubjectEntryScreen
import com.example.campusflow.ui.auth.AccountTypeSelectionScreen
import com.example.campusflow.ui.auth.ForgotPasswordScreen
import com.example.campusflow.ui.auth.LoginScreen
import com.example.campusflow.ui.auth.RegisterScreen
import com.example.campusflow.ui.auth.TeacherStaffLoginScreen
import com.example.campusflow.ui.auth.UniversityRegisterScreen
import com.example.campusflow.ui.auth.UniversityStudentLoginScreen
import com.example.campusflow.ui.auth.UniversityVerificationScreen
import com.example.campusflow.ui.dashboard.DashboardScreen
import com.example.campusflow.ui.more.MoreScreen
import com.example.campusflow.ui.notes.NoteEntryScreen
import com.example.campusflow.ui.notes.NotesScreen
import com.example.campusflow.ui.planner.PlannerScreen
import com.example.campusflow.ui.planner.SessionEntryScreen
import com.example.campusflow.ui.profile.ProfileScreen
import com.example.campusflow.ui.profile.SettingsScreen
import com.example.campusflow.ui.quiz.QuizHomeScreen
import com.example.campusflow.ui.quiz.QuizSessionScreen
import com.example.campusflow.ui.statistics.StatisticsScreen
import com.example.campusflow.ui.tasks.TaskEntryScreen
import com.example.campusflow.ui.tasks.TasksScreen
import com.example.campusflow.ui.university.ErpConnectionScreen
import com.example.campusflow.ui.university.ErpSyncDashboardScreen
import com.example.campusflow.ui.university.StudentAnnouncementsScreen
import com.example.campusflow.ui.university.StudentAssignmentsScreen
import com.example.campusflow.ui.university.StudentAttendanceScreen
import com.example.campusflow.ui.university.StudentCoursesScreen
import com.example.campusflow.ui.university.StudentMoreScreen
import com.example.campusflow.ui.university.StudentResourcesScreen
import com.example.campusflow.ui.university.StudentResultsScreen
import com.example.campusflow.ui.university.StudentTimetableScreen
import com.example.campusflow.ui.university.StudentUniversityHomeScreen
import com.example.campusflow.ui.university.TeacherAnnouncementsScreen
import com.example.campusflow.ui.university.TeacherAssignmentsScreen
import com.example.campusflow.ui.university.TeacherAttendanceScreen
import com.example.campusflow.ui.university.TeacherCoursesScreen
import com.example.campusflow.ui.university.TeacherHomeScreen
import com.example.campusflow.ui.university.TeacherMoreScreen
import com.example.campusflow.ui.university.TeacherQuizzesScreen
import com.example.campusflow.ui.university.TeacherResultsScreen
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.AuthViewModel

private fun resolveHomeRoute(profile: UserProfile): String {
    return when {
        profile.accountType == AccountType.PERSONAL -> Screen.Home.route
        profile.role.isTeacherOrStaff -> Screen.TeacherDashboard.route
        else -> Screen.UniversityStudentDashboard.route
    }
}

@Composable
fun CampusFlowNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val userProfile by authViewModel.currentUserProfile.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isOnAuthRoute = currentRoute in Screen.authRoutes
    val hideBottomBar = !isAuthenticated || isOnAuthRoute || currentRoute == Screen.VerificationStatus.route

    // Central auth gate
    LaunchedEffect(isAuthenticated, currentRoute) {
        if (!isAuthenticated && currentRoute != null && !isOnAuthRoute) {
            navController.navigate(Screen.AccountTypeSelection.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // Strict role isolation gate across Personal, University Student, and Teacher/Staff routes
    LaunchedEffect(isAuthenticated, currentRoute, userProfile.uid, userProfile.accountType, userProfile.role) {
        if (!isAuthenticated || userProfile.uid.isBlank() || currentRoute == null || isOnAuthRoute) {
            return@LaunchedEffect
        }
        val expectedHome = resolveHomeRoute(userProfile)
        val unauthorizedRoute = when {
            userProfile.accountType == AccountType.PERSONAL ->
                currentRoute in Screen.studentOnlyRoutes || currentRoute in Screen.teacherOnlyRoutes
            userProfile.role.isTeacherOrStaff ->
                currentRoute == Screen.Home.route || currentRoute in Screen.studentOnlyRoutes
            else ->
                currentRoute == Screen.Home.route || currentRoute in Screen.teacherOnlyRoutes
        }
        if (unauthorizedRoute) {
            navController.navigate(expectedHome) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val navItems = when {
        userProfile.accountType == AccountType.PERSONAL -> Screen.bottomNavItems
        userProfile.role.isTeacherOrStaff -> Screen.staffBottomNavItems
        else -> Screen.studentBottomNavItems
    }

    Scaffold(
        bottomBar = {
            if (!hideBottomBar) {
                BottomNavigationBar(navController = navController, items = navItems)
            }
        }
    ) { innerPadding ->
        val startRoute = if (isAuthenticated) resolveHomeRoute(userProfile) else Screen.AccountTypeSelection.route

        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = modifier.padding(innerPadding)
        ) {
            // Entry & Authentication
            composable(Screen.AccountTypeSelection.route) {
                AccountTypeSelectionScreen(
                    onPersonalLogin = { navController.navigate(Screen.Login.route) },
                    onPersonalSignup = { navController.navigate(Screen.Register.route) },
                    onUniversityStudentLogin = { navController.navigate(Screen.UniversityStudentLogin.route) },
                    onUniversityTeacherLogin = { navController.navigate(Screen.TeacherStaffLogin.route) }
                )
            }
            composable(Screen.Login.route) {
                LoginScreen(
                    authViewModel = authViewModel,
                    onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                    onNavigateToAccountEntry = {
                        navController.navigate(Screen.AccountTypeSelection.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onNavigateToForgotPassword = { navController.navigate(Screen.ForgotPassword.route) },
                    onLoginSuccess = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Screen.Register.route) {
                RegisterScreen(
                    authViewModel = authViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToLogin = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onRegisterSuccess = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Screen.UniversityStudentLogin.route) {
                UniversityStudentLoginScreen(
                    authViewModel = authViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToForgotPassword = { navController.navigate(Screen.ForgotPassword.route) },
                    onLoginSuccess = {
                        navController.navigate(Screen.UniversityStudentDashboard.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Screen.TeacherStaffLogin.route) {
                TeacherStaffLoginScreen(
                    authViewModel = authViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToForgotPassword = { navController.navigate(Screen.ForgotPassword.route) },
                    onLoginSuccess = {
                        navController.navigate(Screen.TeacherDashboard.route) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Screen.UniversityRegister.route) {
                UniversityRegisterScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToStudentLogin = { navController.navigate(Screen.UniversityStudentLogin.route) },
                    onNavigateToTeacherLogin = { navController.navigate(Screen.TeacherStaffLogin.route) }
                )
            }
            composable(Screen.ForgotPassword.route) {
                ForgotPasswordScreen(
                    authViewModel = authViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.VerificationStatus.route) {
                UniversityVerificationScreen(
                    onContinueToDashboard = {
                        navController.navigate(resolveHomeRoute(userProfile)) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onNavigateBack = if (navController.previousBackStackEntry != null) {
                        { navController.popBackStack() }
                    } else null
                )
            }

            // Personal Home Dashboard (Unchanged)
            composable(Screen.Home.route) {
                DashboardScreen(
                    onNavigateToTasks = { navController.navigate(Screen.Tasks.route) },
                    onNavigateToAssignments = { navController.navigate(Screen.Assignments.route) },
                    onNavigateToAttendance = { navController.navigate(Screen.Attendance.route) },
                    onNavigateToQuizzes = { navController.navigate(Screen.Quiz.route) },
                    onNavigateToPlanner = { navController.navigate(Screen.Planner.route) },
                    onNavigateToVerification = { navController.navigate(Screen.VerificationStatus.route) }
                )
            }

            // University Student Experience
            composable(Screen.UniversityStudentDashboard.route) {
                StudentUniversityHomeScreen(
                    onNavigateToCourses = { navController.navigate(Screen.StudentCourses.route) },
                    onNavigateToAttendance = { navController.navigate(Screen.StudentAttendance.route) },
                    onNavigateToAssignments = { navController.navigate(Screen.StudentAssignments.route) },
                    onNavigateToResults = { navController.navigate(Screen.StudentResults.route) },
                    onNavigateToTimetable = { navController.navigate(Screen.StudentTimetable.route) },
                    onNavigateToAnnouncements = { navController.navigate(Screen.StudentAnnouncements.route) },
                    onNavigateToResources = { navController.navigate(Screen.StudentResources.route) },
                    onNavigateToPersonalTasks = { navController.navigate(Screen.Tasks.route) },
                    onNavigateToPersonalNotes = { navController.navigate(Screen.Notes.route) },
                    onNavigateToPersonalPlanner = { navController.navigate(Screen.Planner.route) },
                    onNavigateToPersonalQuiz = { navController.navigate(Screen.Quiz.route) },
                    onNavigateToErpConnection = { navController.navigate(Screen.ErpConnection.route) }
                )
            }
            composable(Screen.StudentCourses.route) { StudentCoursesScreen() }
            composable(Screen.StudentAttendance.route) { StudentAttendanceScreen() }
            composable(Screen.StudentAssignments.route) { StudentAssignmentsScreen() }
            composable(Screen.StudentResults.route) {
                StudentResultsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.StudentTimetable.route) {
                StudentTimetableScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.StudentAnnouncements.route) {
                StudentAnnouncementsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.StudentResources.route) {
                StudentResourcesScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.StudentMore.route) {
                StudentMoreScreen(
                    onNavigateToResults = { navController.navigate(Screen.StudentResults.route) },
                    onNavigateToTimetable = { navController.navigate(Screen.StudentTimetable.route) },
                    onNavigateToAnnouncements = { navController.navigate(Screen.StudentAnnouncements.route) },
                    onNavigateToResources = { navController.navigate(Screen.StudentResources.route) },
                    onNavigateToTasks = { navController.navigate(Screen.Tasks.route) },
                    onNavigateToNotes = { navController.navigate(Screen.Notes.route) },
                    onNavigateToPlanner = { navController.navigate(Screen.Planner.route) },
                    onNavigateToQuiz = { navController.navigate(Screen.Quiz.route) },
                    onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateToErpConnection = { navController.navigate(Screen.ErpConnection.route) }
                )
            }

            // University Teacher / Staff Experience
            composable(Screen.TeacherDashboard.route) {
                TeacherHomeScreen(
                    onNavigateToCourses = { navController.navigate(Screen.TeacherCourses.route) },
                    onNavigateToAttendance = { navController.navigate(Screen.TeacherAttendance.route) },
                    onNavigateToAssignments = { navController.navigate(Screen.TeacherAssignments.route) },
                    onNavigateToResults = { navController.navigate(Screen.TeacherResults.route) },
                    onNavigateToQuizzes = { navController.navigate(Screen.TeacherQuizzes.route) },
                    onNavigateToAnnouncements = { navController.navigate(Screen.TeacherAnnouncements.route) },
                    onNavigateToErpConnection = { navController.navigate(Screen.ErpConnection.route) }
                )
            }
            composable(Screen.TeacherCourses.route) { TeacherCoursesScreen() }
            composable(Screen.TeacherAttendance.route) { TeacherAttendanceScreen() }
            composable(Screen.TeacherAssignments.route) { TeacherAssignmentsScreen() }
            composable(Screen.TeacherResults.route) {
                TeacherResultsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.TeacherQuizzes.route) {
                TeacherQuizzesScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.TeacherAnnouncements.route) {
                TeacherAnnouncementsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Screen.TeacherMore.route) {
                TeacherMoreScreen(
                    onNavigateToResults = { navController.navigate(Screen.TeacherResults.route) },
                    onNavigateToQuizzes = { navController.navigate(Screen.TeacherQuizzes.route) },
                    onNavigateToAnnouncements = { navController.navigate(Screen.TeacherAnnouncements.route) },
                    onNavigateToErpConnection = { navController.navigate(Screen.ErpConnection.route) },
                    onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                )
            }

            // Dev / Admin ERP Routes
            composable(Screen.ErpConnection.route) {
                val canInspectErp = BuildConfig.DEBUG ||
                    userProfile.role.isTeacherOrStaff ||
                    userProfile.role == UserRole.UNIVERSITY_ADMIN ||
                    userProfile.role == UserRole.SUPER_ADMIN
                if (canInspectErp) {
                    ErpConnectionScreen(
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToSyncDashboard = { navController.navigate(Screen.ErpSyncDashboard.route) }
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }
            composable(Screen.ErpSyncDashboard.route) {
                val canSyncErp = BuildConfig.DEBUG ||
                    userProfile.role == UserRole.UNIVERSITY_ADMIN ||
                    userProfile.role == UserRole.SUPER_ADMIN
                if (canSyncErp) {
                    ErpSyncDashboardScreen(onNavigateBack = { navController.popBackStack() })
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }

            // Shared Personal Productivity & Settings Routes
            composable(Screen.Tasks.route) {
                TasksScreen(onNavigateToTaskEntry = { taskId -> navController.navigate(Screen.TaskEntry.createRoute(taskId)) })
            }
            composable(Screen.Assignments.route) {
                AssignmentsScreen(onNavigateToAssignmentEntry = { assignmentId -> navController.navigate(Screen.AssignmentEntry.createRoute(assignmentId)) })
            }
            composable(Screen.Quiz.route) {
                QuizHomeScreen(onNavigateToSession = { category -> navController.navigate(Screen.QuizSession.createRoute(category)) })
            }
            composable(Screen.More.route) { MoreScreen(navController) }

            composable(
                route = Screen.TaskEntry.route,
                arguments = listOf(navArgument("taskId") { type = NavType.IntType; defaultValue = -1 })
            ) { backStackEntry ->
                val taskId = backStackEntry.arguments?.getInt("taskId") ?: -1
                TaskEntryScreen(taskId = if (taskId == -1) null else taskId, navigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.AssignmentEntry.route,
                arguments = listOf(navArgument("assignmentId") { type = NavType.IntType; defaultValue = -1 })
            ) { backStackEntry ->
                val assignmentId = backStackEntry.arguments?.getInt("assignmentId") ?: -1
                AssignmentEntryScreen(assignmentId = if (assignmentId == -1) null else assignmentId, navigateBack = { navController.popBackStack() })
            }
            composable(Screen.Attendance.route) {
                AttendanceScreen(
                    onNavigateToSubjectEntry = { subjectId -> navController.navigate(Screen.SubjectEntry.createRoute(subjectId)) },
                    onNavigateToMarkAttendance = { navController.navigate(Screen.MarkAttendance.createRoute(null)) },
                    onNavigateToHistory = { navController.navigate(Screen.AttendanceHistory.route) }
                )
            }
            composable(Screen.Notes.route) {
                NotesScreen(onNavigateToNoteEntry = { noteId -> navController.navigate(Screen.NoteEntry.createRoute(noteId)) })
            }
            composable(Screen.Planner.route) {
                PlannerScreen(onNavigateToSessionEntry = { sessionId -> navController.navigate(Screen.SessionEntry.createRoute(sessionId)) })
            }
            composable(Screen.Statistics.route) { StatisticsScreen() }
            composable(Screen.Profile.route) {
                ProfileScreen(
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateToVerificationStatus = { navController.navigate(Screen.VerificationStatus.route) },
                    onSignOut = {
                        authViewModel.logout {
                            navController.navigate(Screen.AccountTypeSelection.route) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    navigateBack = { navController.popBackStack() },
                    onNavigateToEditProfile = { navController.navigate(Screen.Profile.route) },
                    onNavigateToVerificationStatus = { navController.navigate(Screen.VerificationStatus.route) },
                    onNavigateToErpConnection = { navController.navigate(Screen.ErpConnection.route) },
                    onNavigateToErpSync = { navController.navigate(Screen.ErpSyncDashboard.route) },
                    authViewModel = authViewModel,
                    onSignOut = {
                        authViewModel.logout {
                            navController.navigate(Screen.AccountTypeSelection.route) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
            composable(
                route = Screen.SubjectEntry.route,
                arguments = listOf(navArgument("subjectId") { type = NavType.IntType; defaultValue = -1 })
            ) { backStackEntry ->
                val subjectId = backStackEntry.arguments?.getInt("subjectId") ?: -1
                SubjectEntryScreen(subjectId = if (subjectId == -1) null else subjectId, navigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.MarkAttendance.route,
                arguments = listOf(navArgument("recordId") { type = NavType.IntType; defaultValue = -1 })
            ) { backStackEntry ->
                val recordId = backStackEntry.arguments?.getInt("recordId") ?: -1
                MarkAttendanceScreen(recordId = if (recordId == -1) null else recordId, navigateBack = { navController.popBackStack() })
            }
            composable(Screen.AttendanceHistory.route) {
                AttendanceHistoryScreen(
                    onNavigateToEditRecord = { recordId -> navController.navigate(Screen.MarkAttendance.createRoute(recordId)) },
                    navigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Screen.QuizSession.route,
                arguments = listOf(navArgument("category") { type = NavType.StringType })
            ) { backStackEntry ->
                val category = backStackEntry.arguments?.getString("category") ?: ""
                QuizSessionScreen(category = category, navigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.NoteEntry.route,
                arguments = listOf(navArgument("noteId") { type = NavType.IntType; defaultValue = -1 })
            ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getInt("noteId") ?: -1
                NoteEntryScreen(noteId = if (noteId == -1) null else noteId, navigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.SessionEntry.route,
                arguments = listOf(navArgument("sessionId") { type = NavType.IntType; defaultValue = -1 })
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getInt("sessionId") ?: -1
                SessionEntryScreen(sessionId = if (sessionId == -1) null else sessionId, navigateBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
fun BottomNavigationBar(
    navController: NavHostController,
    items: List<Screen> = Screen.bottomNavItems
) {
    NavigationBar {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        items.forEach { screen ->
            NavigationBarItem(
                icon = { Icon(screen.icon, contentDescription = screen.title) },
                label = { Text(screen.title) },
                selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}
