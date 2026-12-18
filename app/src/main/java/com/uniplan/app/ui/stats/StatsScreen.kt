package com.uniplan.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.School
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.model.BlockCategory
import com.uniplan.app.domain.model.MoodLevel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onNavigateToCoinJar: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToAchievements: () -> Unit = {},
    onNavigateToMoodHistory: () -> Unit = {},
    onOpenAcademic: () -> Unit = {},
    onOpenStudyPlan: () -> Unit = {},
    onOpenGroup: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Thống kê & Phân tích") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Lối vào 3 tính năng học tập
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeatureTile("Học vụ PTIT", "GPA · điểm · lịch thi", androidx.compose.material.icons.Icons.Rounded.School, com.uniplan.app.ui.theme.PastelSky, Modifier.weight(1f), onOpenAcademic)
                    FeatureTile("Kế hoạch ôn", "Tự xếp & tự dời", androidx.compose.material.icons.Icons.Rounded.EventNote, com.uniplan.app.ui.theme.PastelLilac, Modifier.weight(1f), onOpenStudyPlan)
                    FeatureTile("Rảnh chung", "Họp nhóm qua QR", androidx.compose.material.icons.Icons.Rounded.Groups, com.uniplan.app.ui.theme.PastelMint, Modifier.weight(1f), onOpenGroup)
                }
            }

            // Overview Card
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Tổng quan 7 ngày qua", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill("${state.completedCount}", "Nhiệm vụ xong")
                            StatPill("${state.totalFocusMinutes}m", "Tập trung")
                            StatPill("${state.onTimeRatePercent}%", "Đúng hạn")
                        }
                    }
                }
            }

            // Focus by Subject Bar Chart
            if (state.subjectFocusBars.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Thời gian tập trung theo môn", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            val maxMin = (state.subjectFocusBars.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
                            state.subjectFocusBars.forEach { bar ->
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(bar.subjectName, style = MaterialTheme.typography.bodySmall)
                                        Text("${bar.minutes} phút", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    val fraction = (bar.minutes.toFloat() / maxMin).coerceIn(0.05f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(bar.color))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // BlockCategory Pie Chart
            if (state.categorySlices.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Phân bổ khối thời gian", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            val total = state.categorySlices.sumOf { it.count }.coerceAtLeast(1)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Canvas(modifier = Modifier.size(110.dp)) {
                                    var startAngle = -90f
                                    state.categorySlices.forEach { slice ->
                                        val sweep = 360f * slice.count / total
                                        drawArc(
                                            color = categoryColor(slice.category),
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = true,
                                            size = Size(size.width, size.height)
                                        )
                                        startAngle += sweep
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    state.categorySlices.forEach { slice ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(categoryColor(slice.category))
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${categoryLabel(slice.category)}: ${slice.count}",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // GitHub-style Coin Heatmap (28 days)
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Hoạt động 28 ngày qua", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        val today = LocalDate.now()
                        val days = (27 downTo 0).map { today.minusDays(it.toLong()) }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            days.chunked(7).forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    week.forEach { day ->
                                        val count = state.coinHeatmap[day] ?: 0
                                        val cellColor = when {
                                            count == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                            count == 1 -> Color(0xFFA5D6A7)
                                            count <= 3 -> Color(0xFF66BB6A)
                                            else -> Color(0xFF2E7D32)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(cellColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (count > 0) {
                                                Text(
                                                    "$count",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mood Trend Line
            if (state.moodTrend.size >= 2) {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Xu hướng năng lượng & tâm trạng", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            val lineColor = MaterialTheme.colorScheme.primary
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(90.dp)
                            ) {
                                val pts = state.moodTrend
                                val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
                                val path = Path()
                                pts.forEachIndexed { idx, entry ->
                                    val score = when (entry.mood) {
                                        MoodLevel.ENERGETIC -> 4f
                                        MoodLevel.FOCUSED -> 3f
                                        MoodLevel.NORMAL -> 2f
                                        MoodLevel.TIRED -> 1f
                                    }
                                    val x = idx * stepX
                                    val y = size.height - ((score - 1f) / 3f) * (size.height - 16f) - 8f
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    drawCircle(lineColor, radius = 6f, center = Offset(x, y))
                                }
                                drawPath(path, color = lineColor, style = Stroke(width = 4f))
                            }
                        }
                    }
                }
            }

            // Navigation Cards
            item {
                Card(onClick = onNavigateToCoinJar, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Trời sao tháng này", style = MaterialTheme.typography.titleMedium)
                            Text("Ngắm những ngôi sao bạn đã thắp", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Card(onClick = onNavigateToAchievements, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Huy hiệu thành tích", style = MaterialTheme.typography.titleMedium)
                            Text("Xem các huy hiệu đã mở khóa", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            item {
                Card(onClick = onNavigateToMoodHistory, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Lịch sử tâm trạng", style = MaterialTheme.typography.titleMedium)
                            Text("Theo dõi năng lượng & cảnh báo kiệt sức", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Default.Mood, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatPill(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private fun categoryColor(cat: BlockCategory): Color = when (cat) {
    BlockCategory.STUDY -> Color(0xFFFF6F61)
    BlockCategory.WORK -> Color(0xFF42A5F5)
    BlockCategory.REST -> Color(0xFF66BB6A)
    BlockCategory.EXERCISE -> Color(0xFFFFCA28)
    BlockCategory.OTHER -> Color(0xFFAB47BC)
}

private fun categoryLabel(cat: BlockCategory): String = when (cat) {
    BlockCategory.STUDY -> "Học tập"
    BlockCategory.WORK -> "Làm việc"
    BlockCategory.REST -> "Nghỉ ngơi"
    BlockCategory.EXERCISE -> "Thể dục"
    BlockCategory.OTHER -> "Khác"
}


@Composable
private fun FeatureTile(
    title: String,
    sub: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        com.uniplan.app.ui.components.IconTile(icon = icon, color = Color.White.copy(alpha = 0.6f), size = 36.dp, corner = 12.dp)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = com.uniplan.app.ui.theme.OnPastel)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = com.uniplan.app.ui.theme.OnPastel.copy(alpha = 0.75f))
    }
}
