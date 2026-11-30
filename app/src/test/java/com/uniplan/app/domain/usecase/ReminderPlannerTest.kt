package com.uniplan.app.domain.usecase

import com.uniplan.app.TestData.exception
import com.uniplan.app.TestData.semester
import com.uniplan.app.TestData.session
import com.uniplan.app.TestData.subjects
import com.uniplan.app.TestData.task
import com.uniplan.app.data.local.db.ExamEntity
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.ReminderOwner
import com.uniplan.app.domain.model.RepeatRule
import com.uniplan.app.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderPlannerTest {
    private val planner = ReminderPlanner(OccurrenceGenerator())

    // Thứ Hai 14/09/2026 lúc 06:00 (tuần 2 của học kỳ mẫu)
    private val now = LocalDateTime.of(2026, 9, 14, 6, 0)
    private val noInputs = ReminderInputs(semester = null)

    private fun plan(inputs: ReminderInputs, settings: ReminderSettings = ReminderSettings()) =
        planner.plan(inputs, settings, now)

    @Test
    fun nhacHanNopTheoTungMocVaBoMocDaQua() {
        val due = now.plusHours(5).toString()   // 11:00 cùng ngày
        val alarms = plan(noInputs.copy(tasks = listOf(task(1, due = due))))
        // Mốc 1 ngày trước đã qua → chỉ còn mốc 1 giờ trước
        assertEquals(listOf(60), alarms.map { it.offsetMin })
        assertEquals(now.plusHours(4), alarms.single().fireAt)
    }

    @Test
    fun boQuaViecDaXongVaViecKhongCoHan() {
        val alarms = plan(noInputs.copy(tasks = listOf(
            task(1, due = now.plusDays(2).toString(), status = TaskStatus.DONE),
            task(2, due = null),
        )))
        assertTrue(alarms.isEmpty())
    }

    @Test
    fun ngoaiCuaSo7NgayChuaNhac() {
        val alarms = plan(noInputs.copy(tasks = listOf(task(1, due = now.plusDays(10).toString()))))
        assertTrue(alarms.isEmpty())
    }

    @Test
    fun nhacLichThiBaMoc() {
        val exam = ExamEntity(id = 7, subjectId = 1, examType = "Cuối kỳ", startAt = now.plusDays(4).toString(), durationMin = 90)
        assertEquals(listOf(4320, 1440, 60), plan(noInputs.copy(exams = listOf(exam))).map { it.offsetMin })
    }

    @Test
    fun nhacBuoiHocTrongCuaSo7Ngay() {
        // Thứ Hai & thứ Năm, 07:00
        val inputs = ReminderInputs(
            semester = semester,
            sessions = listOf(session(1, day = 1, start = "07:00"), session(2, day = 4, start = "07:00")),
            subjects = subjects,
        )
        val alarms = plan(inputs)
        // 14/09 (T2), 17/09 (T5). Thứ Hai 21/09 báo lúc 06:30 > 06:00 + 7 ngày → chưa đặt
        assertEquals(listOf(LocalDate.of(2026, 9, 14), LocalDate.of(2026, 9, 17)), alarms.map { it.targetDate })
        assertEquals(LocalDateTime.of(2026, 9, 14, 6, 30), alarms.first().fireAt)
        assertTrue(alarms.all { it.ownerType == ReminderOwner.CLASS && it.offsetMin == 30 })
    }

    @Test
    fun buoiNghiKhongNhac() {
        val inputs = ReminderInputs(
            semester = semester, sessions = listOf(session(1, start = "07:00")), subjects = subjects,
            exceptions = listOf(exception(1, "2026-09-14", ExceptionStatus.CANCELED)),
        )
        assertTrue(plan(inputs).isEmpty())
    }

    @Test
    fun doiGioThiNhacTheoGioMoi() {
        val inputs = ReminderInputs(
            semester = semester, sessions = listOf(session(1, start = "07:00")), subjects = subjects,
            exceptions = listOf(exception(1, "2026-09-14", ExceptionStatus.TIME_CHANGED, newStart = "13:00", newEnd = "15:00")),
        )
        assertEquals(LocalDateTime.of(2026, 9, 14, 12, 30), plan(inputs).single().fireAt)
    }

    @Test
    fun hocBuVaoChuNhatCungDuocNhac() {
        val inputs = ReminderInputs(
            semester = semester, sessions = listOf(session(1, start = "07:00")), subjects = subjects,
            exceptions = listOf(
                exception(1, "2026-09-14", ExceptionStatus.CANCELED),
                exception(1, "2026-09-20", ExceptionStatus.MAKEUP, newStart = "08:00", newEnd = "10:00"),
            ),
        )
        val alarm = plan(inputs).single()
        assertEquals(LocalDate.of(2026, 9, 20), alarm.targetDate)
        assertEquals(LocalDateTime.of(2026, 9, 20, 7, 30), alarm.fireAt)
    }

    @Test
    fun tatNhacBuoiHocTrongCaiDat() {
        val inputs = ReminderInputs(semester = semester, sessions = listOf(session(1)), subjects = subjects)
        assertTrue(plan(inputs, ReminderSettings(classEnabled = false)).isEmpty())
    }

    @Test
    fun nhacKhoiThoiGianLapHangNgay() {
        val block = TimeBlockEntity(
            id = 3, title = "Tự học", date = "2026-09-10", startTime = "20:00", endTime = "21:00",
            color = 0, repeatRule = RepeatRule.DAILY, repeatUntil = "2026-09-16"
        )
        val alarms = plan(noInputs.copy(blocks = listOf(block)))
        // 14, 15, 16/09 (đến repeatUntil), nhắc trước 10 phút
        assertEquals(3, alarms.size)
        assertEquals(LocalDateTime.of(2026, 9, 14, 19, 50), alarms.first().fireAt)
    }

    @Test
    fun ketQuaSapXepTheoGioBao() {
        val inputs = ReminderInputs(
            semester = semester, sessions = listOf(session(1, start = "07:00")), subjects = subjects,
            tasks = listOf(task(9, due = now.plusHours(2).toString())),
        )
        val alarms = plan(inputs)
        assertEquals(alarms.sortedBy { it.fireAt }, alarms)
    }
}
