package com.uniplan.app.domain.usecase

import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.domain.model.RepeatRule
import java.time.LocalDate

/** Một lần diễn ra của khối thời gian (khối lặp lại sinh ra nhiều lần, mỗi lần một ngày). */
data class BlockOccurrence(val block: TimeBlockEntity, val date: LocalDate)

/**
 * Sinh các ngày diễn ra của khối thời gian từ quy tắc lặp (giống cách OccurrenceGenerator
 * sinh buổi học): chỉ lưu MỘT bản ghi trong DB, các ngày tiếp theo được tính ra khi cần.
 *
 * - NONE: chỉ ngày `date`
 * - DAILY: mỗi ngày từ `date` đến `repeatUntil` (không có → vô hạn)
 * - WEEKLY: cùng thứ mỗi tuần từ `date` đến `repeatUntil`
 */
object TimeBlockExpander {

    fun expand(blocks: List<TimeBlockEntity>, from: LocalDate, to: LocalDate): List<BlockOccurrence> {
        if (to.isBefore(from)) return emptyList()
        return blocks.flatMap { block -> datesOf(block, from, to).map { BlockOccurrence(block, it) } }
            .sortedWith(compareBy({ it.date }, { it.block.startTime }))
    }

    fun occursOn(block: TimeBlockEntity, date: LocalDate): Boolean = datesOf(block, date, date).any()

    private fun datesOf(block: TimeBlockEntity, from: LocalDate, to: LocalDate): Sequence<LocalDate> {
        val start = runCatching { LocalDate.parse(block.date) }.getOrNull() ?: return emptySequence()
        val step = when (block.repeatRule) {
            RepeatRule.NONE -> return if (start in from..to) sequenceOf(start) else emptySequence()
            RepeatRule.DAILY -> 1L
            RepeatRule.WEEKLY -> 7L
        }
        val until = block.repeatUntil?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val end = if (until != null && until.isBefore(to)) until else to
        if (end.isBefore(start) || end.isBefore(from)) return emptySequence()

        // Nhảy thẳng tới lần đầu tiên >= from thay vì duyệt từ ngày bắt đầu
        val first = if (start.isBefore(from)) {
            val gap = java.time.temporal.ChronoUnit.DAYS.between(start, from)
            start.plusDays(((gap + step - 1) / step) * step)
        } else start
        return generateSequence(first) { it.plusDays(step) }.takeWhile { !it.isAfter(end) }
    }
}
