package com.uniplan.app.ui.today

import com.uniplan.app.ui.components.AskNotificationPermissionOnce
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.data.local.db.WeeklyGoalEntity
import com.uniplan.app.domain.model.GoalType
import com.uniplan.app.domain.model.MoodLevel
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.ui.components.*
import com.uniplan.app.ui.theme.*
import com.uniplan.app.util.VietnameseText
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onNavigateToSchedule: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToCoinJar: () -> Unit,
    onNavigateToClassForm: (Long) -> Unit,
    onNavigateToTaskForm: (Long) -> Unit,
    onNavigateToExamForm: (Long) -> Unit,
    onNavigateToTimeBlockForm: (Long) -> Unit,
    onNavigateToCreateSemester: () -> Unit,
    onNavigateToSearch: () -> Unit = {},
    onNavigateToNoteForm: (Long) -> Unit = {},
    onNavigateToMoodHistory: () -> Unit = {},
    onStartFocus: (Long) -> Unit = {},
    onOpenAssistant: () -> Unit = {},
    onOpenAssistantVoice: () -> Unit = {},
    onOpenAcademic: () -> Unit = {},
    onOpenStudyPlan: () -> Unit = {},
    onOpenGroup: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val planNote by viewModel.planNote.collectAsState()
    AskNotificationPermissionOnce()
    var showAddSheet by remember { mutableStateOf(false) }
    var showGoalsSheet by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }

    val isToday = state.selectedDate == state.todayDate
    val nowTime = state.now.toLocalTime()

    val openItem: (DayAgendaItem) -> Unit = { item ->
        when (item.kind) {
            AgendaKind.CLASS -> onNavigateToClassForm(item.id)
            AgendaKind.BLOCK -> onNavigateToTimeBlockForm(item.id)
            AgendaKind.EXAM -> onNavigateToExamForm(item.id)
            AgendaKind.TASK -> onNavigateToTaskForm(item.id)
        }
    }

    if (showGoalDialog) {
        AddWeeklyGoalDialog(
            onDismiss = { showGoalDialog = false },
            onAdd = { title, type, target ->
                viewModel.addWeeklyGoal(title, type, target)
                showGoalDialog = false
            }
        )
    }

    if (showGoalsSheet) {
        GoalsSheet(
            goals = state.weeklyGoals,
            onDismiss = { showGoalsSheet = false },
            onIncrement = { viewModel.incrementGoal(it) },
            onAdd = { showGoalDialog = true }
        )
    }

    if (showAddSheet) {
        QuickAddSheet(
            onDismiss = { showAddSheet = false },
            onAddClass = { showAddSheet = false; onNavigateToClassForm(0L) },
            onAddBlock = { showAddSheet = false; onNavigateToTimeBlockForm(0L) },
            onAddTask = { showAddSheet = false; onNavigateToTaskForm(0L) },
            onAddExam = { showAddSheet = false; onNavigateToExamForm(0L) },
            onAddNote = { showAddSheet = false; onNavigateToNoteForm(0L) },
            onAskAi = { showAddSheet = false; onOpenAssistant() }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
                shape = CircleShape
            ) { Icon(Icons.Rounded.Add, contentDescription = "Thêm") }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                TiimoHeader(
                    title = greeting(state.now),
                    subtitle = VietnameseText.fullDate(state.selectedDate),
                    actions = {
                        SoftIconButton(Icons.Rounded.Search, "Tìm kiếm", onNavigateToSearch)
                    }
                )
            }

            item { AssistantBar(onClick = onOpenAssistant, onVoice = onOpenAssistantVoice) }

            item {
                DayStrip(
                    selected = state.selectedDate,
                    today = state.todayDate,
                    onSelect = viewModel::selectDate,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        state.weekLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isToday) {
                        PillChip(
                            text = "Về hôm nay",
                            selected = false,
                            onClick = viewModel::goToToday,
                            leadingIcon = Icons.AutoMirrored.Rounded.Undo
                        )
                    }
                }
            }

            if (state.currentSemester == null && !state.isLoading) {
                item {
                    SoftBanner(
                        icon = Icons.Rounded.Backpack,
                        title = "Thiết lập học kỳ",
                        message = "Tạo học kỳ để lịch học hiện trên timeline.",
                        color = PastelLilac,
                        actionLabel = "Tạo",
                        onAction = onNavigateToCreateSemester
                    )
                }
            }

            if (isToday) {
                item {
                    MoodCheckIn(
                        selected = state.selectedMood,
                        onSelect = viewModel::selectMood,
                        onHistory = onNavigateToMoodHistory
                    )
                }
            }

            if (state.showBurnoutWarning && isToday) {
                item {
                    SoftBanner(
                        icon = Icons.Rounded.Spa,
                        title = "Nhẹ nhàng thôi nhé",
                        message = "3 ngày liền bạn thấy mệt. Hôm nay hãy bớt việc và nghỉ ngơi nhiều hơn.",
                        color = PastelPeach
                    )
                }
            }

            if (isToday) {
                planNote?.let { note ->
                    item {
                        SoftBanner(
                            icon = Icons.Rounded.AutoFixHigh,
                            title = "Kế hoạch ôn thi",
                            message = note,
                            color = PastelLilac,
                            actionLabel = "Xem",
                            onAction = { viewModel.dismissPlanNote(); onOpenStudyPlan() }
                        )
                    }
                }
                item {
                    NowCard(
                        agenda = state.agenda,
                        now = nowTime,
                        onOpen = openItem,
                        onStartFocus = { onStartFocus(0L) }
                    )
                }
                item { FocusEntryCard(onClick = { onStartFocus(0L) }) }
            }

            item {
                SectionTitle(
                    title = "Lịch trình",
                    actionLabel = "Xem lịch",
                    onAction = onNavigateToSchedule,
                    modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
                )
            }

            if (state.agenda.isEmpty()) {
                item {
                    FriendlyEmptyState(
                        icon = Icons.Rounded.WbSunny,
                        title = "Ngày thảnh thơi",
                        message = "Chưa có gì trong lịch. Thêm một khối thời gian hoặc nhờ trợ lý gợi ý lịch học.",
                        actionLabel = "Nhờ trợ lý gợi ý",
                        onAction = onOpenAssistant
                    )
                }
            } else {
                val rows = buildTimelineRows(state.agenda, if (isToday) nowTime else null)
                items(rows, key = { it.key }) { row ->
                    when (row) {
                        is TimelineRow.NowMarker -> NowMarkerRow(row.time)
                        is TimelineRow.Entry -> TimelineEntryRow(
                            item = row.item,
                            now = if (isToday) nowTime else null,
                            isPastDay = state.selectedDate.isBefore(state.todayDate),
                            isLast = row.isLast,
                            onClick = { openItem(row.item) },
                            onToggleTask = { viewModel.toggleTask(row.item.id, row.item.isDone) }
                        )
                    }
                }
            }

            item {
                SectionTitle(
                    title = "Việc cần làm",
                    actionLabel = "Tất cả",
                    onAction = onNavigateToTasks,
                    modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 24.dp, bottom = 8.dp)
                )
            }
            if (state.upcomingTasks.isEmpty()) {
                item {
                    Text(
                        "Không còn việc tồn đọng.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            } else {
                items(state.upcomingTasks.take(4), key = { "todo-${it.id}" }) { task ->
                    TodoRow(
                        task = task,
                        now = state.now,
                        onClick = { onNavigateToTaskForm(task.id) },
                        onDone = { viewModel.markTaskDone(task.id) },
                        onFocus = { onStartFocus(task.id) }
                    )
                }
            }

            item {
                val goals = state.weeklyGoals
                val doneGoals = goals.count { it.currentValue >= it.targetValue }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryTile(
                        icon = Icons.Rounded.Flag,
                        title = "Mục tiêu tuần",
                        value = if (goals.isEmpty()) "Đặt mục tiêu" else "$doneGoals/${goals.size} hoàn thành",
                        color = PastelMint,
                        modifier = Modifier.weight(1f),
                        onClick = { if (goals.isEmpty()) showGoalDialog = true else showGoalsSheet = true }
                    )
                    SummaryTile(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Trời sao tháng này",
                        value = "${state.coinCount} ngôi sao",
                        color = PastelLilac,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToCoinJar
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryTile(
                        icon = Icons.Rounded.School,
                        title = "Học vụ PTIT",
                        value = "Điểm · lịch thi",
                        color = PastelSky,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAcademic
                    )
                    SummaryTile(
                        icon = Icons.Rounded.EventNote,
                        title = "Kế hoạch ôn",
                        value = "Tự xếp lịch",
                        color = PastelPeach,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenStudyPlan
                    )
                    SummaryTile(
                        icon = Icons.Rounded.Groups,
                        title = "Rảnh chung",
                        value = "Họp nhóm",
                        color = PastelMint,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenGroup
                    )
                }
            }
        }
    }
}

