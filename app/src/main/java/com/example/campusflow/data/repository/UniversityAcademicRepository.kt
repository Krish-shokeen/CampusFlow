package com.example.campusflow.data.repository

import com.example.campusflow.data.model.StudentAcademicWorkspace
import com.example.campusflow.data.model.SubjectAttendanceSummary
import com.example.campusflow.data.model.TeacherAcademicWorkspace
import com.example.campusflow.data.model.UniAcademicResource
import com.example.campusflow.data.model.UniAnnouncement
import com.example.campusflow.data.model.UniAssignment
import com.example.campusflow.data.model.UniAttendanceRecord
import com.example.campusflow.data.model.UniCourse
import com.example.campusflow.data.model.UniCourseQuiz
import com.example.campusflow.data.model.UniExamResult
import com.example.campusflow.data.model.UniQuizQuestion
import com.example.campusflow.data.model.UniStudentSummary
import com.example.campusflow.data.model.UniTeacherSummary
import com.example.campusflow.data.model.UniTimetableSlot
import com.example.campusflow.data.preferences.UserProfile
import com.example.campusflow.data.sync.SyncSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

/**
 * Unified Academic Data Repository for Verified University Students and Active Teachers/Staff.
 * Reads both CAMPUSFLOW-native and ERP-synchronized EXTERNAL records from Cloud Firestore,
 * merges optional live ERP API data when Firestore has not yet been synced, and enforces
 * strict teacher course authorization & external ownership rules on teacher writes.
 */
