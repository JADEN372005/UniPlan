package com.uniplan.app.ui.achievements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.AchievementEntity
import com.uniplan.app.data.repository.AchievementRepository
import com.uniplan.app.domain.model.AchievementType
import com.uniplan.app.domain.usecase.AchievementChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AchievementUiState(
    val unlocked: List<AchievementEntity> = emptyList(),
    val allTypes: List<AchievementType> = AchievementType.entries,
    val newlyUnlocked: List<AchievementType> = emptyList()
)

@HiltViewModel
class AchievementViewModel @Inject constructor(
    private val achievementRepository: AchievementRepository,
    private val achievementChecker: AchievementChecker
) : ViewModel() {

    private val _uiState = MutableStateFlow(AchievementUiState())
    val uiState: StateFlow<AchievementUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            achievementRepository.observeAll().collect { list ->
                _uiState.value = _uiState.value.copy(unlocked = list)
            }
        }
        checkAchievements()
    }

    fun checkAchievements() {
        viewModelScope.launch {
            val newlyUnlocked = achievementChecker.checkAll()
            _uiState.value = _uiState.value.copy(newlyUnlocked = newlyUnlocked)
        }
    }

    fun markSeen() {
        viewModelScope.launch { achievementRepository.markAllSeen() }
    }
}
