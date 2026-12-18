package com.uniplan.app.ui.slink

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.slink.SlinkAcademicRepository
import com.uniplan.app.data.slink.SlinkAuth
import com.uniplan.app.data.slink.SlinkException
import com.uniplan.app.data.slink.SlinkExam
import com.uniplan.app.data.slink.SlinkImportResult
import com.uniplan.app.data.slink.SlinkRepository
import com.uniplan.app.data.slink.SlinkSyncPlan
import com.uniplan.app.data.slink.SlinkTerm
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SlinkStep {
    /** Đang hiện WebView để người dùng đăng nhập S-Link. */
    data object Login : SlinkStep
    data class Loading(val message: String) : SlinkStep
    data class Preview(
        val terms: List<SlinkTerm>,
        val plan: SlinkSyncPlan,
        val includeExams: Boolean = true
    ) : SlinkStep
    data class Importing(val plan: SlinkSyncPlan) : SlinkStep
    data class Done(val result: SlinkImportResult) : SlinkStep
    data class Error(val message: String, val needLogin: Boolean) : SlinkStep
}

@HiltViewModel
class SlinkSyncViewModel @Inject constructor(
    private val repo: SlinkRepository,
    private val auth: SlinkAuth,
    private val academic: SlinkAcademicRepository
) : ViewModel() {

    private val _step = MutableStateFlow<SlinkStep>(SlinkStep.Login)
    val step: StateFlow<SlinkStep> = _step.asStateFlow()

    /** Token OIDC chỉ giữ trong bộ nhớ của ViewModel. */
    private var token: String? = null
    private var exams: List<SlinkExam> = emptyList()

    fun onToken(t: String, refresh: String?) {
        if (_step.value !is SlinkStep.Login) return
        token = t
        // Lưu phiên (refresh token mã hoá bằng Keystore) để trợ lý học vụ đồng bộ ngầm
        auth.save(t, refresh)
        viewModelScope.launch { runCatching { academic.sync() } }
        load()
    }

    fun backToLogin() {
        token = null
        _step.value = SlinkStep.Login
    }

    fun retry() {
        if (token == null) backToLogin() else load()
    }

    private fun load() {
        val t = token ?: return
        viewModelScope.launch {
            try {
                _step.value = SlinkStep.Loading("Đang lấy thời khoá biểu từ S-Link…")
                val terms = repo.fetchTerms(t)
                if (terms.isEmpty()) {
                    _step.value = SlinkStep.Error("S-Link chưa có buổi học nào trong khoảng thời gian gần đây.", needLogin = false)
                    return@launch
                }
                val term = repo.defaultTerm(terms) ?: terms.last()
                _step.value = SlinkStep.Loading("Đang lấy lịch thi…")
                exams = runCatching {
                    repo.fetchExams(t, term.lessons.first().date, term.lessons.last().date.plusMonths(3))
                }.getOrDefault(emptyList())
                _step.value = SlinkStep.Loading("Đang so khớp với lịch trong UniPlan…")
                _step.value = SlinkStep.Preview(terms, repo.buildPlan(term, exams))
            } catch (e: SlinkException) {
                _step.value = SlinkStep.Error(e.message ?: "Lỗi S-Link", e.needLogin)
            } catch (e: Exception) {
                _step.value = SlinkStep.Error("Không đọc được dữ liệu S-Link: ${e.message}", needLogin = false)
            }
        }
    }

    fun selectTerm(term: SlinkTerm) {
        val cur = _step.value as? SlinkStep.Preview ?: return
        if (cur.plan.term.code == term.code) return
        val t = token ?: return
        viewModelScope.launch {
            _step.value = SlinkStep.Loading("Đang chuẩn bị ${term.label}…")
            exams = runCatching {
                repo.fetchExams(t, term.lessons.first().date, term.lessons.last().date.plusMonths(3))
            }.getOrDefault(emptyList())
            _step.value = cur.copy(plan = repo.buildPlan(term, exams))
        }
    }

    fun setIncludeExams(v: Boolean) {
        val cur = _step.value as? SlinkStep.Preview ?: return
        _step.value = cur.copy(includeExams = v)
    }

    fun import() {
        val cur = _step.value as? SlinkStep.Preview ?: return
        viewModelScope.launch {
            _step.value = SlinkStep.Importing(cur.plan)
            try {
                _step.value = SlinkStep.Done(repo.apply(cur.plan, cur.includeExams))
            } catch (e: Exception) {
                _step.value = SlinkStep.Error("Lưu lịch thất bại: ${e.message}", needLogin = false)
            }
        }
    }
}
