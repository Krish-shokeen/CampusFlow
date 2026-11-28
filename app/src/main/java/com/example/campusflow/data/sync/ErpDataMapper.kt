package com.example.campusflow.data.sync

import com.example.campusflow.data.remote.erp.ErpAnnouncementDto
import com.example.campusflow.data.remote.erp.ErpAssignmentDto
import com.example.campusflow.data.remote.erp.ErpAttendanceDto
import com.example.campusflow.data.remote.erp.ErpCourseDto
import com.example.campusflow.data.remote.erp.ErpDepartmentDto
import com.example.campusflow.data.remote.erp.ErpEnrollmentDto
import com.example.campusflow.data.remote.erp.ErpFacultyDto
import com.example.campusflow.data.remote.erp.ErpResultDto
import com.example.campusflow.data.remote.erp.ErpSemesterDto
import com.example.campusflow.data.remote.erp.ErpStudentDto
import com.example.campusflow.data.remote.erp.ErpTeacherCourseAssignmentDto
import com.example.campusflow.data.remote.erp.ErpTimetableSlotDto
import java.security.MessageDigest

/**
 * Validates and maps External ERP DTOs into Firestore-compatible documents carrying
 * `source = "EXTERNAL"`, `sourceSystem`, `externalRecordId`, and stable content hashes.
 */
object ErpDataMapper {

    private val VALID_ATTENDANCE = setOf("PRESENT", "ABSENT", "LATE")

    fun sha256(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun baseMetadata(
        sourceSystem: String,
        externalRecordId: String,
        contentHash: String,
        syncTimeMillis: Long
    ): MutableMap<String, Any?> = mutableMapOf(
        "source" to SyncSource.EXTERNAL.name,
        "sourceSystem" to sourceSystem,
        "externalRecordId" to externalRecordId,
        "externalContentHash" to contentHash,
        "lastSyncedAtMillis" to syncTimeMillis,
        "updatedAtMillis" to syncTimeMillis
    )

    fun mapDepartment(
        dto: ErpDepartmentDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.externalRecordId.ifBlank { dto.departmentId }.trim()
        val code = dto.departmentCode.trim().uppercase()
        val name = dto.departmentName.trim()
        if (extId.isEmpty() || code.isEmpty() || name.isEmpty()) {
            return Result.failure(IllegalArgumentException("Department missing required code/name/externalId."))
        }
        val hash = sha256("$code|$name|${dto.description.trim()}|${dto.isActive}")
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("departmentId", ErpOwnershipResolver.deterministicDocId("dept", extId))
            put("externalDepartmentId", dto.departmentId)
            put("universityId", universityId)
            put("departmentCode", code)
            put("departmentName", name)
            put("description", dto.description.trim())
            put("isActive", dto.isActive)
            put("status", if (dto.isActive) "ACTIVE" else "INACTIVE")
        }
        return Result.success(
            MappedSyncRecord(
                deterministicDocId = ErpOwnershipResolver.deterministicDocId("dept", extId),
                naturalKeyField = "departmentCode",
                naturalKeyValue = code,
                externalRecordId = extId,
                contentHash = hash,
                payload = payload
            )
        )
    }

    fun mapSemester(
        dto: ErpSemesterDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.semesterId.trim()
        val name = dto.name.trim()
        if (extId.isEmpty() || name.isEmpty()) {
            return Result.failure(IllegalArgumentException("Semester missing required ID or name."))
        }
        val hash = sha256("$extId|$name|${dto.academicYear}|${dto.termNumber}|${dto.startDate}|${dto.endDate}|${dto.isCurrent}")
        val docId = ErpOwnershipResolver.deterministicDocId("sem", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("semesterId", docId)
            put("externalSemesterId", dto.semesterId)
            put("universityId", universityId)
            put("name", name)
            put("academicYear", dto.academicYear.trim())
            put("termNumber", dto.termNumber)
            put("startDate", dto.startDate.trim())
            put("endDate", dto.endDate.trim())
            put("isCurrent", dto.isCurrent)
            put("isActive", true)
        }
        return Result.success(
            MappedSyncRecord(docId, "externalSemesterId", dto.semesterId, extId, hash, payload)
        )
    }

