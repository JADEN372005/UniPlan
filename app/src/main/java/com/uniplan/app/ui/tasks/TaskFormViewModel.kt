package com.uniplan.app.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.SubtaskEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.data.repository.SemesterRepository
import com.uniplan.app.data.repository.SubjectRepository
import com.uniplan.app.data.repository.TaskRepository
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.domain.model.ReminderOwner
import com.uniplan.app.domain.model.TaskType
import com.uniplan.app.notification.ReminderScheduler
import com.uniplan.app.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class TaskFormUiState(
    val taskId: Long = 0L,
    val title: String = "",
    val description: String = "",
    val selectedSubjectId: Long? = null,
    val hasDueDate: Boolean = false,
    val dueAt: LocalDateTime = LocalDateTime.now().plusDays(1),
    val priority: Priority = Priority.MEDIUM,
    val taskType: TaskType = TaskType.ASSIGNMENT,
    val subtasks: List<SubtaskEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val isSaved: Boolean = false,
    val error: String? = null,
    val isBreakingDown: Boolean = false,
    val aiMessage: String? = null
)

@HiltViewModel
class TaskFormViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val subjectRepository: SubjectRepository,
    private val semesterRepository: SemesterRepository,
    private val reminderScheduler: ReminderScheduler,
    private val dateTimeProvider: DateTimeProvider,
    private val assistantRepository: com.uniplan.app.data.ai.AssistantRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskFormUiState())
    val uiState: StateFlow<TaskFormUiState> = _uiState.asStateFlow()

    fun load(taskId: Long) {
        viewModelScope.launch {
            val sem = semesterRepository.getCurrentSemester()
            val subjects = if (sem != null) subjectRepository.getSubjects(sem.id) else emptyList()

            if (taskId != 0L) {
                val t = taskRepository.getTaskById(taskId)
                if (t != null) {
                    val subtasks = taskRepository.getSubtasks(taskId)
                    val due = t.dueAt?.let { LocalDateTime.parse(it) } ?: dateTimeProvider.now().plusDays(1)
                    _uiState.value = _uiState.value.copy(
                        taskId = t.id,
                        title = t.title,
                        description = t.description ?: "",
                        selectedSubjectId = t.subjectId,
                        hasDueDate = t.dueAt != null,
                        dueAt = due,
                        priority = t.priority,
                        taskType = t.taskType,
                        subtasks = subtasks,
                        subjects = subjects
                    )
                    return@launch
                }
            }

            _uiState.value = _uiState.value.copy(subjects = subjects)
        }
    }

    fun updateTitle(t: String) { _uiState.value = _uiState.value.copy(title = t) }
    fun updateDescription(d: String) { _uiState.value = _uiState.value.copy(description = d) }
    fun updateSubject(id: Long?) { _uiState.value = _uiState.value.copy(selectedSubjectId = id) }
    fun updateHasDueDate(b: Boolean) { _uiState.value = _uiState.value.copy(hasDueDate = b) }
    fun updateDueAt(dt: LocalDateTime) { _uiState.value = _uiState.value.copy(dueAt = dt) }
    fun updatePriority(p: Priority) { _uiState.value = _uiState.value.copy(priority = p) }
    fun updateTaskType(t: TaskType) { _uiState.value = _uiState.value.copy(taskType = t) }

    fun addSubtask(title: String) {
        if (title.isBlank()) return
        val current = _uiState.value.subtasks.toMutableList()
        current.add(SubtaskEntity(taskId = _uiState.value.taskId, title = title.trim(), position = current.size))
        _uiState.value = _uiState.value.copy(subtasks = current)
    }

    /** Nhờ Gemini chia nhiệm vụ thành các bước nhỏ, thêm vào danh sách việc con. */
    fun breakDownWithAi() {
        val s = _uiState.value
        if (s.title.isBlank()) {
            _uiState.value = s.copy(aiMessage = "Nhập tên việc trước để trợ lý chia nhỏ.")
            return
        }
        if (s.isBreakingDown) return
        _uiState.value = s.copy(isBreakingDown = true, aiMessage = null)
        viewModelScope.launch {
            val result = runCatching {
                assistantRepository.breakDownTask(
                    title = s.title.trim(),
                    description = s.description.ifBlank { null },
                    dueAt = if (s.hasDueDate) s.dueAt else null
                )
            }
            val cur = _uiState.value
            _uiState.value = result.fold(
                onSuccess = { steps ->
                    val list = cur.subtasks.toMutableList()
                    steps.forEach { st ->
                        list.add(SubtaskEntity(taskId = cur.taskId, title = "${st.title} (~${st.minutes}p)", position = list.size))
                    }
                    cur.copy(
                        subtasks = list,
                        isBreakingDown = false,
                        aiMessage = if (steps.isEmpty()) "Trợ lý chưa chia được, thử ghi rõ tên việc hơn." else "Đã thêm ${steps.size} bước do trợ lý gợi ý."
                    )
                },
                onFailure = { e -> cur.copy(isBreakingDown = false, aiMessage = e.message ?: "Không gọi được trợ lý.") }
            )
        }
    }

    fun removeSubtask(index: Int) {
        val current = _uiState.value.subtasks.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _uiState.value = _uiState.value.copy(subtasks = current)
        }
    }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.title.isBlank()) {
                _uiState.value = state.copy(error = "Vui lòng nhập tiêu đề nhiệm vụ")
                return@launch
            }

            val dueStr = if (state.hasDueDate) state.dueAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")) else null
            val nowMs = dateTimeProvider.nowMillis()

            // Khi sửa: giữ nguyên trạng thái, ngày tạo, ngày hoàn thành… của nhiệm vụ cũ
            val existing = if (state.taskId != 0L) taskRepository.getTaskById(state.taskId) else null
            val task = existing?.copy(
                subjectId = state.selectedSubjectId,
                title = state.title.trim(),
                description = state.description.ifBlank { null },
                dueAt = dueStr,
                priority = state.priority,
                taskType = state.taskType,
                updatedAt = nowMs
            ) ?: TaskEntity(
                id = state.taskId,
                subjectId = state.selectedSubjectId,
                title = state.title.trim(),
                description = state.description.ifBlank { null },
                dueAt = dueStr,
                priority = state.priority,
                taskType = state.taskType,
                createdAt = nowMs,
                updatedAt = nowMs
            )

            val newId = taskRepository.saveTask(task, state.subtasks)
            reminderScheduler.rescheduleOwner(ReminderOwner.TASK, newId)
            _uiState.value = _uiState.value.copy(isSaved = true)
        }
    }

    fun delete() {
        viewModelScope.launch {
            val id = _uiState.value.taskId
            if (id == 0L) return@launch
            reminderScheduler.cancelAlarmsOf(ReminderOwner.TASK, id)
            taskRepository.deleteTask(id)
            _uiState.value = _uiState.value.copy(isSaved = true)
        }
    }
}
