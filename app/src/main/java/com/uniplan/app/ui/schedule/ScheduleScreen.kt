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

internal fun subjectPastel(argb: Int): Color {
    val c = Color(argb)
    return if (c.luminance() > 0.65f) c else c.toPastel(0.6f)
}

@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    onNavigateToClassDetail: (Long, String) -> Unit,
    onNavigateToClassForm: (Long) -> Unit,
    onNavigateToTimeBlockForm: (Long) -> Unit = {},
    onOpenSlinkSync: () -> Unit = {}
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
            onSyncSlink = { showImportDialog = false; onOpenSlinkSync() },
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
internal fun SegmentedModes(mode: ScheduleMode, onSelect: (ScheduleMode) -> Unit, modifier: Modifier = Modifier) {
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
