package com.uniplan.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.*
import com.uniplan.app.data.repository.*
import com.uniplan.app.domain.model.*
import com.uniplan.app.domain.usecase.AchievementChecker
import com.uniplan.app.domain.usecase.NextClassState
import com.uniplan.app.domain.usecase.NextClassUseCase
import com.uniplan.app.util.DateTimeProvider
import com.uniplan.app.util.WeekCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import androidx.compose.ui.graphics.vector.ImageVector
import com.uniplan.app.ui.components.AppIcons

/** Loại mục trên timeline trong ngày. */
enum class AgendaKind { CLASS, BLOCK, EXAM, TASK }

/** Một mục hiển thị trên timeline dọc kiểu Tiimo. */
data class DayAgendaItem(
    val key: String,
    val kind: AgendaKind,
    val id: Long,
    val title: String,
    val subtitle: String?,
    val icon: ImageVector,
    val colorArgb: Int?,          // màu gốc (môn học / khối thời gian), null = dùng màu mặc định theo loại
    val start: LocalTime,
    val end: LocalTime?,          // null = mốc (deadline)
    val isDone: Boolean = false,
    val isCanceled: Boolean = false
)

data class TodayUiState(
    val currentSemester: SemesterEntity? = null,
    val weekLabel: String = "",
    val todayDate: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val now: LocalDateTime = LocalDateTime.now(),
    val nextClassState: NextClassState = NextClassState.NoUpcoming,
    val todayOccurrences: List<Occurrence> = emptyList(),
    val agenda: List<DayAgendaItem> = emptyList(),
    val upcomingTasks: List<TaskEntity> = emptyList(),
    val upcomingExams: List<ExamEntity> = emptyList(),
    val coinCount: Int = 0,
    val selectedMood: MoodLevel? = null,
    val showBurnoutWarning: Boolean = false,
    val weeklyGoals: List<WeeklyGoalEntity> = emptyList(),
    val isLoading: Boolean = true
)

private data class ScheduleBundle(
    val occurrences: List<Occurrence>,
    val blocks: List<TimeBlockEntity>,
    val exams: List<ExamEntity>,
    val subjects: List<SubjectEntity>,
    val allTasks: List<TaskEntity>
)

