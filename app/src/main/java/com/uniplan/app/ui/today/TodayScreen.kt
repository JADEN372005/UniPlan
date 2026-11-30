package com.uniplan.app.ui.today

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
    onOpenAssistantVoice: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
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
                item {
                    NowCard(
                        agenda = state.agenda,
                        now = nowTime,
                        onOpen = openItem,
                        onStartFocus = { onStartFocus(0L) }
                    )
                }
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
        }
    }
}

private fun greeting(now: LocalDateTime): String = when (now.hour) {
    in 5..10 -> "Chào buổi sáng"
    in 11..13 -> "Buổi trưa vui vẻ"
    in 14..17 -> "Chào buổi chiều"
    in 18..21 -> "Buổi tối an yên"
    else -> "Khuya rồi, nghỉ thôi"
}

private fun agendaColor(item: DayAgendaItem): Color {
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

private fun durationLabel(start: LocalTime, end: LocalTime?): String? {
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

private fun remainingLabel(minutes: Long): String = when {
    minutes < 1 -> "sắp xong"
    minutes < 60 -> "còn $minutes phút"
    else -> "còn ${minutes / 60}g ${minutes % 60}p"
}

private sealed class TimelineRow(val key: String) {
    class Entry(val item: DayAgendaItem, val isLast: Boolean) : TimelineRow(item.key)
    class NowMarker(val time: LocalTime) : TimelineRow("now-marker")
}

private fun buildTimelineRows(agenda: List<DayAgendaItem>, now: LocalTime?): List<TimelineRow> {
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

@Composable
private fun AssistantBar(onClick: () -> Unit, onVoice: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(
            icon = Icons.Rounded.AutoAwesome,
            color = MaterialTheme.colorScheme.primaryContainer,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            size = 34.dp,
            corner = 12.dp
        )
        Spacer(Modifier.width(12.dp))
        Text(
            "Nhờ trợ lý: \"Thêm bài tập hạn thứ 6\"",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            onClick = onVoice,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onBackground,
            contentColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Mic, contentDescription = "Ra lệnh bằng giọng nói", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun SoftBanner(
    icon: ImageVector,
    title: String,
    message: String,
    color: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(color)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon = icon, color = Color.White.copy(alpha = 0.6f), size = 40.dp, corner = 14.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = OnPastel)
            Text(message, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f))
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(OnPastel)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun SummaryTile(
    icon: ImageVector,
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        IconTile(icon = icon, color = Color.White.copy(alpha = 0.6f), size = 36.dp, corner = 12.dp)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = OnPastel)
        Text(value, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f))
    }
}

private data class MoodOption(val level: MoodLevel, val label: String, val color: Color)

private val MoodOptions = listOf(
    MoodOption(MoodLevel.ENERGETIC, "Sung sức", PastelButter),
    MoodOption(MoodLevel.FOCUSED, "Tập trung", PastelSky),
    MoodOption(MoodLevel.NORMAL, "Bình thường", PastelMint),
    MoodOption(MoodLevel.TIRED, "Mệt mỏi", PastelLilac)
)

@Composable
private fun MoodCheckIn(
    selected: MoodLevel?,
    onSelect: (MoodLevel) -> Unit,
    onHistory: () -> Unit
) {
    var expanded by remember(selected) { mutableStateOf(selected == null) }
    val current = MoodOptions.firstOrNull { it.level == selected }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .animateContentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (current != null) {
                IconTile(icon = AppIcons.mood(current.level), color = current.color, size = 32.dp, corner = 10.dp)
                Spacer(Modifier.width(10.dp))
                Text("Năng lượng hôm nay: ${current.label}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            } else {
                Text("Hôm nay bạn thấy thế nào?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            }
            Text(
                if (current != null && !expanded) "Đổi" else "Lịch sử",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { if (current != null && !expanded) expanded = true else onHistory() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MoodOptions.forEach { opt ->
                    val isSel = selected == opt.level
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelect(opt.level); expanded = false }
                            .padding(vertical = 4.dp)
                            .alpha(if (selected != null && !isSel) 0.5f else 1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(opt.color)
                                .then(if (isSel) Modifier.border(2.dp, OnPastel, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.mood(opt.level), contentDescription = null, tint = OnPastel, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            opt.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowCard(
    agenda: List<DayAgendaItem>,
    now: LocalTime,
    onOpen: (DayAgendaItem) -> Unit,
    onStartFocus: () -> Unit
) {
    val current = agenda.firstOrNull {
        it.end != null && !it.isCanceled && !now.isBefore(it.start) && now.isBefore(it.end)
    }
    val next = agenda.firstOrNull { it.start.isAfter(now) && !it.isCanceled && !it.isDone }
    val target = current ?: next
    val bg = if (target != null) agendaColor(target) else PastelSage

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(bg)
            .then(if (target != null) Modifier.clickable { onOpen(target) } else Modifier)
            .padding(20.dp)
    ) {
        when {
            current != null -> {
                val total = Duration.between(current.start, current.end).seconds.coerceAtLeast(1)
                val passed = Duration.between(current.start, now).seconds.coerceIn(0, total)
                val progress = passed.toFloat() / total.toFloat()
                val remainMin = Duration.between(now, current.end).toMinutes()

                Text("ĐANG DIỄN RA", style = MaterialTheme.typography.labelSmall, color = OnPastel.copy(alpha = 0.7f))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(
                        progress = progress,
                        modifier = Modifier.size(68.dp),
                        strokeWidth = 6.dp,
                        color = OnPastel,
                        trackColor = Color.White.copy(alpha = 0.55f)
                    ) {
                        Icon(current.icon, contentDescription = null, tint = OnPastel, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(current.title, style = MaterialTheme.typography.titleLarge, color = OnPastel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${VietnameseText.time(current.start)} – ${VietnameseText.time(current.end!!)} · ${remainingLabel(remainMin)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnPastel.copy(alpha = 0.8f)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                SoftProgressBar(progress = progress, color = OnPastel, trackColor = Color.White.copy(alpha = 0.55f), height = 8.dp)
            }
            next != null -> {
                val until = Duration.between(now, next.start).toMinutes()
                val untilLabel = if (until < 60) "trong $until phút" else "trong ${until / 60}g ${until % 60}p"
                Text("TIẾP THEO · ${untilLabel.uppercase()}", style = MaterialTheme.typography.labelSmall, color = OnPastel.copy(alpha = 0.7f))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(icon = next.icon, color = Color.White.copy(alpha = 0.6f), size = 56.dp, corner = 18.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(next.title, style = MaterialTheme.typography.titleLarge, color = OnPastel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            buildString {
                                append(VietnameseText.time(next.start))
                                next.subtitle?.let { append(" · ").append(it) }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnPastel.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(icon = Icons.Rounded.Eco, color = Color.White.copy(alpha = 0.6f), size = 56.dp, corner = 18.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Không còn gì phía trước", style = MaterialTheme.typography.titleLarge, color = OnPastel)
                        Text("Dành chút thời gian tập trung hoặc nghỉ ngơi nhé.", style = MaterialTheme.typography.bodyMedium, color = OnPastel.copy(alpha = 0.8f))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OnPastel)
                        .clickable(onClick = onStartFocus)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bắt đầu tập trung", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun NowMarkerRow(time: LocalTime) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            VietnameseText.time(time),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(52.dp)
        )
        Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Box(Modifier.weight(1f).height(2.dp).background(MaterialTheme.colorScheme.primary))
        Text("  Bây giờ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TimelineEntryRow(
    item: DayAgendaItem,
    now: LocalTime?,
    isPastDay: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onToggleTask: () -> Unit
) {
    val color = agendaColor(item)
    val endOrStart = item.end ?: item.start
    val isPast = isPastDay || (now != null && !endOrStart.isAfter(now))
    val isCurrent = now != null && item.end != null && !now.isBefore(item.start) && now.isBefore(item.end)
    val faded = (isPast && !isCurrent) || item.isCanceled || item.isDone
    val minutes = item.end?.let { Duration.between(item.start, it).toMinutes() } ?: 0L
    val cardMinHeight = (60 + (minutes.coerceIn(0, 180) * 0.4f)).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.width(52.dp).padding(top = 14.dp)) {
            Text(VietnameseText.time(item.start), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            if (item.end != null) {
                Text(VietnameseText.time(item.end), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(modifier = Modifier.width(20.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (!isLast) {
                Box(
                    Modifier
                        .padding(top = 18.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) MaterialTheme.colorScheme.primary else color)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 5.dp)
                .alpha(if (faded) 0.5f else 1f)
                .clip(RoundedCornerShape(20.dp))
                .background(color)
                .then(if (isCurrent) Modifier.border(2.dp, OnPastel, RoundedCornerShape(20.dp)) else Modifier)
                .clickable(onClick = onClick)
                .heightIn(min = cardMinHeight)
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon = item.icon, color = Color.White.copy(alpha = 0.6f), size = 40.dp, corner = 13.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = OnPastel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.isCanceled || item.isDone) TextDecoration.LineThrough else null
                    )
                    val meta = listOfNotNull(item.subtitle, durationLabel(item.start, item.end)).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (item.kind == AgendaKind.TASK) {
                    SoftCheck(checked = item.isDone, onToggle = onToggleTask, color = OnPastel, size = 28.dp)
                }
            }
            if (isCurrent && item.end != null && now != null) {
                val total = Duration.between(item.start, item.end).seconds.coerceAtLeast(1)
                val passed = Duration.between(item.start, now).seconds.coerceIn(0, total)
                Spacer(Modifier.height(10.dp))
                SoftProgressBar(progress = passed.toFloat() / total, color = OnPastel, trackColor = Color.White.copy(alpha = 0.55f), height = 6.dp)
            }
        }
    }
}

@Composable
private fun TodoRow(
    task: TaskEntity,
    now: LocalDateTime,
    onClick: () -> Unit,
    onDone: () -> Unit,
    onFocus: () -> Unit
) {
    var checked by remember(task.id) { mutableStateOf(false) }
    val tileColor = when (task.priority) {
        Priority.HIGH -> PastelRose
        Priority.MEDIUM -> PastelButter
        Priority.LOW -> PastelMint
    }
    val due = task.dueAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    val overdue = due != null && due.isBefore(now)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SoftCheck(checked = checked, onToggle = { if (!checked) { checked = true; onDone() } })
        Spacer(Modifier.width(12.dp))
        IconTile(icon = AppIcons.taskType(task.taskType), color = tileColor, size = 38.dp, corner = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (checked) TextDecoration.LineThrough else null
            )
            if (due != null) {
                Text(
                    VietnameseText.relativeDue(due, now),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onFocus) {
            Icon(Icons.Rounded.PlayCircle, contentDescription = "Tập trung", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalsSheet(
    goals: List<WeeklyGoalEntity>,
    onDismiss: () -> Unit,
    onIncrement: (Long) -> Unit,
    onAdd: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mục tiêu tuần", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                PillChip(text = "Thêm", selected = false, onClick = onAdd, leadingIcon = Icons.Rounded.Add)
            }
            goals.forEach { goal ->
                val progress = (goal.currentValue.toFloat() / goal.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                val done = progress >= 1f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconTile(
                        icon = if (done) Icons.Rounded.EmojiEvents else AppIcons.goal(goal.goalType),
                        color = if (done) PastelButter else PastelMint,
                        size = 40.dp,
                        corner = 13.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row {
                            Text(goal.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${goal.currentValue}/${goal.targetValue}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        SoftProgressBar(progress = progress, height = 8.dp)
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { onIncrement(goal.id) }) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = "+1", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddSheet(
    onDismiss: () -> Unit,
    onAddClass: () -> Unit,
    onAddBlock: () -> Unit,
    onAddTask: () -> Unit,
    onAddExam: () -> Unit,
    onAddNote: () -> Unit,
    onAskAi: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Text("Thêm vào kế hoạch", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AddOption(Icons.Rounded.TaskAlt, "Nhiệm vụ", PastelButter, onAddTask, Modifier.weight(1f))
                AddOption(Icons.Rounded.Schedule, "Khối thời gian", PastelMint, onAddBlock, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AddOption(Icons.Rounded.School, "Buổi học", PastelSky, onAddClass, Modifier.weight(1f))
                AddOption(AppIcons.exam, "Lịch thi", PastelRose, onAddExam, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AddOption(AppIcons.note, "Ghi chú", PastelSand, onAddNote, Modifier.weight(1f))
                AddOption(Icons.Rounded.AutoAwesome, "Nhờ trợ lý", PastelLilac, onAskAi, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AddOption(icon: ImageVector, label: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon = icon, color = Color.White.copy(alpha = 0.6f), size = 36.dp, corner = 12.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = OnPastel, maxLines = 1)
    }
}

@Composable
private fun AddWeeklyGoalDialog(
    onDismiss: () -> Unit,
    onAdd: (String, GoalType, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("5") }
    var selectedType by remember { mutableStateOf(GoalType.TASKS_COMPLETED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Mục tiêu tuần mới") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên mục tiêu") },
                    placeholder = { Text("vd: Hoàn thành 5 bài tập") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { c -> c.isDigit() } },
                    label = { Text("Số lượng") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip(
                        text = "Nhiệm vụ",
                        leadingIcon = Icons.Rounded.TaskAlt,
                        selected = selectedType == GoalType.TASKS_COMPLETED,
                        onClick = { selectedType = GoalType.TASKS_COMPLETED }
                    )
                    PillChip(
                        text = "Giờ tập trung",
                        leadingIcon = Icons.Rounded.Timer,
                        selected = selectedType == GoalType.FOCUS_HOURS,
                        onClick = { selectedType = GoalType.FOCUS_HOURS }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val t = targetText.toIntOrNull() ?: 5
                    if (title.isNotBlank()) onAdd(title.trim(), selectedType, t)
                },
                shape = CircleShape
            ) { Text("Thêm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}
