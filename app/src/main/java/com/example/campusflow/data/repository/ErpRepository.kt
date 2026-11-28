package com.example.campusflow.data.repository

import com.example.campusflow.data.preferences.ErpConnectionConfig
import com.example.campusflow.data.preferences.ErpPreferencesRepository
import com.example.campusflow.data.remote.erp.ErpAnnouncementDto
import com.example.campusflow.data.remote.erp.ErpApiService
import com.example.campusflow.data.remote.erp.ErpAssignmentDto
import com.example.campusflow.data.remote.erp.ErpAttendanceDto
import com.example.campusflow.data.remote.erp.ErpClientFactory
import com.example.campusflow.data.remote.erp.ErpCourseDetailDto
import com.example.campusflow.data.remote.erp.ErpCourseDto
import com.example.campusflow.data.remote.erp.ErpDepartmentDto
import com.example.campusflow.data.remote.erp.ErpEnrollmentDto
import com.example.campusflow.data.remote.erp.ErpFacultyDto
import com.example.campusflow.data.remote.erp.ErpHealthResponse
import com.example.campusflow.data.remote.erp.ErpResultDto
import com.example.campusflow.data.remote.erp.ErpSemesterDto
import com.example.campusflow.data.remote.erp.ErpStudentDto
import com.example.campusflow.data.remote.erp.ErpTimetableSlotDto
import com.example.campusflow.data.remote.erp.ErpUniversityInfoResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class ErpConnectionDiagnosticResult(
    val health: ErpHealthResponse,
    val universityInfo: ErpUniversityInfoResponse,
    val studentsPreview: List<ErpStudentDto>,
    val facultyPreview: List<ErpFacultyDto>,
    val coursesPreview: List<ErpCourseDto>,
    val departments: List<ErpDepartmentDto>,
    val semesters: List<ErpSemesterDto>
)

data class EnrolledCourseWithTeachers(
    val course: ErpCourseDetailDto,
    val section: String
)

data class StudentErpAcademicFeed(
    val student: ErpStudentDto?,
    val enrolledCourses: List<EnrolledCourseWithTeachers>,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val attendancePercentage: Double,
    val attendanceRecords: List<ErpAttendanceDto>,
    val assignments: List<ErpAssignmentDto>,
    val resultsAveragePercentage: Double,
    val results: List<ErpResultDto>,
    val timetable: List<ErpTimetableSlotDto>,
    val announcements: List<ErpAnnouncementDto>,
    val courseNameById: Map<String, String>,
    val teacherNameById: Map<String, String>
)

data class TeacherCourseRoster(
    val course: ErpCourseDetailDto,
    val sections: List<String>,
    val enrolledStudents: List<ErpStudentDto>
)

data class TeacherErpAcademicFeed(
    val faculty: ErpFacultyDto?,
    val assignedCourses: List<TeacherCourseRoster>,
    val announcements: List<ErpAnnouncementDto>
)