internal fun greeting(now: LocalDateTime): String = when (now.hour) {
    in 5..10 -> "Chào buổi sáng"
    in 11..13 -> "Buổi trưa vui vẻ"
    in 14..17 -> "Chào buổi chiều"
    in 18..21 -> "Buổi tối an yên"
    else -> "Khuya rồi, nghỉ thôi"
}

internal fun agendaColor(item: DayAgendaItem): Color {
    val base = item.colorArgb?.let { Color(it) }
    if (base != null) {
        return if (base.luminance() > 0.65f) base else base.toPastel(0.6f)
    }
    return when (item.kind) {
        AgendaKind.CLASS -> PastelSky
        AgendaKind.BLOCK -> PastelMint
        AgendaKind.EXAM -> PastelRose
        AgendaKind.TASK -> PastelButter
    }
}

internal fun durationLabel(start: LocalTime, end: LocalTime?): String? {
    if (end == null) return null
    val min = Duration.between(start, end).toMinutes()
    if (min <= 0) return null
    val h = min / 60
    val m = min % 60
    return when {
        h == 0L -> "$m phút"
        m == 0L -> "$h giờ"
        else -> "${h}g ${m}p"
    }
}

internal fun remainingLabel(minutes: Long): String = when {
    minutes < 1 -> "sắp xong"
    minutes < 60 -> "còn $minutes phút"
    else -> "còn ${minutes / 60}g ${minutes % 60}p"
}

