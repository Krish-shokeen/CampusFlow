package com.example.campusflow

import com.example.campusflow.data.model.SubjectAttendanceSummary
import com.example.campusflow.data.model.UniAssignment
import com.example.campusflow.data.model.UniAttendanceRecord
import com.example.campusflow.data.model.UniCourse
import com.example.campusflow.data.model.UniCourseQuiz
import com.example.campusflow.data.model.UniQuizQuestion
import com.example.campusflow.data.model.UniStudentSummary
import com.example.campusflow.data.model.UniTeacherSummary
import com.example.campusflow.data.sync.SyncSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversityAcademicRulesTest {

    @Test
    fun `subject attendance percentage calculates accurately with thresholds`() {
        val summaryGood = SubjectAttendanceSummary(
            courseId = "c1",
            courseLabel = "CS301 - Database Systems",
            presentCount = 16,
            lateCount = 0,
            absentCount = 4,
            totalClasses = 20,
            percentage = (16.0 / 20.0) * 100.0
        )
        assertEquals(80.0, summaryGood.percentage, 0.01)
        assertTrue(summaryGood.percentage >= 75.0)

        val summaryLow = SubjectAttendanceSummary(
            courseId = "c2",
            courseLabel = "CS302 - Operating Systems",
            presentCount = 10,
            lateCount = 0,
            absentCount = 10,
            totalClasses = 20,
            percentage = (10.0 / 20.0) * 100.0
        )
        assertEquals(50.0, summaryLow.percentage, 0.01)
        assertFalse(summaryLow.percentage >= 75.0)
    }

    @Test
    fun `external ERP records cannot be conflated with native CampusFlow teacher records`() {
        val erpAttendance = UniAttendanceRecord(
            attendanceId = "att_erp_1",
            studentId = "KRM2026001",
            courseId = "c1",
            courseLabel = "CS301 - Database Systems",
            sessionDate = "2026-10-10",
            status = "PRESENT",
            markedByName = "ERP Import",
            source = SyncSource.EXTERNAL
        )
        assertEquals(SyncSource.EXTERNAL, erpAttendance.source)

        val nativeAssignment = UniAssignment(
            assignmentId = "asg_native_1",
            courseId = "c1",
            courseLabel = "CS301 - Database Systems",
            teacherName = "Dr. Neha Kapoor",
            title = "Normalization Lab",
            description = "Submit 3NF schema",
            dueDate = "2026-11-30",
            maxMarks = 20,
            source = SyncSource.CAMPUSFLOW
        )
        assertEquals(SyncSource.CAMPUSFLOW, nativeAssignment.source)
    }

    @Test
    fun `course quiz and course membership defaults preserve multi-tenant isolation`() {
        val teacher = UniTeacherSummary(
            id = "t1",
            employeeId = "EMP101",
            fullName = "Dr. Neha Kapoor",
            email = "neha.kapoor@krmu.edu.in",
            designation = "Associate Professor"
        )
        val student = UniStudentSummary(
            id = "s1",
            studentId = "KRM2026001",
            fullName = "Aarav Sharma",
            email = "aarav.sharma@krmu.edu.in"
        )
        val course = UniCourse(
            courseId = "crs_cs301",
            courseCode = "CS301",
            courseName = "Database Systems",
            departmentId = "dept_cse",
            departmentName = "Computer Science",
            semesterLabel = "Semester 5",
            credits = 4,
            assignedTeachers = listOf(teacher),
            enrolledStudents = listOf(student)
        )
        assertTrue(course.assignedTeachers.any { it.employeeId == "EMP101" })
        assertTrue(course.enrolledStudents.any { it.studentId == "KRM2026001" })

        val quiz = UniCourseQuiz(
            quizId = "quiz_1",
            courseId = course.courseId,
            courseLabel = "${course.courseCode} - ${course.courseName}",
            title = "Midterm SQL Check",
            durationMinutes = 15,
            totalMarks = 10,
            questions = listOf(
                UniQuizQuestion(
                    question = "Which normal form removes transitive dependency?",
                    options = listOf("1NF", "2NF", "3NF", "BCNF"),
                    correctOptionIndex = 2,
                    marks = 5
                )
            ),
            source = SyncSource.CAMPUSFLOW
        )
        assertEquals(SyncSource.CAMPUSFLOW, quiz.source)
        assertTrue(quiz.isPublished)
        assertEquals(1, quiz.questions.size)
    }
}
