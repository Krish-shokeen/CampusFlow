package com.example.campusflow.data.repository

import com.example.campusflow.data.preferences.ErpPreferencesRepository
import com.example.campusflow.data.remote.erp.ErpApiService
import com.example.campusflow.data.remote.erp.ErpClientFactory
import com.example.campusflow.data.remote.erp.ErpPaginatedResponse
import com.example.campusflow.data.sync.ErpDataMapper
import com.example.campusflow.data.sync.ErpOwnershipResolver
import com.example.campusflow.data.sync.ExistingRecordSnapshot
import com.example.campusflow.data.sync.MappedSyncRecord
import com.example.campusflow.data.sync.SyncConflictRecord
import com.example.campusflow.data.sync.SyncDecision
import com.example.campusflow.data.sync.SyncLogEntry
import com.example.campusflow.data.sync.SyncModule
import com.example.campusflow.data.sync.SyncModuleProgress
import com.example.campusflow.data.sync.SyncRunStatus
import com.example.campusflow.data.sync.SyncSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

data class SyncModuleExecutionResult(
    val progress: SyncModuleProgress,
    val logEntry: SyncLogEntry,
    val conflicts: List<SyncConflictRecord>
)

data class FullSyncExecutionResult(
    val overallStatus: SyncRunStatus,
    val moduleResults: List<SyncModuleExecutionResult>,
    val totalImported: Int,
    val totalUpdated: Int,
    val totalSkipped: Int,
    val totalConflicts: Int,
    val totalFailed: Int,
    val errorSummary: String?
)

/**
 * Controlled External ERP -> Cloud Firestore Synchronization Engine.
 * Enforces deterministic document IDs, external-vs-native source ownership, conflict logging,
 * partial-failure resilience, and non-overlapping execution via Mutex.
 */
