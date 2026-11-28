package com.example.campusflow.data.remote.erp

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit contract matching every implemented endpoint in `mock-erp-api/app/routers/erp.py`
 * and `mock-erp-api/app/main.py`.
 */
interface ErpApiService {

    @GET("health")
    suspend fun getHealth(): ErpHealthResponse

    @GET("api/v1/university")
    suspend fun getUniversityInfo(): ErpUniversityInfoResponse

    @GET("api/v1/departments")
    suspend fun getDepartments(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpDepartmentDto>

    @GET("api/v1/semesters")
    suspend fun getSemesters(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpSemesterDto>

    @GET("api/v1/students")
    suspend fun getStudents(
        @Query("department_id") departmentId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("course_id") courseId: String? = null,
        @Query("student_id") studentId: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpStudentDto>

    @GET("api/v1/students/{student_id}")
    suspend fun getStudentById(
        @Path("student_id") studentId: String
    ): ErpStudentDto

    @GET("api/v1/faculty")
    suspend fun getFaculty(
        @Query("department_id") departmentId: String? = null,
        @Query("course_id") courseId: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpFacultyDto>

    @GET("api/v1/faculty/{faculty_id}")
    suspend fun getFacultyById(
        @Path("faculty_id") facultyId: String
    ): ErpFacultyDto

    @GET("api/v1/courses")
    suspend fun getCourses(
        @Query("department_id") departmentId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("teacher_id") teacherId: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpCourseDto>

    @GET("api/v1/courses/{course_id}")
    suspend fun getCourseById(
        @Path("course_id") courseId: String
    ): ErpCourseDetailDto

    @GET("api/v1/enrollments")
    suspend fun getEnrollments(
        @Query("student_id") studentId: String? = null,
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpPaginatedResponse<ErpEnrollmentDto>

    @GET("api/v1/course-assignments")
    suspend fun getCourseAssignments(
        @Query("course_id") courseId: String? = null,
        @Query("faculty_id") facultyId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpPaginatedResponse<ErpTeacherCourseAssignmentDto>

    @GET("api/v1/attendance")
    suspend fun getAttendance(
        @Query("student_id") studentId: String? = null,
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpPaginatedResponse<ErpAttendanceDto>

    @GET("api/v1/attendance/{student_id}")
    suspend fun getStudentAttendance(
        @Path("student_id") studentId: String,
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpStudentAttendanceResponse

    @GET("api/v1/assignments")
    suspend fun getAssignments(
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("teacher_id") teacherId: String? = null,
        @Query("due_after") dueAfter: String? = null,
        @Query("due_before") dueBefore: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpAssignmentDto>

    @GET("api/v1/results")
    suspend fun getResults(
        @Query("student_id") studentId: String? = null,
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("exam_type") examType: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpPaginatedResponse<ErpResultDto>

    @GET("api/v1/results/{student_id}")
    suspend fun getStudentResults(
        @Path("student_id") studentId: String,
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("exam_type") examType: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpStudentResultsResponse

    @GET("api/v1/timetable")
    suspend fun getTimetable(
        @Query("course_id") courseId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("teacher_id") teacherId: String? = null,
        @Query("day_of_week") dayOfWeek: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100
    ): ErpPaginatedResponse<ErpTimetableSlotDto>

    @GET("api/v1/announcements")
    suspend fun getAnnouncements(
        @Query("course_id") courseId: String? = null,
        @Query("department_id") departmentId: String? = null,
        @Query("semester_id") semesterId: String? = null,
        @Query("date_from") dateFrom: String? = null,
        @Query("date_to") dateTo: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 50
    ): ErpPaginatedResponse<ErpAnnouncementDto>
}
