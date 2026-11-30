package com.uniplan.app.domain.usecase

import com.uniplan.app.data.local.db.ClassExceptionEntity
import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.ExamEntity
import com.uniplan.app.data.local.db.SemesterEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.ReminderOwner
import com.uniplan.app.domain.model.TaskStatus
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

data class ReminderSettings(
    val classEnabled: Boolean = true,
    val classOffsetMin: Int = 30,
    val taskEnabled: Boolean = true,
    val taskOffsetsMin: List<Int> = listOf(1440, 60),
    val examEnabled: Boolean = true,
    val examOffsetsMin: List<Int> = listOf(4320, 1440, 60),
    val blockEnabled: Boolean = true,
    val blockOffsetMin: Int = 10,
)

/** Dữ liệu cần để lập lịch nhắc. Các danh sách có thể chỉ chứa một đối tượng khi lập lại cho riêng nó. */
data class ReminderInputs(
    val semester: SemesterEntity?,
    val sessions: List<ClassSessionEntity> = emptyList(),
    val exceptions: List<ClassExceptionEntity> = emptyList(),
    val subjects: Map<Long, SubjectEntity> = emptyMap(),
    val tasks: List<TaskEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val blocks: List<TimeBlockEntity> = emptyList(),
)

data class PlannedAlarm(
    val ownerType: ReminderOwner,
    val ownerId: Long,
    val offsetMin: Int,
    /** Ngày của sự kiện (buổi học/khối lặp lại có nhiều ngày). */
    val targetDate: LocalDate,
    val eventAt: LocalDateTime,
    val fireAt: LocalDateTime,
)

/**
 * Tính các báo thức cần đặt trong cửa sổ [now, now + window]. Không đụng tới Android,
 * nên kiểm thử được bằng unit test thuần.
 */
class ReminderPlanner @Inject constructor(
    private val occurrenceGenerator: OccurrenceGenerator,
) {
    companion object {
        val WINDOW: Duration = Duration.ofDays(7)
    }

    fun plan(inputs: ReminderInputs, settings: ReminderSettings, now: LocalDateTime): List<PlannedAlarm> {
        val windowEnd = now.plus(WINDOW)
        val result = mutableListOf<PlannedAlarm>()

        fun add(type: ReminderOwner, id: Long, offset: Int, date: LocalDate, eventAt: LocalDateTime) {
            val fireAt = eventAt.minusMinutes(offset.toLong())
            if (fireAt.isAfter(now) && !fireAt.isAfter(windowEnd)) {
                result += PlannedAlarm(type, id, offset, date, eventAt, fireAt)
            }
        }

        if (settings.taskEnabled) {
            for (t in inputs.tasks) {
                if (t.status == TaskStatus.DONE) continue
                val due = t.dueAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: continue
                settings.taskOffsetsMin.forEach { add(ReminderOwner.TASK, t.id, it, due.toLocalDate(), due) }
            }
        }

        if (settings.examEnabled) {
            for (e in inputs.exams) {
                val start = runCatching { LocalDateTime.parse(e.startAt) }.getOrNull() ?: continue
                settings.examOffsetsMin.forEach { add(ReminderOwner.EXAM, e.id, it, start.toLocalDate(), start) }
            }
        }

        // Buổi học & khối thời gian: duyệt từng ngày trong cửa sổ (cộng 1 ngày cho sự kiện
        // ngay sau nửa đêm mà báo trước rơi vào hôm trước).
        val firstDay = now.toLocalDate()
        val lastDay = windowEnd.toLocalDate().plusDays(1)

        val sem = inputs.semester
        if (settings.classEnabled && sem != null && inputs.sessions.isNotEmpty()) {
            val exByDate = inputs.exceptions.groupBy { it.date }
            var d = firstDay
            while (!d.isAfter(lastDay)) {
                occurrenceGenerator.forDate(sem, inputs.sessions, exByDate[d.toString()].orEmpty(), inputs.subjects, d)
                    .filter { it.status != ExceptionStatus.CANCELED }
                    .forEach { add(ReminderOwner.CLASS, it.sessionId, settings.classOffsetMin, d, LocalDateTime.of(d, it.startTime)) }
                d = d.plusDays(1)
            }
        }

        if (settings.blockEnabled) {
            for (occ in TimeBlockExpander.expand(inputs.blocks, firstDay, lastDay)) {
                val start = runCatching { LocalTime.parse(occ.block.startTime) }.getOrNull() ?: continue
                add(ReminderOwner.BLOCK, occ.block.id, settings.blockOffsetMin, occ.date, LocalDateTime.of(occ.date, start))
            }
        }

        return result.sortedBy { it.fireAt }
    }
}
