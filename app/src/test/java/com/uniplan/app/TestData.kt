package com.uniplan.app

import com.uniplan.app.data.local.db.ClassExceptionEntity
import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.SemesterEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.TaskStatus
import com.uniplan.app.domain.model.WeekPattern

/** Dữ liệu mẫu dùng chung cho unit test. Học kỳ bắt đầu thứ Hai 07/09/2026. */
object TestData {
    val semester = SemesterEntity(id = 1, name = "HK1", startDate = "2026-09-07", endDate = "2026-12-27", isCurrent = true)

    val subjects = mapOf(
        1L to SubjectEntity(id = 1, semesterId = 1, name = "Lập trình Android", color = 0xFF0000FF.toInt()),
        2L to SubjectEntity(id = 2, semesterId = 1, name = "Cơ sở dữ liệu", color = 0xFF00FF00.toInt()),
    )

    fun session(
        id: Long,
        subjectId: Long = 1,
        day: Int = 1,
        start: String = "07:00",
        end: String = "09:00",
        weeks: IntRange = 1..15,
        pattern: WeekPattern = WeekPattern.ALL,
        room: String? = "A101",
        active: Boolean = true,
    ) = ClassSessionEntity(
        id = id, subjectId = subjectId, dayOfWeek = day, startTime = start, endTime = end,
        room = room, weekFrom = weeks.first, weekTo = weeks.last, weekPattern = pattern, isActive = active
    )

    fun exception(
        sessionId: Long,
        date: String,
        status: ExceptionStatus,
        newRoom: String? = null,
        newStart: String? = null,
        newEnd: String? = null,
    ) = ClassExceptionEntity(
        sessionId = sessionId, date = date, status = status,
        newRoom = newRoom, newStartTime = newStart, newEndTime = newEnd
    )

    fun task(
        id: Long,
        due: String? = null,
        priority: Priority = Priority.MEDIUM,
        status: TaskStatus = TaskStatus.TODO,
    ) = TaskEntity(id = id, title = "Task $id", dueAt = due, priority = priority, status = status, createdAt = 0, updatedAt = 0)
}
