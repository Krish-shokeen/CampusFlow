package com.example.campusflow.data.sync

enum class SyncSource {
    CAMPUSFLOW,
    EXTERNAL;

    companion object {
        fun fromString(value: String?): SyncSource {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CAMPUSFLOW
        }
    }
}

enum class SyncModule(val displayName: String) {
    ALL("All Modules"),
    UNIVERSITY("University"),
    DEPARTMENTS("Departments"),
    SEMESTERS("Semesters"),
    STUDENTS("Students"),
    FACULTY("Faculty"),
    COURSES("Courses"),
    ENROLLMENTS("Enrollments"),
    COURSE_ASSIGNMENTS("Teacher Assignments"),
    ATTENDANCE("Attendance"),
    ASSIGNMENTS("Assignments"),
    RESULTS("Results"),
    TIMETABLE("Timetable"),
    ANNOUNCEMENTS("Announcements")
}

enum class SyncRunStatus {
    IDLE,
    RUNNING,
    SUCCESS,
    PARTIAL_FAILURE,
    FAILED
}

enum class SyncDecision {
    CREATE,
    UPDATE,
    SKIP_UNCHANGED,
    CONFLICT_NATIVE_OWNED,
    CONFLICT_ID_MISMATCH
}

data class ExistingRecordSnapshot(
    val docId: String,
    val source: SyncSource,
    val externalRecordId: String?,
    val externalContentHash: String?
)

data class MappedSyncRecord(
    val deterministicDocId: String,
    val naturalKeyField: String?,
    val naturalKeyValue: String?,
    val externalRecordId: String,
    val contentHash: String,
    val payload: Map<String, Any?>
)

data class SyncModuleProgress(
    val module: SyncModule,
    val status: SyncRunStatus = SyncRunStatus.IDLE,
    val importedCount: Int = 0,
    val updatedCount: Int = 0,
    val skippedCount: Int = 0,
    val conflictCount: Int = 0,
    val failedCount: Int = 0,
    val errorMessage: String? = null
)

data class SyncConflictRecord(
    val conflictId: String = "",
    val syncId: String = "",
    val universityId: String = "",
    val module: String = "",
    val externalRecordId: String = "",
    val existingDocId: String = "",
    val existingSource: String = SyncSource.CAMPUSFLOW.name,
    val reason: String = "",
    val detectedAtMillis: Long = 0L
)

data class SyncLogEntry(
    val syncId: String = "",
    val universityId: String = "",
    val sourceSystem: String = "",
    val module: String = "",
    val startedAtMillis: Long = 0L,
    val completedAtMillis: Long = 0L,
    val status: SyncRunStatus = SyncRunStatus.IDLE,
    val importedCount: Int = 0,
    val updatedCount: Int = 0,
    val skippedCount: Int = 0,
    val conflictCount: Int = 0,
    val failedCount: Int = 0,
    val errorDetails: String? = null
)
