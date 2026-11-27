package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOutUser
import com.example.data.FirestoreClient
import com.example.data.FocusFlowRepository
import com.example.data.FocusTask
import com.example.data.Subject
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.data.UiState
import com.example.ui.components.ShareTaskDialog
import com.example.ui.components.SharedTaskPreviewDialog
import com.example.ui.components.SubjectEditorDialog
import com.example.ui.components.TaskEditorBottomSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CollaborationHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.StudyPlannerScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.StatusCompletedColor
import com.example.viewmodel.FocusFlowViewModel
import kotlinx.coroutines.delay

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val primaryNav: Boolean
) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, true),
    TASKS("tasks", "Tasks", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle, true),
    STUDY("study", "Study", Icons.Rounded.School, Icons.Outlined.School, true),
    CALENDAR("calendar", "Calendar", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, true),
    HUB("hub", "Hub", Icons.Rounded.Groups, Icons.Outlined.Groups, true),
    ANALYTICS("analytics", "Analytics", Icons.Rounded.Insights, Icons.Rounded.Insights, false),
    NOTIFICATIONS("notifications", "Alerts", Icons.Rounded.Notifications, Icons.Rounded.Notifications, false),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Rounded.Person, false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusFlowAuthenticatedShell(
    currentUserId: String,
    currentThemeMode: ThemeMode,
    pendingShareCode: String?,
    onPendingShareCodeConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FocusFlowViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val firestoreClient = FirestoreClient.getInstance(app)
                FocusFlowViewModel(
                    repository = FocusFlowRepository(client = firestoreClient),
                    themePrefs = ThemePreferencesRepository(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val subjectsState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val mySharedTasksState by viewModel.mySharedTasksState.collectAsStateWithLifecycle()
    val collaborationsState by viewModel.collaborationsState.collectAsStateWithLifecycle()
    val allSubmissions by viewModel.allSubmissions.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val liveDeadlineAlerts by viewModel.liveDeadlineAlerts.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val subjectSummaries by viewModel.subjectSummaries.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()

    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val celebrationMessage by viewModel.celebrationMessage.collectAsStateWithLifecycle()
    val activeShareModal by viewModel.activeShareModal.collectAsStateWithLifecycle()
    val previewSharedTask by viewModel.previewSharedTask.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val persistedNotifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    var currentDestination by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }

    // Global Editor Modals
    var showTaskEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<FocusTask?>(null) }
    var editorInitialSubjectId by remember { mutableStateOf<String?>(null) }
    var editorInitialDueAtMillis by remember { mutableLongStateOf(0L) }

    var showSubjectEditor by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<Subject?>(null) }

    var taskForCollabStart by remember { mutableStateOf<FocusTask?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Handle deep link share code right after login
    LaunchedEffect(pendingShareCode) {
        if (!pendingShareCode.isNullOrBlank()) {
            viewModel.lookupSharedTask(pendingShareCode)
            onPendingShareCodeConsumed()
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(celebrationMessage) {
        if (celebrationMessage != null) {
            delay(2800L)
            viewModel.dismissCelebration()
        }
    }

    // Back handling for secondary screens
    if (currentDestination != AppDestination.DASHBOARD) {
        BackHandler {
            if (currentDestination == AppDestination.STUDY && selectedSubjectId != null) {
                selectedSubjectId = null
            } else {
                currentDestination = AppDestination.DASHBOARD
            }
        }
    }

    val openNewTask: (String?, Long) -> Unit = { subjId, dueMillis ->
        editingTask = null
        editorInitialSubjectId = subjId
        editorInitialDueAtMillis = dueMillis
        showTaskEditor = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.height(16.dp))
                    AppDestination.entries.forEach { dest ->
                        val selected = currentDestination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                selectedSubjectId = null
                                currentDestination = dest
                            },
                            icon = {
                                if (dest == AppDestination.NOTIFICATIONS && unreadCount > 0) {
                                    BadgedBox(badge = { Badge { Text(unreadCount.coerceAtMost(99).toString()) } }) {
                                        Icon(dest.selectedIcon, contentDescription = dest.label)
                                    }
                                } else {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                }
                            },
                            label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            if (!isWideScreen) {
                                IconButton(
                                    onClick = { currentDestination = AppDestination.ANALYTICS },
                                    modifier = Modifier.testTag("top_analytics_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Insights,
                                        contentDescription = "Analytics",
                                        tint = if (currentDestination == AppDestination.ANALYTICS)
                                            MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (currentDestination == AppDestination.DASHBOARD) "FocusFlow" else currentDestination.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            if (!isWideScreen) {
                                IconButton(
                                    onClick = { currentDestination = AppDestination.NOTIFICATIONS },
                                    modifier = Modifier.testTag("top_notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Notifications,
                                            contentDescription = "Notifications",
                                            tint = if (currentDestination == AppDestination.NOTIFICATIONS)
                                                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { currentDestination = AppDestination.PROFILE },
                                    modifier = Modifier.testTag("top_profile_button")
                                ) {
                                    if (!profile?.photoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = profile?.photoUrl,
                                            contentDescription = "Profile & Settings",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = "Profile & Settings",
                                            tint = if (currentDestination == AppDestination.PROFILE)
                                                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            AppDestination.entries.filter { it.primaryNav }.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (dest != AppDestination.STUDY) selectedSubjectId = null
                                        currentDestination = dest
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentDestination in listOf(AppDestination.DASHBOARD, AppDestination.TASKS)) {
                        FloatingActionButton(
                            onClick = { openNewTask(null, 0L) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("fab_add_task")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Create task")
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AnimatedContent(
                        targetState = currentDestination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen_transition"
                    ) { dest ->
                        when (dest) {
                            AppDestination.DASHBOARD -> DashboardScreen(
                                profile = profile,
                                tasksState = tasksState,
                                subjectSummaries = subjectSummaries,
                                analytics = analytics,
                                onQuickAddTask = { openNewTask(null, 0L) },
                                onOpenTask = { task ->
                                    editingTask = task
                                    showTaskEditor = true
                                },
                                onToggleComplete = viewModel::toggleTaskComplete,
                                onToggleSubtask = viewModel::toggleSubtask,
                                onShareTask = { task -> viewModel.openShareDialogForTask(task) },
                                onCollaborateTask = { task -> taskForCollabStart = task },
                                onOpenSubject = { subjId ->
                                    selectedSubjectId = subjId
                                    currentDestination = AppDestination.STUDY
                                },
                                onNavigateToTasks = { currentDestination = AppDestination.TASKS },
                                onNavigateToAnalytics = { currentDestination = AppDestination.ANALYTICS }
                            )

                            AppDestination.TASKS -> TasksScreen(
                                tasksState = tasksState,
                                onCreateTask = { openNewTask(null, 0L) },
                                onOpenTask = { task ->
                                    editingTask = task
                                    showTaskEditor = true
                                },
                                onToggleComplete = viewModel::toggleTaskComplete,
                                onToggleSubtask = viewModel::toggleSubtask,
                                onShareTask = { task -> viewModel.openShareDialogForTask(task) },
                                onCollaborateTask = { task -> taskForCollabStart = task }
                            )

                            AppDestination.STUDY -> StudyPlannerScreen(
                                subjectSummaries = subjectSummaries,
                                allTasks = tasks,
                                selectedSubjectId = selectedSubjectId,
                                onSelectSubject = { selectedSubjectId = it },
                                onCreateSubject = {
                                    editingSubject = null
                                    showSubjectEditor = true
                                },
                                onQuickCreateTemplate = { name, desc, cat, color, icon ->
                                    viewModel.saveSubject(null, name, desc, cat, color, icon)
                                },
                                onEditSubject = { subj ->
                                    editingSubject = subj
                                    showSubjectEditor = true
                                },
                                onAddTaskForSubject = { subjId -> openNewTask(subjId, 0L) },
                                onOpenTask = { task ->
                                    editingTask = task
                                    showTaskEditor = true
                                },
                                onToggleComplete = viewModel::toggleTaskComplete,
                                onToggleSubtask = viewModel::toggleSubtask,
                                onShareTask = { task -> viewModel.openShareDialogForTask(task) },
                                onCollaborateTask = { task -> taskForCollabStart = task }
                            )

                            AppDestination.CALENDAR -> CalendarScreen(
                                tasks = tasks,
                                onCreateTaskForDate = { dateMillis -> openNewTask(null, dateMillis) },
                                onOpenTask = { task ->
                                    editingTask = task
                                    showTaskEditor = true
                                },
                                onToggleComplete = viewModel::toggleTaskComplete,
                                onToggleSubtask = viewModel::toggleSubtask,
                                onShareTask = { task -> viewModel.openShareDialogForTask(task) },
                                onCollaborateTask = { task -> taskForCollabStart = task }
                            )

                            AppDestination.HUB -> CollaborationHubScreen(
                                currentUserId = currentUserId,
                                mySharedTasksState = mySharedTasksState,
                                collaborationsState = collaborationsState,
                                submissions = allSubmissions,
                                onLookupShareCode = viewModel::lookupSharedTask,
                                onUpdateShareSettings = viewModel::updateShareSettings,
                                onInviteCollaborator = { collab, uid -> viewModel.inviteCollaborator(collab, uid) },
                                onUpdateCollabProgress = viewModel::updateCollabProgress,
                                onAddCollabComment = { collab, text -> viewModel.addCollabComment(collab, text) },
                                onSubmitProof = viewModel::submitProof,
                                onReviewSubmission = viewModel::reviewSubmission,
                                onShowMessage = viewModel::showMessage
                            )

                            AppDestination.ANALYTICS -> AnalyticsScreen(
                                analytics = analytics,
                                subjectSummaries = subjectSummaries
                            )

                            AppDestination.NOTIFICATIONS -> NotificationsScreen(
                                persistedNotifications = persistedNotifications,
                                liveDeadlineAlerts = liveDeadlineAlerts,
                                onMarkRead = viewModel::markNotificationRead,
                                onMarkAllRead = viewModel::markAllNotificationsRead,
                                onDelete = viewModel::deleteNotification
                            )

                            AppDestination.PROFILE -> ProfileSettingsScreen(
                                currentUserId = currentUserId,
                                profile = profile,
                                currentThemeMode = currentThemeMode,
                                onSaveProfile = viewModel::saveProfileSettings,
                                onQuickThemeChange = viewModel::setThemeModeQuick,
                                onCopyMessage = viewModel::showMessage,
                                onSignOut = {
                                    signOutUser(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }
                    }

                    // Completion Celebration Overlay Banner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = celebrationMessage != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StatusCompletedColor,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.surface.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White
                                )
                                Text(
                                    text = celebrationMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = androidx.compose.ui.graphics.Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- GLOBAL MODALS ---

    if (showTaskEditor) {
        TaskEditorBottomSheet(
            existingTask = editingTask,
            subjects = subjects,
            initialSubjectId = editorInitialSubjectId,
            initialDueAtMillis = editorInitialDueAtMillis,
            onDismiss = {
                showTaskEditor = false
                editingTask = null
                editorInitialSubjectId = null
                editorInitialDueAtMillis = 0L
            },
            onDelete = { id -> viewModel.deleteTask(id) },
            onSave = { title, desc, notes, subj, cat, labels, prio, status, due, rec, subs, atts ->
                viewModel.saveTask(
                    taskId = editingTask?.id,
                    title = title,
                    description = desc,
                    notes = notes,
                    subject = subj,
                    category = cat,
                    labels = labels,
                    priority = prio,
                    status = status,
                    dueAtMillis = due,
                    recurrence = rec,
                    subtasks = subs,
                    attachments = atts
                ) {
                    showTaskEditor = false
                    editingTask = null
                }
            }
        )
    }

    if (showSubjectEditor) {
        SubjectEditorDialog(
            existing = editingSubject,
            onDismiss = {
                showSubjectEditor = false
                editingSubject = null
            },
            onDelete = { id ->
                viewModel.deleteSubject(id)
                if (selectedSubjectId == id) selectedSubjectId = null
            },
            onSave = { name, desc, type, colorHex, iconKey ->
                viewModel.saveSubject(editingSubject?.id, name, desc, type, colorHex, iconKey) {
                    showSubjectEditor = false
                    editingSubject = null
                }
            }
        )
    }

    if (activeShareModal != null) {
        ShareTaskDialog(
            sharedTask = activeShareModal!!,
            onDismiss = viewModel::dismissShareModal,
            onUpdateSettings = { active, perm ->
                viewModel.updateShareSettings(activeShareModal!!.id, active, perm)
            },
            onCopyMessage = viewModel::showMessage
        )
    }

    if (previewSharedTask != null) {
        SharedTaskPreviewDialog(
            sharedTask = previewSharedTask!!,
            onDismiss = viewModel::dismissPreviewSharedTask,
            onAddToMyTodos = { viewModel.copySharedTaskToMyTodos(previewSharedTask!!) },
            onJoinCollaboration = {
                viewModel.joinCollaboration(previewSharedTask!!)
                currentDestination = AppDestination.HUB
            }
        )
    }

    if (taskForCollabStart != null) {
        var inviteeUid by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { taskForCollabStart = null },
            title = { Text("Start Collaborative Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Create a dedicated collaborative workspace for \"${taskForCollabStart!!.title}\" where collaborators can update shared progress, comment, and submit completion proof for your approval.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = inviteeUid,
                        onValueChange = { inviteeUid = it },
                        label = { Text("Invite Teammate User ID (Optional)") },
                        placeholder = { Text("Paste FocusFlow User ID or leave blank") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = taskForCollabStart!!
                    viewModel.startCollaborationFromTask(target, inviteeUid.takeIf { it.isNotBlank() }) {
                        taskForCollabStart = null
                        currentDestination = AppDestination.HUB
                    }
                }) {
                    Text("Create Workspace")
                }
            },
            dismissButton = {
                TextButton(onClick = { taskForCollabStart = null }) { Text("Cancel") }
            }
        )
    }
}
