package com.uniplan.app.ui.academic

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uniplan.app.data.slink.CourseGrade
import com.uniplan.app.data.slink.ExamInfo
import com.uniplan.app.data.slink.PTIT_LETTERS
import com.uniplan.app.data.slink.ScheduleChange
import com.uniplan.app.ui.components.IconTile
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.components.TiimoHeader
import com.uniplan.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AcademicScreen(
    viewModel: AcademicViewModel,
    onBack: () -> Unit,
    onLinkSlink: () -> Unit,
    onOpenStudyPlan: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    // Màn hình được tạo lại mỗi khi quay về từ trang đăng nhập S-Link
    LaunchedEffect(Unit) { viewModel.refreshLinkState() }
    LaunchedEffect(state.message) {
        state.message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); viewModel.consumeMessage() }
    }
    var confirmUnlink by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        TiimoHeader(
            title = "Học vụ PTIT",
            subtitle = state.studentName?.let { "Đã liên kết · $it" } ?: "Đồng bộ từ S-Link",
            leading = { SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", onBack) },
            actions = {
                if (state.linked) {
                    if (state.syncing) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    else SoftIconButton(Icons.Rounded.Sync, "Đồng bộ ngay", viewModel::sync)
                }
            }
        )

        if (!state.linked) {
            NotLinked(onLinkSlink)
            return@Column
        }

        val snap = state.snapshot
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.navigationBarsPadding()
        ) {
            if (state.error != null) {
                item {
                    Banner(
                        Icons.Rounded.CloudOff, PastelRose,
                        state.error ?: "",
                        actionLabel = if (state.needLogin) "Đăng nhập lại" else "Thử lại",
                        onAction = if (state.needLogin) onLinkSlink else viewModel::sync
                    )
                }
            }
            if (snap.lastSync > 0) {
                item {
                    Text(
                        "Cập nhật lúc " + SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(snap.lastSync)) +
                            " · tự đồng bộ 2 lần/ngày",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (state.syncing) {
                item { Text("Đang tải dữ liệu học vụ lần đầu…", style = MaterialTheme.typography.bodyMedium) }
            }

            snap.summary?.let { sum ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("GPA tích luỹ", sum.cumGpa4?.let { "%.2f".format(it) } ?: "–", "hệ 10: ${sum.cumGpa10?.let { "%.2f".format(it) } ?: "–"}", PastelLilac, Modifier.weight(1f))
                        StatTile("Tín chỉ tích luỹ", "${sum.creditsAccumulated ?: "–"}", sum.standing?.let { "Học lực: $it" } ?: "", PastelMint, Modifier.weight(1f))
                    }
                }
                if ((sum.creditsOwed ?: 0) > 0) {
                    item {
                        Banner(Icons.Rounded.ReportProblem, PastelPeach,
                            "Bạn đang nợ ${sum.creditsOwed} tín chỉ toàn khoá — nên đăng ký học lại sớm.")
                    }
                }
            }

            // ── Cảnh báo dự thi ──
            val warnings = buildWarnings(snap.grades, snap.exams)
            if (warnings.isNotEmpty()) {
                item { Section("Cần chú ý") }
                items(warnings) { w -> Banner(Icons.Rounded.Warning, PastelRose, w) }
            }

            // ── Thay đổi gần đây ──
            if (snap.changes.isNotEmpty()) {
                item { Section("Thay đổi gần đây") }
                items(snap.changes.take(8)) { ChangeRow(it) }
            }

            // ── Lịch thi ──
            val upcoming = snap.exams.filter { it.startAt >= java.time.LocalDate.now().toString() }.sortedBy { it.startAt }
            if (upcoming.isNotEmpty()) {
                item {
                    SectionWithAction("Lịch thi sắp tới", "Lập kế hoạch ôn", onOpenStudyPlan)
                }
                items(upcoming) { ExamRow(it) }
            }

            // ── Điểm học kỳ này ──
            if (snap.grades.isNotEmpty()) {
                item { Section("Điểm học kỳ này · cần bao nhiêu điểm thi?") }
                items(snap.grades, key = { it.code }) { GradeCard(it) }
            }

            item {
                TextButton(onClick = { confirmUnlink = true }, modifier = Modifier.padding(top = 12.dp)) {
                    Icon(Icons.Rounded.LinkOff, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Huỷ liên kết S-Link")
                }
            }
        }
    }

    if (confirmUnlink) {
        AlertDialog(
            onDismissRequest = { confirmUnlink = false },
            title = { Text("Huỷ liên kết S-Link?") },
            text = { Text("App sẽ xoá phiên đăng nhập và dữ liệu học vụ đã lưu. Lịch học đã nhập vẫn giữ nguyên.") },
            confirmButton = { TextButton(onClick = { confirmUnlink = false; viewModel.unlink() }) { Text("Huỷ liên kết") } },
            dismissButton = { TextButton(onClick = { confirmUnlink = false }) { Text("Thôi") } }
        )
    }
}

