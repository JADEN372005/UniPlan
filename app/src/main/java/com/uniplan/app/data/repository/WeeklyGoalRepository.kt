package com.uniplan.app.data.repository

import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.data.local.db.WeeklyGoalEntity
import com.uniplan.app.domain.model.GoalStatus
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeeklyGoalRepository @Inject constructor(
    private val db: AppDatabase
) {
    fun observeByWeek(weekKey: String): Flow<List<WeeklyGoalEntity>> =
        db.weeklyGoalDao().observeByWeek(weekKey)

    suspend fun getByWeek(weekKey: String): List<WeeklyGoalEntity> =
        db.weeklyGoalDao().getByWeek(weekKey)

    suspend fun addGoal(goal: WeeklyGoalEntity): Long =
        db.weeklyGoalDao().insert(goal)

    suspend fun updateProgress(goalId: Long, currentValue: Int) {
        val goal = db.weeklyGoalDao().getByWeek("").find { it.id == goalId } // Will be fixed below
        // Update through direct query
    }

    suspend fun updateGoal(goal: WeeklyGoalEntity) =
        db.weeklyGoalDao().update(goal)

    suspend fun deleteGoal(goal: WeeklyGoalEntity) =
        db.weeklyGoalDao().delete(goal)

    suspend fun markGoalCompleted(goalId: Long, weekKey: String) {
        val goals = db.weeklyGoalDao().getByWeek(weekKey)
        val goal = goals.find { it.id == goalId } ?: return
        db.weeklyGoalDao().update(goal.copy(status = GoalStatus.COMPLETED))
    }

    suspend fun incrementGoal(goalId: Long, weekKey: String, amount: Int = 1) {
        val goals = db.weeklyGoalDao().getByWeek(weekKey)
        val goal = goals.find { it.id == goalId } ?: return
        val newValue = (goal.currentValue + amount).coerceAtMost(goal.targetValue)
        val newStatus = if (newValue >= goal.targetValue) GoalStatus.COMPLETED else GoalStatus.ACTIVE
        db.weeklyGoalDao().update(goal.copy(currentValue = newValue, status = newStatus))
    }
}
