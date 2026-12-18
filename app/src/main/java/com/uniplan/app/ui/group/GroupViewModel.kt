package com.uniplan.app.ui.group

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.group.CommonFreeTime
import com.uniplan.app.data.group.CommonSlot
import com.uniplan.app.data.group.GroupCode
import com.uniplan.app.data.group.GroupRepository
import com.uniplan.app.data.group.GroupState
import com.uniplan.app.data.group.SharedBusy
import com.uniplan.app.data.local.db.TimeBlockEntity
import com.uniplan.app.data.plan.Span
import com.uniplan.app.data.plan.hhmm
import com.uniplan.app.data.repository.TimeBlockRepository
import com.uniplan.app.data.slink.SlinkAuth
import com.uniplan.app.domain.model.BlockCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class GroupUi(
    val state: GroupState = GroupState(),
    val me: SharedBusy? = null,
    val myCode: String = "",
    val slots: List<CommonSlot> = emptyList(),
    val message: String? = null
)

@HiltViewModel
class GroupViewModel @Inject constructor(
    private val repo: GroupRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val slinkAuth: SlinkAuth
) : ViewModel() {

    private val _ui = MutableStateFlow(GroupUi())
    val ui: StateFlow<GroupUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            var s = repo.load()
            if (s.myName.isBlank()) {
                // Lấy tên từ S-Link nếu đã liên kết (vd "Trịnh Quốc Toản" → "Toản")
                slinkAuth.studentName?.substringAfterLast(' ')?.let { s = s.copy(myName = it) }
            }
            _ui.update { it.copy(state = s) }
            refreshMine()
        }
    }

    private suspend fun refreshMine() {
        val me = repo.mine(_ui.value.state.myName)
        _ui.update { it.copy(me = me, myCode = GroupCode.encode(me)) }
        recompute()
    }

    private fun recompute() {
        val u = _ui.value
        val me = u.me ?: return
        val people = listOf(me) + u.state.members
        val slots = CommonFreeTime.find(
            people, LocalDate.now(), 14,
            Span(u.state.windowStart, u.state.windowEnd), u.state.minLen
        ).filter { s ->
            // Bỏ phần đã trôi qua của hôm nay
            s.date.isAfter(LocalDate.now()) || s.span.end > LocalTime.now().let { it.hour * 60 + it.minute } + 30
        }
        _ui.update { it.copy(slots = slots) }
    }

    private fun persist(s: GroupState) {
        _ui.update { it.copy(state = s) }
        viewModelScope.launch { repo.save(s) }
    }

    fun setName(name: String) {
        persist(_ui.value.state.copy(myName = name.take(30)))
    }

    fun commitName() {
        viewModelScope.launch { refreshMine() }
    }

    fun setMinLen(min: Int) {
        persist(_ui.value.state.copy(minLen = min)); recompute()
    }

    /** Thêm thành viên từ mã quét/dán. Trả về true nếu hợp lệ. */
    fun addCode(code: String): Boolean {
        val m = GroupCode.decode(code)
        if (m == null) {
            _ui.update { it.copy(message = "Mã không hợp lệ — hãy dùng mã \"UNIPLAN1:…\" từ app UniPlan") }
            return false
        }
        val s = _ui.value.state
        val members = s.members.filterNot { it.n.equals(m.n, ignoreCase = true) } + m
        persist(s.copy(members = members))
        recompute()
        _ui.update { it.copy(message = "Đã thêm lịch của ${m.n}") }
        return true
    }

    fun removeMember(m: SharedBusy) {
        val s = _ui.value.state
        persist(s.copy(members = s.members - m)); recompute()
    }

    fun createMeeting(slot: CommonSlot, durationMin: Int) {
        viewModelScope.launch {
            val len = minOf(durationMin, slot.span.length)
            timeBlockRepository.saveBlock(
                TimeBlockEntity(
                    title = "Họp nhóm",
                    date = slot.date.toString(),
                    startTime = slot.span.start.hhmm(),
                    endTime = (slot.span.start + len).hhmm(),
                    category = BlockCategory.WORK,
                    color = 0xFF26A69A.toInt(),
                    icon = "group"
                )
            )
            _ui.update { it.copy(message = "Đã thêm \"Họp nhóm\" vào lịch của bạn") }
            refreshMine()
        }
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }
}