    fun mapCourse(
        dto: ErpCourseDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.externalRecordId.ifBlank { dto.courseId }.trim()
        val code = dto.courseCode.trim().uppercase()
        val name = dto.courseName.trim()
        if (extId.isEmpty() || code.isEmpty() || name.isEmpty()) {
            return Result.failure(IllegalArgumentException("Course missing required code/name/externalId."))
        }
        val hash = sha256("$code|$name|${dto.departmentId}|${dto.semesterId}|${dto.credits}|${dto.duration}|${dto.description.trim()}|${dto.isActive}")
        val docId = ErpOwnershipResolver.deterministicDocId("course", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("courseId", docId)
            put("externalCourseId", dto.courseId)
            put("universityId", universityId)
            put("departmentId", dto.departmentId.trim())
            put("semesterId", dto.semesterId.trim())
            put("courseCode", code)
            put("courseName", name)
            put("credits", dto.credits)
            put("duration", dto.duration.trim())
            put("description", dto.description.trim())
            put("isActive", dto.isActive)
            put("status", if (dto.isActive) "ACTIVE" else "INACTIVE")
        }
        return Result.success(
            MappedSyncRecord(docId, "courseCode", code, extId, hash, payload)
        )
    }

    fun mapFaculty(
        dto: ErpFacultyDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.externalRecordId.ifBlank { dto.facultyId }.trim()
        val empId = dto.employeeId.trim()
        val name = dto.fullName.trim()
        val email = dto.email.trim().lowercase()
        if (extId.isEmpty() || empId.isEmpty() || name.isEmpty() || email.isEmpty()) {
            return Result.failure(IllegalArgumentException("Faculty missing required employeeId/name/email."))
        }
        val hash = sha256("$empId|$name|$email|${dto.departmentId}|${dto.designation}|${dto.role}|${dto.isActive}")
        val docId = ErpOwnershipResolver.deterministicDocId("fac", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("facultyId", docId)
            put("externalFacultyId", dto.facultyId)
            put("universityId", universityId)
            put("employeeId", empId)
            put("fullName", name)
            put("email", email)
            put("departmentId", dto.departmentId.trim())
            put("designation", dto.designation.trim())
            put("role", dto.role.trim().uppercase().ifEmpty { "TEACHER" })
            put("isActive", dto.isActive)
            put("status", if (dto.isActive) "ACTIVE" else "INACTIVE")
        }
        return Result.success(
            MappedSyncRecord(docId, "employeeId", empId, extId, hash, payload)
        )
    }

    fun mapStudent(
        dto: ErpStudentDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.externalRecordId.ifBlank { dto.studentId }.trim()
        val stuId = dto.studentId.trim()
        val name = dto.fullName.trim()
        val email = dto.email.trim().lowercase()
        if (extId.isEmpty() || stuId.isEmpty() || name.isEmpty() || email.isEmpty()) {
            return Result.failure(IllegalArgumentException("Student missing required studentId/name/email."))
        }
        val hash = sha256("$stuId|$name|$email|${dto.departmentId}|${dto.semesterId}|${dto.semesterNumber}|${dto.program}|${dto.enrollmentYear}|${dto.status}")
        val docId = ErpOwnershipResolver.deterministicDocId("stu", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("universityId", universityId)
            put("studentId", stuId)
            put("institutionalId", dto.institutionalId.ifBlank { stuId })
            put("fullName", name)
            put("email", email)
            put("departmentId", dto.departmentId.trim())
            put("semesterId", dto.semesterId.trim())
            put("semesterNumber", dto.semesterNumber)
            put("program", dto.program.trim())
            put("enrollmentYear", dto.enrollmentYear)
            put("status", dto.status.trim().uppercase())
            put("role", "STUDENT")
        }
        return Result.success(
            MappedSyncRecord(docId, "studentId", stuId, extId, hash, payload)
        )
    }

