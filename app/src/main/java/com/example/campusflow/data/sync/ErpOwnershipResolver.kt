package com.example.campusflow.data.sync

/**
 * Pure ownership, duplicate detection, and conflict resolution engine.
 *
 * Ownership Rules:
 * 1. Missing existing document -> CREATE as EXTERNAL.
 * 2. Existing document with source == CAMPUSFLOW (or legacy doc without EXTERNAL source) ->
 *    never overwrite native records; emit CONFLICT_NATIVE_OWNED.
 * 3. Existing document with source == EXTERNAL ->
 *    - If externalRecordId differs -> emit CONFLICT_ID_MISMATCH rather than overwriting.
 *    - If externalContentHash matches -> SKIP_UNCHANGED (zero duplicate writes).
 *    - Otherwise -> UPDATE external-owned fields while preserving original createdAt.
 */
object ErpOwnershipResolver {

    fun deterministicDocId(prefix: String, externalId: String): String {
        val cleanId = externalId.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(80)
        return "ext_${prefix}_$cleanId"
    }

    fun resolve(
        existing: ExistingRecordSnapshot?,
        incomingExternalId: String,
        incomingContentHash: String
    ): SyncDecision {
        if (existing == null) {
            return SyncDecision.CREATE
        }
        if (existing.source == SyncSource.CAMPUSFLOW) {
            return SyncDecision.CONFLICT_NATIVE_OWNED
        }
        val existingExtId = existing.externalRecordId?.trim().orEmpty()
        if (existingExtId.isNotEmpty() && existingExtId != incomingExternalId.trim()) {
            return SyncDecision.CONFLICT_ID_MISMATCH
        }
        if (existing.externalContentHash == incomingContentHash) {
            return SyncDecision.SKIP_UNCHANGED
        }
        return SyncDecision.UPDATE
    }

    fun computeRunStatus(
        importedCount: Int,
        updatedCount: Int,
        skippedCount: Int,
        conflictCount: Int,
        failedCount: Int,
        fatalError: String?
    ): SyncRunStatus {
        if (fatalError != null && importedCount == 0 && updatedCount == 0 && skippedCount == 0) {
            return SyncRunStatus.FAILED
        }
        if (failedCount > 0 || fatalError != null) {
            return SyncRunStatus.PARTIAL_FAILURE
        }
        if (importedCount + updatedCount + skippedCount + conflictCount == 0 && fatalError != null) {
            return SyncRunStatus.FAILED
        }
        return SyncRunStatus.SUCCESS
    }
}
