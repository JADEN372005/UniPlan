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

private val SkyTop = Color(0xFF0E0B26)
private val SkyMid = Color(0xFF1F1A4A)
private val SkyLow = Color(0xFF3B2D6B)
private val SkyHorizon = Color(0xFF7A5590)
private val SkyText = Color(0xFFF4F0FF)
private val SkyTextSoft = Color(0xFFB9B0D9)
private val GlassFill = Color(0x26FFFFFF)
private val MoonColor = Color(0xFFFFF4D6)

private fun tierColor(t: CoinTier) = when (t) {
    CoinTier.BRONZE -> Color(0xFFFFC7A3)
    CoinTier.SILVER -> Color(0xFFE4EEFF)
    CoinTier.GOLD -> Color(0xFFFFDF7E)
    CoinTier.FOCUS -> Color(0xFFD5C4FF)
}

private fun tierLabel(t: CoinTier) = when (t) {
    CoinTier.BRONZE -> "Sao đồng"
    CoinTier.SILVER -> "Sao bạc"
    CoinTier.GOLD -> "Sao vàng"
    CoinTier.FOCUS -> "Sao tập trung"
}

private fun tierRadiusDp(t: CoinTier) = when (t) {
    CoinTier.BRONZE -> 4.5f
    CoinTier.SILVER -> 5.5f
    CoinTier.GOLD -> 7f
    CoinTier.FOCUS -> 6f
}

private val VnMonthFormat = DateTimeFormatter.ofPattern("yyyy-MM")

private fun monthTitle(key: String): String =
    runCatching { YearMonth.parse(key, VnMonthFormat) }
        .map { "Tháng ${it.monthValue}, ${it.year}" }
        .getOrDefault(key)

