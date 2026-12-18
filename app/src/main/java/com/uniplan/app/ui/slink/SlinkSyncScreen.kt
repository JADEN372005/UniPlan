package com.uniplan.app.ui.slink

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.uniplan.app.data.slink.PlannedExam
import com.uniplan.app.data.slink.PlannedSession
import com.uniplan.app.data.slink.SlinkSyncPlan
import com.uniplan.app.domain.model.ClassType
import com.uniplan.app.domain.model.WeekPattern
import com.uniplan.app.ui.components.IconTile
import com.uniplan.app.ui.components.PillChip
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.components.TiimoHeader
import com.uniplan.app.ui.theme.*
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter

private const val SLINK_URL = "https://slink.ptit.edu.vn/calendar"

/** Đọc access token OIDC mà S-Link lưu trong sessionStorage (chỉ khi còn hạn). */
private const val TOKEN_JS = """(function(){try{
var k=Object.keys(sessionStorage).find(function(x){return x.indexOf('oidc.user:')===0});
if(!k)return '';var o=JSON.parse(sessionStorage.getItem(k));
if(!o||!o.access_token)return '';
if(o.expires_at&&o.expires_at*1000<Date.now()+60000)return '';
return o.access_token+'|'+(o.refresh_token||'');}catch(e){return ''}})()"""

@Composable
fun SlinkSyncScreen(
    viewModel: SlinkSyncViewModel,
    onBack: () -> Unit,
    onFinished: () -> Unit
) {
    val step by viewModel.step.collectAsState()

    BackHandler(enabled = step is SlinkStep.Preview || step is SlinkStep.Error) { viewModel.backToLogin() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TiimoHeader(
            title = "Đồng bộ S-Link",
            subtitle = when (step) {
                is SlinkStep.Login -> "Đăng nhập tài khoản PTIT của bạn"
                is SlinkStep.Preview -> "Kiểm tra rồi nhập vào lịch"
                else -> "slink.ptit.edu.vn"
            },
            leading = { SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", onBack) }
        )

        when (val s = step) {
            is SlinkStep.Login -> LoginPane(onToken = viewModel::onToken)
            is SlinkStep.Loading -> CenterMessage(loading = true, title = s.message)
            is SlinkStep.Importing -> CenterMessage(loading = true, title = "Đang thêm vào lịch…")
            is SlinkStep.Error -> CenterMessage(
                loading = false,
                icon = Icons.Rounded.CloudOff,
                title = "Chưa đồng bộ được",
                message = s.message,
                actionLabel = if (s.needLogin) "Đăng nhập lại" else "Thử lại",
                onAction = if (s.needLogin) viewModel::backToLogin else viewModel::retry
            )
            is SlinkStep.Preview -> PreviewPane(
                state = s,
                onSelectTerm = viewModel::selectTerm,
                onIncludeExams = viewModel::setIncludeExams,
                onImport = viewModel::import
            )
            is SlinkStep.Done -> CenterMessage(
                loading = false,
                icon = Icons.Rounded.CheckCircle,
                title = "Đã đồng bộ xong!",
                message = buildString {
                    append("Đã thêm ${s.result.sessions} lịch học lặp hàng tuần")
                    if (s.result.subjects > 0) append(", ${s.result.subjects} môn mới")
                    if (s.result.exams > 0) append(", ${s.result.exams} lịch thi")
                    append(" vào ${s.result.semesterName}.")
                },
                actionLabel = "Xem lịch",
                onAction = onFinished
            )
        }
    }
}

// ───────────────────────── Đăng nhập (WebView) ─────────────────────────

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LoginPane(onToken: (String, String?) -> Unit) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var onSlink by remember { mutableStateOf(false) }
    val tokenCallback by rememberUpdatedState(onToken)

    // Khi đã quay về slink.ptit.edu.vn: hỏi token định kỳ cho tới khi có.
    LaunchedEffect(webView, onSlink) {
        val wv = webView ?: return@LaunchedEffect
        while (onSlink) {
            delay(1200)
            wv.evaluateJavascript(TOKEN_JS) { raw ->
                val t = raw?.trim()?.removeSurrounding("\"").orEmpty()
                if (t.startsWith("eyJ")) {
                    val access = t.substringBefore('|')
                    val refresh = t.substringAfter('|', "").takeIf { it.startsWith("eyJ") }
                    tokenCallback(access, refresh)
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(PastelSky)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = OnPastel, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Bạn đăng nhập trực tiếp trên trang của PTIT. UniPlan không lưu mật khẩu, chỉ đọc lịch học và lịch thi.",
                style = MaterialTheme.typography.bodySmall,
                color = OnPastel,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                LinearProgressIndicator(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)))
            } else {
                Spacer(Modifier.weight(1f))
            }
            TextButton(onClick = {
                // Đăng nhập tài khoản khác: xoá phiên cũ
                CookieManager.getInstance().removeAllCookies(null)
                WebStorage.getInstance().deleteAllData()
                webView?.clearHistory()
                webView?.loadUrl(SLINK_URL)
            }) { Text("Đổi tài khoản") }
        }
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    // Google chặn đăng nhập trong WebView ("disallowed_useragent") → bỏ dấu "; wv"
                    settings.userAgentString = settings.userAgentString.replace("; wv", "")
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loading = true
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                            onSlink = url?.startsWith("https://slink.ptit.edu.vn") == true
                        }
                    }
                    loadUrl(SLINK_URL)
                    webView = this
                }
            },
            onRelease = { it.stopLoading(); it.destroy() }
        )
    }
}

