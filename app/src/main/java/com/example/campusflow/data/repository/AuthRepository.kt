package com.example.campusflow.data.repository

import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.University
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.data.model.VerificationStatus
import com.example.campusflow.data.remote.AuthValidator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val _authStateFlow = MutableStateFlow<FirebaseUser?>(firebaseAuth.currentUser)
    val authStateFlow: StateFlow<FirebaseUser?> = _authStateFlow.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        _authStateFlow.value = auth.currentUser
    }

    init {
        firebaseAuth.addAuthStateListener(authStateListener)
    }

    val currentUser: FirebaseUser?
        get() = firebaseAuth.currentUser

    val currentUid: String?
        get() = firebaseAuth.currentUser?.uid

    val isAuthenticated: Boolean
        get() = firebaseAuth.currentUser != null

    suspend fun registerPersonal(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Result<FirebaseUser> {
        AuthValidator.validateRegistration(fullName, email, password, confirmPassword)?.let { error ->
            return Result.failure(IllegalArgumentException(error))
        }

        return try {
            val cleanName = fullName.trim()
            val cleanEmail = email.trim()
            val authResult = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Registration succeeded but user session is unavailable."))

            runCatching {
                user.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                ).await()
            }

            runCatching {
                initializePersonalProfileDocument(user, cleanName)
            }

            _authStateFlow.value = firebaseAuth.currentUser
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Personal account sign-in. Validates that a university-provisioned account does not
     * bypass University role/status checks via the Personal login screen.
     */
    suspend fun login(email: String, password: String): Result<FirebaseUser> {
        AuthValidator.validateLogin(email, password)?.let { error ->
            return Result.failure(IllegalArgumentException(error))
        }

        return try {
            val authResult = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign in failed. Please try again."))

            val userSnap = firestore.collection("users").document(user.uid).get().await()
            if (!userSnap.exists()) {
                runCatching { ensureProfileExists(user) }
            } else {
                val accountType = AccountType.fromString(userSnap.getString("accountType"))
                if (accountType == AccountType.UNIVERSITY) {
                    logout()
                    return Result.failure(
                        IllegalStateException(
                            "Incorrect account type. This is a University account — please sign in under University Account."
                        )
                    )
                }
            }

            _authStateFlow.value = firebaseAuth.currentUser
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * University Student sign-in supporting either university-issued email or Student ID
     * resolved safely via exact-key `universities/{id}/directoryLookup/{normalizedId}`.
     */
    suspend fun loginUniversityStudent(
        university: University?,
        identifier: String,
        password: String
    ): Result<FirebaseUser> {
        AuthValidator.validateUniversityLoginInput(
            universityId = university?.id,
            identifier = identifier,
            password = password,
            requireUniversity = true
        )?.let { return Result.failure(IllegalArgumentException(it)) }

        val selectedUniversity = university!!
        val emailResult = resolveLoginEmail(selectedUniversity.id, selectedUniversity.name, identifier)
        val loginEmail = emailResult.getOrElse { return Result.failure(it) }

        return try {
            val authResult = firebaseAuth.signInWithEmailAndPassword(loginEmail, password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign in failed. Please try again."))

            val userSnap = firestore.collection("users").document(user.uid).get().await()
            if (!userSnap.exists()) {
                logout()
                return Result.failure(
                    IllegalStateException("Account record not found. Contact your university administrator.")
                )
            }

            val accountType = AccountType.fromString(userSnap.getString("accountType"))
            val role = UserRole.fromString(userSnap.getString("role"))
            val docUniId = userSnap.getString("universityId")
            val verificationStatus = VerificationStatus.fromString(
                userSnap.getString("verificationStatus"),
                accountType
            )
            val verificationMessage = userSnap.getString("verificationMessage")
            val suspended = userSnap.getBoolean("universityAccessSuspended") ?: false
            val isActive = userSnap.getBoolean("isActive") ?: true

            val uniIsActive = if (!docUniId.isNullOrBlank()) {
                val uniSnap = runCatching {
                    firestore.collection("universities").document(docUniId).get().await()
                }.getOrNull()
                uniSnap?.getBoolean("isActive") ?: selectedUniversity.isActive
            } else {
                false
            }

            AuthValidator.evaluateUniversityStudentAccess(
                accountExists = true,
                accountType = accountType,
                role = role,
                docUniversityId = docUniId,
                selectedUniversityId = selectedUniversity.id,
                universityIsActive = uniIsActive,
                verificationStatus = verificationStatus,
                verificationMessage = verificationMessage,
                universityAccessSuspended = suspended,
                isActive = isActive
            )?.let { failureMsg ->
                logout()
                return Result.failure(IllegalStateException(failureMsg))
            }

            _authStateFlow.value = firebaseAuth.currentUser
            Result.success(user)
        } catch (e: Exception) {
            logout()
            Result.failure(e)
        }
    }

    /**
     * Teacher / Staff sign-in supporting institutional email or Employee ID.
     * Verifies trusted Firestore role records and active university status; never grants
     * teacher access to student accounts even when using this screen.
     */
    suspend fun loginUniversityStaff(
        university: University?,
        identifier: String,
        password: String
    ): Result<FirebaseUser> {
        AuthValidator.validateUniversityLoginInput(
            universityId = university?.id,
            identifier = identifier,
            password = password,
            requireUniversity = !identifier.trim().contains("@")
        )?.let { return Result.failure(IllegalArgumentException(it)) }

        val emailResult = resolveLoginEmail(
            universityId = university?.id,
            universityName = university?.name,
            identifier = identifier
        )
        val loginEmail = emailResult.getOrElse { return Result.failure(it) }

        return try {
            val authResult = firebaseAuth.signInWithEmailAndPassword(loginEmail, password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign in failed. Please try again."))

            val userSnap = firestore.collection("users").document(user.uid).get().await()
            if (!userSnap.exists()) {
                logout()
                return Result.failure(
                    IllegalStateException("Staff account not found. Contact your university administrator.")
                )
            }

            val accountType = AccountType.fromString(userSnap.getString("accountType"))
            val docUniId = userSnap.getString("universityId")
            val suspended = userSnap.getBoolean("universityAccessSuspended") ?: false

            // Cross-check trusted university staff record when present
            val staffSnap = if (!docUniId.isNullOrBlank()) {
                runCatching {
                    firestore.collection("universities").document(docUniId)
                        .collection("staff").document(user.uid).get().await()
                }.getOrNull()
            } else {
                null
            }

            val roleStr = staffSnap?.takeIf { it.exists() }?.getString("role")
                ?: userSnap.getString("role")
            val role = UserRole.fromString(roleStr)
            val isActive = (staffSnap?.takeIf { it.exists() }?.getBoolean("isActive")
                ?: userSnap.getBoolean("isActive")
                ?: true)

            val uniIsActive = if (!docUniId.isNullOrBlank()) {
                val uniSnap = runCatching {
                    firestore.collection("universities").document(docUniId).get().await()
                }.getOrNull()
                uniSnap?.getBoolean("isActive") ?: (university?.isActive ?: false)
            } else {
                false
            }

            AuthValidator.evaluateUniversityStaffAccess(
                accountExists = true,
                accountType = accountType,
                role = role,
                docUniversityId = docUniId,
                selectedUniversityId = university?.id,
                universityIsActive = uniIsActive,
                universityAccessSuspended = suspended,
                isActive = isActive
            )?.let { failureMsg ->
                logout()
                return Result.failure(IllegalStateException(failureMsg))
            }

            _authStateFlow.value = firebaseAuth.currentUser
            Result.success(user)
        } catch (e: Exception) {
            logout()
            Result.failure(e)
        }
    }

    private suspend fun resolveLoginEmail(
        universityId: String?,
        universityName: String?,
        identifier: String
    ): Result<String> {
        val clean = identifier.trim()
        if (clean.contains("@")) {
            return Result.success(clean)
        }
        val uniId = universityId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("Please select your university when signing in with an ID."))

        val candidates = listOf(clean.uppercase(), clean.lowercase(), clean).distinct()
        for (docId in candidates) {
            val snap = runCatching {
                firestore.collection("universities")
                    .document(uniId)
                    .collection("directoryLookup")
                    .document(docId)
                    .get()
                    .await()
            }.getOrNull()
            val email = snap?.getString("authEmail")?.takeIf { it.isNotBlank() }
                ?: snap?.getString("email")?.takeIf { it.isNotBlank() }
            if (email != null) {
                return Result.success(email)
            }
        }

        val label = universityName?.takeIf { it.isNotBlank() } ?: "the selected university"
        return Result.failure(
            IllegalStateException(
                "No account found for ID \"$clean\" at $label. Try your university email or contact your administrator."
            )
        )
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        AuthValidator.validateEmail(email)?.let { error ->
            return Result.failure(IllegalArgumentException(error))
        }

        return try {
            firebaseAuth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(): Result<Unit> {
        val user = firebaseAuth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated."))
        return try {
            val uid = user.uid
            runCatching { firestore.collection("users").document(uid).delete().await() }
            user.delete().await()
            _authStateFlow.value = null
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        firebaseAuth.signOut()
        _authStateFlow.value = null
    }

    private suspend fun initializePersonalProfileDocument(user: FirebaseUser, displayName: String) {
        val uid = user.uid
        val userDocRef = firestore.collection("users").document(uid)
        val profileData = hashMapOf<String, Any?>(
            "uid" to uid,
            "ownerUid" to uid,
            "fullName" to displayName,
            "email" to (user.email ?: ""),
            "accountType" to AccountType.PERSONAL.name,
            "role" to UserRole.STUDENT.name,
            "profileImageUrl" to (user.photoUrl?.toString() ?: ""),
            "universityId" to null,
            "universityName" to null,
            "universityEmail" to null,
            "studentId" to null,
            "course" to null,
            "semester" to null,
            "enrollmentYear" to null,
            "verificationStatus" to VerificationStatus.NOT_REQUIRED.name,
            "verificationMessage" to null,
            "onboardingCompleted" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        userDocRef.set(profileData, SetOptions.merge()).await()
        initializeDefaultPreferences(uid)
    }

    private suspend fun initializeDefaultPreferences(uid: String) {
        val prefsData = mapOf(
            "ownerUid" to uid,
            "themeMode" to "SYSTEM",
            "notificationsEnabled" to true,
            "dailyStudyGoalMinutes" to 300,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("users").document(uid)
            .collection("settings").document("preferences")
            .set(prefsData, SetOptions.merge())
            .await()
    }

    private suspend fun ensureProfileExists(user: FirebaseUser) {
        val userDocRef = firestore.collection("users").document(user.uid)
        val snapshot = userDocRef.get().await()
        if (!snapshot.exists()) {
            val fallbackName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "User"
            initializePersonalProfileDocument(user, fallbackName)
        }
    }
}
