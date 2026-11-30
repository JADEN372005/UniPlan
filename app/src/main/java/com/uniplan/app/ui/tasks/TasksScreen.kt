package com.uniplan.app.ui.tasks

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniplan.app.data.local.db.ExamEntity
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.TaskType
import com.uniplan.app.domain.usecase.PriorityGroup
import com.uniplan.app.domain.usecase.PriorityMatrix
import com.uniplan.app.ui.components.*
import com.uniplan.app.ui.theme.*
import com.uniplan.app.util.VietnameseText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

// Màu & emoji cho 4 nhóm ưu tiên (ma trận Eisenhower)
private data class GroupStyle(val icon: ImageVector, val color: Color, val hint: String)

private fun styleFor(index: Int): GroupStyle = when (index) {
    0 -> GroupStyle(Icons.Rounded.Whatshot, PastelRose, "Gấp & quan trọng")
    1 -> GroupStyle(Icons.Rounded.EventNote, PastelSky, "Quan trọng, chưa gấp")
    2 -> GroupStyle(Icons.Rounded.Bolt, PastelButter, "Gấp, ít quan trọng")
    else -> GroupStyle(Icons.Rounded.Bedtime, PastelLilac, "Để dành sau")
}


private fun priorityColor(p: Priority) = when (p) {
    Priority.HIGH -> PastelRose
    Priority.MEDIUM -> PastelButter
    Priority.LOW -> PastelMint
}

private fun priorityLabel(p: Priority) = when (p) {
    Priority.HIGH -> "Ưu tiên cao"
    Priority.MEDIUM -> "Trung bình"
    Priority.LOW -> "Thấp"
}

