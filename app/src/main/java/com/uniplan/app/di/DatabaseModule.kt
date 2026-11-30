package com.uniplan.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.gson.Gson
import com.uniplan.app.data.local.db.*
import com.uniplan.app.util.DefaultDateTimeProvider
import com.uniplan.app.util.DateTimeProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS mood_entry (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                date TEXT NOT NULL,
                mood TEXT NOT NULL,
                note TEXT,
                created_at INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_mood_entry_date ON mood_entry(date)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS weekly_goal (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                week_key TEXT NOT NULL,
                title TEXT NOT NULL,
                goal_type TEXT NOT NULL,
                target_value INTEGER NOT NULL,
                current_value INTEGER NOT NULL,
                status TEXT NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_weekly_goal_week_key ON weekly_goal(week_key)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS note (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                subject_id INTEGER,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                session_date TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                FOREIGN KEY (subject_id) REFERENCES subject(id) ON DELETE SET NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_note_subject_id ON note(subject_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_note_created_at ON note(created_at)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS achievement (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                achievement_type TEXT NOT NULL,
                unlocked_at INTEGER NOT NULL,
                is_seen INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_achievement_achievement_type ON achievement(achievement_type)")
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "uniplan.db"
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides fun provideSemesterDao(db: AppDatabase): SemesterDao = db.semesterDao()
    @Provides fun provideSubjectDao(db: AppDatabase): SubjectDao = db.subjectDao()
    @Provides fun provideClassSessionDao(db: AppDatabase): ClassSessionDao = db.classSessionDao()
    @Provides fun provideClassExceptionDao(db: AppDatabase): ClassExceptionDao = db.classExceptionDao()
    @Provides fun provideTaskDao(db: AppDatabase): TaskDao = db.taskDao()
    @Provides fun provideSubtaskDao(db: AppDatabase): SubtaskDao = db.subtaskDao()
    @Provides fun provideExamDao(db: AppDatabase): ExamDao = db.examDao()
    @Provides fun provideTimeBlockDao(db: AppDatabase): TimeBlockDao = db.timeBlockDao()
    @Provides fun provideReminderDao(db: AppDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideScheduledAlarmDao(db: AppDatabase): ScheduledAlarmDao = db.scheduledAlarmDao()
    @Provides fun provideFocusSessionDao(db: AppDatabase): FocusSessionDao = db.focusSessionDao()
    @Provides fun provideCoinDao(db: AppDatabase): CoinDao = db.coinDao()
    @Provides fun provideJarMonthDao(db: AppDatabase): JarMonthDao = db.jarMonthDao()
    @Provides fun provideMoodEntryDao(db: AppDatabase): MoodEntryDao = db.moodEntryDao()
    @Provides fun provideWeeklyGoalDao(db: AppDatabase): WeeklyGoalDao = db.weeklyGoalDao()
    @Provides fun provideNoteDao(db: AppDatabase): NoteDao = db.noteDao()
    @Provides fun provideAchievementDao(db: AppDatabase): AchievementDao = db.achievementDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UtilityModule {
    @Binds
    @Singleton
    abstract fun bindDateTimeProvider(impl: DefaultDateTimeProvider): DateTimeProvider
}