private data class MetaBundle(
    val goals: List<WeeklyGoalEntity>,
    val moods: List<MoodEntryEntity>,
    val now: LocalDateTime
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val semesterRepository: SemesterRepository,
    private val scheduleRepository: ScheduleRepository,
    private val subjectRepository: SubjectRepository,
    private val taskRepository: TaskRepository,
    private val examRepository: ExamRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val coinJarRepository: CoinJarRepository,
    private val moodRepository: MoodRepository,
    private val weeklyGoalRepository: WeeklyGoalRepository,
    private val achievementChecker: AchievementChecker,
    private val nextClassUseCase: NextClassUseCase,
    private val dateTimeProvider: DateTimeProvider,
    private val studyPlanner: com.uniplan.app.data.plan.StudyPlanner
) : ViewModel() {

    /** Ghi chú từ bộ tự chữa lành kế hoạch ôn thi (vd "Bạn lỡ 1 buổi… đã xếp bù"). */
    private val _planNote = MutableStateFlow<String?>(null)
    val planNote: StateFlow<String?> = _planNote.asStateFlow()

    fun dismissPlanNote() { _planNote.value = null }

    private val _uiState = MutableStateFlow(TodayUiState())
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private val selectedDate = MutableStateFlow(dateTimeProvider.today())
    private val nowTick = MutableStateFlow(dateTimeProvider.now())

    private var currentWeekKey: String = getWeekKey(dateTimeProvider.today())

    init {
        viewModelScope.launch { _planNote.value = runCatching { studyPlanner.selfHeal() }.getOrNull() }
        loadData()
        startTicker()
    }

    private fun getWeekKey(date: LocalDate): String {
        val wf = WeekFields.of(Locale.getDefault())
        val week = date.get(wf.weekOfWeekBasedYear())
        return "${date.year}-W${week.toString().padStart(2, '0')}"
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun goToToday() {
        selectedDate.value = dateTimeProvider.today()
    }

    private fun loadData() {
        viewModelScope.launch {
            combine(semesterRepository.currentSemesterFlow, selectedDate) { sem, date -> sem to date }
                .flatMapLatest { (sem, date) -> buildState(sem, date) }
                .collect { _uiState.value = it }
        }
    }

    private fun buildState(sem: SemesterEntity?, date: LocalDate): Flow<TodayUiState> {
        val dateStr = date.toString()

        val occFlow: Flow<List<Occurrence>> =
            if (sem != null) scheduleRepository.observeOccurrencesForDate(sem, date) else flowOf(emptyList())
        val subjectsFlow: Flow<List<SubjectEntity>> =
            if (sem != null) subjectRepository.observeSubjects(sem.id) else flowOf(emptyList())

        val scheduleFlow = combine(
            occFlow,
            timeBlockRepository.observeBlocksBetween(dateStr, dateStr),
            examRepository.allExamsFlow,
            subjectsFlow,
            taskRepository.allTasksFlow
        ) { occ, blocks, exams, subjects, tasks ->
            ScheduleBundle(occ, blocks, exams, subjects, tasks)
        }

        val metaFlow = combine(
            weeklyGoalRepository.observeByWeek(currentWeekKey),
            moodRepository.observeAll(),
            nowTick
        ) { goals, moods, now -> MetaBundle(goals, moods, now) }

        return combine(scheduleFlow, metaFlow) { s, m ->
            val today = m.now.toLocalDate()
            val weekLabel = if (sem != null) {
                val weekIndex = WeekCalculator.weekIndex(
                    LocalDate.parse(sem.startDate),
                    LocalDate.parse(sem.endDate),
                    date
                )
                if (weekIndex != null) "Tuần $weekIndex · ${sem.name}" else "Ngoài học kỳ · ${sem.name}"
            } else ""

            val nextClass = if (date == today) nextClassUseCase.calculate(s.occurrences, m.now)
            else NextClassState.NoUpcoming

            val monthKey = m.now.format(DateTimeFormatter.ofPattern("yyyy-MM"))
            val coins = coinJarRepository.getCoinsByMonth(monthKey)

            val savedMood = m.moods.find { it.date == today.toString() }?.mood
            val isBurnout = m.moods.takeWhile { it.mood == MoodLevel.TIRED }.size >= 3

            val nowStr = m.now.toString()
            val openTasks = s.allTasks.filter { it.status != TaskStatus.DONE }

            TodayUiState(
                currentSemester = sem,
                weekLabel = weekLabel,
                todayDate = today,
                selectedDate = date,
                now = m.now,
                nextClassState = nextClass,
                todayOccurrences = s.occurrences,
                agenda = buildAgenda(date, s),
                upcomingTasks = openTasks.take(6),
                upcomingExams = s.exams.filter { it.startAt >= nowStr }.take(2),
                coinCount = coins.size,
                selectedMood = savedMood,
                showBurnoutWarning = isBurnout,
                weeklyGoals = m.goals,
                isLoading = false
            )
        }
    }

    private fun buildAgenda(date: LocalDate, s: ScheduleBundle): List<DayAgendaItem> {
        val dateStr = date.toString()
        val subjectNames = s.subjects.associate { it.id to it.name }
        val items = mutableListOf<DayAgendaItem>()

        s.occurrences.forEach { occ ->
            val canceled = occ.status == ExceptionStatus.CANCELED
            val place = listOfNotNull(occ.room?.let { "Phòng $it" }, occ.campus).joinToString(" · ")
            items += DayAgendaItem(
                key = "class-${occ.sessionId}-${occ.startTime}",
                kind = AgendaKind.CLASS,
                id = occ.sessionId,
                title = occ.subjectName.ifBlank { "Buổi học" },
                subtitle = when {
                    canceled -> "Nghỉ học"
                    place.isNotBlank() -> place
                    else -> classTypeLabel(occ.type)
                },
                icon = AppIcons.classType(occ.type),
                colorArgb = occ.subjectColor.takeIf { it != 0 },
                start = occ.startTime,
                end = occ.endTime,
                isCanceled = canceled
            )
        }

        s.blocks.forEach { b ->
            val start = parseTime(b.startTime) ?: return@forEach
            items += DayAgendaItem(
                key = "block-${b.id}",
                kind = AgendaKind.BLOCK,
                id = b.id,
                title = b.title,
                subtitle = blockCategoryLabel(b.category),
                icon = AppIcons.blockCategory(b.category),
                colorArgb = b.color.takeIf { it != 0 },
                start = start,
                end = parseTime(b.endTime)
            )
        }

        s.exams.filter { it.startAt.startsWith(dateStr) }.forEach { e ->
            val startDt = runCatching { LocalDateTime.parse(e.startAt) }.getOrNull() ?: return@forEach
            items += DayAgendaItem(
                key = "exam-${e.id}",
                kind = AgendaKind.EXAM,
                id = e.id,
                title = "${e.examType}: ${subjectNames[e.subjectId] ?: "Môn học"}",
                subtitle = e.room?.let { "Phòng $it" } ?: "${e.durationMin} phút",
                icon = AppIcons.exam,
                colorArgb = null,
                start = startDt.toLocalTime(),
                end = startDt.plusMinutes(e.durationMin.toLong()).toLocalTime()
            )
        }

        s.allTasks.filter { it.dueAt?.startsWith(dateStr) == true }.forEach { t ->
            val due = runCatching { LocalDateTime.parse(t.dueAt) }.getOrNull() ?: return@forEach
            items += DayAgendaItem(
                key = "task-${t.id}",
                kind = AgendaKind.TASK,
                id = t.id,
                title = t.title,
                subtitle = "Hạn nộp",
                icon = AppIcons.taskType(t.taskType),
                colorArgb = null,
                start = due.toLocalTime(),
                end = null,
                isDone = t.status == TaskStatus.DONE
            )
        }

        return items.sortedWith(compareBy({ it.start }, { it.end ?: it.start }))
    }

    private fun parseTime(s: String): LocalTime? = runCatching { LocalTime.parse(s) }.getOrNull()

    private fun startTicker() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val now = dateTimeProvider.now()
                // Sang ngày mới khi đang xem "hôm nay" -> tự chuyển sang ngày mới
                if (now.toLocalDate() != nowTick.value.toLocalDate() &&
                    selectedDate.value == nowTick.value.toLocalDate()
                ) {
                    selectedDate.value = now.toLocalDate()
                }
                nowTick.value = now
            }
        }
    }

    fun selectMood(mood: MoodLevel) {
        viewModelScope.launch {
            moodRepository.saveMood(mood)
            achievementChecker.checkAll()
        }
    }

    fun addWeeklyGoal(title: String, goalType: GoalType, target: Int) {
        viewModelScope.launch {
            if (currentWeekKey.isBlank()) currentWeekKey = getWeekKey(dateTimeProvider.today())
            weeklyGoalRepository.addGoal(
                WeeklyGoalEntity(
                    weekKey = currentWeekKey,
                    title = title,
                    goalType = goalType,
                    targetValue = target.coerceAtLeast(1)
                )
            )
        }
    }

    fun incrementGoal(goalId: Long) {
        viewModelScope.launch {
            weeklyGoalRepository.incrementGoal(goalId, currentWeekKey, 1)
        }
    }

    fun deleteGoal(goal: WeeklyGoalEntity) {
        viewModelScope.launch {
            weeklyGoalRepository.deleteGoal(goal)
        }
    }

    fun markTaskDone(taskId: Long) {
        viewModelScope.launch {
            taskRepository.markTaskDone(taskId)
            achievementChecker.checkAll()
        }
    }

    fun toggleTask(taskId: Long, currentlyDone: Boolean) {
        viewModelScope.launch {
            if (currentlyDone) {
                taskRepository.reopenTask(taskId)
            } else {
                taskRepository.markTaskDone(taskId)
                achievementChecker.checkAll()
            }
        }
    }

    companion object {
        fun classTypeLabel(t: ClassType) = when (t) {
            ClassType.LECTURE -> "Lý thuyết"
            ClassType.PRACTICE -> "Thực hành"
            ClassType.LAB -> "Thí nghiệm"
        }

        fun blockCategoryLabel(c: BlockCategory) = when (c) {
            BlockCategory.STUDY -> "Tự học"
            BlockCategory.WORK -> "Làm việc"
            BlockCategory.REST -> "Nghỉ ngơi"
            BlockCategory.EXERCISE -> "Vận động"
            BlockCategory.OTHER -> "Khác"
        }

        fun taskIcon(t: TaskType): ImageVector = AppIcons.taskType(t)
    }
}
