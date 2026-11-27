package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttachmentItem
import com.example.data.CategoryType
import com.example.data.Collaboration
import com.example.data.EvidenceType
import com.example.data.FocusFlowRepository
import com.example.data.FocusTask
import com.example.data.NotificationItem
import com.example.data.NotificationType
import com.example.data.Priority
import com.example.data.ProofSubmission
import com.example.data.Recurrence
import com.example.data.ReviewStatus
import com.example.data.SharePermission
import com.example.data.SharedTask
import com.example.data.Subject
import com.example.data.SubtaskItem
import com.example.data.TaskStatus
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class SubjectProgressSummary(
    val subject: Subject,
    val totalTasks: Int,
    val completedTasks: Int,
    val upcomingCount: Int,
    val overdueCount: Int
) {
    val progress: Float get() = if (totalTasks == 0) 0f else completedTasks.toFloat() / totalTasks.toFloat()
    val percentage: Int get() = (progress * 100).toInt()
}

data class DailyCompletionPoint(
    val dayLabel: String,
    val completedCount: Int,
    val isToday: Boolean
)

data class ProductivityAnalytics(
    val totalTasks: Int = 0,
    val completedTasks: Int = 0,
    val pendingTasks: Int = 0,
    val overdueTasks: Int = 0,
    val todayTotal: Int = 0,
    val todayCompleted: Int = 0,
    val weeklyCompleted: Int = 0,
    val weeklyRate: Int = 0,
    val monthlyCompleted: Int = 0,
    val monthlyRate: Int = 0,
    val deadlineSuccessRate: Int = 100,
    val overallPercent: Int = 0,
    val last7Days: List<DailyCompletionPoint> = emptyList(),
    val last14Days: List<DailyCompletionPoint> = emptyList()
)

