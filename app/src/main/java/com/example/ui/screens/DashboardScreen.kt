package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FocusTask
import com.example.data.TaskStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FocusTaskCard
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.formatShortDate
import com.example.ui.components.parseColorSafe
import com.example.ui.components.subjectIconForKey
import com.example.ui.theme.StatusCompletedColor
import com.example.ui.theme.StatusOverdueColor
import com.example.viewmodel.DailyCompletionPoint
import com.example.viewmodel.ProductivityAnalytics
import com.example.viewmodel.SubjectProgressSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val MotivationalMessages = listOf(
    "Small consistent steps compound into remarkable results.",
    "Focus on the next milestone — momentum follows action.",
    "Plan smarter today so your future self moves with ease.",
    "Every completed task builds unstoppable academic confidence.",
    "Clarity beats intensity. One focused sprint at a time."
)

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    tasksState: UiState<List<FocusTask>>,
    subjectSummaries: List<SubjectProgressSummary>,
    analytics: ProductivityAnalytics,
    onQuickAddTask: () -> Unit,
    onOpenTask: (FocusTask) -> Unit,
    onToggleComplete: (FocusTask) -> Unit,
    onToggleSubtask: (FocusTask, String) -> Unit,
    onShareTask: (FocusTask) -> Unit,
    onCollaborateTask: (FocusTask) -> Unit,
    onOpenSubject: (String) -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToAnalytics: () -> Unit
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val todayDateString = remember {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
    }
    val dailyQuote = remember {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        MotivationalMessages[dayOfYear % MotivationalMessages.size]
    }
    val firstName = profile?.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "there"
    val dailyGoal = (profile?.dailyGoal ?: 5L).coerceAtLeast(1L)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Greeting & Daily Progress Ring Card
        item {
            val heroGradient = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                )
            )
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroGradient)
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = todayDateString,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$greeting, $firstName",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = dailyQuote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onQuickAddTask,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("dashboard_quick_add_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Quick Add Task")
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        val dailyProgress = (analytics.todayCompleted.toFloat() / dailyGoal.toFloat()).coerceIn(0f, 1f)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedProgressRing(
                                progress = dailyProgress,
                                size = 88.dp,
                                strokeWidth = 9.dp,
                                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                indicatorColor = MaterialTheme.colorScheme.primary
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${analytics.overallPercent}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "done",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${analytics.todayCompleted}/$dailyGoal today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. Key KPI Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardStatTile(
                    label = "Completed",
                    value = "${analytics.completedTasks}",
                    accent = StatusCompletedColor,
                    modifier = Modifier.weight(1f)
                )
                DashboardStatTile(
                    label = "Pending",
                    value = "${analytics.pendingTasks}",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                DashboardStatTile(
                    label = "Overdue",
                    value = "${analytics.overdueTasks}",
                    accent = if (analytics.overdueTasks > 0) StatusOverdueColor else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Weekly Productivity Mini-Chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Weekly Productivity", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = onNavigateToAnalytics) {
                            Text("Full Analytics")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    WeeklyBarChart(points = analytics.last7Days)
                }
            }
        }

        // 4. Subject-Wise Progress Strip
        if (subjectSummaries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Subject Progress", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(subjectSummaries, key = { it.subject.id }) { summary ->
                            val color = parseColorSafe(summary.subject.colorHex, MaterialTheme.colorScheme.primary)
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(176.dp)
                                    .clickable { onOpenSubject(summary.subject.id) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(color.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = subjectIconForKey(summary.subject.iconKey),
                                                contentDescription = null,
                                                tint = color,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${summary.percentage}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = color
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = summary.subject.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${summary.completedTasks}/${summary.totalTasks} tasks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { summary.progress },
                                        color = color,
                                        trackColor = color.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Tasks Sections (Loading / Error / Overdue / Today / Upcoming / Recent)
        when (tasksState) {
            is UiState.Loading -> {
                items(3) { ShimmerSkeletonCard() }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.WarningAmber,
                        title = "Sync issue",
                        subtitle = tasksState.message
                    )
                }
            }
            is UiState.Success -> {
                val tasks = tasksState.data
                val now = System.currentTimeMillis()
                val overdue = tasks.filter { it.checkOverdue(now) }
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val startToday = cal.timeInMillis
                val endToday = startToday + 24L * 60L * 60L * 1000L - 1L
                val todayTasks = tasks.filter { it.dueAtMillis in startToday..endToday && it.parsedStatus != TaskStatus.COMPLETED }
                val upcoming = tasks
                    .filter { it.parsedStatus != TaskStatus.COMPLETED && it.dueAtMillis > endToday }
                    .sortedBy { it.dueAtMillis }
                    .take(5)
                val recentlyUpdated = tasks.take(4)

                if (tasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Your FocusFlow workspace is ready",
                            subtitle = "Create your first task or set up your study subjects to unlock live progress rings and deadline tracking.",
                            actionLabel = "Create First Task",
                            onAction = onQuickAddTask
                        )
                    }
                } else {
                    if (overdue.isNotEmpty()) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusOverdueColor, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Overdue (${overdue.size})", style = MaterialTheme.typography.titleLarge, color = StatusOverdueColor)
                            }
                        }
                        items(overdue.take(4), key = { "ov_${it.id}" }) { task ->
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

                    if (todayTasks.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Today's Focus (${todayTasks.size})", style = MaterialTheme.typography.titleLarge)
                                TextButton(onClick = onNavigateToTasks) { Text("View All") }
                            }
                        }
                        items(todayTasks, key = { "td_${it.id}" }) { task ->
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

                    if (upcoming.isNotEmpty()) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upcoming Deadlines", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        items(upcoming, key = { "up_${it.id}" }) { task ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTask(task) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(parseColorSafe(task.subjectColorHex, MaterialTheme.colorScheme.primary))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (!task.subjectName.isNullOrBlank()) {
                                            Text(task.subjectName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text(
                                        text = formatShortDate(task.dueAtMillis),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Recently Updated", style = MaterialTheme.typography.titleLarge)
                            }
                            TextButton(onClick = onNavigateToTasks) { Text("All Tasks") }
                        }
                    }
                    items(recentlyUpdated, key = { "rec_${it.id}" }) { task ->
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
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun DashboardStatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklyBarChart(
    points: List<DailyCompletionPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { it.completedCount } ?: 1).coerceAtLeast(1)
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slotWidth = size.width / points.size
            val barWidth = (slotWidth * 0.44f).coerceAtMost(36.dp.toPx())
            val maxBarHeight = size.height - 8.dp.toPx()

            points.forEachIndexed { idx, pt ->
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 4.dp.toPx()),
                    size = Size(barWidth, maxBarHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                val barHeight = if (pt.completedCount == 0) {
                    6.dp.toPx()
                } else {
                    ((pt.completedCount.toFloat() / maxVal.toFloat()) * maxBarHeight).coerceAtLeast(12.dp.toPx())
                }
                drawRoundRect(
                    color = if (pt.isToday) primaryColor else secondaryColor,
                    topLeft = Offset(left, size.height - 4.dp.toPx() - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { pt ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${pt.completedCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pt.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (pt.isToday) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(
                        text = pt.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pt.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
