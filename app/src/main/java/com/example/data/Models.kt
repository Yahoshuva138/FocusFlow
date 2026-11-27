package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class Priority(val label: String, val sortWeight: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3),
    URGENT("Urgent", 4);

    companion object {
        fun fromRaw(raw: String?): Priority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    SUBMITTED_FOR_REVIEW("Submitted for Review"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class Recurrence(val label: String) {
    NONE("None"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String?): Recurrence =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class CategoryType(val label: String) {
    ACADEMIC("Academic"),
    PERSONAL("Personal Development"),
    PROJECT("Projects"),
    CAREER("Career Prep"),
    ROUTINE("Daily Routines");

    companion object {
        fun fromRaw(raw: String?): CategoryType =
            entries.firstOrNull { it.name == raw } ?: ACADEMIC
    }
}

enum class SharePermission(val label: String) {
    COPY_ONLY("Copy Only"),
    COLLABORATE("Collaborate");

    companion object {
        fun fromRaw(raw: String?): SharePermission =
            entries.firstOrNull { it.name == raw } ?: COPY_ONLY
    }
}

enum class CollabStatus(val label: String) {
    ACTIVE("In Progress"),
    SUBMITTED_FOR_REVIEW("Submitted for Review"),
    APPROVED("Approved"),
    CHANGES_REQUESTED("Changes Requested");

    companion object {
        fun fromRaw(raw: String?): CollabStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class EvidenceType(val label: String) {
    IMAGE("Screenshot"),
    DOCUMENT("Document / PDF"),
    LINK("Reference Link");

    companion object {
        fun fromRaw(raw: String?): EvidenceType =
            entries.firstOrNull { it.name == raw } ?: LINK
    }
}

enum class ReviewStatus(val label: String) {
    SUBMITTED("Submitted for Review"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    RESUBMISSION_REQUESTED("Resubmission Requested");

    companion object {
        fun fromRaw(raw: String?): ReviewStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED
    }
}

enum class NotificationType(val label: String) {
    DEADLINE("Upcoming Deadline"),
    OVERDUE("Overdue Task"),
    SHARED_TASK("Shared Task"),
    PROOF_SUBMITTED("Proof Submitted"),
    PROOF_APPROVED("Proof Approved"),
    PROOF_REJECTED("Proof Feedback"),
    COLLAB_INVITE("Collaboration Invite");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: DEADLINE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val bio: String? = null,
    val dailyGoal: Long = 5L,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val categoryType: String = CategoryType.ACADEMIC.name,
    val colorHex: String = "#5B4CE6",
    val iconKey: String = "book",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategoryType: CategoryType get() = CategoryType.fromRaw(categoryType)
}

data class SubtaskItem(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "title" to title.take(120),
        "done" to done
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): SubtaskItem = SubtaskItem(
            id = (map["id"] as? String).orEmpty(),
            title = (map["title"] as? String).orEmpty(),
            done = (map["done"] as? Boolean) ?: false
        )
    }
}

data class AttachmentItem(
    val name: String = "",
    val mimeType: String = "",
    val uriOrData: String = "",
    val sizeBytes: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.take(120),
        "mimeType" to mimeType.take(80),
        "uriOrData" to uriOrData.take(1000),
        "sizeBytes" to sizeBytes.coerceAtLeast(0L)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): AttachmentItem = AttachmentItem(
            name = (map["name"] as? String).orEmpty(),
            mimeType = (map["mimeType"] as? String).orEmpty(),
            uriOrData = (map["uriOrData"] as? String).orEmpty(),
            sizeBytes = (map["sizeBytes"] as? Number)?.toLong() ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FocusTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val notes: String = "",
    val subjectId: String? = null,
    val subjectName: String? = null,
    val subjectColorHex: String? = null,
    val category: String = "",
    val labels: List<String> = emptyList(),
    val priority: String = Priority.MEDIUM.name,
    val status: String = TaskStatus.NOT_STARTED.name,
    val dueAtMillis: Long = 0L,
    val recurrence: String = Recurrence.NONE.name,
    val subtasks: List<Map<String, Any>> = emptyList(),
    val attachments: List<Map<String, Any>> = emptyList(),
    val completedAtMillis: Long = 0L,
    val originTaskId: String? = null,
    val originOwnerId: String? = null,
    val originOwnerName: String? = null,
    val activeShareId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPriority: Priority get() = Priority.fromRaw(priority)
    val parsedStatus: TaskStatus get() = TaskStatus.fromRaw(status)
    val parsedRecurrence: Recurrence get() = Recurrence.fromRaw(recurrence)
    val parsedSubtasks: List<SubtaskItem> get() = subtasks.map { SubtaskItem.fromMap(it) }
    val parsedAttachments: List<AttachmentItem> get() = attachments.map { AttachmentItem.fromMap(it) }

    fun checkOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean =
        parsedStatus != TaskStatus.COMPLETED && dueAtMillis > 0L && dueAtMillis < nowMillis
}

@Keep
@IgnoreExtraProperties
data class SharedTask(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val originTaskId: String = "",
    val title: String = "",
    val description: String = "",
    val notes: String = "",
    val subjectName: String = "",
    val subjectColorHex: String = "#5B4CE6",
    val category: String = "",
    val labels: List<String> = emptyList(),
    val priority: String = Priority.MEDIUM.name,
    val dueAtMillis: Long = 0L,
    val recurrence: String = Recurrence.NONE.name,
    val subtasks: List<Map<String, Any>> = emptyList(),
    val attachments: List<Map<String, Any>> = emptyList(),
    val active: Boolean = true,
    val permission: String = SharePermission.COPY_ONLY.name,
    val copyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPriority: Priority get() = Priority.fromRaw(priority)
    val parsedPermission: SharePermission get() = SharePermission.fromRaw(permission)
    val parsedSubtasks: List<SubtaskItem> get() = subtasks.map { SubtaskItem.fromMap(it) }
    val parsedAttachments: List<AttachmentItem> get() = attachments.map { AttachmentItem.fromMap(it) }
    val shareLink: String get() = "focusflow://share/$id"
}

data class CollabComment(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val createdAtMillis: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "authorId" to authorId,
        "authorName" to authorName.take(80),
        "text" to text.take(500),
        "createdAtMillis" to createdAtMillis
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): CollabComment = CollabComment(
            id = (map["id"] as? String).orEmpty(),
            authorId = (map["authorId"] as? String).orEmpty(),
            authorName = (map["authorName"] as? String).orEmpty(),
            text = (map["text"] as? String).orEmpty(),
            createdAtMillis = (map["createdAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class Collaboration(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val originTaskId: String = "",
    val shareId: String? = null,
    val title: String = "",
    val description: String = "",
    val subjectName: String = "",
    val subjectColorHex: String = "#5B4CE6",
    val priority: String = Priority.MEDIUM.name,
    val dueAtMillis: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val collaboratorNames: Map<String, String> = emptyMap(),
    val collabStatus: String = CollabStatus.ACTIVE.name,
    val progressPercent: Long = 0L,
    val comments: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPriority: Priority get() = Priority.fromRaw(priority)
    val parsedStatus: CollabStatus get() = CollabStatus.fromRaw(collabStatus)
    val parsedComments: List<CollabComment> get() = comments.map { CollabComment.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class ProofSubmission(
    @DocumentId val id: String = "",
    val collaborationId: String = "",
    val taskTitle: String = "",
    val ownerId: String = "",
    val submitterId: String = "",
    val submitterName: String = "",
    val note: String = "",
    val evidenceType: String = EvidenceType.LINK.name,
    val fileName: String = "",
    val mimeType: String = "",
    val evidenceData: String = "",
    val fileSizeBytes: Long = 0L,
    val reviewStatus: String = ReviewStatus.SUBMITTED.name,
    val ownerFeedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null
) {
    val parsedEvidenceType: EvidenceType get() = EvidenceType.fromRaw(evidenceType)
    val parsedReviewStatus: ReviewStatus get() = ReviewStatus.fromRaw(reviewStatus)
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: String = NotificationType.DEADLINE.name,
    val title: String = "",
    val message: String = "",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = NotificationType.fromRaw(type)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
