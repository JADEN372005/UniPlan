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

// Thẻ chỉnh sửa từng dòng thời khoá biểu khi nhập

internal fun parseTimeOr(s: String, fallback: LocalTime): LocalTime =
    runCatching { LocalTime.parse(s.padStart(5, '0')) }.getOrDefault(fallback)

@Composable
internal fun RowCard(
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
internal fun TimeBox(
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