class UniversityAcademicRepository(
    private val firestore: FirebaseFirestore,
    private val erpRepository: ErpRepository
) {

    suspend fun loadStudentWorkspace(
        profile: UserProfile,
        previewErpStudentId: String? = null
    ): Result<StudentAcademicWorkspace> =
        withContext(Dispatchers.IO) {
            val uniId = profile.universityId?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(IllegalStateException("No university assigned to this account."))

            try {
                val uniRef = firestore.collection("universities").document(uniId)
                val uniSnap = runCatching { uniRef.get().await() }.getOrNull()
                val uniName = uniSnap?.getString("universityName")
                    ?: uniSnap?.getString("name")
                    ?: profile.universityName
                    ?: uniId
                val uniLogoUrl = uniSnap?.getString("logoUrl").orEmpty()

                val deptDocs = runCatching { uniRef.collection("departments").get().await().documents }.getOrDefault(emptyList())
                val semDocs = runCatching { uniRef.collection("semesters").get().await().documents }.getOrDefault(emptyList())
                val facDocs = runCatching { uniRef.collection("faculty").get().await().documents }.getOrDefault(emptyList())
                val courseDocs = runCatching { uniRef.collection("courses").get().await().documents }.getOrDefault(emptyList())
                val tcaDocs = runCatching { uniRef.collection("courseAssignments").get().await().documents }.getOrDefault(emptyList())
                val enrDocs = runCatching { uniRef.collection("enrollments").get().await().documents }.getOrDefault(emptyList())
                val resDocs = runCatching {
                    uniRef.collection("resources").whereEqualTo("isPublished", true).get().await().documents
                }.getOrDefault(emptyList())
                val quizDocs = runCatching {
                    uniRef.collection("courseQuizzes").whereEqualTo("isPublished", true).get().await().documents
                }.getOrDefault(emptyList())
                val ttDocs = runCatching { uniRef.collection("timetable").get().await().documents }.getOrDefault(emptyList())
                val annDocs = runCatching { uniRef.collection("announcements").get().await().documents }.getOrDefault(emptyList())
                val asgDocs = runCatching { uniRef.collection("academicAssignments").get().await().documents }.getOrDefault(emptyList())

                val studentIdsToMatch = listOfNotNull(
                    profile.displayInstitutionalId?.trim()?.takeIf { it.isNotEmpty() },
                    profile.studentId?.trim()?.takeIf { it.isNotEmpty() },
                    profile.uid.takeIf { it.isNotEmpty() }
                ).distinct()

                val attDocs = studentIdsToMatch.flatMap { sid ->
                    runCatching {
                        uniRef.collection("attendanceRecords").whereEqualTo("studentId", sid).get().await().documents
                    }.getOrDefault(emptyList())
                }.distinctBy { it.id }

                val resultDocs = studentIdsToMatch.flatMap { sid ->
                    runCatching {
                        uniRef.collection("examResults").whereEqualTo("studentId", sid).get().await().documents
                    }.getOrDefault(emptyList())
                }.distinctBy { it.id }

                val deptNameById = buildMap {
                    for (d in deptDocs) {
                        val name = d.getString("departmentName").orEmpty()
                        put(d.id, name)
                        d.getString("externalDepartmentId")?.let { put(it, name) }
                    }
                }
                val semNameById = buildMap {
                    for (s in semDocs) {
                        val name = s.getString("name").orEmpty()
                        put(s.id, name)
                        s.getString("externalSemesterId")?.let { put(it, name) }
                    }
                }
                val teacherByAnyId = buildMap {
                    for (f in facDocs) {
                        val t = UniTeacherSummary(
                            id = f.id,
                            employeeId = f.getString("employeeId").orEmpty(),
                            fullName = f.getString("fullName").orEmpty(),
                            email = f.getString("email").orEmpty(),
                            designation = f.getString("designation").orEmpty().ifBlank { "Faculty" },
                            departmentId = f.getString("departmentId").orEmpty(),
                            source = SyncSource.fromString(f.getString("source"))
                        )
                        put(f.id, t)
                        f.getString("externalFacultyId")?.let { put(it, t) }
                        if (t.employeeId.isNotBlank()) put(t.employeeId, t)
                        f.getString("authUid")?.let { put(it, t) }
                    }
                }

                // Enrolled course keys from Firestore
                val sectionByCourseId = mutableMapOf<String, String>()
                val enrolledKeys = mutableSetOf<String>()
                for (e in enrDocs) {
                    val stu = e.getString("studentId").orEmpty()
                    if (stu in studentIdsToMatch) {
                        val cid = e.getString("courseId").orEmpty()
                        if (cid.isNotBlank()) {
                            enrolledKeys.add(cid)
                            sectionByCourseId[cid] = e.getString("section").orEmpty().ifBlank { "A" }
                        }
                    }
                }
                for (c in courseDocs) {
                    @Suppress("UNCHECKED_CAST")
                    val uids = (c.get("enrolledStudentUids") as? List<String>).orEmpty()
                    if (uids.any { it in studentIdsToMatch }) {
                        enrolledKeys.add(c.id)
                        c.getString("externalCourseId")?.let { enrolledKeys.add(it) }
                    }
                }

                // Filter courses to enrolled ones (or all university courses if enrollments haven't been created yet only? No: strictly enrolled!)
                val myCourses = mutableListOf<UniCourse>()
                val courseLabelById = mutableMapOf<String, String>()

                for (c in courseDocs) {
                    val extCourseId = c.getString("externalCourseId").orEmpty()
                    val code = c.getString("courseCode").orEmpty()
                    val name = c.getString("courseName").orEmpty()
                    val label = if (code.isNotBlank()) "$code · $name" else name
                    courseLabelById[c.id] = label
                    if (extCourseId.isNotBlank()) courseLabelById[extCourseId] = label

                    if (c.id in enrolledKeys || (extCourseId.isNotBlank() && extCourseId in enrolledKeys)) {
                        val teachers = resolveTeachersForCourse(c, tcaDocs, teacherByAnyId)
                        myCourses.add(
                            UniCourse(
                                courseId = c.id,
                                externalCourseId = extCourseId,
                                courseCode = code,
                                courseName = name,
                                departmentId = c.getString("departmentId").orEmpty(),
                                departmentName = deptNameById[c.getString("departmentId").orEmpty()]
                                    ?: c.getString("departmentName").orEmpty(),
                                semesterLabel = semNameById[c.getString("semesterId").orEmpty()]
                                    ?: profile.semester?.let { "Semester $it" }.orEmpty(),
                                credits = (c.getLong("credits") ?: 4L).toInt(),
                                duration = c.getString("duration").orEmpty(),
                                description = c.getString("description").orEmpty(),
                                section = sectionByCourseId[extCourseId] ?: sectionByCourseId[c.id] ?: "A",
                                assignedTeachers = teachers,
                                source = SyncSource.fromString(c.getString("source"))
                            )
                        )
                    }
                }

                val myCourseKeys = myCourses.flatMap { listOf(it.courseId, it.externalCourseId) }
                    .filter { it.isNotBlank() }.toSet()

                val mappedAttendance = attDocs.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    val rawMarker = d.getString("markedByFacultyId").orEmpty()
                    UniAttendanceRecord(
                        attendanceId = d.id,
                        studentId = d.getString("studentId").orEmpty(),
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        sessionDate = d.getString("sessionDate").orEmpty(),
                        status = d.getString("status").orEmpty().uppercase(),
                        markedByName = teacherByAnyId[rawMarker]?.fullName
                            ?: d.getString("markedByName")
                            ?: rawMarker,
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedByDescending { it.sessionDate }

                val todayStr = LocalDate.now().toString()
                val mappedAssignments = asgDocs.filter { d ->
                    d.getString("courseId").orEmpty() in myCourseKeys
                }.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    val fid = d.getString("facultyId").orEmpty()
                    val due = d.getString("dueDate").orEmpty()
                    val dueDateOnly = due.take(10)
                    UniAssignment(
                        assignmentId = d.id,
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        teacherName = teacherByAnyId[fid]?.fullName ?: d.getString("teacherName") ?: fid,
                        title = d.getString("title").orEmpty(),
                        description = d.getString("description").orEmpty(),
                        dueDate = due,
                        maxMarks = (d.getLong("maxMarks") ?: 100L).toInt(),
                        attachmentUrl = d.getString("attachmentUrl").orEmpty(),
                        isOverdue = dueDateOnly.length == 10 && dueDateOnly < todayStr,
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedBy { it.dueDate }

                val mappedResults = resultDocs.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    val marks = d.getDouble("marksObtained") ?: 0.0
                    val maxMarks = (d.getDouble("maxMarks") ?: 100.0).coerceAtLeast(1.0)
                    UniExamResult(
                        resultId = d.id,
                        studentId = d.getString("studentId").orEmpty(),
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        semesterLabel = semNameById[d.getString("semesterId").orEmpty()]
                            ?: d.getString("semesterId").orEmpty(),
                        examType = d.getString("examType").orEmpty(),
                        marksObtained = marks,
                        maxMarks = maxMarks,
                        percentage = ((marks / maxMarks) * 1000.0).toInt() / 10.0,
                        grade = d.getString("grade").orEmpty(),
                        publishedAt = d.getString("publishedAt").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedByDescending { it.publishedAt }

                val mappedTimetable = ttDocs.filter { d ->
                    d.getString("courseId").orEmpty() in myCourseKeys
                }.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    val fid = d.getString("facultyId").orEmpty()
                    UniTimetableSlot(
                        slotId = d.id,
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        teacherName = teacherByAnyId[fid]?.fullName ?: fid,
                        dayOfWeek = d.getString("dayOfWeek").orEmpty().uppercase(),
                        startTime = d.getString("startTime").orEmpty(),
                        endTime = d.getString("endTime").orEmpty(),
                        room = d.getString("room").orEmpty(),
                        section = d.getString("section").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedWith(compareBy({ dayOrder(it.dayOfWeek) }, { it.startTime }))

                val mappedAnnouncements = annDocs.filter { d ->
                    val annCourse = d.getString("courseId")
                    val annDept = d.getString("departmentId")
                    (annCourse.isNullOrBlank() || annCourse in myCourseKeys) &&
                        (annDept.isNullOrBlank() || profile.departmentId.isNullOrBlank() || annDept == profile.departmentId)
                }.map { d ->
                    val cid = d.getString("courseId")
                    UniAnnouncement(
                        announcementId = d.id,
                        title = d.getString("title").orEmpty(),
                        body = d.getString("body").orEmpty(),
                        category = d.getString("category").orEmpty().ifBlank { "NOTICE" },
                        courseId = cid,
                        courseLabel = cid?.let { courseLabelById[it] ?: it },
                        departmentId = d.getString("departmentId"),
                        attachmentUrl = d.getString("attachmentUrl").orEmpty(),
                        publishedAt = d.getString("publishedAt").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedByDescending { it.publishedAt }

                val mappedResources = resDocs.filter { d ->
                    @Suppress("UNCHECKED_CAST")
                    val targetCourses = (d.get("targetCourseIds") as? List<String>).orEmpty()
                    targetCourses.isEmpty() || targetCourses.any { it in myCourseKeys }
                }.map { d ->
                    UniAcademicResource(
                        resourceId = d.id,
                        title = d.getString("title").orEmpty(),
                        description = d.getString("description").orEmpty(),
                        resourceType = d.getString("resourceType").orEmpty(),
                        fileUrl = d.getString("fileUrl").orEmpty(),
                        publishedBy = d.getString("publishedBy").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }

                val mappedQuizzes = quizDocs.filter { d ->
                    d.getString("courseId").orEmpty() in myCourseKeys
                }.map { mapQuizDoc(it, courseLabelById) }

                // If student has no enrolled courses in Firestore (or debug preview requested), query live ERP API
                var studentErpDiagnostic: String? = null
                if (!previewErpStudentId.isNullOrBlank() || myCourses.isEmpty()) {
                    val lookupId = previewErpStudentId?.trim()?.takeIf { it.isNotEmpty() }
                        ?: profile.displayInstitutionalId
                    val lookupEmail = if (previewErpStudentId.isNullOrBlank()) profile.email else null
                    val liveErpResult = erpRepository.fetchStudentAcademicFeed(lookupId, lookupEmail)
                    val liveErp = liveErpResult.getOrNull()
                    if (liveErp != null && liveErp.student != null) {
                        val previewNotice = if (!previewErpStudentId.isNullOrBlank()) {
                            "Showing live Mock ERP preview for ${liveErp.student.institutionalId} (${liveErp.student.fullName})."
                        } else {
                            "Loaded live data from Mock ERP API (not yet synced into Firestore)."
                        }
                        return@withContext Result.success(
                            mapFromErpFallback(
                                uniName = uniName,
                                uniLogoUrl = uniLogoUrl,
                                profile = profile,
                                feed = liveErp,
                                resources = mappedResources,
                                quizzes = mappedQuizzes,
                                diagnosticMessage = previewNotice
                            )
                        )
                    } else if (liveErpResult.isFailure) {
                        val cfgUrl = erpRepository.getConfiguredBaseUrl()
                        val err = liveErpResult.exceptionOrNull()?.message ?: "Connection failed"
                        studentErpDiagnostic = "No Firestore enrollments found and Mock ERP API is unreachable at $cfgUrl ($err). On a physical phone on Wi-Fi, set Mock ERP URL to your PC IP (e.g. http://192.168.1.11:8000/)."
                    } else {
                        val idUsed = profile.displayInstitutionalId?.takeIf { it.isNotBlank() } ?: profile.email
                        studentErpDiagnostic = "Mock ERP API connected, but no student matched '$idUsed'. Mock ERP has IDs NSU-STU-001 to NSU-STU-050 (or tap Preview Sample)."
                    }
                }

                val subjectAttendance = buildSubjectAttendance(mappedAttendance)
                val present = mappedAttendance.count { it.status == "PRESENT" }
                val late = mappedAttendance.count { it.status == "LATE" }
                val absent = mappedAttendance.count { it.status == "ABSENT" }
                val totalAtt = mappedAttendance.size
                val overallPct = if (totalAtt > 0) (((present + late).toDouble() / totalAtt) * 1000.0).toInt() / 10.0 else 0.0

                val sumObtained = mappedResults.sumOf { it.marksObtained }
                val sumMax = mappedResults.sumOf { it.maxMarks }
                val overallAvg = if (sumMax > 0.0) ((sumObtained / sumMax) * 1000.0).toInt() / 10.0 else 0.0

                val todayName = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH).uppercase()
                val deptDisplay = deptNameById[profile.departmentId.orEmpty()]
                    ?: profile.departmentId
                    ?: "General"

                Result.success(
                    StudentAcademicWorkspace(
                        universityName = uniName,
                        universityLogoUrl = uniLogoUrl,
                        departmentName = deptDisplay,
                        semesterLabel = profile.semester?.let { "Semester $it" }
                            ?: myCourses.firstOrNull()?.semesterLabel
                            ?: "Current Term",
                        studentIdLabel = profile.displayInstitutionalId ?: "—",
                        courses = myCourses,
                        overallAttendancePercentage = overallPct,
                        presentCount = present,
                        absentCount = absent,
                        lateCount = late,
                        totalClasses = totalAtt,
                        subjectAttendance = subjectAttendance,
                        attendanceRecords = mappedAttendance,
                        assignments = mappedAssignments,
                        results = mappedResults,
                        overallAveragePercentage = overallAvg,
                        timetable = mappedTimetable,
                        todaysTimetable = mappedTimetable.filter { it.dayOfWeek == todayName },
                        announcements = mappedAnnouncements,
                        resources = mappedResources,
                        courseQuizzes = mappedQuizzes,
                        erpDiagnosticMessage = studentErpDiagnostic
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun loadTeacherWorkspace(
        profile: UserProfile,
        previewErpFacultyId: String? = null
    ): Result<TeacherAcademicWorkspace> =
        withContext(Dispatchers.IO) {
            val uniId = profile.universityId?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(IllegalStateException("No university assigned to this staff account."))

            try {
                val uniRef = firestore.collection("universities").document(uniId)
                val uniSnap = runCatching { uniRef.get().await() }.getOrNull()
                val uniName = uniSnap?.getString("universityName")
                    ?: uniSnap?.getString("name")
                    ?: profile.universityName
                    ?: uniId
                val uniLogoUrl = uniSnap?.getString("logoUrl").orEmpty()

                val deptDocs = runCatching { uniRef.collection("departments").get().await().documents }.getOrDefault(emptyList())
                val semDocs = runCatching { uniRef.collection("semesters").get().await().documents }.getOrDefault(emptyList())
                val facDocs = runCatching { uniRef.collection("faculty").get().await().documents }.getOrDefault(emptyList())
                val courseDocs = runCatching { uniRef.collection("courses").get().await().documents }.getOrDefault(emptyList())
                val tcaDocs = runCatching { uniRef.collection("courseAssignments").get().await().documents }.getOrDefault(emptyList())
                val enrDocs = runCatching { uniRef.collection("enrollments").get().await().documents }.getOrDefault(emptyList())
                val stuDocs = runCatching { uniRef.collection("importedStudents").get().await().documents }.getOrDefault(emptyList())
                val ttDocs = runCatching { uniRef.collection("timetable").get().await().documents }.getOrDefault(emptyList())
                val asgDocs = runCatching { uniRef.collection("academicAssignments").get().await().documents }.getOrDefault(emptyList())
                val attDocs = runCatching { uniRef.collection("attendanceRecords").get().await().documents }.getOrDefault(emptyList())
                val resultDocs = runCatching { uniRef.collection("examResults").get().await().documents }.getOrDefault(emptyList())
                val quizDocs = runCatching { uniRef.collection("courseQuizzes").get().await().documents }.getOrDefault(emptyList())
                val annDocs = runCatching { uniRef.collection("announcements").get().await().documents }.getOrDefault(emptyList())

                val deptNameById = deptDocs.associate { it.id to it.getString("departmentName").orEmpty() }
                val semNameById = semDocs.associate { it.id to it.getString("name").orEmpty() }

                val myTeacherIds = mutableSetOf(profile.uid)
                profile.displayInstitutionalId?.takeIf { it.isNotBlank() }?.let { myTeacherIds.add(it) }
                profile.employeeId?.takeIf { it.isNotBlank() }?.let { myTeacherIds.add(it) }
                for (f in facDocs) {
                    val fEmail = f.getString("email").orEmpty()
                    val fEmp = f.getString("employeeId").orEmpty()
                    val fAuth = f.getString("authUid").orEmpty()
                    if (f.id == profile.uid || fAuth == profile.uid || fEmp in myTeacherIds ||
                        (profile.email.isNotBlank() && fEmail.equals(profile.email, ignoreCase = true))
                    ) {
                        myTeacherIds.add(f.id)
                        f.getString("externalFacultyId")?.let { myTeacherIds.add(it) }
                        if (fEmp.isNotBlank()) myTeacherIds.add(fEmp)
                    }
                }

                val studentMap = stuDocs.associate { d ->
                    val sid = d.getString("studentId").orEmpty().ifBlank { d.id }
                    sid to UniStudentSummary(
                        id = d.id,
                        studentId = sid,
                        fullName = d.getString("fullName").orEmpty(),
                        email = d.getString("email").orEmpty(),
                        program = d.getString("program").orEmpty(),
                        semesterLabel = d.getLong("semesterNumber")?.let { "Sem $it" }.orEmpty(),
                        status = d.getString("status").orEmpty().ifBlank { "ACTIVE" },
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }

                val assignedCourseIds = mutableSetOf<String>()
                for (tca in tcaDocs) {
                    if (tca.getString("teacherId").orEmpty() in myTeacherIds) {
                        tca.getString("courseId")?.let { assignedCourseIds.add(it) }
                    }
                }
                for (c in courseDocs) {
                    @Suppress("UNCHECKED_CAST")
                    val facList = (c.get("assignedFacultyIds") as? List<String>).orEmpty()
                    if (facList.any { it in myTeacherIds }) {
                        assignedCourseIds.add(c.id)
                        c.getString("externalCourseId")?.let { assignedCourseIds.add(it) }
                    }
                }

                val courseLabelById = mutableMapOf<String, String>()
                val assignedCourses = mutableListOf<UniCourse>()

                for (c in courseDocs) {
                    val extId = c.getString("externalCourseId").orEmpty()
                    val code = c.getString("courseCode").orEmpty()
                    val name = c.getString("courseName").orEmpty()
                    val label = if (code.isNotBlank()) "$code · $name" else name
                    courseLabelById[c.id] = label
                    if (extId.isNotBlank()) courseLabelById[extId] = label

                    if (c.id in assignedCourseIds || (extId.isNotBlank() && extId in assignedCourseIds)) {
                        val enrolledIds = mutableSetOf<String>()
                        for (e in enrDocs) {
                            val ec = e.getString("courseId").orEmpty()
                            if (ec == c.id || (extId.isNotBlank() && ec == extId)) {
                                e.getString("studentId")?.let { enrolledIds.add(it) }
                            }
                        }
                        val students = enrolledIds.mapNotNull { studentMap[it] }
                            .ifEmpty {
                                enrolledIds.map { sid -> UniStudentSummary(sid, sid, sid, "") }
                            }
                        assignedCourses.add(
                            UniCourse(
                                courseId = c.id,
                                externalCourseId = extId,
                                courseCode = code,
                                courseName = name,
                                departmentId = c.getString("departmentId").orEmpty(),
                                departmentName = deptNameById[c.getString("departmentId").orEmpty()].orEmpty(),
                                semesterLabel = semNameById[c.getString("semesterId").orEmpty()].orEmpty(),
                                credits = (c.getLong("credits") ?: 4L).toInt(),
                                duration = c.getString("duration").orEmpty(),
                                description = c.getString("description").orEmpty(),
                                enrolledStudents = students.sortedBy { it.studentId },
                                source = SyncSource.fromString(c.getString("source"))
                            )
                        )
                    }
                }

                // Fallback to live ERP API if teacher has no assigned Firestore courses (or debug preview requested)
                var teacherErpDiagnostic: String? = null
                if (!previewErpFacultyId.isNullOrBlank() || assignedCourses.isEmpty()) {
                    val lookupId = previewErpFacultyId?.trim()?.takeIf { it.isNotEmpty() }
                        ?: profile.displayInstitutionalId
                    val lookupEmail = if (previewErpFacultyId.isNullOrBlank()) profile.email else null
                    val erpFeedResult = erpRepository.fetchTeacherAcademicFeed(lookupId, lookupEmail)
                    val erpFeed = erpFeedResult.getOrNull()
                    if (erpFeed != null && erpFeed.faculty != null) {
                        val fallbackCourses = erpFeed.assignedCourses.map { roster ->
                            UniCourse(
                                courseId = roster.course.courseId,
                                externalCourseId = roster.course.courseId,
                                courseCode = roster.course.courseCode,
                                courseName = roster.course.courseName,
                                description = roster.course.description,
                                credits = roster.course.credits,
                                section = roster.sections.joinToString(", "),
                                enrolledStudents = roster.enrolledStudents.map { s ->
                                    UniStudentSummary(
                                        id = s.studentId,
                                        studentId = s.institutionalId.ifBlank { s.studentId },
                                        fullName = s.fullName,
                                        email = s.email,
                                        program = s.program,
                                        status = s.status,
                                        source = SyncSource.EXTERNAL
                                    )
                                },
                                source = SyncSource.EXTERNAL
                            )
                        }
                        return@withContext Result.success(
                            TeacherAcademicWorkspace(
                                universityName = uniName,
                                universityLogoUrl = uniLogoUrl,
                                employeeIdLabel = erpFeed.faculty.employeeId,
                                departmentName = erpFeed.faculty.departmentId,
                                assignedCourses = fallbackCourses,
                                totalEnrolledStudents = fallbackCourses.flatMap { it.enrolledStudents }.distinctBy { it.studentId }.size,
                                attendanceHistory = emptyList(),
                                assignments = emptyList(),
                                results = emptyList(),
                                timetable = emptyList(),
                                todaysTimetable = emptyList(),
                                quizzes = emptyList(),
                                announcements = erpFeed.announcements.map {
                                    UniAnnouncement(
                                        announcementId = it.announcementId,
                                        title = it.title,
                                        body = it.body,
                                        category = it.category,
                                        courseId = it.courseId,
                                        attachmentUrl = it.attachmentUrl,
                                        publishedAt = it.publishedAt,
                                        source = SyncSource.EXTERNAL
                                    )
                                },
                                erpDiagnosticMessage = if (!previewErpFacultyId.isNullOrBlank()) {
                                    "Showing live Mock ERP preview for ${erpFeed.faculty.facultyId} (${erpFeed.faculty.fullName})."
                                } else {
                                    "Loaded live courses from Mock ERP API (not yet synced into Firestore)."
                                }
                            )
                        )
                    } else if (erpFeedResult.isFailure) {
                        val cfgUrl = erpRepository.getConfiguredBaseUrl()
                        val err = erpFeedResult.exceptionOrNull()?.message ?: "Connection failed"
                        teacherErpDiagnostic = "No assigned Firestore courses and Mock ERP API unreachable at $cfgUrl ($err). On a physical phone, set Mock ERP URL to your PC IP (e.g. http://192.168.1.11:8000/)."
                    } else {
                        val idUsed = profile.displayInstitutionalId?.takeIf { it.isNotBlank() } ?: profile.email
                        teacherErpDiagnostic = "Mock ERP API connected, but no faculty matched '$idUsed'. Mock ERP uses NSU-FAC-001..010 / EMP-1001..1010."
                    }
                }

                val myCourseKeys = assignedCourses.flatMap { listOf(it.courseId, it.externalCourseId) }
                    .filter { it.isNotBlank() }.toSet()

                val myAtt = attDocs.filter { it.getString("courseId").orEmpty() in myCourseKeys }.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    UniAttendanceRecord(
                        attendanceId = d.id,
                        studentId = d.getString("studentId").orEmpty(),
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        sessionDate = d.getString("sessionDate").orEmpty(),
                        status = d.getString("status").orEmpty(),
                        markedByName = d.getString("markedByName") ?: profile.fullName,
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedByDescending { it.sessionDate }

                val myAssignments = asgDocs.filter { it.getString("courseId").orEmpty() in myCourseKeys }.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    val due = d.getString("dueDate").orEmpty()
                    UniAssignment(
                        assignmentId = d.id,
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        teacherName = d.getString("teacherName") ?: profile.fullName,
                        title = d.getString("title").orEmpty(),
                        description = d.getString("description").orEmpty(),
                        dueDate = due,
                        maxMarks = (d.getLong("maxMarks") ?: 100L).toInt(),
                        attachmentUrl = d.getString("attachmentUrl").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedBy { it.dueDate }

                val myResults = resultDocs.filter { it.getString("courseId").orEmpty() in myCourseKeys }.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    val marks = d.getDouble("marksObtained") ?: 0.0
                    val maxMarks = (d.getDouble("maxMarks") ?: 100.0).coerceAtLeast(1.0)
                    UniExamResult(
                        resultId = d.id,
                        studentId = d.getString("studentId").orEmpty(),
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        semesterLabel = d.getString("semesterId").orEmpty(),
                        examType = d.getString("examType").orEmpty(),
                        marksObtained = marks,
                        maxMarks = maxMarks,
                        percentage = ((marks / maxMarks) * 1000.0).toInt() / 10.0,
                        grade = d.getString("grade").orEmpty(),
                        publishedAt = d.getString("publishedAt").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedByDescending { it.publishedAt }

                val myTimetable = ttDocs.filter { it.getString("courseId").orEmpty() in myCourseKeys }.map { d ->
                    val cid = d.getString("courseId").orEmpty()
                    UniTimetableSlot(
                        slotId = d.id,
                        courseId = cid,
                        courseLabel = courseLabelById[cid] ?: cid,
                        teacherName = profile.fullName,
                        dayOfWeek = d.getString("dayOfWeek").orEmpty().uppercase(),
                        startTime = d.getString("startTime").orEmpty(),
                        endTime = d.getString("endTime").orEmpty(),
                        room = d.getString("room").orEmpty(),
                        section = d.getString("section").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedWith(compareBy({ dayOrder(it.dayOfWeek) }, { it.startTime }))

                val myQuizzes = quizDocs.filter { it.getString("courseId").orEmpty() in myCourseKeys }
                    .map { mapQuizDoc(it, courseLabelById) }

                val myAnnouncements = annDocs.filter { d ->
                    val cid = d.getString("courseId")
                    cid.isNullOrBlank() || cid in myCourseKeys
                }.map { d ->
                    val cid = d.getString("courseId")
                    UniAnnouncement(
                        announcementId = d.id,
                        title = d.getString("title").orEmpty(),
                        body = d.getString("body").orEmpty(),
                        category = d.getString("category").orEmpty().ifBlank { "COURSE_NOTICE" },
                        courseId = cid,
                        courseLabel = cid?.let { courseLabelById[it] ?: it },
                        departmentId = d.getString("departmentId"),
                        attachmentUrl = d.getString("attachmentUrl").orEmpty(),
                        publishedAt = d.getString("publishedAt").orEmpty(),
                        source = SyncSource.fromString(d.getString("source"))
                    )
                }.sortedByDescending { it.publishedAt }

                val todayName = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH).uppercase()
                val totalStudents = assignedCourses.flatMap { it.enrolledStudents }.distinctBy { it.studentId }.size

                Result.success(
                    TeacherAcademicWorkspace(
                        universityName = uniName,
                        universityLogoUrl = uniLogoUrl,
                        employeeIdLabel = profile.displayInstitutionalId ?: "—",
                        departmentName = deptNameById[profile.departmentId.orEmpty()] ?: profile.departmentId ?: "Faculty",
                        assignedCourses = assignedCourses,
                        totalEnrolledStudents = totalStudents,
                        attendanceHistory = myAtt,
                        assignments = myAssignments,
                        results = myResults,
                        timetable = myTimetable,
                        todaysTimetable = myTimetable.filter { it.dayOfWeek == todayName },
                        quizzes = myQuizzes,
                        announcements = myAnnouncements,
                        erpDiagnosticMessage = teacherErpDiagnostic
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // ---- Authorized Teacher Write Operations (strictly source = "CAMPUSFLOW") ----

    suspend fun markCourseAttendance(
        profile: UserProfile,
        courseId: String,
        sessionDate: String,
        studentStatuses: Map<String, String>
    ): Result<Int> = withContext(Dispatchers.IO) {
        val uniId = profile.universityId?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing universityId."))
        if (!profile.role.isTeacherOrStaff) {
            return@withContext Result.failure(IllegalStateException("Only authorized Teacher/Staff accounts can mark attendance."))
        }
        if (courseId.isBlank() || sessionDate.isBlank() || studentStatuses.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select a course, valid date, and at least one student."))
        }

        try {
            val col = firestore.collection("universities").document(uniId).collection("attendanceRecords")
            val batch = firestore.batch()
            var written = 0
            val now = System.currentTimeMillis()

            for ((studentId, status) in studentStatuses) {
                val safeCourse = courseId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val safeStudent = studentId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val docId = "att_cf_${safeCourse}_${safeStudent}_$sessionDate"
                val docRef = col.document(docId)
                val existing = runCatching { docRef.get().await() }.getOrNull()
                if (existing?.exists() == true && existing.getString("source") == SyncSource.EXTERNAL.name) {
                    // External ownership rule: never silently overwrite EXTERNAL ERP attendance records
                    continue
                }
                batch.set(
                    docRef,
                    mapOf(
                        "attendanceId" to docId,
                        "universityId" to uniId,
                        "studentId" to studentId,
                        "courseId" to courseId,
                        "sessionDate" to sessionDate,
                        "status" to status.uppercase(),
                        "markedByFacultyId" to (profile.displayInstitutionalId ?: profile.uid),
                        "markedByUid" to profile.uid,
                        "markedByName" to profile.fullName,
                        "source" to SyncSource.CAMPUSFLOW.name,
                        "readOnlyForStudents" to true,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                written++
            }
            if (written > 0) batch.commit().await()
            Result.success(written)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishAssignment(
        profile: UserProfile,
        courseId: String,
        title: String,
        description: String,
        dueDate: String,
        maxMarks: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uniId = profile.universityId?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing universityId."))
        if (!profile.role.isTeacherOrStaff) {
            return@withContext Result.failure(IllegalStateException("Unauthorized role."))
        }
        if (courseId.isBlank() || title.isBlank() || dueDate.isBlank() || maxMarks <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Course, title, deadline, and positive marks are required."))
        }

        try {
            val docId = "asg_cf_${UUID.randomUUID().toString().take(8)}"
            firestore.collection("universities").document(uniId)
                .collection("academicAssignments").document(docId)
                .set(
                    mapOf(
                        "assignmentId" to docId,
                        "universityId" to uniId,
                        "courseId" to courseId,
                        "facultyId" to (profile.displayInstitutionalId ?: profile.uid),
                        "teacherName" to profile.fullName,
                        "title" to title.trim(),
                        "description" to description.trim(),
                        "dueDate" to dueDate.trim(),
                        "maxMarks" to maxMarks,
                        "attachmentUrl" to "",
                        "source" to SyncSource.CAMPUSFLOW.name,
                        "readOnlyForStudents" to true,
                        "createdByUid" to profile.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishExamResult(
        profile: UserProfile,
        courseId: String,
        studentId: String,
        examType: String,
        marksObtained: Double,
        maxMarks: Double
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uniId = profile.universityId?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing universityId."))
        if (!profile.role.isTeacherOrStaff) {
            return@withContext Result.failure(IllegalStateException("Unauthorized role."))
        }
        if (courseId.isBlank() || studentId.isBlank() || maxMarks <= 0 || marksObtained < 0 || marksObtained > maxMarks) {
            return@withContext Result.failure(IllegalArgumentException("Enter valid student ID and marks (0..maxMarks)."))
        }

        try {
            val pct = (marksObtained / maxMarks) * 100.0
            val grade = when {
                pct >= 90 -> "A+"
                pct >= 80 -> "A"
                pct >= 70 -> "B+"
                pct >= 60 -> "B"
                pct >= 50 -> "C"
                else -> "D"
            }
            val docId = "res_cf_${UUID.randomUUID().toString().take(8)}"
            val publishedDate = LocalDate.now().toString()
            firestore.collection("universities").document(uniId)
                .collection("examResults").document(docId)
                .set(
                    mapOf(
                        "resultId" to docId,
                        "universityId" to uniId,
                        "courseId" to courseId,
                        "studentId" to studentId.trim(),
                        "examType" to examType.trim().uppercase().ifBlank { "MIDTERM" },
                        "marksObtained" to marksObtained,
                        "maxMarks" to maxMarks,
                        "grade" to grade,
                        "publishedAt" to publishedDate,
                        "source" to SyncSource.CAMPUSFLOW.name,
                        "readOnlyForStudents" to true,
                        "createdByUid" to profile.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createCourseQuiz(
        profile: UserProfile,
        courseId: String,
        title: String,
        durationMinutes: Int,
        questions: List<UniQuizQuestion>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uniId = profile.universityId?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing universityId."))
        if (!profile.role.isTeacherOrStaff) {
            return@withContext Result.failure(IllegalStateException("Unauthorized role."))
        }
        if (courseId.isBlank() || title.isBlank() || durationMinutes <= 0 || questions.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Provide course, quiz title, duration, and at least 1 question."))
        }

        try {
            val docId = "quiz_cf_${UUID.randomUUID().toString().take(8)}"
            val totalMarks = questions.sumOf { it.marks.coerceAtLeast(1) }
            val questionMaps = questions.map { q ->
                mapOf(
                    "question" to q.question.trim(),
                    "options" to q.options.map { it.trim() },
                    "correctOptionIndex" to q.correctOptionIndex,
                    "marks" to q.marks.coerceAtLeast(1)
                )
            }
            firestore.collection("universities").document(uniId)
                .collection("courseQuizzes").document(docId)
                .set(
                    mapOf(
                        "quizId" to docId,
                        "universityId" to uniId,
                        "courseId" to courseId,
                        "title" to title.trim(),
                        "durationMinutes" to durationMinutes,
                        "totalMarks" to totalMarks,
                        "questions" to questionMaps,
                        "isPublished" to true,
                        "createdByUid" to profile.uid,
                        "createdByName" to profile.fullName,
                        "source" to SyncSource.CAMPUSFLOW.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishCourseAnnouncement(
        profile: UserProfile,
        courseId: String,
        title: String,
        body: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uniId = profile.universityId?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Missing universityId."))
        if (!profile.role.isTeacherOrStaff) {
            return@withContext Result.failure(IllegalStateException("Unauthorized role."))
        }
        if (courseId.isBlank() || title.isBlank() || body.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Course, title, and message body are required."))
        }

        try {
            val docId = "ann_cf_${UUID.randomUUID().toString().take(8)}"
            val today = LocalDate.now().toString()
            firestore.collection("universities").document(uniId)
                .collection("announcements").document(docId)
                .set(
                    mapOf(
                        "announcementId" to docId,
                        "universityId" to uniId,
                        "courseId" to courseId,
                        "departmentId" to profile.departmentId,
                        "title" to title.trim(),
                        "body" to body.trim(),
                        "category" to "COURSE_NOTICE",
                        "authorFacultyId" to (profile.displayInstitutionalId ?: profile.uid),
                        "attachmentUrl" to "",
                        "publishedAt" to today,
                        "isPublished" to true,
                        "source" to SyncSource.CAMPUSFLOW.name,
                        "createdByUid" to profile.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveTeachersForCourse(
        courseDoc: DocumentSnapshot,
        tcaDocs: List<DocumentSnapshot>,
        teacherByAnyId: Map<String, UniTeacherSummary>
    ): List<UniTeacherSummary> {
        val extId = courseDoc.getString("externalCourseId").orEmpty()
        val matched = LinkedHashMap<String, UniTeacherSummary>()

        @Suppress("UNCHECKED_CAST")
        val assignedFac = (courseDoc.get("assignedFacultyIds") as? List<String>).orEmpty()
        for (fid in assignedFac) {
            teacherByAnyId[fid]?.let { matched[it.id] = it }
        }
        for (tca in tcaDocs) {
            val cid = tca.getString("courseId").orEmpty()
            if (cid == courseDoc.id || (extId.isNotBlank() && cid == extId)) {
                val tid = tca.getString("teacherId").orEmpty()
                val resolved = teacherByAnyId[tid] ?: UniTeacherSummary(
                    id = tid,
                    employeeId = tid,
                    fullName = tca.getString("teacherName") ?: tid,
                    email = "",
                    designation = "Faculty",
                    source = SyncSource.fromString(tca.getString("source"))
                )
                matched[resolved.id] = resolved
            }
        }
        return matched.values.toList()
    }

    private fun mapQuizDoc(d: DocumentSnapshot, courseLabelById: Map<String, String>): UniCourseQuiz {
        val cid = d.getString("courseId").orEmpty()
        @Suppress("UNCHECKED_CAST")
        val rawQs = (d.get("questions") as? List<Map<String, Any?>>).orEmpty()
        val questions = rawQs.map { q ->
            @Suppress("UNCHECKED_CAST")
            val opts = (q["options"] as? List<String>).orEmpty()
            UniQuizQuestion(
                question = (q["question"] as? String).orEmpty(),
                options = opts,
                correctOptionIndex = ((q["correctOptionIndex"] as? Number)?.toInt() ?: 0),
                marks = ((q["marks"] as? Number)?.toInt() ?: 1)
            )
        }
        return UniCourseQuiz(
            quizId = d.id,
            courseId = cid,
            courseLabel = courseLabelById[cid] ?: cid,
            title = d.getString("title").orEmpty(),
            durationMinutes = (d.getLong("durationMinutes") ?: 15L).toInt(),
            totalMarks = (d.getLong("totalMarks") ?: questions.sumOf { it.marks }.toLong()).toInt(),
            questions = questions,
            isPublished = d.getBoolean("isPublished") != false,
            createdByName = d.getString("createdByName").orEmpty(),
            source = SyncSource.fromString(d.getString("source"))
        )
    }

    private fun buildSubjectAttendance(records: List<UniAttendanceRecord>): List<SubjectAttendanceSummary> {
        return records.groupBy { it.courseId }.map { (courseId, list) ->
            val p = list.count { it.status == "PRESENT" }
            val l = list.count { it.status == "LATE" }
            val a = list.count { it.status == "ABSENT" }
            val total = list.size
            val pct = if (total > 0) (((p + l).toDouble() / total) * 1000.0).toInt() / 10.0 else 0.0
            SubjectAttendanceSummary(
                courseId = courseId,
                courseLabel = list.first().courseLabel,
                presentCount = p,
                lateCount = l,
                absentCount = a,
                totalClasses = total,
                percentage = pct
            )
        }
    }

    private fun mapFromErpFallback(
        uniName: String,
        uniLogoUrl: String,
        profile: UserProfile,
        feed: StudentErpAcademicFeed,
        resources: List<UniAcademicResource>,
        quizzes: List<UniCourseQuiz>,
        diagnosticMessage: String? = null
    ): StudentAcademicWorkspace {
        val courses = feed.enrolledCourses.map { item ->
            UniCourse(
                courseId = item.course.courseId,
                externalCourseId = item.course.courseId,
                courseCode = item.course.courseCode,
                courseName = item.course.courseName,
                departmentId = item.course.departmentId,
                credits = item.course.credits,
                duration = item.course.duration,
                description = item.course.description,
                section = item.section,
                assignedTeachers = item.course.assignedTeachers.map { t ->
                    UniTeacherSummary(
                        id = t.facultyId,
                        employeeId = t.employeeId,
                        fullName = t.fullName,
                        email = t.email,
                        designation = t.designation,
                        departmentId = t.departmentId,
                        source = SyncSource.EXTERNAL
                    )
                },
                source = SyncSource.EXTERNAL
            )
        }
        val att = feed.attendanceRecords.map { r ->
            UniAttendanceRecord(
                attendanceId = r.attendanceId,
                studentId = r.studentId,
                courseId = r.courseId,
                courseLabel = feed.courseNameById[r.courseId] ?: r.courseId,
                sessionDate = r.sessionDate,
                status = r.status,
                markedByName = feed.teacherNameById[r.markedByFacultyId] ?: r.markedByFacultyId,
                source = SyncSource.EXTERNAL
            )
        }
        val tt = feed.timetable.map { s ->
            UniTimetableSlot(
                slotId = s.slotId,
                courseId = s.courseId,
                courseLabel = feed.courseNameById[s.courseId] ?: s.courseId,
                teacherName = feed.teacherNameById[s.facultyId] ?: s.facultyId,
                dayOfWeek = s.dayOfWeek,
                startTime = s.startTime,
                endTime = s.endTime,
                room = s.room,
                section = s.section,
                source = SyncSource.EXTERNAL
            )
        }
        val todayName = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH).uppercase()

        return StudentAcademicWorkspace(
            universityName = uniName,
            universityLogoUrl = uniLogoUrl,
            departmentName = feed.student?.departmentId ?: profile.departmentId ?: "General",
            semesterLabel = feed.student?.let { "Semester ${it.semesterNumber}" } ?: "Current Term",
            studentIdLabel = feed.student?.institutionalId ?: profile.displayInstitutionalId ?: "—",
            courses = courses,
            overallAttendancePercentage = feed.attendancePercentage,
            presentCount = feed.presentCount,
            absentCount = feed.absentCount,
            lateCount = feed.lateCount,
            totalClasses = att.size,
            subjectAttendance = buildSubjectAttendance(att),
            attendanceRecords = att,
            assignments = feed.assignments.map { a ->
                UniAssignment(
                    assignmentId = a.assignmentId,
                    courseId = a.courseId,
                    courseLabel = feed.courseNameById[a.courseId] ?: a.courseId,
                    teacherName = feed.teacherNameById[a.facultyId] ?: a.facultyId,
                    title = a.title,
                    description = a.description,
                    dueDate = a.dueDate,
                    maxMarks = a.maxMarks,
                    attachmentUrl = a.attachmentUrl,
                    source = SyncSource.EXTERNAL
                )
            },
            results = feed.results.map { r ->
                UniExamResult(
                    resultId = r.resultId,
                    studentId = r.studentId,
                    courseId = r.courseId,
                    courseLabel = feed.courseNameById[r.courseId] ?: r.courseId,
                    semesterLabel = r.semesterId,
                    examType = r.examType,
                    marksObtained = r.marksObtained,
                    maxMarks = r.maxMarks,
                    percentage = if (r.maxMarks > 0) ((r.marksObtained / r.maxMarks) * 1000.0).toInt() / 10.0 else 0.0,
                    grade = r.grade,
                    publishedAt = r.publishedAt,
                    source = SyncSource.EXTERNAL
                )
            },
            overallAveragePercentage = feed.resultsAveragePercentage,
            timetable = tt,
            todaysTimetable = tt.filter { it.dayOfWeek == todayName },
            announcements = feed.announcements.map { n ->
                UniAnnouncement(
                    announcementId = n.announcementId,
                    title = n.title,
                    body = n.body,
                    category = n.category,
                    courseId = n.courseId,
                    courseLabel = n.courseId?.let { feed.courseNameById[it] ?: it },
                    departmentId = n.departmentId,
                    attachmentUrl = n.attachmentUrl,
                    publishedAt = n.publishedAt,
                    source = SyncSource.EXTERNAL
                )
            },
            resources = resources,
            courseQuizzes = quizzes,
            erpDiagnosticMessage = diagnosticMessage
        )
    }

    private fun dayOrder(day: String): Int = when (day.uppercase()) {
        "MONDAY" -> 1
        "TUESDAY" -> 2
        "WEDNESDAY" -> 3
        "THURSDAY" -> 4
        "FRIDAY" -> 5
        "SATURDAY" -> 6
        "SUNDAY" -> 7
        else -> 8
    }
}
