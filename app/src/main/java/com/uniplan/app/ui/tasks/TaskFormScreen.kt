package com.uniplan.app.ui.tasks

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.TaskType
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.components.AppIcons
import com.uniplan.app.ui.components.IconTile
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.*
import com.uniplan.app.ui.theme.*
import com.uniplan.app.util.VietnameseText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

@Composable
fun TaskFormScreen(
    viewModel: TaskFormViewModel,
    taskId: Long,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(taskId) { viewModel.load(taskId) }
    LaunchedEffect(state.isSaved) { if (state.isSaved) onBack() }

    fun pickDate() {
        val d = state.dueAt
        DatePickerDialog(
            context,
            { _, y, m, day -> viewModel.updateDueAt(LocalDateTime.of(LocalDate.of(y, m + 1, day), d.toLocalTime())) },
            d.year, d.monthValue - 1, d.dayOfMonth
        ).show()
    }

    fun pickTime() {
        val d = state.dueAt
        TimePickerDialog(
            context,
            { _, h, min -> viewModel.updateDueAt(d.with(LocalTime.of(h, min))) },
            d.hour, d.minute, true
        ).show()
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Xoá nhiệm vụ này?") },
            text = { Text("Nhiệm vụ và các việc con sẽ bị xoá. Ngôi sao đã thắp (nếu có) vẫn được giữ.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; viewModel.delete() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = CircleShape
                ) { Text("Xoá") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Huỷ") } }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // ── Thanh trên ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", onBack)
            Text(
                if (taskId == 0L) "Việc mới" else "Sửa việc",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp)
            )
            if (taskId != 0L) {
                SoftIconButton(
                    icon = Icons.Default.Delete,
                    contentDescription = "Xoá nhiệm vụ",
                    onClick = { showDeleteConfirm = true },
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Tiêu đề & mô tả ──
            FormCard {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::updateTitle,
                    label = { Text("Tên việc") },
                    placeholder = { Text("vd: Nộp báo cáo Android") },
                    singleLine = true,
                    isError = state.error != null && state.title.isBlank(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::updateDescription,
                    label = { Text("Ghi chú (tuỳ chọn)") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── Loại việc ──
            FormCard(title = "Loại việc") {
                val types = listOf(
                    Triple(TaskType.ASSIGNMENT, AppIcons.taskType(TaskType.ASSIGNMENT), "Bài tập"),
                    Triple(TaskType.EXAM_PREP, AppIcons.taskType(TaskType.EXAM_PREP), "Ôn thi"),
                    Triple(TaskType.PROJECT, AppIcons.taskType(TaskType.PROJECT), "Dự án"),
                    Triple(TaskType.PERSONAL, AppIcons.taskType(TaskType.PERSONAL), "Cá nhân")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEach { (t, icon, label) ->
                        ChoiceTile(
                            icon = icon,
                            label = label,
                            selected = state.taskType == t,
                            color = PastelSky,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.updateTaskType(t) }
                        )
                    }
                }
            }

            // ── Môn học ──
            if (state.subjects.isNotEmpty()) {
                FormCard(title = "Môn học") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            SelectChip(
                                text = "Không gắn môn",
                                selected = state.selectedSubjectId == null,
                                dotColor = null,
                                onClick = { viewModel.updateSubject(null) }
                            )
                        }
                        items(state.subjects, key = { it.id }) { sub ->
                            SelectChip(
                                text = sub.name,
                                selected = state.selectedSubjectId == sub.id,
                                dotColor = Color(sub.color),
                                onClick = { viewModel.updateSubject(sub.id) }
                            )
                        }
                    }
                }
            }

            // ── Mức ưu tiên ──
            FormCard(title = "Mức ưu tiên") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceTile(Icons.Rounded.Eco, "Thấp", state.priority == Priority.LOW, PastelMint, Modifier.weight(1f)) {
                        viewModel.updatePriority(Priority.LOW)
                    }
                    ChoiceTile(Icons.Rounded.WbSunny, "Vừa", state.priority == Priority.MEDIUM, PastelButter, Modifier.weight(1f)) {
                        viewModel.updatePriority(Priority.MEDIUM)
                    }
                    ChoiceTile(Icons.Rounded.Whatshot, "Cao", state.priority == Priority.HIGH, PastelRose, Modifier.weight(1f)) {
                        viewModel.updatePriority(Priority.HIGH)
                    }
                }
            }

            // ── Hạn nộp ──
            FormCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(icon = Icons.Rounded.Alarm, color = PastelPeach, size = 36.dp, corner = 12.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hạn nộp", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.hasDueDate) VietnameseText.relativeDue(state.dueAt, LocalDateTime.now())
                            else "Không có hạn",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.hasDueDate && state.dueAt.isBefore(LocalDateTime.now()))
                                MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.hasDueDate, onCheckedChange = viewModel::updateHasDueDate)
                }

                AnimatedVisibility(visible = state.hasDueDate) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        // Ô ngày & ô giờ
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PickerBox(
                                label = "Ngày",
                                value = "${VietnameseText.dayShort(state.dueAt.dayOfWeek.value)}, ${VietnameseText.shortDate(state.dueAt.toLocalDate())}/${state.dueAt.year}",
                                icon = Icons.Rounded.CalendarMonth,
                                modifier = Modifier.weight(1.4f),
                                onClick = { pickDate() }
                            )
                            PickerBox(
                                label = "Giờ",
                                value = VietnameseText.time(state.dueAt.toLocalTime()),
                                icon = Icons.Rounded.Schedule,
                                modifier = Modifier.weight(1f),
                                onClick = { pickTime() }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        // Chọn nhanh
                        val today = LocalDate.now()
                        val quick = listOf(
                            "Tối nay" to LocalDateTime.of(today, LocalTime.of(23, 59)),
                            "Ngày mai" to LocalDateTime.of(today.plusDays(1), LocalTime.of(23, 59)),
                            "Chủ nhật" to LocalDateTime.of(
                                today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)), LocalTime.of(23, 59)
                            ),
                            "1 tuần nữa" to LocalDateTime.of(today.plusWeeks(1), LocalTime.of(23, 59))
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quick) { (label, dt) ->
                                SelectChip(
                                    text = label,
                                    selected = state.dueAt == dt,
                                    dotColor = null,
                                    onClick = { viewModel.updateDueAt(dt) }
                                )
                            }
                        }
                    }
                }
            }

            // ── Việc con ──
            FormCard(title = "Việc con · ${state.subtasks.size}") {
                // Nút nhờ AI chia nhỏ việc
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(enabled = !state.isBreakingDown) { viewModel.breakDownWithAi() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isBreakingDown) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (state.isBreakingDown) "Trợ lý đang chia nhỏ…" else "Chia nhỏ bằng trợ lý AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                state.aiMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                state.subtasks.forEachIndexed { idx, st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${idx + 1}.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        Text(st.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.removeSubtask(idx) }) {
                            Icon(Icons.Default.Close, contentDescription = "Xoá việc con", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                var subtaskInput by remember { mutableStateOf("") }
                val addSub = {
                    viewModel.addSubtask(subtaskInput)
                    subtaskInput = ""
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = subtaskInput,
                        onValueChange = { subtaskInput = it },
                        placeholder = { Text("Thêm một bước nhỏ…") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { addSub() }),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = { addSub() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Thêm việc con")
                        }
                    }
                }
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
        }

        // ── Nút lưu ──
        Button(
            onClick = viewModel::save,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background
            ),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(if (taskId == 0L) "Lưu việc" else "Lưu thay đổi", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun FormCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(16.dp)
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

@Composable
private fun ChoiceTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) color else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (selected) Modifier.border(2.dp, OnPastel, RoundedCornerShape(18.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) OnPastel else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) OnPastel else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun SelectChip(
    text: String,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun PickerBox(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}
