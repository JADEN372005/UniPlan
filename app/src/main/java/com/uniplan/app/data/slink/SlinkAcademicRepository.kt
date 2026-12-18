package com.uniplan.app.data.slink

import android.content.Context
import com.uniplan.app.data.local.db.ClassExceptionEntity
import com.uniplan.app.data.repository.ScheduleRepository
import com.uniplan.app.data.repository.SemesterRepository
import com.uniplan.app.data.repository.SubjectRepository
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.util.WeekCalculator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

// ───────────────────────── Ảnh chụp dữ liệu học vụ ─────────────────────────

@Serializable
data class RawLesson(
    val id: String,
    val date: String,      // yyyy-MM-dd (giờ VN)
    val start: String,     // HH:mm
    val end: String,
    val code: String,
    val name: String,
    val room: String? = null
)

@Serializable
data class ExamInfo(
    val code: String,
    val name: String,
    val label: String? = null,
    val startAt: String,   // yyyy-MM-dd'T'HH:mm
    val room: String? = null,
    val eligibility: String? = null,  // "Đủ điều kiện", "Cấm thi"…
    val resultCondition: String? = null, // điều kiện kết quả học tập: "Đạt", "Chưa duyệt"
    val feeCondition: String? = null     // điều kiện công nợ: "Đủ"…
)

@Serializable
data class GradePart(val score: Double? = null, val weight: Int)

@Serializable
data class CourseGrade(
    val code: String,
    val name: String,
    val credits: Int? = null,
    val termCode: String,
    val parts: List<GradePart> = emptyList(),
    val examWeight: Int? = null,
    val total: Double? = null,
    val letter: String? = null,
    val gpa4: Double? = null,
    val examStatus: String? = null
) {
    /** Điểm thành phần quy về thang 10 đã nhân trọng số (phần đã biết). */
    val partialScore: Double get() = parts.sumOf { (it.score ?: 0.0) * it.weight } / 100.0
    val missingParts: Int get() = parts.count { it.score == null }
    val effectiveExamWeight: Int get() = examWeight ?: (100 - parts.sumOf { it.weight }).coerceAtLeast(0)
    /** Điểm chuyên cần: thành phần 1 có trọng số 10% theo quy chế PTIT. */
    val attendanceScore: Double? get() = parts.firstOrNull()?.takeIf { it.weight in 5..15 }?.score

    /** Điểm thi tối thiểu để tổng kết đạt [target]; null nếu chưa đủ dữ liệu. */
    fun neededExamScore(target: Double): Double? {
        val w = effectiveExamWeight
        if (w <= 0 || parts.isEmpty() || missingParts > 0) return null
        val need = (target - 0.05 - partialScore) / (w / 100.0)   // tổng kết làm tròn 1 chữ số
        return ceil(need.coerceAtLeast(0.0) * 4) / 4               // điểm thi chấm theo bước 0.25
    }
}

@Serializable
data class TermSummary(
    val termCode: String,
    val termName: String,
    val cumGpa10: Double? = null,
    val cumGpa4: Double? = null,
    val termGpa10: Double? = null,
    val creditsAccumulated: Int? = null,
    val creditsOwed: Int? = null,
    val creditsRegisteredTerm: Int? = null,
    val standing: String? = null,
    val year: String? = null
)

@Serializable
data class ScheduleChange(
    val kind: String,          // ROOM, TIME, CANCELLED, ADDED, EXAM_NEW, EXAM_MOVED, GRADE, ELIGIBILITY
    val title: String,
    val detail: String,
    val date: String? = null,
    val detectedAt: Long,
    val appliedToSchedule: Boolean = false
)

@Serializable
data class AcademicSnapshot(
    val lastSync: Long = 0,
    val termCode: String? = null,
    val lessons: List<RawLesson> = emptyList(),
    val exams: List<ExamInfo> = emptyList(),
    val grades: List<CourseGrade> = emptyList(),
    val summary: TermSummary? = null,
    val changes: List<ScheduleChange> = emptyList()
)

data class SyncOutcome(val newChanges: List<ScheduleChange>, val snapshot: AcademicSnapshot)

/** Thang điểm chữ PTIT (hệ 10 → chữ). */
val PTIT_LETTERS = listOf("A+" to 9.0, "A" to 8.5, "B+" to 8.0, "B" to 7.0, "C+" to 6.5, "C" to 5.5, "D+" to 5.0, "D" to 4.0)

