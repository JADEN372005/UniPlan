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

// Chú giải và chi tiết từng ngôi sao

@Composable
internal fun SkyLegend(coins: List<CoinEntity>) {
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
internal fun StarDetail(coin: CoinEntity) {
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
internal fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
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
