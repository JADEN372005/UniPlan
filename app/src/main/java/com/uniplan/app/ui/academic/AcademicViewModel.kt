package com.uniplan.app.ui.academic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.slink.AcademicSnapshot
import com.uniplan.app.data.slink.SlinkAcademicRepository
import com.uniplan.app.data.slink.SlinkException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AcademicUiState(
    val linked: Boolean = false,
    val studentName: String? = null,
    val snapshot: AcademicSnapshot = AcademicSnapshot(),
    val syncing: Boolean = false,
    val error: String? = null,
    val needLogin: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class AcademicViewModel @Inject constructor(
    private val repo: SlinkAcademicRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AcademicUiState())
    val state: StateFlow<AcademicUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repo.load()
            repo.snapshot.collect { snap ->
                _state.update { it.copy(snapshot = snap, linked = repo.isLinked, studentName = repo.studentName) }
            }
        }
    }

    /** Gọi khi quay lại màn hình (có thể vừa đăng nhập xong). */
    fun refreshLinkState() {
        _state.update { it.copy(linked = repo.isLinked, studentName = repo.studentName) }
        if (repo.isLinked && _state.value.snapshot.lastSync == 0L) sync()
    }

    fun sync() {
        if (_state.value.syncing) return
        viewModelScope.launch {
            _state.update { it.copy(syncing = true, error = null, needLogin = false) }
            try {
                val out = repo.sync()
                _state.update {
                    it.copy(
                        syncing = false,
                        message = if (out.newChanges.isEmpty()) "Đã cập nhật — không có thay đổi mới"
                        else "Có ${out.newChanges.size} cập nhật mới"
                    )
                }
            } catch (e: SlinkException) {
                _state.update { it.copy(syncing = false, error = e.message, needLogin = e.needLogin, linked = repo.isLinked) }
            } catch (e: Exception) {
                _state.update { it.copy(syncing = false, error = "Lỗi đồng bộ: ${e.message}") }
            }
        }
    }

    fun unlink() {
        repo.unlink()
        _state.update { AcademicUiState() }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
