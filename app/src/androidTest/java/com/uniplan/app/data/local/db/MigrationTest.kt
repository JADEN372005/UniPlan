package com.uniplan.app.data.local.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kiểm tra migration bằng các file schema trong `app/schemas/`.
 * `runMigrationsAndValidate(..., validateDroppedTables = true, ...)` sẽ báo lỗi nếu bảng tạo ra
 * bằng SQL trong migration không khớp chính xác với cấu trúc Room mong đợi.
 *
 * Chạy: ./gradlew connectedDebugAndroidTest (cần máy ảo hoặc điện thoại).
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate1To2_giuNguyenDuLieuCu() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO semester (id, name, start_date, end_date, is_current) VALUES (1, 'HK1', '2026-09-01', '2027-01-15', 1)")
            execSQL("INSERT INTO subject (id, semester_id, code, name, color, icon) VALUES (1, 1, 'INT3120', 'Lập trình Android', -16776961, 'book')")
            execSQL(
                "INSERT INTO task (id, subject_id, title, priority, status, task_type, created_at, updated_at) " +
                    "VALUES (1, 1, 'Bài tập lớn', 'HIGH', 'TODO', 'ASSIGNMENT', 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2)

        db.query("SELECT name FROM subject WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("Lập trình Android", it.getString(0))
        }
        db.query("SELECT title FROM task WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("Bài tập lớn", it.getString(0))
        }
        // Bảng mới dùng được
        db.execSQL("INSERT INTO note (subject_id, title, content, created_at, updated_at) VALUES (1, 'Buổi 1', '...', 0, 0)")
        db.query("SELECT COUNT(*) FROM note").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }

    /** Mở DB bằng Room với đúng danh sách migration của app: bắt lỗi quên thêm vào ALL_MIGRATIONS. */
    @Test
    fun moTuPhienBanDauTienDenMoiNhat() {
        helper.createDatabase(dbName, 1).close()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
            .apply {
                openHelper.writableDatabase
                close()
            }
    }
}
