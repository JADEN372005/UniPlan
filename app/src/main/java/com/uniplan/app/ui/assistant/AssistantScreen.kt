package com.uniplan.app.ui.assistant

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uniplan.app.data.ai.AiAction
import com.uniplan.app.ui.components.AppIcons
import com.uniplan.app.ui.components.IconTile
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.theme.*
import com.uniplan.app.util.VietnameseText
import java.time.LocalDateTime
import java.util.Locale

@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    onBack: () -> Unit,
    startWithVoice: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    // ── Nhận dạng giọng nói (tiếng Việt) qua dịch vụ có sẵn của Android ──
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) viewModel.send(spoken, viaVoice = true)
        }
    }
    val startVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói yêu cầu của bạn…")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Máy chưa có dịch vụ nhận dạng giọng nói (cần ứng dụng Google).", Toast.LENGTH_LONG).show()
        }
    }

    // ── Đọc to câu trả lời (Text-to-Speech) ──
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.setLanguage(Locale.forLanguageTag("vi-VN"))
                tts.value = engine
            }
        }
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }
    LaunchedEffect(state.pendingSpeech) {
        val text = state.pendingSpeech ?: return@LaunchedEffect
        tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "uniplan-reply")
        viewModel.speechConsumed()
    }

    LaunchedEffect(Unit) {
        if (startWithVoice && state.hasKey) startVoice()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // ── Thanh trên ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Quay lại", onBack)
            Spacer(Modifier.width(12.dp))
            IconTile(
                icon = Icons.Rounded.AutoAwesome,
                color = MaterialTheme.colorScheme.primaryContainer,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 40.dp,
                corner = 14.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Trợ lý UniPlan", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        state.isThinking -> "Đang xử lý…"
                        state.autoApply -> "Ra lệnh là làm ngay · có Hoàn tác"
                        else -> "Hỏi trước khi thêm"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.hasKey) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Tuỳ chọn")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Tự thực hiện lệnh") },
                            leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                            trailingIcon = { Checkbox(checked = state.autoApply, onCheckedChange = null) },
                            onClick = { viewModel.setAutoApply(!state.autoApply) }
                        )
                        DropdownMenuItem(
                            text = { Text("Đọc to câu trả lời") },
                            leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
                            trailingIcon = { Checkbox(checked = state.speakReplies, onCheckedChange = null) },
                            onClick = { viewModel.setSpeakReplies(!state.speakReplies) }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Cuộc trò chuyện mới") },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                            onClick = { menuOpen = false; viewModel.clearChat() }
                        )
                        DropdownMenuItem(
                            text = { Text("Đổi API key") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            onClick = { menuOpen = false; viewModel.resetKey() }
                        )
                    }
                }
            }
        }

        if (!state.hasKey) {
            KeySetup(onSave = viewModel::saveKey)
            return@Column
        }

        val listState = rememberLazyListState()
        LaunchedEffect(state.messages.size, state.isThinking) {
            val count = state.messages.size + (if (state.isThinking) 1 else 0)
            if (count > 0) listState.animateScrollToItem(count - 1)
        }

        Box(modifier = Modifier.weight(1f)) {
            if (state.messages.isEmpty()) {
                EmptyChat(
                    suggestions = viewModel.suggestions,
                    onPick = { viewModel.send(it) },
                    onVoice = startVoice
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.messages, key = { it.id }) { m ->
                        val isLast = m.id == state.messages.lastOrNull()?.id
                        MessageBubble(
                            message = m,
                            showQuickReplies = isLast && !state.isThinking,
                            onQuickReply = { viewModel.send(it) },
                            onApply = { idx -> viewModel.applyAction(m.id, idx) },
                            onUndo = { idx -> viewModel.undoAction(m.id, idx) },
                            onApplyAll = { viewModel.applyAll(m.id) }
                        )
                    }
                    if (state.isThinking) item(key = "thinking") { ThinkingBubble() }
                }
            }
        }

        // ── Ô nhập: gõ hoặc bấm mic ──
        var input by remember { mutableStateOf("") }
        val sendNow = {
            if (input.isNotBlank()) {
                viewModel.send(input)
                input = ""
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ra lệnh hoặc hỏi về lịch…") },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendNow() }),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            val hasText = input.isNotBlank()
            Surface(
                onClick = { if (hasText) sendNow() else startVoice() },
                enabled = !state.isThinking,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                        contentDescription = if (hasText) "Gửi" else "Nói"
                    )
                }
            }
        }
    }
}

@Composable
private fun KeySetup(onSave: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(20.dp)
    ) {
        IconTile(icon = Icons.Rounded.Key, color = PastelButter, size = 48.dp, corner = 16.dp)
        Spacer(Modifier.height(12.dp))
        Text("Kết nối Google Gemini", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "1. Mở aistudio.google.com/apikey.\n2. Đăng nhập Google → \"Create API key\" → sao chép.\n3. Dán vào ô bên dưới và bấm Lưu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text("API key") },
            placeholder = { Text("AIza…") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onSave(key) }, enabled = key.length >= 20, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Text("Lưu và bắt đầu")
        }
    }
}

