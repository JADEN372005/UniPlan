package com.uniplan.app.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.data.repository.TimeBlockRepository
import com.uniplan.app.domain.model.BlockCategory
import com.uniplan.app.domain.model.ReminderOwner
import com.uniplan.app.domain.model.RepeatRule
import com.uniplan.app.notification.ReminderScheduler
import com.uniplan.app.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class TimeBlockFormUiState(
    val blockId: Long = 0L,
    val title: String = "",
    val date: LocalDate = LocalDate.now(),
    val startTime: LocalTime = LocalTime.of(8, 0),
    val endTime: LocalTime = LocalTime.of(9, 0),
    val category: BlockCategory = BlockCategory.STUDY,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    /** null = lặp không giới hạn */
    val repeatUntil: LocalDate? = null,
    val isSaved: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class TimeBlockFormViewModel @Inject constructor(
    private val repository: TimeBlockRepository,
    private val dateTimeProvider: DateTimeProvider,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimeBlockFormUiState(date = dateTimeProvider.today()))
    val uiState: StateFlow<TimeBlockFormUiState> = _uiState.asStateFlow()

    fun load(blockId: Long) {
        viewModelScope.launch {
            if (blockId != 0L) {
                val b = repository.getBlockById(blockId)
                if (b != null) {
                    _uiState.value = _uiState.value.copy(
                        blockId = b.id,
                        title = b.title,
                        date = LocalDate.parse(b.date),
                        startTime = LocalTime.parse(b.startTime),
                        endTime = LocalTime.parse(b.endTime),
                        category = b.category,
                        repeatRule = b.repeatRule,
                        repeatUntil = b.repeatUntil?.let { LocalDate.parse(it) }
                    )
                }
            }
        }
    }

    fun updateRepeat(rule: RepeatRule) {
        val s = _uiState.value
        // Mặc định lặp 15 tuần (khoảng một học kỳ) cho tiện; người dùng có thể bỏ giới hạn
        val until = if (rule == RepeatRule.NONE) null else s.repeatUntil ?: s.date.plusWeeks(15)
        _uiState.value = s.copy(repeatRule = rule, repeatUntil = until, error = null)
    }

    fun updateRepeatUntil(d: LocalDate?) { _uiState.value = _uiState.value.copy(repeatUntil = d, error = null) }

    fun delete() {
        viewModelScope.launch {
            val id = _uiState.value.blockId
            if (id == 0L) return@launch
            val block = repository.getBlockById(id) ?: return@launch
            reminderScheduler.cancelAlarmsOf(ReminderOwner.BLOCK, id)
            repository.deleteBlock(block)
            _uiState.value = _uiState.value.copy(isSaved = true)
        }
    }

    fun updateTitle(t: String) { _uiState.value = _uiState.value.copy(title = t) }
    fun updateCategory(c: BlockCategory) { _uiState.value = _uiState.value.copy(category = c) }
    fun updateDate(d: LocalDate) { _uiState.value = _uiState.value.copy(date = d) }
    fun updateStartTime(t: LocalTime) {
        val s = _uiState.value
        // Dời giờ kết thúc theo, giữ nguyên thời lượng
        val dur = java.time.Duration.between(s.startTime, s.endTime)
        val newEnd = if (!dur.isNegative && !dur.isZero && t.plus(dur).isAfter(t)) t.plus(dur) else s.endTime
        _uiState.value = s.copy(startTime = t, endTime = newEnd, error = null)
    }
    fun updateEndTime(t: LocalTime) { _uiState.value = _uiState.value.copy(endTime = t, error = null) }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.title.isBlank()) {
                _uiState.value = state.copy(error = "Vui lòng nhập tên khối thời gian")
                return@launch
            }
            if (!state.endTime.isAfter(state.startTime)) {
                _uiState.value = state.copy(error = "Giờ kết thúc phải sau giờ bắt đầu")
                return@launch
            }
            if (state.repeatUntil != null && state.repeatUntil.isBefore(state.date)) {
                _uiState.value = state.copy(error = "Ngày kết thúc lặp phải sau ngày bắt đầu")
                return@launch
            }

            val color = when (state.category) {
                BlockCategory.STUDY -> 0xFF1E88E5.toInt()
                BlockCategory.WORK -> 0xFF43A047.toInt()
                BlockCategory.REST -> 0xFFFB8C00.toInt()
                BlockCategory.EXERCISE -> 0xFFE53935.toInt()
                BlockCategory.OTHER -> 0xFF8E24AA.toInt()
            }

            val block = TimeBlockEntity(
                id = state.blockId,
                title = state.title.trim(),
                date = state.date.toString(),
                startTime = state.startTime.toString(),
                endTime = state.endTime.toString(),
                category = state.category,
                color = color,
                repeatRule = state.repeatRule,
                repeatUntil = state.repeatUntil?.takeIf { state.repeatRule != RepeatRule.NONE }?.toString()
            )

            val id = repository.saveBlock(block)
            reminderScheduler.rescheduleOwner(ReminderOwner.BLOCK, id)
            _uiState.value = _uiState.value.copy(isSaved = true)
        }
    }
}
