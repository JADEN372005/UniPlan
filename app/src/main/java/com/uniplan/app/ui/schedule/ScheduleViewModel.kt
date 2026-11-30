package com.uniplan.app.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.local.db.ClassSessionEntity
import com.uniplan.app.data.local.db.SemesterEntity
import com.uniplan.app.data.local.db.SubjectEntity
import com.uniplan.app.data.local.prefs.SettingsDataStore
import com.uniplan.app.data.repository.ScheduleRepository
import com.uniplan.app.data.repository.SemesterRepository
import com.uniplan.app.data.repository.SubjectRepository
import com.uniplan.app.data.repository.TimeBlockRepository
import com.uniplan.app.domain.model.Occurrence
import com.uniplan.app.domain.model.PlacedTimelineItem
import com.uniplan.app.domain.model.TimelineColumnLayout
import com.uniplan.app.domain.model.TimelineItem
import com.uniplan.app.util.DateTimeProvider
import com.uniplan.app.util.ScheduleImporter
import com.uniplan.app.util.WeekCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.uniplan.app.util.ParsedScheduleRow
import com.uniplan.app.domain.usecase.CheckConflictUseCase
import com.uniplan.app.util.VietnameseText
import java.time.LocalTime
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class ScheduleMode { WEEK, DAY, MONTH }

data class ScheduleUiState(
    val currentSemester: SemesterEntity? = null,
    val mode: ScheduleMode = ScheduleMode.WEEK,
    val selectedDate: LocalDate = LocalDate.now(),
    val weekOccurrences: Map<LocalDate, List<Occurrence>> = emptyMap(),
    val dayTimelineItems: List<PlacedTimelineItem> = emptyList(),
    val monthOccurrences: Map<LocalDate, List<Occurrence>> = emptyMap(),
    val weekLabel: String = ""
)

enum class ImportIssueKind { DUPLICATE, CONFLICT }

