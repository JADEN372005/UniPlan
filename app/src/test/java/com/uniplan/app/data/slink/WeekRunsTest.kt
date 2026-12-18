package com.uniplan.app.data.slink

import com.uniplan.app.domain.model.WeekPattern
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekRunsTest {
    @Test fun consecutiveWeeks_becomeOneWeeklyRun() {
        assertEquals(listOf(Triple(1, 15, WeekPattern.ALL)), weekRuns((1..15).toList()))
    }

    @Test fun alternateWeeks_becomeOddOrEven() {
        assertEquals(listOf(Triple(3, 11, WeekPattern.ODD)), weekRuns(listOf(3, 5, 7, 9, 11)))
        assertEquals(listOf(Triple(2, 8, WeekPattern.EVEN)), weekRuns(listOf(2, 4, 6, 8)))
    }

    @Test fun gapsSplitIntoSeveralRuns() {
        assertEquals(
            listOf(Triple(1, 4, WeekPattern.ALL), Triple(7, 11, WeekPattern.ODD), Triple(16, 16, WeekPattern.ALL)),
            weekRuns(listOf(1, 2, 3, 4, 7, 9, 11, 16))
        )
    }

    @Test fun empty() {
        assertEquals(emptyList<Triple<Int, Int, WeekPattern>>(), weekRuns(emptyList()))
    }
}
