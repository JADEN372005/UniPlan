package com.uniplan.app.ui.assistant

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.ai.AiAction
import com.uniplan.app.data.ai.AiKeyStore
import com.uniplan.app.data.ai.AiUndo
import com.uniplan.app.data.ai.AssistantRepository
import com.uniplan.app.data.ai.GeminiClient
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ActionState { PENDING, SAVING, ADDED, UNDONE, FAILED }

data class ActionUi(
    val action: AiAction,
    val state: ActionState = ActionState.PENDING,
    val undo: AiUndo? = null,
    val error: String? = null
)

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val actions: List<ActionUi> = emptyList(),
    val isError: Boolean = false,
    val viaVoice: Boolean = false,
    val quickReplies: List<String> = emptyList()
)

data class AssistantUiState(
    val hasKey: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    /** true: lệnh được thực hiện ngay (có Hoàn tác). false: hỏi trước khi thêm. */
    val autoApply: Boolean = true,
    /** Đọc to câu trả lời khi người dùng ra lệnh bằng giọng nói. */
    val speakReplies: Boolean = true,
    /** Câu trả lời mới cần đọc to (màn hình đọc xong sẽ xoá). */
    val pendingSpeech: String? = null
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val repository: AssistantRepository,
    private val keyStore: AiKeyStore,
    @ApplicationContext context: Context
) : ViewModel() {

    private val prefs = context.getSharedPreferences("uniplan_ai", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            hasKey = keyStore.hasKey(),
            autoApply = prefs.getBoolean("auto_apply", true),
            speakReplies = prefs.getBoolean("speak_replies", true)
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private var nextId = 1L

    val suggestions = listOf(
        "Hôm nay mình còn những gì phải làm?",
        "Thêm bài tập Giải tích hạn thứ 6 và báo cáo Android hạn chủ nhật",
        "Sắp xếp lịch ôn thi cho mình tối nay",
        "Mai mình học những môn gì, mấy giờ?",
        "Mình làm xong bài tập Giải tích rồi"
    )

    fun saveKey(key: String) {
        if (key.isBlank()) return
        keyStore.saveKey(key)
        _uiState.value = _uiState.value.copy(hasKey = true)
    }

    fun resetKey() {
        keyStore.clearKey()
        _uiState.value = _uiState.value.copy(hasKey = keyStore.hasKey())
    }

    fun clearChat() {
        _uiState.value = _uiState.value.copy(messages = emptyList())
    }

    fun setAutoApply(on: Boolean) {
        prefs.edit().putBoolean("auto_apply", on).apply()
        _uiState.value = _uiState.value.copy(autoApply = on)
    }

    fun setSpeakReplies(on: Boolean) {
        prefs.edit().putBoolean("speak_replies", on).apply()
        _uiState.value = _uiState.value.copy(speakReplies = on)
    }

    fun speechConsumed() {
        _uiState.value = _uiState.value.copy(pendingSpeech = null)
    }

    fun send(text: String, viaVoice: Boolean = false) {
        val msg = text.trim()
        if (msg.isEmpty() || _uiState.value.isThinking) return

        val history = _uiState.value.messages
            .filter { !it.isError }
            .map { GeminiClient.Turn(if (it.fromUser) "user" else "model", it.text) }

        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + ChatMessage(nextId++, fromUser = true, text = msg, viaVoice = viaVoice),
            isThinking = true
        )

        viewModelScope.launch {
            val result = runCatching { repository.chat(history, msg) }
            val id = nextId++
            val newMsg = result.fold(
                onSuccess = { r ->
                    ChatMessage(id, fromUser = false, text = r.text, actions = r.actions.map { ActionUi(it) }, quickReplies = r.quickReplies)
                },
                onFailure = { e -> ChatMessage(id, fromUser = false, text = e.message ?: "Có lỗi xảy ra, thử lại nhé.", isError = true) }
            )
            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + newMsg,
                isThinking = false,
                pendingSpeech = if (viaVoice && _uiState.value.speakReplies) newMsg.text else null
            )
            if (_uiState.value.autoApply && newMsg.actions.isNotEmpty()) {
                // Thực hiện TUẦN TỰ: vd thêm môn học xong mới thêm buổi học của môn đó
                newMsg.actions.indices.forEach { applyActionNow(id, it) }
            }
        }
    }

    /** Thực hiện (hoặc thực hiện lại) một lệnh. */
    fun applyAction(messageId: Long, index: Int) {
        viewModelScope.launch { applyActionNow(messageId, index) }
    }

    private suspend fun applyActionNow(messageId: Long, index: Int) {
        val item = findAction(messageId, index) ?: return
        if (item.state == ActionState.ADDED || item.state == ActionState.SAVING) return
        update(messageId, index) { it.copy(state = ActionState.SAVING, error = null) }
        val r = runCatching { repository.execute(item.action) }
        update(messageId, index) { a ->
            r.fold(
                onSuccess = { u -> a.copy(state = ActionState.ADDED, undo = u) },
                onFailure = { e -> a.copy(state = ActionState.FAILED, error = e.message) }
            )
        }
    }

    fun undoAction(messageId: Long, index: Int) {
        val item = findAction(messageId, index) ?: return
        val u = item.undo ?: return
        if (item.state != ActionState.ADDED) return
        update(messageId, index) { it.copy(state = ActionState.SAVING) }
        viewModelScope.launch {
            val ok = runCatching { repository.undo(u) }.isSuccess
            update(messageId, index) { a -> if (ok) a.copy(state = ActionState.UNDONE, undo = null) else a.copy(state = ActionState.ADDED) }
        }
    }

    fun applyAll(messageId: Long) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        viewModelScope.launch { msg.actions.indices.forEach { applyActionNow(messageId, it) } }
    }

    private fun findAction(messageId: Long, index: Int): ActionUi? =
        _uiState.value.messages.firstOrNull { it.id == messageId }?.actions?.getOrNull(index)

    private fun update(messageId: Long, index: Int, f: (ActionUi) -> ActionUi) {
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages.map { m ->
                if (m.id != messageId) m
                else m.copy(actions = m.actions.mapIndexed { i, a -> if (i == index) f(a) else a })
            }
        )
    }
}
