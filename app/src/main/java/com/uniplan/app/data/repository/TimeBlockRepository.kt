package com.uniplan.app.data.repository

import androidx.room.withTransaction
import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.domain.usecase.TimeBlockExpander
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimeBlockRepository @Inject constructor(
    private val db: AppDatabase
) {
    /**
     * Khối thời gian diễn ra trong [from, to], ĐÃ nhân bản khối lặp lại thành từng ngày.
     * Mỗi bản sao giữ nguyên id của khối gốc (mở ra là sửa cả chuỗi), chỉ khác `date`.
     */
    fun observeBlocksBetween(from: String, to: String): Flow<List<TimeBlockEntity>> =
        db.timeBlockDao().observeActiveBetween(from, to).map { expand(it, from, to) }

    suspend fun getBlocksBetween(from: String, to: String): List<TimeBlockEntity> =
        expand(db.timeBlockDao().getActiveBetween(from, to), from, to)

    private fun expand(blocks: List<TimeBlockEntity>, from: String, to: String): List<TimeBlockEntity> =
        TimeBlockExpander.expand(blocks, LocalDate.parse(from), LocalDate.parse(to))
            .map { it.block.copy(date = it.date.toString()) }

    suspend fun getBlockById(id: Long): TimeBlockEntity? = db.timeBlockDao().getById(id)

    suspend fun saveBlock(tb: TimeBlockEntity): Long = db.withTransaction {
        if (tb.id == 0L) {
            db.timeBlockDao().insert(tb)
        } else {
            db.timeBlockDao().update(tb)
            tb.id
        }
    }

    suspend fun deleteBlock(tb: TimeBlockEntity) = db.withTransaction {
        db.timeBlockDao().delete(tb)
    }
}
