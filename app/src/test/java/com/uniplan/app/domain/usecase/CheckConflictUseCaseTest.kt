package com.uniplan.app.domain.usecase

import com.uniplan.app.TestData.exception
import com.uniplan.app.TestData.semester
import com.uniplan.app.TestData.session
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.WeekPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckConflictUseCaseTest {
    private val uc = CheckConflictUseCase()

    @Test
    fun trungGioCungThuLaXungDot() {
        val existing = session(1, start = "07:00", end = "09:00")
        val draft = session(0, start = "08:00", end = "10:00")
        assertEquals(listOf(1L), uc.findConflicts(semester, draft, listOf(existing), emptyList()).map { it.id })
    }

    @Test
    fun noiTiepNhauKhongXungDot() {
        val existing = session(1, start = "07:00", end = "09:00")
        val draft = session(0, start = "09:00", end = "11:00")
        assertTrue(uc.findConflicts(semester, draft, listOf(existing), emptyList()).isEmpty())
    }

    @Test
    fun khacThuKhongXungDot() =
        assertTrue(uc.findConflicts(semester, session(0, day = 2), listOf(session(1, day = 1)), emptyList()).isEmpty())

    @Test
    fun khongTuXungDotVoiChinhMinhKhiSua() {
        val s = session(1)
        assertTrue(uc.findConflicts(semester, s, listOf(s), emptyList()).isEmpty())
    }

    @Test
    fun khoangTuanKhongGiaoNhau() =
        assertTrue(uc.findConflicts(semester, session(0, weeks = 9..15), listOf(session(1, weeks = 1..8)), emptyList()).isEmpty())

    @Test
    fun tuanLeVaTuanChanKhongXungDot() {
        val odd = session(1, pattern = WeekPattern.ODD)
        val even = session(0, pattern = WeekPattern.EVEN)
        assertTrue(uc.findConflicts(semester, even, listOf(odd), emptyList()).isEmpty())
    }

    @Test
    fun buoiDaBiHuyKhongTinhLaXungDot() {
        // Môn cũ chỉ học tuần 1 và buổi đó đã nghỉ (thứ Hai 07/09/2026)
        val existing = session(1, weeks = 1..1)
        val ex = exception(1, "2026-09-07", ExceptionStatus.CANCELED)
        assertTrue(uc.findConflicts(semester, session(0, weeks = 1..1), listOf(existing), listOf(ex)).isEmpty())
    }

    @Test
    fun buoiTatKhongTinh() =
        assertTrue(uc.findConflicts(semester, session(0), listOf(session(1, active = false)), emptyList()).isEmpty())
}
