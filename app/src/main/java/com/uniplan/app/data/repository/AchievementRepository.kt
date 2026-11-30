package com.uniplan.app.data.repository

import com.uniplan.app.data.local.db.AchievementEntity
import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.domain.model.AchievementType
import com.uniplan.app.util.DateTimeProvider
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AchievementRepository @Inject constructor(
    private val db: AppDatabase,
    private val dateTimeProvider: DateTimeProvider
) {
    fun observeAll(): Flow<List<AchievementEntity>> = db.achievementDao().observeAll()

    suspend fun getAll(): List<AchievementEntity> = db.achievementDao().getAll()

    suspend fun isUnlocked(type: AchievementType): Boolean =
        db.achievementDao().getByType(type) != null

    suspend fun unlock(type: AchievementType): Boolean {
        if (isUnlocked(type)) return false
        val entity = AchievementEntity(
            achievementType = type,
            unlockedAt = dateTimeProvider.nowMillis()
        )
        db.achievementDao().insert(entity)
        return true
    }

    suspend fun markAllSeen() = db.achievementDao().markAllSeen()
}
