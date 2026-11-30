package com.uniplan.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.model.*
import com.uniplan.app.ui.theme.OnPastel

/**
 * Bộ icon thống nhất của UniPlan: Material Symbols bo tròn (Rounded), nét đều,
 * đặt trong ô màu pastel. Không dùng emoji để giao diện gọn và đồng bộ.
 */
object AppIcons {
    fun classType(t: ClassType): ImageVector = when (t) {
        ClassType.LECTURE -> Icons.Rounded.School
        ClassType.PRACTICE -> Icons.Rounded.EditNote
        ClassType.LAB -> Icons.Rounded.Science
    }

    fun blockCategory(c: BlockCategory): ImageVector = when (c) {
        BlockCategory.STUDY -> Icons.AutoMirrored.Rounded.MenuBook
        BlockCategory.WORK -> Icons.Rounded.Work
        BlockCategory.REST -> Icons.Rounded.LocalCafe
        BlockCategory.EXERCISE -> Icons.AutoMirrored.Rounded.DirectionsRun
        BlockCategory.OTHER -> Icons.Rounded.AutoAwesome
    }

    fun taskType(t: TaskType): ImageVector = when (t) {
        TaskType.ASSIGNMENT -> Icons.AutoMirrored.Rounded.Assignment
        TaskType.EXAM_PREP -> Icons.Rounded.LocalLibrary
        TaskType.PROJECT -> Icons.Rounded.Extension
        TaskType.PERSONAL -> Icons.Rounded.Spa
    }

    fun mood(m: MoodLevel): ImageVector = when (m) {
        MoodLevel.ENERGETIC -> Icons.Rounded.Bolt
        MoodLevel.FOCUSED -> Icons.Rounded.Psychology
        MoodLevel.NORMAL -> Icons.Rounded.SentimentSatisfied
        MoodLevel.TIRED -> Icons.Rounded.Bedtime
    }

    fun goal(g: GoalType): ImageVector = when (g) {
        GoalType.FOCUS_HOURS -> Icons.Rounded.Timer
        GoalType.TASKS_COMPLETED -> Icons.Rounded.TaskAlt
        GoalType.ATTENDANCE -> Icons.Rounded.School
    }

    fun achievement(a: AchievementType): ImageVector = when (a) {
        AchievementType.EARLY_BIRD -> Icons.Rounded.WbTwilight
        AchievementType.FOCUS_MASTER -> Icons.Rounded.SelfImprovement
        AchievementType.PERFECT_WEEK -> Icons.Rounded.Star
        AchievementType.STREAK_KING -> Icons.Rounded.Whatshot
        AchievementType.FIRST_TASK -> Icons.Rounded.TaskAlt
        AchievementType.TEN_TASKS -> Icons.Rounded.Flag
        AchievementType.FIFTY_TASKS -> Icons.Rounded.FitnessCenter
        AchievementType.HUNDRED_TASKS -> Icons.Rounded.RocketLaunch
        AchievementType.FIRST_FOCUS -> Icons.Rounded.Timer
        AchievementType.TEN_HOURS_FOCUS -> Icons.Rounded.HourglassBottom
        AchievementType.FIFTY_HOURS_FOCUS -> Icons.Rounded.MilitaryTech
        AchievementType.WEEK_STREAK_7 -> Icons.Rounded.LocalFireDepartment
        AchievementType.WEEK_STREAK_30 -> Icons.Rounded.CalendarMonth
        AchievementType.COIN_COLLECTOR_100 -> Icons.Rounded.AutoAwesome
    }

    val exam: ImageVector get() = Icons.Rounded.Quiz
    val note: ImageVector get() = Icons.Rounded.EditNote
    val assistant: ImageVector get() = Icons.Rounded.AutoAwesome
}

/** Ô vuông bo tròn chứa icon nét – thay cho EmojiTile. */
@Composable
fun IconTile(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    corner: Dp = 16.dp,
    tint: Color = OnPastel
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}
