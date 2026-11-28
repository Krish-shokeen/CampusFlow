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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campusflow.data.sync.SyncModule
import com.example.campusflow.data.sync.SyncRunStatus
import com.example.campusflow.viewmodel.AppViewModelProvider
import com.example.campusflow.viewmodel.ErpSyncViewModel
import com.example.campusflow.viewmodel.ProfileViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SYNC_ACTION_MODULES = listOf(
    SyncModule.STUDENTS,
    SyncModule.FACULTY,
    SyncModule.COURSES,
    SyncModule.ATTENDANCE,
    SyncModule.ASSIGNMENTS,
    SyncModule.RESULTS,
    SyncModule.TIMETABLE,
    SyncModule.ANNOUNCEMENTS,
    SyncModule.DEPARTMENTS,
    SyncModule.ENROLLMENTS,
    SyncModule.COURSE_ASSIGNMENTS
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ErpSyncDashboardScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    syncViewModel: ErpSyncViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by profileViewModel.userProfile.collectAsState()
    val state by syncViewModel.uiState.collectAsState()

    val targetUniId = profile.universityId ?: state.targetUniversityId

    LaunchedEffect(targetUniId) {
        syncViewModel.testErpConnection()
        if (targetUniId.isNotBlank()) {
            syncViewModel.refreshHistoryAndConflicts(targetUniId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ERP Synchronization Console") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            // Connection & Overall Status Card
            item {
                val isError = state.overallStatus == SyncRunStatus.FAILED || state.errorMessage != null
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else if (state.connectionConnected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (state.connectionConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null
                            )
                            Text(
                                text = "ERP Status: ${state.connectionSummary}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Sync Status: ${state.overallStatus.name}" +
                                (state.activeModuleLabel?.let { " ($it)" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Last Attempted: ${formatMillis(state.lastAttemptedMillis)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Last Successful: ${formatMillis(state.lastSuccessfulMillis)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        state.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Metrics Summary
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Latest Run Counters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncStatTile("Imported", state.totalImported, Modifier.weight(1f))
                            SyncStatTile("Updated", state.totalUpdated, Modifier.weight(1f))
                            SyncStatTile("Skipped", state.totalSkipped, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncStatTile("Conflicts", state.totalConflicts, Modifier.weight(1f))
                            SyncStatTile("Failed", state.totalFailed, Modifier.weight(1f))
                        }
                    }
                }
            }

            // Primary Controls
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Synchronization Controls",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { syncViewModel.testErpConnection() },
                                enabled = !state.isTestingConnection && !state.isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Test ERP")
                            }
                            Button(
                                onClick = { syncViewModel.syncAll(profile.universityId) },
                                enabled = !state.isSyncing,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                } else {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(if (state.isSyncing) "Syncing…" else "Sync All")
                            }
                        }

                        HorizontalDivider()
                        Text(
                            text = "Individual Modules",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SYNC_ACTION_MODULES.forEach { mod ->
                                OutlinedButton(
                                    onClick = { syncViewModel.syncModule(mod, profile.universityId) },
                                    enabled = !state.isSyncing
                                ) {
                                    Text("Sync ${mod.displayName}")
                                }
                            }
                        }
                    }
                }
            }

            // Per-Module Progress Breakdown
            if (state.moduleProgress.isNotEmpty()) {
                item {
                    Text(
                        text = "Per-Module Synchronization Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(state.moduleProgress.values.toList(), key = { it.module.name }) { prog ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = prog.module.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = prog.status.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (prog.status == SyncRunStatus.SUCCESS) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                            Text(
                                text = "Imported ${prog.importedCount} · Updated ${prog.updatedCount} · Skipped ${prog.skippedCount} · Conflicts ${prog.conflictCount} · Failed ${prog.failedCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            prog.errorMessage?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Conflicts Section
            if (state.conflicts.isNotEmpty()) {
                item {
                    Text(
                        text = "Source Ownership Conflicts (${state.conflicts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(state.conflicts.take(15), key = { it.conflictId }) { conflict ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${conflict.module} · ${conflict.externalRecordId}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(conflict.reason, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Synchronization History
            item {
                Text(
                    text = "Synchronization History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (state.syncHistory.isEmpty()) {
                item {
                    Text(
                        text = "No Firestore sync history entries recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.syncHistory, key = { it.syncId }) { log ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${log.module} · ${log.sourceSystem}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = log.status.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Imported ${log.importedCount} · Updated ${log.updatedCount} · Skipped ${log.skippedCount} · Conflicts ${log.conflictCount} · Failed ${log.failedCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${log.syncId} · ${formatMillis(log.startedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            log.errorDetails?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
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
private fun SyncStatTile(label: String, count: Int, modifier: Modifier = Modifier) {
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
                text = count.toString(),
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

private fun formatMillis(ms: Long): String {
    if (ms <= 0L) return "Never"
    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
    return fmt.format(Date(ms))
}
