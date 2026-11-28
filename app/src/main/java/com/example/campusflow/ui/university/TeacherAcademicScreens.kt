package com.example.campusflow.ui.university

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campusflow.BuildConfig
import com.example.campusflow.data.model.UniQuizQuestion
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.ProfileViewModel
import com.example.campusflow.viewmodel.TeacherAcademicViewModel
import java.time.LocalDate

@Composable
fun TeacherHomeScreen(
    onNavigateToCourses: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToAssignments: () -> Unit,
    onNavigateToResults: () -> Unit,
    onNavigateToQuizzes: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToErpConnection: () -> Unit = {},
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()

    LaunchedEffect(profile.uid, profile.universityId) {
        if (profile.uid.isNotBlank()) teacherViewModel.loadWorkspace(profile)
    }

    val ws = state.workspace

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Color.Unspecified)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TEACHER & STAFF PORTAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            IconButton(
                                onClick = { teacherViewModel.loadWorkspace(profile, true) },
                                enabled = !state.isLoading
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                            }
                        }
                        Text(
                            text = profile.fullName.ifBlank { "Faculty Member" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${ws?.universityName ?: profile.universityName ?: "Institution"} · ID: ${ws?.employeeIdLabel ?: profile.displayInstitutionalId ?: "—"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        }

        if (state.isLoading && ws == null) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Loading assigned courses & academic activity…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else if (ws != null) {
            ws.erpDiagnosticMessage?.let { diagMsg ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "ERP Data Status",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = diagMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onNavigateToErpConnection) {
                                    Text("Configure ERP URL")
                                }
                                if (BuildConfig.DEBUG && ws.assignedCourses.isEmpty()) {
                                    Button(
                                        onClick = {
                                            teacherViewModel.loadWorkspace(
                                                profile = profile,
                                                forceRefresh = true,
                                                previewErpFacultyId = "NSU-FAC-001"
                                            )
                                        }
                                    ) {
                                        Text("Load Sample (NSU-FAC-001)")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(onClick = onNavigateToCourses, shape = MaterialTheme.shapes.medium, tonalElevation = 2.dp, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(ws.assignedCourses.size.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("Assigned Courses", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(onClick = onNavigateToCourses, shape = MaterialTheme.shapes.medium, tonalElevation = 2.dp, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(ws.totalEnrolledStudents.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            Text("Enrolled Students", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                Text("Quick Academic Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onNavigateToAttendance, modifier = Modifier.weight(1f)) { Text("Attendance") }
                    OutlinedButton(onClick = onNavigateToAssignments, modifier = Modifier.weight(1f)) { Text("Assignments") }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onNavigateToResults, modifier = Modifier.weight(1f)) { Text("Results") }
                    OutlinedButton(onClick = onNavigateToQuizzes, modifier = Modifier.weight(1f)) { Text("Quizzes") }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(onClick = onNavigateToAnnouncements, modifier = Modifier.fillMaxWidth()) { Text("Publish Announcement") }
            }

            item {
                Text("Today's Timetable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    if (ws.todaysTimetable.isEmpty()) {
                        Text("No classes scheduled today.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
                    } else {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ws.todaysTimetable.forEach { slot ->
                                Text("${slot.courseLabel} · ${slot.startTime}–${slot.endTime} · Room ${slot.room}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item {
                Text("Upcoming Assignment Deadlines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    if (ws.assignments.isEmpty()) {
                        Text("No active assignments for your courses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(14.dp))
                    } else {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ws.assignments.take(3).forEach { asg ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(asg.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text("${asg.courseLabel} · Due ${asg.dueDate.take(10)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    SourceIndicatorBadge(asg.source)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeacherCoursesScreen(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()
    LaunchedEffect(profile.uid) { teacherViewModel.loadWorkspace(profile) }
    val courses = state.workspace?.assignedCourses.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("My Assigned Courses", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Authorized courses & enrolled student rosters", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { teacherViewModel.loadWorkspace(profile, true) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }
        if (courses.isEmpty()) {
            item { InfoEmptyBox("No assigned courses", "Only courses assigned to you by your University Admin appear here.") }
        } else {
            items(courses, key = { it.courseId }) { course ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("${course.courseCode} · ${course.courseName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            SourceIndicatorBadge(course.source)
                        }
                        Text("${course.credits} Credits · Enrolled Students: ${course.enrolledStudents.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        if (course.enrolledStudents.isNotEmpty()) {
                            HorizontalDivider()
                            course.enrolledStudents.take(8).forEach { stu ->
                                Text("• ${stu.fullName} (${stu.studentId})", style = MaterialTheme.typography.bodySmall)
                            }
                            if (course.enrolledStudents.size > 8) {
                                Text("… +${course.enrolledStudents.size - 8} more enrolled students", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeacherAttendanceScreen(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(profile.uid) { teacherViewModel.loadWorkspace(profile) }
    LaunchedEffect(state.errorMessage, state.successMessage) {
        (state.errorMessage ?: state.successMessage)?.let { msg ->
            snackbar.showSnackbar(msg)
            teacherViewModel.clearMessages()
        }
    }

    val courses = state.workspace?.assignedCourses.orEmpty()
    var selectedCourseId by remember(courses) { mutableStateOf(courses.firstOrNull()?.courseId.orEmpty()) }
    var sessionDate by remember { mutableStateOf(LocalDate.now().toString()) }
    val statusMap = remember { mutableStateMapOf<String, String>() }

    val selectedCourse = courses.firstOrNull { it.courseId == selectedCourseId } ?: courses.firstOrNull()
    val enrolled = selectedCourse?.enrolledStudents.orEmpty()

    LaunchedEffect(selectedCourse?.courseId, enrolled.size) {
        enrolled.forEach { s -> statusMap.putIfAbsent(s.studentId, "PRESENT") }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, modifier = modifier) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Mark Course Attendance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
            if (courses.isEmpty()) {
                item { InfoEmptyBox("No assigned courses", "You can mark attendance once courses are assigned.") }
            } else {
                item {
                    Text("Select Course", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        courses.forEach { c ->
                            FilterChip(
                                selected = selectedCourse?.courseId == c.courseId,
                                onClick = { selectedCourseId = c.courseId },
                                label = { Text("${c.courseCode} · ${c.courseName}") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sessionDate,
                        onValueChange = { sessionDate = it },
                        label = { Text("Class Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (enrolled.isEmpty()) {
                    item { InfoEmptyBox("No enrolled students", "Enroll students in this course to mark attendance.") }
                } else {
                    items(enrolled, key = { it.studentId }) { stu ->
                        val curr = statusMap[stu.studentId] ?: "PRESENT"
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${stu.fullName} (${stu.studentId})", fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("PRESENT", "LATE", "ABSENT").forEach { option ->
                                        FilterChip(
                                            selected = curr == option,
                                            onClick = { statusMap[stu.studentId] = option },
                                            label = { Text(option) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                val cid = selectedCourse?.courseId ?: return@Button
                                val entries = enrolled.associate { it.studentId to (statusMap[it.studentId] ?: "PRESENT") }
                                teacherViewModel.markAttendance(profile, cid, sessionDate, entries)
                            },
                            enabled = !state.isSubmitting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (state.isSubmitting) "Saving…" else "Save Attendance")
                        }
                    }
                }
            }

            item { Text("Recent Attendance History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            val history = state.workspace?.attendanceHistory.orEmpty()
            if (history.isEmpty()) {
                item { InfoEmptyBox("No history yet", "Saved attendance sessions appear here.") }
            } else {
                items(history.take(20), key = { it.attendanceId }) { rec ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.studentId} · ${rec.courseLabel}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text("${rec.sessionDate} · ${rec.status}", style = MaterialTheme.typography.labelSmall)
                            }
                            SourceIndicatorBadge(rec.source)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeacherAssignmentsScreen(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(profile.uid) { teacherViewModel.loadWorkspace(profile) }
    LaunchedEffect(state.errorMessage, state.successMessage) {
        (state.errorMessage ?: state.successMessage)?.let { msg ->
            snackbar.showSnackbar(msg)
            teacherViewModel.clearMessages()
        }
    }

    val courses = state.workspace?.assignedCourses.orEmpty()
    var selectedCourseId by remember(courses) { mutableStateOf(courses.firstOrNull()?.courseId.orEmpty()) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(LocalDate.now().plusDays(7).toString()) }
    var maxMarks by remember { mutableStateOf("100") }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, modifier = modifier) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Assignment Management", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
            if (courses.isEmpty()) {
                item { InfoEmptyBox("No assigned courses", "Only assigned courses can receive published assignments.") }
            } else {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Create & Publish Assignment", fontWeight = FontWeight.Bold)
                            courses.forEach { c ->
                                FilterChip(
                                    selected = selectedCourseId == c.courseId,
                                    onClick = { selectedCourseId = c.courseId },
                                    label = { Text("${c.courseCode} · ${c.courseName}") }
                                )
                            }
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Assignment Title *") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Instructions") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Deadline (YYYY-MM-DD)") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = maxMarks, onValueChange = { maxMarks = it }, label = { Text("Max Marks") }, modifier = Modifier.weight(1f))
                            }
                            Button(
                                onClick = {
                                    teacherViewModel.publishAssignment(
                                        profile = profile,
                                        courseId = selectedCourseId.ifBlank { courses.first().courseId },
                                        title = title,
                                        description = description,
                                        dueDate = dueDate,
                                        maxMarks = maxMarks.toIntOrNull() ?: 100
                                    )
                                    title = ""
                                    description = ""
                                },
                                enabled = !state.isSubmitting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (state.isSubmitting) "Publishing…" else "Publish Assignment")
                            }
                        }
                    }
                }
            }
            item { Text("Existing Course Assignments", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            val list = state.workspace?.assignments.orEmpty()
            if (list.isEmpty()) {
                item { InfoEmptyBox("No assignments yet", "Published assignments appear here.") }
            } else {
                items(list, key = { it.assignmentId }) { asg ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(asg.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                SourceIndicatorBadge(asg.source)
                            }
                            Text("${asg.courseLabel} · Due ${asg.dueDate} · Max ${asg.maxMarks}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherResultsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(profile.uid) { teacherViewModel.loadWorkspace(profile) }
    LaunchedEffect(state.errorMessage, state.successMessage) {
        (state.errorMessage ?: state.successMessage)?.let { msg ->
            snackbar.showSnackbar(msg)
            teacherViewModel.clearMessages()
        }
    }

    val courses = state.workspace?.assignedCourses.orEmpty()
    var selectedCourseId by remember(courses) { mutableStateOf(courses.firstOrNull()?.courseId.orEmpty()) }
    var studentIdInput by remember { mutableStateOf("") }
    var examType by remember { mutableStateOf("MIDTERM") }
    var marksInput by remember { mutableStateOf("") }
    var maxMarksInput by remember { mutableStateOf("100") }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Results Management") }) },
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (courses.isNotEmpty()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Publish Student Assessment Marks", fontWeight = FontWeight.Bold)
                            courses.forEach { c ->
                                FilterChip(
                                    selected = selectedCourseId == c.courseId,
                                    onClick = { selectedCourseId = c.courseId },
                                    label = { Text("${c.courseCode} · ${c.courseName}") }
                                )
                            }
                            val activeCourse = courses.firstOrNull { it.courseId == selectedCourseId } ?: courses.first()
                            if (activeCourse.enrolledStudents.isNotEmpty() && studentIdInput.isBlank()) {
                                studentIdInput = activeCourse.enrolledStudents.first().studentId
                            }
                            OutlinedTextField(value = studentIdInput, onValueChange = { studentIdInput = it }, label = { Text("Student ID *") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = examType, onValueChange = { examType = it }, label = { Text("Assessment (MIDTERM/QUIZ/FINAL)") }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = marksInput, onValueChange = { marksInput = it }, label = { Text("Marks Obtained") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = maxMarksInput, onValueChange = { maxMarksInput = it }, label = { Text("Max Marks") }, modifier = Modifier.weight(1f))
                            }
                            Button(
                                onClick = {
                                    teacherViewModel.publishResult(
                                        profile = profile,
                                        courseId = activeCourse.courseId,
                                        studentId = studentIdInput,
                                        examType = examType,
                                        marksObtained = marksInput.toDoubleOrNull() ?: -1.0,
                                        maxMarks = maxMarksInput.toDoubleOrNull() ?: 100.0
                                    )
                                },
                                enabled = !state.isSubmitting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (state.isSubmitting) "Publishing…" else "Publish Result")
                            }
                        }
                    }
                }
            }
            item { Text("Published Results", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            val results = state.workspace?.results.orEmpty()
            items(results.take(25), key = { it.resultId }) { res ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${res.studentId} · ${res.courseLabel}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text("${res.examType}: ${res.marksObtained}/${res.maxMarks} (Grade ${res.grade})", style = MaterialTheme.typography.labelSmall)
                        }
                        SourceIndicatorBadge(res.source)
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherQuizzesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(profile.uid) { teacherViewModel.loadWorkspace(profile) }
    LaunchedEffect(state.errorMessage, state.successMessage) {
        (state.errorMessage ?: state.successMessage)?.let { msg ->
            snackbar.showSnackbar(msg)
            teacherViewModel.clearMessages()
        }
    }

    val courses = state.workspace?.assignedCourses.orEmpty()
    var selectedCourseId by remember(courses) { mutableStateOf(courses.firstOrNull()?.courseId.orEmpty()) }
    var quizTitle by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("20") }
    var qPrompt by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIdx by remember { mutableStateOf(0) }
    val draftQuestions = remember { mutableStateListOf<UniQuizQuestion>() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Course Quiz Management") }) },
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (courses.isNotEmpty()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Create Course Quiz", fontWeight = FontWeight.Bold)
                            courses.forEach { c ->
                                FilterChip(
                                    selected = selectedCourseId == c.courseId,
                                    onClick = { selectedCourseId = c.courseId },
                                    label = { Text("${c.courseCode} · ${c.courseName}") }
                                )
                            }
                            OutlinedTextField(value = quizTitle, onValueChange = { quizTitle = it }, label = { Text("Quiz Title *") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration (minutes)") }, modifier = Modifier.fillMaxWidth())
                            HorizontalDivider()
                            Text("Add Question (${draftQuestions.size} added)", style = MaterialTheme.typography.labelLarge)
                            OutlinedTextField(value = qPrompt, onValueChange = { qPrompt = it }, label = { Text("Question Prompt") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("A" to 0, "B" to 1, "C" to 2, "D" to 3).forEach { (lbl, idx) ->
                                    FilterChip(selected = correctIdx == idx, onClick = { correctIdx = idx }, label = { Text("Ans $lbl") })
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    if (qPrompt.isNotBlank() && optA.isNotBlank() && optB.isNotBlank()) {
                                        draftQuestions.add(
                                            UniQuizQuestion(
                                                question = qPrompt.trim(),
                                                options = listOf(optA, optB, optC.ifBlank { "None" }, optD.ifBlank { "All" }),
                                                correctOptionIndex = correctIdx,
                                                marks = 2
                                            )
                                        )
                                        qPrompt = ""; optA = ""; optB = ""; optC = ""; optD = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add Question to Quiz")
                            }
                            Button(
                                onClick = {
                                    teacherViewModel.createQuiz(
                                        profile = profile,
                                        courseId = selectedCourseId.ifBlank { courses.first().courseId },
                                        title = quizTitle,
                                        durationMinutes = duration.toIntOrNull() ?: 20,
                                        questions = draftQuestions.toList()
                                    )
                                    quizTitle = ""
                                    draftQuestions.clear()
                                },
                                enabled = !state.isSubmitting && draftQuestions.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (state.isSubmitting) "Publishing…" else "Publish Course Quiz")
                            }
                        }
                    }
                }
            }
            item { Text("Published Course Quizzes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            val quizzes = state.workspace?.quizzes.orEmpty()
            items(quizzes, key = { it.quizId }) { qz ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(qz.title, fontWeight = FontWeight.Bold)
                            Text("${qz.courseLabel} · ${qz.questions.size} questions · ${qz.totalMarks} marks · ${qz.durationMinutes} min", style = MaterialTheme.typography.bodySmall)
                        }
                        SourceIndicatorBadge(qz.source)
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherAnnouncementsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    teacherViewModel: TeacherAcademicViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by teacherViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(profile.uid) { teacherViewModel.loadWorkspace(profile) }
    LaunchedEffect(state.errorMessage, state.successMessage) {
        (state.errorMessage ?: state.successMessage)?.let { msg ->
            snackbar.showSnackbar(msg)
            teacherViewModel.clearMessages()
        }
    }

    val courses = state.workspace?.assignedCourses.orEmpty()
    var selectedCourseId by remember(courses) { mutableStateOf(courses.firstOrNull()?.courseId.orEmpty()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Course Announcements") }) },
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (courses.isNotEmpty()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Publish Course Notice", fontWeight = FontWeight.Bold)
                            courses.forEach { c ->
                                FilterChip(
                                    selected = selectedCourseId == c.courseId,
                                    onClick = { selectedCourseId = c.courseId },
                                    label = { Text("${c.courseCode} · ${c.courseName}") }
                                )
                            }
                            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline *") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Announcement Message *") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    teacherViewModel.publishAnnouncement(
                                        profile = profile,
                                        courseId = selectedCourseId.ifBlank { courses.first().courseId },
                                        title = title,
                                        body = body
                                    )
                                    title = ""; body = ""
                                },
                                enabled = !state.isSubmitting,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (state.isSubmitting) "Publishing…" else "Publish Notice")
                            }
                        }
                    }
                }
            }
            val notices = state.workspace?.announcements.orEmpty()
            items(notices, key = { it.announcementId }) { ann ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ann.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            SourceIndicatorBadge(ann.source)
                        }
                        Text(ann.body, style = MaterialTheme.typography.bodySmall)
                        Text("${ann.category} · ${ann.publishedAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@Composable
fun TeacherMoreScreen(
    onNavigateToResults: () -> Unit,
    onNavigateToQuizzes: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToErpConnection: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple("Results Management", Icons.Default.Grade, onNavigateToResults),
        Triple("Course Quizzes", Icons.Default.Quiz, onNavigateToQuizzes),
        Triple("Course Announcements", Icons.Default.Campaign, onNavigateToAnnouncements),
        Triple("Mock ERP Diagnostics", Icons.Default.CloudSync, onNavigateToErpConnection),
        Triple("Profile", Icons.Default.Person, onNavigateToProfile),
        Triple("Settings", Icons.Default.Settings, onNavigateToSettings)
    )
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            Text(
                text = "Faculty Tools",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(16.dp)
            )
        }
        items(items) { (title, icon, action) ->
            ListItem(
                headlineContent = { Text(title) },
                leadingContent = { Icon(icon, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { action() }
            )
            HorizontalDivider()
        }
    }
}
