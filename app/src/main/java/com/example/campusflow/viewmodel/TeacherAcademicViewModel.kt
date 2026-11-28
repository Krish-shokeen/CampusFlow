package com.example.campusflow.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campusflow.data.model.TeacherAcademicWorkspace
import com.example.campusflow.data.model.UniQuizQuestion
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.repository.UniversityAcademicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TeacherWorkspaceUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val hasLoaded: Boolean = false,
    val workspace: TeacherAcademicWorkspace? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class TeacherAcademicViewModel(
    private val academicRepository: UniversityAcademicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TeacherWorkspaceUiState())
    val uiState: StateFlow<TeacherWorkspaceUiState> = _uiState.asStateFlow()

    fun loadWorkspace(
        profile: UserProfile,
        forceRefresh: Boolean = false,
        previewErpFacultyId: String? = null
    ) {
        if (profile.uid.isBlank()) return
        if (!forceRefresh && previewErpFacultyId == null && (_uiState.value.isLoading || _uiState.value.hasLoaded)) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            academicRepository.loadTeacherWorkspace(profile, previewErpFacultyId).fold(
                onSuccess = { ws ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        hasLoaded = true,
                        workspace = ws,
                        errorMessage = null
                    )
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        hasLoaded = true,
                        errorMessage = err.message ?: "Failed to load teacher workspace."
                    )
                }
            )
        }
    }

    fun markAttendance(
        profile: UserProfile,
        courseId: String,
        sessionDate: String,
        studentStatuses: Map<String, String>
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            academicRepository.markCourseAttendance(profile, courseId, sessionDate, studentStatuses).fold(
                onSuccess = { count ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        successMessage = if (count > 0) {
                            "Saved attendance for $count students."
                        } else {
                            "Skipped: matching records are owned by External ERP."
                        }
                    )
                    loadWorkspace(profile, forceRefresh = true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Failed to save attendance."
                    )
                }
            )
        }
    }

    fun publishAssignment(
        profile: UserProfile,
        courseId: String,
        title: String,
        description: String,
        dueDate: String,
        maxMarks: Int
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            academicRepository.publishAssignment(profile, courseId, title, description, dueDate, maxMarks).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        successMessage = "Assignment published to course."
                    )
                    loadWorkspace(profile, forceRefresh = true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Failed to publish assignment."
                    )
                }
            )
        }
    }

    fun publishResult(
        profile: UserProfile,
        courseId: String,
        studentId: String,
        examType: String,
        marksObtained: Double,
        maxMarks: Double
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            academicRepository.publishExamResult(profile, courseId, studentId, examType, marksObtained, maxMarks).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        successMessage = "Published result for $studentId."
                    )
                    loadWorkspace(profile, forceRefresh = true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Failed to publish result."
                    )
                }
            )
        }
    }

    fun createQuiz(
        profile: UserProfile,
        courseId: String,
        title: String,
        durationMinutes: Int,
        questions: List<UniQuizQuestion>
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            academicRepository.createCourseQuiz(profile, courseId, title, durationMinutes, questions).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        successMessage = "Course quiz published."
                    )
                    loadWorkspace(profile, forceRefresh = true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Failed to create quiz."
                    )
                }
            )
        }
    }

    fun publishAnnouncement(
        profile: UserProfile,
        courseId: String,
        title: String,
        body: String
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            academicRepository.publishCourseAnnouncement(profile, courseId, title, body).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        successMessage = "Announcement published."
                    )
                    loadWorkspace(profile, forceRefresh = true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Failed to publish announcement."
                    )
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