private fun formatEarnedAt(raw: String): String =
    runCatching { LocalDateTime.parse(raw) }
        .map { it.format(DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")) }
        .getOrDefault(raw.replace('T', ' '))

// ─── Bố cục sao ───

private class StarPlacement(
    val coin: CoinEntity,
    val x: Float,
    val y: Float,
    val radius: Float,
    val color: Color,
    val phase: Float,
    val groupKey: Long
)

private class DustStar(val x: Float, val y: Float, val r: Float, val phase: Float)

private fun layoutStars(
    coins: List<CoinEntity>,
    w: Float,
    h: Float,
    density: Float,
    moonCenter: Offset,
    moonRadius: Float
): List<StarPlacement> {
    if (w <= 0f || h <= 0f) return emptyList()
    val minSide = min(w, h)
    val minDist = 26f * density
    val padX = w * 0.08f
    val top = h * 0.08f
    val bottom = h * 0.94f

    val groups = coins.groupBy { it.subjectId ?: -1L }

    // Tâm mỗi chòm sao (theo môn), đặt rải đều và tránh chồng nhau
    val centers = mutableMapOf<Long, Offset>()
    groups.keys.filter { it != -1L }.sorted().forEach { key ->
        val rnd = Random(key.hashCode() * 7919 + 17)
        var best = Offset(w / 2, h / 2)
        var bestScore = -1f
        repeat(16) {
            val c = Offset(
                padX + w * 0.12f + rnd.nextFloat() * (w - 2 * padX - w * 0.24f),
                top + h * 0.12f + rnd.nextFloat() * (bottom - top - h * 0.24f)
            )
            val dMoon = hypot(c.x - moonCenter.x, c.y - moonCenter.y) - moonRadius * 2.5f
            val dOthers = centers.values.minOfOrNull { hypot(c.x - it.x, c.y - it.y) } ?: minSide
            val score = min(dOthers, dMoon)
            if (score > bestScore) {
                bestScore = score; best = c
            }
        }
        centers[key] = best
    }

    val placed = mutableListOf<StarPlacement>()
    groups.forEach { (key, list) ->
        val center = centers[key]
        val spread = minSide * (0.10f + 0.03f * sqrt(list.size.toFloat())).coerceAtMost(0.28f)
        list.sortedBy { it.earnedAt }.forEachIndexed { index, coin ->
            val rnd = Random(coin.seed * 31 + coin.id.toInt())
            var bestPos = Offset(w / 2, h / 2)
            var bestD = -1f
            for (attempt in 0 until 14) {
                val pos = if (center != null) {
                    val angle = rnd.nextFloat() * 2f * PI.toFloat()
                    val dist = spread * (0.25f + 0.75f * sqrt(rnd.nextFloat()))
                    Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist)
                } else {
                    Offset(padX + rnd.nextFloat() * (w - 2 * padX), top + rnd.nextFloat() * (bottom - top))
                }
                val clamped = Offset(pos.x.coerceIn(padX, w - padX), pos.y.coerceIn(top, bottom))
                if (hypot(clamped.x - moonCenter.x, clamped.y - moonCenter.y) < moonRadius * 1.8f) continue
                val d = placed.minOfOrNull { hypot(clamped.x - it.x, clamped.y - it.y) } ?: Float.MAX_VALUE
                if (d >= minDist) {
                    bestPos = clamped; bestD = d; break
                }
                if (d > bestD) {
                    bestD = d; bestPos = clamped
                }
            }
            placed += StarPlacement(
                coin = coin,
                x = bestPos.x,
                y = bestPos.y,
                radius = tierRadiusDp(coin.tier) * density,
                color = tierColor(coin.tier),
                phase = ((coin.seed + index * 13) % 100) / 100f,
                groupKey = key
            )
        }
    }
    return placed
}

private fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color, alpha: Float, glow: Float) {
    // Quầng sáng
    val glowR = r * (3.2f + glow)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.45f * alpha), Color.Transparent),
            center = center,
            radius = glowR
        ),
        radius = glowR,
        center = center
    )
    // Ngôi sao 4 cánh
    val l = r * 2.1f
    val path = Path().apply {
        moveTo(center.x, center.y - l)
        quadraticTo(center.x, center.y, center.x + l, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + l)
        quadraticTo(center.x, center.y, center.x - l, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - l)
        close()
    }
    drawPath(path, color = color.copy(alpha = alpha))
    drawCircle(color = Color.White.copy(alpha = alpha), radius = r * 0.5f, center = center)
}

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
private fun GlassIconButton(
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

@Composable
private fun NightSky(
    coins: List<CoinEntity>,
    progress: Float,
    onStarClick: (CoinEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density

    val transition = rememberInfiniteTransition(label = "sky")
    val twinkle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "twinkle"
    )
    val shoot by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "shoot"
    )

    BoxWithConstraints(modifier = modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val moonRadius = min(w, h) * 0.075f
        val moonCenter = Offset(w * 0.80f, h * 0.14f)

        val stars = remember(coins, w, h) {
            layoutStars(coins, w, h, density, moonCenter, moonRadius)
        }
        val dust = remember(w, h) {
            val rnd = Random(2024)
            List(90) {
                DustStar(
                    x = rnd.nextFloat() * w,
                    y = rnd.nextFloat() * h,
                    r = (0.6f + rnd.nextFloat() * 1.1f) * density,
                    phase = rnd.nextFloat()
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(stars) {
                    detectTapGestures { tap ->
                        val hit = stars.minByOrNull { hypot(it.x - tap.x, it.y - tap.y) }
                        if (hit != null && hypot(hit.x - tap.x, hit.y - tap.y) < 32f * density) {
                            onStarClick(hit.coin)
                        }
                    }
                }
        ) {
            val twoPi = 2f * PI.toFloat()

            // Bụi sao nền
            dust.forEach { d ->
                val a = 0.25f + 0.35f * (0.5f + 0.5f * sin(twoPi * (twinkle + d.phase)))
                drawCircle(Color.White.copy(alpha = a), radius = d.r, center = Offset(d.x, d.y))
            }

            // Sao băng (xuất hiện trong ~12% đầu mỗi chu kỳ)
            if (shoot < 0.12f) {
                val p = shoot / 0.12f
                val start = Offset(w * 0.15f, h * 0.05f)
                val head = Offset(start.x + w * 0.55f * p, start.y + h * 0.28f * p)
                val tail = Offset(head.x - w * 0.12f, head.y - h * 0.06f)
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.8f * (1f - p))),
                        start = tail,
                        end = head
                    ),
                    start = tail,
                    end = head,
                    strokeWidth = 2f * density,
                    cap = StrokeCap.Round
                )
            }

            // Mặt trăng: tròn dần theo tiến độ mục tiêu
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(MoonColor.copy(alpha = 0.28f + 0.25f * progress), Color.Transparent),
                    center = moonCenter,
                    radius = moonRadius * 3.2f
                ),
                radius = moonRadius * 3.2f,
                center = moonCenter
            )
            drawCircle(MoonColor, radius = moonRadius, center = moonCenter)
            val moonPath = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center = moonCenter,
                        radius = moonRadius
                    )
                )
            }
            clipPath(moonPath) {
                val shadowOffset = moonRadius * (0.45f + 1.7f * progress)
                drawCircle(
                    color = Color(0xFF2A2456).copy(alpha = 0.92f),
                    radius = moonRadius * 1.02f,
                    center = Offset(moonCenter.x - shadowOffset, moonCenter.y - moonRadius * 0.12f)
                )
            }

            // Đường nối chòm sao (theo môn, theo thứ tự thời gian)
            stars.filter { it.groupKey != -1L }
                .groupBy { it.groupKey }
                .forEach { (_, group) ->
                    val lineColor = group.first().coin.subjectColor
                        ?.let { c -> Color(c).let { if (it.luminance() > 0.6f) it else it.toPastel(0.5f) } }
                        ?: Color.White
                    group.zipWithNext().forEach { (a, b) ->
                        drawLine(
                            color = lineColor.copy(alpha = 0.35f),
                            start = Offset(a.x, a.y),
                            end = Offset(b.x, b.y),
                            strokeWidth = 1.2f * density,
                            cap = StrokeCap.Round
                        )
                    }
                }

            // Các ngôi sao
            stars.forEach { s ->
                val wave = 0.5f + 0.5f * sin(twoPi * (twinkle + s.phase))
                val isNew = !s.coin.isSeen
                val alpha = 0.78f + 0.22f * wave
                val scale = if (isNew) 1f + 0.35f * wave else 1f + 0.08f * wave
                drawSparkle(
                    center = Offset(s.x, s.y),
                    r = s.radius * scale,
                    color = s.color,
                    alpha = alpha,
                    glow = if (isNew) 2f * wave else if (s.coin.tier == CoinTier.GOLD) 0.8f else 0f
                )
                if (s.coin.tier == CoinTier.FOCUS) {
                    drawCircle(
                        color = s.color.copy(alpha = 0.35f * alpha),
                        radius = s.radius * 2.6f,
                        center = Offset(s.x, s.y),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f * density)
                    )
                }
            }
        }

        if (coins.isEmpty()) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = SkyText,
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.Center)
                    .alpha(0.5f + 0.5f * twinkle)
            )
        }
    }
}

