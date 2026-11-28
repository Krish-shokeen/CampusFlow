package com.example.campusflow.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campusflow.data.model.StudentAcademicWorkspace
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.repository.UniversityAcademicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StudentWorkspaceUiState(
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val workspace: StudentAcademicWorkspace? = null,
    val errorMessage: String? = null
)

class UniversityStudentViewModel(
    private val academicRepository: UniversityAcademicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentWorkspaceUiState())
    val uiState: StateFlow<StudentWorkspaceUiState> = _uiState.asStateFlow()

    fun loadWorkspace(
        profile: UserProfile,
        forceRefresh: Boolean = false,
        previewErpStudentId: String? = null
    ) {
        if (profile.uid.isBlank()) return
        if (!forceRefresh && previewErpStudentId == null && (_uiState.value.isLoading || _uiState.value.hasLoaded)) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            academicRepository.loadStudentWorkspace(profile, previewErpStudentId).fold(
                onSuccess = { ws ->
                    _uiState.value = StudentWorkspaceUiState(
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
                        errorMessage = err.message ?: "Failed to load university workspace."
                    )
                }
            )
        }
    }
}
