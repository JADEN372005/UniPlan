package com.uniplan.app.ui.timeline

import com.uniplan.app.ui.components.DatePickerField
import com.uniplan.app.ui.components.TimePickerField

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.model.BlockCategory
import com.uniplan.app.domain.model.RepeatRule
import com.uniplan.app.util.VietnameseText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeBlockFormScreen(
    viewModel: TimeBlockFormViewModel,
    blockId: Long,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(blockId) {
        viewModel.load(blockId)
    }

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (blockId == 0L) "Thêm khối thời gian" else "Sửa khối thời gian") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = { viewModel.updateTitle(it) },
                label = { Text("Tên khối thời gian (ví dụ: Tự học Android)") },
                modifier = Modifier.fillMaxWidth()
            )

            DatePickerField(
                label = "Ngày",
                date = state.date,
                onDateChange = { viewModel.updateDate(it) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimePickerField(
                    label = "Bắt đầu",
                    time = state.startTime,
                    onTimeChange = { viewModel.updateStartTime(it) },
                    modifier = Modifier.weight(1f)
                )
                TimePickerField(
                    label = "Kết thúc",
                    time = state.endTime,
                    onTimeChange = { viewModel.updateEndTime(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Danh mục", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.category == BlockCategory.STUDY,
                    onClick = { viewModel.updateCategory(BlockCategory.STUDY) },
                    label = { Text("Tự học") }
                )
                FilterChip(
                    selected = state.category == BlockCategory.WORK,
                    onClick = { viewModel.updateCategory(BlockCategory.WORK) },
                    label = { Text("Làm thêm") }
                )
                FilterChip(
                    selected = state.category == BlockCategory.REST,
                    onClick = { viewModel.updateCategory(BlockCategory.REST) },
                    label = { Text("Nghỉ ngơi") }
                )
                FilterChip(
                    selected = state.category == BlockCategory.EXERCISE,
                    onClick = { viewModel.updateCategory(BlockCategory.EXERCISE) },
                    label = { Text("Thể dục") }
                )
            }

            Text("Lặp lại", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.repeatRule == RepeatRule.NONE,
                    onClick = { viewModel.updateRepeat(RepeatRule.NONE) },
                    label = { Text("Không") }
                )
                FilterChip(
                    selected = state.repeatRule == RepeatRule.DAILY,
                    onClick = { viewModel.updateRepeat(RepeatRule.DAILY) },
                    label = { Text("Hằng ngày") }
                )
                FilterChip(
                    selected = state.repeatRule == RepeatRule.WEEKLY,
                    onClick = { viewModel.updateRepeat(RepeatRule.WEEKLY) },
                    label = { Text("Mỗi ${VietnameseText.dayShort(state.date.dayOfWeek.value)}") }
                )
            }
            if (state.repeatRule != RepeatRule.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Có ngày kết thúc", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = state.repeatUntil != null,
                        onCheckedChange = { on -> viewModel.updateRepeatUntil(if (on) state.date.plusWeeks(15) else null) }
                    )
                }
                state.repeatUntil?.let { until ->
                    DatePickerField(
                        label = "Lặp đến hết ngày",
                        date = until,
                        onDateChange = { viewModel.updateRepeatUntil(it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (blockId != 0L) {
                    Text(
                        "Thay đổi sẽ áp dụng cho cả chuỗi lặp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.error != null) {
                Text(state.error!!, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { viewModel.save() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Lưu khối thời gian")
            }
            if (blockId != 0L) {
                OutlinedButton(
                    onClick = { viewModel.delete() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (state.repeatRule == RepeatRule.NONE) "Xoá khối thời gian" else "Xoá cả chuỗi lặp")
                }
            }
        }
    }
}