class ErpRepository(
    private val erpPreferencesRepository: ErpPreferencesRepository,
    private val clientFactory: ErpClientFactory
) {

    val configFlow: Flow<ErpConnectionConfig> = erpPreferencesRepository.configFlow

    suspend fun getConfiguredBaseUrl(): String = erpPreferencesRepository.getCurrentConfig().baseUrl

    suspend fun saveConnectionSettings(baseUrl: String, bearerToken: String) {
        erpPreferencesRepository.updateEndpointConfig(baseUrl, bearerToken)
        clientFactory.updateToken(bearerToken)
    }

    private suspend fun activeService(): ErpApiService {
        val cfg = erpPreferencesRepository.getCurrentConfig()
        clientFactory.updateToken(cfg.bearerToken)
        return clientFactory.getService(cfg.baseUrl)
    }

    private suspend fun <T> executeApi(
        endpointLabel: String,
        block: suspend (ErpApiService) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            val api = activeService()
            val response = block(api)
            erpPreferencesRepository.recordSuccessfulRequest(endpointLabel)
            Result.success(response)
        } catch (t: Throwable) {
            Result.failure(clientFactory.mapException(t))
        }
    }

    suspend fun testConnectionAndDiagnostics(): Result<ErpConnectionDiagnosticResult> =
        executeApi("GET /health & /api/v1/university") { api ->
            val health = api.getHealth()
            val uni = api.getUniversityInfo()
            val depts = api.getDepartments(page = 1, pageSize = 50).items
            val sems = api.getSemesters(page = 1, pageSize = 50).items
            val students = api.getStudents(page = 1, pageSize = 50).items
            val faculty = api.getFaculty(page = 1, pageSize = 50).items
            val courses = api.getCourses(page = 1, pageSize = 50).items
            ErpConnectionDiagnosticResult(
                health = health,
                universityInfo = uni,
                studentsPreview = students,
                facultyPreview = faculty,
                coursesPreview = courses,
                departments = depts,
                semesters = sems
            )
        }

    suspend fun fetchStudents(search: String? = null, courseId: String? = null) =
        executeApi("GET /api/v1/students") { api ->
            api.getStudents(search = search?.ifBlank { null }, courseId = courseId, page = 1, pageSize = 50)
        }

    suspend fun fetchFaculty(search: String? = null) =
        executeApi("GET /api/v1/faculty") { api ->
            api.getFaculty(search = search?.ifBlank { null }, page = 1, pageSize = 50)
        }

    suspend fun fetchCourses() =
        executeApi("GET /api/v1/courses") { api ->
            api.getCourses(page = 1, pageSize = 50)
        }

    suspend fun fetchAttendanceRecords(studentId: String? = null, courseId: String? = null) =
        executeApi("GET /api/v1/attendance") { api ->
            api.getAttendance(studentId = studentId, courseId = courseId, page = 1, pageSize = 100)
        }

    suspend fun fetchAssignments(courseId: String? = null) =
        executeApi("GET /api/v1/assignments") { api ->
            api.getAssignments(courseId = courseId, page = 1, pageSize = 50)
        }

    /**
     * Loads read-only live ERP academic data for a student using Phase 2A endpoints.
     * Matches by institutional Student ID first, then falls back to email search.
     */
    suspend fun fetchStudentAcademicFeed(
        studentIdOrInstitutionalId: String?,
        studentEmail: String?
    ): Result<StudentErpAcademicFeed> = executeApi("Student ERP Academic Feed") { api ->
        val student = resolveStudent(api, studentIdOrInstitutionalId, studentEmail)
            ?: return@executeApi StudentErpAcademicFeed(
                student = null,
                enrolledCourses = emptyList(),
                presentCount = 0,
                absentCount = 0,
                lateCount = 0,
                attendancePercentage = 0.0,
                attendanceRecords = emptyList(),
                assignments = emptyList(),
                resultsAveragePercentage = 0.0,
                results = emptyList(),
                timetable = emptyList(),
                announcements = api.getAnnouncements(page = 1, pageSize = 25).items,
                courseNameById = emptyMap(),
                teacherNameById = emptyMap()
            )

        val enrollments: List<ErpEnrollmentDto> =
            api.getEnrollments(studentId = student.studentId, page = 1, pageSize = 100).items
        val enrolledCourseIds = enrollments.map { it.courseId }.toSet()

        val courseDetails = enrollments.mapNotNull { enr ->
            runCatching {
                EnrolledCourseWithTeachers(
                    course = api.getCourseById(enr.courseId),
                    section = enr.section
                )
            }.getOrNull()
        }

        val allFaculty = api.getFaculty(page = 1, pageSize = 100).items
        val teacherNameMap = allFaculty.associate { it.facultyId to "${it.fullName} (${it.designation})" }
        val courseNameMap = courseDetails.associate {
            it.course.courseId to "${it.course.courseCode} · ${it.course.courseName}"
        }

        val attendanceResp = api.getStudentAttendance(student.studentId, page = 1, pageSize = 100)
        val resultsResp = api.getStudentResults(student.studentId, page = 1, pageSize = 100)

        val assignments = api.getAssignments(page = 1, pageSize = 100).items
            .filter { it.courseId in enrolledCourseIds }
        val timetable = api.getTimetable(page = 1, pageSize = 100).items
            .filter { it.courseId in enrolledCourseIds }
        val announcements = api.getAnnouncements(
            departmentId = student.departmentId,
            page = 1,
            pageSize = 50
        ).items.filter { it.courseId == null || it.courseId in enrolledCourseIds }

        StudentErpAcademicFeed(
            student = student,
            enrolledCourses = courseDetails,
            presentCount = attendanceResp.presentCount,
            absentCount = attendanceResp.absentCount,
            lateCount = attendanceResp.lateCount,
            attendancePercentage = attendanceResp.attendancePercentage,
            attendanceRecords = attendanceResp.items,
            assignments = assignments,
            resultsAveragePercentage = resultsResp.averagePercentage,
            results = resultsResp.items,
            timetable = timetable,
            announcements = announcements,
            courseNameById = courseNameMap,
            teacherNameById = teacherNameMap
        )
    }

    /**
     * Loads read-only live ERP courses & enrolled students for a teacher.
     */
    suspend fun fetchTeacherAcademicFeed(
        employeeId: String?,
        email: String?
    ): Result<TeacherErpAcademicFeed> = executeApi("Teacher ERP Academic Feed") { api ->
        val faculty = resolveFaculty(api, employeeId, email)
            ?: return@executeApi TeacherErpAcademicFeed(
                faculty = null,
                assignedCourses = emptyList(),
                announcements = api.getAnnouncements(page = 1, pageSize = 25).items
            )

        val links = api.getCourseAssignments(facultyId = faculty.facultyId, page = 1, pageSize = 100).items
        val sectionsByCourse = links.groupBy { it.courseId }.mapValues { entry ->
            entry.value.map { it.section }.distinct()
        }

        val courseRosters = sectionsByCourse.keys.mapNotNull { courseId ->
            runCatching {
                val detail = api.getCourseById(courseId)
                val enrolledStudents = api.getStudents(courseId = courseId, page = 1, pageSize = 100).items
                TeacherCourseRoster(
                    course = detail,
                    sections = sectionsByCourse[courseId].orEmpty(),
                    enrolledStudents = enrolledStudents
                )
            }.getOrNull()
        }

        val announcements = api.getAnnouncements(departmentId = faculty.departmentId, page = 1, pageSize = 50).items

        TeacherErpAcademicFeed(
            faculty = faculty,
            assignedCourses = courseRosters,
            announcements = announcements
        )
    }

    private suspend fun resolveStudent(
        api: ErpApiService,
        studentIdOrInstitutionalId: String?,
        email: String?
    ): ErpStudentDto? {
        val cleanId = studentIdOrInstitutionalId?.trim().orEmpty()
        if (cleanId.isNotEmpty()) {
            val direct = runCatching { api.getStudentById(cleanId) }.getOrNull()
            if (direct != null) return direct
            val byQuery = api.getStudents(search = cleanId, page = 1, pageSize = 5).items.firstOrNull()
            if (byQuery != null) return byQuery
        }
        val cleanEmail = email?.trim().orEmpty()
        if (cleanEmail.isNotEmpty()) {
            return api.getStudents(search = cleanEmail, page = 1, pageSize = 5).items.firstOrNull()
        }
        return null
    }

    private suspend fun resolveFaculty(
        api: ErpApiService,
        employeeId: String?,
        email: String?
    ): ErpFacultyDto? {
        val cleanId = employeeId?.trim().orEmpty()
        if (cleanId.isNotEmpty()) {
            val direct = runCatching { api.getFacultyById(cleanId) }.getOrNull()
            if (direct != null) return direct
            val bySearch = api.getFaculty(search = cleanId, page = 1, pageSize = 5).items.firstOrNull()
            if (bySearch != null) return bySearch
        }
        val cleanEmail = email?.trim().orEmpty()
        if (cleanEmail.isNotEmpty()) {
            return api.getFaculty(search = cleanEmail, page = 1, pageSize = 5).items.firstOrNull()
        }
        return null
    }
}
