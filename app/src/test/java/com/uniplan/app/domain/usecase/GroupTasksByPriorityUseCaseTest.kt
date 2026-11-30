package com.uniplan.app.domain.usecase

import com.uniplan.app.TestData.task
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class GroupTasksByPriorityUseCaseTest {
    private val uc = GroupTasksByPriorityUseCase()
    private val now = LocalDateTime.of(2026, 11, 30, 9, 0)
    private val in1Day = now.plusDays(1).toString()
    private val in5Days = now.plusDays(5).toString()

    @Test
    fun chiaDungBonNhomEisenhower() {
        val m = uc.execute(
            listOf(
                task(1, due = in1Day, priority = Priority.HIGH),   // gấp + quan trọng
                task(2, due = in5Days, priority = Priority.HIGH),  // quan trọng
                task(3, due = in1Day, priority = Priority.LOW),    // gấp
                task(4, due = in5Days, priority = Priority.LOW),   // để sau
                task(5, priority = Priority.MEDIUM),               // không hạn → để sau
            ),
            now
        )
        assertEquals(listOf(1L), m.doFirst.tasks.map { it.id })
        assertEquals(listOf(2L), m.plan.tasks.map { it.id })
        assertEquals(listOf(3L), m.quickAction.tasks.map { it.id })
        assertEquals(listOf(4L, 5L), m.defer.tasks.map { it.id })
    }

    @Test
    fun quaHanVanTinhLaGap() {
        val m = uc.execute(listOf(task(1, due = now.minusDays(2).toString(), priority = Priority.HIGH)), now)
        assertEquals(1, m.doFirst.tasks.size)
    }

    @Test
    fun ranhGioi48h() {
        val m = uc.execute(
            listOf(
                task(1, due = now.plusHours(48).toString(), priority = Priority.HIGH),
                task(2, due = now.plusHours(48).plusMinutes(1).toString(), priority = Priority.HIGH),
            ),
            now
        )
        assertEquals(listOf(1L), m.doFirst.tasks.map { it.id })
        assertEquals(listOf(2L), m.plan.tasks.map { it.id })
    }

    @Test
    fun boQuaViecDaXong() {
        val m = uc.execute(listOf(task(1, due = in1Day, priority = Priority.HIGH, status = TaskStatus.DONE)), now)
        assertEquals(0, m.doFirst.tasks.size + m.plan.tasks.size + m.quickAction.tasks.size + m.defer.tasks.size)
    }

    @Test
    fun sapXepHanGanTruocViecKhongHanSau() {
        val m = uc.execute(
            listOf(
                task(1, priority = Priority.LOW),
                task(2, due = now.plusDays(10).toString(), priority = Priority.LOW),
                task(3, due = now.plusDays(4).toString(), priority = Priority.LOW),
                task(4, priority = Priority.MEDIUM),
            ),
            now
        )
        assertEquals(listOf(3L, 2L, 4L, 1L), m.defer.tasks.map { it.id })
    }
}
