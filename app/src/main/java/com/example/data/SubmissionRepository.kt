package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SubmissionRepository(
    private val client: FirestoreClient,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreClient.getInstance(context))

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return (user?.displayName?.trim().takeIf { !it.isNullOrBlank() }
            ?: user?.email?.substringBefore("@")?.trim().takeIf { !it.isNullOrBlank() }
            ?: "FocusFlow Member").take(80)
    }

    private fun generateSubmissionId(): String =
        "sub_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    fun observeSubmissionsAsOwner(userId: String): Flow<List<ProofSubmission>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user owner submissions query." }
        val path = FirestoreCollections.SUBMISSIONS
        emitAll(
            client.submissionsCollection()
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProofSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSubmissionsAsSubmitter(userId: String): Flow<List<ProofSubmission>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user submitter submissions query." }
        val path = FirestoreCollections.SUBMISSIONS
        emitAll(
            client.submissionsCollection()
                .whereEqualTo("submitterId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProofSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getSubmission(submissionId: String): Result<ProofSubmission?> {
        val path = "${FirestoreCollections.SUBMISSIONS}/$submissionId"
        return try {
            requireUserId()
            require(submissionId.isNotBlank()) { "Submission ID is required." }
            val snap = client.submissionsCollection().document(submissionId).get().await()
            val model = if (snap.exists()) {
                snap.toObject(ProofSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createSubmission(
        collaboration: Collaboration,
        note: String,
        evidenceType: EvidenceType,
        fileName: String,
        mimeType: String,
        evidenceData: String,
        fileSizeBytes: Long
    ): Result<String> {
        var path = FirestoreCollections.SUBMISSIONS
        return try {
            val uid = requireUserId()
            require(collaboration.id.isNotBlank()) { "Collaboration ID is required." }
            val cleanFileName = fileName.trim().take(160).ifBlank { "proof_submission" }
            val cleanMime = mimeType.trim().take(100).ifBlank { "text/plain" }
            val cleanData = evidenceData.take(350_000)
            require(cleanData.isNotBlank()) { "Please attach a screenshot, document, or reference link." }

            val submissionId = generateSubmissionId()
            val docRef = client.submissionsCollection().document(submissionId)
            path = docRef.path

            val payload = mapOf(
                "collaborationId" to collaboration.id,
                "taskTitle" to collaboration.title.take(140),
                "ownerId" to collaboration.ownerId,
                "submitterId" to uid,
                "submitterName" to currentDisplayName(),
                "note" to note.trim().take(1000),
                "evidenceType" to evidenceType.name,
                "fileName" to cleanFileName,
                "mimeType" to cleanMime,
                "evidenceData" to cleanData,
                "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 300_000L),
                "reviewStatus" to ReviewStatus.SUBMITTED.name,
                "ownerFeedback" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(submissionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewSubmission(
        submission: ProofSubmission,
        decision: ReviewStatus,
        feedback: String
    ): Result<Unit> {
        val path = "${FirestoreCollections.SUBMISSIONS}/${submission.id}"
        return try {
            val uid = requireUserId()
            require(submission.ownerId == uid) { "Only the original task owner can review submissions." }
            require(decision in listOf(ReviewStatus.APPROVED, ReviewStatus.REJECTED, ReviewStatus.RESUBMISSION_REQUESTED)) {
                "Invalid review decision."
            }
            client.submissionsCollection().document(submission.id).update(
                mapOf(
                    "reviewStatus" to decision.name,
                    "ownerFeedback" to feedback.trim().take(1000),
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubmission(submissionId: String): Result<Unit> {
        val path = "${FirestoreCollections.SUBMISSIONS}/$submissionId"
        return try {
            requireUserId()
            require(submissionId.isNotBlank()) { "Submission ID is required." }
            client.submissionsCollection().document(submissionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
