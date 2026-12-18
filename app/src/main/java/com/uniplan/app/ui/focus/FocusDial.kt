package com.uniplan.app.ui.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Vòng chọn thời gian kiểu Tiimo/Timer: kéo theo chiều kim đồng hồ.
 * MỘT VÒNG = 60 PHÚT; kéo tiếp sang vòng 2, 3 để chọn trên 1 tiếng (tối đa [maxMinutes]).
 * Kéo ngược chiều để giảm. Chạm vào vòng để nhảy nhanh tới phút đó (trong vòng hiện tại).
 */
@Composable
fun FocusDial(
    minutes: Int,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 270.dp,
    strokeWidth: Dp = 22.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    minMinutes: Int = 1,
    maxMinutes: Int = 180
) {
    val haptic = LocalHapticFeedback.current
    val currentMinutes by rememberUpdatedState(minutes)
    val onChange by rememberUpdatedState(onMinutesChange)
    val knobColor = MaterialTheme.colorScheme.onBackground
    val tickColor = MaterialTheme.colorScheme.outline

    /** Góc (độ, 0 = 12 giờ, tăng theo chiều kim đồng hồ) của điểm chạm. */
    fun angleOf(p: Offset, c: Offset): Float {
        val deg = Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat() + 90f
        return (deg + 360f) % 360f
    }

    fun emit(newMin: Int) {
        val v = newMin.coerceIn(minMinutes, maxMinutes)
        if (v != currentMinutes) {
            if (v % 5 == 0 || v == minMinutes || v == maxMinutes) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onChange(v)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Chọn thời gian tập trung: $minutes phút. Kéo vòng tròn, một vòng bằng 60 phút." }
            .pointerInput(Unit) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                var totalDeg = 0f
                var lastAngle = 0f
                detectDragGestures(
                    onDragStart = { p ->
                        totalDeg = currentMinutes * 6f
                        lastAngle = angleOf(p, c)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val a = angleOf(change.position, c)
                        var d = a - lastAngle
                        if (d > 180f) d -= 360f
                        if (d < -180f) d += 360f
                        lastAngle = a
                        totalDeg = (totalDeg + d).coerceIn(minMinutes * 6f - 3f, maxMinutes * 6f)
                        emit((totalDeg / 6f).roundToInt())
                    }
                )
            }
            .pointerInput(Unit) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                detectTapGestures { p ->
                    val inLap = (angleOf(p, c) / 6f).roundToInt().let { if (it == 0) 60 else it }
                    val hours = (currentMinutes - 1).coerceAtLeast(0) / 60
                    emit(hours * 60 + inLap)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val sw = strokeWidth.toPx()
            val r = (this.size.minDimension - sw) / 2f - 4.dp.toPx()
            val c = center
            val tl = Offset(c.x - r, c.y - r)
            val arcSize = Size(r * 2, r * 2)

            // Nền vòng
            drawCircle(trackColor, radius = r, center = c, style = Stroke(sw))

            // Vạch chia 5 phút (vạch dài ở 0/15/30/45)
            for (i in 0 until 12) {
                val rad = Math.toRadians((i * 30 - 90).toDouble())
                val long = i % 3 == 0
                val inner = r - sw / 2f - (if (long) 14.dp else 8.dp).toPx()
                val outer = r - sw / 2f - 4.dp.toPx()
                drawLine(
                    tickColor.copy(alpha = if (long) 0.7f else 0.35f),
                    Offset(c.x + inner * cos(rad).toFloat(), c.y + inner * sin(rad).toFloat()),
                    Offset(c.x + outer * cos(rad).toFloat(), c.y + outer * sin(rad).toFloat()),
                    strokeWidth = (if (long) 2.5.dp else 1.5.dp).toPx(),
                    cap = StrokeCap.Round
                )
            }

            val fullLaps = minutes / 60
            val rest = minutes % 60
            // Các vòng đã đủ 60 phút: vòng đầy, đậm dần theo số giờ
            if (fullLaps > 0) {
                drawCircle(color.copy(alpha = (0.35f + 0.2f * (fullLaps - 1)).coerceAtMost(0.75f)), radius = r, center = c, style = Stroke(sw))
            }
            // Phần lẻ của vòng hiện tại
            val sweep = if (rest == 0 && fullLaps > 0) 360f else rest * 6f
            drawArc(color, startAngle = -90f, sweepAngle = sweep, useCenter = false,
                topLeft = tl, size = arcSize, style = Stroke(sw, cap = StrokeCap.Round))

            // Núm kéo ở đầu cung
            val endRad = Math.toRadians((-90f + sweep).toDouble())
            val knob = Offset(c.x + r * cos(endRad).toFloat(), c.y + r * sin(endRad).toFloat())
            drawCircle(Color.White, radius = sw * 0.75f, center = knob)
            drawCircle(knobColor, radius = sw * 0.75f, center = knob, style = Stroke(3.dp.toPx()))
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatDuration(minutes),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (minutes >= 60) "kéo tiếp để thêm giờ" else "kéo vòng · 1 vòng = 60 phút",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun formatDuration(min: Int): String {
    val h = min / 60
    val m = min % 60
    return when {
        h == 0 -> "$m phút"
        m == 0 -> "$h giờ"
        else -> "${h}g ${m}p"
    }
}
