package com.uniplan.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.plan.ExamCandidate
import com.uniplan.app.data.plan.StudyPlanState
import com.uniplan.app.data.plan.StudyPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudyPlanUi(
    val plan: StudyPlanState = StudyPlanState(),
    val candidates: List<ExamCandidate> = emptyList(),
    /** examId → số phút muốn ôn (chỉ các kỳ thi đang được chọn). */
    val selection: Map<Long, Int> = emptyMap(),
    val dailyCapMin: Int = 150,
    val editing: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class StudyPlanViewModel @Inject constructor(
    private val planner: StudyPlanner
) : ViewModel() {

    private val _ui = MutableStateFlow(StudyPlanUi())
    val ui: StateFlow<StudyPlanUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            planner.load()
            // Mở màn hình cũng là lúc kiểm tra buổi ôn đã qua
            planner.selfHeal()?.let { msg -> _ui.update { it.copy(message = msg) } }
            reloadCandidates()
            planner.state.collect { s -> _ui.update { it.copy(plan = s, dailyCapMin = s.dailyCapMin) } }
        }
    }

    private suspend fun reloadCandidates() {
        val c = planner.candidates()
        val plan = planner.state.value
        _ui.update { u ->
            u.copy(
                candidates = c,
                selection = c.filter { it.inPlan }.associate { cand ->
                    cand.examId to (plan.items.firstOrNull { it.examId == cand.examId }?.targetMin ?: cand.suggestedMin)
                },
                editing = plan.items.isEmpty() && c.isNotEmpty()
            )
        }
    }

    fun startEditing() {
        _ui.update { u ->
            u.copy(editing = true, selection = u.selection.ifEmpty { u.candidates.associate { it.examId to it.suggestedMin } })
        }
    }

    fun cancelEditing() {
        _ui.update { it.copy(editing = false) }
    }

    fun toggle(c: ExamCandidate) = _ui.update { u ->
        u.copy(selection = if (c.examId in u.selection) u.selection - c.examId else u.selection + (c.examId to c.suggestedMin))
    }

    fun adjust(examId: Long, deltaMin: Int) = _ui.update { u ->
        val cur = u.selection[examId] ?: return@update u
        u.copy(selection = u.selection + (examId to (cur + deltaMin).coerceIn(60, 1800)))
    }

    fun setDailyCap(min: Int) = _ui.update { it.copy(dailyCapMin = min) }

    fun createPlan() {
        val u = _ui.value
        val chosen = u.candidates.filter { it.examId in u.selection }.map { it to (u.selection[it.examId] ?: it.suggestedMin) }
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            // Bỏ các kỳ thi bị bỏ chọn
            u.plan.items.filter { it.examId !in u.selection }.forEach { planner.removeExam(it.examId) }
            val msg = planner.createPlan(chosen, u.dailyCapMin)
            reloadCandidates()
            _ui.update { it.copy(busy = false, editing = false, message = msg) }
        }
    }

    fun replan() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            val msg = planner.replanAll()
            _ui.update { it.copy(busy = false, message = msg) }
        }
    }

    fun markDone(examId: Long, blockId: Long) {
        viewModelScope.launch { planner.markDone(examId, blockId) }
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }
}
