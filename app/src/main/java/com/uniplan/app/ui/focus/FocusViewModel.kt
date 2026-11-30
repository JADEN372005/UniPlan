package com.uniplan.app.ui.focus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniplan.app.data.repository.FocusRepository
import com.uniplan.app.data.repository.TaskRepository
import com.uniplan.app.domain.model.PomodoroPhase
import com.uniplan.app.util.DateTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

enum class TimerState { IDLE, RUNNING, PAUSED, FINISHED }
enum class AmbientSound { NONE, RAIN, WHITE_NOISE }

data class FocusUiState(
    val timerState: TimerState = TimerState.IDLE,
    val plannedMin: Int = 25,
    val remainingSec: Int = 25 * 60,
    val taskId: Long? = null,
    val taskTitle: String? = null,
    val subjectId: Long? = null,
    val startedAtMs: Long = 0L,
    val actualSec: Int = 0,
    val isPomodoroMode: Boolean = false,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val pomodoroCycle: Int = 1, // 1..4
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val todayFocusMin: Int = 0
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    private val taskRepository: TaskRepository,
    private val dateTimeProvider: DateTimeProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var audioJob: Job? = null
    private var audioTrack: AudioTrack? = null

    init {
        loadTodayFocusStats()
    }

    private fun loadTodayFocusStats() {
        viewModelScope.launch {
            val today = dateTimeProvider.today()
            val startOfDayMs = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val endOfDayMs = startOfDayMs + 24 * 60 * 60 * 1000L
            focusRepository.observeTotalFocusTime(startOfDayMs, endOfDayMs).collect { totalSec ->
                _uiState.value = _uiState.value.copy(todayFocusMin = (totalSec ?: 0) / 60)
            }
        }
    }

    fun loadTask(taskId: Long) {
        if (taskId == 0L) return
        viewModelScope.launch {
            val task = taskRepository.getTaskById(taskId)
            if (task != null) {
                _uiState.value = _uiState.value.copy(
                    taskId = task.id,
                    taskTitle = task.title,
                    subjectId = task.subjectId
                )
            }
        }
    }

    fun setPlannedMin(min: Int) {
        if (_uiState.value.timerState == TimerState.IDLE) {
            _uiState.value = _uiState.value.copy(
                plannedMin = min,
                remainingSec = min * 60,
                isPomodoroMode = false
            )
        }
    }

    fun togglePomodoroMode(enabled: Boolean) {
        if (_uiState.value.timerState != TimerState.IDLE) return
        _uiState.value = _uiState.value.copy(
            isPomodoroMode = enabled,
            pomodoroPhase = PomodoroPhase.FOCUS,
            pomodoroCycle = 1,
            plannedMin = if (enabled) 25 else _uiState.value.plannedMin,
            remainingSec = if (enabled) 25 * 60 else _uiState.value.plannedMin * 60
        )
    }

    fun setAmbientSound(sound: AmbientSound) {
        _uiState.value = _uiState.value.copy(ambientSound = sound)
        if (_uiState.value.timerState == TimerState.RUNNING) {
            stopAmbientAudio()
            if (sound != AmbientSound.NONE) startAmbientAudio(sound)
        }
    }

    fun startTimer() {
        if (_uiState.value.timerState == TimerState.RUNNING) return

        val nowMs = dateTimeProvider.nowMillis()
        _uiState.value = _uiState.value.copy(
            timerState = TimerState.RUNNING,
            startedAtMs = if (_uiState.value.startedAtMs == 0L) nowMs else _uiState.value.startedAtMs
        )

        if (_uiState.value.ambientSound != AmbientSound.NONE) {
            startAmbientAudio(_uiState.value.ambientSound)
        }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_uiState.value.remainingSec > 0 && _uiState.value.timerState == TimerState.RUNNING) {
                delay(1000L)
                val newRem = _uiState.value.remainingSec - 1
                val newActual = _uiState.value.actualSec + 1
                _uiState.value = _uiState.value.copy(
                    remainingSec = newRem,
                    actualSec = newActual
                )
            }

            if (_uiState.value.remainingSec <= 0) {
                finishTimer()
            }
        }
    }

    fun pauseTimer() {
        timerJob?.cancel()
        stopAmbientAudio()
        _uiState.value = _uiState.value.copy(timerState = TimerState.PAUSED)
    }

    fun stopTimer() {
        timerJob?.cancel()
        stopAmbientAudio()
        val state = _uiState.value
        if (state.pomodoroPhase == PomodoroPhase.FOCUS) {
            saveSession(isCompleted = false)
        }
        _uiState.value = FocusUiState(
            plannedMin = state.plannedMin,
            remainingSec = state.plannedMin * 60,
            isPomodoroMode = state.isPomodoroMode,
            ambientSound = state.ambientSound,
            todayFocusMin = state.todayFocusMin
        )
    }

    /** Bắt đầu phiên mới sau khi hoàn thành (không lưu thêm phiên). */
    fun resetTimer() {
        timerJob?.cancel()
        stopAmbientAudio()
        val state = _uiState.value
        _uiState.value = state.copy(
            timerState = TimerState.IDLE,
            remainingSec = state.plannedMin * 60,
            actualSec = 0,
            startedAtMs = 0L
        )
    }

    /** Cộng thêm phút khi đang chạy / tạm dừng (nút "+5 phút"). */
    fun addMinutes(min: Int) {
        val state = _uiState.value
        if (state.timerState == TimerState.IDLE || state.timerState == TimerState.FINISHED) return
        _uiState.value = state.copy(
            plannedMin = state.plannedMin + min,
            remainingSec = state.remainingSec + min * 60
        )
    }

    private fun finishTimer() {
        stopAmbientAudio()
        val state = _uiState.value

        if (state.isPomodoroMode) {
            if (state.pomodoroPhase == PomodoroPhase.FOCUS) {
                saveSession(isCompleted = true)
                val nextPhase = if (state.pomodoroCycle >= 4) PomodoroPhase.LONG_BREAK else PomodoroPhase.SHORT_BREAK
                val breakMin = if (nextPhase == PomodoroPhase.LONG_BREAK) 15 else 5
                _uiState.value = state.copy(
                    timerState = TimerState.IDLE,
                    pomodoroPhase = nextPhase,
                    plannedMin = breakMin,
                    remainingSec = breakMin * 60,
                    actualSec = 0,
                    startedAtMs = 0L
                )
            } else {
                val nextCycle = if (state.pomodoroPhase == PomodoroPhase.LONG_BREAK) 1 else state.pomodoroCycle + 1
                _uiState.value = state.copy(
                    timerState = TimerState.IDLE,
                    pomodoroPhase = PomodoroPhase.FOCUS,
                    pomodoroCycle = nextCycle,
                    plannedMin = 25,
                    remainingSec = 25 * 60,
                    actualSec = 0,
                    startedAtMs = 0L
                )
            }
        } else {
            _uiState.value = state.copy(timerState = TimerState.FINISHED)
            saveSession(isCompleted = true)
        }
    }

    private fun saveSession(isCompleted: Boolean) {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.actualSec >= 60) {
                focusRepository.saveFocusSession(
                    taskId = state.taskId,
                    subjectId = state.subjectId,
                    startedAt = state.startedAtMs,
                    plannedMin = state.plannedMin,
                    actualSec = state.actualSec,
                    isCompleted = isCompleted
                )
            }
        }
    }

    private fun startAmbientAudio(sound: AmbientSound) {
        audioJob?.cancel()
        audioJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val sampleRate = 16000
                val bufferSize = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .build()

                audioTrack = track
                track.play()

                val buffer = ShortArray(bufferSize / 2)
                var lastSample = 0f
                while (_uiState.value.timerState == TimerState.RUNNING && _uiState.value.ambientSound != AmbientSound.NONE) {
                    for (i in buffer.indices) {
                        val white = (Random.nextFloat() * 2f - 1f) * 0.15f
                        val sample = if (sound == AmbientSound.RAIN) {
                            // Low-pass filtered brown/pinkish noise for soft rain
                            lastSample = lastSample * 0.92f + white * 0.08f
                            lastSample * 2.5f
                        } else {
                            white * 0.4f
                        }
                        buffer[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
                // AudioTrack may fail in emulator without audio device
            }
        }
    }

    private fun stopAmbientAudio() {
        audioJob?.cancel()
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
    }

    override fun onCleared() {
        super.onCleared()
        stopAmbientAudio()
    }
}
