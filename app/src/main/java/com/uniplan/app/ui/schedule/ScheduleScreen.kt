package com.uniplan.app.ui.schedule

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.Occurrence
import com.uniplan.app.domain.model.TimelineItem
import com.uniplan.app.ui.components.*
import com.uniplan.app.ui.theme.*
import com.uniplan.app.util.ScheduleExporter
import com.uniplan.app.util.VietnameseText
import com.uniplan.app.util.WeekCalculator
import java.time.LocalDate
import java.time.LocalTime

private fun subjectPastel(argb: Int): Color {
    val c = Color(argb)
    return if (c.luminance() > 0.65f) c else c.toPastel(0.6f)
}

@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    onNavigateToClassDetail: (Long, String) -> Unit,
    onNavigateToClassForm: (Long) -> Unit,
    onNavigateToTimeBlockForm: (Long) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showImportDialog by remember { mutableStateOf(false) }
    val today = LocalDate.now()

    if (showImportDialog) {
        val subjectNames by viewModel.subjectNames.collectAsState()
        ImportScheduleDialog(
            subjectSuggestions = subjectNames,
            onDismiss = { showImportDialog = false },
            onCheck = { rows, onResult -> viewModel.checkImport(rows, onResult) },
            onImport = { rows ->
                viewModel.importRows(rows) { count ->
                    val msg = when {
                        count < 0 -> "Chưa có học kỳ hiện tại – hãy tạo học kỳ trước"
                        count == 0 -> "Không có buổi mới – các buổi này đã có trong lịch"
                        else -> "Đã nhập $count buổi học"
                    }
                    if (count >= 0) showImportDialog = false
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigateToClassForm(0L) },
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
                shape = CircleShape
            ) { Icon(Icons.Rounded.Add, contentDescription = "Thêm buổi học") }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TiimoHeader(
                title = "Lịch",
                subtitle = state.weekLabel.ifBlank { null },
                actions = {
                    SoftIconButton(Icons.Rounded.FileUpload, "Nhập thời khoá biểu", { showImportDialog = true })
                    Spacer(Modifier.width(8.dp))
                    SoftIconButton(Icons.Rounded.IosShare, "Chia sẻ ảnh TKB", {
                        val byDay = state.weekOccurrences.entries.associate { (date, occs) -> date.dayOfWeek.value to occs }
                        val file = ScheduleExporter.exportAsImage(context, byDay, state.weekLabel.ifBlank { "Tuần" })
                        if (file != null) ScheduleExporter.shareImage(context, file)
                    })
                }
            )

            // ── Chọn chế độ xem (segmented) ──
            SegmentedModes(
                mode = state.mode,
                onSelect = viewModel::setMode,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // ── Điều hướng ‹ tiêu đề › ──
            val (navLabel, step) = when (state.mode) {
                ScheduleMode.WEEK -> {
                    val ws = WeekCalculator.weekStart(state.selectedDate)
                    val we = ws.plusDays(6)
                    "${VietnameseText.shortDate(ws)} – ${VietnameseText.shortDate(we)}" to "week"
                }
                ScheduleMode.DAY -> VietnameseText.fullDate(state.selectedDate) to "day"
                ScheduleMode.MONTH -> "Tháng ${state.selectedDate.monthValue}, ${state.selectedDate.year}" to "month"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    viewModel.setSelectedDate(
                        when (step) {
                            "week" -> state.selectedDate.minusWeeks(1)
                            "day" -> state.selectedDate.minusDays(1)
                            else -> state.selectedDate.minusMonths(1)
                        }
                    )
                }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Trước") }
                Text(
                    navLabel,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                if (state.selectedDate != today) {
                    PillChip(text = "Hôm nay", selected = false, onClick = viewModel::goToToday)
                }
                IconButton(onClick = {
                    viewModel.setSelectedDate(
                        when (step) {
                            "week" -> state.selectedDate.plusWeeks(1)
                            "day" -> state.selectedDate.plusDays(1)
                            else -> state.selectedDate.plusMonths(1)
                        }
                    )
                }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Sau") }
            }

            if (state.currentSemester == null) {
                FriendlyEmptyState(
                    icon = Icons.Rounded.Backpack,
                    title = "Chưa có học kỳ",
                    message = "Vào Cài đặt → Quản lý học kỳ để tạo học kỳ, rồi nhập thời khoá biểu.",
                    modifier = Modifier.padding(top = 32.dp)
                )
            } else {
                when (state.mode) {
                    ScheduleMode.WEEK -> WeekView(state, today, onNavigateToClassDetail, viewModel::setSelectedDate)
                    ScheduleMode.DAY -> DayTimelineView(state, today, onNavigateToClassDetail, onNavigateToTimeBlockForm)
                    ScheduleMode.MONTH -> MonthView(state, today, onNavigateToClassDetail, viewModel::setSelectedDate)
                }
            }
        }
    }
}

@Composable
private fun SegmentedModes(mode: ScheduleMode, onSelect: (ScheduleMode) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
    ) {
        listOf(ScheduleMode.WEEK to "Tuần", ScheduleMode.DAY to "Ngày", ScheduleMode.MONTH to "Tháng").forEach { (m, label) ->
            val selected = mode == m
            val bg by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                label = "seg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(m) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ─────────────────────────── TUẦN ───────────────────────────

@Composable
private fun WeekView(
    state: ScheduleUiState,
    today: LocalDate,
    onOpenClass: (Long, String) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val weekStart = WeekCalculator.weekStart(state.selectedDate)
    val days = (0..6).map { weekStart.plusDays(it.toLong()) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(days, key = { it.toString() }) { date ->
            val occs = state.weekOccurrences[date].orEmpty()
            val isToday = date == today
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onSelectDate(date) }
                    .padding(12.dp),
                verticalAlignment = if (occs.isEmpty()) Alignment.CenterVertically else Alignment.Top
            ) {
                // Cột ngày
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isToday) MaterialTheme.colorScheme.onBackground else Color.Transparent)
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val fg = if (isToday) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
                    Text(VietnameseText.dayShort(date.dayOfWeek.value), style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.7f))
                    Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = fg)
                }
                Spacer(Modifier.width(12.dp))
                if (occs.isEmpty()) {
                    Text("Không có tiết học", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        occs.forEach { occ ->
                            ClassChip(occ = occ, onClick = { onOpenClass(occ.sessionId, date.toString()) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassChip(occ: Occurrence, onClick: () -> Unit) {
    val canceled = occ.status == ExceptionStatus.CANCELED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(subjectPastel(occ.subjectColor))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(AppIcons.classType(occ.type), contentDescription = null, tint = OnPastel, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                occ.subjectName,
                style = MaterialTheme.typography.titleSmall,
                color = OnPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (canceled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
            )
            Text(
                buildString {
                    append("${VietnameseText.time(occ.startTime)} – ${VietnameseText.time(occ.endTime)}")
                    occ.room?.let { append(" · $it") }
                    if (canceled) append(" · Nghỉ")
                },
                style = MaterialTheme.typography.bodySmall,
                color = OnPastel.copy(alpha = 0.75f)
            )
        }
    }
}

// ─────────────────────────── NGÀY ───────────────────────────

@Composable
private fun DayTimelineView(
    state: ScheduleUiState,
    today: LocalDate,
    onOpenClass: (Long, String) -> Unit,
    onOpenBlock: (Long) -> Unit
) {
    val placed = state.dayTimelineItems.filter { it.item !is TimelineItem.DeadlineItem }
    if (placed.isEmpty()) {
        FriendlyEmptyState(
            icon = Icons.Rounded.WbSunny,
            title = "Ngày trống",
            message = "Không có tiết học hay khối thời gian nào trong ngày này.",
            modifier = Modifier.padding(top = 32.dp)
        )
        return
    }

    val hourHeight: Dp = 64.dp
    val startHour = minOf(7, placed.minOf { it.item.start.hour })
    val endHour = maxOf(18, placed.maxOf { it.item.end.hour + if (it.item.end.minute > 0) 1 else 0 }).coerceAtMost(24)
    val totalHeight = hourHeight * (endHour - startHour)
    val labelWidth = 52.dp

    fun offsetOf(t: LocalTime): Dp = hourHeight * ((t.hour - startHour) + t.minute / 60f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 100.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
            val contentWidth = maxWidth - labelWidth

            // Lưới giờ
            for (h in startHour until endHour) {
                val y = hourHeight * (h - startHour)
                Row(modifier = Modifier.offset(y = y).fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Text(
                        String.format("%02d:00", h),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(labelWidth).offset(y = (-7).dp)
                    )
                    Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                }
            }

            // Các khối
            placed.forEach { p ->
                val item = p.item
                val top = offsetOf(item.start)
                val height = (offsetOf(item.end) - top).coerceAtLeast(30.dp)
                val colWidth = contentWidth / p.colCount
                val x = labelWidth + colWidth * p.col

                val (title, sub, color, icon, onClick) = when (item) {
                    is TimelineItem.ClassItem -> {
                        val o = item.occurrence
                        DayBlock(o.subjectName, listOfNotNull(o.room, "${VietnameseText.time(o.startTime)}–${VietnameseText.time(o.endTime)}").joinToString(" · "),
                            subjectPastel(o.subjectColor), AppIcons.classType(o.type)) { onOpenClass(o.sessionId, state.selectedDate.toString()) }
                    }
                    is TimelineItem.BlockItem -> DayBlock(
                        item.title, "${VietnameseText.time(item.start)}–${VietnameseText.time(item.end)}",
                        if (item.color != 0) subjectPastel(item.color) else PastelMint, AppIcons.blockCategory(item.category)
                    ) { onOpenBlock(item.id) }
                    is TimelineItem.ExamItem -> DayBlock(item.subjectName, item.examType, PastelRose, AppIcons.exam) {}
                    is TimelineItem.DeadlineItem -> DayBlock(item.title, "", PastelButter, Icons.Rounded.Flag) {}
                }

                Column(
                    modifier = Modifier
                        .offset(x = x, y = top)
                        .width(colWidth)
                        .height(height)
                        .padding(start = 4.dp, bottom = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(color)
                        .clickable(onClick = onClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = OnPastel, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(title, style = MaterialTheme.typography.labelLarge, color = OnPastel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (height > 44.dp && sub.isNotBlank()) {
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Vạch "bây giờ"
            if (state.selectedDate == today) {
                val now = LocalTime.now()
                if (now.hour in startHour until endHour) {
                    val y = offsetOf(now)
                    Row(
                        modifier = Modifier.offset(x = labelWidth - 5.dp, y = y - 5.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                        Box(Modifier.weight(1f).height(2.dp).background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }
    }
}

private data class DayBlock(
    val title: String,
    val sub: String,
    val color: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit
)

// ─────────────────────────── THÁNG ───────────────────────────

@Composable
private fun MonthView(
    state: ScheduleUiState,
    today: LocalDate,
    onOpenClass: (Long, String) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val selected = state.selectedDate
    val gridStart = WeekCalculator.weekStart(selected.withDayOfMonth(1))
    val days = (0 until 42).map { gridStart.plusDays(it.toLong()) }
    val selectedOccs = state.monthOccurrences[selected].orEmpty()

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp)) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(10.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    (1..7).forEach { d ->
                        Text(
                            VietnameseText.dayShort(d),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                        )
                    }
                }
                days.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { d ->
                            val inMonth = d.monthValue == selected.monthValue
                            val isSel = d == selected
                            val isToday = d == today
                            val occs = state.monthOccurrences[d].orEmpty()
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.9f)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel) MaterialTheme.colorScheme.onBackground else Color.Transparent)
                                    .then(
                                        if (isToday && !isSel) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                        else Modifier
                                    )
                                    .clickable { onSelectDate(d) }
                                    .padding(top = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "${d.dayOfMonth}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isSel -> MaterialTheme.colorScheme.background
                                        !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    occs.take(3).forEach { o ->
                                        Box(
                                            Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(if (isSel) MaterialTheme.colorScheme.background else Color(o.subjectColor))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                VietnameseText.fullDate(selected),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp)
            )
        }
        if (selectedOccs.isEmpty()) {
            item {
                Text(
                    "Không có tiết học",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        } else {
            items(selectedOccs, key = { "${it.sessionId}-${it.startTime}" }) { occ ->
                Box(Modifier.padding(vertical = 3.dp)) {
                    ClassChip(occ = occ, onClick = { onOpenClass(occ.sessionId, selected.toString()) })
                }
            }
        }
    }
}
