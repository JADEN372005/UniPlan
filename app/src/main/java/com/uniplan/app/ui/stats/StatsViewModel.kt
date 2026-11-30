package com.uniplan.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.MoodEntryEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.repository.*
import com.uniplan.app.domain.model.BlockCategory
import com.uniplan.app.domain.model.MoodLevel
import com.uniplan.app.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class SubjectFocusBar(
    val subjectName: String,
    val color: Int,
    val minutes: Int
)

data class CategorySlice(
    val category: BlockCategory,
    val count: Int
)

data class StatsUiState(
    val completedCount: Int = 0,
    val onTimeRatePercent: Int = 100,
    val totalFocusMinutes: Int = 0,
    val subjectFocusBars: List<SubjectFocusBar> = emptyList(),
    val categorySlices: List<CategorySlice> = emptyList(),
    val coinHeatmap: Map<LocalDate, Int> = emptyMap(),
    val moodTrend: List<MoodEntryEntity> = emptyList()
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val focusRepository: FocusRepository,
    private val subjectRepository: SubjectRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val coinJarRepository: CoinJarRepository,
    private val moodRepository: MoodRepository,
    private val dateTimeProvider: DateTimeProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        loadStats()
    }

    private fun loadStats() {
        val today = dateTimeProvider.today()
        val nowMs = dateTimeProvider.nowMillis()
        val weekStartMs = nowMs - 7 * 24 * 60 * 60 * 1000L
        val weekStartDate = today.minusDays(6).toString()
        val todayStr = today.toString()
        val monthKey = today.format(DateTimeFormatter.ofPattern("yyyy-MM"))

        viewModelScope.launch {
            val subjects = subjectRepository.getCurrentSubjects().associateBy { it.id }

            combine(
                taskRepository.countCompleted(weekStartMs, nowMs + 86400000L),
                focusRepository.observeTotalFocusTime(weekStartMs, nowMs + 86400000L),
                focusRepository.observeTotalBySubject(weekStartMs, nowMs + 86400000L),
                timeBlockRepository.observeBlocksBetween(weekStartDate, todayStr),
                coinJarRepository.observeCoinsByMonth(monthKey),
                moodRepository.observeBetween(today.minusDays(13).toString(), todayStr)
            ) { flows ->
                val completed = flows[0] as Int
                val focusSec = (flows[1] as Int?) ?: 0
                @Suppress("UNCHECKED_CAST")
                val bySubject = flows[2] as List<com.uniplan.app.data.local.db.SubjectTime>
                @Suppress("UNCHECKED_CAST")
                val blocks = flows[3] as List<com.uniplan.app.data.local.db.TimeBlockEntity>
                @Suppress("UNCHECKED_CAST")
                val coins = flows[4] as List<com.uniplan.app.data.local.db.CoinEntity>
                @Suppress("UNCHECKED_CAST")
                val moods = flows[5] as List<MoodEntryEntity>

                val bars = bySubject.map { st ->
                    val subj = st.subjectId?.let { subjects[it] }
                    SubjectFocusBar(
                        subjectName = subj?.name ?: "Chung",
                        color = subj?.color ?: 0xFFFF6F61.toInt(),
                        minutes = st.totalSec / 60
                    )
                }.sortedByDescending { it.minutes }

                val slices = blocks.groupBy { it.category }
                    .map { (cat, list) -> CategorySlice(cat, list.size) }

                val heatmap = coins.mapNotNull { c ->
                    try {
                        LocalDate.parse(c.earnedAt.substring(0, 10))
                    } catch (_: Exception) { null }
                }.groupingBy { it }.eachCount()

                StatsUiState(
                    completedCount = completed,
                    onTimeRatePercent = 100,
                    totalFocusMinutes = focusSec / 60,
                    subjectFocusBars = bars,
                    categorySlices = slices,
                    coinHeatmap = heatmap,
                    moodTrend = moods.sortedBy { it.date }
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }
}
