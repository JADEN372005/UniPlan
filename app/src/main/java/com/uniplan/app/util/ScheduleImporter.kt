package com.uniplan.app.util

import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.domain.model.ClassType
import com.uniplan.app.domain.model.WeekPattern
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class ParsedScheduleRow(
    val subjectName: String,
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val startTime: String,
    val endTime: String,
    val room: String?,
    val weekFrom: Int = 1,
    val weekTo: Int = 15
)

object ScheduleImporter {
    /**
     * Parses CSV or tab-separated lines in format:
     * SubjectName, DayOfWeek(2-8 or T2-CN), StartTime(HH:mm), EndTime(HH:mm), Room(optional)
     */
    fun parseText(raw: String): List<ParsedScheduleRow> {
        val result = mutableListOf<ParsedScheduleRow>()
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }

        for (line in lines) {
            val sep = if (line.contains("\t")) "\t" else ","
            val parts = line.split(sep).map { it.trim() }
            if (parts.size < 4) continue

            val name = parts[0]
            val day = parseDayOfWeek(parts[1]) ?: continue
            val start = parseTime(parts[2]) ?: continue
            val end = parseTime(parts[3]) ?: continue
            val room = parts.getOrNull(4)?.takeIf { it.isNotBlank() }

            if (name.isNotBlank() && start.isBefore(end)) {
                // Luôn lưu dạng "HH:mm" vì các nơi khác đọc lại bằng LocalTime.parse()
                result.add(ParsedScheduleRow(name, day, start.format(HH_MM), end.format(HH_MM), room))
            }
        }
        return result
    }

    private fun parseDayOfWeek(raw: String): Int? {
        val upper = raw.uppercase().trim()
        return when (upper) {
            "2", "T2", "THỨ 2", "MON" -> 1
            "3", "T3", "THỨ 3", "TUE" -> 2
            "4", "T4", "THỨ 4", "WED" -> 3
            "5", "T5", "THỨ 5", "THU" -> 4
            "6", "T6", "THỨ 6", "FRI" -> 5
            "7", "T7", "THỨ 7", "SAT" -> 6
            "8", "CN", "CHỦ NHẬT", "SUN" -> 7
            else -> null
        }
    }

    private val INPUT_TIME = DateTimeFormatter.ofPattern("H:mm")
    private val HH_MM = DateTimeFormatter.ofPattern("HH:mm")

    /** Nhận "7:30" hoặc "07:30"; trả null nếu giờ không hợp lệ (25:00, 07:99, abc…). */
    private fun parseTime(t: String): LocalTime? =
        runCatching { LocalTime.parse(t, INPUT_TIME) }.getOrNull()
}
