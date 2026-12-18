package com.uniplan.app.data.plan

import com.uniplan.app.data.repository.ExamRepository
import com.uniplan.app.data.repository.ScheduleRepository
import com.uniplan.app.data.repository.SemesterRepository
import com.uniplan.app.data.repository.TimeBlockRepository
import com.uniplan.app.domain.model.ExceptionStatus
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** Khoảng thời gian trong ngày tính bằng phút từ 00:00, [start, end). */
data class Span(val start: Int, val end: Int) {
    val length get() = end - start
    fun overlaps(o: Span) = start < o.end && o.start < end
}

fun LocalTime.toMin() = hour * 60 + minute
fun Int.toTime(): LocalTime = LocalTime.of((this / 60).coerceIn(0, 23), this % 60)
fun Int.hhmm(): String = "%02d:%02d".format(this / 60, this % 60)

object FreeTimeMath {
    /** Gộp các khoảng chồng/chạm nhau. */
    fun merge(spans: List<Span>): List<Span> {
        val sorted = spans.filter { it.end > it.start }.sortedBy { it.start }
        val out = mutableListOf<Span>()
        for (s in sorted) {
            val last = out.lastOrNull()
            if (last != null && s.start <= last.end) out[out.size - 1] = Span(last.start, maxOf(last.end, s.end))
            else out += s
        }
        return out
    }

    /** Phần trống trong [window] sau khi trừ [busy]; chỉ giữ khoảng dài ≥ [minLen] phút. */
    fun free(busy: List<Span>, window: Span, minLen: Int): List<Span> {
        val out = mutableListOf<Span>()
        var cursor = window.start
        for (b in merge(busy)) {
            if (b.end <= cursor) continue
            if (b.start >= window.end) break
            if (b.start > cursor) out += Span(cursor, minOf(b.start, window.end))
            cursor = maxOf(cursor, b.end)
        }
        if (cursor < window.end) out += Span(cursor, window.end)
        return out.filter { it.length >= minLen }
    }
}

/** Thu thập lịch bận thật của người dùng: tiết học (đã tính ngoại lệ), khối thời gian, lịch thi. */
@Singleton
class BusyTimeProvider @Inject constructor(
    private val semesterRepository: SemesterRepository,
    private val scheduleRepository: ScheduleRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val examRepository: ExamRepository
) {
    suspend fun busy(from: LocalDate, to: LocalDate, excludeBlockIds: Set<Long> = emptySet()): Map<LocalDate, List<Span>> {
        val map = mutableMapOf<LocalDate, MutableList<Span>>()
        fun add(d: LocalDate, s: Span) { map.getOrPut(d) { mutableListOf() } += s }

        semesterRepository.getCurrentSemester()?.let { sem ->
            scheduleRepository.observeOccurrencesBetween(sem, from, to).first().forEach { (d, occs) ->
                occs.filter { it.status != ExceptionStatus.CANCELED }
                    .forEach { add(d, Span(it.startTime.toMin(), it.endTime.toMin())) }
            }
        }
        timeBlockRepository.getBlocksBetween(from.toString(), to.toString())
            .filter { it.id !in excludeBlockIds }
            .forEach { b ->
                val d = runCatching { LocalDate.parse(b.date) }.getOrNull() ?: return@forEach
                val s = runCatching { LocalTime.parse(b.startTime).toMin() }.getOrNull() ?: return@forEach
                val e = runCatching { LocalTime.parse(b.endTime).toMin() }.getOrNull() ?: return@forEach
                add(d, Span(s, e))
            }
        examRepository.getExamsBetween(from.toString(), to.plusDays(1).toString()).forEach { ex ->
            val st = runCatching { LocalDateTime.parse(ex.startAt) }.getOrNull() ?: return@forEach
            val s = st.toLocalTime().toMin()
            add(st.toLocalDate(), Span(s, (s + ex.durationMin).coerceAtMost(24 * 60)))
        }
        return map.mapValues { FreeTimeMath.merge(it.value) }
    }
}
