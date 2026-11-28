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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.campusflow.BuildConfig
import com.example.campusflow.data.sync.SyncSource
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.ProfileViewModel
import com.example.campusflow.viewmodel.UniversityStudentViewModel

@Composable
fun SourceIndicatorBadge(source: SyncSource, modifier: Modifier = Modifier) {
    val isExternal = source == SyncSource.EXTERNAL
    Surface(
        color = if (isExternal) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Text(
            text = if (isExternal) "EXTERNAL ERP" else "CAMPUSFLOW",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isExternal) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun StudentUniversityHomeScreen(
    onNavigateToCourses: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToAssignments: () -> Unit,
    onNavigateToResults: () -> Unit,
    onNavigateToTimetable: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToPersonalTasks: () -> Unit,
    onNavigateToPersonalNotes: () -> Unit,
    onNavigateToPersonalPlanner: () -> Unit,
    onNavigateToPersonalQuiz: () -> Unit,
    onNavigateToErpConnection: () -> Unit = {},
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()

    LaunchedEffect(profile.uid, profile.universityId) {
        if (profile.uid.isNotBlank()) {
            studentViewModel.loadWorkspace(profile)
        }
    }

    val ws = uiState.workspace

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Welcome Header with Logo, University Name, Student ID, Dept, Semester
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                val logoUrl = ws?.universityLogoUrl.orEmpty()
                                if (logoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = logoUrl,
                                        contentDescription = "University Logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = ws?.universityName ?: profile.universityName ?: "University Portal",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                            }
                            IconButton(
                                onClick = { studentViewModel.loadWorkspace(profile, forceRefresh = true) },
                                enabled = !uiState.isLoading
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                            }
                        }

                        Text(
                            text = "Welcome, ${profile.fullName.ifBlank { "Student" }}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "ID: ${ws?.studentIdLabel ?: profile.displayInstitutionalId ?: "—"} · " +
                                "${ws?.departmentName ?: profile.departmentId ?: "Department"} · " +
                                (ws?.semesterLabel ?: profile.semester?.let { "Sem $it" } ?: "Current Term"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        if (uiState.isLoading && ws == null) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Loading university dashboard…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else if (uiState.errorMessage != null && ws == null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = uiState.errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = { studentViewModel.loadWorkspace(profile, forceRefresh = true) }) {
                            Text("Retry")
                        }
                    }
                }
            }
        }

        if (ws != null) {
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
                            if (BuildConfig.DEBUG) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onNavigateToErpConnection) {
                                        Text("Configure ERP URL")
                                    }
                                    if (ws.courses.isEmpty()) {
                                        Button(
                                            onClick = {
                                                studentViewModel.loadWorkspace(
                                                    profile = profile,
                                                    forceRefresh = true,
                                                    previewErpStudentId = "NSU-STU-001"
                                                )
                                            }
                                        ) {
                                            Text("Load Sample (NSU-STU-001)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Academic Summary KPI Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBox(
                        label = "Courses",
                        value = ws.courses.size.toString(),
                        onClick = onNavigateToCourses,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "Attendance",
                        value = "${ws.overallAttendancePercentage}%",
                        onClick = onNavigateToAttendance,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        label = "Results Avg",
                        value = "${ws.overallAveragePercentage}%",
                        onClick = onNavigateToResults,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Today's Timetable
            item {
                SectionHeaderWithLink("Today's Timetable", "Full Schedule", onNavigateToTimetable)
                Spacer(modifier = Modifier.height(6.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    if (ws.todaysTimetable.isEmpty()) {
                        Text(
                            text = "No scheduled classes today.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ws.todaysTimetable.take(4).forEach { slot ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(slot.courseLabel, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${slot.startTime}–${slot.endTime} · Room ${slot.room}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    SourceIndicatorBadge(slot.source)
                                }
                            }
                        }
                    }
                }
            }

            // Upcoming Assignments
            item {
                SectionHeaderWithLink("Upcoming Assignments", "View All", onNavigateToAssignments)
                Spacer(modifier = Modifier.height(6.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    if (ws.assignments.isEmpty()) {
                        Text(
                            text = "No university assignments posted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ws.assignments.take(3).forEach { asg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(asg.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${asg.courseLabel} · Due: ${asg.dueDate.take(10)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (asg.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    SourceIndicatorBadge(asg.source)
                                }
                            }
                        }
                    }
                }
            }

            // Recent Results
            item {
                SectionHeaderWithLink("Recent Results", "View All", onNavigateToResults)
                Spacer(modifier = Modifier.height(6.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    if (ws.results.isEmpty()) {
                        Text(
                            text = "No examination results published yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ws.results.take(3).forEach { res ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(res.courseLabel, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${res.examType}: ${res.marksObtained}/${res.maxMarks}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Grade ${res.grade}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Latest Announcements & Resources Shortcut
            item {
                SectionHeaderWithLink("Latest Announcements", "All Notices", onNavigateToAnnouncements)
                Spacer(modifier = Modifier.height(6.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    if (ws.announcements.isEmpty()) {
                        Text(
                            text = "No announcements posted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    } else {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ws.announcements.take(2).forEach { ann ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(ann.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        SourceIndicatorBadge(ann.source)
                                    }
                                    Text(ann.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onNavigateToResources) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browse Academic Resources (${ws.resources.size})")
                }
            }
        }

        // Personal Study Tools (Always Preserved for Students)
        item {
            Text(
                text = "My Personal Study Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallToolTile("Tasks", Icons.AutoMirrored.Filled.List, onNavigateToPersonalTasks, Modifier.weight(1f))
                SmallToolTile("Notes", Icons.AutoMirrored.Filled.EventNote, onNavigateToPersonalNotes, Modifier.weight(1f))
                SmallToolTile("Planner", Icons.Default.Timer, onNavigateToPersonalPlanner, Modifier.weight(1f))
                SmallToolTile("Quiz", Icons.Default.Quiz, onNavigateToPersonalQuiz, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun StudentCoursesScreen(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val courses = uiState.workspace?.courses.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("My Courses", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Enrolled courses & assigned teachers (Read-Only)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { studentViewModel.loadWorkspace(profile, true) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }
        if (uiState.isLoading && courses.isEmpty()) {
            item { CircularProgressIndicator() }
        } else if (courses.isEmpty()) {
            item { InfoEmptyBox("No enrolled courses", "Your official university course enrollments will appear here.") }
        } else {
            items(courses, key = { it.courseId }) { course ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${course.courseCode} · ${course.courseName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            SourceIndicatorBadge(course.source)
                        }
                        Text(
                            text = "${course.departmentName.ifBlank { course.departmentId }} · ${course.semesterLabel} · Section ${course.section} · ${course.credits} Credits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (course.description.isNotBlank()) {
                            Text(course.description, style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                        Text("Course Teachers", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        if (course.assignedTeachers.isEmpty()) {
                            Text("Pending faculty assignment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            course.assignedTeachers.forEach { t ->
                                Text(
                                    text = "• ${t.fullName} (${t.designation})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentAttendanceScreen(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val ws = uiState.workspace

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Official Attendance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Official institution attendance is read-only", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { studentViewModel.loadWorkspace(profile, true) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }
        if (ws != null) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Overall Attendance: ${ws.overallAttendancePercentage}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        LinearProgressIndicator(
                            progress = { (ws.overallAttendancePercentage.toFloat() / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Present: ${ws.presentCount} · Late: ${ws.lateCount} · Absent: ${ws.absentCount} · Total: ${ws.totalClasses}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (ws.subjectAttendance.isNotEmpty()) {
                item { Text("Subject-Wise Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(ws.subjectAttendance, key = { it.courseId }) { sub ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sub.courseLabel, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("${sub.percentage}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = "Present ${sub.presentCount + sub.lateCount} / ${sub.totalClasses} classes (Absent ${sub.absentCount})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Text("Attendance History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            if (ws.attendanceRecords.isEmpty()) {
                item { InfoEmptyBox("No attendance history", "Recorded classes from teachers or ERP appear here.") }
            } else {
                items(ws.attendanceRecords, key = { it.attendanceId }) { rec ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.courseLabel, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text("${rec.sessionDate} · ${rec.markedByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = rec.status,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rec.status == "ABSENT") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                                SourceIndicatorBadge(rec.source)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentAssignmentsScreen(
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val assignments = uiState.workspace?.assignments.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("University Assignments", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Course deadlines issued by faculty & ERP", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { studentViewModel.loadWorkspace(profile, true) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }
        if (assignments.isEmpty()) {
            item { InfoEmptyBox("No assignments", "No active university assignments for your courses.") }
        } else {
            items(assignments, key = { it.assignmentId }) { asg ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(asg.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            SourceIndicatorBadge(asg.source)
                        }
                        Text("${asg.courseLabel} · Teacher: ${asg.teacherName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        if (asg.description.isNotBlank()) {
                            Text(asg.description, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Due: ${asg.dueDate} · Max ${asg.maxMarks} marks" + if (asg.isOverdue) " (OVERDUE)" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (asg.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (asg.isOverdue) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        if (asg.attachmentUrl.isNotBlank()) {
                            TextButton(onClick = { runCatching { uriHandler.openUri(asg.attachmentUrl) } }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open Attachment")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentResultsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val ws = uiState.workspace

    Scaffold(
        topBar = { TopAppBar(title = { Text("Examination Results") }) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (ws != null) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Overall Performance: ${ws.overallAveragePercentage}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("${ws.results.size} official examination grades recorded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (ws.results.isEmpty()) {
                    item { InfoEmptyBox("No results yet", "Published examination marks appear here.") }
                } else {
                    items(ws.results, key = { it.resultId }) { res ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(res.courseLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text("${res.examType} · ${res.semesterLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Marks: ${res.marksObtained} / ${res.maxMarks} (${res.percentage}%)", style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Grade ${res.grade}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    SourceIndicatorBadge(res.source)
                                }
                            }
                        }
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentTimetableScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val slots = uiState.workspace?.timetable.orEmpty()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Weekly Timetable") }) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (slots.isEmpty()) {
                item { InfoEmptyBox("No timetable", "Weekly class schedule appears here once published.") }
            } else {
                items(slots, key = { it.slotId }) { slot ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${slot.dayOfWeek} · ${slot.startTime}–${slot.endTime}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(slot.courseLabel, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text("Room ${slot.room} · Section ${slot.section} · ${slot.teacherName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SourceIndicatorBadge(slot.source)
                        }
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentAnnouncementsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val notices = uiState.workspace?.announcements.orEmpty()

    Scaffold(
        topBar = { TopAppBar(title = { Text("University Announcements") }) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (notices.isEmpty()) {
                item { InfoEmptyBox("No announcements", "University, department, and course notices appear here.") }
            } else {
                items(notices, key = { it.announcementId }) { ann ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(ann.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                SourceIndicatorBadge(ann.source)
                            }
                            Text(
                                text = listOfNotNull(ann.category, ann.courseLabel, ann.publishedAt.takeIf { it.isNotBlank() }).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(ann.body, style = MaterialTheme.typography.bodySmall)
                            if (ann.attachmentUrl.isNotBlank()) {
                                TextButton(onClick = { runCatching { uriHandler.openUri(ann.attachmentUrl) } }) {
                                    Text("Open Link")
                                }
                            }
                        }
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentResourcesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studentViewModel: UniversityStudentViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val uiState by studentViewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(profile.uid) { studentViewModel.loadWorkspace(profile) }
    val resources = uiState.workspace?.resources.orEmpty()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Academic Resources") }) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (resources.isEmpty()) {
                item { InfoEmptyBox("No resources published", "University PDFs, study materials, and links appear here.") }
            } else {
                items(resources, key = { it.resourceId }) { res ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(res.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                SourceIndicatorBadge(res.source)
                            }
                            Text(res.resourceType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            if (res.description.isNotBlank()) Text(res.description, style = MaterialTheme.typography.bodySmall)
                            if (res.fileUrl.isNotBlank()) {
                                TextButton(onClick = { runCatching { uriHandler.openUri(res.fileUrl) } }) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open Document / Link")
                                }
                            }
                        }
                    }
                }
            }
            item { TextButton(onClick = onNavigateBack) { Text("Back") } }
        }
    }
}

@Composable
fun StudentMoreScreen(
    onNavigateToResults: () -> Unit,
    onNavigateToTimetable: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToErpConnection: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val academicItems = listOf(
        Triple("Examination Results", Icons.Default.Grade, onNavigateToResults),
        Triple("Weekly Timetable", Icons.Default.Schedule, onNavigateToTimetable),
        Triple("Announcements", Icons.Default.Campaign, onNavigateToAnnouncements),
        Triple("Academic Resources", Icons.Default.Description, onNavigateToResources)
    )
    val personalItems = buildList {
        add(Triple("Personal Tasks", Icons.AutoMirrored.Filled.List, onNavigateToTasks))
        add(Triple("Personal Notes", Icons.AutoMirrored.Filled.EventNote, onNavigateToNotes))
        add(Triple("Study Planner", Icons.Default.Timer, onNavigateToPlanner))
        add(Triple("Personal Quizzes", Icons.Default.Quiz, onNavigateToQuiz))
        if (BuildConfig.DEBUG) {
            add(Triple("Mock ERP Diagnostics & Sync", Icons.Default.Refresh, onNavigateToErpConnection))
        }
        add(Triple("Profile", Icons.Default.Person, onNavigateToProfile))
        add(Triple("Settings", Icons.Default.Settings, onNavigateToSettings))
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            Text(
                text = "Academic & Personal Modules",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(16.dp)
            )
        }
        items(academicItems) { (title, icon, action) ->
            ListItem(
                headlineContent = { Text(title) },
                leadingContent = { Icon(icon, contentDescription = null) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                modifier = Modifier.clickable { action() }
            )
            HorizontalDivider()
        }
        item {
            Text(
                text = "Personal Tools & Account",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        items(personalItems) { (title, icon, action) ->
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

@Composable
private fun MetricBox(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SmallToolTile(title: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, tonalElevation = 1.dp, modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SectionHeaderWithLink(title: String, linkLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        TextButton(onClick = onClick) { Text(linkLabel) }
    }
}

@Composable
internal fun InfoEmptyBox(title: String, subtitle: String) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
