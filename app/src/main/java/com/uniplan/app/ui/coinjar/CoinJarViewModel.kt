package com.uniplan.app.ui.coinjar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.CoinEntity
import com.uniplan.app.data.repository.CoinJarRepository
import com.uniplan.app.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class CoinJarUiState(
    val currentMonthKey: String = "",
    val coins: List<CoinEntity> = emptyList(),
    val goal: Int = 30,
    val selectedCoin: CoinEntity? = null,
    val canGoNext: Boolean = false
)

@HiltViewModel
class CoinJarViewModel @Inject constructor(
    private val repository: CoinJarRepository,
    private val dateTimeProvider: DateTimeProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(CoinJarUiState())
    val uiState: StateFlow<CoinJarUiState> = _uiState.asStateFlow()

    private val monthFormat = DateTimeFormatter.ofPattern("yyyy-MM")
    private val thisMonth: YearMonth = YearMonth.from(dateTimeProvider.now())

    private var loadJob: Job? = null
    private var seenJob: Job? = null

    init {
        loadMonth(thisMonth.format(monthFormat))
    }

    fun loadMonth(monthKey: String) {
        loadJob?.cancel()
        seenJob?.cancel()
        val ym = runCatching { YearMonth.parse(monthKey, monthFormat) }.getOrDefault(thisMonth)
        loadJob = viewModelScope.launch {
            val jarMonth = repository.getJarMonth(monthKey)
            _uiState.value = _uiState.value.copy(
                currentMonthKey = monthKey,
                goal = jarMonth.goal,
                coins = emptyList(),
                selectedCoin = null,
                canGoNext = ym.isBefore(thisMonth)
            )
            repository.observeCoinsByMonth(monthKey).collect { list ->
                _uiState.value = _uiState.value.copy(coins = list)
            }
        }
        // Cho các ngôi sao mới nhấp nháy một lúc rồi mới đánh dấu "đã xem"
        seenJob = viewModelScope.launch {
            delay(4000L)
            repository.markCoinsSeen(monthKey)
        }
    }

    private fun currentYm(): YearMonth =
        runCatching { YearMonth.parse(_uiState.value.currentMonthKey, monthFormat) }.getOrDefault(thisMonth)

    fun previousMonth() {
        loadMonth(currentYm().minusMonths(1).format(monthFormat))
    }

    fun nextMonth() {
        val next = currentYm().plusMonths(1)
        if (!next.isAfter(thisMonth)) loadMonth(next.format(monthFormat))
    }

    fun updateGoal(newGoal: Int) {
        viewModelScope.launch {
            val month = _uiState.value.currentMonthKey
            val g = newGoal.coerceIn(1, 200)
            repository.updateGoal(month, g)
            _uiState.value = _uiState.value.copy(goal = g)
        }
    }

    fun selectCoin(coin: CoinEntity?) {
        _uiState.value = _uiState.value.copy(selectedCoin = coin)
    }
}
