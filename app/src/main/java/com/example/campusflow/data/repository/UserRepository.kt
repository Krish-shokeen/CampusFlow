package com.example.campusflow.data.repository

import android.net.Uri
import android.util.Base64
import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.University
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.data.model.VerificationStatus
import com.example.campusflow.data.preferences.UserPreferencesRepository
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.remote.AuthValidator
import com.example.campusflow.data.remote.FirebaseErrorMapper
import com.example.campusflow.ui.theme.ThemeMode
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalCoroutinesApi::class)
class UserRepository(
    private val authRepository: AuthRepository,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val preferencesRepository: UserPreferencesRepository
) {

    val userProfileFlow: Flow<UserProfile> = authRepository.authStateFlow.flatMapLatest { user ->
        if (user == null) {
            flowOf(UserProfile())
        } else {
            val uid = user.uid
            val userDocFlow = callbackFlow {
                val listener = firestore.collection("users").document(uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) return@addSnapshotListener
                        trySend(snapshot)
                    }
                awaitClose { listener.remove() }
            }
            val prefsDocFlow = callbackFlow {
                val listener = firestore.collection("users").document(uid)
                    .collection("settings").document("preferences")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) return@addSnapshotListener
                        trySend(snapshot)
                    }
                awaitClose { listener.remove() }
            }

            combine(userDocFlow, prefsDocFlow) { userSnap, prefsSnap ->
                mapToUserProfile(uid, user.email ?: "", user.displayName, user.photoUrl?.toString(), userSnap, prefsSnap)
            }.onEach { profile ->
                preferencesRepository.updateProfile(profile)
            }
        }
    }

    suspend fun fetchProfile(): Result<UserProfile> {
        val user = authRepository.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated."))

        return try {
            val uid = user.uid
            val userSnap = firestore.collection("users").document(uid).get().await()
            val prefsSnap = firestore.collection("users").document(uid)
                .collection("settings").document("preferences").get().await()

            val profile = mapToUserProfile(
                uid = uid,
                authEmail = user.email ?: "",
                authDisplayName = user.displayName,
                authPhotoUrl = user.photoUrl?.toString(),
                userSnap = userSnap,
                prefsSnap = prefsSnap
            )
            preferencesRepository.updateProfile(profile)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirebaseErrorMapper.map(e), e))
        }
    }

    /**
     * Updates only user-editable profile and preference fields.
     * Never modifies verificationStatus or verified university affiliation.
     */
    suspend fun updateProfile(profile: UserProfile): Result<Unit> {
        val user = authRepository.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in to update your profile."))

        val cleanName = profile.fullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Full name must be at least 2 characters."))
        }

        return try {
            val uid = user.uid
            val userDocRef = firestore.collection("users").document(uid)

            val profileUpdates = hashMapOf<String, Any?>(
                "ownerUid" to uid,
                "fullName" to cleanName,
                "profileImageUrl" to profile.profileImageUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            userDocRef.update(profileUpdates).await()

            val prefsData = mapOf(
                "ownerUid" to uid,
                "themeMode" to profile.themeMode.name,
                "notificationsEnabled" to profile.notificationsEnabled,
                "dailyStudyGoalMinutes" to profile.dailyStudyGoalMinutes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userDocRef.collection("settings").document("preferences")
                .set(prefsData, SetOptions.merge())
                .await()

            if (user.displayName != cleanName) {
                user.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                ).await()
            }

            preferencesRepository.updateProfile(profile.copy(uid = uid, fullName = cleanName))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirebaseErrorMapper.map(e), e))
        }
    }

    suspend fun resubmitUniversityVerification(
        university: University,
        studentId: String,
        universityEmail: String?
    ): Result<Unit> {
        val user = authRepository.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in to resubmit verification."))
        if (studentId.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your university-issued student ID."))
        }
        if (!universityEmail.isNullOrBlank()) {
            AuthValidator.validateEmail(universityEmail)?.let {
                return Result.failure(IllegalArgumentException("University email: $it"))
            }
        }

        return try {
            val uid = user.uid
            val updates = hashMapOf<String, Any?>(
                "ownerUid" to uid,
                "universityId" to university.id,
                "universityName" to university.name,
                "studentId" to studentId.trim(),
                "universityEmail" to universityEmail?.trim()?.ifBlank { null },
                "verificationStatus" to VerificationStatus.PENDING.name,
                "verificationMessage" to null,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("users").document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirebaseErrorMapper.map(e), e))
        }
    }

    suspend fun uploadProfileImage(imageUri: Uri): Result<String> {
        val user = authRepository.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in to upload a profile image."))

        return try {
            val uid = user.uid
            val imageRef = storage.reference.child("users/$uid/profile/avatar.jpg")
            imageRef.putFile(imageUri).await()
            val downloadUrl = imageRef.downloadUrl.await().toString()

            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "ownerUid" to uid,
                        "profileImageUrl" to downloadUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            user.updateProfile(
                UserProfileChangeRequest.Builder().setPhotoUri(Uri.parse(downloadUrl)).build()
            ).await()

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirebaseErrorMapper.map(e), e))
        }
    }

    suspend fun saveFcmToken(token: String) {
        val uid = authRepository.currentUid ?: return
        if (token.isBlank()) return
        runCatching {
            val tokenHash = Base64.encodeToString(
                token.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            ).take(64)
            firestore.collection("users").document(uid)
                .collection("fcmTokens").document(tokenHash)
                .set(
                    mapOf(
                        "ownerUid" to uid,
                        "token" to token,
                        "platform" to "android",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
        }
    }

    suspend fun registerCurrentFcmToken() {
        runCatching {
            val token = FirebaseMessaging.getInstance().token.await()
            saveFcmToken(token)
        }
    }

    suspend fun removeCurrentFcmToken() {
        val uid = authRepository.currentUid ?: return
        runCatching {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                val tokenHash = Base64.encodeToString(
                    token.toByteArray(Charsets.UTF_8),
                    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
                ).take(64)
                firestore.collection("users").document(uid)
                    .collection("fcmTokens").document(tokenHash)
                    .delete()
                    .await()
            }
        }
    }

    suspend fun clearLocalSessionData() {
        preferencesRepository.clearUserProfile()
    }

    private fun mapToUserProfile(
        uid: String,
        authEmail: String,
        authDisplayName: String?,
        authPhotoUrl: String?,
        userSnap: DocumentSnapshot?,
        prefsSnap: DocumentSnapshot?
    ): UserProfile {
        val rawTheme = prefsSnap?.getString("themeMode")
        val parsedTheme = rawTheme?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val accountType = AccountType.fromString(userSnap?.getString("accountType"))
        val role = UserRole.fromString(userSnap?.getString("role"))
        val verificationStatus = VerificationStatus.fromString(
            userSnap?.getString("verificationStatus"),
            accountType
        )

        val resolvedName = userSnap?.getString("fullName")?.takeIf { it.isNotBlank() }
            ?: userSnap?.getString("name")?.takeIf { it.isNotBlank() }
            ?: authDisplayName?.takeIf { it.isNotBlank() }
            ?: ""

        val resolvedImage = userSnap?.getString("profileImageUrl")?.takeIf { it.isNotBlank() }
            ?: userSnap?.getString("photoUrl")?.takeIf { it.isNotBlank() }
            ?: authPhotoUrl
            ?: ""

        val resolvedUniName = userSnap?.getString("universityName")?.takeIf { it.isNotBlank() }
            ?: userSnap?.getString("university")?.takeIf { it.isNotBlank() }

        val rawSemester = userSnap?.get("semester")
        val resolvedSemester = when (rawSemester) {
            is Number -> rawSemester.toInt().toString()
            is String -> rawSemester.takeIf { it.isNotBlank() }
            else -> null
        }

        val resolvedInstitutionalId = userSnap?.getString("institutionalId")?.takeIf { it.isNotBlank() }
            ?: userSnap?.getString("studentId")?.takeIf { it.isNotBlank() }
            ?: userSnap?.getString("employeeId")?.takeIf { it.isNotBlank() }

        @Suppress("UNCHECKED_CAST")
        val resolvedCourseIds = (userSnap?.get("courseIds") as? List<*>)
            ?.filterIsInstance<String>()
            ?: emptyList()

        return UserProfile(
            uid = uid,
            fullName = resolvedName,
            email = userSnap?.getString("email") ?: authEmail,
            accountType = accountType,
            role = role,
            profileImageUrl = resolvedImage,
            universityId = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("universityId") else null,
            universityName = if (accountType == AccountType.UNIVERSITY) resolvedUniName else null,
            universityEmail = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("universityEmail") else null,
            studentId = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("studentId") else null,
            institutionalId = if (accountType == AccountType.UNIVERSITY) resolvedInstitutionalId else null,
            employeeId = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("employeeId") else null,
            departmentId = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("departmentId") else null,
            courseId = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("courseId") else null,
            courseIds = if (accountType == AccountType.UNIVERSITY) resolvedCourseIds else emptyList(),
            course = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("course") else null,
            semester = if (accountType == AccountType.UNIVERSITY) resolvedSemester else null,
            enrollmentYear = if (accountType == AccountType.UNIVERSITY) userSnap?.getString("enrollmentYear") else null,
            verificationStatus = verificationStatus,
            verificationMessage = userSnap?.getString("verificationMessage"),
            isActive = userSnap?.getBoolean("isActive") ?: true,
            universityAccessSuspended = userSnap?.getBoolean("universityAccessSuspended") ?: false,
            onboardingCompleted = userSnap?.getBoolean("onboardingCompleted") ?: true,
            themeMode = parsedTheme,
            notificationsEnabled = prefsSnap?.getBoolean("notificationsEnabled") ?: true,
            dailyStudyGoalMinutes = (prefsSnap?.getLong("dailyStudyGoalMinutes") ?: 300L).toInt()
        )
    }
}
