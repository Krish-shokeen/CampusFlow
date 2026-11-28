package com.example.campusflow.data.repository

import com.example.campusflow.data.model.University
import com.example.campusflow.data.remote.AuthValidator
import com.example.campusflow.data.remote.FirebaseErrorMapper
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class UniversityRepository(
    private val authRepository: AuthRepository,
    private val firestore: FirebaseFirestore
) {

    /**
     * Streams active institutions from Firestore's `universities` directory.
     * Returns an empty list if no institutions have been onboarded yet so
     * students are never assigned to unauthorized or hardcoded institutions.
     */
    fun getAuthorizedUniversitiesStream(): Flow<List<University>> = callbackFlow {
        val listener = firestore.collection("universities")
            .whereEqualTo("isActive", true)
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val code = doc.getString("institutionCode") ?: doc.id.uppercase()
                    @Suppress("UNCHECKED_CAST")
                    val domains = (doc.get("officialEmailDomains") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?: emptyList()
                    University(
                        id = doc.id,
                        name = name,
                        institutionCode = code,
                        officialEmailDomains = domains,
                        logoUrl = doc.getString("logoUrl") ?: "",
                        isActive = doc.getBoolean("isActive") ?: true,
                        verificationEnabled = doc.getBoolean("verificationEnabled") ?: true
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Submits an institution onboarding request without creating an authorized
     * university record automatically. Requires administrative review.
     */
    suspend fun requestInstitutionOnboarding(
        universityName: String,
        contactEmail: String,
        officialDomain: String
    ): Result<Unit> {
        val cleanName = universityName.trim()
        if (cleanName.length < 3) {
            return Result.failure(IllegalArgumentException("Please enter the full institution name."))
        }
        AuthValidator.validateEmail(contactEmail)?.let { error ->
            return Result.failure(IllegalArgumentException(error))
        }

        return try {
            val uid = authRepository.currentUid
            val data = hashMapOf<String, Any?>(
                "universityName" to cleanName,
                "contactEmail" to contactEmail.trim(),
                "officialDomain" to officialDomain.trim().lowercase(),
                "requestedByUid" to uid,
                "status" to "PENDING_REVIEW",
                "createdAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("institutionRequests")
                .add(data)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirebaseErrorMapper.map(e), e))
        }
    }
}
