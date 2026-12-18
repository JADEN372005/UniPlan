package com.uniplan.app.data.plan

import org.junit.Assert.assertEquals
import org.junit.Test

class FreeTimeMathTest {
    @Test fun mergeOverlapping() {
        assertEquals(listOf(Span(60, 200), Span(300, 400)),
            FreeTimeMath.merge(listOf(Span(100, 200), Span(60, 120), Span(300, 400), Span(350, 380))))
    }

    @Test fun freeInsideWindow() {
        val busy = listOf(Span(8 * 60, 10 * 60), Span(13 * 60, 15 * 60))
        assertEquals(
            listOf(Span(10 * 60, 13 * 60), Span(15 * 60, 22 * 60)),
            FreeTimeMath.free(busy, Span(7 * 60, 22 * 60), 60)
        )
    }

    @Test fun shortGapsDropped() {
        val busy = listOf(Span(480, 600), Span(630, 700))
        assertEquals(listOf(Span(700, 800)), FreeTimeMath.free(busy, Span(480, 800), 60))
    }
}
