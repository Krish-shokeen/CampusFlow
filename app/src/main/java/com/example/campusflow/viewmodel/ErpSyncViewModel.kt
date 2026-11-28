package com.example.campusflow.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campusflow.data.repository.ErpRepository
import com.example.campusflow.data.repository.ErpSyncRepository
import com.example.campusflow.data.sync.SyncConflictRecord
import com.example.campusflow.data.sync.SyncLogEntry
import com.example.campusflow.data.sync.SyncModule
import com.example.campusflow.data.sync.SyncModuleProgress
import com.example.campusflow.data.sync.SyncRunStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ErpSyncUiState(
    val connectionConnected: Boolean = false,
    val connectionSummary: String = "Not tested",
    val targetUniversityId: String = "",
    val targetUniversityName: String = "",
    val overallStatus: SyncRunStatus = SyncRunStatus.IDLE,
    val isSyncing: Boolean = false,
    val isTestingConnection: Boolean = false,
    val activeModuleLabel: String? = null,
    val lastAttemptedMillis: Long = 0L,
    val lastSuccessfulMillis: Long = 0L,
    val totalImported: Int = 0,
    val totalUpdated: Int = 0,
    val totalSkipped: Int = 0,
    val totalConflicts: Int = 0,
    val totalFailed: Int = 0,
    val moduleProgress: Map<SyncModule, SyncModuleProgress> = emptyMap(),
    val syncHistory: List<SyncLogEntry> = emptyList(),
    val conflicts: List<SyncConflictRecord> = emptyList(),
    val errorMessage: String? = null
)

class ErpSyncViewModel(
    private val erpRepository: ErpRepository,
    private val erpSyncRepository: ErpSyncRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ErpSyncUiState())
    val uiState: StateFlow<ErpSyncUiState> = _uiState.asStateFlow()

    fun testErpConnection() {
        if (_uiState.value.isTestingConnection) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isTestingConnection = true,
                errorMessage = null
            )
            erpRepository.testConnectionAndDiagnostics().fold(
                onSuccess = { diag ->
                    val uniId = diag.universityInfo.universityId
                    _uiState.value = _uiState.value.copy(
                        isTestingConnection = false,
                        connectionConnected = true,
                        connectionSummary = "Connected · ${diag.universityInfo.universityName} (${diag.universityInfo.sourceSystem})",
                        targetUniversityId = uniId,
                        targetUniversityName = diag.universityInfo.universityName
                    )
                    refreshHistoryAndConflicts(uniId)
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isTestingConnection = false,
                        connectionConnected = false,
                        connectionSummary = "Disconnected",
                        errorMessage = error.message ?: "Unable to connect to Mock ERP API."
                    )
                }
            )
        }
    }

    fun syncAll(universityIdOverride: String? = null) {
        if (_uiState.value.isSyncing) return
        val started = System.currentTimeMillis()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                overallStatus = SyncRunStatus.RUNNING,
                activeModuleLabel = "All Modules",
                lastAttemptedMillis = started,
                errorMessage = null
            )

            val uniId = universityIdOverride?.takeIf { it.isNotBlank() }
                ?: _uiState.value.targetUniversityId.takeIf { it.isNotBlank() }

            erpSyncRepository.syncAllModules(uniId).fold(
                onSuccess = { res ->
                    val nextMap = _uiState.value.moduleProgress.toMutableMap()
                    res.moduleResults.forEach { modRes ->
                        nextMap[modRes.progress.module] = modRes.progress
                    }
                    val resolvedUniId = res.moduleResults.firstOrNull {
                        it.logEntry.universityId.isNotBlank()
                    }?.logEntry?.universityId ?: uniId.orEmpty()

                    val succeeded = res.overallStatus == SyncRunStatus.SUCCESS
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        activeModuleLabel = null,
                        overallStatus = res.overallStatus,
                        targetUniversityId = resolvedUniId,
                        lastSuccessfulMillis = if (succeeded) System.currentTimeMillis() else _uiState.value.lastSuccessfulMillis,
                        totalImported = res.totalImported,
                        totalUpdated = res.totalUpdated,
                        totalSkipped = res.totalSkipped,
                        totalConflicts = res.totalConflicts,
                        totalFailed = res.totalFailed,
                        moduleProgress = nextMap,
                        errorMessage = res.errorSummary
                    )
                    if (resolvedUniId.isNotBlank()) {
                        refreshHistoryAndConflicts(resolvedUniId)
                    }
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        activeModuleLabel = null,
                        overallStatus = SyncRunStatus.FAILED,
                        errorMessage = err.message ?: "Synchronization failed."
                    )
                }
            )
        }
    }

    fun syncModule(module: SyncModule, universityIdOverride: String? = null) {
        if (_uiState.value.isSyncing) return
        val started = System.currentTimeMillis()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                overallStatus = SyncRunStatus.RUNNING,
                activeModuleLabel = module.displayName,
                lastAttemptedMillis = started,
                errorMessage = null
            )
            val uniId = universityIdOverride?.takeIf { it.isNotBlank() }
                ?: _uiState.value.targetUniversityId.takeIf { it.isNotBlank() }

            erpSyncRepository.syncSingleModule(module, uniId).fold(
                onSuccess = { res ->
                    val nextMap = _uiState.value.moduleProgress.toMutableMap()
                    nextMap[module] = res.progress
                    val resolvedUniId = res.logEntry.universityId.ifBlank { uniId.orEmpty() }
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        activeModuleLabel = null,
                        overallStatus = res.progress.status,
                        targetUniversityId = resolvedUniId,
                        lastSuccessfulMillis = if (res.progress.status == SyncRunStatus.SUCCESS) {
                            System.currentTimeMillis()
                        } else {
                            _uiState.value.lastSuccessfulMillis
                        },
                        totalImported = res.progress.importedCount,
                        totalUpdated = res.progress.updatedCount,
                        totalSkipped = res.progress.skippedCount,
                        totalConflicts = res.progress.conflictCount,
                        totalFailed = res.progress.failedCount,
                        moduleProgress = nextMap,
                        errorMessage = res.progress.errorMessage
                    )
                    if (resolvedUniId.isNotBlank()) {
                        refreshHistoryAndConflicts(resolvedUniId)
                    }
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        activeModuleLabel = null,
                        overallStatus = SyncRunStatus.FAILED,
                        errorMessage = err.message ?: "Module sync failed."
                    )
                }
            )
        }
    }

    fun refreshHistoryAndConflicts(universityId: String) {
        viewModelScope.launch {
            val logs = erpSyncRepository.fetchSyncHistory(universityId).getOrDefault(emptyList())
            val conflicts = erpSyncRepository.fetchSyncConflicts(universityId).getOrDefault(emptyList())
            _uiState.value = _uiState.value.copy(
                syncHistory = logs,
                conflicts = conflicts
            )
        }
    }
}
