package com.uniplan.app.data.plan

import android.content.Context
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.data.repository.ExamRepository
import com.uniplan.app.data.repository.FocusRepository
import com.uniplan.app.data.repository.MoodRepository
import com.uniplan.app.data.repository.SubjectRepository
import com.uniplan.app.data.repository.TimeBlockRepository
import com.uniplan.app.domain.model.BlockCategory
import com.uniplan.app.domain.model.MoodLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

@Serializable
data class PlanBlock(
    val blockId: Long,
    val date: String,
    val start: String,   // HH:mm
    val end: String,
    val state: String = PLANNED   // PLANNED, DONE, MISSED
) {
    val minutes: Int get() = runCatching { LocalTime.parse(end).toMin() - LocalTime.parse(start).toMin() }.getOrDefault(0)
    fun endsAt(): LocalDateTime = LocalDate.parse(date).atTime(LocalTime.parse(end))
    fun startsAt(): LocalDateTime = LocalDate.parse(date).atTime(LocalTime.parse(start))

    companion object {
        const val PLANNED = "PLANNED"
        const val DONE = "DONE"
        const val MISSED = "MISSED"
    }
}

@Serializable
data class PlanItem(
    val examId: Long,
    val subjectName: String,
    val examLabel: String,
    val examAt: String,          // yyyy-MM-dd'T'HH:mm
    val targetMin: Int,
    val blocks: List<PlanBlock> = emptyList()
) {
    val doneMin get() = blocks.filter { it.state == PlanBlock.DONE }.sumOf { it.minutes }
    val plannedMin get() = blocks.filter { it.state == PlanBlock.PLANNED }.sumOf { it.minutes }
    val missedCount get() = blocks.count { it.state == PlanBlock.MISSED }
    val examDate: LocalDate get() = LocalDate.parse(examAt.take(10))
}

@Serializable
data class StudyPlanState(
    val items: List<PlanItem> = emptyList(),
    val dailyCapMin: Int = 150,
    val windowStart: Int = 8 * 60,
    val windowEnd: Int = 22 * 60,
    val lastNote: String? = null,
    val lastNoteAt: Long = 0
)

/** Gợi ý một kỳ thi để đưa vào kế hoạch. */
data class ExamCandidate(
    val examId: Long,
    val subjectName: String,
    val examLabel: String,
    val examAt: LocalDateTime,
    val credits: Int?,
    val suggestedMin: Int,
    val inPlan: Boolean
)

/**
 * Lập kế hoạch ôn thi tự điều chỉnh.
 *
 * 1. Mỗi kỳ thi có "số phút cần ôn" (mặc định 3 giờ/tín chỉ).
 * 2. Rải các buổi ôn 45–90 phút vào khoảng TRỐNG thật (đã trừ tiết học, khối, lịch thi),
 *    từ hôm nay tới hôm trước ngày thi, không vượt giới hạn phút/ngày.
 * 3. Tự chữa lành: buổi ôn đã qua được coi là ĐÃ ÔN nếu có phiên tập trung ≥ 50% thời lượng
 *    trong khung đó; nếu không thì LỠ → xếp bù phần còn thiếu vào chỗ trống mới.
 * 4. Tôn trọng sức khoẻ: hôm nay báo "Mệt" thì giới hạn hôm nay và mai giảm một nửa.
 */
