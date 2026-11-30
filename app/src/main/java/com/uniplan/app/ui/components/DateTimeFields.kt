package com.uniplan.app.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniplan.app.util.VietnameseText
import java.time.LocalDate
import java.time.LocalTime

/** Ô chọn ngày: chạm để mở lịch chọn ngày của hệ thống. */
@Composable
fun DatePickerField(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    PickerFieldBox(
        label = label,
        icon = Icons.Rounded.CalendarMonth,
        value = "${VietnameseText.dayShort(date.dayOfWeek.value)}, ${VietnameseText.shortDate(date)}/${date.year}",
        modifier = modifier,
        onClick = {
            DatePickerDialog(
                context,
                { _, y, m, d -> onDateChange(LocalDate.of(y, m + 1, d)) },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).show()
        }
    )
}

/** Ô chọn giờ: chạm để mở đồng hồ chọn giờ (24h). */
@Composable
fun TimePickerField(
    label: String,
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    PickerFieldBox(
        label = label,
        icon = Icons.Rounded.Schedule,
        value = VietnameseText.time(time),
        modifier = modifier,
        onClick = {
            TimePickerDialog(
                context,
                { _, h, m -> onTimeChange(LocalTime.of(h, m)) },
                time.hour, time.minute, true
            ).show()
        }
    )
}

@Composable
private fun PickerFieldBox(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}