internal sealed class TimelineRow(val key: String) {
    class Entry(val item: DayAgendaItem, val isLast: Boolean) : TimelineRow(item.key)
    class NowMarker(val time: LocalTime) : TimelineRow("now-marker")
}

internal fun buildTimelineRows(agenda: List<DayAgendaItem>, now: LocalTime?): List<TimelineRow> {
    val rows = mutableListOf<TimelineRow>()
    var markerPlaced = now == null
    agenda.forEachIndexed { index, item ->
        val isCurrent = now != null && item.end != null && !now.isBefore(item.start) && now.isBefore(item.end)
        if (!markerPlaced && now != null && !isCurrent && item.start.isAfter(now)) {
            rows += TimelineRow.NowMarker(now)
            markerPlaced = true
        }
        rows += TimelineRow.Entry(item, isLast = index == agenda.lastIndex)
        if (isCurrent) markerPlaced = true
    }
    if (!markerPlaced && now != null) rows += TimelineRow.NowMarker(now)
    return rows
}


/** Lối vào nhanh phiên tập trung ngay trên trang chủ. */
@Composable
private fun FocusEntryCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(PastelPeach)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon = Icons.Rounded.Timer, color = Color.White.copy(alpha = 0.6f), size = 44.dp, corner = 14.dp, tint = OnPastel)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Bắt đầu tập trung", style = MaterialTheme.typography.titleMedium, color = OnPastel)
            Text(
                "Kéo vòng tròn để hẹn giờ · 1 vòng = 60 phút",
                style = MaterialTheme.typography.bodySmall,
                color = OnPastel.copy(alpha = 0.75f)
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(OnPastel),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Bắt đầu tập trung", tint = Color.White)
        }
    }
}