@Singleton
class StudyPlanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val examRepository: ExamRepository,
    private val subjectRepository: SubjectRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val focusRepository: FocusRepository,
    private val moodRepository: MoodRepository,
    private val busyTime: BusyTimeProvider
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file get() = File(context.filesDir, "study_plan.json")
    private val mutex = Mutex()
    private val zone = ZoneId.systemDefault()

    private val _state = MutableStateFlow(StudyPlanState())
    val state: StateFlow<StudyPlanState> = _state.asStateFlow()

    suspend fun load(): StudyPlanState = withContext(Dispatchers.IO) {
        val s = runCatching { json.decodeFromString(StudyPlanState.serializer(), file.readText()) }.getOrNull() ?: StudyPlanState()
        _state.value = s
        s
    }

    private fun save(s: StudyPlanState) {
        file.writeText(json.encodeToString(StudyPlanState.serializer(), s))
        _state.value = s
    }

    // ───────────── Danh sách kỳ thi ─────────────

    suspend fun candidates(): List<ExamCandidate> {
        val s = if (_state.value.items.isEmpty()) load() else _state.value
        val now = LocalDateTime.now()
        val inPlan = s.items.map { it.examId }.toSet()
        return examRepository.allExamsFlow.first()
            .mapNotNull { e ->
                val at = runCatching { LocalDateTime.parse(e.startAt) }.getOrNull() ?: return@mapNotNull null
                if (!at.isAfter(now) || at.isAfter(now.plusDays(60))) return@mapNotNull null
                val subj = subjectRepository.getSubjectById(e.subjectId)
                val credits = subj?.credits
                ExamCandidate(
                    examId = e.id,
                    subjectName = subj?.name ?: "Môn học",
                    examLabel = e.examType,
                    examAt = at,
                    credits = credits,
                    suggestedMin = ((credits ?: 3) * 180).coerceIn(120, 900),
                    inPlan = e.id in inPlan
                )
            }
            .sortedBy { it.examAt }
    }

    // ───────────── Thao tác ─────────────

    suspend fun createPlan(selected: List<Pair<ExamCandidate, Int>>, dailyCapMin: Int): String = mutex.withLock {
        val cur = load()
        // Xoá các buổi ôn tương lai cũ của những kỳ thi được chọn lại
        val ids = selected.map { it.first.examId }.toSet()
        val keep = mutableListOf<PlanItem>()
        for (existing in cur.items) {
            if (existing.examId in ids) deleteFuture(existing) else keep += existing
        }
        val fresh = selected.map { (c, min) ->
            val old = cur.items.firstOrNull { it.examId == c.examId }
            PlanItem(
                examId = c.examId,
                subjectName = c.subjectName,
                examLabel = c.examLabel,
                examAt = c.examAt.toString().take(16),
                targetMin = min,
                blocks = old?.blocks?.filter { it.state != PlanBlock.PLANNED } ?: emptyList()
            )
        }
        var s = cur.copy(items = (keep + fresh).sortedBy { it.examAt }, dailyCapMin = dailyCapMin)
        val (filled, scheduled, short) = fill(s)
        s = filled
        val note = buildString {
            append("Đã xếp $scheduled buổi ôn")
            if (short.isNotEmpty()) append(". Không đủ chỗ trống cho: ${short.joinToString()} — thử tăng giới hạn mỗi ngày")
        }
        save(s.copy(lastNote = note, lastNoteAt = System.currentTimeMillis()))
        note
    }

    suspend fun removeExam(examId: Long) = mutex.withLock {
        val cur = load()
        cur.items.firstOrNull { it.examId == examId }?.let { deleteFuture(it) }
        save(cur.copy(items = cur.items.filter { it.examId != examId }))
    }

    /** Người dùng xác nhận buổi bị coi là lỡ thực ra đã ôn. */
    suspend fun markDone(examId: Long, blockId: Long) = mutex.withLock {
        val cur = load()
        val items = cur.items.map { item ->
            if (item.examId != examId) item
            else item.copy(blocks = item.blocks.map { if (it.blockId == blockId) it.copy(state = PlanBlock.DONE) else it })
        }
        save(trimExcess(cur.copy(items = items)))
    }

    /** Xếp lại toàn bộ phần còn lại (xoá buổi tương lai, rải lại). */
    suspend fun replanAll(): String = mutex.withLock {
        var s = load()
        s.items.forEach { deleteFuture(it) }
        s = s.copy(items = s.items.map { it.copy(blocks = it.blocks.filter { b -> b.state != PlanBlock.PLANNED }) })
        val (filled, n, short) = fill(s)
        val note = "Đã xếp lại $n buổi ôn" + if (short.isNotEmpty()) " (thiếu chỗ cho ${short.joinToString()})" else ""
        save(filled.copy(lastNote = note, lastNoteAt = System.currentTimeMillis()))
        note
    }

    /**
     * Tự chữa lành — gọi khi mở app và trong worker hằng ngày.
     * @return ghi chú nếu có thay đổi (để báo cho người dùng), null nếu không.
     */
    suspend fun selfHeal(): String? = mutex.withLock {
        var s = load()
        if (s.items.isEmpty()) return@withLock null
        val now = LocalDateTime.now()
        var done = 0
        var missed = 0

        // Bỏ kỳ thi đã qua
        val active = s.items.filter { it.examDate.atTime(23, 59).isAfter(now) }

        val judged = active.map { item ->
            item.copy(blocks = item.blocks.mapNotNull { b ->
                if (b.state != PlanBlock.PLANNED) return@mapNotNull b
                // Người dùng đã xoá khối này khỏi lịch → bỏ theo dõi
                if (timeBlockRepository.getBlockById(b.blockId) == null) return@mapNotNull null
                if (b.endsAt().isAfter(now)) return@mapNotNull b
                val fromMs = b.startsAt().minusMinutes(15).atZone(zone).toInstant().toEpochMilli()
                val toMs = b.endsAt().atZone(zone).toInstant().toEpochMilli()
                val focusedSec = focusRepository.observeTotalFocusTime(fromMs, toMs).first() ?: 0
                if (focusedSec >= b.minutes * 30) { done++; b.copy(state = PlanBlock.DONE) }
                else { missed++; b.copy(state = PlanBlock.MISSED) }
            })
        }
        s = s.copy(items = judged)
        if (done == 0 && missed == 0 && active.size == s.items.size) {
            save(s); return@withLock null
        }
        var rescheduled = 0
        if (missed > 0) {
            val (filled, n, _) = fill(s)
            s = filled; rescheduled = n
        }
        val note = when {
            missed > 0 -> "Bạn lỡ $missed buổi ôn — mình đã xếp bù $rescheduled buổi vào chỗ trống mới."
            done > 0 -> "Tuyệt! Đã ghi nhận $done buổi ôn hoàn thành."
            else -> null
        }
        save(s.copy(lastNote = note ?: s.lastNote, lastNoteAt = if (note != null) System.currentTimeMillis() else s.lastNoteAt))
        note
    }

    // ───────────── Thuật toán rải buổi ôn ─────────────

    private suspend fun deleteFuture(item: PlanItem) {
        val now = LocalDateTime.now()
        item.blocks.filter { it.state == PlanBlock.PLANNED && it.startsAt().isAfter(now) }.forEach { b ->
            timeBlockRepository.getBlockById(b.blockId)?.let { timeBlockRepository.deleteBlock(it) }
        }
    }

    /** Bỏ bớt buổi tương lai khi đã ôn đủ. */
    private suspend fun trimExcess(s: StudyPlanState): StudyPlanState {
        val items = s.items.map { item ->
            var excess = item.doneMin + item.plannedMin - item.targetMin
            if (excess <= 0) return@map item
            val drop = mutableSetOf<Long>()
            for (b in item.blocks.filter { it.state == PlanBlock.PLANNED }.sortedByDescending { it.date + it.start }) {
                if (excess < b.minutes) break
                timeBlockRepository.getBlockById(b.blockId)?.let { timeBlockRepository.deleteBlock(it) }
                drop += b.blockId
                excess -= b.minutes
            }
            item.copy(blocks = item.blocks.filter { it.blockId !in drop })
        }
        return s.copy(items = items)
    }

    /** Rải phần phút còn thiếu của mọi kỳ thi. Trả về (trạng thái mới, số buổi đã xếp, môn thiếu chỗ). */
    private suspend fun fill(input: StudyPlanState): Triple<StudyPlanState, Int, List<String>> {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val lastExam = input.items.maxOfOrNull { it.examDate } ?: return Triple(input, 0, emptyList())
        if (lastExam.isBefore(today)) return Triple(input, 0, emptyList())

        val busy = busyTime.busy(today, lastExam).mapValues { it.value.toMutableList() }.toMutableMap()
        val tired = moodRepository.getTodayMood()?.mood == MoodLevel.TIRED
        // Phút ôn đã xếp theo ngày (mọi môn)
        val used = mutableMapOf<LocalDate, Int>()
        input.items.flatMap { it.blocks }.filter { it.state == PlanBlock.PLANNED }.forEach {
            val d = LocalDate.parse(it.date); used[d] = (used[d] ?: 0) + it.minutes
        }
        fun cap(d: LocalDate): Int {
            val base = input.dailyCapMin
            return if (tired && !d.isAfter(today.plusDays(1))) base / 2 else base
        }

        var count = 0
        val short = mutableListOf<String>()
        val items = input.items.sortedBy { it.examAt }.map { item ->
            var remaining = item.targetMin - item.doneMin - item.plannedMin
            if (remaining < 30) return@map item
            val lastDay = item.examDate.minusDays(1)
            if (lastDay.isBefore(today)) { short += item.subjectName; return@map item }
            val days = generateSequence(today) { it.plusDays(1) }.takeWhile { !it.isAfter(lastDay) }.toList()
            // Chia đều, mỗi ngày tối đa ~2 buổi cho một môn
            val perDay = (ceil(remaining.toDouble() / days.size / 15.0) * 15).toInt().coerceIn(45, 180)
            val newBlocks = mutableListOf<PlanBlock>()

            // Ưu tiên rải từ gần ngày thi trở về trước? Không — ôn sớm tốt hơn: đi từ hôm nay.
            for (d in days) {
                if (remaining < 30) break
                var dayBudget = minOf(perDay, remaining, cap(d) - (used[d] ?: 0))
                if (dayBudget < 30) continue
                val startFloor = if (d == today) ((now.toLocalTime().toMin() + 30) / 15) * 15 else input.windowStart
                val window = Span(maxOf(input.windowStart, startFloor), input.windowEnd)
                if (window.length < 30) continue
                // Chừa 15 phút đệm quanh mỗi việc bận
                val padded = (busy[d] ?: emptyList()).map { Span(it.start - 15, it.end + 15) }
                for (slot in FreeTimeMath.free(padded, window, 30)) {
                    if (dayBudget < 30) break
                    var cursor = slot.start
                    while (dayBudget >= 30 && slot.end - cursor >= 30) {
                        val len = minOf(90, dayBudget, slot.end - cursor).let { (it / 15) * 15 }
                        if (len < 30) break
                        val span = Span(cursor, cursor + len)
                        val id = timeBlockRepository.saveBlock(
                            TimeBlockEntity(
                                title = "Ôn thi · ${item.subjectName}",
                                date = d.toString(),
                                startTime = span.start.hhmm(),
                                endTime = span.end.hhmm(),
                                category = BlockCategory.STUDY,
                                color = 0xFF7E57C2.toInt(),
                                icon = "exam_plan"
                            )
                        )
                        newBlocks += PlanBlock(id, d.toString(), span.start.hhmm(), span.end.hhmm())
                        busy.getOrPut(d) { mutableListOf() } += span
                        used[d] = (used[d] ?: 0) + len
                        remaining -= len
                        dayBudget -= len
                        count++
                        cursor = span.end + 30   // nghỉ 30 phút giữa hai buổi
                    }
                }
            }
            if (remaining >= 30) short += item.subjectName
            item.copy(blocks = item.blocks + newBlocks)
        }
        return Triple(input.copy(items = items), count, short)
    }
}
