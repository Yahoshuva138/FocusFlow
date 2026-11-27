package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategoryType
import com.example.data.FocusTask
import com.example.data.Subject
import com.example.data.TaskStatus
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusTaskCard
import com.example.ui.components.parseColorSafe
import com.example.ui.components.subjectIconForKey
import com.example.ui.theme.StatusOverdueColor
import com.example.viewmodel.SubjectProgressSummary

private data class StarterSubjectTemplate(
    val name: String,
    val description: String,
    val type: CategoryType,
    val colorHex: String,
    val iconKey: String
)

private val StarterTemplates = listOf(
    StarterSubjectTemplate("C Programming", "Arrays, strings, pointers, functions & lab work", CategoryType.ACADEMIC, "#5B4CE6", "code"),
    StarterSubjectTemplate("Data Structures", "Trees, graphs, stacks, queues & algorithms", CategoryType.ACADEMIC, "#0EA5E9", "code"),
    StarterSubjectTemplate("Mathematics", "Calculus, linear algebra & discrete math sets", CategoryType.ACADEMIC, "#8B5CF6", "calculate"),
    StarterSubjectTemplate("Computer Networks", "TCP/IP, routing protocols & socket labs", CategoryType.ACADEMIC, "#10B981", "lan"),
    StarterSubjectTemplate("English", "Essays, presentations & reading milestones", CategoryType.ACADEMIC, "#EC4899", "translate"),
    StarterSubjectTemplate("Career Prep", "Resume, coding practice & interview prep", CategoryType.CAREER, "#F59E0B", "work"),
    StarterSubjectTemplate("Personal Growth", "Daily habits, books & wellness routines", CategoryType.PERSONAL, "#14B8A6", "self_improvement")
)

