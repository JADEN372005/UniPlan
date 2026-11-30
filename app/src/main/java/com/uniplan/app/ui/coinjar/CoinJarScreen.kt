package com.uniplan.app.ui.coinjar

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniplan.app.data.local.db.CoinEntity
import com.uniplan.app.domain.model.CoinSource
import com.uniplan.app.domain.model.CoinTier
import com.uniplan.app.ui.theme.toPastel
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────
//  TRỜI SAO THÁNG NÀY – mỗi việc hoàn thành thắp lên một ngôi sao.
//  Sao cùng môn học nối thành một chòm sao. Trăng tròn dần theo mục tiêu tháng.
// ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoinJarScreen(
    viewModel: CoinJarViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showGoalDialog by remember { mutableStateOf(false) }

    // Nền trời luôn tối -> icon thanh trạng thái màu sáng khi ở màn này
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null && prevStatus != null && prevNav != null) {
                controller.isAppearanceLightStatusBars = prevStatus
                controller.isAppearanceLightNavigationBars = prevNav
            }
        }
    }

    val count = state.coins.size
    val progress = if (state.goal > 0) (count.toFloat() / state.goal).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SkyTop, SkyMid, SkyLow, SkyHorizon)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── Thanh trên ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = SkyText)
                }
                Spacer(Modifier.weight(1f))
                GlassIconButton(onClick = viewModel::previousMonth) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Tháng trước", tint = SkyText)
                }
                Text(
                    monthTitle(state.currentMonthKey),
                    style = MaterialTheme.typography.titleSmall,
                    color = SkyText,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                GlassIconButton(
                    onClick = viewModel::nextMonth,
                    modifier = Modifier.alpha(if (state.canGoNext) 1f else 0.3f)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Tháng sau", tint = SkyText)
                }
            }

            // ── Tiêu đề & tiến độ ──
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                Text(
                    "Trời sao tháng này",
                    style = MaterialTheme.typography.labelLarge,
                    color = SkyTextSoft
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "$count",
                        style = MaterialTheme.typography.displayMedium,
                        color = SkyText
                    )
                    Text(
                        " / ${state.goal} ngôi sao",
                        style = MaterialTheme.typography.titleMedium,
                        color = SkyTextSoft,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Đổi mục tiêu",
                        style = MaterialTheme.typography.labelLarge,
                        color = SkyText,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(CircleShape)
                            .background(GlassFill)
                            .clickable { showGoalDialog = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(GlassFill)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFFD5C4FF), Color(0xFFFFDF7E))))
                    )
                }
            }

            // ── Bầu trời ──
            NightSky(
                coins = state.coins,
                progress = progress,
                onStarClick = { viewModel.selectCoin(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // ── Lời nhắn ──
            val percent = (progress * 100).toInt()
            Text(
                text = when {
                    count == 0 -> "Bầu trời còn tối. Hoàn thành một việc để thắp ngôi sao đầu tiên."
                    percent < 50 -> "Đã thắp $count ngôi sao — trăng đang lớn dần."
                    percent < 100 -> "Hơn nửa chặng đường rồi, bầu trời sáng hẳn lên!"
                    else -> "Trăng tròn! Bạn đã đạt mục tiêu tháng."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SkyText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            )

            // ── Chú giải & chòm sao ──
            SkyLegend(coins = state.coins)
            Spacer(Modifier.height(12.dp))
        }
    }

    // ── Chi tiết ngôi sao ──
    state.selectedCoin?.let { coin ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectCoin(null) },
            containerColor = Color(0xFF1C1840),
            contentColor = SkyText
        ) {
            StarDetail(coin)
        }
    }

    // ── Đặt mục tiêu ──
    if (showGoalDialog) {
        var inputGoal by remember { mutableStateOf(state.goal.toString()) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Mục tiêu tháng") },
            text = {
                Column {
                    Text(
                        "Bạn muốn thắp bao nhiêu ngôi sao trong tháng này? Trăng sẽ tròn khi đạt mục tiêu.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = inputGoal,
                        onValueChange = { inputGoal = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Số ngôi sao (1 – 200)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateGoal(inputGoal.toIntOrNull() ?: 30)
                        showGoalDialog = false
                    },
                    shape = CircleShape
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Huỷ") }
            }
        )
    }
}

@Composable
internal fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(GlassFill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}
