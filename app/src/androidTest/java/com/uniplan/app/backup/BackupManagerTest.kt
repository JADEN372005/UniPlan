package com.uniplan.app.backup

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.uniplan.app.data.local.db.*
import com.uniplan.app.di.DatabaseModule
import com.uniplan.app.domain.model.*
import com.uniplan.app.data.local.prefs.SettingsDataStore
import com.uniplan.app.domain.usecase.OccurrenceGenerator
import com.uniplan.app.domain.usecase.ReminderPlanner
import com.uniplan.app.notification.ReminderScheduler
import com.uniplan.app.util.DefaultDateTimeProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var backup: BackupManager

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val clock = DefaultDateTimeProvider()
        val json = DatabaseModule.provideJson()
        val scheduler = ReminderScheduler(context, db, clock, SettingsDataStore(context, json), ReminderPlanner(OccurrenceGenerator()))
        backup = BackupManager(db, json, clock, scheduler)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed() {
        val sem = db.semesterDao().insert(SemesterEntity(name = "HK1", startDate = "2026-09-07", endDate = "2026-12-27", isCurrent = true))
        val sub = db.subjectDao().insert(SubjectEntity(semesterId = sem, name = "Android", color = 1))
        db.classSessionDao().insert(ClassSessionEntity(subjectId = sub, dayOfWeek = 1, startTime = "07:00", endTime = "09:00", weekFrom = 1, weekTo = 15))
        // Việc CHƯA xong: bản cũ bỏ sót loại này khi sao lưu
        db.taskDao().insert(TaskEntity(subjectId = sub, title = "Bài tập lớn", dueAt = "2099-01-01T23:59", createdAt = 1, updatedAt = 1))
        db.taskDao().insert(TaskEntity(title = "Đã xong", status = TaskStatus.DONE, createdAt = 1, updatedAt = 2, completedAt = 2))
        db.examDao().insert(ExamEntity(subjectId = sub, examType = "Cuối kỳ", startAt = "2099-01-10T08:00", durationMin = 90))
        db.moodEntryDao().upsert(MoodEntryEntity(date = "2026-11-30", mood = MoodLevel.FOCUSED, createdAt = 1))
        db.noteDao().insert(NoteEntity(subjectId = sub, title = "Buổi 1", content = "Compose có **state**", createdAt = 1, updatedAt = 1))
        db.achievementDao().insert(AchievementEntity(achievementType = AchievementType.FIRST_TASK, unlockedAt = 1))
    }

    @Test
    fun saoLuuRoiKhoiPhucGiuDuMoiBang() = runBlocking {
        seed()
        val json = backup.exportJson()

        // Thêm dữ liệu "rác" rồi khôi phục: phải quay về đúng trạng thái lúc sao lưu
        db.taskDao().insert(TaskEntity(title = "Sẽ bị xoá", createdAt = 1, updatedAt = 1))
        val result = backup.restoreJson(json)

        assertTrue(result is RestoreResult.Success)
        val dao = db.backupDao()
        assertEquals(listOf("Bài tập lớn", "Đã xong"), dao.tasks().map { it.title })
        assertEquals(1, dao.exams().size)
        assertEquals(1, dao.classSessions().size)
        assertEquals(MoodLevel.FOCUSED, dao.moodEntries().single().mood)
        assertEquals("Compose có **state**", dao.notes().single().content)
        assertEquals(AchievementType.FIRST_TASK, dao.achievements().single().achievementType)
    }

    @Test
    fun docDuocTepCuDoGsonTao() = runBlocking {
        // Tệp schemaVersion 1: không có notes/moodEntries..., trường null bị Gson bỏ qua
        val oldJson = """
            {"schemaVersion":1,"appVersion":"1.0.0","exportedAt":"2026-11-01T10:00:00",
             "semesters":[{"id":1,"name":"HK1","startDate":"2026-09-07","endDate":"2026-12-27","isCurrent":true}],
             "subjects":[{"id":1,"semesterId":1,"name":"Android","color":1,"icon":"book"}],
             "classSessions":[],"classExceptions":[],
             "tasks":[{"id":5,"subjectId":1,"title":"Xong rồi","priority":"HIGH","status":"DONE","taskType":"ASSIGNMENT","createdAt":1,"updatedAt":2,"completedAt":2}],
             "subtasks":[],"exams":[],"timeBlocks":[],"reminders":[],"focusSessions":[],"coins":[],"jarMonths":[]}
        """.trimIndent()

        val result = backup.restoreJson(oldJson)

        assertTrue(result.toString(), result is RestoreResult.Success)
        val dao = db.backupDao()
        assertEquals("Xong rồi", dao.tasks().single().title)
        assertTrue(dao.notes().isEmpty())
        // Tệp cũ chưa có sao → tạo lại từ việc đã xong
        assertEquals(CoinTier.GOLD, dao.coins().single().tier)
    }

    @Test
    fun tepHongKhongXoaDuLieuHienTai() = runBlocking {
        seed()
        val result = backup.restoreJson("{ đây không phải json")
        assertTrue(result is RestoreResult.Error)
        assertEquals(2, db.backupDao().tasks().size)
    }
}