@Composable
fun StudyPlannerScreen(
    subjectSummaries: List<SubjectProgressSummary>,
    allTasks: List<FocusTask>,
    selectedSubjectId: String?,
    onSelectSubject: (String?) -> Unit,
    onCreateSubject: () -> Unit,
    onQuickCreateTemplate: (String, String, CategoryType, String, String) -> Unit,
    onEditSubject: (Subject) -> Unit,
    onAddTaskForSubject: (String) -> Unit,
    onOpenTask: (FocusTask) -> Unit,
    onToggleComplete: (FocusTask) -> Unit,
    onToggleSubtask: (FocusTask, String) -> Unit,
    onShareTask: (FocusTask) -> Unit,
    onCollaborateTask: (FocusTask) -> Unit
) {
    val activeSummary = subjectSummaries.firstOrNull { it.subject.id == selectedSubjectId }
    if (activeSummary != null) {
        BackHandler { onSelectSubject(null) }
        SubjectDetailContent(
            summary = activeSummary,
            tasks = allTasks.filter {
                it.subjectId == activeSummary.subject.id ||
                    (it.subjectId.isNullOrBlank() && it.subjectName == activeSummary.subject.name)
            }.sortedWith(
                compareBy<FocusTask> { it.parsedStatus == TaskStatus.COMPLETED }
                    .thenBy { if (it.dueAtMillis == 0L) Long.MAX_VALUE else it.dueAtMillis }
            ),
            onBack = { onSelectSubject(null) },
            onEditSubject = { onEditSubject(activeSummary.subject) },
            onAddAssignment = { onAddTaskForSubject(activeSummary.subject.id) },
            onOpenTask = onOpenTask,
            onToggleComplete = onToggleComplete,
            onToggleSubtask = onToggleSubtask,
            onShareTask = onShareTask,
            onCollaborateTask = onCollaborateTask
        )
        return
    }

    var filterType by remember { mutableStateOf<CategoryType?>(null) }
    val filtered = remember(subjectSummaries, filterType) {
        if (filterType == null) subjectSummaries else subjectSummaries.filter { it.subject.parsedCategoryType == filterType }
    }
    val existingNames = remember(subjectSummaries) { subjectSummaries.map { it.subject.name.lowercase() }.toSet() }
    val availableTemplates = remember(existingNames) {
        StarterTemplates.filter { it.name.lowercase() !in existingNames }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Study Planner & Subjects", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Organize academic courses, projects & personal areas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onCreateSubject,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_subject_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Subject")
                }
            }
        }

        // Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterType == null,
                    onClick = { filterType = null },
                    label = { Text("All (${subjectSummaries.size})") }
                )
                CategoryType.entries.forEach { cat ->
                    FilterChip(
                        selected = filterType == cat,
                        onClick = { filterType = if (filterType == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        // One-Tap Quick-Add Subject Templates (only adds on user tap — never fake preloaded data!)
        if (availableTemplates.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quick-add a subject to your workspace",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableTemplates.forEach { tpl ->
                            AssistChip(
                                onClick = {
                                    onQuickCreateTemplate(tpl.name, tpl.description, tpl.type, tpl.colorHex, tpl.iconKey)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = subjectIconForKey(tpl.iconKey),
                                        contentDescription = null,
                                        tint = parseColorSafe(tpl.colorHex),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("+ ${tpl.name}") }
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.School,
                    title = "No subjects created yet",
                    subtitle = "Create subjects like C Programming, Data Structures, Mathematics, or Personal Development to organize assignments and track subject-wise progress.",
                    actionLabel = "Create Subject",
                    onAction = onCreateSubject
                )
            }
        } else {
            items(filtered, key = { it.subject.id }) { summary ->
                val accent = parseColorSafe(summary.subject.colorHex, MaterialTheme.colorScheme.primary)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSubject(summary.subject.id) }
                        .testTag("subject_card_${summary.subject.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = subjectIconForKey(summary.subject.iconKey),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = summary.subject.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accent.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = summary.subject.parsedCategoryType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (summary.subject.description.isNotBlank()) {
                                    Text(
                                        text = summary.subject.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onEditSubject(summary.subject) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit subject", modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${summary.completedTasks}/${summary.totalTasks} completed • ${summary.upcomingCount} upcoming",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${summary.percentage}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (summary.overdueCount > 0) {
                            Text(
                                text = "${summary.overdueCount} overdue assignment${if (summary.overdueCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusOverdueColor
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { summary.progress },
                            color = accent,
                            trackColor = accent.copy(alpha = 0.15f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun SubjectDetailContent(
    summary: SubjectProgressSummary,
    tasks: List<FocusTask>,
    onBack: () -> Unit,
    onEditSubject: () -> Unit,
    onAddAssignment: () -> Unit,
    onOpenTask: (FocusTask) -> Unit,
    onToggleComplete: (FocusTask) -> Unit,
    onToggleSubtask: (FocusTask, String) -> Unit,
    onShareTask: (FocusTask) -> Unit,
    onCollaborateTask: (FocusTask) -> Unit
) {
    val accent = parseColorSafe(summary.subject.colorHex, MaterialTheme.colorScheme.primary)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to subjects")
                }
                Text(summary.subject.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onEditSubject) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit subject")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f)),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(summary.subject.parsedCategoryType.label, style = MaterialTheme.typography.labelMedium, color = accent)
                        Spacer(Modifier.height(4.dp))
                        if (summary.subject.description.isNotBlank()) {
                            Text(summary.subject.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            "${summary.completedTasks} of ${summary.totalTasks} assignments completed",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onAddAssignment,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("add_subject_assignment_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Assignment")
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    AnimatedProgressRing(
                        progress = summary.progress,
                        size = 74.dp,
                        strokeWidth = 8.dp,
                        indicatorColor = accent,
                        trackColor = MaterialTheme.colorScheme.surface
                    ) {
                        Text("${summary.percentage}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = subjectIconForKey(summary.subject.iconKey),
                    title = "No assignments in ${summary.subject.name}",
                    subtitle = "Add assignments with deadlines (e.g., Arrays, Strings, Pointers) to track progress here.",
                    actionLabel = "Add Assignment",
                    onAction = onAddAssignment
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                FocusTaskCard(
                    task = task,
                    onToggleComplete = { onToggleComplete(task) },
                    onClick = { onOpenTask(task) },
                    onShare = { onShareTask(task) },
                    onCollaborate = { onCollaborateTask(task) },
                    onToggleSubtask = { stId -> onToggleSubtask(task, stId) }
                )
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}