class FocusFlowViewModel(
    private val repository: FocusFlowRepository,
    private val themePrefs: ThemePreferencesRepository,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "FocusFlowVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    private fun <T> Flow<T>.toSafeUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeUiState("profile")

    val subjectsState: StateFlow<UiState<List<Subject>>> =
        repository.observeSubjects(currentUserId).toSafeUiState("subjects")

    val tasksState: StateFlow<UiState<List<FocusTask>>> =
        repository.observeTasks(currentUserId).toSafeUiState("tasks")

    val mySharedTasksState: StateFlow<UiState<List<SharedTask>>> =
        repository.observeMySharedTasks(currentUserId).toSafeUiState("shared tasks")

    val collaborationsState: StateFlow<UiState<List<Collaboration>>> =
        repository.observeCollaborations(currentUserId).toSafeUiState("collaborations")

    val ownerSubmissionsState: StateFlow<UiState<List<ProofSubmission>>> =
        repository.observeSubmissionsAsOwner(currentUserId).toSafeUiState("owner submissions")

    val submitterSubmissionsState: StateFlow<UiState<List<ProofSubmission>>> =
        repository.observeSubmissionsAsSubmitter(currentUserId).toSafeUiState("my submissions")

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        repository.observeNotifications(currentUserId).toSafeUiState("notifications")

    // Combined deduplicated submissions list
    val allSubmissions: StateFlow<List<ProofSubmission>> = combine(
        ownerSubmissionsState,
        submitterSubmissionsState
    ) { owned, submitted ->
        val listA = (owned as? UiState.Success)?.data.orEmpty()
        val listB = (submitted as? UiState.Success)?.data.orEmpty()
        (listA + listB)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Derived subject progress summaries
    val subjectSummaries: StateFlow<List<SubjectProgressSummary>> = combine(
        subjectsState,
        tasksState
    ) { subState, taskState ->
        val subjects = (subState as? UiState.Success)?.data.orEmpty()
        val tasks = (taskState as? UiState.Success)?.data.orEmpty()
        val now = System.currentTimeMillis()
        subjects.map { subject ->
            val subjectTasks = tasks.filter { it.subjectId == subject.id || (it.subjectId.isNullOrBlank() && it.subjectName == subject.name) }
            val completed = subjectTasks.count { it.parsedStatus == TaskStatus.COMPLETED }
            val overdue = subjectTasks.count { it.checkOverdue(now) }
            val upcoming = subjectTasks.count { it.parsedStatus != TaskStatus.COMPLETED && it.dueAtMillis >= now }
            SubjectProgressSummary(
                subject = subject,
                totalTasks = subjectTasks.size,
                completedTasks = completed,
                upcomingCount = upcoming,
                overdueCount = overdue
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Derived live productivity analytics
    val analytics: StateFlow<ProductivityAnalytics> = tasksState.map { state ->
        val tasks = (state as? UiState.Success)?.data.orEmpty()
        computeAnalytics(tasks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProductivityAnalytics())

    // Live computed deadline/overdue alerts merged with persisted Firestore notifications
    val liveDeadlineAlerts: StateFlow<List<NotificationItem>> = tasksState.map { state ->
        val tasks = (state as? UiState.Success)?.data.orEmpty()
        val now = System.currentTimeMillis()
        val next24h = now + 24L * 60L * 60L * 1000L
        tasks.mapNotNull { task ->
            if (task.parsedStatus == TaskStatus.COMPLETED || task.dueAtMillis <= 0L) return@mapNotNull null
            when {
                task.dueAtMillis < now -> NotificationItem(
                    id = "local_overdue_${task.id}",
                    recipientId = currentUserId,
                    senderId = currentUserId,
                    senderName = "FocusFlow Reminder",
                    type = NotificationType.OVERDUE.name,
                    title = "Overdue: ${task.title}",
                    message = "This task passed its deadline. Re-schedule or complete it now.",
                    referenceId = task.id,
                    read = false
                )
                task.dueAtMillis <= next24h -> NotificationItem(
                    id = "local_due_${task.id}",
                    recipientId = currentUserId,
                    senderId = currentUserId,
                    senderName = "FocusFlow Reminder",
                    type = NotificationType.DEADLINE.name,
                    title = "Due Soon: ${task.title}",
                    message = "Upcoming deadline within the next 24 hours.",
                    referenceId = task.id,
                    read = false
                )
                else -> null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val unreadNotificationCount: StateFlow<Int> = combine(
        notificationsState,
        liveDeadlineAlerts
    ) { persisted, live ->
        val persistedUnread = (persisted as? UiState.Success)?.data?.count { !it.read } ?: 0
        persistedUnread + live.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    // Transient UI events & modal state
    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _celebrationMessage = MutableStateFlow<String?>(null)
    val celebrationMessage: StateFlow<String?> = _celebrationMessage.asStateFlow()

    private val _activeShareModal = MutableStateFlow<SharedTask?>(null)
    val activeShareModal: StateFlow<SharedTask?> = _activeShareModal.asStateFlow()

    private val _previewSharedTask = MutableStateFlow<SharedTask?>(null)
    val previewSharedTask: StateFlow<SharedTask?> = _previewSharedTask.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun dismissCelebration() {
        _celebrationMessage.value = null
    }

    fun dismissShareModal() {
        _activeShareModal.value = null
    }

    fun dismissPreviewSharedTask() {
        _previewSharedTask.value = null
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }

    // --- ACTIONS ---

    fun saveTask(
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
        attachments: List<AttachmentItem>,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTask(
                taskId = taskId,
                title = title,
                description = description,
                notes = notes,
                subject = subject,
                category = category,
                labels = labels,
                priority = priority,
                status = status,
                dueAtMillis = dueAtMillis,
                recurrence = recurrence,
                subtasks = subtasks,
                attachments = attachments
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBanner.value = if (taskId == null) "Task created!" else "Task updated!"
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not save task."
            }
        }
    }

    fun toggleTaskComplete(task: FocusTask) {
        viewModelScope.launch {
            val result = repository.toggleTaskCompletion(task)
            result.onSuccess { markedDone ->
                if (markedDone) {
                    _celebrationMessage.value = "Completed \"${task.title}\" — nice momentum!"
                } else {
                    _statusBanner.value = "Reopened \"${task.title}\""
                }
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to update task."
            }
        }
    }

    fun toggleSubtask(task: FocusTask, subtaskId: String) {
        viewModelScope.launch {
            repository.toggleSubtask(task, subtaskId).onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to update subtask."
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId).onSuccess {
                _statusBanner.value = "Task deleted."
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to delete task."
            }
        }
    }

    fun saveSubject(
        subjectId: String?,
        name: String,
        description: String,
        categoryType: CategoryType,
        colorHex: String,
        iconKey: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSubject(subjectId, name, description, categoryType, colorHex, iconKey)
            _isBusy.value = false
            result.onSuccess {
                _statusBanner.value = if (subjectId == null) "Subject \"$name\" created!" else "Subject updated!"
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not save subject."
            }
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId).onSuccess {
                _statusBanner.value = "Subject removed."
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to delete subject."
            }
        }
    }

    fun openShareDialogForTask(task: FocusTask, permission: SharePermission = SharePermission.COPY_ONLY) {
        viewModelScope.launch {
            _isBusy.value = true
            val existing = (mySharedTasksState.value as? UiState.Success)?.data
                ?.firstOrNull { it.originTaskId == task.id || it.id == task.activeShareId }
            val result = if (existing != null) {
                Result.success(existing)
            } else {
                repository.createOrUpdateShareLink(task, permission, active = true)
            }
            _isBusy.value = false
            result.onSuccess { shared ->
                _activeShareModal.value = shared
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to generate share link."
            }
        }
    }

    fun updateShareSettings(shareId: String, active: Boolean, permission: SharePermission) {
        viewModelScope.launch {
            repository.updateShareLinkSettings(shareId, active, permission).onSuccess {
                _activeShareModal.value = _activeShareModal.value?.takeIf { it.id == shareId }
                    ?.copy(active = active, permission = permission.name)
                _statusBanner.value = if (active) "Share link updated." else "Share link disabled."
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not update share settings."
            }
        }
    }

    fun lookupSharedTask(rawInput: String) {
        if (rawInput.isBlank()) {
            _statusBanner.value = "Paste a FocusFlow share link or code first."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.getSharedTaskById(rawInput)
            _isBusy.value = false
            result.onSuccess { shared ->
                _previewSharedTask.value = shared
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not open shared link. It may be disabled or invalid."
            }
        }
    }

    fun copySharedTaskToMyTodos(shared: SharedTask) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addSharedTaskToMyTodos(shared)
            _isBusy.value = false
            result.onSuccess {
                _previewSharedTask.value = null
                _celebrationMessage.value = "Added \"${shared.title}\" to your private To-Dos!"
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to copy shared task."
            }
        }
    }

    fun joinCollaboration(shared: SharedTask) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinCollaborationFromShare(shared)
            _isBusy.value = false
            result.onSuccess {
                _previewSharedTask.value = null
                _celebrationMessage.value = "Joined collaborative workspace for \"${shared.title}\"!"
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not join collaboration."
            }
        }
    }

    fun startCollaborationFromTask(task: FocusTask, inviteeUid: String? = null, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createCollaborationFromTask(task, inviteeUid)
            _isBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Collaborative workspace created!"
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to start collaboration."
            }
        }
    }

    fun inviteCollaborator(collab: Collaboration, inviteeUid: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.inviteCollaboratorToWorkspace(collab, inviteeUid).onSuccess {
                _statusBanner.value = "Collaborator invited!"
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not invite collaborator."
            }
        }
    }

    fun updateCollabProgress(collab: Collaboration, progress: Long) {
        viewModelScope.launch {
            repository.updateCollaborationProgress(collab, progress).onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not update progress."
            }
        }
    }

    fun addCollabComment(collab: Collaboration, text: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addCollaborationComment(collab, text).onSuccess {
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not post comment."
            }
        }
    }

    fun submitProof(
        collaboration: Collaboration,
        note: String,
        evidenceType: EvidenceType,
        fileName: String,
        mimeType: String,
        evidenceData: String,
        fileSizeBytes: Long,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitProof(
                collaboration = collaboration,
                note = note,
                evidenceType = evidenceType,
                fileName = fileName,
                mimeType = mimeType,
                evidenceData = evidenceData,
                fileSizeBytes = fileSizeBytes
            )
            _isBusy.value = false
            result.onSuccess {
                _celebrationMessage.value = "Proof submitted for owner review!"
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to submit proof."
            }
        }
    }

    fun reviewSubmission(
        submission: ProofSubmission,
        decision: ReviewStatus,
        feedback: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.reviewSubmission(submission, decision, feedback)
            _isBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Submission marked ${decision.label}."
                onDone()
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to save review."
            }
        }
    }

    fun markNotificationRead(id: String) {
        if (id.startsWith("local_")) return
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun markAllNotificationsRead() {
        val current = (notificationsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.markAllNotificationsRead(current).onSuccess {
                _statusBanner.value = "All notifications marked read."
            }
        }
    }

    fun deleteNotification(id: String) {
        if (id.startsWith("local_")) return
        viewModelScope.launch {
            repository.deleteNotification(id)
        }
    }

    fun saveProfileSettings(
        displayName: String,
        bio: String,
        dailyGoal: Long,
        themeMode: ThemeMode,
        notificationsEnabled: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            themePrefs.setThemeMode(themeMode)
            val result = repository.updateUserProfile(displayName, bio, dailyGoal, themeMode, notificationsEnabled)
            _isBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Profile & settings saved."
            }.onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Could not save profile."
            }
        }
    }

    fun setThemeModeQuick(mode: ThemeMode) {
        viewModelScope.launch {
            themePrefs.setThemeMode(mode)
            val profile = (userProfileState.value as? UiState.Success)?.data
            if (profile != null) {
                repository.updateUserProfile(
                    displayName = profile.displayName.ifBlank { "FocusFlow Member" },
                    bio = profile.bio.orEmpty(),
                    dailyGoal = profile.dailyGoal.coerceIn(1L, 50L),
                    themeMode = mode,
                    notificationsEnabled = profile.notificationsEnabled
                )
            }
        }
    }

    private fun computeAnalytics(tasks: List<FocusTask>): ProductivityAnalytics {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis
        val endOfToday = startOfToday + 24L * 60L * 60L * 1000L - 1L
        val startOf7Days = startOfToday - 6L * 24L * 60L * 60L * 1000L
        val startOf30Days = startOfToday - 29L * 24L * 60L * 60L * 1000L

        val total = tasks.size
        val completed = tasks.count { it.parsedStatus == TaskStatus.COMPLETED }
        val pending = total - completed
        val overdue = tasks.count { it.checkOverdue(now) }

        val todayTasks = tasks.filter { it.dueAtMillis in startOfToday..endOfToday }
        val todayCompleted = tasks.count {
            it.parsedStatus == TaskStatus.COMPLETED && it.completedAtMillis in startOfToday..endOfToday
        }

        val weeklyTasks = tasks.filter {
            (it.dueAtMillis in startOf7Days..endOfToday) || (it.completedAtMillis in startOf7Days..endOfToday)
        }
        val weeklyCompleted = tasks.count {
            it.parsedStatus == TaskStatus.COMPLETED && it.completedAtMillis >= startOf7Days
        }
        val weeklyRate = if (weeklyTasks.isEmpty()) 0 else ((weeklyCompleted * 100f) / weeklyTasks.size).toInt().coerceIn(0, 100)

        val monthlyTasks = tasks.filter {
            (it.dueAtMillis in startOf30Days..endOfToday) || (it.completedAtMillis in startOf30Days..endOfToday)
        }
        val monthlyCompleted = tasks.count {
            it.parsedStatus == TaskStatus.COMPLETED && it.completedAtMillis >= startOf30Days
        }
        val monthlyRate = if (monthlyTasks.isEmpty()) 0 else ((monthlyCompleted * 100f) / monthlyTasks.size).toInt().coerceIn(0, 100)

        val tasksWithDeadlines = tasks.filter { it.dueAtMillis > 0L && (it.parsedStatus == TaskStatus.COMPLETED || it.dueAtMillis < now) }
        val metDeadlines = tasksWithDeadlines.count {
            it.parsedStatus == TaskStatus.COMPLETED && (it.completedAtMillis == 0L || it.completedAtMillis <= it.dueAtMillis)
        }
        val deadlineRate = if (tasksWithDeadlines.isEmpty()) 100 else ((metDeadlines * 100f) / tasksWithDeadlines.size).toInt().coerceIn(0, 100)

        val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        fun buildPoints(days: Int): List<DailyCompletionPoint> = (days - 1 downTo 0).map { offset ->
            val dayCal = Calendar.getInstance().apply {
                timeInMillis = startOfToday
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dStart = dayCal.timeInMillis
            val dEnd = dStart + 24L * 60L * 60L * 1000L - 1L
            val count = tasks.count { it.parsedStatus == TaskStatus.COMPLETED && it.completedAtMillis in dStart..dEnd }
            val label = if (days <= 7) dayNames[dayCal.get(Calendar.DAY_OF_WEEK) - 1] else "${dayCal.get(Calendar.DAY_OF_MONTH)}"
            DailyCompletionPoint(dayLabel = label, completedCount = count, isToday = offset == 0)
        }

        return ProductivityAnalytics(
            totalTasks = total,
            completedTasks = completed,
            pendingTasks = pending,
            overdueTasks = overdue,
            todayTotal = todayTasks.size,
            todayCompleted = todayCompleted,
            weeklyCompleted = weeklyCompleted,
            weeklyRate = weeklyRate,
            monthlyCompleted = monthlyCompleted,
            monthlyRate = monthlyRate,
            deadlineSuccessRate = deadlineRate,
            overallPercent = if (total == 0) 0 else ((completed * 100f) / total).toInt(),
            last7Days = buildPoints(7),
            last14Days = buildPoints(14)
        )
    }
}
