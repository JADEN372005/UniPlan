package com.uniplan.app.ui.plan

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uniplan.app.data.plan.ExamCandidate
import com.uniplan.app.data.plan.PlanBlock
import com.uniplan.app.data.plan.PlanItem
import com.uniplan.app.ui.components.IconTile
import com.uniplan.app.ui.components.PillChip
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.components.SoftProgressBar
import com.uniplan.app.ui.components.TiimoHeader
import com.uniplan.app.ui.theme.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val dm = DateTimeFormatter.ofPattern("dd/MM")
private val dowVi = listOf("", "T2", "T3", "T4", "T5", "T6", "T7", "CN")

private fun hours(min: Int): String {
    val h = min / 60; val m = min % 60
    return when { h == 0 -> "${m}p"; m == 0 -> "${h}g"; else -> "${h}g${m}" }
}

@Composable
fun StudyPlanScreen(
    viewModel: StudyPlanViewModel,
    onBack: () -> Unit,
    onAddExam: () -> Unit,
    onStartFocus: () -> Unit
) {
    val ui by viewModel.ui.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(ui.message) {
        ui.message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); viewModel.consumeMessage() }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
    ) {
        TiimoHeader(
            title = "Kế hoạch ôn thi",
            subtitle = "Tự xếp vào giờ trống · tự dời khi bạn lỡ",
            leading = { SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", onBack) },
            actions = {
                if (!ui.editing && ui.plan.items.isNotEmpty()) {
                    SoftIconButton(Icons.Rounded.Tune, "Sửa kế hoạch", viewModel::startEditing)
                }
            }
        )
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))

        when {
            ui.candidates.isEmpty() && ui.plan.items.isEmpty() -> Empty(onAddExam)
            ui.editing -> Editor(ui, viewModel)
            else -> PlanView(ui, viewModel, onStartFocus)
        }
    }
}

@Composable
private fun Empty(onAddExam: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        IconTile(icon = Icons.Rounded.EventNote, color = PastelLilac, size = 80.dp, corner = 26.dp)
        Spacer(Modifier.height(14.dp))
        Text("Chưa có lịch thi sắp tới", style = MaterialTheme.typography.titleLarge)
        Text(
            "Thêm lịch thi (hoặc đồng bộ từ S-Link), UniPlan sẽ tự chia thời gian ôn vào những lúc bạn rảnh.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAddExam, shape = RoundedCornerShape(24.dp)) { Text("Thêm lịch thi") }
    }
}

// ───────────────────────── Chọn kỳ thi & số giờ ─────────────────────────

