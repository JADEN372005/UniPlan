package com.uniplan.app.backup

import com.uniplan.app.data.local.db.*
import kotlinx.serialization.Serializable

/**
 * Định dạng tệp sao lưu.
 * - schemaVersion 1: bản cũ (chưa có tâm trạng, mục tiêu tuần, ghi chú, thành tựu).
 * - schemaVersion 2: đầy đủ mọi bảng.
 * Trường nào thiếu trong tệp cũ sẽ lấy giá trị mặc định (danh sách rỗng).
 */
@Serializable
data class BackupDto(
    val schemaVersion: Int = BackupManager.SCHEMA_VERSION,
    val appVersion: String = "",
    val exportedAt: String,
    val semesters: List<SemesterEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val classSessions: List<ClassSessionEntity> = emptyList(),
    val classExceptions: List<ClassExceptionEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val subtasks: List<SubtaskEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val timeBlocks: List<TimeBlockEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val coins: List<CoinEntity> = emptyList(),
    val jarMonths: List<JarMonthEntity> = emptyList(),
    val moodEntries: List<MoodEntryEntity> = emptyList(),
    val weeklyGoals: List<WeeklyGoalEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val achievements: List<AchievementEntity> = emptyList(),
) {
    fun itemCount(): Int = semesters.size + subjects.size + classSessions.size + classExceptions.size +
        tasks.size + subtasks.size + exams.size + timeBlocks.size + reminders.size + focusSessions.size +
        coins.size + jarMonths.size + moodEntries.size + weeklyGoals.size + notes.size + achievements.size
}
