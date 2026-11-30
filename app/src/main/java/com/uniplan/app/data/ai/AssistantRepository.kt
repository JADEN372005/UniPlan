package com.uniplan.app.data.ai

import com.uniplan.app.data.local.db.ExamEntity
import com.uniplan.app.data.local.db.SubtaskEntity
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.data.repository.*
import com.uniplan.app.domain.model.BlockCategory
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.TaskStatus
import com.uniplan.app.util.DateTimeProvider
import com.uniplan.app.util.VietnameseText
import com.uniplan.app.util.WeekCalculator
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** Lệnh mà trợ lý hiểu được từ câu nói tự nhiên. */
sealed class AiAction {
    data class CreateTask(
        val title: String,
        val dueAt: LocalDateTime?,
        val priority: Priority,
        val subjectName: String?,
        val subtasks: List<String> = emptyList()
    ) : AiAction()

    data class CreateBlock(
        val title: String,
        val date: LocalDate,
        val start: LocalTime,
        val end: LocalTime,
        val category: BlockCategory
    ) : AiAction()

    data class CreateExam(
        val subjectName: String,
        val examType: String,
        val startAt: LocalDateTime,
        val durationMin: Int,
        val room: String?
    ) : AiAction()

    data class CompleteTask(val taskId: Long, val title: String) : AiAction()

    data class RescheduleTask(val taskId: Long, val title: String, val newDueAt: LocalDateTime) : AiAction()
}

/** Kết quả đã thực hiện – giữ lại để hoàn tác. */
sealed class AiUndo {
    data class DeleteTask(val taskId: Long) : AiUndo()
    data class DeleteBlock(val blockId: Long) : AiUndo()
    data class DeleteExam(val examId: Long) : AiUndo()
    data class ReopenTask(val taskId: Long) : AiUndo()
    data class RestoreDue(val taskId: Long, val oldDue: String?) : AiUndo()
}

data class AssistantReply(val text: String, val actions: List<AiAction>)

data class BreakdownStep(val title: String, val minutes: Int)

/**
 * Trợ lý ảo UniPlan – điều khiển app bằng ngôn ngữ tự nhiên (gõ hoặc nói):
 *  - Hỏi đáp về lịch (đưa dữ liệu thật 7 ngày tới vào ngữ cảnh).
 *  - Tạo nhiều nhiệm vụ / khối thời gian / lịch thi chỉ bằng một câu.
 *  - Đánh dấu hoàn thành, dời hạn nhiệm vụ.
 *  - Xếp lịch tự học vào khoảng trống.
 *  - Chia nhỏ việc lớn.
 */
