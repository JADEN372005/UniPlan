package com.uniplan.app.data.slink

import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.ExamEntity
import com.uniplan.app.data.local.db.SemesterEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.repository.ExamRepository
import com.uniplan.app.data.repository.ScheduleRepository
import com.uniplan.app.data.repository.SemesterRepository
import com.uniplan.app.data.repository.SubjectRepository
import com.uniplan.app.domain.model.ClassType
import com.uniplan.app.domain.model.WeekPattern
import com.uniplan.app.util.WeekCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

// ───────────────────────── Dữ liệu lấy từ S-Link ─────────────────────────

/** Một buổi học cụ thể (có ngày) trong thời khoá biểu S-Link. */
data class SlinkLesson(
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val code: String,          // mã học phần, vd INT1342_CLC
    val name: String,          // tên học phần
    val credits: Int?,
    val teacher: String?,
    val room: String?,
    val type: ClassType,
    val termCode: String,      // mã học kỳ, vd 20261
    val startPeriod: Int?,
    val endPeriod: Int?
)

data class SlinkExam(
    val start: LocalDateTime,
    val durationMin: Int,
    val code: String,
    val name: String,
    val label: String?,        // phần trong ngoặc, vd "Báo cáo"
    val room: String?
)

data class SlinkTerm(
    val code: String,
    val label: String,
    val lessons: List<SlinkLesson>,
    /** Số bài học online tự học trên LMS (không có giờ cố định) đã bỏ qua. */
    val skippedOnline: Int = 0
)

// ───────────────────────── Kế hoạch nhập ─────────────────────────

data class PlannedSubject(
    val code: String,
    val name: String,
    val credits: Int?,
    val teacher: String?,
    val existingId: Long?
)

data class PlannedSession(
    val subjectCode: String,
    val subjectName: String,
    val dayOfWeek: Int,
    val start: LocalTime,
    val end: LocalTime,
    val room: String?,
    val type: ClassType,
    val weekFrom: Int,
    val weekTo: Int,
    val pattern: WeekPattern,
    val lessonCount: Int,
    val startPeriod: Int?,
    val endPeriod: Int?,
    val alreadyExists: Boolean
)

data class PlannedExam(
    val subjectCode: String,
    val subjectName: String,
    val examType: String,
    val start: LocalDateTime,
    val durationMin: Int,
    val room: String?,
    val alreadyExists: Boolean
)

data class SlinkSyncPlan(
    val term: SlinkTerm,
    val semesterName: String,
    val semesterStart: LocalDate,
    val semesterEnd: LocalDate,
    /** Học kỳ có sẵn trong app sẽ dùng; null = tạo học kỳ mới. */
    val existingSemesterId: Long?,
    val subjects: List<PlannedSubject>,
    val sessions: List<PlannedSession>,
    val exams: List<PlannedExam>
) {
    val newSessions get() = sessions.count { !it.alreadyExists }
    val newExams get() = exams.count { !it.alreadyExists }
    val totalWeeks get() = WeekCalculator.weekIndex(semesterStart, semesterEnd, semesterEnd) ?: 0
}

data class SlinkImportResult(val sessions: Int, val subjects: Int, val exams: Int, val semesterName: String)

/**
 * Chia danh sách tuần thành các đoạn: tuần liên tiếp → ALL, cách tuần → ODD/EVEN.
 * Vd [1,2,3,4,7,9,11] → (1..4 ALL), (7..11 ODD).
 */
fun weekRuns(weeks: List<Int>): List<Triple<Int, Int, WeekPattern>> {
    if (weeks.isEmpty()) return emptyList()
    val out = mutableListOf<Triple<Int, Int, WeekPattern>>()
    var i = 0
    while (i < weeks.size) {
        val from = weeks[i]
        if (i == weeks.size - 1) { out += Triple(from, from, WeekPattern.ALL); break }
        val step = weeks[i + 1] - from
        if (step > 2) { out += Triple(from, from, WeekPattern.ALL); i++; continue }
        var j = i + 1
        while (j + 1 < weeks.size && weeks[j + 1] - weeks[j] == step) j++
        val to = weeks[j]
        val pattern = if (step == 1) WeekPattern.ALL else if (from % 2 == 1) WeekPattern.ODD else WeekPattern.EVEN
        out += Triple(from, to, pattern)
        i = j + 1
    }
    return out
}

