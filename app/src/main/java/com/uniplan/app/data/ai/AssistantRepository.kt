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

    data class CreateSubject(
        val name: String,
        val code: String?,
        val credits: Int?,
        val teacher: String?
    ) : AiAction()

    /** Buổi học: đột xuất (date != null, chỉ 1 buổi) hoặc lặp hàng tuần (dayOfWeek). */
    data class CreateClass(
        val subjectName: String,
        val date: LocalDate?,
        val dayOfWeek: Int?,
        val start: LocalTime,
        val end: LocalTime,
        val room: String?,
        val weekPattern: com.uniplan.app.domain.model.WeekPattern
    ) : AiAction()

    data class RescheduleTask(val taskId: Long, val title: String, val newDueAt: LocalDateTime) : AiAction()
}

/** Kết quả đã thực hiện – giữ lại để hoàn tác. */
sealed class AiUndo {
    data class DeleteTask(val taskId: Long) : AiUndo()
    data class DeleteBlock(val blockId: Long) : AiUndo()
    data class DeleteExam(val examId: Long) : AiUndo()
    data class ReopenTask(val taskId: Long) : AiUndo()
    data class RestoreDue(val taskId: Long, val oldDue: String?) : AiUndo()
    data class DeleteSubject(val subjectId: Long) : AiUndo()
    data class DeleteClass(val sessionId: Long) : AiUndo()
}

data class AssistantReply(
    val text: String,
    val actions: List<AiAction>,
    /** Các câu trả lời nhanh gợi ý khi trợ lý đang hỏi lại người dùng. */
    val quickReplies: List<String> = emptyList()
)

data class BreakdownStep(val title: String, val minutes: Int)

