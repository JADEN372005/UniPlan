package com.uniplan.app.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Các bước nâng cấp cơ sở dữ liệu.
 *
 * Quy trình khi đổi cấu trúc bảng:
 *  1. Tăng `version` trong [AppDatabase].
 *  2. Build để Room sinh file `app/schemas/.../<version>.json` và commit file đó.
 *  3. Viết `MIGRATION_x_y` ở đây và thêm vào [ALL_MIGRATIONS].
 *  4. Thêm test trong `MigrationTest` (androidTest).
 */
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

val ALL_MIGRATIONS: Array<Migration> = arrayOf(
    MIGRATION_1_2,
)
