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

// Bottom sheet mục tiêu tuần, thêm nhanh và hộp thoại mục tiêu

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalsSheet(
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
internal fun QuickAddSheet(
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
internal fun AddOption(icon: ImageVector, label: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
internal fun AddWeeklyGoalDialog(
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
