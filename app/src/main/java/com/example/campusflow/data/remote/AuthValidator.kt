package com.example.campusflow.data.remote

import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.data.model.VerificationStatus

object AuthValidator {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required."
            !EMAIL_REGEX.matches(trimmed) -> "Please enter a valid email address."
            else -> null
        }
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.length < 8 -> "Password must be at least 8 characters long."
            !password.any { it.isDigit() } -> "Password must contain at least one number."
            !password.any { it.isLetter() } -> "Password must contain at least one letter."
            else -> null
        }
    }

    fun validateRegistration(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): String? {
        if (fullName.trim().length < 2) {
            return "Please enter your full name (at least 2 characters)."
        }
        validateEmail(email)?.let { return it }
        validatePassword(password)?.let { return it }
        if (password != confirmPassword) {
            return "Passwords do not match."
        }
        return null
    }

    fun validateUniversityRegistration(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String,
        universityId: String?,
        universityName: String?,
        studentId: String,
        universityEmail: String? = null
    ): String? {
        validateRegistration(fullName, email, password, confirmPassword)?.let { return it }
        if (universityId.isNullOrBlank() || universityName.isNullOrBlank()) {
            return "Please select your university from the directory."
        }
        if (studentId.trim().length < 2) {
            return "Please enter your university-issued student ID."
        }
        if (!universityEmail.isNullOrBlank()) {
            validateEmail(universityEmail)?.let { return "University email: $it" }
        }
        return null
    }

    fun validateLogin(email: String, password: String): String? {
        validateEmail(email)?.let { return it }
        if (password.isEmpty()) {
            return "Password is required."
        }
        return null
    }

    fun validateUniversityLoginInput(
        universityId: String?,
        identifier: String,
        password: String,
        requireUniversity: Boolean
    ): String? {
        val cleanIdentifier = identifier.trim()
        if (requireUniversity && universityId.isNullOrBlank()) {
            return "Please select your university."
        }
        if (cleanIdentifier.length < 2) {
            return "Please enter your institutional ID or university email."
        }
        if (cleanIdentifier.contains("@")) {
            validateEmail(cleanIdentifier)?.let { return it }
        } else if (universityId.isNullOrBlank()) {
            return "Please select your university when signing in with your ID."
        }
        if (password.isEmpty()) {
            return "Password is required."
        }
        return null
    }

    /**
     * Authoritative client-side policy check mirroring Firestore Rules for Student Login.
     * Never relies on which login screen the user selected as authorization.
     */
    fun evaluateUniversityStudentAccess(
        accountExists: Boolean,
        accountType: AccountType,
        role: UserRole,
        docUniversityId: String?,
        selectedUniversityId: String?,
        universityIsActive: Boolean,
        verificationStatus: VerificationStatus,
        verificationMessage: String?,
        universityAccessSuspended: Boolean,
        isActive: Boolean
    ): String? {
        if (!accountExists) {
            return "Account record not found. Contact your university administrator."
        }
        if (accountType != AccountType.UNIVERSITY) {
            return "Incorrect account type. This account is registered for Personal Use — please use Personal Login."
        }
        if (role != UserRole.STUDENT) {
            return "Incorrect login portal. Teacher and staff accounts must sign in through Teacher / Staff Login."
        }
        if (!selectedUniversityId.isNullOrBlank() && !docUniversityId.equals(selectedUniversityId, ignoreCase = false)) {
            return "This student account does not belong to the selected university."
        }
        if (!universityIsActive) {
            return "Your university's CampusFlow workspace is currently inactive."
        }
        if (universityAccessSuspended || !isActive) {
            val detail = verificationMessage?.takeIf { it.isNotBlank() }?.let { " Reason: $it" } ?: ""
            return "Your university access has been suspended by your institution.$detail"
        }
        return when (verificationStatus) {
            VerificationStatus.VERIFIED -> null
            VerificationStatus.PENDING, VerificationStatus.NEEDS_REVIEW ->
                "Your student account is pending verification from your university administrator."
            VerificationStatus.REJECTED -> {
                val detail = verificationMessage?.takeIf { it.isNotBlank() }?.let { " Reason: $it" } ?: ""
                "Your student verification was rejected.$detail"
            }
            VerificationStatus.NOT_REQUIRED ->
                "This account is not verified for institutional access."
        }
    }

    /**
     * Authoritative check for Teacher / Staff Login. Students cannot pass this check even if
     * they enter their credentials on the Teacher / Staff Login screen.
     */
    fun evaluateUniversityStaffAccess(
        accountExists: Boolean,
        accountType: AccountType,
        role: UserRole,
        docUniversityId: String?,
        selectedUniversityId: String?,
        universityIsActive: Boolean,
        universityAccessSuspended: Boolean,
        isActive: Boolean
    ): String? {
        if (!accountExists) {
            return "Staff account not found. Contact your university administrator."
        }
        if (accountType != AccountType.UNIVERSITY) {
            return "Incorrect account type. Personal accounts cannot access the Teacher / Staff workspace."
        }
        if (!role.isTeacherOrStaff) {
            return "Access denied. Only authorized Teacher or Staff accounts can sign in here."
        }
        if (docUniversityId.isNullOrBlank()) {
            return "Staff account is missing an assigned university. Contact your administrator."
        }
        if (!selectedUniversityId.isNullOrBlank() && !docUniversityId.equals(selectedUniversityId, ignoreCase = false)) {
            return "This staff account does not belong to the selected university."
        }
        if (!universityIsActive) {
            return "Your university's CampusFlow workspace is currently inactive."
        }
        if (!isActive || universityAccessSuspended) {
            return "Your staff account is inactive or suspended. Contact your university administrator."
        }
        return null
    }
}
