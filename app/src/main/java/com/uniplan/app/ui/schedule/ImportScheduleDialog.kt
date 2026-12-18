package com.uniplan.app.ui.schedule

import android.app.TimePickerDialog
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import com.uniplan.app.ui.components.PillChip
import com.uniplan.app.ui.theme.OnPastel
import com.uniplan.app.ui.theme.PastelButter
import com.uniplan.app.ui.theme.PastelRose
import com.uniplan.app.util.ParsedScheduleRow
import com.uniplan.app.util.ScheduleImporter
import com.uniplan.app.util.VietnameseText
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Một dòng đang nhập trong hộp thoại (mỗi trường là một ô riêng). */
internal class DraftRow(
    val key: Long,
    subject: String = "",
    day: Int = 1,                       // 1 = Thứ Hai … 7 = Chủ nhật
    start: LocalTime = LocalTime.of(7, 30),
    end: LocalTime = LocalTime.of(9, 30),
    room: String = ""
) {
    var subject by mutableStateOf(subject)
    var day by mutableStateOf(day)
    var start by mutableStateOf(start)
    var end by mutableStateOf(end)
    var room by mutableStateOf(room)

    val nameError: Boolean get() = subject.isBlank()
    val timeError: Boolean get() = !end.isAfter(start)
    val isValid: Boolean get() = !nameError && !timeError

    fun toParsed() = ParsedScheduleRow(
        subjectName = subject.trim(),
        dayOfWeek = day,
        startTime = VietnameseText.time(start),
        endTime = VietnameseText.time(end),
        room = room.trim().ifBlank { null }
    )
}

internal enum class ImportMode { FORM, PASTE }

/**
 * Hộp thoại nhập thời khoá biểu:
 *  - "Nhập từng ô": mỗi buổi học là một thẻ với ô Tên môn, chọn Thứ, Giờ bắt đầu, Giờ kết thúc, Phòng.
 *  - "Dán CSV": giữ cách dán nhiều dòng cũ cho ai copy từ Excel.
 */
