package com.example.campusflow.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campusflow.data.model.University
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.remote.FirebaseErrorMapper
import com.example.campusflow.data.repository.AuthRepository
import com.example.campusflow.data.repository.UniversityRepository
import com.example.campusflow.data.repository.UserRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val universityRepository: UniversityRepository
) : ViewModel() {

    val currentUser: StateFlow<FirebaseUser?> = authRepository.authStateFlow

    val isAuthenticated: StateFlow<Boolean> = authRepository.authStateFlow
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = authRepository.isAuthenticated
        )

    val currentUserProfile: StateFlow<UserProfile> = userRepository.userProfileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserProfile()
        )

    val authorizedUniversities: StateFlow<List<University>> =
        universityRepository.getAuthorizedUniversitiesStream()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun login(email: String, password: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = authRepository.login(email, password)
            result.fold(
                onSuccess = {
                    userRepository.fetchProfile()
                    userRepository.registerCurrentFcmToken()
                    _uiState.value = AuthUiState(isLoading = false)
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to sign in."
                    )
                }
            )
        }
    }

    fun loginUniversityStudent(
        university: University?,
        identifier: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = authRepository.loginUniversityStudent(university, identifier, password)
            result.fold(
                onSuccess = {
                    userRepository.fetchProfile()
                    userRepository.registerCurrentFcmToken()
                    _uiState.value = AuthUiState(isLoading = false)
                    onSuccess()
                },
                onFailure = { error ->
                    val mapped = if (error is IllegalStateException || error is IllegalArgumentException) {
                        error.message ?: "Unable to sign in."
                    } else {
                        FirebaseErrorMapper.map(error)
                    }
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = mapped
                    )
                }
            )
        }
    }

    fun loginUniversityStaff(
        university: University?,
        identifier: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = authRepository.loginUniversityStaff(university, identifier, password)
            result.fold(
                onSuccess = {
                    userRepository.fetchProfile()
                    userRepository.registerCurrentFcmToken()
                    _uiState.value = AuthUiState(isLoading = false)
                    onSuccess()
                },
                onFailure = { error ->
                    val mapped = if (error is IllegalStateException || error is IllegalArgumentException) {
                        error.message ?: "Unable to sign in."
                    } else {
                        FirebaseErrorMapper.map(error)
                    }
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = mapped
                    )
                }
            )
        }
    }

    fun registerPersonal(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String,
        profileImageUri: Uri? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = authRepository.registerPersonal(fullName, email, password, confirmPassword)
            result.fold(
                onSuccess = {
                    if (profileImageUri != null) {
                        userRepository.uploadProfileImage(profileImageUri)
                    }
                    userRepository.fetchProfile()
                    userRepository.registerCurrentFcmToken()
                    _uiState.value = AuthUiState(isLoading = false)
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to create account."
                    )
                }
            )
        }
    }

    fun requestInstitutionOnboarding(
        universityName: String,
        contactEmail: String,
        officialDomain: String,
        onSubmitted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            universityRepository.requestInstitutionOnboarding(
                universityName = universityName,
                contactEmail = contactEmail,
                officialDomain = officialDomain
            ).fold(
                onSuccess = {
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        successMessage = "Onboarding request submitted for $universityName. Our team will review it."
                    )
                    onSubmitted()
                },
                onFailure = { error ->
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to submit onboarding request."
                    )
                }
            )
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = authRepository.sendPasswordResetEmail(email)
            result.fold(
                onSuccess = {
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        successMessage = "Password reset link sent to ${email.trim()}. Please check your inbox."
                    )
                },
                onFailure = { error ->
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to send reset email."
                    )
                }
            )
        }
    }

    fun deleteAccount(onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            userRepository.removeCurrentFcmToken()
            authRepository.deleteAccount().fold(
                onSuccess = {
                    userRepository.clearLocalSessionData()
                    _uiState.value = AuthUiState()
                    onDeleted()
                },
                onFailure = { error ->
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to delete account."
                    )
                }
            )
        }
    }

    fun logout(onLoggedOut: () -> Unit = {}) {
        viewModelScope.launch {
            userRepository.removeCurrentFcmToken()
            authRepository.logout()
            userRepository.clearLocalSessionData()
            _uiState.value = AuthUiState()
            onLoggedOut()
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
