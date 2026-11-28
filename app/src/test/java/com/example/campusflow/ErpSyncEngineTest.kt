package com.example.campusflow

import com.example.campusflow.data.remote.erp.ErpAnnouncementDto
import com.example.campusflow.data.remote.erp.ErpAssignmentDto
import com.example.campusflow.data.remote.erp.ErpAttendanceDto
import com.example.campusflow.data.remote.erp.ErpCourseDto
import com.example.campusflow.data.remote.erp.ErpDepartmentDto
import com.example.campusflow.data.remote.erp.ErpResultDto
import com.example.campusflow.data.remote.erp.ErpStudentDto
import com.example.campusflow.data.sync.ErpDataMapper
import com.example.campusflow.data.sync.ErpOwnershipResolver
import com.example.campusflow.data.sync.ExistingRecordSnapshot
import com.example.campusflow.data.sync.SyncDecision
import com.example.campusflow.data.sync.SyncRunStatus
import com.example.campusflow.data.sync.SyncSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErpSyncEngineTest {

    @Test
    fun firstSyncCreatesExternalRecord_andRepeatedIdenticalSyncSkipsDuplicate() {
        val dto = ErpStudentDto(
            studentId = "NSU-STU-001",
            universityId = "krm001",
            institutionalId = "NSU-STU-001",
            fullName = "Aarav Sharma",
            email = "aarav.001@northstar.edu.example",
            departmentId = "NSU-DEPT-CSE",
            semesterId = "NSU-SEM-2026-FALL",
            semesterNumber = 3,
            program = "B.Tech CSE",
            enrollmentYear = 2024,
            status = "ACTIVE",
            externalRecordId = "ext_stu_001"
        )

        val mapped = ErpDataMapper.mapStudent(dto, "krm001", "KRMU_MOCK_ERP", 1_700_000_000_000L)
            .getOrThrow()

        // 1. First sync: no existing record -> CREATE
        val firstDecision = ErpOwnershipResolver.resolve(
            existing = null,
            incomingExternalId = mapped.externalRecordId,
            incomingContentHash = mapped.contentHash
        )
        assertEquals(SyncDecision.CREATE, firstDecision)
        assertEquals("EXTERNAL", mapped.payload["source"])
        assertEquals("KRMU_MOCK_ERP", mapped.payload["sourceSystem"])
        assertEquals("ext_stu_001", mapped.payload["externalRecordId"])

        // 2. Second sync with identical record -> SKIP_UNCHANGED (no duplicate created!)
        val snapshot = ExistingRecordSnapshot(
            docId = mapped.deterministicDocId,
            source = SyncSource.EXTERNAL,
            externalRecordId = mapped.externalRecordId,
            externalContentHash = mapped.contentHash
        )
        val secondDecision = ErpOwnershipResolver.resolve(
            existing = snapshot,
            incomingExternalId = mapped.externalRecordId,
            incomingContentHash = mapped.contentHash
        )
        assertEquals(SyncDecision.SKIP_UNCHANGED, secondDecision)

        // 3. Modified external record -> UPDATE cleanly
        val updatedDto = dto.copy(semesterNumber = 4)
        val remapped = ErpDataMapper.mapStudent(updatedDto, "krm001", "KRMU_MOCK_ERP", 1_700_000_100_000L)
            .getOrThrow()
        assertNotEquals(mapped.contentHash, remapped.contentHash)
        val thirdDecision = ErpOwnershipResolver.resolve(
            existing = snapshot,
            incomingExternalId = remapped.externalRecordId,
            incomingContentHash = remapped.contentHash
        )
        assertEquals(SyncDecision.UPDATE, thirdDecision)
    }

    @Test
    fun nativeCampusFlowRecordIsNeverOverwritten_andConflictIsDetected() {
        val courseDto = ErpCourseDto(
            courseId = "NSU-CSE-101",
            universityId = "krm001",
            departmentId = "NSU-DEPT-CSE",
            semesterId = "NSU-SEM-2026-FALL",
            courseCode = "CS101",
            courseName = "Data Structures & Algorithms",
            credits = 4,
            externalRecordId = "ext_course_cs101"
        )
        val mapped = ErpDataMapper.mapCourse(courseDto, "krm001", "KRMU_MOCK_ERP", 1_700_000_000_000L)
            .getOrThrow()

        val nativeExisting = ExistingRecordSnapshot(
            docId = "native_course_cs101",
            source = SyncSource.CAMPUSFLOW,
            externalRecordId = null,
            externalContentHash = null
        )

        val decision = ErpOwnershipResolver.resolve(
            existing = nativeExisting,
            incomingExternalId = mapped.externalRecordId,
            incomingContentHash = mapped.contentHash
        )
        assertEquals(SyncDecision.CONFLICT_NATIVE_OWNED, decision)
    }

    @Test
    fun externalIdMismatchEmitsConflictInsteadOfOverwriting() {
        val existingExternal = ExistingRecordSnapshot(
            docId = "ext_dept_cse",
            source = SyncSource.EXTERNAL,
            externalRecordId = "ext_dept_old",
            externalContentHash = "abc"
        )
        val decision = ErpOwnershipResolver.resolve(
            existing = existingExternal,
            incomingExternalId = "ext_dept_new",
            incomingContentHash = "xyz"
        )
        assertEquals(SyncDecision.CONFLICT_ID_MISMATCH, decision)
    }

    @Test
    fun validationRejectsMalformedRecords_andRunStatusNeverReportsFalseSuccess() {
        val badAttendance = ErpAttendanceDto(
            attendanceId = "ATT-BAD",
            studentId = "NSU-STU-001",
            courseId = "NSU-CSE-101",
            sessionDate = "2026-11-23",
            status = "INVALID_STATUS"
        )
        assertTrue(ErpDataMapper.mapAttendance(badAttendance, "krm001", "KRMU_MOCK_ERP", 1L).isFailure)

        val badResult = ErpResultDto(
            resultId = "RES-BAD",
            studentId = "NSU-STU-001",
            courseId = "NSU-CSE-101",
            marksObtained = -5.0,
            maxMarks = 100.0
        )
        assertTrue(ErpDataMapper.mapResult(badResult, "krm001", "KRMU_MOCK_ERP", 1L).isFailure)

        val partial = ErpOwnershipResolver.computeRunStatus(
            importedCount = 10,
            updatedCount = 0,
            skippedCount = 0,
            conflictCount = 0,
            failedCount = 2,
            fatalError = null
        )
        assertEquals(SyncRunStatus.PARTIAL_FAILURE, partial)

        val failed = ErpOwnershipResolver.computeRunStatus(
            importedCount = 0,
            updatedCount = 0,
            skippedCount = 0,
            conflictCount = 0,
            failedCount = 1,
            fatalError = "Unauthorized (401)"
        )
        assertEquals(SyncRunStatus.FAILED, failed)
    }

    @Test
    fun deterministicDocIdsAndMappersAreConsistent() {
        val dept = ErpDepartmentDto(
            departmentId = "NSU-DEPT-CSE",
            departmentCode = "cse",
            departmentName = "Computer Science",
            externalRecordId = "ext_dept_nsu_cse"
        )
        val asg = ErpAssignmentDto(
            assignmentId = "NSU-ASG-001",
            courseId = "NSU-CSE-101",
            facultyId = "NSU-FAC-001",
            title = "AVL Trees",
            dueDate = "2026-12-05",
            maxMarks = 100
        )
        val ann = ErpAnnouncementDto(
            announcementId = "NSU-ANN-001",
            title = "Exam Schedule",
            body = "Published",
            publishedAt = "2026-11-20T09:00:00Z"
        )

        val mDept = ErpDataMapper.mapDepartment(dept, "krm001", "KRMU_MOCK_ERP", 10L).getOrThrow()
        val mAsg = ErpDataMapper.mapAssignment(asg, "krm001", "KRMU_MOCK_ERP", 10L).getOrThrow()
        val mAnn = ErpDataMapper.mapAnnouncement(ann, "krm001", "KRMU_MOCK_ERP", 10L).getOrThrow()

        assertEquals("ext_dept_ext_dept_nsu_cse", mDept.deterministicDocId)
        assertEquals("CSE", mDept.payload["departmentCode"])
        assertEquals("ext_asg_nsu_asg_001", mAsg.deterministicDocId)
        assertEquals(true, mAsg.payload["readOnlyForStudents"])
        assertEquals("ext_ann_nsu_ann_001", mAnn.deterministicDocId)
    }
}
