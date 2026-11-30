package com.uniplan.app.ui.mood

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.model.MoodLevel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodHistoryScreen(
    viewModel: MoodHistoryViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lịch sử tâm trạng") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { padding ->
        if (state.entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Chưa có dữ liệu tâm trạng", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Tổng quan 30 ngày", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            val recentEntries = state.entries.take(30)
                            val moodCounts = recentEntries.groupBy { it.mood }.mapValues { it.value.size }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MoodLevel.entries.forEach { mood ->
                                    val count = moodCounts[mood] ?: 0
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            com.uniplan.app.ui.components.AppIcons.mood(mood),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text("$count ngày", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    val consecutiveTired = state.entries.takeWhile { it.mood == MoodLevel.TIRED }.size
                    if (consecutiveTired >= 3) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE0B2))
                        ) {
                            Row(modifier = Modifier.padding(16.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFF4E342E), modifier = Modifier.padding(end = 8.dp))
                                Text(
                                    "$consecutiveTired ngày liên tiếp bạn chọn \"Mệt mỏi\" — hãy giảm khối lượng!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF4E342E)
                                )
                            }
                        }
                    }
                }

                items(state.entries) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(entry.date, style = MaterialTheme.typography.titleSmall)
                                entry.note?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                text = when (entry.mood) {
                                    MoodLevel.ENERGETIC -> "Sung sức"
                                    MoodLevel.FOCUSED -> "Tập trung"
                                    MoodLevel.NORMAL -> "Bình thường"
                                    MoodLevel.TIRED -> "Mệt mỏi"
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
