package com.uniplan.app.ui.mood

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.MoodEntryEntity
import com.uniplan.app.data.repository.MoodRepository
import com.uniplan.app.domain.model.MoodLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MoodHistoryUiState(
    val entries: List<MoodEntryEntity> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class MoodHistoryViewModel @Inject constructor(
    private val moodRepository: MoodRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MoodHistoryUiState())
    val uiState: StateFlow<MoodHistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            moodRepository.observeAll().collect { entries ->
                _uiState.value = MoodHistoryUiState(entries = entries, isLoading = false)
            }
        }
    }

    fun saveMood(mood: MoodLevel, note: String?) {
        viewModelScope.launch {
            moodRepository.saveMood(mood, note)
        }
    }
}
