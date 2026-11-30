package com.uniplan.app.data.repository

import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.data.local.db.NoteEntity
import com.uniplan.app.util.DateTimeProvider
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepository @Inject constructor(
    private val db: AppDatabase,
    private val dateTimeProvider: DateTimeProvider
) {
    fun observeAll(): Flow<List<NoteEntity>> = db.noteDao().observeAll()

    fun observeBySubject(subjectId: Long): Flow<List<NoteEntity>> =
        db.noteDao().observeBySubject(subjectId)

    suspend fun getById(id: Long): NoteEntity? = db.noteDao().getById(id)

    suspend fun search(query: String): List<NoteEntity> = db.noteDao().search(query)

    suspend fun save(note: NoteEntity): Long {
        val nowMs = dateTimeProvider.nowMillis()
        return if (note.id == 0L) {
            db.noteDao().insert(note.copy(createdAt = nowMs, updatedAt = nowMs))
        } else {
            db.noteDao().update(note.copy(updatedAt = nowMs))
            note.id
        }
    }

    suspend fun delete(note: NoteEntity) = db.noteDao().delete(note)
}
