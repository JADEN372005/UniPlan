package com.uniplan.app.ui.achievements

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.model.AchievementType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementScreen(
    viewModel: AchievementViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val unlockedTypes = state.unlocked.map { it.achievementType }.toSet()

    LaunchedEffect(Unit) { viewModel.markSeen() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Thành tựu & Huy hiệu") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.uniplan.app.ui.components.IconTile(icon = Icons.Rounded.EmojiEvents, color = com.uniplan.app.ui.theme.PastelButter, size = 48.dp, corner = 16.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("${unlockedTypes.size} / ${AchievementType.entries.size}", style = MaterialTheme.typography.titleLarge)
                        Text("huy hiệu đã mở khóa", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AchievementType.entries) { type ->
                    val isUnlocked = type in unlockedTypes
                    Card(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .alpha(if (isUnlocked) 1f else 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUnlocked) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            androidx.compose.material3.Icon(
                                com.uniplan.app.ui.components.AppIcons.achievement(type),
                                contentDescription = null,
                                tint = if (isUnlocked) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = achievementName(type),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}


fun achievementName(type: AchievementType): String = when (type) {
    AchievementType.EARLY_BIRD -> "Early Bird"
    AchievementType.FOCUS_MASTER -> "Focus Master"
    AchievementType.PERFECT_WEEK -> "Perfect Week"
    AchievementType.STREAK_KING -> "Streak King"
    AchievementType.FIRST_TASK -> "Nhiệm vụ đầu"
    AchievementType.TEN_TASKS -> "10 Nhiệm vụ"
    AchievementType.FIFTY_TASKS -> "50 Nhiệm vụ"
    AchievementType.HUNDRED_TASKS -> "100 Nhiệm vụ"
    AchievementType.FIRST_FOCUS -> "Tập trung đầu"
    AchievementType.TEN_HOURS_FOCUS -> "10h Focus"
    AchievementType.FIFTY_HOURS_FOCUS -> "50h Focus"
    AchievementType.WEEK_STREAK_7 -> "7 ngày streak"
    AchievementType.WEEK_STREAK_30 -> "30 ngày streak"
    AchievementType.COIN_COLLECTOR_100 -> "100 xu"
}