private val SubjectPalette = listOf(
    0xFF5C8DF6.toInt(), 0xFFEF7A6A.toInt(), 0xFF4FB3A4.toInt(), 0xFF9B87F5.toInt(),
    0xFFF2A65A.toInt(), 0xFFE57BA6.toInt(), 0xFF7DB86B.toInt(), 0xFFB08968.toInt()
)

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
                    .put("CREATE_TASK").put("CREATE_BLOCK").put("CREATE_EXAM").put("COMPLETE_TASK").put("RESCHEDULE_TASK")
                    .put("CREATE_SUBJECT").put("CREATE_CLASS")))
                .put("title", JSONObject().put("type", "STRING").put("description", "Tên việc/khối; CREATE_EXAM: loại kỳ thi; CREATE_SUBJECT: tên môn; CREATE_CLASS: tên môn"))
                .put("taskId", JSONObject().put("type", "INTEGER").put("nullable", true).put("description", "id nhiệm vụ cho COMPLETE_TASK/RESCHEDULE_TASK"))
                .put("date", s("yyyy-MM-dd: hạn (CREATE_TASK, RESCHEDULE_TASK), ngày khối (CREATE_BLOCK), ngày thi (CREATE_EXAM)"))
                .put("time", s("HH:mm: giờ hạn hoặc giờ thi"))
                .put("startTime", s("CREATE_BLOCK / CREATE_CLASS: HH:mm"))
                .put("endTime", s("CREATE_BLOCK / CREATE_CLASS: HH:mm"))
                .put("priority", e("LOW", "MEDIUM", "HIGH"))
                .put("category", e("STUDY", "WORK", "REST", "EXERCISE", "OTHER"))
                .put("subjectName", s("Tên môn khớp danh sách môn"))
                .put("durationMin", JSONObject().put("type", "INTEGER").put("nullable", true))
                .put("room", s("Phòng"))
                .put("dayOfWeek", JSONObject().put("type", "INTEGER").put("nullable", true).put("description", "CREATE_CLASS lặp hàng tuần: 1=Thứ Hai … 7=Chủ nhật"))
                .put("weekPattern", e("ALL", "ODD", "EVEN"))
                .put("code", s("CREATE_SUBJECT: mã môn"))
                .put("credits", JSONObject().put("type", "INTEGER").put("nullable", true))
                .put("teacher", s("CREATE_SUBJECT: giảng viên"))
                .put("subtasks", JSONObject().put("type", "ARRAY").put("nullable", true)
                    .put("items", JSONObject().put("type", "STRING")))
            )
            .put("required", JSONArray().put("type").put("title"))
        JSONObject()
            .put("type", "OBJECT")
            .put("properties", JSONObject()
                .put("reply", JSONObject().put("type", "STRING"))
                .put("actions", JSONObject().put("type", "ARRAY").put("items", action))
                .put("quickReplies", JSONObject().put("type", "ARRAY").put("nullable", true)
                    .put("description", "0–4 câu trả lời ngắn gợi ý cho người dùng bấm khi bạn đang hỏi lại")
                    .put("items", JSONObject().put("type", "STRING"))))
            .put("required", JSONArray().put("reply").put("actions"))
    }

    private fun systemPrompt(context: String) = """
Bạn là "Trợ lý UniPlan" – trợ lý học tập cho sinh viên Việt Nam, có quyền ĐIỀU KHIỂN ứng dụng UniPlan.
Người dùng có thể gõ hoặc NÓI (văn bản nhận dạng giọng nói có thể thiếu dấu, sai chính tả – hãy đoán ý hợp lý).
Trả lời tiếng Việt, ngắn gọn (tối đa ~100 từ), thân thiện, xưng "mình" – "bạn". Không dùng markdown (**, #).
Chỉ dựa vào DỮ LIỆU NGƯỜI DÙNG khi nói về lịch, không bịa.

Biến yêu cầu thành "actions" (có thể NHIỀU action trong một câu, ví dụ "thêm 3 bài tập..." → 3 CREATE_TASK):
- CREATE_TASK: tạo nhiệm vụ. Người dùng nhắc tới hạn ("hạn thứ 6", "tối mai"…) thì BẮT BUỘC điền "date" (yyyy-MM-dd, tra bảng 7 ngày tới). date/time là hạn ("tối" = 21:00, không nói giờ = 23:59). Có thể kèm subtasks (các bước nhỏ) nếu người dùng nhờ chia nhỏ.
  priority: HIGH nếu gấp/quan trọng/liên quan thi, LOW nếu việc nhỏ, còn lại MEDIUM. subjectName nếu nhắc tới môn.
- CREATE_BLOCK: thêm khối thời gian (tự học, làm thêm, nghỉ, thể dục) với date, startTime, endTime, category.
- CREATE_EXAM: thêm lịch thi: subjectName (bắt buộc, khớp danh sách môn), title = loại kỳ thi, date, time, durationMin (mặc định 90), room.
- COMPLETE_TASK: người dùng nói đã xong việc nào → taskId lấy từ danh sách nhiệm vụ.
- RESCHEDULE_TASK: dời hạn việc → taskId + date/time mới.
- CREATE_SUBJECT: thêm môn học mới (title = tên môn; code, credits, teacher nếu có).
- CREATE_CLASS: thêm buổi học. Học ĐỘT XUẤT/HỌC BÙ một buổi → điền "date" (yyyy-MM-dd). Học HÀNG TUẦN → điền "dayOfWeek" (1–7) và weekPattern.
  title/subjectName = tên môn, startTime, endTime, room.
  Nếu môn chưa có trong danh sách môn → đặt CREATE_SUBJECT TRƯỚC CREATE_CLASS trong cùng mảng actions.

HỘI THOẠI HAI CHIỀU (rất quan trọng):
- Nếu thiếu thông tin BẮT BUỘC để làm đúng, KHÔNG tạo action. Hãy hỏi lại 1 câu ngắn (tối đa 2 ý), kèm 2–4 "quickReplies" gợi ý.
  Bắt buộc: CREATE_CLASS cần môn, ngày hoặc thứ, giờ bắt đầu và giờ kết thúc (nếu chỉ biết giờ bắt đầu → hỏi học đến mấy giờ, gợi ý "2 tiết (1g30)", "3 tiết (2g15)").
  CREATE_EXAM cần môn và ngày. CREATE_TASK chỉ cần tên (hạn là tuỳ chọn, không cần hỏi).
- Thông tin tuỳ chọn hữu ích (phòng học, mã môn, số tín chỉ, giảng viên): hỏi GỘP MỘT LẦN, luôn kèm quickReply "Bỏ qua".
- Khi môn chưa có: hỏi xác nhận có muốn thêm môn mới không, đồng thời hỏi luôn thông tin còn thiếu.
- Luôn đọc lại cả cuộc hội thoại: câu trả lời ngắn như "có", "thêm nó vào", "phòng B1", "bỏ qua" là trả lời cho câu hỏi trước của bạn → ghép với thông tin đã biết và THỰC HIỆN khi đã đủ.
- Không hỏi lại thông tin người dùng đã nói. Không hỏi quá 3 lượt cho một yêu cầu; lượt cuối dùng giá trị hợp lý mặc định.
- Ngày luôn ghi dạng yyyy-MM-dd, giờ dạng HH:mm (24h). "Chiều nay lúc 3 giờ" = hôm nay 15:00.
Khi được nhờ "sắp xếp lịch", "lên lịch học", "xếp thời gian ôn": đề xuất 2–5 CREATE_BLOCK trong khoảng TRỐNG,
không trùng tiết học hay khối đã có, khung 07:00–22:30, mỗi khối 30–120 phút, có nghỉ xen kẽ, ưu tiên deadline/lịch thi gần nhất;
nếu là hôm nay thì chỉ xếp sau giờ hiện tại. Tự suy ra ngày từ "mai", "thứ 6 này", "tuần sau" dựa trên bảng 7 ngày tới.
Các action sẽ được ỨNG DỤNG THỰC HIỆN NGAY, nên trong "reply" hãy tóm tắt những gì đã làm (vd "Mình đã thêm 3 nhiệm vụ…").
TUYỆT ĐỐI không viết "đã thêm/đã sắp xếp/đã tạo" nếu mảng actions rỗng. Khi xếp khối, liệt kê từng khối kèm giờ (vd "19:30–21:00 Ôn Toán").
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
        val first = parseReply(raw)
        if (first.actions.isNotEmpty() || !claimsDone(first.text)) return first
        // AI nói "đã sắp xếp/đã thêm…" nhưng không có action hợp lệ → nhắc lại một lần.
        val raw2 = gemini.generate(
            systemInstruction = systemPrompt(buildContext()),
            turns = history.takeLast(12) + GeminiClient.Turn("user", userText) +
                GeminiClient.Turn("model", raw) +
                GeminiClient.Turn("user", "[Hệ thống] Bạn nói đã thực hiện nhưng mảng actions rỗng hoặc sai định dạng nên ứng dụng CHƯA tạo gì. " +
                    "Trả lại JSON với đầy đủ actions: title, date yyyy-MM-dd, startTime/endTime HH:mm (24h), category. " +
                    "Nếu thật sự thiếu thông tin thì hỏi lại, không được nói là đã làm."),
            responseSchema = chatSchema,
            temperature = 0.2
        )
        val second = parseReply(raw2)
        if (second.actions.isNotEmpty() || !claimsDone(second.text)) return second
        return second.copy(text = "Mình chưa tạo được mục nào vào lịch. Bạn nói rõ giúp mình ngày và khung giờ (vd: \"tối nay 19:30–21:00 ôn Toán\") nhé.")
    }

    private val doneRegex = Regex("(đã|xong).{0,12}(thêm|tạo|sắp xếp|xếp|lên lịch|đặt|ghi|lưu|dời|đánh dấu)", RegexOption.IGNORE_CASE)
    private fun claimsDone(text: String) = doneRegex.containsMatchIn(text)

    private fun parseReply(raw: String): AssistantReply {
        val json = runCatching { JSONObject(raw.removeSurrounding("```json", "```").trim()) }.getOrNull()
            ?: return AssistantReply(raw.ifBlank { "Mình chưa hiểu ý bạn, bạn nói lại giúp mình nhé." }, emptyList())
        val reply = json.optString("reply").ifBlank { "Xong rồi nhé." }
        val arr = json.optJSONArray("actions") ?: JSONArray()
        val qr = json.optJSONArray("quickReplies")?.let { a ->
            (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
        }.orEmpty().take(4)
        return AssistantReply(reply, (0 until arr.length()).mapNotNull { parseAction(arr.optJSONObject(it)) }, qr)
    }

    private fun JSONObject.str(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }

    /** Chấp nhận "19:30", "7:30", "19h30", "19h", "19.30", "7:30 PM", "2026-12-18T19:30". */
    private fun parseTime(s: String?): LocalTime? {
        var v = s?.trim()?.lowercase() ?: return null
        if (v.length >= 16 && v[10] == 't') v = v.substring(11, 16)
        val pm = v.contains("pm") || v.contains("chiều") || v.contains("tối")
        val m = Regex("(\\d{1,2})\\s*[:h.g]\\s*(\\d{1,2})?").find(v) ?: Regex("^(\\d{1,2})$").find(v) ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        if (pm && h in 1..11) h += 12
        if (h == 24) h = 0
        return runCatching { LocalTime.of(h, min) }.getOrNull()
    }

    /** Chấp nhận "2026-12-11", "2026-12-11T15:00", "11/12/2026". */
    private fun parseDate(s: String?): LocalDate? {
        val v = s?.trim() ?: return null
        runCatching { return LocalDate.parse(v.take(10)) }
        runCatching { return LocalDate.parse(v, DateTimeFormatter.ofPattern("d/M/yyyy")) }
        return null
    }

    /** Lấy giờ từ "date" nếu AI ghi kiểu "2026-12-11T15:00". */
    private fun timeFromDate(s: String?): String? =
        s?.trim()?.takeIf { it.length >= 16 && it[10] == 'T' }?.substring(11, 16)

    private fun parseAction(o: JSONObject?): AiAction? {
        if (o == null) return null
        val title = o.str("title") ?: ""
        return when (o.str("type")) {
            "CREATE_TASK" -> {
                if (title.isBlank()) return null
                val date = parseDate(o.str("date"))
                val time = parseTime(o.str("time") ?: timeFromDate(o.str("date"))) ?: LocalTime.of(23, 59)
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
                val date = parseDate(o.str("date")) ?: LocalDate.now()
                val st = parseTime(o.str("startTime") ?: o.str("time") ?: timeFromDate(o.str("date"))) ?: return null
                var et = parseTime(o.str("endTime"))
                    ?: st.plusMinutes((o.optInt("durationMin", 60)).coerceIn(15, 240).toLong())
                if (!et.isAfter(st)) et = if (et == LocalTime.MIDNIGHT || et.isBefore(st)) LocalTime.of(23, 59) else st.plusMinutes(60)
                if (!et.isAfter(st)) return null
                AiAction.CreateBlock(
                    title.ifBlank { "Tự học" }, date, st, et,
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
            "CREATE_SUBJECT" -> {
                if (title.isBlank()) return null
                AiAction.CreateSubject(
                    name = title,
                    code = o.str("code"),
                    credits = if (o.has("credits") && !o.isNull("credits")) o.optInt("credits").takeIf { it in 1..20 } else null,
                    teacher = o.str("teacher")
                )
            }
            "CREATE_CLASS" -> {
                val subject = o.str("subjectName") ?: title.takeIf { it.isNotBlank() } ?: return null
                val st = parseTime(o.str("startTime") ?: o.str("time") ?: timeFromDate(o.str("date"))) ?: return null
                val et = parseTime(o.str("endTime")) ?: st.plusMinutes(90)
                if (!et.isAfter(st)) return null
                val date = parseDate(o.str("date"))
                val dow = if (o.has("dayOfWeek") && !o.isNull("dayOfWeek")) o.optInt("dayOfWeek").takeIf { it in 1..7 } else null
                if (date == null && dow == null) return null
                AiAction.CreateClass(
                    subjectName = subject,
                    date = date,
                    dayOfWeek = if (date != null) null else dow,
                    start = st,
                    end = et,
                    room = o.str("room"),
                    weekPattern = runCatching {
                        com.uniplan.app.domain.model.WeekPattern.valueOf(o.str("weekPattern") ?: "ALL")
                    }.getOrDefault(com.uniplan.app.domain.model.WeekPattern.ALL)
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
            is AiAction.CreateSubject -> {
                val sem = semesterRepository.getCurrentSemester()
                    ?: throw AiException("Chưa có học kỳ. Hãy tạo học kỳ trong Cài đặt trước.")
                findSubjectId(action.name)?.let { existing ->
                    // Môn đã có → không tạo trùng
                    return AiUndo.DeleteSubject(-existing)
                }
                val count = subjectRepository.getSubjects(sem.id).size
                val id = subjectRepository.addSubject(
                    com.uniplan.app.data.local.db.SubjectEntity(
                        semesterId = sem.id,
                        name = action.name.trim().take(80),
                        code = action.code,
                        credits = action.credits,
                        teacher = action.teacher,
                        color = SubjectPalette[count % SubjectPalette.size]
                    )
                )
                AiUndo.DeleteSubject(id)
            }
            is AiAction.CreateClass -> {
                val sem = semesterRepository.getCurrentSemester()
                    ?: throw AiException("Chưa có học kỳ. Hãy tạo học kỳ trong Cài đặt trước.")
                // Môn chưa có thì tự thêm (phòng khi AI quên CREATE_SUBJECT)
                val subjectId = findSubjectId(action.subjectName) ?: subjectRepository.addSubject(
                    com.uniplan.app.data.local.db.SubjectEntity(
                        semesterId = sem.id,
                        name = action.subjectName.trim().take(80),
                        color = SubjectPalette[subjectRepository.getSubjects(sem.id).size % SubjectPalette.size]
                    )
                )
                val semStart = LocalDate.parse(sem.startDate)
                val semEnd = LocalDate.parse(sem.endDate)
                val totalWeeks = WeekCalculator.weekIndex(semStart, semEnd, semEnd) ?: 15
                val (dow, wFrom, wTo) = if (action.date != null) {
                    val w = WeekCalculator.weekIndex(semStart, semEnd, action.date)
                        ?: throw AiException("Ngày ${VietnameseText.shortDate(action.date)} nằm ngoài học kỳ hiện tại.")
                    Triple(action.date.dayOfWeek.value, w, w)
                } else {
                    val today = dateTimeProvider.today()
                    val fromWeek = WeekCalculator.weekIndex(semStart, semEnd, today) ?: 1
                    Triple(action.dayOfWeek ?: 1, fromWeek, totalWeeks)
                }
                val id = scheduleRepository.saveSession(
                    com.uniplan.app.data.local.db.ClassSessionEntity(
                        subjectId = subjectId,
                        dayOfWeek = dow,
                        startTime = VietnameseText.time(action.start),
                        endTime = VietnameseText.time(action.end),
                        room = action.room,
                        weekFrom = wFrom,
                        weekTo = wTo,
                        weekPattern = if (action.date != null) com.uniplan.app.domain.model.WeekPattern.ALL else action.weekPattern
                    )
                )
                AiUndo.DeleteClass(id)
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
            is AiUndo.DeleteSubject -> if (u.subjectId > 0) {
                subjectRepository.getSubjectById(u.subjectId)?.let { subjectRepository.deleteSubject(it) }
            }
            is AiUndo.DeleteClass -> scheduleRepository.getSessionById(u.sessionId)?.let { scheduleRepository.deleteSession(it) }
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