class ErpSyncRepository(
    private val erpPreferencesRepository: ErpPreferencesRepository,
    private val clientFactory: ErpClientFactory,
    private val firestore: FirebaseFirestore
) {
    private val syncMutex = Mutex()

    private suspend fun activeApi(): ErpApiService {
        val cfg = erpPreferencesRepository.getCurrentConfig()
        clientFactory.updateToken(cfg.bearerToken)
        return clientFactory.getService(cfg.baseUrl)
    }

    private suspend fun <T> fetchAllPages(
        fetchPage: suspend (page: Int) -> ErpPaginatedResponse<T>
    ): List<T> {
        val first = fetchPage(1)
        if (first.totalPages <= 1) return first.items
        val all = first.items.toMutableList()
        for (p in 2..first.totalPages) {
            all.addAll(fetchPage(p).items)
        }
        return all
    }

    suspend fun syncAllModules(universityIdOverride: String? = null): Result<FullSyncExecutionResult> =
        withContext(Dispatchers.IO) {
            if (!syncMutex.tryLock()) {
                return@withContext Result.failure(
                    IllegalStateException("A synchronization run is already in progress.")
                )
            }
            try {
                val orderedModules = listOf(
                    SyncModule.UNIVERSITY,
                    SyncModule.DEPARTMENTS,
                    SyncModule.SEMESTERS,
                    SyncModule.FACULTY,
                    SyncModule.COURSES,
                    SyncModule.STUDENTS,
                    SyncModule.ENROLLMENTS,
                    SyncModule.COURSE_ASSIGNMENTS,
                    SyncModule.ATTENDANCE,
                    SyncModule.ASSIGNMENTS,
                    SyncModule.RESULTS,
                    SyncModule.TIMETABLE,
                    SyncModule.ANNOUNCEMENTS
                )

                val results = mutableListOf<SyncModuleExecutionResult>()
                for (module in orderedModules) {
                    val res = executeSingleModuleInternal(module, universityIdOverride)
                    results.add(res)
                }

                val imported = results.sumOf { it.progress.importedCount }
                val updated = results.sumOf { it.progress.updatedCount }
                val skipped = results.sumOf { it.progress.skippedCount }
                val conflicts = results.sumOf { it.progress.conflictCount }
                val failed = results.sumOf { it.progress.failedCount }
                val errors = results.mapNotNull { it.progress.errorMessage }.distinct()

                val overallStatus = when {
                    results.all { it.progress.status == SyncRunStatus.FAILED } -> SyncRunStatus.FAILED
                    failed > 0 || results.any { it.progress.status != SyncRunStatus.SUCCESS } ->
                        SyncRunStatus.PARTIAL_FAILURE
                    else -> SyncRunStatus.SUCCESS
                }

                Result.success(
                    FullSyncExecutionResult(
                        overallStatus = overallStatus,
                        moduleResults = results,
                        totalImported = imported,
                        totalUpdated = updated,
                        totalSkipped = skipped,
                        totalConflicts = conflicts,
                        totalFailed = failed,
                        errorSummary = errors.takeIf { it.isNotEmpty() }?.joinToString(" | ")
                    )
                )
            } finally {
                syncMutex.unlock()
            }
        }

    suspend fun syncSingleModule(
        module: SyncModule,
        universityIdOverride: String? = null
    ): Result<SyncModuleExecutionResult> = withContext(Dispatchers.IO) {
        if (!syncMutex.tryLock()) {
            return@withContext Result.failure(
                IllegalStateException("A synchronization run is already in progress.")
            )
        }
        try {
            val res = executeSingleModuleInternal(module, universityIdOverride)
            Result.success(res)
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun executeSingleModuleInternal(
        module: SyncModule,
        universityIdOverride: String?
    ): SyncModuleExecutionResult {
        val syncId = "sync_${module.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
        val startedAt = System.currentTimeMillis()
        var targetUniversityId = universityIdOverride?.trim().orEmpty()
        var sourceSystem = "EXTERNAL_ERP"

        var imported = 0
        var updated = 0
        var skipped = 0
        var conflictCount = 0
        var failed = 0
        val errors = mutableListOf<String>()
        val conflicts = mutableListOf<SyncConflictRecord>()

        try {
            val api = activeApi()
            val uniInfo = api.getUniversityInfo()
            if (targetUniversityId.isEmpty()) {
                targetUniversityId = uniInfo.universityId
            }
            sourceSystem = uniInfo.sourceSystem.ifBlank { "EXTERNAL_ERP" }
            val now = System.currentTimeMillis()

            when (module) {
                SyncModule.UNIVERSITY -> {
                    firestore.collection("universities").document(targetUniversityId)
                        .set(
                            mapOf(
                                "universityId" to targetUniversityId,
                                "erpSourceSystem" to sourceSystem,
                                "erpLastSyncedAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            ),
                            SetOptions.merge()
                        )
                        .await()
                    updated = 1
                }

                SyncModule.DEPARTMENTS -> {
                    val items = fetchAllPages { p -> api.getDepartments(p, 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapDepartment(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid department") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        universityId = targetUniversityId,
                        syncId = syncId,
                        module = module,
                        subcollection = "departments",
                        records = mapped,
                        now = now,
                        onCounts = { c, u, s, cf, f, newConflicts, err ->
                            imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                            conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                        }
                    )
                }

                SyncModule.SEMESTERS -> {
                    val items = fetchAllPages { p -> api.getSemesters(p, 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapSemester(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid semester") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "semesters", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.FACULTY -> {
                    val items = fetchAllPages { p -> api.getFaculty(page = p, pageSize = 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapFaculty(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid faculty") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "faculty", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.COURSES -> {
                    val items = fetchAllPages { p -> api.getCourses(page = p, pageSize = 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapCourse(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid course") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "courses", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.STUDENTS -> {
                    val items = fetchAllPages { p -> api.getStudents(page = p, pageSize = 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapStudent(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid student") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "importedStudents", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.ENROLLMENTS -> {
                    val items = fetchAllPages { p -> api.getEnrollments(page = p, pageSize = 100) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapEnrollment(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid enrollment") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "enrollments", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.COURSE_ASSIGNMENTS -> {
                    val assignments = fetchAllPages { p -> api.getCourseAssignments(page = p, pageSize = 100) }
                    val facultyMap = fetchAllPages { p -> api.getFaculty(page = p, pageSize = 50) }
                        .associateBy { it.facultyId }
                    val enrollments = fetchAllPages { p -> api.getEnrollments(page = p, pageSize = 100) }
                    val studentsByCourse = enrollments.groupBy { it.courseId }
                        .mapValues { e -> e.value.map { it.studentId }.distinct() }

                    val mapped = assignments.mapNotNull { dto ->
                        val teacherName = facultyMap[dto.facultyId]?.fullName ?: dto.facultyId
                        val studentIds = studentsByCourse[dto.courseId].orEmpty()
                        ErpDataMapper.mapCourseAssignment(
                            dto, teacherName, studentIds, targetUniversityId, sourceSystem, now
                        )
                            .onFailure { failed++; errors.add(it.message ?: "Invalid course assignment") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "courseAssignments", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.ATTENDANCE -> {
                    val items = fetchAllPages { p -> api.getAttendance(page = p, pageSize = 100) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapAttendance(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid attendance") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "attendanceRecords", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.ASSIGNMENTS -> {
                    val items = fetchAllPages { p -> api.getAssignments(page = p, pageSize = 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapAssignment(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid assignment") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "academicAssignments", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.RESULTS -> {
                    val items = fetchAllPages { p -> api.getResults(page = p, pageSize = 100) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapResult(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid result") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "examResults", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.TIMETABLE -> {
                    val items = fetchAllPages { p -> api.getTimetable(page = p, pageSize = 100) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapTimetableSlot(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid timetable slot") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "timetable", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.ANNOUNCEMENTS -> {
                    val items = fetchAllPages { p -> api.getAnnouncements(page = p, pageSize = 50) }
                    val mapped = items.mapNotNull { dto ->
                        ErpDataMapper.mapAnnouncement(dto, targetUniversityId, sourceSystem, now)
                            .onFailure { failed++; errors.add(it.message ?: "Invalid announcement") }
                            .getOrNull()
                    }
                    syncMappedRecords(
                        targetUniversityId, syncId, module, "announcements", mapped, now
                    ) { c, u, s, cf, f, newConflicts, err ->
                        imported += c; updated += u; skipped += s; conflictCount += cf; failed += f
                        conflicts.addAll(newConflicts); err?.let { errors.add(it) }
                    }
                }

                SyncModule.ALL -> Unit
            }

            erpPreferencesRepository.recordSuccessfulRequest("Sync ${module.displayName}")
        } catch (t: Throwable) {
            val mappedError = clientFactory.mapException(t)
            val msg = when (mappedError) {
                is FirebaseFirestoreException ->
                    if (mappedError.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        "Firestore rejected writes (requires University Admin or Super Admin Custom Claims; Spark-plan security rules block non-admin sync writes)."
                    } else {
                        "Firestore error (${mappedError.code}): ${mappedError.message}"
                    }
                else -> mappedError.message ?: "Synchronization error"
            }
            errors.add(msg)
            if (imported + updated + skipped + conflictCount == 0) {
                failed += 1
            }
        }

        val completedAt = System.currentTimeMillis()
        val status = ErpOwnershipResolver.computeRunStatus(
            importedCount = imported,
            updatedCount = updated,
            skippedCount = skipped,
            conflictCount = conflictCount,
            failedCount = failed,
            fatalError = errors.firstOrNull()
        )
        val errorSummary = errors.distinct().takeIf { it.isNotEmpty() }?.joinToString("; ")

        val logEntry = SyncLogEntry(
            syncId = syncId,
            universityId = targetUniversityId,
            sourceSystem = sourceSystem,
            module = module.name,
            startedAtMillis = startedAt,
            completedAtMillis = completedAt,
            status = status,
            importedCount = imported,
            updatedCount = updated,
            skippedCount = skipped,
            conflictCount = conflictCount,
            failedCount = failed,
            errorDetails = errorSummary
        )

        if (targetUniversityId.isNotEmpty()) {
            runCatching {
                firestore.collection("universities").document(targetUniversityId)
                    .collection("erpSyncLogs").document(syncId)
                    .set(
                        mapOf(
                            "syncId" to logEntry.syncId,
                            "universityId" to logEntry.universityId,
                            "sourceSystem" to logEntry.sourceSystem,
                            "module" to logEntry.module,
                            "startedAtMillis" to logEntry.startedAtMillis,
                            "completedAtMillis" to logEntry.completedAtMillis,
                            "status" to logEntry.status.name,
                            "importedCount" to logEntry.importedCount,
                            "updatedCount" to logEntry.updatedCount,
                            "skippedCount" to logEntry.skippedCount,
                            "conflictCount" to logEntry.conflictCount,
                            "failedCount" to logEntry.failedCount,
                            "errorDetails" to logEntry.errorDetails,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
        }

        val progress = SyncModuleProgress(
            module = module,
            status = status,
            importedCount = imported,
            updatedCount = updated,
            skippedCount = skipped,
            conflictCount = conflictCount,
            failedCount = failed,
            errorMessage = errorSummary
        )

        return SyncModuleExecutionResult(progress, logEntry, conflicts)
    }

    private suspend fun syncMappedRecords(
        universityId: String,
        syncId: String,
        module: SyncModule,
        subcollection: String,
        records: List<MappedSyncRecord>,
        now: Long,
        onCounts: (
            created: Int,
            updated: Int,
            skipped: Int,
            conflicts: Int,
            failed: Int,
            conflictRecords: List<SyncConflictRecord>,
            errorMessage: String?
        ) -> Unit
    ) {
        if (records.isEmpty()) {
            onCounts(0, 0, 0, 0, 0, emptyList(), null)
            return
        }

        val colRef = firestore.collection("universities").document(universityId).collection(subcollection)
        val existingSnap = colRef.get().await()

        val byDocId = HashMap<String, ExistingRecordSnapshot>(existingSnap.size())
        val byExternalId = HashMap<String, ExistingRecordSnapshot>(existingSnap.size())
        val byNaturalKey = HashMap<String, ExistingRecordSnapshot>(existingSnap.size())

        for (doc in existingSnap.documents) {
            val snap = doc.toSnapshotRecord()
            byDocId[doc.id] = snap
            snap.externalRecordId?.let { byExternalId[it] = snap }
            val natKey = extractNaturalKey(module, doc)
            if (natKey != null) byNaturalKey[natKey] = snap
        }

        var created = 0
        var updated = 0
        var skipped = 0
        var conflictCount = 0
        var failed = 0
        val conflictList = mutableListOf<SyncConflictRecord>()
        var lastError: String? = null

        val pendingWrites = mutableListOf<Pair<String, Map<String, Any?>>>()

        for (rec in records) {
            val existing = byDocId[rec.deterministicDocId]
                ?: byExternalId[rec.externalRecordId]
                ?: rec.naturalKeyValue?.let { byNaturalKey["${rec.naturalKeyField}:$it"] }

            when (val decision = ErpOwnershipResolver.resolve(existing, rec.externalRecordId, rec.contentHash)) {
                SyncDecision.CREATE -> {
                    val data = rec.payload.toMutableMap().apply {
                        put("createdAtMillis", now)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("lastSyncedAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    pendingWrites.add(rec.deterministicDocId to data)
                    created++
                }

                SyncDecision.UPDATE -> {
                    val targetDocId = existing?.docId ?: rec.deterministicDocId
                    val data = rec.payload.toMutableMap().apply {
                        put("lastSyncedAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    pendingWrites.add(targetDocId to data)
                    updated++
                }

                SyncDecision.SKIP_UNCHANGED -> {
                    skipped++
                }

                SyncDecision.CONFLICT_NATIVE_OWNED, SyncDecision.CONFLICT_ID_MISMATCH -> {
                    conflictCount++
                    val conflictId = "${syncId}_${rec.deterministicDocId}"
                    val reason = if (decision == SyncDecision.CONFLICT_NATIVE_OWNED) {
                        "Skipped external update because existing record '${existing?.docId}' is owned by CAMPUSFLOW."
                    } else {
                        "External ID '${rec.externalRecordId}' collided with existing external record '${existing?.externalRecordId}'."
                    }
                    conflictList.add(
                        SyncConflictRecord(
                            conflictId = conflictId,
                            syncId = syncId,
                            universityId = universityId,
                            module = module.name,
                            externalRecordId = rec.externalRecordId,
                            existingDocId = existing?.docId ?: "",
                            existingSource = existing?.source?.name ?: SyncSource.CAMPUSFLOW.name,
                            reason = reason,
                            detectedAtMillis = now
                        )
                    )
                }
            }
        }

        // Write in Firestore batches of 400 (max 500 per batch)
        for (chunk in pendingWrites.chunked(400)) {
            try {
                val batch = firestore.batch()
                for ((docId, payload) in chunk) {
                    batch.set(colRef.document(docId), payload, SetOptions.merge())
                }
                batch.commit().await()
            } catch (e: Exception) {
                failed += chunk.size
                if (created >= chunk.size) created -= chunk.size else updated = (updated - chunk.size).coerceAtLeast(0)
                lastError = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    "Firestore PERMISSION_DENIED on $subcollection (requires University Admin or Super Admin role)."
                } else {
                    e.message ?: "Batch write failed for $subcollection"
                }
            }
        }

        if (conflictList.isNotEmpty()) {
            val conflictCol = firestore.collection("universities").document(universityId).collection("erpSyncConflicts")
            for (chunk in conflictList.chunked(400)) {
                runCatching {
                    val batch = firestore.batch()
                    for (cf in chunk) {
                        batch.set(
                            conflictCol.document(cf.conflictId),
                            mapOf(
                                "conflictId" to cf.conflictId,
                                "syncId" to cf.syncId,
                                "universityId" to cf.universityId,
                                "module" to cf.module,
                                "externalRecordId" to cf.externalRecordId,
                                "existingDocId" to cf.existingDocId,
                                "existingSource" to cf.existingSource,
                                "reason" to cf.reason,
                                "detectedAtMillis" to cf.detectedAtMillis,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            }
        }

        onCounts(created, updated, skipped, conflictCount, failed, conflictList, lastError)
    }

    private fun DocumentSnapshot.toSnapshotRecord(): ExistingRecordSnapshot {
        val rawSource = getString("source")
        val source = SyncSource.fromString(rawSource)
        return ExistingRecordSnapshot(
            docId = id,
            source = source,
            externalRecordId = getString("externalRecordId"),
            externalContentHash = getString("externalContentHash")
        )
    }

    private fun extractNaturalKey(module: SyncModule, doc: DocumentSnapshot): String? {
        return when (module) {
            SyncModule.DEPARTMENTS -> doc.getString("departmentCode")?.let { "departmentCode:$it" }
            SyncModule.COURSES -> doc.getString("courseCode")?.let { "courseCode:$it" }
            SyncModule.FACULTY -> doc.getString("employeeId")?.let { "employeeId:$it" }
            SyncModule.STUDENTS -> doc.getString("studentId")?.let { "studentId:$it" }
            SyncModule.SEMESTERS -> doc.getString("externalSemesterId")?.let { "externalSemesterId:$it" }
            else -> null
        }
    }

    suspend fun fetchSyncHistory(universityId: String): Result<List<SyncLogEntry>> =
        withContext(Dispatchers.IO) {
            if (universityId.isBlank()) return@withContext Result.success(emptyList())
            try {
                val snap = firestore.collection("universities").document(universityId)
                    .collection("erpSyncLogs")
                    .orderBy("startedAtMillis", Query.Direction.DESCENDING)
                    .limit(40)
                    .get()
                    .await()
                val items = snap.docsToSyncLogs()
                Result.success(items)
            } catch (t: Throwable) {
                Result.failure(clientFactory.mapException(t))
            }
        }

    suspend fun fetchSyncConflicts(universityId: String): Result<List<SyncConflictRecord>> =
        withContext(Dispatchers.IO) {
            if (universityId.isBlank()) return@withContext Result.success(emptyList())
            try {
                val snap = firestore.collection("universities").document(universityId)
                    .collection("erpSyncConflicts")
                    .orderBy("detectedAtMillis", Query.Direction.DESCENDING)
                    .limit(40)
                    .get()
                    .await()
                val items = snap.documents.map { d ->
                    SyncConflictRecord(
                        conflictId = d.getString("conflictId") ?: d.id,
                        syncId = d.getString("syncId") ?: "",
                        universityId = d.getString("universityId") ?: universityId,
                        module = d.getString("module") ?: "",
                        externalRecordId = d.getString("externalRecordId") ?: "",
                        existingDocId = d.getString("existingDocId") ?: "",
                        existingSource = d.getString("existingSource") ?: SyncSource.CAMPUSFLOW.name,
                        reason = d.getString("reason") ?: "",
                        detectedAtMillis = d.getLong("detectedAtMillis") ?: 0L
                    )
                }
                Result.success(items)
            } catch (t: Throwable) {
                Result.failure(clientFactory.mapException(t))
            }
        }

    private fun com.google.firebase.firestore.QuerySnapshot.docsToSyncLogs(): List<SyncLogEntry> {
        return documents.map { d ->
            val rawStatus = d.getString("status")
            val parsedStatus = runCatching { SyncRunStatus.valueOf(rawStatus ?: "IDLE") }
                .getOrDefault(SyncRunStatus.IDLE)
            SyncLogEntry(
                syncId = d.getString("syncId") ?: d.id,
                universityId = d.getString("universityId") ?: "",
                sourceSystem = d.getString("sourceSystem") ?: "",
                module = d.getString("module") ?: "",
                startedAtMillis = d.getLong("startedAtMillis") ?: 0L,
                completedAtMillis = d.getLong("completedAtMillis") ?: 0L,
                status = parsedStatus,
                importedCount = (d.getLong("importedCount") ?: 0L).toInt(),
                updatedCount = (d.getLong("updatedCount") ?: 0L).toInt(),
                skippedCount = (d.getLong("skippedCount") ?: 0L).toInt(),
                conflictCount = (d.getLong("conflictCount") ?: 0L).toInt(),
                failedCount = (d.getLong("failedCount") ?: 0L).toInt(),
                errorDetails = d.getString("errorDetails")
            )
        }
    }
}
