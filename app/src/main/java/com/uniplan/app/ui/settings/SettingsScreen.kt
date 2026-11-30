package com.uniplan.app.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToSemesters: () -> Unit,
    onNavigateToSubjects: () -> Unit,
    onNavigateToPeriods: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToNotes: () -> Unit = {},
    onNavigateToAchievements: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Cài đặt") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsCategoryHeader("Dữ liệu & Cấu hình")

            SettingsItem(icon = Icons.Default.DateRange, title = "Quản lý học kỳ", onClick = onNavigateToSemesters)
            SettingsItem(icon = Icons.Default.Book, title = "Danh sách môn học", onClick = onNavigateToSubjects)
            SettingsItem(icon = Icons.Default.Schedule, title = "Khung giờ tiết học", onClick = onNavigateToPeriods)
            SettingsItem(icon = Icons.Default.Note, title = "Ghi chú bài giảng", onClick = onNavigateToNotes)
            SettingsItem(icon = Icons.Default.EmojiEvents, title = "Thành tựu & Huy hiệu", onClick = onNavigateToAchievements)
            SettingsItem(icon = Icons.Default.Notifications, title = "Cài đặt nhắc nhở", onClick = onNavigateToReminders)

            HorizontalDivider()
            SettingsCategoryHeader("Giao diện & Chủ đề")

            var themeExpanded by remember { mutableStateOf(false) }
            ListItem(
                leadingContent = { Icon(Icons.Default.Palette, contentDescription = null) },
                headlineContent = { Text("Chế độ hiển thị") },
                supportingContent = {
                    Text(
                        when (state.themeMode) {
                            "LIGHT" -> "Sáng"
                            "DARK" -> "Tối"
                            else -> "Theo hệ thống"
                        }
                    )
                },
                modifier = Modifier.clickable { themeExpanded = true }
            )

            if (themeExpanded) {
                AlertDialog(
                    onDismissRequest = { themeExpanded = false },
                    title = { Text("Chọn chế độ hiển thị") },
                    text = {
                        Column {
                            listOf("SYSTEM" to "Theo hệ thống", "LIGHT" to "Sáng", "DARK" to "Tối").forEach { (key, label) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.setThemeMode(key); themeExpanded = false }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = state.themeMode == key, onClick = {
                                        viewModel.setThemeMode(key); themeExpanded = false
                                    })
                                    Spacer(Modifier.width(8.dp))
                                    Text(label)
                                }
                            }
                        }
                    },
                    confirmButton = {}
                )
            }

            // Accent Color Picker
            ListItem(
                leadingContent = { Icon(Icons.Default.ColorLens, contentDescription = null) },
                headlineContent = { Text("Màu chủ đạo (Tiimo Pastel)") },
                supportingContent = {
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val accents = listOf(
                            "CORAL" to Color(0xFFFF6F61),
                            "TEAL" to Color(0xFF26A69A),
                            "LAVENDER" to Color(0xFFAB47BC),
                            "MINT" to Color(0xFF4CAF50),
                            "BLUE" to Color(0xFF42A5F5)
                        )
                        accents.forEach { (key, color) ->
                            val selected = state.accentColor == key
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { viewModel.setAccentColor(key) }
                            )
                        }
                    }
                }
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    leadingContent = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    headlineContent = { Text("Dynamic Color (Material You)") },
                    supportingContent = { Text("Lấy màu từ hình nền hệ thống") },
                    trailingContent = {
                        Switch(
                            checked = state.dynamicColor,
                            onCheckedChange = { viewModel.setDynamicColor(it) }
                        )
                    }
                )
            }

            HorizontalDivider()
            SettingsCategoryHeader("Hệ thống")
            SettingsItem(icon = Icons.Default.Backup, title = "Sao lưu & Khôi phục", onClick = onNavigateToBackup)

            HorizontalDivider()
            SettingsCategoryHeader("Giới thiệu")
            ListItem(
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                headlineContent = { Text("UniPlan") },
                supportingContent = { Text("Phiên bản 2.0 (Full Features)") }
            )
        }
    }
}

@Composable
fun SettingsCategoryHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable { onClick() }
    )
}
