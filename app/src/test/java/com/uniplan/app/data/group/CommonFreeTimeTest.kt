package com.uniplan.app.data.group

import com.uniplan.app.data.plan.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CommonFreeTimeTest {
    private val d0 = LocalDate.of(2026, 12, 21)

    @Test fun intersectsEveryonesFreeTime() {
        val a = SharedBusy(n = "A", s = d0.toString(), d = 1, b = listOf(listOf(0, 7 * 60, 12 * 60)))
        val b = SharedBusy(n = "B", s = d0.toString(), d = 1, b = listOf(listOf(0, 13 * 60, 17 * 60)))
        val slots = CommonFreeTime.find(listOf(a, b), d0, 1, Span(7 * 60, 22 * 60), 60)
        assertEquals(listOf(Span(12 * 60, 13 * 60), Span(17 * 60, 22 * 60)), slots.map { it.span })
    }

    @Test fun skipsDaysSomeoneDidNotShare() {
        val a = SharedBusy(n = "A", s = d0.toString(), d = 14)
        val b = SharedBusy(n = "B", s = d0.plusDays(3).toString(), d = 14)
        val slots = CommonFreeTime.find(listOf(a, b), d0, 5, Span(8 * 60, 20 * 60), 60)
        assertTrue(slots.all { !it.date.isBefore(d0.plusDays(3)) })
    }
}