@Composable
private fun EmptyChat(suggestions: List<String>, onPick: (String) -> Unit, onVoice: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    onClick = onVoice,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(96.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Nói", modifier = Modifier.size(44.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Chạm để nói", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ví dụ: \"Thêm bài tập Giải tích hạn thứ 6, ưu tiên cao\" hoặc \"Xếp lịch ôn thi tối nay\". Mình sẽ làm ngay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            Text("Hoặc thử:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(suggestions) { s ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onPick(s) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(s, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    showQuickReplies: Boolean,
    onQuickReply: (String) -> Unit,
    onApply: (Int) -> Unit,
    onUndo: (Int) -> Unit,
    onApplyAll: () -> Unit
) {
    val isUser = message.fromUser
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isUser && message.viaVoice) {
                Icon(Icons.Rounded.Mic, contentDescription = "Nói", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 22.dp, topEnd = 22.dp,
                            bottomStart = if (isUser) 22.dp else 6.dp,
                            bottomEnd = if (isUser) 6.dp else 22.dp
                        )
                    )
                    .background(
                        when {
                            isUser -> MaterialTheme.colorScheme.onBackground
                            message.isError -> PastelRose
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        isUser -> MaterialTheme.colorScheme.background
                        message.isError -> OnPastel
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
        // Câu trả lời nhanh khi trợ lý đang hỏi lại (hội thoại hai chiều)
        if (!isUser && showQuickReplies && message.quickReplies.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 340.dp)
            ) {
                message.quickReplies.forEach { q ->
                    Text(
                        q,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { onQuickReply(q) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        if (message.actions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Column(modifier = Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                message.actions.forEachIndexed { idx, a ->
                    ActionCard(a, onApply = { onApply(idx) }, onUndo = { onUndo(idx) })
                }
                if (message.actions.size > 1 && message.actions.any { it.state == ActionState.PENDING }) {
                    TextButton(onClick = onApplyAll) { Text("Thực hiện tất cả") }
                }
            }
        }
    }
}

private data class CardInfo(val icon: ImageVector, val color: Color, val title: String, val detail: String)

private fun describe(action: AiAction): CardInfo {
    val now = LocalDateTime.now()
    return when (action) {
        is AiAction.CreateTask -> CardInfo(
            Icons.Rounded.TaskAlt, PastelButter, action.title,
            "Nhiệm vụ · " + (action.dueAt?.let { "hạn ${VietnameseText.relativeDue(it, now)}" } ?: "không có hạn") +
                (if (action.subtasks.isNotEmpty()) " · ${action.subtasks.size} bước" else "")
        )
        is AiAction.CreateBlock -> CardInfo(
            AppIcons.blockCategory(action.category), PastelMint, action.title,
            "Khối thời gian · ${VietnameseText.dayShort(action.date.dayOfWeek.value)} ${VietnameseText.shortDate(action.date)}, " +
                "${VietnameseText.time(action.start)}–${VietnameseText.time(action.end)}"
        )
        is AiAction.CreateExam -> CardInfo(
            AppIcons.exam, PastelRose, "Thi ${action.examType} · ${action.subjectName}",
            "Lịch thi · ${VietnameseText.relativeDue(action.startAt, now)} · ${action.durationMin} phút" +
                (action.room?.let { " · phòng $it" } ?: "")
        )
        is AiAction.CreateSubject -> CardInfo(
            Icons.Rounded.School, PastelSky, "Môn mới: ${action.name}",
            listOfNotNull(
                "Môn học",
                action.code,
                action.credits?.let { "$it tín chỉ" },
                action.teacher?.let { "GV $it" }
            ).joinToString(" · ")
        )
        is AiAction.CreateClass -> CardInfo(
            Icons.Rounded.EventAvailable, PastelSky, "Buổi học · ${action.subjectName}",
            (if (action.date != null) "${VietnameseText.dayShort(action.date.dayOfWeek.value)} ${VietnameseText.shortDate(action.date)} (một buổi)"
            else "Hàng tuần ${VietnameseText.dayLabel(action.dayOfWeek ?: 1)}") +
                ", ${VietnameseText.time(action.start)}–${VietnameseText.time(action.end)}" +
                (action.room?.let { " · phòng $it" } ?: "")
        )
        is AiAction.CompleteTask -> CardInfo(
            Icons.Rounded.CheckCircle, PastelSky, action.title.ifBlank { "Nhiệm vụ #${action.taskId}" }, "Đánh dấu hoàn thành"
        )
        is AiAction.RescheduleTask -> CardInfo(
            Icons.Rounded.EventRepeat, PastelLilac, action.title.ifBlank { "Nhiệm vụ #${action.taskId}" },
            "Dời hạn → ${VietnameseText.relativeDue(action.newDueAt, now)}"
        )
    }
}

@Composable
private fun ActionCard(item: ActionUi, onApply: () -> Unit, onUndo: () -> Unit) {
    val info = describe(item.action)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(info.color)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = info.icon, color = Color.White.copy(alpha = 0.6f), size = 38.dp, corner = 12.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(info.title, style = MaterialTheme.typography.titleSmall, color = OnPastel, maxLines = 2)
                Text(info.detail, style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f))
            }
            Spacer(Modifier.width(8.dp))
            when (item.state) {
                ActionState.SAVING -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = OnPastel)
                ActionState.ADDED -> Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = OnPastel, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Xong", style = MaterialTheme.typography.labelLarge, color = OnPastel)
                    }
                    if (item.undo != null) {
                        Text(
                            "Hoàn tác",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnPastel.copy(alpha = 0.8f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onUndo)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                else -> Text(
                    when (item.state) {
                        ActionState.FAILED -> "Thử lại"
                        ActionState.UNDONE -> "Làm lại"
                        else -> "Thực hiện"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OnPastel)
                        .clickable(onClick = onApply)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        if (item.state == ActionState.FAILED && item.error != null) {
            Text(item.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
        }
        if (item.state == ActionState.UNDONE) {
            Text("Đã hoàn tác", style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.7f), modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun ThinkingBubble() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text("Đang xem lịch và xử lý…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
