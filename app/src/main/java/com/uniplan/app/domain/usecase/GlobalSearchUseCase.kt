package com.uniplan.app.domain.usecase

import com.uniplan.app.data.local.db.NoteEntity
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.local.db.ExamEntity
import com.uniplan.app.data.repository.NoteRepository
import com.uniplan.app.data.repository.TaskRepository
import com.uniplan.app.data.repository.SubjectRepository
import com.uniplan.app.data.repository.ExamRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

sealed class SearchResult {
    data class TaskResult(val task: TaskEntity) : SearchResult()
    data class NoteResult(val note: NoteEntity) : SearchResult()
    data class SubjectResult(val subject: SubjectEntity) : SearchResult()
    data class ExamResult(val exam: ExamEntity) : SearchResult()
}

@Singleton
class GlobalSearchUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val noteRepository: NoteRepository,
    private val subjectRepository: SubjectRepository,
    private val examRepository: ExamRepository
) {
    suspend fun search(query: String): List<SearchResult> {
        if (query.isBlank()) return emptyList()

        val results = mutableListOf<SearchResult>()
        val lowerQuery = query.lowercase()

        // Search tasks
        val allTasks = taskRepository.allTasksFlow.first()
        allTasks.filter { it.title.lowercase().contains(lowerQuery) || it.description?.lowercase()?.contains(lowerQuery) == true }
            .take(5)
            .forEach { results.add(SearchResult.TaskResult(it)) }

        // Search notes
        val notes = noteRepository.search(query)
        notes.take(5).forEach { results.add(SearchResult.NoteResult(it)) }

        // Search subjects (need current semester)
        val subjects = subjectRepository.getCurrentSubjects()
        subjects.filter { it.name.lowercase().contains(lowerQuery) || it.code?.lowercase()?.contains(lowerQuery) == true }
            .take(3)
            .forEach { results.add(SearchResult.SubjectResult(it)) }

        return results
    }
}