/** Vấn đề của một dòng khi nhập TKB (index = vị trí dòng trong danh sách gửi lên). */
data class ImportIssue(val index: Int, val kind: ImportIssueKind, val message: String)

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val semesterRepository: SemesterRepository,
    private val scheduleRepository: ScheduleRepository,
    private val subjectRepository: SubjectRepository,
    private val timeBlockRepository: TimeBlockRepository,
    private val settingsDataStore: SettingsDataStore,
    private val dateTimeProvider: DateTimeProvider,
    private val checkConflictUseCase: CheckConflictUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScheduleUiState(selectedDate = dateTimeProvider.today()))
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    /** Tên các môn của học kỳ hiện tại – dùng làm gợi ý khi nhập TKB. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val subjectNames: StateFlow<List<String>> = semesterRepository.currentSemesterFlow
        .flatMapLatest { sem ->
            if (sem == null) flowOf(emptyList())
            else subjectRepository.observeSubjects(sem.id).map { list -> list.map { it.name } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            combine(
                semesterRepository.currentSemesterFlow,
                settingsDataStore.scheduleViewMode
            ) { sem, modeStr ->
                val mode = try { ScheduleMode.valueOf(modeStr) } catch (_: Exception) { ScheduleMode.WEEK }
                _uiState.value = _uiState.value.copy(currentSemester = sem, mode = mode)
                sem
            }.collect { sem ->
                if (sem != null) {
                    loadForDate(sem, _uiState.value.selectedDate)
                }
            }
        }
    }

    fun setMode(mode: ScheduleMode) {
        viewModelScope.launch {
            settingsDataStore.setScheduleViewMode(mode.name)
            _uiState.value = _uiState.value.copy(mode = mode)
        }
    }

    fun setSelectedDate(date: LocalDate) {
        _uiState.value = _uiState.value.copy(selectedDate = date)
        val sem = _uiState.value.currentSemester
        if (sem != null) {
            loadForDate(sem, date)
        }
    }

    fun goToToday() {
        setSelectedDate(dateTimeProvider.today())
    }

    private var loadJob: kotlinx.coroutines.Job? = null

    private fun loadForDate(sem: SemesterEntity, date: LocalDate) {
        // Huỷ luồng cũ để dữ liệu ngày cũ không ghi đè ngày mới
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val weekStart = WeekCalculator.weekStart(date)
            val weekEnd = weekStart.plusDays(6)
            // Lưới tháng: 6 tuần bắt đầu từ thứ Hai của tuần chứa ngày 1
            val gridStart = WeekCalculator.weekStart(date.withDayOfMonth(1))
            val gridEnd = gridStart.plusDays(41)

            val weekIndex = WeekCalculator.weekIndex(LocalDate.parse(sem.startDate), LocalDate.parse(sem.endDate), date)
            val weekLabel = if (weekIndex != null) "Tuần $weekIndex · ${weekStart.dayOfMonth}/${weekStart.monthValue} – ${weekEnd.dayOfMonth}/${weekEnd.monthValue}" else "Ngoài học kỳ"
            _uiState.value = _uiState.value.copy(weekLabel = weekLabel)

            combine(
                scheduleRepository.observeOccurrencesBetween(sem, gridStart, gridEnd),
                timeBlockRepository.observeBlocksBetween(date.toString(), date.toString())
            ) { occMap, blocks -> occMap to blocks }
                .collect { (occMap, blocks) ->
                    val week = occMap.filterKeys { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }
                    val classItems = (occMap[date] ?: emptyList()).map { TimelineItem.ClassItem(it) }
                    val blockItems = blocks.mapNotNull { b ->
                        runCatching {
                            val st = LocalTime.parse(b.startTime)
                            val et = LocalTime.parse(b.endTime)
                            if (!et.isAfter(st)) null
                            else TimelineItem.BlockItem(b.id, b.title, st, et, b.category, b.color, b.icon)
                        }.getOrNull()
                    }
                    _uiState.value = _uiState.value.copy(
                        weekOccurrences = week,
                        monthOccurrences = occMap,
                        dayTimelineItems = TimelineColumnLayout.layoutColumns(classItems + blockItems)
                    )
                }
        }
    }

    fun importFromText(rawText: String, onDone: (Int) -> Unit) {
        importRows(ScheduleImporter.parseText(rawText), onDone)
    }

    private fun normTime(t: String) = t.trim().let { if (it.length == 4 && it[1] == ':') "0$it" else it }

    private fun normalize(rows: List<ParsedScheduleRow>) =
        rows.map { it.copy(startTime = normTime(it.startTime), endTime = normTime(it.endTime)) }

    /** Số tuần của học kỳ (buổi nhập vào sẽ lặp suốt học kỳ). */
    private fun semesterWeeks(sem: SemesterEntity): Int =
        WeekCalculator.weekIndex(
            LocalDate.parse(sem.startDate), LocalDate.parse(sem.endDate), LocalDate.parse(sem.endDate)
        ) ?: 15

    private fun overlap(aS: String, aE: String, bS: String, bE: String): Boolean = runCatching {
        LocalTime.parse(aS).isBefore(LocalTime.parse(bE)) && LocalTime.parse(bS).isBefore(LocalTime.parse(aE))
    }.getOrDefault(false)

    private fun sameSlot(name: String, day: Int, st: String, et: String, r: ParsedScheduleRow) =
        name.trim().equals(r.subjectName.trim(), ignoreCase = true) &&
            day == r.dayOfWeek && st == r.startTime && et == r.endTime

    /**
     * Kiểm tra từng dòng:
     *  - DUPLICATE: y hệt một buổi đã có trong lịch, hoặc lặp lại một dòng phía trên → sẽ bị bỏ qua.
     *  - CONFLICT: trùng giờ với môn khác (trong lịch hoặc trong chính danh sách nhập).
     */
    private suspend fun analyze(sem: SemesterEntity, rows: List<ParsedScheduleRow>): List<ImportIssue> {
        val sessions = scheduleRepository.getSessionsBySemester(sem.id).filter { it.isActive }
        val subjectNames = subjectRepository.getSubjects(sem.id).associate { it.id to it.name }
        val weeks = semesterWeeks(sem)
        val issues = mutableListOf<ImportIssue>()

        rows.forEachIndexed { i, r ->
            val dupExisting = sessions.any { s ->
                sameSlot(subjectNames[s.subjectId].orEmpty(), s.dayOfWeek, s.startTime, s.endTime, r)
            }
            val dupInBatch = (0 until i).firstOrNull { j ->
                sameSlot(rows[j].subjectName, rows[j].dayOfWeek, rows[j].startTime, rows[j].endTime, r)
            }
            when {
                dupExisting -> issues += ImportIssue(i, ImportIssueKind.DUPLICATE, "Buổi này đã có trong lịch")
                dupInBatch != null -> issues += ImportIssue(i, ImportIssueKind.DUPLICATE, "Lặp lại buổi số ${dupInBatch + 1}")
                else -> {
                    val draft = ClassSessionEntity(
                        id = -1L,
                        subjectId = -1L,
                        dayOfWeek = r.dayOfWeek,
                        startTime = r.startTime,
                        endTime = r.endTime,
                        weekFrom = 1,
                        weekTo = weeks
                    )
                    val hit = runCatching {
                        checkConflictUseCase.findConflicts(sem, draft, sessions, emptyList())
                    }.getOrDefault(emptyList()).firstOrNull()
                    val batchHit = (0 until i).firstOrNull { j ->
                        rows[j].dayOfWeek == r.dayOfWeek &&
                            issues.none { it.index == j && it.kind == ImportIssueKind.DUPLICATE } &&
                            overlap(rows[j].startTime, rows[j].endTime, r.startTime, r.endTime)
                    }
                    if (hit != null) {
                        issues += ImportIssue(
                            i, ImportIssueKind.CONFLICT,
                            "Trùng giờ với ${subjectNames[hit.subjectId] ?: "môn khác"} " +
                                "(${VietnameseText.dayShort(hit.dayOfWeek)} ${hit.startTime}–${hit.endTime})"
                        )
                    } else if (batchHit != null) {
                        issues += ImportIssue(i, ImportIssueKind.CONFLICT, "Trùng giờ với buổi số ${batchHit + 1}")
                    }
                }
            }
        }
        return issues
    }

    /** Kiểm tra trước khi nhập; trả về -danh sách vấn đề- (rỗng = an toàn). */
    fun checkImport(inputRows: List<ParsedScheduleRow>, onResult: (List<ImportIssue>?) -> Unit) {
        viewModelScope.launch {
            val sem = _uiState.value.currentSemester ?: run { onResult(null); return@launch }
            onResult(analyze(sem, normalize(inputRows)))
        }
    }

    /**
     * Lưu danh sách buổi học (từ form nhập từng ô hoặc từ CSV). Môn chưa có sẽ được tạo mới.
     * Các dòng trùng lặp hoàn toàn luôn bị bỏ qua để không sinh buổi học đôi.
     * onDone: số buổi đã lưu, hoặc -1 nếu chưa có học kỳ.
     */
    fun importRows(inputRows: List<ParsedScheduleRow>, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val sem = _uiState.value.currentSemester ?: run { onDone(-1); return@launch }
            val all = normalize(inputRows)
            val dupIdx = analyze(sem, all).filter { it.kind == ImportIssueKind.DUPLICATE }.map { it.index }.toSet()
            val rows = all.filterIndexed { i, _ -> i !in dupIdx }
            val weeks = semesterWeeks(sem)

            val existingSubjects = subjectRepository.getSubjects(sem.id).associateBy { it.name.trim().lowercase() }.toMutableMap()
            val palette = listOf(0xFFFF8A80.toInt(), 0xFF82B1FF.toInt(), 0xFFA7FFEB.toInt(), 0xFFFFD180.toInt(), 0xFFEA80FC.toInt())
            var count = 0
            for (row in rows) {
                val key = row.subjectName.trim().lowercase()
                val subj = existingSubjects[key] ?: run {
                    val color = palette[existingSubjects.size % palette.size]
                    val newId = subjectRepository.addSubject(
                        SubjectEntity(semesterId = sem.id, name = row.subjectName.trim(), color = color)
                    )
                    SubjectEntity(id = newId, semesterId = sem.id, name = row.subjectName.trim(), color = color).also {
                        existingSubjects[key] = it
                    }
                }
                scheduleRepository.saveSession(
                    ClassSessionEntity(
                        subjectId = subj.id,
                        dayOfWeek = row.dayOfWeek,
                        startTime = row.startTime,
                        endTime = row.endTime,
                        room = row.room,
                        weekFrom = 1,
                        weekTo = weeks
                    )
                )
                count++
            }
            onDone(count)
        }
    }
}
