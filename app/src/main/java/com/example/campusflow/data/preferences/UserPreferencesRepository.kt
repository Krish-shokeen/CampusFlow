package com.example.campusflow.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.data.model.VerificationStatus
import com.example.campusflow.data.model.maskStudentId
import com.example.campusflow.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class UserProfile(
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val accountType: AccountType = AccountType.PERSONAL,
    val role: UserRole = UserRole.STUDENT,
    val profileImageUrl: String = "",
    val universityId: String? = null,
    val universityName: String? = null,
    val universityEmail: String? = null,
    val studentId: String? = null,
    val institutionalId: String? = null,
    val employeeId: String? = null,
    val departmentId: String? = null,
    val courseId: String? = null,
    val courseIds: List<String> = emptyList(),
    val course: String? = null,
    val semester: String? = null,
    val enrollmentYear: String? = null,
    val verificationStatus: VerificationStatus = VerificationStatus.NOT_REQUIRED,
    val verificationMessage: String? = null,
    val isActive: Boolean = true,
    val universityAccessSuspended: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val dailyStudyGoalMinutes: Int = 300
) {
    val isDarkMode: Boolean
        get() = themeMode == ThemeMode.DARK

    val isUniversityAccount: Boolean
        get() = accountType == AccountType.UNIVERSITY

    val isUniversityStudent: Boolean
        get() = accountType == AccountType.UNIVERSITY && role == UserRole.STUDENT

    val isUniversityTeacherOrStaff: Boolean
        get() = accountType == AccountType.UNIVERSITY && role.isTeacherOrStaff

    val isUniversityVerified: Boolean
        get() = accountType == AccountType.UNIVERSITY &&
            verificationStatus == VerificationStatus.VERIFIED &&
            !universityAccessSuspended &&
            isActive

    val displayInstitutionalId: String?
        get() = institutionalId?.takeIf { it.isNotBlank() }
            ?: studentId?.takeIf { it.isNotBlank() }
            ?: employeeId?.takeIf { it.isNotBlank() }

    val maskedStudentId: String
        get() = maskStudentId(displayInstitutionalId)
}

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val UID = stringPreferencesKey("uid")
        val FULL_NAME = stringPreferencesKey("full_name")
        val EMAIL = stringPreferencesKey("email")
        val ACCOUNT_TYPE = stringPreferencesKey("account_type")
        val ROLE = stringPreferencesKey("role")
        val PROFILE_IMAGE_URL = stringPreferencesKey("profile_image_url")
        val UNIVERSITY_ID = stringPreferencesKey("university_id")
        val UNIVERSITY_NAME = stringPreferencesKey("university_name")
        val UNIVERSITY_EMAIL = stringPreferencesKey("university_email")
        val STUDENT_ID = stringPreferencesKey("student_id")
        val INSTITUTIONAL_ID = stringPreferencesKey("institutional_id")
        val EMPLOYEE_ID = stringPreferencesKey("employee_id")
        val DEPARTMENT_ID = stringPreferencesKey("department_id")
        val COURSE_ID = stringPreferencesKey("course_id")
        val COURSE_IDS = stringPreferencesKey("course_ids")
        val COURSE = stringPreferencesKey("course")
        val SEMESTER = stringPreferencesKey("semester")
        val ENROLLMENT_YEAR = stringPreferencesKey("enrollment_year")
        val VERIFICATION_STATUS = stringPreferencesKey("verification_status")
        val VERIFICATION_MESSAGE = stringPreferencesKey("verification_message")
        val IS_ACTIVE = booleanPreferencesKey("is_active")
        val UNIVERSITY_ACCESS_SUSPENDED = booleanPreferencesKey("university_access_suspended")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_STUDY_GOAL_MINUTES = intPreferencesKey("daily_study_goal_minutes")
    }

    val userProfileFlow: Flow<UserProfile> = dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val parsedTheme = rawTheme?.let { name ->
            try {
                ThemeMode.valueOf(name)
            } catch (_: IllegalArgumentException) {
                null
            }
        } ?: ThemeMode.SYSTEM

        val accountType = AccountType.fromString(prefs[Keys.ACCOUNT_TYPE])
        val role = UserRole.fromString(prefs[Keys.ROLE])
        val verificationStatus = VerificationStatus.fromString(
            prefs[Keys.VERIFICATION_STATUS],
            accountType
        )
        val rawCourseIds = prefs[Keys.COURSE_IDS].orEmpty()
        val parsedCourseIds = rawCourseIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        UserProfile(
            uid = prefs[Keys.UID] ?: "",
            fullName = prefs[Keys.FULL_NAME] ?: "",
            email = prefs[Keys.EMAIL] ?: "",
            accountType = accountType,
            role = role,
            profileImageUrl = prefs[Keys.PROFILE_IMAGE_URL] ?: "",
            universityId = prefs[Keys.UNIVERSITY_ID],
            universityName = prefs[Keys.UNIVERSITY_NAME],
            universityEmail = prefs[Keys.UNIVERSITY_EMAIL],
            studentId = prefs[Keys.STUDENT_ID],
            institutionalId = prefs[Keys.INSTITUTIONAL_ID],
            employeeId = prefs[Keys.EMPLOYEE_ID],
            departmentId = prefs[Keys.DEPARTMENT_ID],
            courseId = prefs[Keys.COURSE_ID],
            courseIds = parsedCourseIds,
            course = prefs[Keys.COURSE],
            semester = prefs[Keys.SEMESTER],
            enrollmentYear = prefs[Keys.ENROLLMENT_YEAR],
            verificationStatus = verificationStatus,
            verificationMessage = prefs[Keys.VERIFICATION_MESSAGE],
            isActive = prefs[Keys.IS_ACTIVE] ?: true,
            universityAccessSuspended = prefs[Keys.UNIVERSITY_ACCESS_SUSPENDED] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = parsedTheme,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            dailyStudyGoalMinutes = prefs[Keys.DAILY_STUDY_GOAL_MINUTES] ?: 300
        )
    }

    suspend fun updateProfile(profile: UserProfile) {
        dataStore.edit { prefs ->
            prefs[Keys.UID] = profile.uid
            prefs[Keys.FULL_NAME] = profile.fullName
            prefs[Keys.EMAIL] = profile.email
            prefs[Keys.ACCOUNT_TYPE] = profile.accountType.name
            prefs[Keys.ROLE] = profile.role.name
            prefs[Keys.PROFILE_IMAGE_URL] = profile.profileImageUrl
            setOrRemove(prefs, Keys.UNIVERSITY_ID, profile.universityId)
            setOrRemove(prefs, Keys.UNIVERSITY_NAME, profile.universityName)
            setOrRemove(prefs, Keys.UNIVERSITY_EMAIL, profile.universityEmail)
            setOrRemove(prefs, Keys.STUDENT_ID, profile.studentId)
            setOrRemove(prefs, Keys.INSTITUTIONAL_ID, profile.institutionalId)
            setOrRemove(prefs, Keys.EMPLOYEE_ID, profile.employeeId)
            setOrRemove(prefs, Keys.DEPARTMENT_ID, profile.departmentId)
            setOrRemove(prefs, Keys.COURSE_ID, profile.courseId)
            setOrRemove(
                prefs,
                Keys.COURSE_IDS,
                profile.courseIds.takeIf { it.isNotEmpty() }?.joinToString(",")
            )
            setOrRemove(prefs, Keys.COURSE, profile.course)
            setOrRemove(prefs, Keys.SEMESTER, profile.semester)
            setOrRemove(prefs, Keys.ENROLLMENT_YEAR, profile.enrollmentYear)
            prefs[Keys.VERIFICATION_STATUS] = profile.verificationStatus.name
            setOrRemove(prefs, Keys.VERIFICATION_MESSAGE, profile.verificationMessage)
            prefs[Keys.IS_ACTIVE] = profile.isActive
            prefs[Keys.UNIVERSITY_ACCESS_SUSPENDED] = profile.universityAccessSuspended
            prefs[Keys.ONBOARDING_COMPLETED] = profile.onboardingCompleted
            prefs[Keys.THEME_MODE] = profile.themeMode.name
            prefs[Keys.NOTIFICATIONS_ENABLED] = profile.notificationsEnabled
            prefs[Keys.DAILY_STUDY_GOAL_MINUTES] = profile.dailyStudyGoalMinutes
        }
    }

    suspend fun clearUserProfile() {
        dataStore.edit { prefs ->
            val currentTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            prefs.clear()
            prefs[Keys.THEME_MODE] = currentTheme
        }
    }

    private fun setOrRemove(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<String>,
        value: String?
    ) {
        if (value.isNullOrBlank()) {
            prefs.remove(key)
        } else {
            prefs[key] = value
        }
    }
}
