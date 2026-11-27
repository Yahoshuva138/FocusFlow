package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.FocusTask
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusTaskCard
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.StatusOverdueColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class CalendarViewMode(val label: String) {
    MONTHLY("Month"),
    WEEKLY("Week"),
    DAILY("Day")
}

private fun dayKey(millis: Long): String {
    if (millis <= 0L) return ""
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}-${cal.get(Calendar.DAY_OF_MONTH)}"
}

private fun startOfDayMillis(year: Int, month: Int, day: Int): Long {
    return Calendar.getInstance().apply {
        set(year, month, day, 18, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@Composable
fun CalendarScreen(
    tasks: List<FocusTask>,
    onCreateTaskForDate: (Long) -> Unit,
    onOpenTask: (FocusTask) -> Unit,
    onToggleComplete: (FocusTask) -> Unit,
    onToggleSubtask: (FocusTask, String) -> Unit,
    onShareTask: (FocusTask) -> Unit,
    onCollaborateTask: (FocusTask) -> Unit
) {
    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTHLY) }
    var selectedDateMillis by remember {
        mutableLongStateOf(
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 18); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
    }

    val selectedCal = remember(selectedDateMillis) {
        Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    }
    val todayKey = remember { dayKey(System.currentTimeMillis()) }
    val selectedKey = remember(selectedDateMillis) { dayKey(selectedDateMillis) }

    val tasksByDay = remember(tasks) {
        tasks.filter { it.dueAtMillis > 0L }.groupBy { dayKey(it.dueAtMillis) }
    }
    val selectedDayTasks = remember(tasksByDay, selectedKey) {
        tasksByDay[selectedKey].orEmpty().sortedBy { it.dueAtMillis }
    }
    val overdueTasks = remember(tasks) {
        val now = System.currentTimeMillis()
        tasks.filter { it.checkOverdue(now) }.sortedBy { it.dueAtMillis }
    }

    val monthHeader = remember(selectedDateMillis) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(selectedDateMillis))
    }
    val selectedDayHeader = remember(selectedDateMillis) {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(selectedDateMillis))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // View Switcher & Navigation
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CalendarViewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = viewMode == mode,
                            onClick = { viewMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val next = Calendar.getInstance().apply {
                            timeInMillis = selectedDateMillis
                            when (viewMode) {
                                CalendarViewMode.MONTHLY -> add(Calendar.MONTH, -1)
                                CalendarViewMode.WEEKLY -> add(Calendar.WEEK_OF_YEAR, -1)
                                CalendarViewMode.DAILY -> add(Calendar.DAY_OF_YEAR, -1)
                            }
                        }
                        selectedDateMillis = next.timeInMillis
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    IconButton(onClick = {
                        val next = Calendar.getInstance().apply {
                            timeInMillis = selectedDateMillis
                            when (viewMode) {
                                CalendarViewMode.MONTHLY -> add(Calendar.MONTH, 1)
                                CalendarViewMode.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                                CalendarViewMode.DAILY -> add(Calendar.DAY_OF_YEAR, 1)
                            }
                        }
                        selectedDateMillis = next.timeInMillis
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                    }
                }
            }
        }

        // Calendar Grid Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (viewMode == CalendarViewMode.DAILY) selectedDayHeader else monthHeader,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    if (viewMode != CalendarViewMode.DAILY) {
                        // Weekday headers
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    when (viewMode) {
                        CalendarViewMode.MONTHLY -> {
                            val year = selectedCal.get(Calendar.YEAR)
                            val month = selectedCal.get(Calendar.MONTH)
                            val firstOfMonth = Calendar.getInstance().apply { set(year, month, 1) }
                            val startOffset = firstOfMonth.get(Calendar.DAY_OF_WEEK) - 1
                            val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
                            val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (row in 0 until totalCells / 7) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        for (col in 0 until 7) {
                                            val dayNum = row * 7 + col - startOffset + 1
                                            if (dayNum in 1..daysInMonth) {
                                                val cellMillis = startOfDayMillis(year, month, dayNum)
                                                val k = dayKey(cellMillis)
                                                val dayTasks = tasksByDay[k].orEmpty()
                                                CalendarDayCell(
                                                    dayNumber = dayNum,
                                                    isSelected = k == selectedKey,
                                                    isToday = k == todayKey,
                                                    dotColors = dayTasks.take(3).map {
                                                        parseColorSafe(it.subjectColorHex, MaterialTheme.colorScheme.primary)
                                                    },
                                                    onClick = { selectedDateMillis = cellMillis },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        CalendarViewMode.WEEKLY -> {
                            val weekStart = Calendar.getInstance().apply {
                                timeInMillis = selectedDateMillis
                                set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (offset in 0 until 7) {
                                    val c = Calendar.getInstance().apply {
                                        timeInMillis = weekStart.timeInMillis
                                        add(Calendar.DAY_OF_YEAR, offset)
                                    }
                                    val cellMillis = startOfDayMillis(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                                    val k = dayKey(cellMillis)
                                    val dayTasks = tasksByDay[k].orEmpty()
                                    CalendarDayCell(
                                        dayNumber = c.get(Calendar.DAY_OF_MONTH),
                                        isSelected = k == selectedKey,
                                        isToday = k == todayKey,
                                        dotColors = dayTasks.take(3).map {
                                            parseColorSafe(it.subjectColorHex, MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = { selectedDateMillis = cellMillis },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        CalendarViewMode.DAILY -> {
                            Text(
                                text = "${selectedDayTasks.size} task${if (selectedDayTasks.size == 1) "" else "s"} scheduled for this date",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Selected Date Header + Create Directly on Selected Date
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(selectedDayHeader, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${selectedDayTasks.size} due",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { onCreateTaskForDate(selectedDateMillis) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("calendar_add_task_for_date")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add on Date")
                }
            }
        }

        if (selectedDayTasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No deadlines on $selectedDayHeader",
                    subtitle = "Tap \"Add on Date\" to schedule an assignment or task directly on this day."
                )
            }
        } else {
            items(selectedDayTasks, key = { "cal_${it.id}" }) { task ->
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

        if (overdueTasks.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusOverdueColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Overdue Assignments (${overdueTasks.size})", style = MaterialTheme.typography.titleLarge, color = StatusOverdueColor)
                }
            }
            items(overdueTasks, key = { "cal_ov_${it.id}" }) { task ->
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

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    dotColors: List<androidx.compose.ui.graphics.Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer
        else -> androidx.compose.ui.graphics.Color.Transparent
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$dayNumber",
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
            )
            if (dotColors.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    dotColors.forEach { dot ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else dot)
                        )
                    }
                }
            }
        }
    }
}
