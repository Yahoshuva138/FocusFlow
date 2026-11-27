package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AttachmentItem
import com.example.data.CategoryType
import com.example.data.EvidenceFileHelper
import com.example.data.FocusTask
import com.example.data.Priority
import com.example.data.Recurrence
import com.example.data.SharePermission
import com.example.data.SharedTask
import com.example.data.Subject
import com.example.data.SubtaskItem
import com.example.data.TaskStatus
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityMediumColor
import com.example.ui.theme.PriorityUrgentColor
import com.example.ui.theme.StatusCompletedColor
import com.example.ui.theme.StatusInProgressColor
import com.example.ui.theme.StatusOverdueColor
import com.example.ui.theme.StatusReviewColor
import com.example.ui.theme.SubjectPaletteHexes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

fun parseColorSafe(hex: String?, fallback: Color = Color(0xFF5B4CE6)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun subjectIconForKey(key: String?): ImageVector = when (key) {
    "code" -> Icons.Rounded.Code
    "calculate" -> Icons.Rounded.Calculate
    "lan" -> Icons.Rounded.Lan
    "translate" -> Icons.Rounded.Translate
    "rocket" -> Icons.Rounded.RocketLaunch
    "work" -> Icons.Rounded.Work
    "self_improvement" -> Icons.Rounded.SelfImprovement
    else -> Icons.Rounded.Book
}

val SubjectIconKeys = listOf(
    "code" to "Code",
    "book" to "Study",
    "calculate" to "Math",
    "lan" to "Networks",
    "translate" to "Language",
    "rocket" to "Project",
    "work" to "Career",
    "self_improvement" to "Habit"
)

fun priorityColor(priority: Priority): Color = when (priority) {
    Priority.LOW -> PriorityLowColor
    Priority.MEDIUM -> PriorityMediumColor
    Priority.HIGH -> PriorityHighColor
    Priority.URGENT -> PriorityUrgentColor
}

fun formatDueDate(millis: Long): String {
    if (millis <= 0L) return "No due date"
    val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return fmt.format(Date(millis))
}

fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Unscheduled"
    val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
    return fmt.format(Date(millis))
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareTextViaChooser(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Share via"))
}

@Composable
fun AnimatedProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 9.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    centerContent: @Composable () -> Unit = {}
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "ring_progress"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            val diameter = this.size.minDimension - strokeWidth.toPx()
            val topLeft = Offset(strokeWidth.toPx() / 2f, strokeWidth.toPx() / 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = stroke
            )
            drawArc(
                color = indicatorColor,
                startAngle = -90f,
                sweepAngle = animatedProgress * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = stroke
            )
        }
        centerContent()
    }
}

