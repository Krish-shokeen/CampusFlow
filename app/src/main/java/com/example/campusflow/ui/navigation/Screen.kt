package com.example.campusflow.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    // Authentication & Onboarding routes
    object Login : Screen("login", "Personal Sign In", Icons.Filled.Home)
    object AccountTypeSelection : Screen("account_type_selection", "Account Type", Icons.Filled.Home)
    object Register : Screen("register", "Personal Sign Up", Icons.Filled.Home)
    object UniversityRegister : Screen("university_register", "University Provisioning", Icons.Filled.Home)
    object UniversityStudentLogin : Screen("university_student_login", "Student Login", Icons.Filled.Home)
    object TeacherStaffLogin : Screen("teacher_staff_login", "Teacher / Staff Login", Icons.Filled.Home)
    object ForgotPassword : Screen("forgot_password", "Forgot Password", Icons.Filled.Home)
    object VerificationStatus : Screen("verification_status", "Verification Status", Icons.Filled.Home)

    // Personal Home Dashboard
    object Home : Screen("home", "Home", Icons.Filled.Home)

    // University Student Role Routes
    object UniversityStudentDashboard : Screen("university_student_dashboard", "Home", Icons.Filled.Home)
    object StudentCourses : Screen("student_courses", "Courses", Icons.Filled.Book)
    object StudentAttendance : Screen("student_attendance", "Attendance", Icons.Filled.HowToReg)
    object StudentAssignments : Screen("student_assignments", "Assignments", Icons.AutoMirrored.Filled.Assignment)
    object StudentResults : Screen("student_results", "Results", Icons.Filled.Home)
    object StudentTimetable : Screen("student_timetable", "Timetable", Icons.Filled.Home)
    object StudentAnnouncements : Screen("student_announcements", "Announcements", Icons.Filled.Home)
    object StudentResources : Screen("student_resources", "Resources", Icons.Filled.Home)
    object StudentMore : Screen("student_more", "More", Icons.Filled.Menu)

    // University Teacher / Staff Role Routes
    object TeacherDashboard : Screen("teacher_dashboard", "Dashboard", Icons.Filled.Home)
    object TeacherCourses : Screen("teacher_courses", "Courses", Icons.Filled.Book)
    object TeacherAttendance : Screen("teacher_attendance", "Attendance", Icons.Filled.HowToReg)
    object TeacherAssignments : Screen("teacher_assignments", "Assignments", Icons.AutoMirrored.Filled.Assignment)
    object TeacherResults : Screen("teacher_results", "Results", Icons.Filled.Home)
    object TeacherQuizzes : Screen("teacher_quizzes", "Quizzes", Icons.Filled.Quiz)
    object TeacherAnnouncements : Screen("teacher_announcements", "Announcements", Icons.Filled.Home)
    object TeacherMore : Screen("teacher_more", "More", Icons.Filled.Menu)

    // Dev/Admin ERP Tools
    object ErpConnection : Screen("erp_connection", "Mock ERP API", Icons.Filled.Settings)
    object ErpSyncDashboard : Screen("erp_sync_dashboard", "ERP Sync", Icons.Filled.Settings)

    // Personal & Shared Productivity screens
    object Tasks : Screen("tasks", "Tasks", Icons.AutoMirrored.Filled.List)
    object Assignments : Screen("assignments", "Assignments", Icons.AutoMirrored.Filled.Assignment)
    object Quiz : Screen("quiz", "Quiz", Icons.Filled.Quiz)
    object More : Screen("more", "More", Icons.Filled.Menu)

    object Attendance : Screen("attendance", "Attendance", Icons.Filled.Menu)
    object Notes : Screen("notes", "Notes", Icons.Filled.EditNote)
    object Planner : Screen("planner", "Planner", Icons.Filled.Timer)
    object Statistics : Screen("statistics", "Statistics", Icons.Filled.Menu)
    object Profile : Screen("profile", "Profile", Icons.Filled.Person)
    object Settings : Screen("settings", "Settings", Icons.Filled.Settings)

    object TaskEntry : Screen("task_entry?taskId={taskId}", "Task Entry", Icons.Filled.Menu) {
        fun createRoute(taskId: Int? = null) = if (taskId != null) "task_entry?taskId=$taskId" else "task_entry?taskId=-1"
    }

    object AssignmentEntry : Screen("assignment_entry?assignmentId={assignmentId}", "Assignment Entry", Icons.Filled.Menu) {
        fun createRoute(assignmentId: Int? = null) = if (assignmentId != null) "assignment_entry?assignmentId=$assignmentId" else "assignment_entry?assignmentId=-1"
    }

    object SubjectEntry : Screen("subject_entry?subjectId={subjectId}", "Subject Entry", Icons.Filled.Menu) {
        fun createRoute(subjectId: Int? = null) = if (subjectId != null) "subject_entry?subjectId=$subjectId" else "subject_entry?subjectId=-1"
    }

    object MarkAttendance : Screen("mark_attendance?recordId={recordId}", "Mark Attendance", Icons.Filled.Menu) {
        fun createRoute(recordId: Int? = null) = if (recordId != null) "mark_attendance?recordId=$recordId" else "mark_attendance?recordId=-1"
    }

    object AttendanceHistory : Screen("attendance_history", "Attendance History", Icons.Filled.Menu)

    object QuizSession : Screen("quiz_session/{category}", "Quiz", Icons.Filled.Menu) {
        fun createRoute(category: String) = "quiz_session/$category"
    }

    object NoteEntry : Screen("note_entry?noteId={noteId}", "Note Entry", Icons.Filled.Menu) {
        fun createRoute(noteId: Int? = null) = if (noteId != null) "note_entry?noteId=$noteId" else "note_entry?noteId=-1"
    }

    object SessionEntry : Screen("session_entry?sessionId={sessionId}", "Session Entry", Icons.Filled.Menu) {
        fun createRoute(sessionId: Int? = null) = if (sessionId != null) "session_entry?sessionId=$sessionId" else "session_entry?sessionId=-1"
    }

    companion object {
        val bottomNavItems = listOf(Home, Tasks, Assignments, Quiz, More)
        val studentBottomNavItems = listOf(
            UniversityStudentDashboard,
            StudentCourses,
            StudentAttendance,
            StudentAssignments,
            StudentMore
        )
        val staffBottomNavItems = listOf(
            TeacherDashboard,
            TeacherCourses,
            TeacherAttendance,
            TeacherAssignments,
            TeacherMore
        )
        val authRoutes = setOf(
            AccountTypeSelection.route,
            Login.route,
            Register.route,
            UniversityRegister.route,
            UniversityStudentLogin.route,
            TeacherStaffLogin.route,
            ForgotPassword.route
        )
        val studentOnlyRoutes = setOf(
            UniversityStudentDashboard.route,
            StudentCourses.route,
            StudentAttendance.route,
            StudentAssignments.route,
            StudentResults.route,
            StudentTimetable.route,
            StudentAnnouncements.route,
            StudentResources.route,
            StudentMore.route
        )
        val teacherOnlyRoutes = setOf(
            TeacherDashboard.route,
            TeacherCourses.route,
            TeacherAttendance.route,
            TeacherAssignments.route,
            TeacherResults.route,
            TeacherQuizzes.route,
            TeacherAnnouncements.route,
            TeacherMore.route
        )
    }
}