@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    onNavigateToTaskForm: (Long) -> Unit,
    onNavigateToExamForm: (Long) -> Unit,
    onStartFocus: (Long) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val now = remember(state.openTasks, state.doneTasks) { LocalDateTime.now() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            val isExam = state.selectedTab == TaskTab.EXAMS
            ExtendedFloatingActionButton(
                onClick = { if (isExam) onNavigateToExamForm(0L) else onNavigateToTaskForm(0L) },
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
                shape = CircleShape,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(if (isExam) "Lịch thi" else "Thêm việc", style = MaterialTheme.typography.labelLarge) }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TiimoHeader(
                title = "Việc của tôi",
                subtitle = if (state.openTasks.isEmpty()) "Không còn việc nào" else "${state.openTasks.size} việc đang chờ",
                actions = {
                    if (state.selectedTab == TaskTab.TODO) {
                        SoftIconButton(
                            icon = if (state.isPriorityMatrixMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                            contentDescription = "Đổi chế độ xem",
                            onClick = viewModel::toggleMatrixMode
                        )
                    }
                }
            )

            // Tabs dạng viên thuốc
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                item {
                    PillChip(
                        text = "Cần làm · ${state.openTasks.size}",
                        selected = state.selectedTab == TaskTab.TODO,
                        onClick = { viewModel.setTab(TaskTab.TODO) }
                    )
                }
                item {
                    PillChip(
                        text = "Đã xong · ${state.doneTasks.size}",
                        selected = state.selectedTab == TaskTab.DONE,
                        onClick = { viewModel.setTab(TaskTab.DONE) }
                    )
                }
                item {
                    PillChip(
                        text = "Lịch thi · ${state.exams.size}",
                        selected = state.selectedTab == TaskTab.EXAMS,
                        onClick = { viewModel.setTab(TaskTab.EXAMS) }
                    )
                }
            }

            when (state.selectedTab) {
                TaskTab.TODO -> {
                    val matrix = state.priorityMatrix
                    when {
                        state.openTasks.isEmpty() -> FriendlyEmptyState(
                            icon = Icons.Rounded.WbSunny,
                            title = "Thảnh thơi rồi!",
                            message = "Bạn không còn việc nào cần làm. Thêm việc mới khi cần nhé.",
                            actionLabel = "Thêm việc",
                            onAction = { onNavigateToTaskForm(0L) },
                            modifier = Modifier.padding(top = 32.dp)
                        )
                        matrix == null -> TaskFlatList(state.openTasks, now, viewModel, onNavigateToTaskForm, onStartFocus)
                        state.isPriorityMatrixMode -> PriorityMatrixGrid(matrix, onNavigateToTaskForm)
                        else -> GroupedTaskList(matrix, now, viewModel, onNavigateToTaskForm, onStartFocus)
                    }
                }
                TaskTab.DONE -> {
                    if (state.doneTasks.isEmpty()) {
                        FriendlyEmptyState(
                            icon = Icons.Rounded.Eco,
                            title = "Chưa có việc hoàn thành",
                            message = "Tick vào vòng tròn bên cạnh một việc để đánh dấu đã xong.",
                            modifier = Modifier.padding(top = 32.dp)
                        )
                    } else {
                        TaskFlatList(state.doneTasks, now, viewModel, onNavigateToTaskForm, onStartFocus, isDone = true)
                    }
                }
                TaskTab.EXAMS -> ExamList(state.exams, now, onNavigateToExamForm)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────

@Composable
private fun GroupedTaskList(
    matrix: PriorityMatrix,
    now: LocalDateTime,
    viewModel: TasksViewModel,
    onOpen: (Long) -> Unit,
    onFocus: (Long) -> Unit
) {
    val groups = listOf(matrix.doFirst, matrix.plan, matrix.quickAction, matrix.defer)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        groups.forEachIndexed { index, group ->
            if (group.tasks.isNotEmpty()) {
                val style = styleFor(index)
                item(key = "header-$index") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconTile(icon = style.icon, color = style.color, size = 32.dp, corner = 10.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(group.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                style.hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "${group.tasks.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(group.tasks, key = { "task-${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        now = now,
                        isDone = false,
                        onToggle = { viewModel.markTaskDone(task.id) },
                        onOpen = { onOpen(task.id) },
                        onFocus = { onFocus(task.id) },
                        onDelete = { viewModel.deleteTask(task.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskFlatList(
    tasks: List<TaskEntity>,
    now: LocalDateTime,
    viewModel: TasksViewModel,
    onOpen: (Long) -> Unit,
    onFocus: (Long) -> Unit,
    isDone: Boolean = false
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 100.dp)
    ) {
        items(tasks, key = { "task-${it.id}" }) { task ->
            TaskCard(
                task = task,
                now = now,
                isDone = isDone,
                onToggle = {
                    if (isDone) viewModel.reopenTask(task.id) else viewModel.markTaskDone(task.id)
                },
                onOpen = { onOpen(task.id) },
                onFocus = { onFocus(task.id) },
                onDelete = { viewModel.deleteTask(task.id) }
            )
        }
    }
}

@Composable
private fun TaskCard(
    task: TaskEntity,
    now: LocalDateTime,
    isDone: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onFocus: () -> Unit,
    onDelete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var checked by remember(task.id, isDone) { mutableStateOf(isDone) }
    var menuOpen by remember { mutableStateOf(false) }

    val due = task.dueAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    val overdue = !isDone && due != null && due.isBefore(now)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .alpha(if (checked && !isDone) 0.6f else 1f)
            .animateContentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SoftCheck(
            checked = checked,
            onToggle = {
                checked = !checked
                // Chờ hiệu ứng tick xong rồi mới cập nhật (mục sẽ rời danh sách)
                scope.launch {
                    delay(380)
                    onToggle()
                }
            }
        )
        Spacer(Modifier.width(12.dp))
        IconTile(
            icon = AppIcons.taskType(task.taskType),
            color = priorityColor(task.priority),
            size = 44.dp,
            corner = 14.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (due != null) {
                    Text(
                        VietnameseText.relativeDue(due, now),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "  ·  ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    priorityLabel(task.priority),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                task.estimateMin?.let {
                    Text(
                        "  ·  ${it}p",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (!isDone) {
            Surface(
                onClick = onFocus,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Tập trung", modifier = Modifier.size(20.dp))
                }
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "Tuỳ chọn",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = RoundedCornerShape(16.dp)
            ) {
                DropdownMenuItem(
                    text = { Text("Sửa") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = { menuOpen = false; onOpen() }
                )
                DropdownMenuItem(
                    text = { Text("Xoá", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun PriorityMatrixGrid(
    matrix: PriorityMatrix,
    onOpen: (Long) -> Unit
) {
    val groups = listOf(matrix.doFirst, matrix.plan, matrix.quickAction, matrix.defer)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MatrixCell(groups[0], styleFor(0), onOpen, Modifier.weight(1f))
                MatrixCell(groups[1], styleFor(1), onOpen, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MatrixCell(groups[2], styleFor(2), onOpen, Modifier.weight(1f))
                MatrixCell(groups[3], styleFor(3), onOpen, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MatrixCell(
    group: PriorityGroup,
    style: GroupStyle,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 200.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(style.color)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(style.icon, contentDescription = null, tint = OnPastel, modifier = Modifier.size(22.dp))
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text("${group.tasks.size}", style = MaterialTheme.typography.labelLarge, color = OnPastel)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(group.title, style = MaterialTheme.typography.titleMedium, color = OnPastel)
        Text(style.hint, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.7f))
        Spacer(Modifier.height(10.dp))
        if (group.tasks.isEmpty()) {
            Text("Trống", style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.5f))
        }
        group.tasks.take(5).forEach { task ->
            Text(
                "• ${task.title}",
                style = MaterialTheme.typography.bodyMedium,
                color = OnPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpen(task.id) }
                    .padding(vertical = 4.dp)
            )
        }
        if (group.tasks.size > 5) {
            Text(
                "+${group.tasks.size - 5} việc khác",
                style = MaterialTheme.typography.labelMedium,
                color = OnPastel.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun ExamList(
    exams: List<ExamEntity>,
    now: LocalDateTime,
    onOpen: (Long) -> Unit
) {
    if (exams.isEmpty()) {
        FriendlyEmptyState(
            icon = Icons.Rounded.Quiz,
            title = "Chưa có lịch thi",
            message = "Thêm lịch thi để UniPlan nhắc bạn ôn tập kịp thời.",
            actionLabel = "Thêm lịch thi",
            onAction = { onOpen(0L) },
            modifier = Modifier.padding(top = 32.dp)
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 100.dp)
    ) {
        items(exams, key = { "exam-${it.id}" }) { exam ->
            val start = runCatching { LocalDateTime.parse(exam.startAt) }.getOrNull()
            val past = start != null && start.isBefore(now)
            val daysLeft = start?.let { ChronoUnit.DAYS.between(now.toLocalDate(), it.toLocalDate()) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .alpha(if (past) 0.5f else 1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onOpen(exam.id) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Khối ngày
                Column(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(PastelRose),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        start?.dayOfMonth?.toString() ?: "--",
                        style = MaterialTheme.typography.titleLarge,
                        color = OnPastel
                    )
                    Text(
                        start?.let { "Th ${it.monthValue}" } ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnPastel.copy(alpha = 0.7f)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(exam.examType, style = MaterialTheme.typography.titleSmall)
                    Text(
                        buildString {
                            start?.let { append(VietnameseText.time(it.toLocalTime())).append(" · ") }
                            append("${exam.durationMin} phút")
                            if (!exam.room.isNullOrBlank()) append(" · Phòng ${exam.room}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (daysLeft != null && !past) {
                    val label = when (daysLeft) {
                        0L -> "Hôm nay"
                        1L -> "Ngày mai"
                        else -> "còn $daysLeft ngày"
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (daysLeft <= 3) PastelPeach else PastelSky)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = OnPastel)
                    }
                }
            }
        }
    }
}
