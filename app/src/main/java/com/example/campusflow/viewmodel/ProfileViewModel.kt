package com.example.campusflow.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campusflow.data.model.University
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.repository.UniversityRepository
import com.example.campusflow.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileStatusState(
    val isSaving: Boolean = false,
    val isUploadingImage: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val universityRepository: UniversityRepository
) : ViewModel() {

    val userProfile: StateFlow<UserProfile> = userRepository.userProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfile())

    val authorizedUniversities: StateFlow<List<University>> =
        universityRepository.getAuthorizedUniversitiesStream()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusState = MutableStateFlow(ProfileStatusState())
    val statusState: StateFlow<ProfileStatusState> = _statusState.asStateFlow()

    fun refreshProfile() {
        viewModelScope.launch {
            _statusState.value = _statusState.value.copy(isSaving = true, errorMessage = null)
            userRepository.fetchProfile().fold(
                onSuccess = {
                    _statusState.value = _statusState.value.copy(isSaving = false)
                },
                onFailure = { error ->
                    _statusState.value = _statusState.value.copy(
                        isSaving = false,
                        errorMessage = error.message
                    )
                }
            )
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            _statusState.value = _statusState.value.copy(
                isSaving = true,
                errorMessage = null,
                successMessage = null
            )
            userRepository.updateProfile(profile).fold(
                onSuccess = {
                    _statusState.value = _statusState.value.copy(
                        isSaving = false,
                        successMessage = "Profile updated"
                    )
                },
                onFailure = { error ->
                    _statusState.value = _statusState.value.copy(
                        isSaving = false,
                        errorMessage = error.message ?: "Failed to update profile."
                    )
                }
            )
        }
    }

    fun resubmitUniversityVerification(
        university: University,
        studentId: String,
        universityEmail: String?
    ) {
        viewModelScope.launch {
            _statusState.value = _statusState.value.copy(
                isSaving = true,
                errorMessage = null,
                successMessage = null
            )
            userRepository.resubmitUniversityVerification(university, studentId, universityEmail).fold(
                onSuccess = {
                    _statusState.value = _statusState.value.copy(
                        isSaving = false,
                        successMessage = "Verification details resubmitted for review."
                    )
                },
                onFailure = { error ->
                    _statusState.value = _statusState.value.copy(
                        isSaving = false,
                        errorMessage = error.message ?: "Failed to resubmit verification."
                    )
                }
            )
        }
    }

    fun uploadProfileImage(imageUri: Uri) {
        viewModelScope.launch {
            _statusState.value = _statusState.value.copy(
                isUploadingImage = true,
                errorMessage = null,
                successMessage = null
            )
            userRepository.uploadProfileImage(imageUri).fold(
                onSuccess = {
                    _statusState.value = _statusState.value.copy(
                        isUploadingImage = false,
                        successMessage = "Profile photo updated"
                    )
                },
                onFailure = { error ->
                    _statusState.value = _statusState.value.copy(
                        isUploadingImage = false,
                        errorMessage = error.message ?: "Failed to upload profile image."
                    )
                }
            )
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            userRepository.clearLocalSessionData()
            userRepository.fetchProfile()
            _statusState.value = _statusState.value.copy(
                successMessage = "Local cache refreshed from cloud."
            )
        }
    }

    fun clearStatusMessages() {
        _statusState.value = _statusState.value.copy(errorMessage = null, successMessage = null)
    }
}
