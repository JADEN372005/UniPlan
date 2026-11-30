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

// Vẽ bầu trời đêm, mặt trăng và các ngôi sao

@Composable
internal fun NightSky(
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