/**
 * "Trợ lý học vụ": đồng bộ định kỳ với S-Link, lưu ảnh chụp gần nhất, so sánh để phát hiện
 * đổi phòng / đổi giờ / nghỉ / học bù / lịch thi mới / điểm mới / thay đổi điều kiện dự thi,
 * rồi tự cập nhật ngoại lệ vào thời khoá biểu trong app.
 */
@Singleton
class SlinkAcademicRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: SlinkAuth,
    private val semesterRepository: SemesterRepository,
    private val subjectRepository: SubjectRepository,
    private val scheduleRepository: ScheduleRepository
) {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file get() = File(context.filesDir, "slink_academic.json")
    private val mutex = Mutex()
    private val hm = DateTimeFormatter.ofPattern("HH:mm")
    private val isoUtc = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")

    private val _snapshot = MutableStateFlow(AcademicSnapshot())
    val snapshot: StateFlow<AcademicSnapshot> = _snapshot.asStateFlow()

    val isLinked get() = auth.isLinked
    val studentName get() = auth.studentName

    suspend fun load(): AcademicSnapshot = withContext(Dispatchers.IO) {
        val s = runCatching { json.decodeFromString(AcademicSnapshot.serializer(), file.readText()) }.getOrNull() ?: AcademicSnapshot()
        _snapshot.value = s
        s
    }

    private fun persist(s: AcademicSnapshot) {
        file.writeText(json.encodeToString(AcademicSnapshot.serializer(), s))
        _snapshot.value = s
    }

    fun unlink() {
        auth.logout()
        runCatching { file.delete() }
        _snapshot.value = AcademicSnapshot()
    }

    // ───────────── HTTP ─────────────

    private fun get(url: String, token: String): Any? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code == 401 || code == 403) throw SlinkException("Phiên S-Link đã hết hạn.", needLogin = true)
            if (code !in 200..299) throw SlinkException("S-Link lỗi HTTP $code")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(text).opt("data")
        } catch (e: java.io.IOException) {
            throw SlinkException("Không kết nối được tới S-Link.")
        } finally {
            conn.disconnect()
        }
    }

    private fun JSONObject.s(k: String): String? =
        if (!has(k) || isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun JSONObject.d(k: String): Double? = if (!has(k) || isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }
    private fun JSONObject.i(k: String): Int? = if (!has(k) || isNull(k)) null else optInt(k)

    private fun local(iso: String?) = iso?.let { runCatching { Instant.parse(it).atZone(zone).toLocalDateTime() }.getOrNull() }

    private fun range(from: LocalDate, to: LocalDate): String {
        val utc = ZoneId.of("UTC")
        val f = from.atStartOfDay(zone).withZoneSameInstant(utc).format(isoUtc)
        val t = to.atTime(23, 59, 59, 999_000_000).atZone(zone).withZoneSameInstant(utc).format(isoUtc)
        return "from/$f/to/$t"
    }

    // ───────────── Đồng bộ ─────────────

    suspend fun sync(): SyncOutcome = mutex.withLock {
        withContext(Dispatchers.IO) {
            val old = if (_snapshot.value.lastSync == 0L) load() else _snapshot.value
            val token = auth.accessToken()
            val today = LocalDate.now(zone)

            // 1) Thời khoá biểu
            val tkb = get("https://gwdu.ptit.edu.vn/qldt/thoi-khoa-bieu/sv/" + range(today.minusMonths(5), today.plusMonths(6)), token) as? JSONArray ?: JSONArray()
            val lessons = (0 until tkb.length()).mapNotNull { parseLesson(tkb.optJSONObject(it)) }
                .filter { it.room?.equals("LMS", true) != true && it.start != "00:00" }
            val termCode = (0 until tkb.length()).asSequence()
                .mapNotNull { tkb.optJSONObject(it)?.optJSONObject("lopHocPhan")?.s("maHocKy") }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

            // 2) Lịch thi
            val examArr = runCatching {
                get("https://gwdu.ptit.edu.vn/khao-thi/lich-thi/lich-thi/sv/" + range(today.minusDays(7), today.plusMonths(6)), token) as? JSONArray
            }.getOrNull() ?: JSONArray()
            val exams = (0 until examArr.length()).flatMap { parseExam(examArr.optJSONObject(it)) }

            // 3) Điểm & GPA
            val (grades, summary) = runCatching { fetchGrades(token, termCode) }.getOrDefault(emptyList<CourseGrade>() to null)

            val now = System.currentTimeMillis()
            val changes = if (old.lastSync == 0L) emptyList() else diff(old, lessons, exams, grades, today, now)
            val applied = changes.map { c -> if (c.kind in setOf("ROOM", "TIME", "CANCELLED", "ADDED")) c.copy(appliedToSchedule = runCatching { applyToSchedule(c, old, lessons) }.getOrDefault(false)) else c }

            val snap = AcademicSnapshot(
                lastSync = now,
                termCode = termCode,
                lessons = lessons,
                exams = exams,
                grades = grades.ifEmpty { old.grades },
                summary = summary ?: old.summary,
                changes = (applied + old.changes).take(40)
            )
            persist(snap)
            SyncOutcome(applied, snap)
        }
    }

    private fun parseLesson(o: JSONObject?): RawLesson? {
        if (o == null) return null
        val st = local(o.s("thoiGianBatDau")) ?: return null
        val et = local(o.s("thoiGianKetThuc")) ?: return null
        val hp = o.optJSONObject("lopHocPhan")?.optJSONObject("hocPhan")
        val code = hp?.s("ma") ?: o.optJSONObject("lopHocPhan")?.s("maHocPhan") ?: return null
        val room = o.s("phongHoc")?.let { if (Regex("^8{6,}\\d*$").matches(it)) "Online" else it }
        return RawLesson(
            id = o.s("_id") ?: "${code}_${st}",
            date = st.toLocalDate().toString(),
            start = st.toLocalTime().format(hm),
            end = et.toLocalTime().format(hm),
            code = code,
            name = hp?.s("ten") ?: code,
            room = room
        )
    }

    private fun parseExam(o: JSONObject?): List<ExamInfo> {
        if (o == null) return emptyList()
        val st = local(o.s("thoiGianBatDau")) ?: return emptyList()
        val room = o.optJSONObject("phong")?.let { it.s("ten") ?: it.s("ma") }
        val list = o.optJSONArray("danhSachHocPhan") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            val hp = list.optJSONObject(i) ?: return@mapNotNull null
            val raw = hp.s("ma") ?: return@mapNotNull null
            ExamInfo(
                code = raw.substringBefore('(').trim(),
                name = hp.s("ten") ?: raw,
                label = Regex("\\(([^)]*)\\)").find(raw)?.groupValues?.get(1)?.trim(),
                startAt = st.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")),
                room = room,
                eligibility = o.s("trangThai"),
                resultCondition = o.s("dieuKienKetQuaHocTap"),
                feeCondition = o.s("dieuKienCongNo")
            )
        }
    }

    private fun fetchGrades(token: String, termCode: String?): Pair<List<CourseGrade>, TermSummary?> {
        val kn = (get("https://gwdu.ptit.edu.vn/qldt/sinh-vien/me/khoa-nganh", token) as? JSONObject)
            ?.optJSONObject("khoaNganhChinh")?.s("ma") ?: return emptyList<CourseGrade>() to null
        val enc = URLEncoder.encode(kn, "UTF-8")

        val terms = get("https://gwdu.ptit.edu.vn/qldt/kqht-hoc-ky/me/many/khoa-nganh/$enc?sort=" + URLEncoder.encode("{\"maHocKy\":1}", "UTF-8"), token) as? JSONArray
        val summary = terms?.let { arr ->
            val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            // Kỳ gần nhất đã có GPA tích luỹ
            val last = list.lastOrNull() ?: return@let null
            val hk = last.optJSONObject("hocKy")
            TermSummary(
                termCode = last.s("maHocKy") ?: "",
                termName = hk?.s("ten") ?: (last.s("maHocKy") ?: ""),
                cumGpa10 = last.d("trungBinhTichLuyToanKhoa"),
                cumGpa4 = last.d("trungBinhTichLuyToanKhoaThang4"),
                termGpa10 = last.d("trungBinhHocKy")?.takeIf { it > 0 },
                creditsAccumulated = last.i("tongSoTinChiTichLuyToanKhoa"),
                creditsOwed = last.i("tongSoTinChiNoToanKhoa"),
                creditsRegisteredTerm = last.i("tongSoTinChiDangKyHocKy"),
                standing = last.s("hocLuc"),
                year = last.s("trinhDo")
            )
        }

        val arr = get("https://gwdu.ptit.edu.vn/qldt/diem-hp-sv-hk/sinh-vien/me?maKhoaNganh=$enc", token) as? JSONArray ?: JSONArray()
        val grades = (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val hp = o.optJSONObject("hocPhan")
            val parts = (1..10).mapNotNull { k ->
                val w = o.i("trongSo$k")?.takeIf { it > 0 } ?: return@mapNotNull null
                GradePart(o.d("diemThanhPhan$k"), w)
            }
            CourseGrade(
                code = o.s("maHocPhan") ?: hp?.s("ma") ?: return@mapNotNull null,
                name = hp?.s("ten") ?: o.s("maHocPhan") ?: "",
                credits = hp?.i("soTinChi"),
                termCode = o.s("maHocKy") ?: "",
                parts = parts,
                examWeight = o.i("trongSoThi1")?.takeIf { it > 0 },
                total = o.d("diemTongKet"),
                letter = o.s("diemChu")?.takeIf { it != "X" },
                gpa4 = o.d("diemThang4"),
                examStatus = o.s("trangThaiThi")
            )
        }
        val current = termCode ?: grades.maxOfOrNull { it.termCode }
        return grades.filter { it.termCode == current } to summary
    }

    // ───────────── So sánh ảnh chụp ─────────────

    private fun diff(
        old: AcademicSnapshot,
        lessons: List<RawLesson>,
        exams: List<ExamInfo>,
        grades: List<CourseGrade>,
        today: LocalDate,
        now: Long
    ): List<ScheduleChange> {
        val out = mutableListOf<ScheduleChange>()
        val t = today.toString()
        val oldById = old.lessons.associateBy { it.id }
        val newById = lessons.associateBy { it.id }
        val oldMax = old.lessons.maxOfOrNull { it.date } ?: t
        fun dd(d: String) = runCatching { LocalDate.parse(d).let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) } }.getOrDefault(d)

        for (n in lessons.filter { it.date >= t }) {
            val o = oldById[n.id]
            if (o == null) {
                if (n.date <= oldMax) out += ScheduleChange("ADDED", "Buổi học mới: ${n.name}", "${dd(n.date)} · ${n.start}–${n.end}" + (n.room?.let { " · $it" } ?: ""), n.date, now)
                continue
            }
            if (o.room != n.room) out += ScheduleChange("ROOM", "Đổi phòng: ${n.name}", "${dd(n.date)} ${n.start}: ${o.room ?: "?"} → ${n.room ?: "?"}", n.date, now)
            if (o.start != n.start || o.end != n.end) out += ScheduleChange("TIME", "Đổi giờ: ${n.name}", "${dd(n.date)}: ${o.start}–${o.end} → ${n.start}–${n.end}", n.date, now)
        }
        for (o in old.lessons.filter { it.date >= t && it.id !in newById }) {
            out += ScheduleChange("CANCELLED", "Nghỉ học: ${o.name}", "${dd(o.date)} · ${o.start}–${o.end}" + (o.room?.let { " · $it" } ?: ""), o.date, now)
        }

        val oldExams = old.exams.associateBy { it.code + "|" + (it.label ?: "") }
        for (e in exams.filter { it.startAt.take(10) >= t }) {
            val o = oldExams[e.code + "|" + (e.label ?: "")]
            val when_ = "${dd(e.startAt.take(10))} ${e.startAt.drop(11)}" + (e.room?.let { " · $it" } ?: "")
            when {
                o == null -> out += ScheduleChange("EXAM_NEW", "Lịch thi mới: ${e.name}", when_, e.startAt.take(10), now)
                o.startAt != e.startAt || o.room != e.room -> out += ScheduleChange("EXAM_MOVED", "Lịch thi thay đổi: ${e.name}", when_, e.startAt.take(10), now)
                o.eligibility != e.eligibility || o.resultCondition != e.resultCondition ->
                    out += ScheduleChange("ELIGIBILITY", "Điều kiện dự thi: ${e.name}", "${e.eligibility ?: "?"} · kết quả học tập: ${e.resultCondition ?: "?"}", e.startAt.take(10), now)
            }
        }

        val oldGrades = old.grades.associateBy { it.code }
        for (g in grades) {
            val o = oldGrades[g.code] ?: continue
            val newly = g.parts.indices.filter { i -> g.parts[i].score != null && o.parts.getOrNull(i)?.score == null }
            if (newly.isNotEmpty()) {
                out += ScheduleChange("GRADE", "Có điểm mới: ${g.name}", newly.joinToString { i -> "TP${i + 1} (${g.parts[i].weight}%): ${fmt(g.parts[i].score)}" }, null, now)
            }
            if (g.total != null && o.total == null) {
                out += ScheduleChange("GRADE", "Có điểm tổng kết: ${g.name}", "${fmt(g.total)} · ${g.letter ?: ""}", null, now)
            }
            if (g.examStatus != o.examStatus && g.examStatus != null) {
                out += ScheduleChange("ELIGIBILITY", "Trạng thái thi: ${g.name}", "${o.examStatus ?: "?"} → ${g.examStatus}", null, now)
            }
        }
        return out
    }

    private fun fmt(d: Double?) = d?.let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) } ?: "-"

    // ───────────── Ghi thay đổi vào thời khoá biểu ─────────────

    /** Đặt ngoại lệ (đổi phòng / đổi giờ / nghỉ / học bù) lên buổi học tương ứng trong app. */
    private suspend fun applyToSchedule(c: ScheduleChange, old: AcademicSnapshot, lessons: List<RawLesson>): Boolean {
        val dateStr = c.date ?: return false
        val date = LocalDate.parse(dateStr)
        val sem = semesterRepository.getCurrentSemester() ?: return false
        val semStart = LocalDate.parse(sem.startDate)
        val semEnd = LocalDate.parse(sem.endDate)
        val week = WeekCalculator.weekIndex(semStart, semEnd, date) ?: return false

        // Tìm bản ghi buổi học liên quan (cũ cho nghỉ/đổi, mới cho học bù)
        val name = c.title.substringAfter(": ")
        val lesson = (if (c.kind == "CANCELLED") old.lessons else lessons).let { list ->
            list.firstOrNull { it.date == dateStr && it.name == name && c.detail.contains(it.start) }
                ?: list.firstOrNull { it.date == dateStr && it.name == name }
        }
            ?: return false
        val subjects = subjectRepository.getSubjects(sem.id)
        val subject = subjects.firstOrNull { it.code.equals(lesson.code, true) } ?: subjects.firstOrNull { it.name.equals(lesson.name, true) } ?: return false
        val sessions = scheduleRepository.getSessionsBySemester(sem.id).filter { it.subjectId == subject.id && it.isActive }

        if (c.kind == "ADDED") {
            val host = sessions.firstOrNull { it.dayOfWeek != date.dayOfWeek.value } ?: sessions.firstOrNull() ?: return false
            scheduleRepository.saveException(
                ClassExceptionEntity(sessionId = host.id, date = dateStr, status = ExceptionStatus.MAKEUP,
                    newRoom = lesson.room, newStartTime = lesson.start, newEndTime = lesson.end, note = "Học bù (S-Link)")
            )
            return true
        }

        val oldLesson = old.lessons.firstOrNull { it.id == lesson.id } ?: lesson
        val st = LocalTime.parse(oldLesson.start)
        val et = LocalTime.parse(oldLesson.end)
        val target = sessions.filter {
            it.dayOfWeek == date.dayOfWeek.value && week in it.weekFrom..it.weekTo &&
                WeekCalculator.matchesPattern(it.weekPattern, week) &&
                !LocalTime.parse(it.startTime).isAfter(st) && !LocalTime.parse(it.endTime).isBefore(et)
        }.singleOrNull() ?: return false

        val newLesson = lessons.firstOrNull { it.id == lesson.id }
        val ex = when (c.kind) {
            "ROOM" -> ClassExceptionEntity(sessionId = target.id, date = dateStr, status = ExceptionStatus.ROOM_CHANGED, newRoom = newLesson?.room, note = "Đổi phòng (S-Link)")
            "TIME" -> {
                // Chỉ đổi giờ khi buổi trong app khớp đúng bản ghi (không phải buổi đã gộp nhiều tiết)
                if (target.startTime != oldLesson.start || target.endTime != oldLesson.end || newLesson == null) return false
                ClassExceptionEntity(sessionId = target.id, date = dateStr, status = ExceptionStatus.TIME_CHANGED, newStartTime = newLesson.start, newEndTime = newLesson.end, note = "Đổi giờ (S-Link)")
            }
            "CANCELLED" -> {
                // Nếu vẫn còn tiết khác của môn này trong khung buổi đó thì không coi là nghỉ cả buổi
                val stillHas = lessons.any { it.date == dateStr && it.code == lesson.code && it.start < target.endTime && it.end > target.startTime }
                if (stillHas) return false
                ClassExceptionEntity(sessionId = target.id, date = dateStr, status = ExceptionStatus.CANCELED, note = "Nghỉ (S-Link)")
            }
            else -> return false
        }
        scheduleRepository.saveException(ex)
        return true
    }
}
