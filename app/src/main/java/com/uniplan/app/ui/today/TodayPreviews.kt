package com.uniplan.app.ui.today

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uniplan.app.data.local.db.TaskEntity
import com.uniplan.app.domain.model.MoodLevel
import com.uniplan.app.domain.model.Priority
import com.uniplan.app.ui.theme.UniPlanTheme
import java.time.LocalDateTime

// Xem nhanh các thành phần của màn Hôm nay trong Android Studio (tab Split/Design),
// không cần chạy app hay có dữ liệu thật.

@Composable
private fun PreviewBox(content: @Composable () -> Unit) {
    UniPlanTheme {
        Surface { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() } }
    }
}

@Preview(name = "Sáng", showBackground = true)
@Preview(name = "Tối", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HeaderPreview() = PreviewBox {
    AssistantBar(onClick = {}, onVoice = {})
    SoftBanner(
        icon = Icons.Filled.Warning,
        title = "Bạn có vẻ mệt mỏi",
        message = "3 ngày liền chọn \"Mệt mỏi\". Hãy dành thời gian nghỉ ngơi nhé.",
        color = Color(0xFFFF8A65),
        actionLabel = "Xem lịch sử",
        onAction = {}
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryTile(Icons.Filled.CheckCircle, "Việc xong", "3/5", Color(0xFF81C784), Modifier.weight(1f)) {}
        SummaryTile(Icons.Filled.Timer, "Tập trung", "75 phút", Color(0xFF64B5F6), Modifier.weight(1f)) {}
    }
}

@Preview(showBackground = true)
@Composable
private fun MoodPreview() = PreviewBox {
    MoodCheckIn(selected = MoodLevel.FOCUSED, onSelect = {}, onHistory = {})
}

@Preview(showBackground = true)
@Composable
private fun TodoRowPreview() = PreviewBox {
    val now = LocalDateTime.of(2026, 12, 1, 9, 0)
    TodoRow(
        task = TaskEntity(
            id = 1, title = "Nộp báo cáo Android", dueAt = now.plusHours(20).toString(),
            priority = Priority.HIGH, createdAt = 0, updatedAt = 0
        ),
        now = now, onClick = {}, onDone = {}, onFocus = {}
    )
}
