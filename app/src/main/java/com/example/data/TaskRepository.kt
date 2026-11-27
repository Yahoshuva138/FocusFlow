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

class TaskRepository(
    private val client: FirestoreClient,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreClient.getInstance(context))

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateTaskId(prefix: String = "task"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    fun observeTasks(userId: String): Flow<List<FocusTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user tasks observation." }
        val path = "${FirestoreCollections.USERS}/$uid/${FirestoreCollections.TASKS}"
        emitAll(
            client.tasksCollection(uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FocusTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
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

    fun observeTasksBySubject(userId: String, subjectId: String): Flow<List<FocusTask>> =
        observeTasks(userId).map { list -> list.filter { it.subjectId == subjectId } }

    suspend fun getTask(taskId: String): Result<FocusTask?> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val docRef = client.tasksCollection(uid).document(taskId)
            path = docRef.path
            val snap = docRef.get().await()
            val task = if (snap.exists()) {
                snap.toObject(FocusTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(task)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createTask(
        title: String,
        description: String,
        notes: String,
        subject: Subject?,
        category: String,
        labels: List<String>,
        priority: Priority,
        status: TaskStatus,
        dueAtMillis: Long,
        recurrence: Recurrence,
        subtasks: List<SubtaskItem>,
        attachments: List<AttachmentItem>
    ): Result<String> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val cleanLabels = labels.map { it.trim().take(28) }.filter { it.isNotEmpty() }.distinct().take(10)
            val cleanSubtasks = subtasks.filter { it.title.isNotBlank() }.take(25).map { it.toMap() }
            val cleanAttachments = attachments.filter { it.name.isNotBlank() }.take(10).map { it.toMap() }
            val completedAt = if (status == TaskStatus.COMPLETED) System.currentTimeMillis() else 0L

            val newId = generateTaskId()
            val docRef = client.tasksCollection(uid).document(newId)
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", cleanTitle)
                put("description", description.trim().take(1500))
                put("notes", notes.trim().take(2000))
                subject?.id?.takeIf { it.isNotBlank() }?.let { put("subjectId", it) }
                subject?.name?.take(60)?.let { put("subjectName", it) }
                subject?.colorHex?.take(12)?.let { put("subjectColorHex", it) }
                put("category", category.trim().take(60))
                put("labels", cleanLabels)
                put("priority", priority.name)
                put("status", status.name)
                put("dueAtMillis", dueAtMillis.coerceAtLeast(0L))
                put("recurrence", recurrence.name)
                put("subtasks", cleanSubtasks)
                put("attachments", cleanAttachments)
                put("completedAtMillis", completedAt)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        description: String,
        notes: String,
        subject: Subject?,
        category: String,
        labels: List<String>,
        priority: Priority,
        status: TaskStatus,
        dueAtMillis: Long,
        recurrence: Recurrence,
        subtasks: List<SubtaskItem>,
        attachments: List<AttachmentItem>
    ): Result<String> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required for update." }
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val cleanLabels = labels.map { it.trim().take(28) }.filter { it.isNotEmpty() }.distinct().take(10)
            val cleanSubtasks = subtasks.filter { it.title.isNotBlank() }.take(25).map { it.toMap() }
            val cleanAttachments = attachments.filter { it.name.isNotBlank() }.take(10).map { it.toMap() }
            val completedAt = if (status == TaskStatus.COMPLETED) System.currentTimeMillis() else 0L

            val docRef = client.tasksCollection(uid).document(taskId)
            path = docRef.path
            val updates = mapOf<String, Any?>(
                "title" to cleanTitle,
                "description" to description.trim().take(1500),
                "notes" to notes.trim().take(2000),
                "subjectId" to subject?.id?.takeIf { it.isNotBlank() },
                "subjectName" to subject?.name?.take(60),
                "subjectColorHex" to subject?.colorHex?.take(12),
                "category" to category.trim().take(60),
                "labels" to cleanLabels,
                "priority" to priority.name,
                "status" to status.name,
                "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                "recurrence" to recurrence.name,
                "subtasks" to cleanSubtasks,
                "attachments" to cleanAttachments,
                "completedAtMillis" to completedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(taskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompletion(task: FocusTask): Result<Boolean> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Task ID is required." }
            val docRef = client.tasksCollection(uid).document(task.id)
            path = docRef.path
            val markDone = task.parsedStatus != TaskStatus.COMPLETED
            val nextStatus = if (markDone) TaskStatus.COMPLETED else TaskStatus.IN_PROGRESS
            val completedAt = if (markDone) System.currentTimeMillis() else 0L
            docRef.update(
                mapOf(
                    "status" to nextStatus.name,
                    "completedAtMillis" to completedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(markDone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSubtask(task: FocusTask, subtaskId: String): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Task ID is required." }
            val docRef = client.tasksCollection(uid).document(task.id)
            path = docRef.path
            val updated = task.parsedSubtasks.map { item ->
                if (item.id == subtaskId) item.copy(done = !item.done) else item
            }.map { it.toMap() }
            docRef.update(
                mapOf(
                    "subtasks" to updated,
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

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val docRef = client.tasksCollection(uid).document(taskId)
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