@Singleton
class AssistantRepository @Inject constructor(
    private val gemini: GeminiClient,
    private val semesterRepository: SemesterRepository,
    private val scheduleRepository: ScheduleRepository,
    private val subjectRepository: SubjectRepository,
    private val taskRepository: TaskRepository,
    private val examRepository: ExamRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val dateTimeProvider: DateTimeProvider
) {
    private val dtFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val isoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    // ───────────────────── Ngữ cảnh ─────────────────────

    private suspend fun buildContext(): String {
        val now = dateTimeProvider.now()
        val today = now.toLocalDate()
        val end = today.plusDays(6)
        val sb = StringBuilder()

        sb.appendLine("Thời điểm hiện tại: ${VietnameseText.fullDate(today)} ($today), ${VietnameseText.time(now.toLocalTime())}.")
        sb.appendLine("7 ngày tới: " + (0..6).joinToString(", ") { i ->
            val d = today.plusDays(i.toLong()); "${VietnameseText.dayShort(d.dayOfWeek.value)}=$d"
        })

        val sem = semesterRepository.getCurrentSemester()
        val subjects = if (sem != null) subjectRepository.getSubjects(sem.id) else emptyList()
        if (sem != null) {
            val w = WeekCalculator.weekIndex(LocalDate.parse(sem.startDate), LocalDate.parse(sem.endDate), today)
            sb.appendLine("Học kỳ: ${sem.name}" + (w?.let { ", tuần $it" } ?: " (hôm nay ngoài học kỳ)") + ".")
            sb.appendLine("Môn học: " + (subjects.joinToString(", ") { it.name }.ifBlank { "(chưa có)" }))
            val occMap = scheduleRepository.observeOccurrencesBetween(sem, today, end).first()
            sb.appendLine("\nLỊCH HỌC 7 NGÀY TỚI:")
            var d = today
            while (!d.isAfter(end)) {
                val occs = occMap[d].orEmpty()
                val line = if (occs.isEmpty()) "không có tiết" else occs.joinToString("; ") { o ->
                    "${VietnameseText.time(o.startTime)}-${VietnameseText.time(o.endTime)} ${o.subjectName}" +
                        (o.room?.let { " (phòng $it)" } ?: "") +
                        (if (o.status?.name == "CANCELED") " [NGHỈ]" else "")
                }
                sb.appendLine("- ${VietnameseText.dayLabel(d.dayOfWeek.value)} $d: $line")
                d = d.plusDays(1)
            }
        } else {
            sb.appendLine("Người dùng chưa tạo học kỳ nên chưa có lịch học.")
        }

        val blocks = timeBlockRepository.getBlocksBetween(today.toString(), end.toString())
        sb.appendLine("\nKHỐI THỜI GIAN ĐÃ CÓ 7 NGÀY TỚI:")
        if (blocks.isEmpty()) sb.appendLine("- (không có)")
        blocks.forEach { b -> sb.appendLine("- ${b.date} ${b.startTime}-${b.endTime}: ${b.title}") }

        val tasks = taskRepository.openTasksFlow.first().filter { it.status != TaskStatus.DONE }
        val subjectNames = subjects.associate { it.id to it.name }
        sb.appendLine("\nNHIỆM VỤ CHƯA XONG (id dùng cho COMPLETE_TASK / RESCHEDULE_TASK):")
        if (tasks.isEmpty()) sb.appendLine("- (không có)")
        tasks.take(50).forEach { t ->
            val due = t.dueAt?.replace('T', ' ') ?: "không có hạn"
            val pr = when (t.priority) { Priority.HIGH -> "cao"; Priority.MEDIUM -> "vừa"; Priority.LOW -> "thấp" }
            val sub = t.subjectId?.let { subjectNames[it] }?.let { ", môn $it" } ?: ""
            sb.appendLine("- [id=${t.id}] ${t.title} (hạn: $due, ưu tiên $pr$sub)")
        }

        val nowStr = now.toString()
        val exams = examRepository.allExamsFlow.first().filter { it.startAt >= nowStr }.take(10)
        sb.appendLine("\nLỊCH THI SẮP TỚI:")
        if (exams.isEmpty()) sb.appendLine("- (không có)")
        exams.forEach { e ->
            sb.appendLine("- ${e.startAt.replace('T', ' ')}: ${e.examType} môn ${subjectNames[e.subjectId] ?: "?"}, ${e.durationMin} phút" + (e.room?.let { ", phòng $it" } ?: ""))
        }
        return sb.toString()
    }

    // ───────────────────── Schema JSON ─────────────────────

    private val chatSchema: JSONObject by lazy {
        fun s(desc: String) = JSONObject().put("type", "STRING").put("nullable", true).put("description", desc)
        fun e(vararg values: String) = JSONObject().put("type", "STRING").put("nullable", true)
            .put("enum", JSONArray().apply { values.forEach { put(it) } })
        val action = JSONObject()
            .put("type", "OBJECT")
            .put("properties", JSONObject()
                .put("type", JSONObject().put("type", "STRING").put("enum", JSONArray()
                    .put("CREATE_TASK").put("CREATE_BLOCK").put("CREATE_EXAM").put("COMPLETE_TASK").put("RESCHEDULE_TASK")))
                .put("title", JSONObject().put("type", "STRING").put("description", "Tên việc/khối; với CREATE_EXAM là loại kỳ thi (Giữa kỳ, Cuối kỳ…)"))
                .put("taskId", JSONObject().put("type", "INTEGER").put("nullable", true).put("description", "id nhiệm vụ cho COMPLETE_TASK/RESCHEDULE_TASK"))
                .put("date", s("yyyy-MM-dd: hạn (CREATE_TASK, RESCHEDULE_TASK), ngày khối (CREATE_BLOCK), ngày thi (CREATE_EXAM)"))
                .put("time", s("HH:mm: giờ hạn hoặc giờ thi"))
                .put("startTime", s("CREATE_BLOCK: HH:mm"))
                .put("endTime", s("CREATE_BLOCK: HH:mm"))
                .put("priority", e("LOW", "MEDIUM", "HIGH"))
                .put("category", e("STUDY", "WORK", "REST", "EXERCISE", "OTHER"))
                .put("subjectName", s("Tên môn khớp danh sách môn"))
                .put("durationMin", JSONObject().put("type", "INTEGER").put("nullable", true))
                .put("room", s("Phòng"))
                .put("subtasks", JSONObject().put("type", "ARRAY").put("nullable", true)
                    .put("items", JSONObject().put("type", "STRING")))
            )
            .put("required", JSONArray().put("type").put("title"))
        JSONObject()
            .put("type", "OBJECT")
            .put("properties", JSONObject()
                .put("reply", JSONObject().put("type", "STRING"))
                .put("actions", JSONObject().put("type", "ARRAY").put("items", action)))
            .put("required", JSONArray().put("reply").put("actions"))
    }

    private fun systemPrompt(context: String) = """
Bạn là "Trợ lý UniPlan" – trợ lý học tập cho sinh viên Việt Nam, có quyền ĐIỀU KHIỂN ứng dụng UniPlan.
Người dùng có thể gõ hoặc NÓI (văn bản nhận dạng giọng nói có thể thiếu dấu, sai chính tả – hãy đoán ý hợp lý).
Trả lời tiếng Việt, ngắn gọn (tối đa ~100 từ), thân thiện, xưng "mình" – "bạn". Không dùng markdown (**, #).
Chỉ dựa vào DỮ LIỆU NGƯỜI DÙNG khi nói về lịch, không bịa.

Biến yêu cầu thành "actions" (có thể NHIỀU action trong một câu, ví dụ "thêm 3 bài tập..." → 3 CREATE_TASK):
- CREATE_TASK: tạo nhiệm vụ. date/time là hạn ("tối" = 21:00, không nói giờ = 23:59). Có thể kèm subtasks (các bước nhỏ) nếu người dùng nhờ chia nhỏ.
  priority: HIGH nếu gấp/quan trọng/liên quan thi, LOW nếu việc nhỏ, còn lại MEDIUM. subjectName nếu nhắc tới môn.
- CREATE_BLOCK: thêm khối thời gian (tự học, làm thêm, nghỉ, thể dục) với date, startTime, endTime, category.
- CREATE_EXAM: thêm lịch thi: subjectName (bắt buộc, khớp danh sách môn), title = loại kỳ thi, date, time, durationMin (mặc định 90), room.
- COMPLETE_TASK: người dùng nói đã xong việc nào → taskId lấy từ danh sách nhiệm vụ.
- RESCHEDULE_TASK: dời hạn việc → taskId + date/time mới.
Khi được nhờ "sắp xếp lịch", "lên lịch học", "xếp thời gian ôn": đề xuất 2–5 CREATE_BLOCK trong khoảng TRỐNG,
không trùng tiết học hay khối đã có, khung 07:00–22:30, mỗi khối 30–120 phút, có nghỉ xen kẽ, ưu tiên deadline/lịch thi gần nhất;
nếu là hôm nay thì chỉ xếp sau giờ hiện tại. Tự suy ra ngày từ "mai", "thứ 6 này", "tuần sau" dựa trên bảng 7 ngày tới.
Các action sẽ được ỨNG DỤNG THỰC HIỆN NGAY, nên trong "reply" hãy tóm tắt những gì đã làm (vd "Mình đã thêm 3 nhiệm vụ…").
Nếu thiếu thông tin quan trọng (vd không rõ môn thi) thì hỏi lại và để actions rỗng.
Câu hỏi thông thường → actions rỗng.

DỮ LIỆU NGƯỜI DÙNG:
$context
""".trimIndent()

    // ───────────────────── Trò chuyện ─────────────────────

    suspend fun chat(history: List<GeminiClient.Turn>, userText: String): AssistantReply {
        val raw = gemini.generate(
            systemInstruction = systemPrompt(buildContext()),
            turns = history.takeLast(12) + GeminiClient.Turn("user", userText),
            responseSchema = chatSchema,
            temperature = 0.3
        )
        return parseReply(raw)
    }

    private fun parseReply(raw: String): AssistantReply {
        val json = runCatching { JSONObject(raw.removeSurrounding("```json", "```").trim()) }.getOrNull()
            ?: return AssistantReply(raw.ifBlank { "Mình chưa hiểu ý bạn, bạn nói lại giúp mình nhé." }, emptyList())
        val reply = json.optString("reply").ifBlank { "Xong rồi nhé." }
        val arr = json.optJSONArray("actions") ?: JSONArray()
        return AssistantReply(reply, (0 until arr.length()).mapNotNull { parseAction(arr.optJSONObject(it)) })
    }

    private fun JSONObject.str(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun parseTime(s: String?): LocalTime? = s?.let {
        runCatching { LocalTime.parse(if (it.length == 4 && it[1] == ':') "0$it" else it) }.getOrNull()
    }

    private fun parseDate(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun parseAction(o: JSONObject?): AiAction? {
        if (o == null) return null
        val title = o.str("title") ?: ""
        return when (o.str("type")) {
            "CREATE_TASK" -> {
                if (title.isBlank()) return null
                val date = parseDate(o.str("date"))
                val time = parseTime(o.str("time")) ?: LocalTime.of(23, 59)
                val subs = o.optJSONArray("subtasks")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf { s -> s.isNotEmpty() } } }.orEmpty()
                AiAction.CreateTask(
                    title = title,
                    dueAt = date?.atTime(time),
                    priority = runCatching { Priority.valueOf(o.str("priority") ?: "MEDIUM") }.getOrDefault(Priority.MEDIUM),
                    subjectName = o.str("subjectName"),
                    subtasks = subs
                )
            }
            "CREATE_BLOCK" -> {
                val date = parseDate(o.str("date")) ?: return null
                val st = parseTime(o.str("startTime")) ?: return null
                val et = parseTime(o.str("endTime")) ?: return null
                if (!et.isAfter(st) || title.isBlank()) return null
                AiAction.CreateBlock(
                    title, date, st, et,
                    runCatching { BlockCategory.valueOf(o.str("category") ?: "STUDY") }.getOrDefault(BlockCategory.STUDY)
                )
            }
            "CREATE_EXAM" -> {
                val subject = o.str("subjectName") ?: return null
                val date = parseDate(o.str("date")) ?: return null
                val time = parseTime(o.str("time")) ?: LocalTime.of(7, 30)
                AiAction.CreateExam(
                    subjectName = subject,
                    examType = title.ifBlank { "Cuối kỳ" },
                    startAt = date.atTime(time),
                    durationMin = o.optInt("durationMin", 90).takeIf { it in 10..300 } ?: 90,
                    room = o.str("room")
                )
            }
            "COMPLETE_TASK" -> {
                val id = o.optLong("taskId", 0L).takeIf { it > 0 } ?: return null
                AiAction.CompleteTask(id, title)
            }
            "RESCHEDULE_TASK" -> {
                val id = o.optLong("taskId", 0L).takeIf { it > 0 } ?: return null
                val date = parseDate(o.str("date")) ?: return null
                val time = parseTime(o.str("time")) ?: LocalTime.of(23, 59)
                AiAction.RescheduleTask(id, title, date.atTime(time))
            }
            else -> null
        }
    }

    // ───────────────────── Thực hiện & hoàn tác ─────────────────────

    private suspend fun findSubjectId(name: String?): Long? {
        if (name.isNullOrBlank()) return null
        val sem = semesterRepository.getCurrentSemester() ?: return null
        val q = name.trim().lowercase()
        val subjects = subjectRepository.getSubjects(sem.id)
        return subjects.firstOrNull { it.name.lowercase() == q }?.id
            ?: subjects.firstOrNull { it.name.lowercase().contains(q) || q.contains(it.name.lowercase()) }?.id
    }

    /** Thực hiện một lệnh, trả về thông tin để hoàn tác. Ném AiException nếu không thực hiện được. */
    suspend fun execute(action: AiAction): AiUndo {
        val nowMs = dateTimeProvider.nowMillis()
        return when (action) {
            is AiAction.CreateTask -> {
                val subs = action.subtasks.mapIndexed { i, t -> SubtaskEntity(taskId = 0, title = t.take(80), position = i) }
                val id = taskRepository.saveTask(
                    TaskEntity(
                        subjectId = findSubjectId(action.subjectName),
                        title = action.title.take(120),
                        dueAt = action.dueAt?.format(isoFmt),
                        priority = action.priority,
                        createdAt = nowMs,
                        updatedAt = nowMs
                    ),
                    subs
                )
                AiUndo.DeleteTask(id)
            }
            is AiAction.CreateBlock -> {
                val id = timeBlockRepository.saveBlock(
                    TimeBlockEntity(
                        title = action.title.take(80),
                        date = action.date.toString(),
                        startTime = VietnameseText.time(action.start),
                        endTime = VietnameseText.time(action.end),
                        category = action.category,
                        color = when (action.category) {
                            BlockCategory.STUDY -> 0xFF1E88E5.toInt()
                            BlockCategory.WORK -> 0xFF43A047.toInt()
                            BlockCategory.REST -> 0xFFFB8C00.toInt()
                            BlockCategory.EXERCISE -> 0xFFE53935.toInt()
                            BlockCategory.OTHER -> 0xFF8E24AA.toInt()
                        }
                    )
                )
                AiUndo.DeleteBlock(id)
            }
            is AiAction.CreateExam -> {
                val subjectId = findSubjectId(action.subjectName)
                    ?: throw AiException("Không tìm thấy môn \"${action.subjectName}\"")
                val id = examRepository.saveExam(
                    ExamEntity(
                        subjectId = subjectId,
                        examType = action.examType,
                        startAt = action.startAt.format(isoFmt),
                        durationMin = action.durationMin,
                        room = action.room
                    )
                )
                AiUndo.DeleteExam(id)
            }
            is AiAction.CompleteTask -> {
                taskRepository.getTaskById(action.taskId) ?: throw AiException("Không tìm thấy nhiệm vụ")
                taskRepository.markTaskDone(action.taskId)
                AiUndo.ReopenTask(action.taskId)
            }
            is AiAction.RescheduleTask -> {
                val t = taskRepository.getTaskById(action.taskId) ?: throw AiException("Không tìm thấy nhiệm vụ")
                val subs = taskRepository.getSubtasks(t.id)
                taskRepository.saveTask(t.copy(dueAt = action.newDueAt.format(isoFmt), updatedAt = nowMs), subs)
                AiUndo.RestoreDue(t.id, t.dueAt)
            }
        }
    }

    suspend fun undo(u: AiUndo) {
        when (u) {
            is AiUndo.DeleteTask -> taskRepository.deleteTask(u.taskId)
            is AiUndo.DeleteBlock -> timeBlockRepository.getBlockById(u.blockId)?.let { timeBlockRepository.deleteBlock(it) }
            is AiUndo.DeleteExam -> examRepository.getExamById(u.examId)?.let { examRepository.deleteExam(it) }
            is AiUndo.ReopenTask -> taskRepository.reopenTask(u.taskId)
            is AiUndo.RestoreDue -> taskRepository.getTaskById(u.taskId)?.let { t ->
                taskRepository.saveTask(t.copy(dueAt = u.oldDue, updatedAt = dateTimeProvider.nowMillis()), taskRepository.getSubtasks(t.id))
            }
        }
    }

    /** Tên hiển thị của nhiệm vụ (cho thẻ COMPLETE/RESCHEDULE khi AI không ghi tên). */
    suspend fun taskTitle(id: Long): String? = taskRepository.getTaskById(id)?.title

    // ───────────────────── Chia nhỏ việc lớn ─────────────────────

    suspend fun breakDownTask(title: String, description: String?, dueAt: LocalDateTime?): List<BreakdownStep> {
        val schema = JSONObject()
            .put("type", "OBJECT")
            .put("properties", JSONObject().put("steps", JSONObject()
                .put("type", "ARRAY")
                .put("items", JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", JSONObject()
                        .put("title", JSONObject().put("type", "STRING"))
                        .put("minutes", JSONObject().put("type", "INTEGER")))
                    .put("required", JSONArray().put("title").put("minutes")))))
            .put("required", JSONArray().put("steps"))

        val prompt = buildString {
            append("Nhiệm vụ: \"$title\"")
            if (!description.isNullOrBlank()) append("\nMô tả: $description")
            if (dueAt != null) append("\nHạn: ${dueAt.format(dtFmt)} (bây giờ: ${dateTimeProvider.now().format(dtFmt)})")
        }
        val raw = gemini.generate(
            systemInstruction = """
Bạn giúp sinh viên Việt Nam chia một nhiệm vụ học tập thành 3–7 bước nhỏ, cụ thể, bắt đầu bằng động từ
(vd "Đọc lại slide chương 3", "Viết phần mở đầu"). Mỗi bước 10–60 phút, ghi số phút ước tính.
Sắp theo thứ tự nên làm. Tiếng Việt, mỗi bước tối đa 60 ký tự.
""".trimIndent(),
            turns = listOf(GeminiClient.Turn("user", prompt)),
            responseSchema = schema,
            temperature = 0.3
        )
        val arr = runCatching { JSONObject(raw).optJSONArray("steps") }.getOrNull() ?: JSONArray()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("title").trim()
            if (t.isEmpty()) null else BreakdownStep(t.take(80), o.optInt("minutes", 25).coerceIn(5, 180))
        }
    }
}
