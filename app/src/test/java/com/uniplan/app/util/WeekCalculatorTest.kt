package com.uniplan.app.util

import com.uniplan.app.domain.model.WeekPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekCalculatorTest {
    private val start = LocalDate.of(2026, 9, 7)  // thứ Hai
    private val end = LocalDate.of(2026, 12, 27)

    @Test
    fun ngayDauHocKyLaTuan1() = assertEquals(1, WeekCalculator.weekIndex(start, end, start))

    @Test
    fun chuNhatCuaTuanDauVanLaTuan1() = assertEquals(1, WeekCalculator.weekIndex(start, end, start.plusDays(6)))

    @Test
    fun thuHaiTuanSauLaTuan2() = assertEquals(2, WeekCalculator.weekIndex(start, end, start.plusDays(7)))

    @Test
    fun hocKyBatDauGiuaTuanVanTinhTheoTuanLich() {
        val wed = LocalDate.of(2026, 9, 9)
        assertEquals(1, WeekCalculator.weekIndex(wed, end, wed))
        assertEquals(2, WeekCalculator.weekIndex(wed, end, LocalDate.of(2026, 9, 14)))
    }

    @Test
    fun ngoaiHocKyTraVeNull() {
        assertNull(WeekCalculator.weekIndex(start, end, start.minusDays(1)))
        assertNull(WeekCalculator.weekIndex(start, end, end.plusDays(1)))
    }

    @Test
    fun tuanChanLe() {
        assertTrue(WeekCalculator.matchesPattern(WeekPattern.ODD, 3))
        assertFalse(WeekCalculator.matchesPattern(WeekPattern.ODD, 4))
        assertTrue(WeekCalculator.matchesPattern(WeekPattern.EVEN, 4))
        assertTrue(WeekCalculator.matchesPattern(WeekPattern.ALL, 7))
    }

    @Test
    fun dateOfLaNghichDaoCuaWeekIndex() {
        val d = WeekCalculator.dateOf(start, week = 3, dayOfWeek = 5)
        assertEquals(LocalDate.of(2026, 9, 25), d)
        assertEquals(3, WeekCalculator.weekIndex(start, end, d))
    }
}
