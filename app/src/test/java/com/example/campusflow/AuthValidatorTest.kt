package com.example.campusflow

import com.example.campusflow.data.model.AccountType
import com.example.campusflow.data.model.UserRole
import com.example.campusflow.data.model.VerificationStatus
import com.example.campusflow.data.model.maskStudentId
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.remote.AuthValidator
import com.example.campusflow.data.repository.StatisticsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun validEmail_returnsNull() {
        assertNull(AuthValidator.validateEmail("student@example.edu"))
        assertNull(AuthValidator.validateEmail("  alice.smith+cs@example.com  "))
    }

    @Test
    fun invalidEmail_returnsError() {
        assertNotNull(AuthValidator.validateEmail(""))
        assertNotNull(AuthValidator.validateEmail("not-an-email"))
        assertNotNull(AuthValidator.validateEmail("user@domain"))
    }

    @Test
    fun strongPassword_returnsNull() {
        assertNull(AuthValidator.validatePassword("Campus2026"))
        assertNull(AuthValidator.validatePassword("Pass1234!"))
    }

    @Test
    fun weakPassword_returnsError() {
        assertNotNull(AuthValidator.validatePassword(""))
        assertNotNull(AuthValidator.validatePassword("short1"))
        assertNotNull(AuthValidator.validatePassword("onlyletters"))
        assertNotNull(AuthValidator.validatePassword("12345678"))
    }

    @Test
    fun personalRegistrationValidation_checksAllFieldsAndPasswordMatch() {
        assertNull(
            AuthValidator.validateRegistration(
                fullName = "Aarav Sharma",
                email = "aarav@example.com",
                password = "Password123",
                confirmPassword = "Password123"
            )
        )
        assertNotNull(
            AuthValidator.validateRegistration(
                fullName = "A",
                email = "aarav@example.com",
                password = "Password123",
                confirmPassword = "Password123"
            )
        )
        assertNotNull(
            AuthValidator.validateRegistration(
                fullName = "Aarav Sharma",
                email = "aarav@example.com",
                password = "Password123",
                confirmPassword = "DifferentPassword123"
            )
        )
    }

    @Test
    fun universityRegistrationValidation_requiresUniversityAndStudentId() {
        assertNull(
            AuthValidator.validateUniversityRegistration(
                fullName = "Priya Nair",
                email = "priya@example.com",
                password = "Password123",
                confirmPassword = "Password123",
                universityId = "uni_01",
                universityName = "Example Institute of Technology",
                studentId = "EIT2026042",
                universityEmail = "priya@eit.edu"
            )
        )
        assertNotNull(
            AuthValidator.validateUniversityRegistration(
                fullName = "Priya Nair",
                email = "priya@example.com",
                password = "Password123",
                confirmPassword = "Password123",
                universityId = null,
                universityName = null,
                studentId = "EIT2026042"
            )
        )
        assertNotNull(
            AuthValidator.validateUniversityRegistration(
                fullName = "Priya Nair",
                email = "priya@example.com",
                password = "Password123",
                confirmPassword = "Password123",
                universityId = "uni_01",
                universityName = "Example Institute of Technology",
                studentId = ""
            )
        )
        assertNotNull(
            AuthValidator.validateUniversityRegistration(
                fullName = "Priya Nair",
                email = "priya@example.com",
                password = "Password123",
                confirmPassword = "Password123",
                universityId = "uni_01",
                universityName = "Example Institute of Technology",
                studentId = "EIT2026042",
                universityEmail = "invalid-email"
            )
        )
    }

    @Test
    fun loginValidation_checksEmailAndNonEmptyPassword() {
        assertNull(AuthValidator.validateLogin("user@example.com", "anypass"))
        assertNotNull(AuthValidator.validateLogin("bad", "anypass"))
        assertNotNull(AuthValidator.validateLogin("user@example.com", ""))
    }

    @Test
    fun freshUserProfile_hasNoPrefilledValuesAndMasksStudentId() {
        val freshPersonal = UserProfile()
        assertEquals("", freshPersonal.fullName)
        assertEquals("", freshPersonal.email)
        assertEquals(AccountType.PERSONAL, freshPersonal.accountType)
        assertEquals(VerificationStatus.NOT_REQUIRED, freshPersonal.verificationStatus)
        assertNull(freshPersonal.universityId)
        assertNull(freshPersonal.universityName)
        assertNull(freshPersonal.studentId)
        assertFalse(freshPersonal.isUniversityAccount)

        assertEquals("*******9012", maskStudentId("STU20269012"))
        assertEquals("****", maskStudentId("1234"))

        val pendingUni = UserProfile(
            fullName = "Test User",
            accountType = AccountType.UNIVERSITY,
            universityId = "uni_1",
            universityName = "State University",
            studentId = "SU2026001",
            verificationStatus = VerificationStatus.PENDING
        )
        assertTrue(pendingUni.isUniversityAccount)
        assertFalse(pendingUni.isUniversityVerified)
        assertEquals("*****6001", pendingUni.maskedStudentId)
    }

    @Test
    fun freshAccountStatistics_areAllZero() {
        val stats = StatisticsRepository.computeStatistics(
            tasks = emptyList(),
            assignments = emptyList(),
            attendance = emptyList(),
            quizzes = emptyList(),
            sessions = emptyList()
        )
        assertEquals(0, stats.totalTasks)
        assertEquals(0, stats.completedTasks)
        assertEquals(0, stats.totalAssignments)
        assertEquals(0, stats.totalClasses)
        assertEquals(0, stats.totalQuizzesAttempted)
        assertEquals(0, stats.totalStudyMinutes)
        assertEquals(0, stats.weeklyProductivityScore)
    }

    @Test
    fun universityStudentAccessPolicy_enforcesAllVerificationAndIsolationChecks() {
        // Valid verified student passes
        assertNull(
            AuthValidator.evaluateUniversityStudentAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.STUDENT,
                docUniversityId = "krm001",
                selectedUniversityId = "krm001",
                universityIsActive = true,
                verificationStatus = VerificationStatus.VERIFIED,
                verificationMessage = null,
                universityAccessSuspended = false,
                isActive = true
            )
        )

        // Personal account attempting University Student login fails
        assertTrue(
            AuthValidator.evaluateUniversityStudentAccess(
                accountExists = true,
                accountType = AccountType.PERSONAL,
                role = UserRole.STUDENT,
                docUniversityId = null,
                selectedUniversityId = "krm001",
                universityIsActive = true,
                verificationStatus = VerificationStatus.NOT_REQUIRED,
                verificationMessage = null,
                universityAccessSuspended = false,
                isActive = true
            )!!.contains("Incorrect account type")
        )

        // Unverified student fails cleanly
        assertTrue(
            AuthValidator.evaluateUniversityStudentAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.STUDENT,
                docUniversityId = "krm001",
                selectedUniversityId = "krm001",
                universityIsActive = true,
                verificationStatus = VerificationStatus.PENDING,
                verificationMessage = null,
                universityAccessSuspended = false,
                isActive = true
            )!!.contains("pending verification", ignoreCase = true)
        )

        // Suspended student fails cleanly
        assertTrue(
            AuthValidator.evaluateUniversityStudentAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.STUDENT,
                docUniversityId = "krm001",
                selectedUniversityId = "krm001",
                universityIsActive = true,
                verificationStatus = VerificationStatus.VERIFIED,
                verificationMessage = "Disciplinary hold",
                universityAccessSuspended = true,
                isActive = true
            )!!.contains("suspended", ignoreCase = true)
        )

        // Inactive university fails cleanly
        assertTrue(
            AuthValidator.evaluateUniversityStudentAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.STUDENT,
                docUniversityId = "krm001",
                selectedUniversityId = "krm001",
                universityIsActive = false,
                verificationStatus = VerificationStatus.VERIFIED,
                verificationMessage = null,
                universityAccessSuspended = false,
                isActive = true
            )!!.contains("inactive", ignoreCase = true)
        )
    }

    @Test
    fun universityStaffAccessPolicy_blocksStudentsAndCrossUniversityLogins() {
        // Active teacher passes
        assertNull(
            AuthValidator.evaluateUniversityStaffAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.TEACHER,
                docUniversityId = "krm001",
                selectedUniversityId = "krm001",
                universityIsActive = true,
                universityAccessSuspended = false,
                isActive = true
            )
        )

        // Student cannot gain teacher access even via Teacher Login
        assertTrue(
            AuthValidator.evaluateUniversityStaffAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.STUDENT,
                docUniversityId = "krm001",
                selectedUniversityId = "krm001",
                universityIsActive = true,
                universityAccessSuspended = false,
                isActive = true
            )!!.contains("Access denied", ignoreCase = true)
        )

        // Cross-university mismatch blocked
        assertTrue(
            AuthValidator.evaluateUniversityStaffAccess(
                accountExists = true,
                accountType = AccountType.UNIVERSITY,
                role = UserRole.TEACHER,
                docUniversityId = "krm001",
                selectedUniversityId = "other-uni",
                universityIsActive = true,
                universityAccessSuspended = false,
                isActive = true
            )!!.contains("does not belong", ignoreCase = true)
        )
    }
}
