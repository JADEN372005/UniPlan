package com.uniplan.app.util

import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.domain.model.ClassType
import com.uniplan.app.domain.model.WeekPattern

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
            val start = parts[2]
            val end = parts[3]
            val room = parts.getOrNull(4)?.takeIf { it.isNotBlank() }

            if (name.isNotBlank() && isValidTime(start) && isValidTime(end)) {
                result.add(ParsedScheduleRow(name, day, start, end, room))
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

    private fun isValidTime(t: String): Boolean =
        Regex("^\\d{1,2}:\\d{2}$").matches(t)
}