// ───────────────────────── Xem trước ─────────────────────────

private val dayNames = listOf("", "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")
private val dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val dm = DateTimeFormatter.ofPattern("dd/MM")
private val hm = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun PreviewPane(
    state: SlinkStep.Preview,
    onSelectTerm: (com.uniplan.app.data.slink.SlinkTerm) -> Unit,
    onIncludeExams: (Boolean) -> Unit,
    onImport: () -> Unit
) {
    val plan = state.plan
    val bySubject = plan.sessions.groupBy { it.subjectCode }
    val newExams = if (state.includeExams) plan.newExams else 0
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.terms.size > 1) {
                item {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.terms.forEach { t ->
                            PillChip(text = t.label, selected = t.code == plan.term.code, onClick = { onSelectTerm(t) })
                        }
                    }
                }
            }
            item { SemesterCard(plan) }
            item {
                Text(
                    "Lịch học · ${plan.subjects.size} môn",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(plan.subjects, key = { it.code }) { subj ->
                SubjectCard(
                    name = subj.name,
                    meta = listOfNotNull(subj.code, subj.credits?.let { "$it TC" }, subj.teacher).joinToString(" · "),
                    isNew = subj.existingId == null,
                    sessions = bySubject[subj.code].orEmpty()
                )
            }
            if (plan.exams.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Lịch thi sắp tới · ${plan.exams.size}", style = MaterialTheme.typography.titleMedium)
                            Text("Lấy từ hệ thống khảo thí", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = state.includeExams, onCheckedChange = onIncludeExams)
                    }
                }
                items(plan.exams, key = { "${it.subjectCode}-${it.examType}-${it.start}" }) { e ->
                    ExamRow(e, enabled = state.includeExams)
                }
            }
        }

        // ── Nút nhập ──
        Surface(shadowElevation = 6.dp, color = MaterialTheme.colorScheme.background) {
            val nothing = plan.newSessions == 0 && newExams == 0
            Button(
                onClick = onImport,
                enabled = !nothing,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp)
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (nothing) "Lịch đã cập nhật đầy đủ"
                    else buildString {
                        append("Nhập ${plan.newSessions} lịch học")
                        if (newExams > 0) append(" · $newExams lịch thi")
                    }
                )
            }
        }
    }
}

@Composable
private fun SemesterCard(plan: SlinkSyncPlan) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(PastelLilac)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon = Icons.Rounded.School, color = Color.White.copy(alpha = 0.6f), size = 44.dp, corner = 14.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.semesterName, style = MaterialTheme.typography.titleMedium, color = OnPastel)
            Text(
                "${plan.semesterStart.format(dmy)} – ${plan.semesterEnd.format(dmy)} · ${plan.totalWeeks} tuần · ${plan.term.lessons.size} buổi",
                style = MaterialTheme.typography.bodySmall,
                color = OnPastel.copy(alpha = 0.8f)
            )
            if (plan.term.skippedOnline > 0) {
                Text(
                    "Bỏ qua ${plan.term.skippedOnline} bài tự học online trên LMS (không có giờ cố định)",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnPastel.copy(alpha = 0.8f)
                )
            }
            Text(
                if (plan.existingSemesterId != null) "Thêm vào học kỳ hiện tại, bỏ qua buổi đã có"
                else "Sẽ tạo học kỳ mới và đặt làm học kỳ hiện tại",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = OnPastel
            )
        }
    }
}

@Composable
private fun SubjectCard(name: String, meta: String, isNew: Boolean, sessions: List<PlannedSession>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isNew) Tag("Môn mới", PastelMint)
        }
        if (meta.isNotBlank()) {
            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        sessions.forEach { s ->
            Row(
                modifier = Modifier.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (s.type == ClassType.LECTURE) Icons.Rounded.Schedule else Icons.Rounded.Science,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${dayNames[s.dayOfWeek]} · ${s.start.format(hm)}–${s.end.format(hm)}" +
                        (s.room?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    weekText(s),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (s.alreadyExists) {
                    Spacer(Modifier.width(6.dp))
                    Tag("đã có", PastelSand)
                }
            }
        }
    }
}

private fun weekText(s: PlannedSession): String {
    val range = if (s.weekFrom == s.weekTo) "tuần ${s.weekFrom}" else "tuần ${s.weekFrom}–${s.weekTo}"
    return when (s.pattern) {
        WeekPattern.ALL -> range
        WeekPattern.ODD -> "$range (lẻ)"
        WeekPattern.EVEN -> "$range (chẵn)"
    }
}

@Composable
private fun ExamRow(e: PlannedExam, enabled: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) PastelPeach else MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp)) {
            Text(e.start.format(dm), style = MaterialTheme.typography.titleSmall, color = OnPastel)
            Text(e.start.format(hm), style = MaterialTheme.typography.labelSmall, color = OnPastel.copy(alpha = 0.75f))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.subjectName, style = MaterialTheme.typography.bodyMedium, color = OnPastel, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(e.examType, "${e.durationMin} phút", e.room).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = OnPastel.copy(alpha = 0.75f)
            )
        }
        if (e.alreadyExists) Tag("đã có", PastelSand)
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = OnPastel,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun CenterMessage(
    loading: Boolean,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    message: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (loading) CircularProgressIndicator()
        else if (icon != null) IconTile(icon = icon, color = PastelMint, size = 72.dp, corner = 24.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(24.dp)) { Text(actionLabel) }
        }
    }
}
