package com.uniplan.app.data.repository

import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.data.local.db.MoodEntryEntity
import com.uniplan.app.domain.model.MoodLevel
import com.uniplan.app.util.DateTimeProvider
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MoodRepository @Inject constructor(
    private val db: AppDatabase,
    private val dateTimeProvider: DateTimeProvider
) {
    fun observeAll(): Flow<List<MoodEntryEntity>> = db.moodEntryDao().observeAll()

    fun observeBetween(from: String, to: String): Flow<List<MoodEntryEntity>> =
        db.moodEntryDao().observeBetween(from, to)

    suspend fun getRecent(limit: Int = 30): List<MoodEntryEntity> =
        db.moodEntryDao().getRecent(limit)

    suspend fun getTodayMood(): MoodEntryEntity? {
        val today = dateTimeProvider.today().toString()
        return db.moodEntryDao().getByDate(today)
    }

    suspend fun saveMood(mood: MoodLevel, note: String? = null) {
        val today = dateTimeProvider.today().toString()
        val nowMs = dateTimeProvider.nowMillis()
        val entry = MoodEntryEntity(
            date = today,
            mood = mood,
            note = note,
            createdAt = nowMs
        )
        // Check if exists for today, if so reuse its id
        val existing = db.moodEntryDao().getByDate(today)
        if (existing != null) {
            db.moodEntryDao().upsert(entry.copy(id = existing.id))
        } else {
            db.moodEntryDao().upsert(entry)
        }
    }
}