private fun buildWarnings(grades: List<CourseGrade>, exams: List<ExamInfo>): List<String> {
    val out = mutableListOf<String>()
    val today = java.time.LocalDate.now().toString()
    grades.forEach { g ->
        val st = g.examStatus
        if (st != null && !st.contains("Đủ điều kiện", true) && !st.contains("Chưa xét", true)) out += "${g.name}: trạng thái thi \"$st\""
        val cc = g.attendanceScore
        if (cc != null && cc < 5.0) out += "${g.name}: điểm chuyên cần chỉ ${"%.1f".format(cc)} — kiểm tra số buổi vắng"
    }
    exams.filter { it.startAt >= today }.forEach { e ->
        if (e.eligibility != null && !e.eligibility.contains("Đủ điều kiện", true)) out += "${e.name}: ${e.eligibility}"
        else if (e.resultCondition != null && e.resultCondition != "Đạt") out += "${e.name}: điều kiện kết quả học tập \"${e.resultCondition}\""
        if (e.feeCondition != null && e.feeCondition != "Đủ") out += "${e.name}: điều kiện học phí \"${e.feeCondition}\""
    }
    return out.distinct()
}

@Composable
private fun NotLinked(onLink: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconTile(icon = Icons.Rounded.School, color = PastelSky, size = 84.dp, corner = 28.dp)
        Spacer(Modifier.height(16.dp))
        Text("Trợ lý học vụ", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Liên kết tài khoản S-Link để UniPlan tự theo dõi: đổi phòng, nghỉ học, học bù, lịch thi, " +
                "điều kiện dự thi, điểm thành phần và GPA — và báo cho bạn ngay khi có thay đổi.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onLink, shape = RoundedCornerShape(24.dp)) {
            Icon(Icons.Rounded.Link, null); Spacer(Modifier.width(8.dp)); Text("Liên kết S-Link")
        }
    }
}

@Composable
private fun StatTile(title: String, value: String, sub: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(color).padding(14.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = OnPastel.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = OnPastel, fontWeight = FontWeight.Bold)
        if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f))
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun SectionWithAction(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun Banner(icon: ImageVector, color: Color, text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(color).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = OnPastel, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = OnPastel, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) TextButton(onClick = onAction) { Text(actionLabel, color = OnPastel) }
    }
}

@Composable
private fun ChangeRow(c: ScheduleChange) {
    val (icon, color) = when (c.kind) {
        "ROOM" -> Icons.Rounded.MeetingRoom to PastelSky
        "TIME" -> Icons.Rounded.Schedule to PastelSky
        "CANCELLED" -> Icons.Rounded.EventBusy to PastelRose
        "ADDED" -> Icons.Rounded.EventAvailable to PastelMint
        "EXAM_NEW", "EXAM_MOVED" -> Icons.Rounded.Quiz to PastelPeach
        "GRADE" -> Icons.Rounded.Grade to PastelButter
        else -> Icons.Rounded.Info to PastelSand
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon = icon, color = color, size = 38.dp, corner = 12.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (c.appliedToSchedule) Text("Đã cập nhật vào lịch", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ExamRow(e: ExamInfo) {
    val ok = e.eligibility?.contains("Đủ điều kiện", true) != false && (e.resultCondition == null || e.resultCondition == "Đạt")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (ok) PastelPeach else PastelRose).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(e.startAt.substring(8, 10) + "/" + e.startAt.substring(5, 7), style = MaterialTheme.typography.titleSmall, color = OnPastel)
            Text(e.startAt.drop(11), style = MaterialTheme.typography.labelSmall, color = OnPastel.copy(alpha = 0.75f))
        }
        Column(Modifier.weight(1f)) {
            Text(e.name + (e.label?.let { " ($it)" } ?: ""), style = MaterialTheme.typography.bodyMedium, color = OnPastel, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(e.room, e.eligibility, e.resultCondition?.let { "KQHT: $it" }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f)
            )
        }
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, null, tint = OnPastel)
    }
}

@Composable
private fun GradeCard(g: CourseGrade) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { expanded = !expanded }
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(g.code, g.credits?.let { "$it TC" }, g.examStatus).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (g.total != null) {
                Text("${"%.1f".format(g.total)} ${g.letter ?: ""}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (g.parts.isEmpty()) {
            Text("Chưa có điểm thành phần", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            return@Column
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            g.parts.forEachIndexed { i, p ->
                PartChip(if (i == 0 && p.weight in 5..15) "CC" else "TP${i + 1}", p.score, p.weight)
            }
            PartChip("Thi", null, g.effectiveExamWeight)
        }
        if (g.total == null) {
            Spacer(Modifier.height(10.dp))
            val targets = if (expanded) PTIT_LETTERS.reversed() else PTIT_LETTERS.filter { it.first in setOf("A", "B+", "B", "C") }.reversed()
            Text("Điểm thi tối thiểu để đạt:", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.forEach { (letter, min) ->
                    val need = g.neededExamScore(min)
                    val (txt, col) = when {
                        need == null -> "?" to PastelSand
                        need <= 0.0 -> "✓" to PastelMint
                        need > 10.0 -> "—" to MaterialTheme.colorScheme.surfaceContainer
                        need >= 8.5 -> fmt(need) to PastelPeach
                        else -> fmt(need) to PastelSky
                    }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(col).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(letter, style = MaterialTheme.typography.labelMedium, color = OnPastel)
                        Text(txt, style = MaterialTheme.typography.titleSmall, color = OnPastel, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (g.missingParts > 0) {
                Text("Còn ${g.missingParts} điểm thành phần chưa công bố nên chưa tính được.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            } else {
                Text(if (expanded) "“—” là không thể đạt, “✓” là chắc chắn đạt." else "Chạm để xem đủ các mức điểm chữ",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun RowScope.PartChip(label: String, score: Double?, weight: Int) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.background).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$label · $weight%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(score?.let { fmt(it) } ?: "–", style = MaterialTheme.typography.titleSmall)
    }
}

private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(Locale.US, "%.2f", d).trimEnd('0').trimEnd('.')
