package com.uniplan.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.NoteEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.repository.NoteRepository
import com.uniplan.app.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NoteFormUiState(
    val title: String = "",
    val content: String = "",
    val subjectId: Long? = null,
    val sessionDate: String? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val isEditing: Boolean = false,
    val saved: Boolean = false
)

@HiltViewModel
class NoteFormViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val subjectRepository: SubjectRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteFormUiState())
    val uiState: StateFlow<NoteFormUiState> = _uiState.asStateFlow()

    private var editingNoteId: Long = 0L

    init {
        viewModelScope.launch {
            val subjects = subjectRepository.getCurrentSubjects()
            _uiState.value = _uiState.value.copy(subjects = subjects)
        }
    }

    fun loadNote(noteId: Long) {
        if (noteId == 0L) return
        editingNoteId = noteId
        viewModelScope.launch {
            val note = noteRepository.getById(noteId) ?: return@launch
            _uiState.value = _uiState.value.copy(
                title = note.title,
                content = note.content,
                subjectId = note.subjectId,
                sessionDate = note.sessionDate,
                isEditing = true
            )
        }
    }

    fun updateTitle(title: String) { _uiState.value = _uiState.value.copy(title = title) }
    fun updateContent(content: String) { _uiState.value = _uiState.value.copy(content = content) }
    fun updateSubjectId(id: Long?) { _uiState.value = _uiState.value.copy(subjectId = id) }

    fun save() {
        viewModelScope.launch {
            val s = _uiState.value
            if (s.title.isBlank()) return@launch
            val note = NoteEntity(
                id = editingNoteId,
                subjectId = s.subjectId,
                title = s.title.trim(),
                content = s.content,
                sessionDate = s.sessionDate,
                createdAt = 0L,
                updatedAt = 0L
            )
            noteRepository.save(note)
            _uiState.value = _uiState.value.copy(saved = true)
        }
    }
}