class SlinkException(message: String, val needLogin: Boolean = false) : Exception(message)

/**
 * Đồng bộ thời khoá biểu + lịch thi từ cổng S-Link của PTIT (slink.ptit.edu.vn).
 *
 * S-Link là web app đăng nhập qua Keycloak SSO (gwdu.ptit.edu.vn). Sau khi người dùng
 * đăng nhập trong WebView, ứng dụng lấy access token (OIDC) từ sessionStorage của trang
 * rồi gọi trực tiếp các API mà chính S-Link dùng:
 *   GET https://gwdu.ptit.edu.vn/qldt/thoi-khoa-bieu/sv/from/{ISO}/to/{ISO}
 *   GET https://gwdu.ptit.edu.vn/khao-thi/lich-thi/lich-thi/sv/from/{ISO}/to/{ISO}
 * Token chỉ giữ trong bộ nhớ, không lưu xuống máy.
 */
@Singleton
class SlinkRepository @Inject constructor(
    private val semesterRepository: SemesterRepository,
    private val subjectRepository: SubjectRepository,
    private val scheduleRepository: ScheduleRepository,
    private val examRepository: ExamRepository
) {
    private val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val isoUtc: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
    private val examIso: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    // ───────────── Gọi API ─────────────

    private fun rangeUrl(base: String, from: LocalDate, to: LocalDate): String {
        val f = from.atStartOfDay(zone).toInstant().atZone(ZoneId.of("UTC")).format(isoUtc)
        val t = to.atTime(23, 59, 59, 999_000_000).atZone(zone).toInstant().atZone(ZoneId.of("UTC")).format(isoUtc)
        return "$base/from/$f/to/$t"
    }

    private fun getJson(url: String, token: String): JSONArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Language", "vi")
        }
        try {
            val code = conn.responseCode
            if (code == 401 || code == 403) throw SlinkException("Phiên đăng nhập S-Link đã hết hạn, hãy đăng nhập lại.", needLogin = true)
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw SlinkException("S-Link trả lỗi HTTP $code. Thử lại sau ít phút nhé.")
            val json = JSONObject(body)
            return json.optJSONArray("data") ?: JSONArray()
        } catch (e: SlinkException) {
            throw e
        } catch (e: java.io.IOException) {
            throw SlinkException("Không kết nối được tới S-Link. Kiểm tra mạng rồi thử lại.")
        } finally {
            conn.disconnect()
        }
    }

    /** Lấy toàn bộ buổi học trong khoảng ~14 tháng quanh hôm nay, nhóm theo học kỳ. */
    suspend fun fetchTerms(token: String): List<SlinkTerm> = withContext(Dispatchers.IO) {
        val today = LocalDate.now(zone)
        val arr = getJson(rangeUrl("https://gwdu.ptit.edu.vn/qldt/thoi-khoa-bieu/sv", today.minusMonths(6), today.plusMonths(8)), token)
        val all = (0 until arr.length()).mapNotNull { parseLesson(arr.optJSONObject(it)) }
        all.groupBy { it.termCode }
            .mapNotNull { (code, list) ->
                val (online, offline) = list.partition { isSelfStudyOnline(it) }
                val merged = mergeAdjacent(offline)
                if (merged.isEmpty()) null
                else SlinkTerm(code, termLabel(code, merged), merged, skippedOnline = online.size)
            }
            .sortedBy { it.lessons.first().date }
    }

    suspend fun fetchExams(token: String, from: LocalDate, to: LocalDate): List<SlinkExam> = withContext(Dispatchers.IO) {
        val arr = getJson(rangeUrl("https://gwdu.ptit.edu.vn/khao-thi/lich-thi/lich-thi/sv", from, to), token)
        (0 until arr.length()).flatMap { parseExams(arr.optJSONObject(it)) }
    }

    /** Bài học LMS tự học: phòng "LMS" hoặc giờ 00:00 (không có giờ học thật). */
    private fun isSelfStudyOnline(l: SlinkLesson) =
        l.room.equals("LMS", ignoreCase = true) || l.start == LocalTime.MIDNIGHT

    /**
     * S-Link tách một buổi nhiều tiết thành nhiều bản ghi (vd 07:00–08:50 và 09:00–09:50).
     * Gộp các bản ghi cùng ngày, cùng môn, cùng phòng, cùng loại nếu cách nhau ≤ 15 phút.
     */
    private fun mergeAdjacent(lessons: List<SlinkLesson>): List<SlinkLesson> =
        lessons.groupBy { listOf(it.date, it.code, it.type, it.room ?: "") }
            .values
            .flatMap { group ->
                val sorted = group.sortedBy { it.start }
                val out = mutableListOf<SlinkLesson>()
                for (l in sorted) {
                    val last = out.lastOrNull()
                    if (last != null && !l.start.isAfter(last.end.plusMinutes(15))) {
                        out[out.size - 1] = last.copy(
                            end = maxOf(last.end, l.end),
                            startPeriod = listOfNotNull(last.startPeriod, l.startPeriod).minOrNull(),
                            endPeriod = listOfNotNull(last.endPeriod, l.endPeriod).maxOrNull()
                        )
                    } else out += l
                }
                out
            }
            .sortedWith(compareBy({ it.date }, { it.start }))

    private fun JSONObject.s(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun toLocal(iso: String?): LocalDateTime? =
        iso?.let { runCatching { Instant.parse(it).atZone(zone).toLocalDateTime() }.getOrNull() }

    private fun parseLesson(o: JSONObject?): SlinkLesson? {
        if (o == null) return null
        val start = toLocal(o.s("thoiGianBatDau")) ?: return null
        val end = toLocal(o.s("thoiGianKetThuc")) ?: return null
        val lhp = o.optJSONObject("lopHocPhan")
        val hp = lhp?.optJSONObject("hocPhan")
        val className = o.s("tenLopHocPhan") ?: lhp?.s("ten") ?: ""
        val code = hp?.s("ma") ?: lhp?.s("maHocPhan") ?: className.substringBefore('-').ifBlank { return null }
        val name = hp?.s("ten") ?: code
        val loai = (o.s("loaiHinhHocTap") ?: "").lowercase()
        val type = when {
            "thí nghiệm" in loai -> ClassType.LAB
            "thực hành" in loai || className.endsWith("-TH") -> ClassType.PRACTICE
            else -> ClassType.LECTURE
        }
        val teacher = o.optJSONObject("giangVien")?.s("hoTen") ?: o.s("tenNhanSu")
        return SlinkLesson(
            date = start.toLocalDate(),
            start = start.toLocalTime().withSecond(0).withNano(0),
            end = end.toLocalTime().withSecond(0).withNano(0),
            code = code,
            name = name,
            credits = hp?.optInt("soTinChi", 0)?.takeIf { it > 0 },
            teacher = teacher,
            room = o.s("phongHoc")?.let { if (Regex("^8{6,}\\d*$").matches(it)) "Online" else it },
            type = type,
            termCode = lhp?.s("maHocKy") ?: "?",
            startPeriod = o.optInt("tietBatDau", 0).takeIf { it > 0 },
            endPeriod = o.optInt("tietKetThuc", 0).takeIf { it > 0 }
        )
    }

    private fun parseExams(o: JSONObject?): List<SlinkExam> {
        if (o == null) return emptyList()
        val start = toLocal(o.s("thoiGianBatDau")) ?: return emptyList()
        val end = toLocal(o.s("thoiGianKetThuc"))
        val dur = end?.let { Duration.between(start, it).toMinutes().toInt() }?.takeIf { it in 10..300 } ?: 90
        val room = o.optJSONObject("phong")?.let { it.s("ten") ?: it.s("ma") }
        val list = o.optJSONArray("danhSachHocPhan") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            val hp = list.optJSONObject(i) ?: return@mapNotNull null
            val raw = hp.s("ma") ?: return@mapNotNull null
            val label = Regex("\\(([^)]*)\\)").find(raw)?.groupValues?.get(1)?.trim()
            SlinkExam(start, dur, raw.substringBefore('(').trim(), hp.s("ten") ?: raw, label, room)
        }
    }

    /** "20261" → "HK1 2026–2027" (đoán theo quy ước mã học kỳ của PTIT). */
    private fun termLabel(code: String, lessons: List<SlinkLesson>): String {
        val year = code.take(4).toIntOrNull()
        val k = code.drop(4).toIntOrNull()
        return if (year != null && k != null) {
            when (k) {
                1, 2 -> "HK$k $year–${year + 1}"
                else -> "Học kỳ hè $year–${year + 1}"
            }
        } else {
            val d = lessons.firstOrNull()?.date
            "Học kỳ S-Link" + (d?.let { " ${it.monthValue}/${it.year}" } ?: "")
        }
    }

    /** Học kỳ nên chọn mặc định: học kỳ đang diễn ra, nếu không thì học kỳ sắp tới, nếu không thì gần nhất. */
    fun defaultTerm(terms: List<SlinkTerm>): SlinkTerm? {
        val today = LocalDate.now(zone)
        return terms.firstOrNull { t -> !today.isBefore(t.lessons.first().date.minusDays(14)) && !today.isAfter(t.lessons.last().date.plusDays(30)) }
            ?: terms.firstOrNull { it.lessons.first().date.isAfter(today) }
            ?: terms.lastOrNull()
    }

    // ───────────── Lập kế hoạch ─────────────

    suspend fun buildPlan(term: SlinkTerm, exams: List<SlinkExam>): SlinkSyncPlan {
        val first = term.lessons.first().date
        val last = term.lessons.last().date
        val semStartNew = WeekCalculator.weekStart(first)
        val semEndNew = WeekCalculator.weekStart(last).plusDays(6)

        // Dùng học kỳ hiện tại nếu nó bao trọn mọi buổi học; nếu không thì tạo học kỳ mới.
        val current = semesterRepository.getCurrentSemester()
        val reuse: SemesterEntity? = current?.takeIf {
            runCatching {
                !LocalDate.parse(it.startDate).isAfter(first) && !LocalDate.parse(it.endDate).isBefore(last)
            }.getOrDefault(false)
        }
        val semStart = reuse?.let { LocalDate.parse(it.startDate) } ?: semStartNew
        val semEnd = reuse?.let { LocalDate.parse(it.endDate) } ?: semEndNew

        val existingSubjects = reuse?.let { subjectRepository.getSubjects(it.id) }.orEmpty()
        fun findSubject(code: String, name: String) = existingSubjects.firstOrNull {
            it.code?.equals(code, ignoreCase = true) == true || it.name.trim().equals(name.trim(), ignoreCase = true)
        }
        val existingSessions = reuse?.let { scheduleRepository.getSessionsBySemester(it.id) }.orEmpty()

        // Môn học
        val subjects = term.lessons.groupBy { it.code }.map { (code, ls) ->
            val l = ls.first()
            PlannedSubject(
                code = code,
                name = l.name,
                credits = l.credits,
                teacher = ls.mapNotNull { it.teacher }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key,
                existingId = findSubject(code, l.name)?.id
            )
        }.sortedBy { it.name }
        val subjectIdByCode = subjects.associate { it.code to it.existingId }

        // Gom các buổi có cùng môn/thứ/giờ/phòng/loại thành lịch lặp hàng tuần
        val sessions = term.lessons
            .groupBy { listOf(it.code, it.date.dayOfWeek.value, it.start, it.end, it.room ?: "", it.type) }
            .flatMap { (_, ls) ->
                val l = ls.first()
                val weeks = ls.mapNotNull { WeekCalculator.weekIndex(semStart, semEnd, it.date) }.distinct().sorted()
                weekRuns(weeks).map { (from, to, pattern) ->
                    val count = weeks.count { it in from..to && WeekCalculator.matchesPattern(pattern, it) }
                    val sid = subjectIdByCode[l.code]
                    val exists = sid != null && existingSessions.any {
                        it.subjectId == sid && it.dayOfWeek == l.date.dayOfWeek.value &&
                            it.startTime == fmt(l.start) && it.endTime == fmt(l.end) &&
                            it.weekFrom <= from && it.weekTo >= to
                    }
                    PlannedSession(
                        subjectCode = l.code, subjectName = l.name,
                        dayOfWeek = l.date.dayOfWeek.value, start = l.start, end = l.end,
                        room = l.room, type = l.type,
                        weekFrom = from, weekTo = to, pattern = pattern, lessonCount = count,
                        startPeriod = l.startPeriod, endPeriod = l.endPeriod,
                        alreadyExists = exists
                    )
                }
            }
            .sortedWith(compareBy({ it.subjectName }, { it.dayOfWeek }, { it.start }, { it.weekFrom }))

        // Lịch thi: chỉ lấy kỳ thi từ hôm nay trở đi
        val today = LocalDate.now(zone)
        val existingExams = examRepository.getExamsBetween(today.toString(), today.plusYears(1).toString())
        val names = subjects.associate { it.code.lowercase() to it.name }
        val plannedExams = exams
            .filter { !it.start.toLocalDate().isBefore(today) }
            .distinctBy { listOf(it.code, it.label, it.start) }
            .map { e ->
                val sid = subjectIdByCode[e.code]
                PlannedExam(
                    subjectCode = e.code,
                    subjectName = names[e.code.lowercase()] ?: e.name,
                    examType = e.label ?: "Cuối kỳ",
                    start = e.start,
                    durationMin = e.durationMin,
                    room = e.room,
                    alreadyExists = sid != null && existingExams.any {
                        it.subjectId == sid && it.startAt.take(16) == e.start.format(examIso)
                    }
                )
            }
            .sortedBy { it.start }

        return SlinkSyncPlan(
            term = term,
            semesterName = reuse?.name ?: term.label,
            semesterStart = semStart,
            semesterEnd = semEnd,
            existingSemesterId = reuse?.id,
            subjects = subjects,
            sessions = sessions,
            exams = plannedExams
        )
    }

    private fun fmt(t: LocalTime) = t.format(DateTimeFormatter.ofPattern("HH:mm"))

    // ───────────── Ghi vào cơ sở dữ liệu ─────────────

    suspend fun apply(plan: SlinkSyncPlan, includeExams: Boolean): SlinkImportResult {
        val semId = plan.existingSemesterId ?: semesterRepository.addSemester(
            name = plan.semesterName,
            startDate = plan.semesterStart.toString(),
            endDate = plan.semesterEnd.toString(),
            isCurrent = true
        )
        val palette = listOf(
            0xFFFF8A80.toInt(), 0xFF82B1FF.toInt(), 0xFFA7FFEB.toInt(), 0xFFFFD180.toInt(),
            0xFFEA80FC.toInt(), 0xFFB9F6CA.toInt(), 0xFFFFE57F.toInt(), 0xFF80D8FF.toInt()
        )
        val existing = subjectRepository.getSubjects(semId)
        var newSubjects = 0
        val idByCode = mutableMapOf<String, Long>()
        for (s in plan.subjects) {
            val old = existing.firstOrNull { it.id == s.existingId }
            val id = if (old != null) {
                // Bổ sung thông tin còn thiếu cho môn đã có
                val merged = old.copy(
                    code = old.code ?: s.code,
                    credits = old.credits ?: s.credits,
                    teacher = old.teacher ?: s.teacher
                )
                if (merged != old) subjectRepository.updateSubject(merged)
                old.id
            } else {
                newSubjects++
                subjectRepository.addSubject(
                    SubjectEntity(
                        semesterId = semId,
                        code = s.code,
                        name = s.name.take(80),
                        credits = s.credits,
                        teacher = s.teacher,
                        color = palette[(existing.size + newSubjects - 1) % palette.size]
                    )
                )
            }
            idByCode[s.code] = id
        }

        var sessions = 0
        for (p in plan.sessions.filter { !it.alreadyExists }) {
            val sid = idByCode[p.subjectCode] ?: continue
            scheduleRepository.saveSession(
                ClassSessionEntity(
                    subjectId = sid,
                    dayOfWeek = p.dayOfWeek,
                    startPeriod = p.startPeriod,
                    endPeriod = p.endPeriod,
                    startTime = fmt(p.start),
                    endTime = fmt(p.end),
                    room = p.room,
                    type = p.type,
                    weekFrom = p.weekFrom,
                    weekTo = p.weekTo,
                    weekPattern = p.pattern
                )
            )
            sessions++
        }

        var exams = 0
        if (includeExams) {
            for (e in plan.exams.filter { !it.alreadyExists }) {
                val sid = idByCode[e.subjectCode] ?: subjectRepository.addSubject(
                    SubjectEntity(semesterId = semId, code = e.subjectCode, name = e.subjectName.take(80),
                        color = palette[(existing.size + newSubjects) % palette.size])
                ).also { newSubjects++; idByCode[e.subjectCode] = it }
                examRepository.saveExam(
                    ExamEntity(
                        subjectId = sid,
                        examType = e.examType,
                        startAt = e.start.format(examIso),
                        durationMin = e.durationMin,
                        room = e.room
                    )
                )
                exams++
            }
        }
        return SlinkImportResult(sessions, newSubjects, exams, plan.semesterName)
    }
}
