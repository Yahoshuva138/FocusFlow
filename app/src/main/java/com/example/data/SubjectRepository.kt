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

class SubjectRepository(
    private val client: FirestoreClient,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreClient.getInstance(context))

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateSubjectId(): String =
        "subj_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    fun observeSubjects(userId: String): Flow<List<Subject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user subjects observation." }
        val path = "${FirestoreCollections.USERS}/$uid/${FirestoreCollections.SUBJECTS}"
        emitAll(
            client.subjectsCollection(uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Subject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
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

    suspend fun getSubject(subjectId: String): Result<Subject?> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.SUBJECTS}/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank()) { "Subject ID is required." }
            val docRef = client.subjectsCollection(uid).document(subjectId)
            path = docRef.path
            val snap = docRef.get().await()
            val subject = if (snap.exists()) {
                snap.toObject(Subject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(subject)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createSubject(
        name: String,
        description: String,
        categoryType: CategoryType,
        colorHex: String,
        iconKey: String
    ): Result<String> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.SUBJECTS}"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Subject name is required." }
            val newId = generateSubjectId()
            val docRef = client.subjectsCollection(uid).document(newId)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(300),
                "categoryType" to categoryType.name,
                "colorHex" to colorHex.trim().take(12).ifBlank { "#5B4CE6" },
                "iconKey" to iconKey.trim().take(40).ifBlank { "book" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubject(
        subjectId: String,
        name: String,
        description: String,
        categoryType: CategoryType,
        colorHex: String,
        iconKey: String
    ): Result<String> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.SUBJECTS}/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank()) { "Subject ID is required for update." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Subject name is required." }
            val docRef = client.subjectsCollection(uid).document(subjectId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(300),
                    "categoryType" to categoryType.name,
                    "colorHex" to colorHex.trim().take(12).ifBlank { "#5B4CE6" },
                    "iconKey" to iconKey.trim().take(40).ifBlank { "book" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(subjectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.SUBJECTS}/$subjectId"
        return try {
            val uid = requireUserId()
            require(subjectId.isNotBlank()) { "Invalid subject ID." }
            val docRef = client.subjectsCollection(uid).document(subjectId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
