package com.example.campusflow.data.model

import com.example.campusflow.data.sync.SyncSource

data class UniTeacherSummary(
    val id: String,
    val employeeId: String,
    val fullName: String,
    val email: String,
    val designation: String,
    val departmentId: String = "",
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniStudentSummary(
    val id: String,
    val studentId: String,
    val fullName: String,
    val email: String,
    val program: String = "",
    val semesterLabel: String = "",
    val status: String = "ACTIVE",
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniCourse(
    val courseId: String,
    val externalCourseId: String = "",
    val courseCode: String,
    val courseName: String,
    val departmentId: String = "",
    val departmentName: String = "",
    val semesterLabel: String = "",
    val credits: Int = 4,
    val duration: String = "",
    val description: String = "",
    val section: String = "A",
    val assignedTeachers: List<UniTeacherSummary> = emptyList(),
    val enrolledStudents: List<UniStudentSummary> = emptyList(),
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniAttendanceRecord(
    val attendanceId: String,
    val studentId: String,
    val courseId: String,
    val courseLabel: String,
    val sessionDate: String,
    val status: String, // PRESENT | ABSENT | LATE
    val markedByName: String,
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class SubjectAttendanceSummary(
    val courseId: String,
    val courseLabel: String,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val totalClasses: Int,
    val percentage: Double
)

data class UniAssignment(
    val assignmentId: String,
    val courseId: String,
    val courseLabel: String,
    val teacherName: String,
    val title: String,
    val description: String,
    val dueDate: String,
    val maxMarks: Int,
    val attachmentUrl: String = "",
    val isOverdue: Boolean = false,
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniExamResult(
    val resultId: String,
    val studentId: String,
    val courseId: String,
    val courseLabel: String,
    val semesterLabel: String,
    val examType: String,
    val marksObtained: Double,
    val maxMarks: Double,
    val percentage: Double,
    val grade: String,
    val publishedAt: String,
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniTimetableSlot(
    val slotId: String,
    val courseId: String,
    val courseLabel: String,
    val teacherName: String,
    val dayOfWeek: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val section: String = "A",
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniAnnouncement(
    val announcementId: String,
    val title: String,
    val body: String,
    val category: String,
    val courseId: String? = null,
    val courseLabel: String? = null,
    val departmentId: String? = null,
    val attachmentUrl: String = "",
    val publishedAt: String = "",
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniAcademicResource(
    val resourceId: String,
    val title: String,
    val description: String,
    val resourceType: String,
    val fileUrl: String,
    val publishedBy: String,
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class UniQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctOptionIndex: Int,
    val marks: Int = 1
)

data class UniCourseQuiz(
    val quizId: String,
    val courseId: String,
    val courseLabel: String,
    val title: String,
    val durationMinutes: Int,
    val totalMarks: Int,
    val questions: List<UniQuizQuestion>,
    val isPublished: Boolean = true,
    val createdByName: String = "",
    val source: SyncSource = SyncSource.CAMPUSFLOW
)

data class StudentAcademicWorkspace(
    val universityName: String,
    val universityLogoUrl: String,
    val departmentName: String,
    val semesterLabel: String,
    val studentIdLabel: String,
    val courses: List<UniCourse>,
    val overallAttendancePercentage: Double,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val totalClasses: Int,
    val subjectAttendance: List<SubjectAttendanceSummary>,
    val attendanceRecords: List<UniAttendanceRecord>,
    val assignments: List<UniAssignment>,
    val results: List<UniExamResult>,
    val overallAveragePercentage: Double,
    val timetable: List<UniTimetableSlot>,
    val todaysTimetable: List<UniTimetableSlot>,
    val announcements: List<UniAnnouncement>,
    val resources: List<UniAcademicResource>,
    val courseQuizzes: List<UniCourseQuiz>,
    val erpDiagnosticMessage: String? = null
)

data class TeacherAcademicWorkspace(
    val universityName: String,
    val universityLogoUrl: String,
    val employeeIdLabel: String,
    val departmentName: String,
    val assignedCourses: List<UniCourse>,
    val totalEnrolledStudents: Int,
    val attendanceHistory: List<UniAttendanceRecord>,
    val assignments: List<UniAssignment>,
    val results: List<UniExamResult>,
    val timetable: List<UniTimetableSlot>,
    val todaysTimetable: List<UniTimetableSlot>,
    val quizzes: List<UniCourseQuiz>,
    val announcements: List<UniAnnouncement>,
    val erpDiagnosticMessage: String? = null
)
