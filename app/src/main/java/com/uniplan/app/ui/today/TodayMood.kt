package com.uniplan.app.ui.today

import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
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

// Check-in tâm trạng

internal data class MoodOption(val level: MoodLevel, val label: String, val color: Color)

internal val MoodOptions = listOf(
    MoodOption(MoodLevel.ENERGETIC, "Sung sức", PastelButter),
    MoodOption(MoodLevel.FOCUSED, "Tập trung", PastelSky),
    MoodOption(MoodLevel.NORMAL, "Bình thường", PastelMint),
    MoodOption(MoodLevel.TIRED, "Mệt mỏi", PastelLilac)
)

@Composable
internal fun MoodCheckIn(
    selected: MoodLevel?,
    onSelect: (MoodLevel) -> Unit,
    onHistory: () -> Unit
) {
    var expanded by remember(selected) { mutableStateOf(selected == null) }
    val current = MoodOptions.firstOrNull { it.level == selected }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .animateContentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (current != null) {
                IconTile(icon = AppIcons.mood(current.level), color = current.color, size = 32.dp, corner = 10.dp)
                Spacer(Modifier.width(10.dp))
                Text("Năng lượng hôm nay: ${current.label}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            } else {
                Text("Hôm nay bạn thấy thế nào?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            }
            Text(
                if (current != null && !expanded) "Đổi" else "Lịch sử",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { if (current != null && !expanded) expanded = true else onHistory() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MoodOptions.forEach { opt ->
                    val isSel = selected == opt.level
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .selectable(selected = isSel, role = Role.RadioButton, onClick = { onSelect(opt.level); expanded = false })
                            .padding(vertical = 4.dp)
                            .alpha(if (selected != null && !isSel) 0.5f else 1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(opt.color)
                                .then(if (isSel) Modifier.border(2.dp, OnPastel, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.mood(opt.level), contentDescription = null, tint = OnPastel, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            opt.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            // Chữ to: cho xuống 2 dòng thay vì bị cắt ("Bình thường")
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}
