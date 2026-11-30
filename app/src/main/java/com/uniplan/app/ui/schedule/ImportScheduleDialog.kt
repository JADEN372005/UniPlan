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
private class DraftRow(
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

private enum class ImportMode { FORM, PASTE }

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
    onImport: (List<ParsedScheduleRow>) -> Unit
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

private fun parseTimeOr(s: String, fallback: LocalTime): LocalTime =
    runCatching { LocalTime.parse(s.padStart(5, '0')) }.getOrDefault(fallback)

@Composable
private fun RowCard(
    index: Int,
    row: DraftRow,
    issue: ImportIssue?,
    showErrors: Boolean,
    canDelete: Boolean,
    suggestions: List<String>,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit
) {
    val context = LocalContext.current
    val hasError = (showErrors && !row.isValid) || issue?.kind == ImportIssueKind.CONFLICT

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(LocalTime.of(h, m)) },
            initial.hour,
            initial.minute,
            true
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(
                if (hasError) Modifier.border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(24.dp))
                else Modifier
            )
            .padding(16.dp)
            .animateContentSize()
    ) {
        // Đầu thẻ
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                row.subject.ifBlank { "Buổi học mới" },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            IconButton(onClick = onDuplicate) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Nhân bản sang thứ khác", modifier = Modifier.size(20.dp))
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Xoá buổi này",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (issue != null) {
            val isDup = issue.kind == ImportIssueKind.DUPLICATE
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDup) PastelButter else PastelRose)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (isDup) Icons.Rounded.Repeat else Icons.Rounded.Block, contentDescription = null, tint = OnPastel, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isDup) "${issue.message} – sẽ bỏ qua, không nhập đôi"
                    else "${issue.message}. Đổi giờ/thứ, xoá thẻ này, hoặc bấm \"Vẫn nhập\" nếu bạn chắc chắn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnPastel
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Ô 1: Tên môn
        OutlinedTextField(
            value = row.subject,
            onValueChange = { row.subject = it },
            label = { Text("Tên môn học") },
            placeholder = { Text("vd: Lập trình Android") },
            singleLine = true,
            isError = showErrors && row.nameError,
            supportingText = if (showErrors && row.nameError) {
                { Text("Nhập tên môn học") }
            } else null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Gợi ý môn đã có (chạm để điền nhanh)
        val matches = remember(row.subject, suggestions) {
            val q = row.subject.trim().lowercase()
            suggestions.filter { it.lowercase() != q && (q.isEmpty() || it.lowercase().contains(q)) }.take(6)
        }
        if (matches.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(matches) { name ->
                    Text(
                        name,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { row.subject = name }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Ô 2: Thứ trong tuần
        Text("Thứ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            (1..7).forEach { d ->
                val selected = row.day == d
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { row.day = d },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        VietnameseText.dayShort(d),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Ô 3 & 4: Giờ bắt đầu – Giờ kết thúc
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeBox(
                label = "Bắt đầu",
                time = row.start,
                isError = showErrors && row.timeError,
                modifier = Modifier.weight(1f),
                onClick = {
                    pickTime(row.start) { picked ->
                        val dur = java.time.Duration.between(row.start, row.end)
                        row.start = picked
                        // Tự dời giờ kết thúc theo, giữ nguyên thời lượng
                        if (!dur.isNegative && !dur.isZero) {
                            val newEnd = picked.plus(dur)
                            if (newEnd.isAfter(picked)) row.end = newEnd
                        }
                    }
                }
            )
            TimeBox(
                label = "Kết thúc",
                time = row.end,
                isError = showErrors && row.timeError,
                modifier = Modifier.weight(1f),
                onClick = { pickTime(row.end) { row.end = it } }
            )
        }
        if (showErrors && row.timeError) {
            Text(
                "Giờ kết thúc phải sau giờ bắt đầu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Ô 5: Phòng
        OutlinedTextField(
            value = row.room,
            onValueChange = { row.room = it },
            label = { Text("Phòng (tuỳ chọn)") },
            placeholder = { Text("vd: A2-301") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TimeBox(
    label: String,
    time: LocalTime,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isError) 2.dp else 1.dp,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(VietnameseText.time(time), style = MaterialTheme.typography.titleLarge)
        }
    }
}