    fun mapEnrollment(
        dto: ErpEnrollmentDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.enrollmentId.trim()
        if (extId.isEmpty() || dto.studentId.isBlank() || dto.courseId.isBlank()) {
            return Result.failure(IllegalArgumentException("Enrollment missing enrollmentId/studentId/courseId."))
        }
        val hash = sha256("${dto.studentId}|${dto.courseId}|${dto.semesterId}|${dto.section}|${dto.status}")
        val docId = ErpOwnershipResolver.deterministicDocId("enr", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("enrollmentId", docId)
            put("universityId", universityId)
            put("studentId", dto.studentId.trim())
            put("courseId", dto.courseId.trim())
            put("semesterId", dto.semesterId.trim())
            put("section", dto.section.trim())
            put("status", dto.status.trim().uppercase())
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }

    fun mapCourseAssignment(
        dto: ErpTeacherCourseAssignmentDto,
        teacherName: String,
        studentIdsForCourse: List<String>,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.assignmentLinkId.trim()
        if (extId.isEmpty() || dto.courseId.isBlank() || dto.facultyId.isBlank()) {
            return Result.failure(IllegalArgumentException("Course assignment missing IDs."))
        }
        val sortedStudents = studentIdsForCourse.sorted()
        val hash = sha256("${dto.courseId}|${dto.facultyId}|${dto.semesterId}|${dto.section}|${dto.isPrimary}|${sortedStudents.joinToString(",")}")
        val docId = ErpOwnershipResolver.deterministicDocId("tca", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("assignmentId", docId)
            put("universityId", universityId)
            put("courseId", dto.courseId.trim())
            put("teacherId", dto.facultyId.trim())
            put("teacherName", teacherName)
            put("semester", dto.semesterId.trim())
            put("section", dto.section.trim())
            put("studentIds", sortedStudents)
            put("isPrimary", dto.isPrimary)
            put("isActive", true)
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }

    fun mapAttendance(
        dto: ErpAttendanceDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.attendanceId.trim()
        val status = dto.status.trim().uppercase()
        if (extId.isEmpty() || dto.studentId.isBlank() || dto.courseId.isBlank() || dto.sessionDate.isBlank()) {
            return Result.failure(IllegalArgumentException("Attendance record missing required fields."))
        }
        if (status !in VALID_ATTENDANCE) {
            return Result.failure(IllegalArgumentException("Invalid attendance status: $status"))
        }
        val hash = sha256("${dto.studentId}|${dto.courseId}|${dto.semesterId}|${dto.sessionDate}|$status|${dto.markedByFacultyId}")
        val docId = ErpOwnershipResolver.deterministicDocId("att", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("attendanceId", docId)
            put("universityId", universityId)
            put("studentId", dto.studentId.trim())
            put("courseId", dto.courseId.trim())
            put("semesterId", dto.semesterId.trim())
            put("markedByFacultyId", dto.markedByFacultyId.trim())
            put("sessionDate", dto.sessionDate.trim())
            put("status", status)
            put("readOnlyForStudents", true)
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }

    fun mapAssignment(
        dto: ErpAssignmentDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.assignmentId.trim()
        val title = dto.title.trim()
        if (extId.isEmpty() || dto.courseId.isBlank() || title.isEmpty() || dto.maxMarks <= 0) {
            return Result.failure(IllegalArgumentException("Academic assignment missing required title/course/marks."))
        }
        val hash = sha256("${dto.courseId}|${dto.semesterId}|${dto.facultyId}|$title|${dto.description.trim()}|${dto.dueDate}|${dto.maxMarks}|${dto.attachmentUrl}")
        val docId = ErpOwnershipResolver.deterministicDocId("asg", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("assignmentId", docId)
            put("universityId", universityId)
            put("courseId", dto.courseId.trim())
            put("semesterId", dto.semesterId.trim())
            put("facultyId", dto.facultyId.trim())
            put("title", title)
            put("description", dto.description.trim())
            put("dueDate", dto.dueDate.trim())
            put("maxMarks", dto.maxMarks)
            put("attachmentUrl", dto.attachmentUrl.trim())
            put("readOnlyForStudents", true)
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }

    fun mapResult(
        dto: ErpResultDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.resultId.trim()
        if (extId.isEmpty() || dto.studentId.isBlank() || dto.courseId.isBlank() || dto.maxMarks <= 0 || dto.marksObtained < 0) {
            return Result.failure(IllegalArgumentException("Result record invalid marks or missing IDs."))
        }
        val hash = sha256("${dto.studentId}|${dto.courseId}|${dto.semesterId}|${dto.examType}|${dto.marksObtained}|${dto.maxMarks}|${dto.grade}|${dto.publishedAt}")
        val docId = ErpOwnershipResolver.deterministicDocId("res", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("resultId", docId)
            put("universityId", universityId)
            put("studentId", dto.studentId.trim())
            put("courseId", dto.courseId.trim())
            put("semesterId", dto.semesterId.trim())
            put("examType", dto.examType.trim().uppercase())
            put("marksObtained", dto.marksObtained)
            put("maxMarks", dto.maxMarks)
            put("grade", dto.grade.trim().uppercase())
            put("publishedAt", dto.publishedAt.trim())
            put("readOnlyForStudents", true)
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }

    fun mapTimetableSlot(
        dto: ErpTimetableSlotDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.slotId.trim()
        if (extId.isEmpty() || dto.courseId.isBlank() || dto.dayOfWeek.isBlank()) {
            return Result.failure(IllegalArgumentException("Timetable slot missing ID/course/day."))
        }
        val hash = sha256("${dto.courseId}|${dto.semesterId}|${dto.facultyId}|${dto.dayOfWeek}|${dto.startTime}|${dto.endTime}|${dto.room}|${dto.section}")
        val docId = ErpOwnershipResolver.deterministicDocId("tt", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("slotId", docId)
            put("universityId", universityId)
            put("courseId", dto.courseId.trim())
            put("semesterId", dto.semesterId.trim())
            put("facultyId", dto.facultyId.trim())
            put("dayOfWeek", dto.dayOfWeek.trim().uppercase())
            put("startTime", dto.startTime.trim())
            put("endTime", dto.endTime.trim())
            put("room", dto.room.trim())
            put("section", dto.section.trim())
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }

    fun mapAnnouncement(
        dto: ErpAnnouncementDto,
        universityId: String,
        sourceSystem: String,
        syncTimeMillis: Long
    ): Result<MappedSyncRecord> {
        val extId = dto.announcementId.trim()
        val title = dto.title.trim()
        if (extId.isEmpty() || title.isEmpty()) {
            return Result.failure(IllegalArgumentException("Announcement missing ID or title."))
        }
        val hash = sha256("$title|${dto.body.trim()}|${dto.category}|${dto.departmentId}|${dto.courseId}|${dto.semesterId}|${dto.attachmentUrl}|${dto.publishedAt}")
        val docId = ErpOwnershipResolver.deterministicDocId("ann", extId)
        val payload = baseMetadata(sourceSystem, extId, hash, syncTimeMillis).apply {
            put("announcementId", docId)
            put("universityId", universityId)
            put("title", title)
            put("body", dto.body.trim())
            put("category", dto.category.trim().uppercase())
            put("departmentId", dto.departmentId?.trim())
            put("courseId", dto.courseId?.trim())
            put("semesterId", dto.semesterId?.trim())
            put("authorFacultyId", dto.authorFacultyId?.trim())
            put("attachmentUrl", dto.attachmentUrl.trim())
            put("publishedAt", dto.publishedAt.trim())
            put("isPublished", true)
        }
        return Result.success(MappedSyncRecord(docId, null, null, extId, hash, payload))
    }
}
