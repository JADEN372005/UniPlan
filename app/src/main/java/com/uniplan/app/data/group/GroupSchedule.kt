package com.uniplan.app.data.group

import android.content.Context
import android.util.Base64
import com.uniplan.app.data.plan.BusyTimeProvider
import com.uniplan.app.data.plan.FreeTimeMath
import com.uniplan.app.data.plan.Span
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lịch bận của một người, dạng gọn để nhét vào mã QR.
 * Chỉ chứa KHOẢNG BẬN (không có tên môn, phòng…) → chia sẻ không lộ chi tiết riêng tư.
 *  s = ngày bắt đầu, b = [[ngày thứ mấy kể từ s, phút bắt đầu, phút kết thúc], ...]
 */
@Serializable
data class SharedBusy(
    val v: Int = 1,
    val n: String,
    val s: String,
    val d: Int = 14,
    val b: List<List<Int>> = emptyList()
) {
    val startDate: LocalDate get() = LocalDate.parse(s)
    fun covers(date: LocalDate) = !date.isBefore(startDate) && date.isBefore(startDate.plusDays(d.toLong()))
    fun busyOn(date: LocalDate): List<Span> {
        val off = (date.toEpochDay() - startDate.toEpochDay()).toInt()
        return b.filter { it.size == 3 && it[0] == off }.map { Span(it[1], it[2]) }
    }
}

@Serializable
data class GroupState(
    val myName: String = "",
    val members: List<SharedBusy> = emptyList(),
    val windowStart: Int = 7 * 60,
    val windowEnd: Int = 22 * 60,
    val minLen: Int = 60
)

data class CommonSlot(val date: LocalDate, val span: Span, val people: Int)

object GroupCode {
    private const val PREFIX = "UNIPLAN1:"
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(data: SharedBusy): String {
        val raw = json.encodeToString(SharedBusy.serializer(), data).toByteArray(Charsets.UTF_8)
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(raw) }
        return PREFIX + Base64.encodeToString(bos.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    fun decode(code: String): SharedBusy? = runCatching {
        val c = code.trim().substringAfter(PREFIX, "")
        if (c.isEmpty()) return null
        val bytes = Base64.decode(c, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val text = GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().toString(Charsets.UTF_8) }
        json.decodeFromString(SharedBusy.serializer(), text).takeIf { it.n.isNotBlank() }
    }.getOrNull()
}

/** Thuật toán tìm giờ rảnh chung: hợp tất cả khoảng bận của mọi người rồi lấy phần bù trong khung giờ. */
object CommonFreeTime {
    fun find(
        people: List<SharedBusy>,
        from: LocalDate,
        days: Int,
        window: Span,
        minLen: Int
    ): List<CommonSlot> {
        val out = mutableListOf<CommonSlot>()
        for (i in 0 until days) {
            val date = from.plusDays(i.toLong())
            val present = people.filter { it.covers(date) }
            if (present.size < people.size || present.isEmpty()) continue  // có người chưa chia sẻ ngày này
            val busy = FreeTimeMath.merge(present.flatMap { it.busyOn(date) })
            FreeTimeMath.free(busy, window, minLen).forEach { out += CommonSlot(date, it, present.size) }
        }
        return out
    }
}

@Singleton
class GroupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val busyTime: BusyTimeProvider
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file get() = File(context.filesDir, "study_group.json")

    suspend fun load(): GroupState = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString(GroupState.serializer(), file.readText()) }.getOrNull() ?: GroupState()
    }

    suspend fun save(s: GroupState) = withContext(Dispatchers.IO) {
        file.writeText(json.encodeToString(GroupState.serializer(), s))
    }

    /** Lịch bận 14 ngày tới của chính mình (tiết học, khối, lịch thi). */
    suspend fun mine(name: String, days: Int = 14): SharedBusy {
        val from = LocalDate.now()
        val busy = busyTime.busy(from, from.plusDays((days - 1).toLong()))
        val list = busy.flatMap { (date, spans) ->
            val off = (date.toEpochDay() - from.toEpochDay()).toInt()
            spans.map { listOf(off, it.start, it.end) }
        }.sortedWith(compareBy({ it[0] }, { it[1] }))
        return SharedBusy(n = name.ifBlank { "Bạn" }, s = from.toString(), d = days, b = list)
    }
}
