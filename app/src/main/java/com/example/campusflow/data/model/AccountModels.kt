package com.example.campusflow.data.model

enum class AccountType {
    PERSONAL,
    UNIVERSITY;

    companion object {
        fun fromString(value: String?): AccountType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PERSONAL
        }
    }
}

enum class UserRole {
    STUDENT,
    TEACHER,
    STAFF,
    UNIVERSITY_ADMIN,
    SUPER_ADMIN;

    val isTeacherOrStaff: Boolean
        get() = this == TEACHER || this == STAFF

    companion object {
        fun fromString(value: String?): UserRole {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STUDENT
        }
    }
}

enum class VerificationStatus {
    NOT_REQUIRED,
    PENDING,
    VERIFIED,
    REJECTED,
    NEEDS_REVIEW;

    companion object {
        fun fromString(value: String?, accountType: AccountType): VerificationStatus {
            val parsed = entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
            if (parsed != null) return parsed
            return if (accountType == AccountType.UNIVERSITY) PENDING else NOT_REQUIRED
        }
    }
}

data class University(
    val id: String,
    val name: String,
    val institutionCode: String,
    val officialEmailDomains: List<String> = emptyList(),
    val logoUrl: String = "",
    val isActive: Boolean = true,
    val verificationEnabled: Boolean = true
)

fun maskStudentId(studentId: String?): String {
    val clean = studentId?.trim().orEmpty()
    if (clean.isEmpty()) return "Not provided"
    if (clean.length <= 4) return "****"
    val visibleTail = clean.takeLast(4)
    return "*".repeat((clean.length - 4).coerceAtMost(8)) + visibleTail
}