@Composable
private fun SkyLegend(coins: List<CoinEntity>) {
    val tierCounts = CoinTier.values().map { it to coins.count { c -> c.tier == it } }
    val constellations = coins
        .filter { it.subjectName != null }
        .groupBy { it.subjectName!! }
        .map { (name, list) -> Triple(name, list.size, list.first().subjectColor) }
        .sortedByDescending { it.second }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            tierCounts.forEach { (tier, n) ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GlassFill)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("✦", color = tierColor(tier), fontSize = 14.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "$n",
                        style = MaterialTheme.typography.labelLarge,
                        color = SkyText
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        tierLabel(tier).removePrefix("Sao "),
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyTextSoft
                    )
                }
            }
        }
        if (constellations.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(constellations) { (name, n, color) ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassFill)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color?.let { Color(it) } ?: Color.White)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Chòm $name",
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyText,
                            maxLines = 1
                        )
                        Text(
                            " · $n",
                            style = MaterialTheme.typography.labelLarge,
                            color = SkyTextSoft
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarDetail(coin: CoinEntity) {
    val color = tierColor(coin.tier)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(88.dp)) {
            drawSparkle(
                center = Offset(size.width / 2, size.height / 2),
                r = size.minDimension * 0.16f,
                color = color,
                alpha = 1f,
                glow = 1f
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(tierLabel(coin.tier).uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
        Spacer(Modifier.height(4.dp))
        Text(
            coin.label,
            style = MaterialTheme.typography.headlineSmall,
            color = SkyText,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(GlassFill)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            coin.subjectName?.let { DetailRow(Icons.AutoMirrored.Filled.MenuBook, "Chòm sao", it) }
            DetailRow(
                if (coin.sourceType == CoinSource.FOCUS) Icons.Default.Timer else Icons.Default.TaskAlt,
                "Nguồn",
                if (coin.sourceType == CoinSource.FOCUS) "Phiên tập trung" else "Hoàn thành nhiệm vụ"
            )
            DetailRow(Icons.Default.Schedule, "Thắp lúc", formatEarnedAt(coin.earnedAt))
            DetailRow(
                if (coin.isOnTime) Icons.Default.Star else Icons.Default.HourglassBottom,
                "Tiến độ",
                if (coin.isOnTime) "Đúng hạn" else "Hoàn thành sau hạn"
            )
        }
    }
}

@Composable
private fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = SkyTextSoft, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SkyTextSoft, modifier = Modifier.width(80.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = SkyText
        )
    }
}
