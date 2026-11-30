package com.uniplan.app.domain.usecase

import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.domain.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimeBlockExpanderTest {
    private fun block(date: String, rule: RepeatRule = RepeatRule.NONE, until: String? = null, start: String = "08:00") =
        TimeBlockEntity(title = "Khối", date = date, startTime = start, endTime = "09:00", color = 0, repeatRule = rule, repeatUntil = until)

    private fun d(s: String) = LocalDate.parse(s)
    private fun dates(b: TimeBlockEntity, from: String, to: String) =
        TimeBlockExpander.expand(listOf(b), d(from), d(to)).map { it.date.toString() }

    @Test
    fun khongLapChiMotNgay() {
        assertEquals(listOf("2026-12-03"), dates(block("2026-12-03"), "2026-12-01", "2026-12-07"))
        assertTrue(dates(block("2026-12-10"), "2026-12-01", "2026-12-07").isEmpty())
    }

    @Test
    fun lapHangNgayCatTheoKhoangXem() {
        assertEquals(
            listOf("2026-12-05", "2026-12-06", "2026-12-07"),
            dates(block("2026-11-20", RepeatRule.DAILY), "2026-12-05", "2026-12-07")
        )
    }

    @Test
    fun lapHangNgayDungORepeatUntil() {
        assertEquals(listOf("2026-12-01", "2026-12-02"), dates(block("2026-12-01", RepeatRule.DAILY, "2026-12-02"), "2026-12-01", "2026-12-07"))
    }

    @Test
    fun lapHangTuanGiuDungThu() {
        // Bắt đầu thứ Ba 01/12/2026
        assertEquals(
            listOf("2026-12-15", "2026-12-22", "2026-12-29"),
            dates(block("2026-12-01", RepeatRule.WEEKLY), "2026-12-14", "2026-12-31")
        )
    }

    @Test
    fun chuaToiNgayBatDauThiKhongCo() =
        assertTrue(dates(block("2027-01-01", RepeatRule.DAILY), "2026-12-01", "2026-12-07").isEmpty())

    @Test
    fun occursOn() {
        val b = block("2026-12-01", RepeatRule.WEEKLY)
        assertTrue(TimeBlockExpander.occursOn(b, d("2026-12-08")))
        assertFalse(TimeBlockExpander.occursOn(b, d("2026-12-09")))
    }

    @Test
    fun sapXepTheoNgayRoiGio() {
        val a = block("2026-12-01", RepeatRule.DAILY, start = "20:00")
        val b = block("2026-12-02", start = "07:00")
        val r = TimeBlockExpander.expand(listOf(a, b), d("2026-12-01"), d("2026-12-02"))
        assertEquals(listOf("2026-12-01 20:00", "2026-12-02 07:00", "2026-12-02 20:00"), r.map { "${it.date} ${it.block.startTime}" })
    }
}
