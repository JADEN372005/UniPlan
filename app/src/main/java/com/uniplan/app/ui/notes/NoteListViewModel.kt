package com.uniplan.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.NoteEntity
import com.uniplan.app.data.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NoteListUiState(
    val notes: List<NoteEntity> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<NoteEntity>? = null,
    val isLoading: Boolean = true
)

@HiltViewModel
class NoteListViewModel @Inject constructor(
    private val noteRepository: NoteRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteListUiState())
    val uiState: StateFlow<NoteListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            noteRepository.observeAll().collect { notes ->
                _uiState.value = _uiState.value.copy(notes = notes, isLoading = false)
            }
        }
    }

    fun search(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        if (query.isBlank()) {
            _uiState.value = _uiState.value.copy(searchResults = null)
            return
        }
        viewModelScope.launch {
            val results = noteRepository.search(query)
            _uiState.value = _uiState.value.copy(searchResults = results)
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { noteRepository.delete(note) }
    }
}