@Composable
private fun ColumnScope.Editor(ui: StudyPlanUi, vm: StudyPlanViewModel) {
    LazyColumn(
        Modifier.weight(1f),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Chọn kỳ thi và số giờ muốn ôn", style = MaterialTheme.typography.titleMedium)
            Text("Gợi ý mặc định: 3 giờ cho mỗi tín chỉ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(ui.candidates, key = { it.examId }) { c -> CandidateCard(c, ui.selection[c.examId], vm) }
        item {
            Text("Tối đa mỗi ngày", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90, 150, 240, 360).forEach { m ->
                    PillChip(text = hours(m), selected = ui.dailyCapMin == m, onClick = { vm.setDailyCap(m) })
                }
            }
            Text(
                "Hôm nào bạn báo \"Mệt\" ở trang chủ, giới hạn hôm đó và hôm sau sẽ tự giảm một nửa.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ui.plan.items.isNotEmpty()) {
            OutlinedButton(onClick = vm::cancelEditing, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(26.dp)) { Text("Huỷ") }
        }
        val total = ui.selection.values.sum()
        Button(
            onClick = vm::createPlan,
            enabled = ui.selection.isNotEmpty() && !ui.busy,
            modifier = Modifier.weight(2f).height(52.dp),
            shape = RoundedCornerShape(26.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, null); Spacer(Modifier.width(8.dp))
            Text("Xếp lịch ôn · ${hours(total)}")
        }
    }
}

@Composable
private fun CandidateCard(c: ExamCandidate, selectedMin: Int?, vm: StudyPlanViewModel) {
    val selected = selectedMin != null
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), c.examAt.toLocalDate())
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (selected) PastelLilac else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { vm.toggle(c) }.padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = selected, onCheckedChange = { vm.toggle(c) })
            Column(Modifier.weight(1f)) {
                Text(c.subjectName, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "${c.examLabel} · ${dowVi[c.examAt.dayOfWeek.value]} ${c.examAt.format(dm)} ${c.examAt.toLocalTime()} · còn $daysLeft ngày" +
                        (c.credits?.let { " · $it TC" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (selectedMin != null) {
            Row(Modifier.padding(start = 48.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SoftIconButton(Icons.Rounded.Remove, "Bớt 1 giờ", { vm.adjust(c.examId, -60) })
                Text(hours(selectedMin), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
                SoftIconButton(Icons.Rounded.Add, "Thêm 1 giờ", { vm.adjust(c.examId, 60) })
            }
        }
    }
}

// ───────────────────────── Theo dõi kế hoạch ─────────────────────────

@Composable
private fun ColumnScope.PlanView(ui: StudyPlanUi, vm: StudyPlanViewModel, onStartFocus: () -> Unit) {
    val now = LocalDateTime.now()
    LazyColumn(
        Modifier.weight(1f),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ui.plan.lastNote?.let { note ->
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PastelSky).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, null, tint = OnPastel)
                    Spacer(Modifier.width(10.dp))
                    Text(note, style = MaterialTheme.typography.bodyMedium, color = OnPastel)
                }
            }
        }
        // Buổi tiếp theo
        val next = ui.plan.items.flatMap { item -> item.blocks.map { item to it } }
            .filter { (_, b) -> b.state == PlanBlock.PLANNED && b.endsAt().isAfter(now) }
            .minByOrNull { (_, b) -> b.startsAt() }
        next?.let { (nextItem, b) ->
            item {
                val running = !b.startsAt().isAfter(now)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(PastelPeach).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(if (running) "Đang tới giờ ôn" else "Buổi ôn tiếp theo", style = MaterialTheme.typography.labelLarge, color = OnPastel.copy(alpha = 0.75f))
                        Text(nextItem.subjectName, style = MaterialTheme.typography.titleMedium, color = OnPastel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${dayLabel(b.date)} · ${b.start}–${b.end}", style = MaterialTheme.typography.bodyMedium, color = OnPastel)
                    }
                    Button(onClick = onStartFocus, shape = RoundedCornerShape(20.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null); Text("Tập trung")
                    }
                }
            }
        }
        items(ui.plan.items, key = { it.examId }) { PlanItemCard(it, vm) }
        item {
            OutlinedButton(onClick = { vm.replan() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Xếp lại toàn bộ theo lịch hiện tại")
            }
            Text(
                "Buổi ôn được tính là đã hoàn thành nếu bạn chạy phiên Tập trung ít nhất nửa thời lượng trong khung giờ đó.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

private fun dayLabel(date: String): String {
    val d = LocalDate.parse(date)
    val today = LocalDate.now()
    return when (d) {
        today -> "Hôm nay"
        today.plusDays(1) -> "Ngày mai"
        else -> "${dowVi[d.dayOfWeek.value]} ${d.format(dm)}"
    }
}

@Composable
private fun PlanItemCard(item: PlanItem, vm: StudyPlanViewModel) {
    var open by remember { mutableStateOf(false) }
    val progress = (item.doneMin.toFloat() / item.targetMin.coerceAtLeast(1)).coerceIn(0f, 1f)
    val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), item.examDate)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { open = !open }.padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.subjectName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${item.examLabel} · thi ${dayLabel(item.examAt.take(10))} · còn $daysLeft ngày",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${hours(item.doneMin)}/${hours(item.targetMin)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        SoftProgressBar(progress = progress, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(
            buildString {
                append("Đã lên lịch ${hours(item.plannedMin)}")
                if (item.missedCount > 0) append(" · lỡ ${item.missedCount} buổi (đã xếp bù)")
                val lacking = item.targetMin - item.doneMin - item.plannedMin
                if (lacking >= 30) append(" · còn thiếu ${hours(lacking)} do hết chỗ trống")
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (open) {
            Spacer(Modifier.height(8.dp))
            item.blocks.sortedBy { it.date + it.start }.forEach { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    val (icon, tint) = when (b.state) {
                        PlanBlock.DONE -> Icons.Rounded.CheckCircle to Color(0xFF2E7D32)
                        PlanBlock.MISSED -> Icons.Rounded.EventBusy to Color(0xFFC62828)
                        else -> Icons.Rounded.Schedule to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${dayLabel(b.date)} · ${b.start}–${b.end}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (b.state == PlanBlock.MISSED) {
                        TextButton(onClick = { vm.markDone(item.examId, b.blockId) }) { Text("Mình đã ôn") }
                    }
                }
            }
        }
    }
}
