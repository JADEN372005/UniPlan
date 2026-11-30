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

// Bảng màu bầu trời, quy tắc theo hạng sao và thuật toán xếp sao thành chòm theo môn

internal val SkyTop = Color(0xFF0E0B26)
internal val SkyMid = Color(0xFF1F1A4A)
internal val SkyLow = Color(0xFF3B2D6B)
internal val SkyHorizon = Color(0xFF7A5590)
internal val SkyText = Color(0xFFF4F0FF)
internal val SkyTextSoft = Color(0xFFB9B0D9)
internal val GlassFill = Color(0x26FFFFFF)
internal val MoonColor = Color(0xFFFFF4D6)

internal fun tierColor(t: CoinTier) = when (t) {
    CoinTier.BRONZE -> Color(0xFFFFC7A3)
    CoinTier.SILVER -> Color(0xFFE4EEFF)
    CoinTier.GOLD -> Color(0xFFFFDF7E)
    CoinTier.FOCUS -> Color(0xFFD5C4FF)
}

internal fun tierLabel(t: CoinTier) = when (t) {
    CoinTier.BRONZE -> "Sao đồng"
    CoinTier.SILVER -> "Sao bạc"
    CoinTier.GOLD -> "Sao vàng"
    CoinTier.FOCUS -> "Sao tập trung"
}

internal fun tierRadiusDp(t: CoinTier) = when (t) {
    CoinTier.BRONZE -> 4.5f
    CoinTier.SILVER -> 5.5f
    CoinTier.GOLD -> 7f
    CoinTier.FOCUS -> 6f
}

internal val VnMonthFormat = DateTimeFormatter.ofPattern("yyyy-MM")

internal fun monthTitle(key: String): String =
    runCatching { YearMonth.parse(key, VnMonthFormat) }
        .map { "Tháng ${it.monthValue}, ${it.year}" }
        .getOrDefault(key)

internal fun formatEarnedAt(raw: String): String =
    runCatching { LocalDateTime.parse(raw) }
        .map { it.format(DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")) }
        .getOrDefault(raw.replace('T', ' '))

// ─── Bố cục sao ───

internal class StarPlacement(
    val coin: CoinEntity,
    val x: Float,
    val y: Float,
    val radius: Float,
    val color: Color,
    val phase: Float,
    val groupKey: Long
)

internal class DustStar(val x: Float, val y: Float, val r: Float, val phase: Float)

internal fun layoutStars(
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

internal fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color, alpha: Float, glow: Float) {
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
