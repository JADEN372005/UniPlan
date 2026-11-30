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
internal data class GroupStyle(val icon: ImageVector, val color: Color, val hint: String)

internal fun styleFor(index: Int): GroupStyle = when (index) {
    0 -> GroupStyle(Icons.Rounded.Whatshot, PastelRose, "Gấp & quan trọng")
    1 -> GroupStyle(Icons.Rounded.EventNote, PastelSky, "Quan trọng, chưa gấp")
    2 -> GroupStyle(Icons.Rounded.Bolt, PastelButter, "Gấp, ít quan trọng")
    else -> GroupStyle(Icons.Rounded.Bedtime, PastelLilac, "Để dành sau")
}

internal fun priorityColor(p: Priority) = when (p) {
    Priority.HIGH -> PastelRose
    Priority.MEDIUM -> PastelButter
    Priority.LOW -> PastelMint
}

internal fun priorityLabel(p: Priority) = when (p) {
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
