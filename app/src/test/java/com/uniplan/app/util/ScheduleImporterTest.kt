package com.uniplan.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ScheduleImporterTest {

    @Test
    fun docDongCsvDayDu() {
        val rows = ScheduleImporter.parseText("Lập trình Android, T2, 07:00, 09:30, A101")
        assertEquals(1, rows.size)
        with(rows[0]) {
            assertEquals("Lập trình Android", subjectName)
            assertEquals(1, dayOfWeek)
            assertEquals("07:00", startTime)
            assertEquals("09:30", endTime)
            assertEquals("A101", room)
        }
    }

    @Test
    fun docDongTabVaKhongCoPhong() {
        val rows = ScheduleImporter.parseText("CSDL\tCN\t13:00\t15:00")
        assertEquals(7, rows.single().dayOfWeek)
        assertNull(rows.single().room)
    }

    @Test
    fun cacCachVietThu() {
        val days = listOf("2", "t3", "Thứ 4", "THU", "6", "T7", "chủ nhật")
            .map { ScheduleImporter.parseText("A, $it, 07:00, 08:00").single().dayOfWeek }
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), days)
    }

    @Test
    fun boQuaDongLoiVaDongTrong() {
        val raw = """
            Môn A, T2, 07:00, 09:00

            dòng thiếu cột
            Môn B, T9, 07:00, 09:00
            Môn C, T3, abc, 09:00
        """.trimIndent()
        assertEquals(listOf("Môn A"), ScheduleImporter.parseText(raw).map { it.subjectName })
    }

    /** Lỗi cũ: "7:30" được chấp nhận nhưng LocalTime.parse("7:30") ném lỗi → app crash khi hiển thị lịch. */
    @Test
    fun gioMotChuSoDuocChuanHoaThanhHHmm() {
        val row = ScheduleImporter.parseText("Môn A, T2, 7:30, 9:05").single()
        assertEquals("07:30", row.startTime)
        assertEquals("09:05", row.endTime)
        LocalTime.parse(row.startTime)
    }

    @Test
    fun gioKhongHopLeBiBoQua() {
        assertTrue(ScheduleImporter.parseText("Môn A, T2, 25:00, 26:00").isEmpty())
        assertTrue(ScheduleImporter.parseText("Môn A, T2, 07:99, 08:00").isEmpty())
    }

    @Test
    fun gioKetThucPhaiSauGioBatDau() {
        assertTrue(ScheduleImporter.parseText("Môn A, T2, 09:00, 07:00").isEmpty())
        assertTrue(ScheduleImporter.parseText("Môn A, T2, 09:00, 09:00").isEmpty())
    }
}
