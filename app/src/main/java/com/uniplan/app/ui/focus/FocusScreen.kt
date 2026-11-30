package com.uniplan.app.ui.focus

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import com.uniplan.app.ui.components.IconTile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniplan.app.domain.model.PomodoroPhase
import com.uniplan.app.ui.components.PillChip
import com.uniplan.app.ui.components.ProgressRing
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.theme.*
import java.util.Locale

@Composable
fun FocusScreen(
    viewModel: FocusViewModel,
    taskId: Long = 0L,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(taskId) {
        if (taskId != 0L) viewModel.loadTask(taskId)
    }

    val isBreak = state.isPomodoroMode && state.pomodoroPhase != PomodoroPhase.FOCUS
    val ringColor by animateColorAsState(
        if (isBreak) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        label = "ringColor"
    )
    val heroColor = if (isBreak) PastelMint else PastelPeach

    val totalSec = (state.plannedMin * 60).coerceAtLeast(1)
    val progress = state.remainingSec.toFloat() / totalSec.toFloat()
    val timeStr = String.format(Locale.US, "%02d:%02d", state.remainingSec / 60, state.remainingSec % 60)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ── Top bar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", onBack)
            Text(
                "Tập trung",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            // Tổng thời gian hôm nay
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("${state.todayFocusMin}p", style = MaterialTheme.typography.labelLarge)
            }
        }

        // ── Việc đang làm ──
        Row(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(heroColor)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(if (isBreak) Icons.Rounded.LocalCafe else Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = OnPastel, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = when {
                    isBreak -> "Nghỉ một chút nhé"
                    else -> state.taskTitle ?: "Phiên tập trung tự do"
                },
                style = MaterialTheme.typography.titleMedium,
                color = OnPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.isPomodoroMode) {
            Spacer(Modifier.height(8.dp))
            PomodoroDots(cycle = state.pomodoroCycle, phase = state.pomodoroPhase)
        }

        Spacer(Modifier.height(20.dp))

        // ── Vòng thời gian lớn ──
        if (state.timerState == TimerState.FINISHED) {
            FinishedHero(earnedStar = state.actualSec >= 25 * 60, onNewSession = viewModel::resetTimer)
        } else {
            ProgressRing(
                progress = progress,
                modifier = Modifier.size(270.dp),
                strokeWidth = 22.dp,
                color = ringColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = when (state.timerState) {
                            TimerState.RUNNING -> if (isBreak) "đang nghỉ" else "đang tập trung"
                            TimerState.PAUSED -> "tạm dừng"
                            else -> "sẵn sàng"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // ── Chọn nhanh thời lượng ──
        if (state.timerState == TimerState.IDLE && !isBreak) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 15, 25, 45).forEach { m ->
                    PillChip(
                        text = "${m}p",
                        selected = !state.isPomodoroMode && state.plannedMin == m,
                        onClick = { viewModel.setPlannedMin(m) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            PillChip(
                text = "Pomodoro 4 × 25p",
                leadingIcon = Icons.Rounded.Repeat,
                selected = state.isPomodoroMode,
                onClick = { viewModel.togglePomodoroMode(!state.isPomodoroMode) }
            )
        } else if (state.timerState == TimerState.RUNNING || state.timerState == TimerState.PAUSED) {
            PillChip(text = "+5 phút", selected = false, onClick = { viewModel.addMinutes(5) }, leadingIcon = Icons.Rounded.Add)
        }

        Spacer(Modifier.height(24.dp))

        // ── Điều khiển ──
        if (state.timerState != TimerState.FINISHED) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.timerState != TimerState.IDLE) {
                    Surface(
                        onClick = { viewModel.stopTimer() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Kết thúc", modifier = Modifier.size(28.dp))
                        }
                    }
                }
                val running = state.timerState == TimerState.RUNNING
                Surface(
                    onClick = { if (running) viewModel.pauseTimer() else viewModel.startTimer() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background,
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (running) "Tạm dừng" else "Bắt đầu",
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                if (state.timerState != TimerState.IDLE) {
                    Spacer(Modifier.size(60.dp)) // cân đối 2 bên
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // ── Âm thanh nền ──
        Text(
            "Âm thanh nền",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SoundTile(Icons.AutoMirrored.Rounded.VolumeOff, "Tắt", state.ambientSound == AmbientSound.NONE, PastelSand, Modifier.weight(1f)) {
                viewModel.setAmbientSound(AmbientSound.NONE)
            }
            SoundTile(Icons.Rounded.WaterDrop, "Mưa nhẹ", state.ambientSound == AmbientSound.RAIN, PastelSky, Modifier.weight(1f)) {
                viewModel.setAmbientSound(AmbientSound.RAIN)
            }
            SoundTile(Icons.Rounded.GraphicEq, "Ồn trắng", state.ambientSound == AmbientSound.WHITE_NOISE, PastelLilac, Modifier.weight(1f)) {
                viewModel.setAmbientSound(AmbientSound.WHITE_NOISE)
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun PomodoroDots(cycle: Int, phase: PomodoroPhase) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        (1..4).forEach { i ->
            val done = i < cycle || (i == cycle && phase != PomodoroPhase.FOCUS)
            val active = i == cycle && phase == PomodoroPhase.FOCUS
            Box(
                modifier = Modifier
                    .size(if (active) 14.dp else 10.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            done -> MaterialTheme.colorScheme.primary
                            active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            when (phase) {
                PomodoroPhase.FOCUS -> "Chu kỳ $cycle/4"
                PomodoroPhase.SHORT_BREAK -> "Nghỉ ngắn 5p"
                PomodoroPhase.LONG_BREAK -> "Nghỉ dài 15p"
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FinishedHero(earnedStar: Boolean, onNewSession: () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(PastelButter)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconTile(icon = Icons.Rounded.Celebration, color = Color.White.copy(alpha = 0.6f), size = 80.dp, corner = 26.dp)
        Spacer(Modifier.height(8.dp))
        Text("Tuyệt vời!", style = MaterialTheme.typography.headlineMedium, color = OnPastel)
        Spacer(Modifier.height(4.dp))
        Text(
            if (earnedStar) "Bạn đã hoàn thành phiên tập trung và thắp thêm một ngôi sao trên trời sao tháng này."
            else "Bạn đã hoàn thành phiên tập trung. Phiên từ 25 phút trở lên sẽ thắp thêm một ngôi sao.",
            style = MaterialTheme.typography.bodyMedium,
            color = OnPastel.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Phiên mới",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .clip(CircleShape)
                .background(OnPastel)
                .clickable(onClick = onNewSession)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun SoundTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) color else MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (selected) Modifier.border(2.dp, OnPastel, RoundedCornerShape(22.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) OnPastel else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) OnPastel else MaterialTheme.colorScheme.onSurface
        )
    }
}
