package com.example.campusflow.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campusflow.data.preferences.ErpConnectionConfig
import com.example.campusflow.data.remote.erp.ErpCourseDto
import com.example.campusflow.data.remote.erp.ErpDepartmentDto
import com.example.campusflow.data.remote.erp.ErpFacultyDto
import com.example.campusflow.data.remote.erp.ErpSemesterDto
import com.example.campusflow.data.remote.erp.ErpStudentDto
import com.example.campusflow.data.remote.erp.ErpUnauthorizedException
import com.example.campusflow.data.remote.erp.ErpUniversityInfoResponse
import com.example.campusflow.data.repository.ErpRepository
import com.example.campusflow.data.repository.StudentErpAcademicFeed
import com.example.campusflow.data.repository.TeacherErpAcademicFeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ErpConnectionStatus {
    IDLE,
    TESTING,
    CONNECTED,
    UNAUTHORIZED,
    ERROR
}

data class ErpDiagnosticUiState(
    val status: ErpConnectionStatus = ErpConnectionStatus.IDLE,
    val isLoading: Boolean = false,
    val universityInfo: ErpUniversityInfoResponse? = null,
    val departments: List<ErpDepartmentDto> = emptyList(),
    val semesters: List<ErpSemesterDto> = emptyList(),
    val students: List<ErpStudentDto> = emptyList(),
    val faculty: List<ErpFacultyDto> = emptyList(),
    val courses: List<ErpCourseDto> = emptyList(),
    val previewStudentFeed: StudentErpAcademicFeed? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

data class StudentErpUiState(
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val feed: StudentErpAcademicFeed? = null,
    val errorMessage: String? = null
)

data class TeacherErpUiState(
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val feed: TeacherErpAcademicFeed? = null,
    val errorMessage: String? = null
)

class ErpViewModel(
    private val erpRepository: ErpRepository
) : ViewModel() {

    val connectionConfig: StateFlow<ErpConnectionConfig> = erpRepository.configFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ErpConnectionConfig())

    private val _diagnosticState = MutableStateFlow(ErpDiagnosticUiState())
    val diagnosticState: StateFlow<ErpDiagnosticUiState> = _diagnosticState.asStateFlow()

    private val _studentState = MutableStateFlow(StudentErpUiState())
    val studentState: StateFlow<StudentErpUiState> = _studentState.asStateFlow()

    private val _teacherState = MutableStateFlow(TeacherErpUiState())
    val teacherState: StateFlow<TeacherErpUiState> = _teacherState.asStateFlow()

    fun saveSettingsAndTest(baseUrl: String, bearerToken: String) {
        viewModelScope.launch {
            erpRepository.saveConnectionSettings(baseUrl, bearerToken)
            testConnection()
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            _diagnosticState.value = _diagnosticState.value.copy(
                status = ErpConnectionStatus.TESTING,
                isLoading = true,
                errorMessage = null,
                statusMessage = null
            )
            erpRepository.testConnectionAndDiagnostics().fold(
                onSuccess = { diag ->
                    _diagnosticState.value = _diagnosticState.value.copy(
                        status = ErpConnectionStatus.CONNECTED,
                        isLoading = false,
                        universityInfo = diag.universityInfo,
                        departments = diag.departments,
                        semesters = diag.semesters,
                        students = diag.studentsPreview,
                        faculty = diag.facultyPreview,
                        courses = diag.coursesPreview,
                        statusMessage = "Connected to ${diag.universityInfo.universityName} (${diag.universityInfo.sourceSystem}).",
                        errorMessage = null
                    )
                },
                onFailure = { error ->
                    val nextStatus = if (error is ErpUnauthorizedException) {
                        ErpConnectionStatus.UNAUTHORIZED
                    } else {
                        ErpConnectionStatus.ERROR
                    }
                    _diagnosticState.value = _diagnosticState.value.copy(
                        status = nextStatus,
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to connect to Mock ERP API.",
                        statusMessage = null
                    )
                }
            )
        }
    }

    fun inspectSampleStudent(studentId: String) {
        viewModelScope.launch {
            _diagnosticState.value = _diagnosticState.value.copy(
                isLoading = true,
                errorMessage = null
            )
            erpRepository.fetchStudentAcademicFeed(studentId, null).fold(
                onSuccess = { feed ->
                    _diagnosticState.value = _diagnosticState.value.copy(
                        status = ErpConnectionStatus.CONNECTED,
                        isLoading = false,
                        previewStudentFeed = feed,
                        statusMessage = if (feed.student != null) {
                            "Loaded ERP records for ${feed.student.fullName} (${feed.student.studentId})."
                        } else {
                            "No student found matching '$studentId'."
                        }
                    )
                },
                onFailure = { error ->
                    val nextStatus = if (error is ErpUnauthorizedException) {
                        ErpConnectionStatus.UNAUTHORIZED
                    } else {
                        ErpConnectionStatus.ERROR
                    }
                    _diagnosticState.value = _diagnosticState.value.copy(
                        status = nextStatus,
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to inspect student ERP records."
                    )
                }
            )
        }
    }

    fun loadStudentAcademicFeed(studentIdOrInstitutionalId: String?, email: String?) {
        viewModelScope.launch {
            _studentState.value = _studentState.value.copy(isLoading = true, errorMessage = null)
            erpRepository.fetchStudentAcademicFeed(studentIdOrInstitutionalId, email).fold(
                onSuccess = { feed ->
                    _studentState.value = StudentErpUiState(
                        isLoading = false,
                        hasLoaded = true,
                        feed = feed,
                        errorMessage = null
                    )
                },
                onFailure = { error ->
                    _studentState.value = _studentState.value.copy(
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = error.message ?: "Failed to load ERP academic data."
                    )
                }
            )
        }
    }

    fun loadTeacherAcademicFeed(employeeId: String?, email: String?) {
        viewModelScope.launch {
            _teacherState.value = _teacherState.value.copy(isLoading = true, errorMessage = null)
            erpRepository.fetchTeacherAcademicFeed(employeeId, email).fold(
                onSuccess = { feed ->
                    _teacherState.value = TeacherErpUiState(
                        isLoading = false,
                        hasLoaded = true,
                        feed = feed,
                        errorMessage = null
                    )
                },
                onFailure = { error ->
                    _teacherState.value = _teacherState.value.copy(
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = error.message ?: "Failed to load faculty ERP data."
                    )
                }
            )
        }
    }
}
