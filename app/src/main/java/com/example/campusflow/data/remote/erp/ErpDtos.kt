package com.example.campusflow.data.remote.erp

import com.google.gson.annotations.SerializedName

data class ErpErrorResponse(
    val error: Boolean = true,
    @SerializedName("status_code") val statusCode: Int = 0,
    val detail: String? = null
)

data class ErpHealthResponse(
    val status: String = "",
    val service: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("university_name") val universityName: String = ""
)

data class ErpUniversityCountsDto(
    val departments: Int = 0,
    val semesters: Int = 0,
    val courses: Int = 0,
    val faculty: Int = 0,
    val students: Int = 0,
    val enrollments: Int = 0
)

data class ErpUniversityInfoResponse(
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("university_name") val universityName: String = "",
    @SerializedName("institution_code") val institutionCode: String = "",
    val source: String = "EXTERNAL",
    @SerializedName("source_system") val sourceSystem: String = "",
    val counts: ErpUniversityCountsDto = ErpUniversityCountsDto()
)

data class ErpPaginatedResponse<T>(
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("university_name") val universityName: String = "",
    val page: Int = 1,
    @SerializedName("page_size") val pageSize: Int = 25,
    val total: Int = 0,
    @SerializedName("total_pages") val totalPages: Int = 1,
    val items: List<T> = emptyList()
)

data class ErpDepartmentDto(
    @SerializedName("department_id") val departmentId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("department_code") val departmentCode: String = "",
    @SerializedName("department_name") val departmentName: String = "",
    val description: String = "",
    @SerializedName("is_active") val isActive: Boolean = true,
    val source: String = "EXTERNAL",
    @SerializedName("source_system") val sourceSystem: String = "",
    @SerializedName("external_record_id") val externalRecordId: String = ""
)

data class ErpSemesterDto(
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    val name: String = "",
    @SerializedName("academic_year") val academicYear: String = "",
    @SerializedName("term_number") val termNumber: Int = 1,
    @SerializedName("start_date") val startDate: String = "",
    @SerializedName("end_date") val endDate: String = "",
    @SerializedName("is_current") val isCurrent: Boolean = false
)

data class ErpFacultyDto(
    @SerializedName("faculty_id") val facultyId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("employee_id") val employeeId: String = "",
    @SerializedName("full_name") val fullName: String = "",
    val email: String = "",
    @SerializedName("department_id") val departmentId: String = "",
    val designation: String = "",
    val role: String = "TEACHER",
    @SerializedName("is_active") val isActive: Boolean = true,
    val source: String = "EXTERNAL",
    @SerializedName("source_system") val sourceSystem: String = "",
    @SerializedName("external_record_id") val externalRecordId: String = ""
)

data class ErpCourseDto(
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("department_id") val departmentId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("course_code") val courseCode: String = "",
    @SerializedName("course_name") val courseName: String = "",
    val credits: Int = 4,
    val duration: String = "",
    val description: String = "",
    @SerializedName("is_active") val isActive: Boolean = true,
    val source: String = "EXTERNAL",
    @SerializedName("source_system") val sourceSystem: String = "",
    @SerializedName("external_record_id") val externalRecordId: String = ""
)

data class ErpCourseDetailDto(
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("department_id") val departmentId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("course_code") val courseCode: String = "",
    @SerializedName("course_name") val courseName: String = "",
    val credits: Int = 4,
    val duration: String = "",
    val description: String = "",
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("assigned_teachers") val assignedTeachers: List<ErpFacultyDto> = emptyList(),
    @SerializedName("enrolled_student_count") val enrolledStudentCount: Int = 0
)

data class ErpStudentDto(
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("institutional_id") val institutionalId: String = "",
    @SerializedName("full_name") val fullName: String = "",
    val email: String = "",
    @SerializedName("department_id") val departmentId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("semester_number") val semesterNumber: Int = 1,
    val program: String = "",
    @SerializedName("enrollment_year") val enrollmentYear: Int = 2026,
    val status: String = "ACTIVE",
    val source: String = "EXTERNAL",
    @SerializedName("source_system") val sourceSystem: String = "",
    @SerializedName("external_record_id") val externalRecordId: String = ""
)

data class ErpEnrollmentDto(
    @SerializedName("enrollment_id") val enrollmentId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    val section: String = "A",
    val status: String = "ENROLLED"
)

data class ErpTeacherCourseAssignmentDto(
    @SerializedName("assignment_link_id") val assignmentLinkId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("faculty_id") val facultyId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    val section: String = "A",
    @SerializedName("is_primary") val isPrimary: Boolean = true
)

data class ErpAttendanceDto(
    @SerializedName("attendance_id") val attendanceId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("marked_by_faculty_id") val markedByFacultyId: String = "",
    @SerializedName("session_date") val sessionDate: String = "",
    val status: String = ""
)

data class ErpStudentAttendanceResponse(
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("present_count") val presentCount: Int = 0,
    @SerializedName("absent_count") val absentCount: Int = 0,
    @SerializedName("late_count") val lateCount: Int = 0,
    @SerializedName("attendance_percentage") val attendancePercentage: Double = 0.0,
    val total: Int = 0,
    val items: List<ErpAttendanceDto> = emptyList()
)

data class ErpAssignmentDto(
    @SerializedName("assignment_id") val assignmentId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("faculty_id") val facultyId: String = "",
    val title: String = "",
    val description: String = "",
    @SerializedName("due_date") val dueDate: String = "",
    @SerializedName("max_marks") val maxMarks: Int = 100,
    @SerializedName("attachment_url") val attachmentUrl: String = ""
)

data class ErpResultDto(
    @SerializedName("result_id") val resultId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("exam_type") val examType: String = "",
    @SerializedName("marks_obtained") val marksObtained: Double = 0.0,
    @SerializedName("max_marks") val maxMarks: Double = 100.0,
    val grade: String = "",
    @SerializedName("published_at") val publishedAt: String = ""
)

data class ErpStudentResultsResponse(
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("average_percentage") val averagePercentage: Double = 0.0,
    val total: Int = 0,
    val items: List<ErpResultDto> = emptyList()
)

data class ErpTimetableSlotDto(
    @SerializedName("slot_id") val slotId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    @SerializedName("course_id") val courseId: String = "",
    @SerializedName("semester_id") val semesterId: String = "",
    @SerializedName("faculty_id") val facultyId: String = "",
    @SerializedName("day_of_week") val dayOfWeek: String = "",
    @SerializedName("start_time") val startTime: String = "",
    @SerializedName("end_time") val endTime: String = "",
    val room: String = "",
    val section: String = "A"
)

data class ErpAnnouncementDto(
    @SerializedName("announcement_id") val announcementId: String = "",
    @SerializedName("university_id") val universityId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "NOTICE",
    @SerializedName("department_id") val departmentId: String? = null,
    @SerializedName("course_id") val courseId: String? = null,
    @SerializedName("semester_id") val semesterId: String? = null,
    @SerializedName("author_faculty_id") val authorFacultyId: String? = null,
    @SerializedName("attachment_url") val attachmentUrl: String = "",
    @SerializedName("published_at") val publishedAt: String = ""
)
