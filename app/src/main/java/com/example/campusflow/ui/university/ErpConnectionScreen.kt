package com.example.campusflow.ui.university

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campusflow.data.preferences.ErpConnectionConfig
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.ErpConnectionStatus
import com.example.campusflow.viewmodel.ErpViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AVAILABLE_ERP_MODULES = listOf(
    "GET /health",
    "GET /api/v1/university",
    "GET /api/v1/departments",
    "GET /api/v1/semesters",
    "GET /api/v1/students",
    "GET /api/v1/faculty",
    "GET /api/v1/courses",
    "GET /api/v1/enrollments",
    "GET /api/v1/course-assignments",
    "GET /api/v1/attendance",
    "GET /api/v1/assignments",
    "GET /api/v1/results",
    "GET /api/v1/timetable",
    "GET /api/v1/announcements"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ErpConnectionScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSyncDashboard: () -> Unit = {},
    modifier: Modifier = Modifier,
    erpViewModel: ErpViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val config by erpViewModel.connectionConfig.collectAsState()
    val diag by erpViewModel.diagnosticState.collectAsState()

    var baseUrlInput by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
    var tokenInput by remember(config.bearerToken) { mutableStateOf(config.bearerToken) }
    var sampleStudentId by remember { mutableStateOf("NSU-STU-001") }

    LaunchedEffect(Unit) {
        if (diag.status == ErpConnectionStatus.IDLE) {
            erpViewModel.testConnection()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mock ERP API Connection") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { erpViewModel.testConnection() },
                        enabled = !diag.isLoading
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh API")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Connection Status Card
            item {
                val (statusLabel, containerColor, contentColor, icon) = when (diag.status) {
                    ErpConnectionStatus.CONNECTED -> Quad(
                        "Connected (${diag.universityInfo?.universityName ?: "ERP Server"})",
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                        Icons.Default.CheckCircle
                    )
                    ErpConnectionStatus.UNAUTHORIZED -> Quad(
                        "Unauthorized (401) — Invalid or Missing Token",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                        Icons.Default.Security
                    )
                    ErpConnectionStatus.ERROR -> Quad(
                        "Connection Error",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                        Icons.Default.CloudOff
                    )
                    ErpConnectionStatus.TESTING -> Quad(
                        "Testing Connection…",
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        Icons.Default.Link
                    )
                    ErpConnectionStatus.IDLE -> Quad(
                        "Not Tested Yet",
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        Icons.Default.Link
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = containerColor)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = contentColor)
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                        }
                        Text(
                            text = "Configured URL: ${config.baseUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor
                        )
                        val lastReqText = if (config.lastSuccessfulSyncMillis > 0L) {
                            val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
                            "${config.lastSuccessfulEndpoint} at ${fmt.format(Date(config.lastSuccessfulSyncMillis))}"
                        } else {
                            "No successful request recorded yet"
                        }
                        Text(
                            text = "Last successful request: $lastReqText",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor
                        )
                        diag.statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = contentColor
                            )
                        }
                        diag.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor
                            )
                        }
                    }
                }
            }

            // Endpoint & Dev Bearer Token Configuration
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "API Endpoint Configuration (Dev Only)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = { baseUrlInput = it },
                            label = { Text("Mock ERP Base URL") },
                            placeholder = { Text(ErpConnectionConfig.DEFAULT_EMULATOR_BASE_URL) },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { baseUrlInput = ErpConnectionConfig.DEFAULT_EMULATOR_BASE_URL },
                                label = { Text("Emulator (10.0.2.2:8000)") }
                            )
                            AssistChip(
                                onClick = { baseUrlInput = ErpConnectionConfig.DEFAULT_LOCALHOST_BASE_URL },
                                label = { Text("ADB USB (127.0.0.1:8000)") }
                            )
                            AssistChip(
                                onClick = { baseUrlInput = "http://192.168.1.11:8000/" },
                                label = { Text("Wi-Fi LAN (192.168.1.11)") }
                            )
                        }
                        Text(
                            text = "Note: Android Emulator uses 10.0.2.2:8000. Physical phones require your PC Wi-Fi IP (same Wi-Fi) or ADB reverse over USB.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("Mock Bearer Token (Dev Testing)") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { erpViewModel.saveSettingsAndTest(baseUrlInput, tokenInput) },
                                enabled = !diag.isLoading,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (diag.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("Test Connection")
                            }
                            OutlinedButton(
                                onClick = { erpViewModel.testConnection() },
                                enabled = !diag.isLoading
                            ) {
                                Text("Refresh")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                tokenInput = "invalid-token-test"
                                erpViewModel.saveSettingsAndTest(baseUrlInput, "invalid-token-test")
                            },
                            enabled = !diag.isLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Test Unauthorized (401) Error Handling")
                        }
                        Button(
                            onClick = onNavigateToSyncDashboard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open ERP Synchronization Console")
                        }
                    }
                }
            }

            // Live Entity Counts
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Fetched University Summary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val counts = diag.universityInfo?.counts
                        if (counts == null && !diag.isLoading) {
                            Text(
                                text = "Run Test Connection to fetch live counts from the FastAPI server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (counts != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CountTile("Students", counts.students.toString(), Modifier.weight(1f))
                                CountTile("Teachers", counts.faculty.toString(), Modifier.weight(1f))
                                CountTile("Courses", counts.courses.toString(), Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CountTile("Depts", counts.departments.toString(), Modifier.weight(1f))
                                CountTile("Semesters", counts.semesters.toString(), Modifier.weight(1f))
                                CountTile("Enrollments", counts.enrollments.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Live Student Feed Inspector
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Inspect Live Student ERP Record",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = sampleStudentId,
                                onValueChange = { sampleStudentId = it },
                                label = { Text("ERP Student ID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { erpViewModel.inspectSampleStudent(sampleStudentId) },
                                enabled = !diag.isLoading
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Inspect")
                            }
                        }
                        diag.previewStudentFeed?.let { preview ->
                            HorizontalDivider()
                            if (preview.student == null) {
                                Text(
                                    text = "No matching student record in mock ERP.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text(
                                    text = "${preview.student.fullName} · ${preview.student.program} (Sem ${preview.student.semesterNumber})",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Courses: ${preview.enrolledCourses.size} · Attendance: ${preview.attendancePercentage}% · Assignments: ${preview.assignments.size} · Results Avg: ${preview.resultsAveragePercentage}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Available Endpoints List
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Available ERP API Modules",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AVAILABLE_ERP_MODULES.forEach { mod ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = mod,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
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
private fun CountTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
