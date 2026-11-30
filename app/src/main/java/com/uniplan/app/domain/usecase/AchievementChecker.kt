package com.uniplan.app.domain.usecase

import com.uniplan.app.data.repository.AchievementRepository
import com.uniplan.app.data.repository.CoinJarRepository
import com.uniplan.app.data.repository.FocusRepository
import com.uniplan.app.data.repository.MoodRepository
import com.uniplan.app.data.repository.TaskRepository
import com.uniplan.app.domain.model.AchievementType
import com.uniplan.app.domain.model.TaskStatus
import com.uniplan.app.util.DateTimeProvider
import kotlinx.coroutines.flow.first
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AchievementChecker @Inject constructor(
    private val achievementRepository: AchievementRepository,
    private val taskRepository: TaskRepository,
    private val focusRepository: FocusRepository,
    private val coinJarRepository: CoinJarRepository,
    private val moodRepository: MoodRepository,
    private val dateTimeProvider: DateTimeProvider
) {
    suspend fun checkAll(): List<AchievementType> {
        val newlyUnlocked = mutableListOf<AchievementType>()

        // Task achievements
        val allTasks = taskRepository.allTasksFlow.first()
        val doneTasks = allTasks.filter { it.status == TaskStatus.DONE }

        if (doneTasks.isNotEmpty() && achievementRepository.unlock(AchievementType.FIRST_TASK))
            newlyUnlocked.add(AchievementType.FIRST_TASK)
        if (doneTasks.size >= 10 && achievementRepository.unlock(AchievementType.TEN_TASKS))
            newlyUnlocked.add(AchievementType.TEN_TASKS)
        if (doneTasks.size >= 50 && achievementRepository.unlock(AchievementType.FIFTY_TASKS))
            newlyUnlocked.add(AchievementType.FIFTY_TASKS)
        if (doneTasks.size >= 100 && achievementRepository.unlock(AchievementType.HUNDRED_TASKS))
            newlyUnlocked.add(AchievementType.HUNDRED_TASKS)

        // Early bird: completed a task 2+ days before deadline
        val earlyBird = doneTasks.any { task ->
            if (task.dueAt != null && task.completedAt != null) {
                try {
                    val dueMs = java.time.LocalDateTime.parse(task.dueAt)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    (dueMs - task.completedAt) > 2 * 24 * 60 * 60 * 1000L
                } catch (_: Exception) { false }
            } else false
        }
        if (earlyBird && achievementRepository.unlock(AchievementType.EARLY_BIRD))
            newlyUnlocked.add(AchievementType.EARLY_BIRD)

        // Perfect week: check if any week has all tasks done on time
        val onTimeTasks = doneTasks.filter { task ->
            if (task.dueAt != null && task.completedAt != null) {
                try {
                    val dueMs = java.time.LocalDateTime.parse(task.dueAt)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    task.completedAt <= dueMs
                } catch (_: Exception) { true }
            } else true
        }
        if (onTimeTasks.size >= 5 && achievementRepository.unlock(AchievementType.PERFECT_WEEK))
            newlyUnlocked.add(AchievementType.PERFECT_WEEK)

        // Focus achievements
        val nowMs = dateTimeProvider.nowMillis()
        val totalFocusSec = focusRepository.observeTotalFocusTime(0L, nowMs).first() ?: 0
        val totalFocusHours = totalFocusSec / 3600

        if (totalFocusSec > 0 && achievementRepository.unlock(AchievementType.FIRST_FOCUS))
            newlyUnlocked.add(AchievementType.FIRST_FOCUS)
        if (totalFocusHours >= 10 && achievementRepository.unlock(AchievementType.TEN_HOURS_FOCUS))
            newlyUnlocked.add(AchievementType.TEN_HOURS_FOCUS)
        if (totalFocusHours >= 50 && achievementRepository.unlock(AchievementType.FIFTY_HOURS_FOCUS))
            newlyUnlocked.add(AchievementType.FIFTY_HOURS_FOCUS)
        if (totalFocusHours >= 100 && achievementRepository.unlock(AchievementType.FOCUS_MASTER))
            newlyUnlocked.add(AchievementType.FOCUS_MASTER)

        // Coin achievements
        val monthKey = dateTimeProvider.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))
        val coins = coinJarRepository.getCoinsByMonth(monthKey)
        if (coins.size >= 100 && achievementRepository.unlock(AchievementType.COIN_COLLECTOR_100))
            newlyUnlocked.add(AchievementType.COIN_COLLECTOR_100)

        // Mood streak achievements
        val recentMoods = moodRepository.getRecent(30)
        if (recentMoods.size >= 7 && achievementRepository.unlock(AchievementType.WEEK_STREAK_7))
            newlyUnlocked.add(AchievementType.WEEK_STREAK_7)
        if (recentMoods.size >= 30 && achievementRepository.unlock(AchievementType.STREAK_KING))
            newlyUnlocked.add(AchievementType.STREAK_KING)
        if (recentMoods.size >= 30 && achievementRepository.unlock(AchievementType.WEEK_STREAK_30))
            newlyUnlocked.add(AchievementType.WEEK_STREAK_30)

        return newlyUnlocked
    }
}