@Composable
fun ImportScheduleDialog(
    subjectSuggestions: List<String>,
    onDismiss: () -> Unit,
    onCheck: (List<ParsedScheduleRow>, (List<ImportIssue>?) -> Unit) -> Unit,
    onImport: (List<ParsedScheduleRow>) -> Unit,
    onSyncSlink: (() -> Unit)? = null
) {
    var mode by remember { mutableStateOf(ImportMode.FORM) }
    var nextKey by remember { mutableLongStateOf(1L) }
    val rows: SnapshotStateList<DraftRow> = remember { mutableStateListOf(DraftRow(key = 0L)) }
    var pasteText by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }
    // Kết quả kiểm tra trùng: chỉ còn hiệu lực khi danh sách chưa bị sửa
    var issues by remember { mutableStateOf<List<ImportIssue>>(emptyList()) }
    var checkedRows by remember { mutableStateOf<List<ParsedScheduleRow>?>(null) }
    var checking by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val pastePreview = remember(pasteText) { ScheduleImporter.parseText(pasteText) }
    val validCount = rows.count { it.isValid }
    val currentParsed = rows.map { it.toParsed() }
    val issuesValid = mode == ImportMode.FORM && checkedRows == currentParsed
    val activeIssues = if (issuesValid) issues else emptyList()
    val dupCount = activeIssues.count { it.kind == ImportIssueKind.DUPLICATE }
    val conflictCount = activeIssues.count { it.kind == ImportIssueKind.CONFLICT }

    fun submit(parsed: List<ParsedScheduleRow>, fromPaste: Boolean) {
        if (!fromPaste && checkedRows == parsed && issues.isNotEmpty()) {
            // Đã xem cảnh báo và vẫn bấm nhập: bỏ các buổi trùng lặp, giữ buổi trùng giờ
            val skip = issues.filter { it.kind == ImportIssueKind.DUPLICATE }.map { it.index }.toSet()
            onImport(parsed.filterIndexed { i, _ -> i !in skip })
            return
        }
        checking = true
        onCheck(parsed) { found ->
            checking = false
            when {
                found == null -> onImport(parsed) // chưa có học kỳ: để màn ngoài báo lỗi
                found.isEmpty() -> onImport(parsed)
                else -> {
                    if (fromPaste) {
                        // Đưa dữ liệu dán sang dạng từng thẻ để người dùng thấy dòng nào bị trùng
                        rows.clear()
                        parsed.forEach { p ->
                            rows.add(
                                DraftRow(
                                    key = nextKey++,
                                    subject = p.subjectName,
                                    day = p.dayOfWeek,
                                    start = parseTimeOr(p.startTime, LocalTime.of(7, 30)),
                                    end = parseTimeOr(p.endTime, LocalTime.of(9, 30)),
                                    room = p.room.orEmpty()
                                )
                            )
                        }
                        pasteText = ""
                        mode = ImportMode.FORM
                    }
                    issues = found
                    checkedRows = rows.map { it.toParsed() }
                    val first = found.minOf { it.index }
                    scope.launch { listState.animateScrollToItem(first) }
                }
            }
        }
    }

    fun addRow(copyFrom: DraftRow? = null) {
        val last = copyFrom ?: rows.lastOrNull()
        val duration = last?.let { java.time.Duration.between(it.start, it.end) } ?: java.time.Duration.ofHours(2)
        val newRow = if (copyFrom != null) {
            // Nhân bản: giữ môn, phòng, giờ – chỉ cần đổi thứ
            DraftRow(
                key = nextKey,
                subject = copyFrom.subject,
                day = (copyFrom.day % 7) + 1,
                start = copyFrom.start,
                end = copyFrom.end,
                room = copyFrom.room
            )
        } else {
            // Buổi mới: cùng thứ, bắt đầu ngay sau buổi trước
            val start = last?.end ?: LocalTime.of(7, 30)
            DraftRow(
                key = nextKey,
                day = last?.day ?: 1,
                start = start,
                end = start.plus(duration).let { if (it.isAfter(start)) it else LocalTime.of(23, 59) }
            )
        }
        nextKey++
        rows.add(newRow)
        scope.launch { listState.animateScrollToItem(rows.lastIndex) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // ── Tiêu đề ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Nhập thời khoá biểu", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (mode == ImportMode.FORM) "Mỗi thẻ là một buổi học trong tuần"
                            else "Mỗi dòng: Tên môn, Thứ, Giờ BĐ, Giờ KT, Phòng",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng")
                    }
                }

                // ── Đồng bộ tự động từ S-Link PTIT ──
                if (onSyncSlink != null) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(com.uniplan.app.ui.theme.PastelSky)
                            .clickable(onClick = onSyncSlink)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = com.uniplan.app.ui.theme.OnPastel)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Lấy tự động từ S-Link PTIT", style = MaterialTheme.typography.titleSmall, color = com.uniplan.app.ui.theme.OnPastel)
                            Text(
                                "Đăng nhập một lần, nhập cả học kỳ và lịch thi",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.uniplan.app.ui.theme.OnPastel.copy(alpha = 0.75f)
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = com.uniplan.app.ui.theme.OnPastel)
                    }
                }

                // ── Chọn cách nhập ──
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillChip(
                        text = "Nhập từng ô",
                        leadingIcon = Icons.Rounded.EditNote,
                        selected = mode == ImportMode.FORM,
                        onClick = { mode = ImportMode.FORM }
                    )
                    PillChip(
                        text = "Dán CSV / Excel",
                        leadingIcon = Icons.Rounded.ContentPaste,
                        selected = mode == ImportMode.PASTE,
                        onClick = { mode = ImportMode.PASTE }
                    )
                }

                // ── Nội dung ──
                Box(modifier = Modifier.weight(1f)) {
                    if (mode == ImportMode.FORM) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(rows, key = { _, r -> r.key }) { index, row ->
                                RowCard(
                                    index = index,
                                    row = row,
                                    issue = activeIssues.firstOrNull { it.index == index },
                                    showErrors = showErrors,
                                    canDelete = rows.size > 1,
                                    suggestions = subjectSuggestions,
                                    onDelete = { rows.remove(row) },
                                    onDuplicate = { addRow(copyFrom = row) }
                                )
                            }
                            item {
                                OutlinedButton(
                                    onClick = { addRow() },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Thêm buổi học", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            OutlinedTextField(
                                value = pasteText,
                                onValueChange = { pasteText = it },
                                modifier = Modifier.fillMaxWidth().height(220.dp),
                                shape = RoundedCornerShape(18.dp),
                                placeholder = { Text("Giải tích 1, T2, 07:30, 09:30, A101\nTiếng Anh 3, T4, 15:00, 17:00, C3-105") }
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (pasteText.isBlank()) "Có thể copy nhiều dòng từ Excel (các cột cách nhau bằng Tab) hoặc gõ cách nhau bằng dấu phẩy."
                                else "Đọc được ${pastePreview.size} buổi học hợp lệ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pastePreview.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Bấm \"Chuyển sang từng ô\" để kiểm tra và sửa từng buổi trước khi nhập.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            rows.clear()
                                            pastePreview.forEach { p ->
                                                rows.add(
                                                    DraftRow(
                                                        key = nextKey++,
                                                        subject = p.subjectName,
                                                        day = p.dayOfWeek,
                                                        start = parseTimeOr(p.startTime, LocalTime.of(7, 30)),
                                                        end = parseTimeOr(p.endTime, LocalTime.of(9, 30)),
                                                        room = p.room.orEmpty()
                                                    )
                                                )
                                            }
                                            pasteText = ""
                                            mode = ImportMode.FORM
                                        }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // ── Thanh nút dưới ──
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val invalid = rows.size - validCount
                    val summary = when {
                        mode == ImportMode.PASTE -> "${pastePreview.size} buổi học"
                        invalid > 0 && showErrors -> "$invalid buổi cần sửa"
                        dupCount > 0 || conflictCount > 0 -> listOfNotNull(
                            if (dupCount > 0) "$dupCount trùng lặp (bỏ qua)" else null,
                            if (conflictCount > 0) "$conflictCount trùng giờ" else null
                        ).joinToString(" · ")
                        else -> "${rows.size} buổi học"
                    }
                    val warn = mode == ImportMode.FORM &&
                        ((showErrors && invalid > 0) || dupCount > 0 || conflictCount > 0)
                    Text(
                        summary,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("Huỷ") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (mode == ImportMode.FORM) {
                                if (rows.all { it.isValid }) {
                                    submit(currentParsed, fromPaste = false)
                                } else {
                                    showErrors = true
                                    val firstBad = rows.indexOfFirst { !it.isValid }
                                    if (firstBad >= 0) scope.launch { listState.animateScrollToItem(firstBad) }
                                }
                            } else if (pastePreview.isNotEmpty()) {
                                submit(pastePreview, fromPaste = true)
                            }
                        },
                        enabled = !checking &&
                            (if (mode == ImportMode.FORM) rows.isNotEmpty() else pastePreview.isNotEmpty()),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)
                    ) {
                        val newCount = rows.size - dupCount
                        Text(
                            when {
                                mode == ImportMode.PASTE -> "Nhập ${pastePreview.size} buổi"
                                dupCount > 0 || conflictCount > 0 -> if (newCount > 0) "Vẫn nhập $newCount buổi" else "Không có buổi mới"
                                else -> "Nhập ${rows.size} buổi"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
