package com.uniplan.app.domain.usecase

import com.uniplan.app.TestData.exception
import com.uniplan.app.TestData.semester
import com.uniplan.app.TestData.session
import com.uniplan.app.TestData.subjects
import com.uniplan.app.data.local.db.ClassExceptionEntity
import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.WeekPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class OccurrenceGeneratorTest {
    private val gen = OccurrenceGenerator()

    // Tuần 1: thứ Hai 07/09/2026, tuần 2: 14/09, tuần 3: 21/09
    private val monWeek1 = LocalDate.of(2026, 9, 7)
    private val monWeek2 = LocalDate.of(2026, 9, 14)
    private val monWeek3 = LocalDate.of(2026, 9, 21)

    private fun run(
        date: LocalDate,
        sessions: List<ClassSessionEntity>,
        exceptions: List<ClassExceptionEntity> = emptyList(),
    ) = gen.forDate(semester, sessions, exceptions, subjects, date)

    @Test
    fun buoiHocThuongNgayDungThu() {
        val occ = run(monWeek1, listOf(session(1))).single()
        assertEquals(1, occ.weekIndex)
        assertEquals("Lập trình Android", occ.subjectName)
        assertEquals(LocalTime.of(7, 0), occ.startTime)
        assertNull(occ.status)
    }

    @Test
    fun khongSinhBuoiHocSaiThu() =
        assertTrue(run(monWeek1.plusDays(1), listOf(session(1))).isEmpty())

    @Test
    fun ngoaiHocKyKhongCoBuoiNao() =
        assertTrue(run(monWeek1.minusDays(7), listOf(session(1))).isEmpty())

    @Test
    fun chiHocTrongKhoangTuan() {
        val s = listOf(session(1, weeks = 2..10))
        assertTrue(run(monWeek1, s).isEmpty())
        assertEquals(1, run(monWeek2, s).size)
    }

    @Test
    fun tuanLeTuanChan() {
        val s = listOf(session(1, pattern = WeekPattern.ODD), session(2, subjectId = 2, pattern = WeekPattern.EVEN))
        assertEquals(listOf(1L), run(monWeek1, s).map { it.sessionId })
        assertEquals(listOf(2L), run(monWeek2, s).map { it.sessionId })
        assertEquals(listOf(1L), run(monWeek3, s).map { it.sessionId })
    }

    @Test
    fun buoiTatKhongHienThi() =
        assertTrue(run(monWeek1, listOf(session(1, active = false))).isEmpty())

    @Test
    fun nghiHocVanHienNhungDanhDauHuy() {
        val occ = run(monWeek1, listOf(session(1)), listOf(exception(1, "2026-09-07", ExceptionStatus.CANCELED))).single()
        assertEquals(ExceptionStatus.CANCELED, occ.status)
    }

    @Test
    fun doiPhong() {
        val ex = exception(1, "2026-09-07", ExceptionStatus.ROOM_CHANGED, newRoom = "B202")
        val occ = run(monWeek1, listOf(session(1)), listOf(ex)).single()
        assertEquals("B202", occ.room)
        assertEquals(ExceptionStatus.ROOM_CHANGED, occ.status)
    }

    @Test
    fun doiGio() {
        val ex = exception(1, "2026-09-07", ExceptionStatus.TIME_CHANGED, newStart = "13:00", newEnd = "15:00")
        val occ = run(monWeek1, listOf(session(1)), listOf(ex)).single()
        assertEquals(LocalTime.of(13, 0), occ.startTime)
        assertEquals(LocalTime.of(15, 0), occ.endTime)
        assertEquals("A101", occ.room)
    }

    @Test
    fun hocBuVaoNgayKhac() {
        // Buổi thứ Hai được học bù vào thứ Bảy 12/09, phòng C303
        val sat = LocalDate.of(2026, 9, 12)
        val ex = exception(1, "2026-09-12", ExceptionStatus.MAKEUP, newRoom = "C303", newStart = "08:00", newEnd = "10:00")
        val occ = run(sat, listOf(session(1)), listOf(ex)).single()
        assertEquals(ExceptionStatus.MAKEUP, occ.status)
        assertEquals("C303", occ.room)
        assertEquals(LocalTime.of(8, 0), occ.startTime)
    }

    @Test
    fun hocBuTrungNgayHocThuongChiHienMotLan() {
        val ex = exception(1, "2026-09-07", ExceptionStatus.MAKEUP, newStart = "13:00")
        val list = run(monWeek1, listOf(session(1)), listOf(ex))
        assertEquals(1, list.size)
        assertEquals(LocalTime.of(13, 0), list[0].startTime)
    }

    @Test
    fun sapXepTheoGioBatDau() {
        val s = listOf(session(1, start = "13:00", end = "15:00"), session(2, subjectId = 2, start = "07:00", end = "09:00"))
        assertEquals(listOf(2L, 1L), run(monWeek1, s).map { it.sessionId })
    }
}
