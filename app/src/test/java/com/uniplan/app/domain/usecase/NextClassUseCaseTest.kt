package com.uniplan.app.domain.usecase

import com.uniplan.app.domain.model.ClassType
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.Occurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class NextClassUseCaseTest {
    private val uc = NextClassUseCase()
    private val day = LocalDate.of(2026, 11, 30)

    private fun occ(id: Long, start: String, end: String, status: ExceptionStatus? = null) = Occurrence(
        sessionId = id, subjectId = 1, date = day, startTime = LocalTime.parse(start), endTime = LocalTime.parse(end),
        room = null, campus = null, type = ClassType.LECTURE, status = status, note = null, weekIndex = 1
    )

    private fun at(time: String) = LocalDateTime.of(day, LocalTime.parse(time))

    private val today = listOf(occ(1, "07:00", "09:00"), occ(2, "13:00", "15:00"))

    @Test
    fun dangTrongGioHoc() {
        val s = uc.calculate(today, at("08:15")) as NextClassState.Ongoing
        assertEquals(1L, s.occurrence.sessionId)
        assertEquals(45L, s.remainingMinutes)
    }

    @Test
    fun buoiTiepTheo() {
        val s = uc.calculate(today, at("10:30")) as NextClassState.Next
        assertEquals(2L, s.occurrence.sessionId)
        assertEquals(150L, s.minutesUntil)
        assertEquals(2L, s.hoursUntil)
    }

    @Test
    fun dungGioKetThucLaKhongConTrongBuoi() =
        assertTrue(uc.calculate(today, at("09:00")) is NextClassState.Next)

    @Test
    fun hetBuoiTrongNgay() =
        assertTrue(uc.calculate(today, at("16:00")) is NextClassState.EndedToday)

    @Test
    fun buoiBiHuyBoQua() =
        assertTrue(uc.calculate(listOf(occ(1, "07:00", "09:00", ExceptionStatus.CANCELED)), at("08:00")) is NextClassState.NoUpcoming)
}
