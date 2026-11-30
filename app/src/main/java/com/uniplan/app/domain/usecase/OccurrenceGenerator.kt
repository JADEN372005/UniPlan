package com.uniplan.app.domain.usecase

import com.uniplan.app.data.local.db.ClassExceptionEntity
import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.SemesterEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.Occurrence
import com.uniplan.app.util.WeekCalculator
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

class OccurrenceGenerator @Inject constructor() {
    fun forDate(
        sem: SemesterEntity,
        sessions: List<ClassSessionEntity>,
        exceptionsOfDate: List<ClassExceptionEntity>,
        subjectsMap: Map<Long, SubjectEntity>,
        date: LocalDate
    ): List<Occurrence> {
        val semStart = LocalDate.parse(sem.startDate)
        val semEnd = LocalDate.parse(sem.endDate)
        val idx = WeekCalculator.weekIndex(semStart, semEnd, date) ?: return emptyList()

        val occurrences = mutableListOf<Occurrence>()

        val dayValue = date.dayOfWeek.value
        val regularSessions = sessions.filter { s ->
            s.isActive &&
                    s.dayOfWeek == dayValue &&
                    idx in s.weekFrom..s.weekTo &&
                    WeekCalculator.matchesPattern(s.weekPattern, idx)
        }

        for (s in regularSessions) {
            val ex = exceptionsOfDate.find { it.sessionId == s.id }
            val base = baseOccurrence(s, date, idx, subjectsMap[s.subjectId])
            when (ex?.status) {
                null -> occurrences.add(base)
                ExceptionStatus.CANCELED -> occurrences.add(base.copy(status = ExceptionStatus.CANCELED, note = ex.note))
                ExceptionStatus.ROOM_CHANGED -> occurrences.add(
                    base.copy(status = ExceptionStatus.ROOM_CHANGED, note = ex.note, room = ex.newRoom ?: s.room)
                )
                ExceptionStatus.TIME_CHANGED -> occurrences.add(
                    base.withNewTime(ex).copy(status = ExceptionStatus.TIME_CHANGED, note = ex.note)
                )
                // Học bù được thêm ở vòng lặp bên dưới (có thể rơi vào ngày khác thứ thường lệ)
                ExceptionStatus.MAKEUP -> Unit
            }
        }

        for (ex in exceptionsOfDate.filter { it.status == ExceptionStatus.MAKEUP }) {
            val s = sessions.find { it.id == ex.sessionId } ?: continue
            occurrences.add(
                baseOccurrence(s, date, idx, subjectsMap[s.subjectId])
                    .withNewTime(ex)
                    .copy(status = ExceptionStatus.MAKEUP, note = ex.note, room = ex.newRoom ?: s.room)
            )
        }

        return occurrences.sortedWith(compareBy({ it.startTime }, { it.subjectName }))
    }

    private fun baseOccurrence(s: ClassSessionEntity, date: LocalDate, weekIndex: Int, subject: SubjectEntity?) =
        Occurrence(
            sessionId = s.id,
            subjectId = s.subjectId,
            date = date,
            startTime = LocalTime.parse(s.startTime),
            endTime = LocalTime.parse(s.endTime),
            room = s.room,
            campus = s.campus,
            type = s.type,
            status = null,
            note = null,
            weekIndex = weekIndex,
            subjectName = subject?.name ?: "",
            subjectColor = subject?.color ?: DEFAULT_COLOR,
            startPeriod = s.startPeriod,
            endPeriod = s.endPeriod
        )

    private fun Occurrence.withNewTime(ex: ClassExceptionEntity) = copy(
        startTime = ex.newStartTime?.let { LocalTime.parse(it) } ?: startTime,
        endTime = ex.newEndTime?.let { LocalTime.parse(it) } ?: endTime
    )

    private companion object {
        const val DEFAULT_COLOR = 0xFF1E88E5.toInt()
    }
}