@Composable
fun AnimatedTaskCheckButton(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "check_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (checked) StatusCompletedColor else Color.Transparent,
        animationSpec = tween(220),
        label = "check_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) StatusCompletedColor else MaterialTheme.colorScheme.outline,
        animationSpec = tween(220),
        label = "check_border"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(bgColor)
                .border(2.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Task completed",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun PriorityBadge(priority: Priority, modifier: Modifier = Modifier) {
    val tint = priorityColor(priority)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Text(
            text = priority.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun StatusPill(task: FocusTask, modifier: Modifier = Modifier) {
    val overdue = task.checkOverdue()
    val (label, tint) = when {
        overdue -> "Overdue" to StatusOverdueColor
        task.parsedStatus == TaskStatus.COMPLETED -> "Completed" to StatusCompletedColor
        task.parsedStatus == TaskStatus.SUBMITTED_FOR_REVIEW -> "In Review" to StatusReviewColor
        task.parsedStatus == TaskStatus.IN_PROGRESS -> "In Progress" to StatusInProgressColor
        else -> "Not Started" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.13f),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ShimmerSkeletonCard(modifier: Modifier = Modifier, height: Dp = 88.dp) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {}
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun FocusTaskCard(
    task: FocusTask,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onCollaborate: () -> Unit,
    onToggleSubtask: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isCompleted = task.parsedStatus == TaskStatus.COMPLETED
    val isOverdue = task.checkOverdue()
    val subjectColor = parseColorSafe(task.subjectColorHex, MaterialTheme.colorScheme.primary)
    val subtasks = remember(task.subtasks) { task.parsedSubtasks }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverdue) StatusOverdueColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("task_card_${task.id}")
    ) {
        Column(modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AnimatedTaskCheckButton(
                    checked = isCompleted,
                    onToggle = onToggleComplete,
                    modifier = Modifier.testTag("task_check_${task.id}")
                )
                Column(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!task.subjectName.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = subjectColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = task.subjectName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subjectColor,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        PriorityBadge(task.parsedPriority)
                        if (!task.originOwnerName.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Copied",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (task.description.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusPill(task)
                        if (task.dueAtMillis > 0L) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Due date",
                                    tint = if (isOverdue) StatusOverdueColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = formatDueDate(task.dueAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue) StatusOverdueColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (task.parsedRecurrence != Recurrence.NONE) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Recurring task",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    // Inline compact subtask preview
                    if (subtasks.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val doneCount = subtasks.count { it.done }
                        Text(
                            text = "Checklist: $doneCount/${subtasks.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        subtasks.take(3).forEach { st ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = onToggleSubtask != null) { onToggleSubtask?.invoke(st.id) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Checkbox(
                                    checked = st.done,
                                    onCheckedChange = { onToggleSubtask?.invoke(st.id) },
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = st.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = if (st.done) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (st.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Quick Share & Collaborate Actions
                Column(horizontalAlignment = Alignment.End) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("share_task_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share task",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onCollaborate,
                        modifier = Modifier.testTag("collab_task_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = "Start collaboration",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorBottomSheet(
    existingTask: FocusTask?,
    subjects: List<Subject>,
    initialSubjectId: String? = null,
    initialDueAtMillis: Long = 0L,
    onDismiss: () -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onSave: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existingTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(existingTask?.description.orEmpty()) }
    var notes by remember { mutableStateOf(existingTask?.notes.orEmpty()) }
    var selectedSubject by remember {
        mutableStateOf(
            subjects.firstOrNull { it.id == (existingTask?.subjectId ?: initialSubjectId) }
        )
    }
    var category by remember { mutableStateOf(existingTask?.category.orEmpty()) }
    var labelsInput by remember { mutableStateOf(existingTask?.labels?.joinToString(", ").orEmpty()) }
    var priority by remember { mutableStateOf(existingTask?.parsedPriority ?: Priority.MEDIUM) }
    var status by remember { mutableStateOf(existingTask?.parsedStatus ?: TaskStatus.NOT_STARTED) }
    var recurrence by remember { mutableStateOf(existingTask?.parsedRecurrence ?: Recurrence.NONE) }
    var dueAtMillis by remember {
        mutableLongStateOf(existingTask?.dueAtMillis ?: initialDueAtMillis)
    }

    val subtasks = remember {
        mutableStateListOf<SubtaskItem>().apply {
            addAll(existingTask?.parsedSubtasks.orEmpty())
        }
    }
    var newSubtaskText by remember { mutableStateOf("") }

    val attachments = remember {
        mutableStateListOf<AttachmentItem>().apply {
            addAll(existingTask?.parsedAttachments.orEmpty())
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && attachments.size < 10) {
            val name = EvidenceFileHelper.queryFileName(context, uri) ?: "image_attachment.jpg"
            attachments.add(AttachmentItem(name = name, mimeType = "image/*", uriOrData = uri.toString(), sizeBytes = 0L))
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && attachments.size < 10) {
            val name = EvidenceFileHelper.queryFileName(context, uri) ?: "document.pdf"
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            attachments.add(AttachmentItem(name = name, mimeType = mime, uriOrData = uri.toString(), sizeBytes = 0L))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingTask == null) "New Task" else "Edit Task",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row {
                    if (existingTask != null && onDelete != null) {
                        IconButton(onClick = { onDelete(existingTask.id); onDismiss() }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text("Task title *") },
                placeholder = { Text("e.g., Pointers & Memory Lab") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("task_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1500) description = it },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            // Subject Selector
            if (subjects.isNotEmpty()) {
                Text("Subject / Area", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedSubject == null,
                        onClick = { selectedSubject = null },
                        label = { Text("General") }
                    )
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject?.id == subj.id,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj.name) }
                        )
                    }
                }
            }

            // Priority Chips
            Text("Priority", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Priority.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.label) }
                    )
                }
            }

            // Status Chips
            Text("Status", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) }
                    )
                }
            }

            // Due Date & Time Row
            Text("Deadline", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (dueAtMillis > 0L) formatDueDate(dueAtMillis) else "Pick date & time", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (dueAtMillis > 0L) {
                    IconButton(onClick = { dueAtMillis = 0L }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear due date")
                    }
                }
            }

            // Recurrence
            Text("Recurrence", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Recurrence.entries.forEach { rec ->
                    FilterChip(
                        selected = recurrence == rec,
                        onClick = { recurrence = rec },
                        label = { Text(rec.label) }
                    )
                }
            }

            // Category & Labels
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { if (it.length <= 60) category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = labelsInput,
                    onValueChange = { labelsInput = it },
                    label = { Text("Labels (comma)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Subtasks Checklist
            Text("Subtasks & Checklist", style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newSubtaskText,
                    onValueChange = { newSubtaskText = it },
                    placeholder = { Text("Add checklist step...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newSubtaskText.isNotBlank() && subtasks.size < 25) {
                            subtasks.add(SubtaskItem(id = UUID.randomUUID().toString().take(10), title = newSubtaskText.trim(), done = false))
                            newSubtaskText = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add subtask")
                }
            }
            subtasks.forEachIndexed { idx, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = item.done,
                        onCheckedChange = { checked -> subtasks[idx] = item.copy(done = checked) }
                    )
                    Text(item.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { subtasks.removeAt(idx) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove subtask", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Notes & Attachments
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 2000) notes = it },
                label = { Text("Notes & Study References") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Attach Photo")
                }
                OutlinedButton(
                    onClick = { docPicker.launch(arrayOf("application/pdf", "text/*", "application/*")) }
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Attach Doc")
                }
            }
            if (attachments.isNotEmpty()) {
                attachments.forEachIndexed { idx, att ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(att.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { attachments.removeAt(idx) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val parsedLabels = labelsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        onSave(
                            title.trim(),
                            description.trim(),
                            notes.trim(),
                            selectedSubject,
                            category.trim(),
                            parsedLabels,
                            priority,
                            status,
                            dueAtMillis,
                            recurrence,
                            subtasks.toList(),
                            attachments.toList()
                        )
                    }
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_task_button")
            ) {
                Text(if (existingTask == null) "Create Task" else "Save Changes", style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = if (dueAtMillis > 0L) dueAtMillis else System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = dateState.selectedDateMillis
                    if (selected != null) {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = selected
                            set(Calendar.HOUR_OF_DAY, 18)
                            set(Calendar.MINUTE, 0)
                        }
                        dueAtMillis = cal.timeInMillis
                    }
                    showDatePicker = false
                    showTimePicker = true
                }) { Text("Next: Time") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val currentCal = Calendar.getInstance().apply {
            if (dueAtMillis > 0L) timeInMillis = dueAtMillis
        }
        val timeState = rememberTimePickerState(
            initialHour = currentCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = currentCal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Due Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = if (dueAtMillis > 0L) dueAtMillis else System.currentTimeMillis()
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0)
                    }
                    dueAtMillis = cal.timeInMillis
                    showTimePicker = false
                }) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Skip") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectEditorDialog(
    existing: Subject?,
    onDismiss: () -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onSave: (name: String, desc: String, type: CategoryType, colorHex: String, iconKey: String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var type by remember { mutableStateOf(existing?.parsedCategoryType ?: CategoryType.ACADEMIC) }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: SubjectPaletteHexes.first()) }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: "code") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Subject / Area" else "Edit Subject") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Name *") },
                    placeholder = { Text("e.g., C Programming") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subject_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 300) description = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryType.entries.forEach { cat ->
                        FilterChip(
                            selected = type == cat,
                            onClick = { type = cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectPaletteHexes.forEach { hex ->
                        val c = parseColorSafe(hex)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (colorHex == hex) 3.dp else 0.dp,
                                    color = if (colorHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                Text("Icon", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SubjectIconKeys.forEach { (key, label) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            leadingIcon = { Icon(subjectIconForKey(key), contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) onSave(name.trim(), description.trim(), type, colorHex, iconKey)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_subject_button")
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (existing != null && onDelete != null) {
                    TextButton(onClick = { onDelete(existing.id); onDismiss() }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun ShareTaskDialog(
    sharedTask: SharedTask,
    onDismiss: () -> Unit,
    onUpdateSettings: (active: Boolean, permission: SharePermission) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var active by remember(sharedTask) { mutableStateOf(sharedTask.active) }
    var permission by remember(sharedTask) { mutableStateOf(sharedTask.parsedPermission) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Share Task Link")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = sharedTask.title,
                    style = MaterialTheme.typography.titleMedium
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unique Share Link", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(sharedTask.shareLink, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Code: ${sharedTask.id} • ${sharedTask.copyCount} copies", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = {
                            copyToClipboard(context, "FocusFlow Share Link", sharedTask.shareLink)
                            onCopyMessage("Share link copied to clipboard!")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy link")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Link Active", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (active) "Anyone signed in with this link can view." else "Link is disabled for other users.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = active,
                        onCheckedChange = {
                            active = it
                            onUpdateSettings(it, permission)
                        }
                    )
                }

                Text("Link Permissions", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SharePermission.entries.forEach { perm ->
                        FilterChip(
                            selected = permission == perm,
                            onClick = {
                                permission = perm
                                onUpdateSettings(active, perm)
                            },
                            label = { Text(perm.label) }
                        )
                    }
                }
                Text(
                    text = if (permission == SharePermission.COPY_ONLY) {
                        "Recipients can add an independent private copy to their To-Dos. Their progress stays private."
                    } else {
                        "Recipients can copy privately OR join a live collaborative workspace to submit proof for your review."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        shareTextViaChooser(
                            context,
                            "FocusFlow Task: ${sharedTask.title}",
                            "Join or add my FocusFlow task \"${sharedTask.title}\":\n${sharedTask.shareLink}\nOr paste code: ${sharedTask.id} inside FocusFlow -> Hub."
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share via Messaging Apps")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun SharedTaskPreviewDialog(
    sharedTask: SharedTask,
    onDismiss: () -> Unit,
    onAddToMyTodos: () -> Unit,
    onJoinCollaboration: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Shared Task Preview")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(sharedTask.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Shared by ${sharedTask.ownerName} • ${sharedTask.parsedPermission.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (sharedTask.subjectName.isNotBlank()) {
                    Text("Subject: ${sharedTask.subjectName}", style = MaterialTheme.typography.bodySmall)
                }
                if (sharedTask.dueAtMillis > 0L) {
                    Text("Deadline: ${formatDueDate(sharedTask.dueAtMillis)}", style = MaterialTheme.typography.bodySmall)
                }
                if (sharedTask.description.isNotBlank()) {
                    Text(sharedTask.description, style = MaterialTheme.typography.bodyMedium)
                }
                val subtasks = sharedTask.parsedSubtasks
                if (subtasks.isNotEmpty()) {
                    Text("Checklist (${subtasks.size} items):", style = MaterialTheme.typography.labelMedium)
                    subtasks.take(5).forEach { st ->
                        Text("• ${st.title}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val attachments = sharedTask.parsedAttachments
                if (attachments.isNotEmpty()) {
                    Text("Attachments (${attachments.size}):", style = MaterialTheme.typography.labelMedium)
                    attachments.forEach { att ->
                        Text("• ${att.name}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "\"Add to My To-Dos\" creates an independent private copy in your account without changing the owner's task or exposing your progress.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onAddToMyTodos,
                    modifier = Modifier.fillMaxWidth().testTag("add_to_my_todos_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add to My To-Dos")
                }
                if (sharedTask.parsedPermission == SharePermission.COLLABORATE) {
                    OutlinedButton(
                        onClick = onJoinCollaboration,
                        modifier = Modifier.fillMaxWidth().testTag("join_collaboration_button")
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Join Collaboration")
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Close")
                }
            }
        }
    )
}
