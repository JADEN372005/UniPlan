package com.uniplan.app.backup

import androidx.room.withTransaction
import com.uniplan.app.BuildConfig
import com.uniplan.app.data.local.db.*
import com.uniplan.app.domain.model.CoinSource
import com.uniplan.app.domain.model.CoinTier
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.TaskStatus
import com.uniplan.app.notification.ReminderScheduler
import com.uniplan.app.util.DateTimeProvider
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

sealed class RestoreResult {
    data class Success(val itemCount: Int) : RestoreResult()
    data class Error(val message: String) : RestoreResult()
}

@Singleton
class BackupManager @Inject constructor(
    private val db: AppDatabase,
    private val json: Json,
    private val dateTimeProvider: DateTimeProvider,
    private val reminderScheduler: ReminderScheduler,
) {
    companion object {
        const val SCHEMA_VERSION = 2
    }

    suspend fun exportJson(): String {
        val dao = db.backupDao()
        val dto = db.withTransaction {
            BackupDto(
                schemaVersion = SCHEMA_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                exportedAt = dateTimeProvider.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")),
                semesters = dao.semesters(),
                subjects = dao.subjects(),
                classSessions = dao.classSessions(),
                classExceptions = dao.classExceptions(),
                tasks = dao.tasks(),
                subtasks = dao.subtasks(),
                exams = dao.exams(),
                timeBlocks = dao.timeBlocks(),
                reminders = dao.reminders(),
                focusSessions = dao.focusSessions(),
                coins = dao.coins(),
                jarMonths = dao.jarMonths(),
                moodEntries = dao.moodEntries(),
                weeklyGoals = dao.weeklyGoals(),
                notes = dao.notes(),
                achievements = dao.achievements(),
            )
        }
        return json.encodeToString(BackupDto.serializer(), dto)
    }

    suspend fun restoreJson(jsonString: String): RestoreResult {
        // Đọc & kiểm tra tệp TRƯỚC khi xoá dữ liệu hiện tại
        val dto = try {
            json.decodeFromString(BackupDto.serializer(), jsonString)
        } catch (e: SerializationException) {
            return RestoreResult.Error("Tệp sao lưu không hợp lệ: ${e.message?.take(160)}")
        } catch (e: IllegalArgumentException) {
            return RestoreResult.Error("Tệp sao lưu không hợp lệ: ${e.message?.take(160)}")
        }

        if (dto.schemaVersion > SCHEMA_VERSION) {
            return RestoreResult.Error("Tệp được tạo bởi phiên bản mới hơn, vui lòng cập nhật ứng dụng")
        }

        return try {
            val dao = db.backupDao()
            db.withTransaction {
                db.clearAllTables()
                // Thứ tự chèn theo khoá ngoại: bảng cha trước
                dao.insertSemesters(dto.semesters)
                dao.insertSubjects(dto.subjects)
                dao.insertClassSessions(dto.classSessions)
                dao.insertClassExceptions(dto.classExceptions)
                dao.insertTasks(dto.tasks)
                dao.insertSubtasks(dto.subtasks)
                dao.insertExams(dto.exams)
                dao.insertTimeBlocks(dto.timeBlocks)
                dao.insertReminders(dto.reminders)
                dao.insertFocusSessions(dto.focusSessions)
                dao.insertJarMonths(dto.jarMonths)
                dao.insertMoodEntries(dto.moodEntries)
                dao.insertWeeklyGoals(dto.weeklyGoals)
                dao.insertNotes(dto.notes)
                dao.insertAchievements(dto.achievements)
                if (dto.coins.isNotEmpty()) {
                    dao.insertCoins(dto.coins)
                } else {
                    // Tệp rất cũ chưa có "coins": tạo lại sao từ các việc đã hoàn thành
                    dao.insertCoins(dto.tasks.filter { it.status == TaskStatus.DONE }.map(::coinFromTask))
                }
            }
            reminderScheduler.rescheduleAll()
            RestoreResult.Success(dto.itemCount())
        } catch (e: Exception) {
            // withTransaction đã rollback → dữ liệu cũ vẫn còn nguyên
            RestoreResult.Error("Không khôi phục được (dữ liệu cũ được giữ nguyên): ${e.message?.take(160)}")
        }
    }

    private fun coinFromTask(t: TaskEntity): CoinEntity {
        val completed = Instant.ofEpochMilli(t.completedAt ?: t.updatedAt)
            .atZone(dateTimeProvider.zone()).toLocalDateTime()
        val tier = when (t.priority) {
            Priority.LOW -> CoinTier.BRONZE
            Priority.MEDIUM -> CoinTier.SILVER
            Priority.HIGH -> CoinTier.GOLD
        }
        return CoinEntity(
            monthKey = completed.format(DateTimeFormatter.ofPattern("yyyy-MM")),
            earnedAt = completed.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")),
            tier = tier,
            sourceType = CoinSource.TASK,
            sourceId = t.id,
            label = t.title.take(120),
            subjectId = t.subjectId,
            isOnTime = true,
            seed = Random.nextInt(),
            isSeen = true
        )
    }
}
