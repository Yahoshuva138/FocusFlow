package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID

/**
 * Facade repository composing [FirestoreClient] and dedicated domain CRUD repositories
 * ([UserRepository], [SubjectRepository], [TaskRepository], [SubmissionRepository]) along with
 * cross-collection workflows (task sharing, collaborations, and in-app notifications).
 */
class FocusFlowRepository(
    val client: FirestoreClient,
    private val auth: FirebaseAuth = Firebase.auth,
    val users: UserRepository = UserRepository(client, auth),
    val subjects: SubjectRepository = SubjectRepository(client, auth),
    val tasks: TaskRepository = TaskRepository(client, auth),
    val submissions: SubmissionRepository = SubmissionRepository(client, auth)
) {
    constructor(db: FirebaseFirestore, auth: FirebaseAuth = Firebase.auth) : this(
        client = FirestoreClient(db),
        auth = auth
    )

    constructor(context: Context) : this(
        client = FirestoreClient.getInstance(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return (user?.displayName?.trim().takeIf { !it.isNullOrBlank() }
            ?: user?.email?.substringBefore("@")?.trim().takeIf { !it.isNullOrBlank() }
            ?: "FocusFlow Member").take(80)
    }

    private fun generateShareCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789abcdefghjkmnpqrstuvwxyz"
        val random = SecureRandom()
        return buildString(14) {
            repeat(14) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    private fun sanitizeId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}".take(64)

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- 1. USER PROFILE (delegated to UserRepository) ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = users.observeUser(userId)

    suspend fun ensureUserProfile(): Result<Unit> = users.ensureUserProfile()

    suspend fun updateUserProfile(
        displayName: String,
        bio: String,
        dailyGoal: Long,
        themeMode: ThemeMode,
        notificationsEnabled: Boolean
    ): Result<Unit> = users.updateUserProfile(displayName, bio, dailyGoal, themeMode, notificationsEnabled)

    // --- 2. SUBJECTS (delegated to SubjectRepository) ---

    fun observeSubjects(userId: String): Flow<List<Subject>> = subjects.observeSubjects(userId)

    suspend fun saveSubject(
        subjectId: String?,
        name: String,
        description: String,
        categoryType: CategoryType,
        colorHex: String,
        iconKey: String
    ): Result<String> = if (subjectId.isNullOrBlank()) {
        subjects.createSubject(name, description, categoryType, colorHex, iconKey)
    } else {
        subjects.updateSubject(subjectId, name, description, categoryType, colorHex, iconKey)
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> = subjects.deleteSubject(subjectId)

    // --- 3. TASKS (delegated to TaskRepository) ---

    fun observeTasks(userId: String): Flow<List<FocusTask>> = tasks.observeTasks(userId)

    suspend fun saveTask(
        taskId: String?,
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
    ): Result<String> = if (taskId.isNullOrBlank()) {
        tasks.createTask(title, description, notes, subject, category, labels, priority, status, dueAtMillis, recurrence, subtasks, attachments)
    } else {
        tasks.updateTask(taskId, title, description, notes, subject, category, labels, priority, status, dueAtMillis, recurrence, subtasks, attachments)
    }

    suspend fun toggleTaskCompletion(task: FocusTask): Result<Boolean> = tasks.toggleTaskCompletion(task)

    suspend fun toggleSubtask(task: FocusTask, subtaskId: String): Result<Unit> = tasks.toggleSubtask(task, subtaskId)

    suspend fun deleteTask(taskId: String): Result<Unit> = tasks.deleteTask(taskId)

    // --- 4. TASK SHARING (PUBLIC SHARE LINKS & INDEPENDENT COPIES) ---

    fun observeMySharedTasks(userId: String): Flow<List<SharedTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user sharedTasks query." }
        val path = FirestoreCollections.SHARED_TASKS
        emitAll(
            client.sharedTasksCollection()
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createOrUpdateShareLink(
        task: FocusTask,
        permission: SharePermission,
        active: Boolean = true
    ): Result<SharedTask> {
        var path = FirestoreCollections.SHARED_TASKS
        return try {
            val uid = requireUserId()
            val existingShareId = task.activeShareId?.takeIf { it.isNotBlank() }
            val shareId = existingShareId ?: generateShareCode()
            val shareRef = client.sharedTasksCollection().document(shareId)
            path = shareRef.path
            val ownerName = currentDisplayName()

            val snap = if (existingShareId != null) shareRef.get().await() else null
            if (snap != null && snap.exists()) {
                shareRef.update(
                    mapOf(
                        "title" to task.title.take(140),
                        "description" to task.description.take(1500),
                        "notes" to task.notes.take(2000),
                        "subjectName" to (task.subjectName ?: "").take(60),
                        "subjectColorHex" to (task.subjectColorHex ?: "#5B4CE6").take(12),
                        "category" to task.category.take(60),
                        "labels" to task.labels.take(10),
                        "priority" to task.priority,
                        "dueAtMillis" to task.dueAtMillis,
                        "recurrence" to task.recurrence,
                        "subtasks" to task.subtasks.take(25),
                        "attachments" to task.attachments.take(10),
                        "active" to active,
                        "permission" to permission.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "ownerId" to uid,
                    "ownerName" to ownerName,
                    "originTaskId" to task.id,
                    "title" to task.title.take(140),
                    "description" to task.description.take(1500),
                    "notes" to task.notes.take(2000),
                    "subjectName" to (task.subjectName ?: "").take(60),
                    "subjectColorHex" to (task.subjectColorHex ?: "#5B4CE6").take(12),
                    "category" to task.category.take(60),
                    "labels" to task.labels.take(10),
                    "priority" to task.priority,
                    "dueAtMillis" to task.dueAtMillis,
                    "recurrence" to task.recurrence,
                    "subtasks" to task.subtasks.take(25),
                    "attachments" to task.attachments.take(10),
                    "active" to active,
                    "permission" to permission.name,
                    "copyCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                shareRef.set(payload).await()
                if (task.id.isNotBlank()) {
                    client.tasksCollection(uid).document(task.id)
                        .update(
                            mapOf(
                                "activeShareId" to shareId,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }

            val updatedSnap = shareRef.get().await()
            val model = updatedSnap.toObject(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: SharedTask(
                    id = shareId,
                    ownerId = uid,
                    ownerName = ownerName,
                    originTaskId = task.id,
                    title = task.title,
                    active = active,
                    permission = permission.name
                )
            Result.success(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateShareLinkSettings(
        shareId: String,
        active: Boolean,
        permission: SharePermission
    ): Result<Unit> {
        val path = "${FirestoreCollections.SHARED_TASKS}/$shareId"
        return try {
            requireUserId()
            client.sharedTasksCollection().document(shareId).update(
                mapOf(
                    "active" to active,
                    "permission" to permission.name,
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

    suspend fun getSharedTaskById(rawInput: String): Result<SharedTask> {
        val cleanId = extractShareCode(rawInput)
        val path = "${FirestoreCollections.SHARED_TASKS}/$cleanId"
        return try {
            requireUserId()
            require(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{4,128}$"))) {
                "Invalid share code format."
            }
            val snap = client.sharedTasksCollection().document(cleanId).get().await()
            if (!snap.exists()) {
                error("Shared task not found or link has been disabled by the owner.")
            }
            val model = snap.toObject(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: error("Could not read shared task.")
            Result.success(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun addSharedTaskToMyTodos(shared: SharedTask): Result<String> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.TASKS}"
        return try {
            val uid = requireUserId()
            val newTaskId = sanitizeId("copy")
            val docRef = client.tasksCollection(uid).document(newTaskId)
            path = docRef.path

            val resetSubtasks = shared.parsedSubtasks.map { it.copy(done = false).toMap() }
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", shared.title.take(140))
                put("description", shared.description.take(1500))
                put("notes", shared.notes.take(2000))
                shared.subjectName.takeIf { it.isNotBlank() }?.take(60)?.let { put("subjectName", it) }
                shared.subjectColorHex.takeIf { it.isNotBlank() }?.take(12)?.let { put("subjectColorHex", it) }
                put("category", shared.category.take(60))
                put("labels", shared.labels.take(10))
                put("priority", shared.priority)
                put("status", TaskStatus.NOT_STARTED.name)
                put("dueAtMillis", shared.dueAtMillis)
                put("recurrence", shared.recurrence)
                put("subtasks", resetSubtasks)
                put("attachments", shared.attachments.take(10))
                put("completedAtMillis", 0L)
                put("originTaskId", shared.originTaskId.take(128))
                put("originOwnerId", shared.ownerId.take(128))
                put("originOwnerName", shared.ownerName.take(80))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()

            if (shared.active && shared.id.isNotBlank()) {
                runCatching {
                    client.sharedTasksCollection().document(shared.id).update(
                        mapOf(
                            "copyCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            if (shared.ownerId.isNotBlank() && shared.ownerId != uid) {
                sendNotification(
                    recipientId = shared.ownerId,
                    type = NotificationType.SHARED_TASK,
                    title = "Shared Task Copied",
                    message = "${currentDisplayName()} added \"${shared.title.take(60)}\" to their private To-Dos.",
                    referenceId = shared.id
                )
            }

            Result.success(newTaskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 5. COLLABORATIVE WORKSPACES ---

    fun observeCollaborations(userId: String): Flow<List<Collaboration>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user collaborations query." }
        val path = FirestoreCollections.COLLABORATIONS
        emitAll(
            client.collaborationsCollection()
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Collaboration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createCollaborationFromTask(
        task: FocusTask,
        inviteeUid: String?
    ): Result<String> {
        var path = FirestoreCollections.COLLABORATIONS
        return try {
            val uid = requireUserId()
            val collabId = sanitizeId("collab")
            val docRef = client.collaborationsCollection().document(collabId)
            path = docRef.path
            val ownerName = currentDisplayName()
            val cleanInvitee = inviteeUid?.trim()?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{4,128}$")) }
            val members = buildList {
                add(uid)
                if (cleanInvitee != null && cleanInvitee != uid) add(cleanInvitee)
            }
            val namesMap = mutableMapOf(uid to ownerName).apply {
                if (cleanInvitee != null && cleanInvitee != uid) put(cleanInvitee, "Collaborator")
            }

            val payload = buildMap<String, Any> {
                put("ownerId", uid)
                put("ownerName", ownerName)
                put("originTaskId", task.id.ifBlank { collabId })
                task.activeShareId?.takeIf { it.isNotBlank() }?.let { put("shareId", it) }
                put("title", task.title.take(140))
                put("description", task.description.take(1500))
                put("subjectName", (task.subjectName ?: "").take(60))
                put("subjectColorHex", (task.subjectColorHex ?: "#5B4CE6").take(12))
                put("priority", task.priority)
                put("dueAtMillis", task.dueAtMillis)
                put("memberUids", members)
                put("collaboratorNames", namesMap)
                put("collabStatus", CollabStatus.ACTIVE.name)
                put("progressPercent", 0L)
                put("comments", emptyList<Map<String, Any>>())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()

            if (cleanInvitee != null && cleanInvitee != uid) {
                sendNotification(
                    recipientId = cleanInvitee,
                    type = NotificationType.COLLAB_INVITE,
                    title = "Collaboration Invite",
                    message = "$ownerName invited you to collaborate on \"${task.title.take(60)}\".",
                    referenceId = collabId
                )
            }
            Result.success(collabId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinCollaborationFromShare(shared: SharedTask): Result<String> {
        var path = FirestoreCollections.COLLABORATIONS
        return try {
            val uid = requireUserId()
            require(shared.active && shared.parsedPermission == SharePermission.COLLABORATE) {
                "Owner has not enabled collaboration on this share link."
            }
            val collabId = sanitizeId("collab")
            val docRef = client.collaborationsCollection().document(collabId)
            path = docRef.path
            val joinerName = currentDisplayName()
            val members = if (shared.ownerId == uid) listOf(uid) else listOf(shared.ownerId, uid)
            val names = mutableMapOf(shared.ownerId to shared.ownerName).apply {
                put(uid, joinerName)
            }
            val payload = mapOf(
                "ownerId" to shared.ownerId,
                "ownerName" to shared.ownerName.take(80),
                "originTaskId" to shared.originTaskId.take(128),
                "shareId" to shared.id,
                "title" to shared.title.take(140),
                "description" to shared.description.take(1500),
                "subjectName" to shared.subjectName.take(60),
                "subjectColorHex" to shared.subjectColorHex.take(12),
                "priority" to shared.priority,
                "dueAtMillis" to shared.dueAtMillis,
                "memberUids" to members,
                "collaboratorNames" to names,
                "collabStatus" to CollabStatus.ACTIVE.name,
                "progressPercent" to 0L,
                "comments" to emptyList<Map<String, Any>>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            if (shared.ownerId != uid) {
                sendNotification(
                    recipientId = shared.ownerId,
                    type = NotificationType.COLLAB_INVITE,
                    title = "Collaborator Joined",
                    message = "$joinerName joined your collaborative task \"${shared.title.take(60)}\".",
                    referenceId = collabId
                )
            }
            Result.success(collabId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteCollaboratorToWorkspace(collab: Collaboration, inviteeUid: String): Result<Unit> {
        val path = "${FirestoreCollections.COLLABORATIONS}/${collab.id}"
        return try {
            val uid = requireUserId()
            require(collab.ownerId == uid) { "Only the owner can invite collaborators." }
            val cleanInvitee = inviteeUid.trim()
            require(cleanInvitee.matches(Regex("^[a-zA-Z0-9_\\-]{4,128}$"))) {
                "Enter a valid FocusFlow User ID."
            }
            val nextMembers = (collab.memberUids + cleanInvitee).distinct().take(20)
            val nextNames = collab.collaboratorNames.toMutableMap().apply {
                putIfAbsent(cleanInvitee, "Collaborator")
            }
            client.collaborationsCollection().document(collab.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "collaboratorNames" to nextNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (cleanInvitee != uid) {
                sendNotification(
                    recipientId = cleanInvitee,
                    type = NotificationType.COLLAB_INVITE,
                    title = "Collaboration Invite",
                    message = "${currentDisplayName()} added you to \"${collab.title.take(60)}\".",
                    referenceId = collab.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCollaborationProgress(collab: Collaboration, progressPercent: Long): Result<Unit> {
        val path = "${FirestoreCollections.COLLABORATIONS}/${collab.id}"
        return try {
            requireUserId()
            val clamped = progressPercent.coerceIn(0L, 100L)
            client.collaborationsCollection().document(collab.id).update(
                mapOf(
                    "progressPercent" to clamped,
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

    suspend fun addCollaborationComment(collab: Collaboration, text: String): Result<Unit> {
        val path = "${FirestoreCollections.COLLABORATIONS}/${collab.id}"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(500)
            require(clean.isNotEmpty()) { "Comment cannot be empty." }
            val comment = CollabComment(
                id = sanitizeId("cmt"),
                authorId = uid,
                authorName = currentDisplayName(),
                text = clean,
                createdAtMillis = System.currentTimeMillis()
            )
            val updatedComments = (collab.parsedComments + comment).takeLast(50).map { it.toMap() }
            client.collaborationsCollection().document(collab.id).update(
                mapOf(
                    "comments" to updatedComments,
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

    // --- 6. PROOF SUBMISSIONS & OWNER REVIEW (delegated to SubmissionRepository + side-effects) ---

    fun observeSubmissionsAsOwner(userId: String): Flow<List<ProofSubmission>> =
        submissions.observeSubmissionsAsOwner(userId)

    fun observeSubmissionsAsSubmitter(userId: String): Flow<List<ProofSubmission>> =
        submissions.observeSubmissionsAsSubmitter(userId)

    suspend fun submitProof(
        collaboration: Collaboration,
        note: String,
        evidenceType: EvidenceType,
        fileName: String,
        mimeType: String,
        evidenceData: String,
        fileSizeBytes: Long
    ): Result<String> {
        val created = submissions.createSubmission(
            collaboration = collaboration,
            note = note,
            evidenceType = evidenceType,
            fileName = fileName,
            mimeType = mimeType,
            evidenceData = evidenceData,
            fileSizeBytes = fileSizeBytes
        )
        val submissionId = created.getOrElse { return created }

        if (collaboration.parsedStatus != CollabStatus.APPROVED) {
            runCatching {
                client.collaborationsCollection().document(collaboration.id).update(
                    mapOf(
                        "collabStatus" to CollabStatus.SUBMITTED_FOR_REVIEW.name,
                        "progressPercent" to 100L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        if (collaboration.ownerId.isNotBlank()) {
            sendNotification(
                recipientId = collaboration.ownerId,
                type = NotificationType.PROOF_SUBMITTED,
                title = "Proof Submitted for Review",
                message = "${currentDisplayName()} submitted proof (${fileName.take(80)}) for \"${collaboration.title.take(60)}\".",
                referenceId = submissionId
            )
        }
        return Result.success(submissionId)
    }

    suspend fun reviewSubmission(
        submission: ProofSubmission,
        decision: ReviewStatus,
        feedback: String
    ): Result<Unit> {
        val reviewed = submissions.reviewSubmission(submission, decision, feedback)
        if (reviewed.isFailure) return reviewed

        val nextCollabStatus = when (decision) {
            ReviewStatus.APPROVED -> CollabStatus.APPROVED
            ReviewStatus.REJECTED, ReviewStatus.RESUBMISSION_REQUESTED -> CollabStatus.CHANGES_REQUESTED
            else -> CollabStatus.ACTIVE
        }
        runCatching {
            client.collaborationsCollection().document(submission.collaborationId).update(
                mapOf(
                    "collabStatus" to nextCollabStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val notifType = if (decision == ReviewStatus.APPROVED) {
            NotificationType.PROOF_APPROVED
        } else {
            NotificationType.PROOF_REJECTED
        }
        val notifTitle = when (decision) {
            ReviewStatus.APPROVED -> "Submission Approved"
            ReviewStatus.REJECTED -> "Submission Rejected"
            ReviewStatus.RESUBMISSION_REQUESTED -> "Resubmission Requested"
            else -> "Submission Updated"
        }
        val cleanFeedback = feedback.trim().take(1000)
        val feedbackSuffix = if (cleanFeedback.isNotBlank()) " Feedback: $cleanFeedback" else ""
        sendNotification(
            recipientId = submission.submitterId,
            type = notifType,
            title = notifTitle,
            message = "Your proof for \"${submission.taskTitle.take(50)}\" was marked ${decision.label}.$feedbackSuffix".take(400),
            referenceId = submission.id
        )
        return Result.success(Unit)
    }

    // --- 7. IN-APP NOTIFICATIONS ---

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user notifications query." }
        val path = "${FirestoreCollections.USERS}/$uid/${FirestoreCollections.NOTIFICATIONS}"
        emitAll(
            client.notificationsCollection(uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun sendNotification(
        recipientId: String,
        type: NotificationType,
        title: String,
        message: String,
        referenceId: String
    ): Result<Unit> {
        val notifId = sanitizeId("ntf")
        val path = "${FirestoreCollections.USERS}/$recipientId/${FirestoreCollections.NOTIFICATIONS}/$notifId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "recipientId" to recipientId.take(128),
                "senderId" to uid,
                "senderName" to currentDisplayName(),
                "type" to type.name,
                "title" to title.trim().take(120),
                "message" to message.trim().take(400),
                "referenceId" to referenceId.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            client.notificationsCollection(recipientId).document(notifId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.NOTIFICATIONS}/$notificationId"
        return try {
            val uid = requireUserId()
            val docRef = client.notificationsCollection(uid).document(notificationId)
            path = docRef.path
            docRef.update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<NotificationItem>): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.NOTIFICATIONS}"
        return try {
            val uid = requireUserId()
            val unread = notifications.filter { !it.read && it.id.isNotBlank() }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = client.db.batch()
            unread.forEach { n ->
                batch.update(client.notificationsCollection(uid).document(n.id), "read", true)
            }
            path = "${FirestoreCollections.USERS}/$uid/${FirestoreCollections.NOTIFICATIONS}"
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}/${FirestoreCollections.NOTIFICATIONS}/$notificationId"
        return try {
            val uid = requireUserId()
            val docRef = client.notificationsCollection(uid).document(notificationId)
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

    companion object {
        fun extractShareCode(rawInput: String): String {
            val trimmed = rawInput.trim()
            return when {
                trimmed.contains("/share/") -> trimmed.substringAfterLast("/share/").substringBefore("?").trim()
                trimmed.startsWith("focusflow://share/") -> trimmed.removePrefix("focusflow://share/").substringBefore("?").trim()
                else -> trimmed
            }
        }
    }
}
