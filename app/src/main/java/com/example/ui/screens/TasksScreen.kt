package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.FocusTask
import com.example.data.Priority
import com.example.data.TaskStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusTaskCard
import com.example.ui.components.ShimmerSkeletonCard
import java.util.Calendar

private enum class TaskFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    TODAY("Today"),
    OVERDUE("Overdue"),
    COMPLETED("Completed"),
    COPIED("From Links")
}

private enum class TaskSort(val label: String) {
    DUE_DATE("Due Date"),
    PRIORITY("Priority"),
    UPDATED("Recently Updated"),
    TITLE("Title A–Z")
}

@Composable
fun TasksScreen(
    tasksState: UiState<List<FocusTask>>,
    onCreateTask: () -> Unit,
    onOpenTask: (FocusTask) -> Unit,
    onToggleComplete: (FocusTask) -> Unit,
    onToggleSubtask: (FocusTask, String) -> Unit,
    onShareTask: (FocusTask) -> Unit,
    onCollaborateTask: (FocusTask) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(TaskFilter.ALL) }
    var selectedPriority by remember { mutableStateOf<Priority?>(null) }
    var selectedSort by remember { mutableStateOf(TaskSort.DUE_DATE) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search & Sort Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tasks, subjects, labels...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tasks_search_input")
            )

            Box {
                IconButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.testTag("tasks_sort_button")
                ) {
                    Icon(Icons.Rounded.Sort, contentDescription = "Sort tasks")
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    TaskSort.entries.forEach { sort ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (sort == selectedSort) "✓ ${sort.label}" else sort.label,
                                    color = if (sort == selectedSort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                selectedSort = sort
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TaskFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) }
                )
            }
            Spacer(Modifier.width(4.dp))
            Priority.entries.forEach { prio ->
                FilterChip(
                    selected = selectedPriority == prio,
                    onClick = { selectedPriority = if (selectedPriority == prio) null else prio },
                    label = { Text(prio.label) }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (tasksState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(4) { ShimmerSkeletonCard() }
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.WarningAmber,
                        title = "Could not load tasks",
                        subtitle = tasksState.message
                    )
                }
            }
            is UiState.Success -> {
                val filteredTasks = remember(tasksState.data, searchQuery, selectedFilter, selectedPriority, selectedSort) {
                    val now = System.currentTimeMillis()
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }
                    val startToday = cal.timeInMillis
                    val endToday = startToday + 24L * 60L * 60L * 1000L - 1L
                    val q = searchQuery.trim().lowercase()

                    tasksState.data
                        .filter { task ->
                            val matchesFilter = when (selectedFilter) {
                                TaskFilter.ALL -> true
                                TaskFilter.ACTIVE -> task.parsedStatus != TaskStatus.COMPLETED
                                TaskFilter.TODAY -> task.dueAtMillis in startToday..endToday
                                TaskFilter.OVERDUE -> task.checkOverdue(now)
                                TaskFilter.COMPLETED -> task.parsedStatus == TaskStatus.COMPLETED
                                TaskFilter.COPIED -> !task.originTaskId.isNullOrBlank()
                            }
                            val matchesPriority = selectedPriority == null || task.parsedPriority == selectedPriority
                            val matchesQuery = q.isEmpty() ||
                                task.title.lowercase().contains(q) ||
                                task.description.lowercase().contains(q) ||
                                (task.subjectName?.lowercase()?.contains(q) == true) ||
                                task.category.lowercase().contains(q) ||
                                task.labels.any { it.lowercase().contains(q) }
                            matchesFilter && matchesPriority && matchesQuery
                        }
                        .let { list ->
                            when (selectedSort) {
                                TaskSort.DUE_DATE -> list.sortedWith(
                                    compareBy<FocusTask> { it.parsedStatus == TaskStatus.COMPLETED }
                                        .thenBy { if (it.dueAtMillis == 0L) Long.MAX_VALUE else it.dueAtMillis }
                                )
                                TaskSort.PRIORITY -> list.sortedWith(
                                    compareBy<FocusTask> { it.parsedStatus == TaskStatus.COMPLETED }
                                        .thenByDescending { it.parsedPriority.sortWeight }
                                )
                                TaskSort.UPDATED -> list.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                                TaskSort.TITLE -> list.sortedBy { it.title.lowercase() }
                            }
                        }
                }

                if (filteredTasks.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircleOutline,
                            title = if (tasksState.data.isEmpty()) "No tasks yet" else "No matching tasks",
                            subtitle = if (tasksState.data.isEmpty()) {
                                "Tap the button below to add your first task with deadlines, subtasks, and priority."
                            } else {
                                "Try clearing your search or switching filters."
                            },
                            actionLabel = if (tasksState.data.isEmpty()) "Add Task" else null,
                            onAction = if (tasksState.data.isEmpty()) onCreateTask else null
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "${filteredTasks.size} task${if (filteredTasks.size == 1) "" else "s"} • Sorted by ${selectedSort.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(filteredTasks, key = { it.id }) { task ->
                            FocusTaskCard(
                                task = task,
                                onToggleComplete = { onToggleComplete(task) },
                                onClick = { onOpenTask(task) },
                                onShare = { onShareTask(task) },
                                onCollaborate = { onCollaborateTask(task) },
                                onToggleSubtask = { stId -> onToggleSubtask(task, stId) }
                            )
                        }
                        item { Spacer(Modifier.height(76.dp)) }
                    }
                }
            }
        }
    }
}
