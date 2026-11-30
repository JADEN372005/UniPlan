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

// Thẻ "Đang diễn ra / Tiếp theo", vạch "Bây giờ", dòng timeline và việc cần làm

@Composable
internal fun NowCard(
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
internal fun NowMarkerRow(time: LocalTime) {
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
internal fun TimelineEntryRow(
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
                    SoftCheck(checked = item.isDone, onToggle = onToggleTask, color = OnPastel, size = 28.dp, label = "Hoàn thành: ${item.title}")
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
internal fun TodoRow(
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
        SoftCheck(checked = checked, onToggle = { if (!checked) { checked = true; onDone() } }, label = "Hoàn thành: ${task.title}")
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
