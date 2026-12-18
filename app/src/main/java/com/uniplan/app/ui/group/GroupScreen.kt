package com.uniplan.app.ui.group

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.uniplan.app.data.group.CommonSlot
import com.uniplan.app.data.plan.hhmm
import com.uniplan.app.ui.components.IconTile
import com.uniplan.app.ui.components.PillChip
import com.uniplan.app.ui.components.SoftIconButton
import com.uniplan.app.ui.components.TiimoHeader
import com.uniplan.app.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dm = DateTimeFormatter.ofPattern("dd/MM")
private val dowVi = listOf("", "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")

private fun qrBitmap(text: String, size: Int = 640): ImageBitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L)
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val px = IntArray(size * size) { i -> if (m.get(i % size, i / size)) 0xFF26233A.toInt() else 0xFFFFFFFF.toInt() }
    Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

@Composable
fun GroupScreen(viewModel: GroupViewModel, onBack: () -> Unit) {
    val ui by viewModel.ui.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    var showPaste by remember { mutableStateOf(false) }
    var meetingFor by remember { mutableStateOf<CommonSlot?>(null) }
    val qr = remember(ui.myCode) { if (ui.myCode.isBlank()) null else qrBitmap(ui.myCode) }

    LaunchedEffect(ui.message) {
        ui.message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); viewModel.consumeMessage() }
    }

    fun scan() {
        val opts = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, opts).startScan()
            .addOnSuccessListener { b -> b.rawValue?.let { viewModel.addCode(it) } }
            .addOnFailureListener {
                Toast.makeText(context, "Không mở được trình quét — hãy dùng \"Dán mã\"", Toast.LENGTH_LONG).show()
            }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        TiimoHeader(
            title = "Rảnh chung",
            subtitle = "Tìm giờ cả nhóm cùng trống",
            leading = { SoftIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", onBack) }
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.navigationBarsPadding()
        ) {
            // ── Mã lịch của tôi ──
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(PastelLilac).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OutlinedTextField(
                        value = ui.state.myName,
                        onValueChange = viewModel::setName,
                        label = { Text("Tên hiển thị của bạn") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus(); viewModel.commitName() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    if (qr != null) {
                        Image(qr, contentDescription = "Mã QR lịch bận của bạn",
                            modifier = Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color.White).padding(8.dp))
                    } else {
                        CircularProgressIndicator()
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Mã chỉ chứa các khoảng BẬN 14 ngày tới — không có tên môn hay phòng học.",
                        style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Lịch bận của ${ui.state.myName.ifBlank { "mình" }} (mở UniPlan → Rảnh chung → Dán mã):\n${ui.myCode}")
                            }
                            context.startActivity(Intent.createChooser(send, "Gửi mã lịch"))
                        }) { Icon(Icons.Rounded.Share, null); Spacer(Modifier.width(6.dp)); Text("Gửi mã") }
                        FilledTonalButton(onClick = {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(ui.myCode))
                            Toast.makeText(context, "Đã chép mã", Toast.LENGTH_SHORT).show()
                        }) { Icon(Icons.Rounded.ContentCopy, null); Spacer(Modifier.width(6.dp)); Text("Chép") }
                    }
                }
            }

            // ── Thành viên ──
            item {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Thành viên (${ui.state.members.size + 1})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    SoftIconButton(Icons.Rounded.QrCodeScanner, "Quét mã QR", { scan() })
                    Spacer(Modifier.width(8.dp))
                    SoftIconButton(Icons.Rounded.ContentPaste, "Dán mã", { showPaste = true })
                }
            }
            item { MemberRow(ui.state.myName.ifBlank { "Bạn" } + " (bạn)", null, onRemove = null) }
            items(ui.state.members, key = { it.n }) { m ->
                MemberRow(m.n, "từ ${LocalDate.parse(m.s).format(dm)} · ${m.b.size} khoảng bận", onRemove = { viewModel.removeMember(m) })
            }
            if (ui.state.members.isEmpty()) {
                item {
                    Text(
                        "Nhờ bạn cùng nhóm mở UniPlan → Rảnh chung, rồi quét mã QR của họ (hoặc dán mã họ gửi qua Zalo/Messenger).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── Kết quả ──
            item {
                Text("Giờ rảnh chung", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90, 120).forEach { m ->
                        PillChip(text = if (m < 60) "≥ ${m}p" else "≥ ${m / 60}g${if (m % 60 > 0) "${m % 60}" else ""}",
                            selected = ui.state.minLen == m, onClick = { viewModel.setMinLen(m) })
                    }
                }
            }
            if (ui.slots.isEmpty()) {
                item {
                    Text(
                        if (ui.state.members.isEmpty()) "Thêm ít nhất một thành viên để tìm giờ chung."
                        else "Không có khoảng nào cả nhóm cùng trống đủ lâu trong 14 ngày tới.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val byDay = ui.slots.groupBy { it.date }
                byDay.forEach { (date, slots) ->
                    item(key = "d$date") {
                        Text(dayTitle(date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(slots, key = { "s${it.date}-${it.span.start}" }) { s -> SlotRow(s) { meetingFor = s } }
                }
            }
        }
    }

    if (showPaste) PasteDialog(onDismiss = { showPaste = false }, onAdd = { if (viewModel.addCode(it)) showPaste = false })

    meetingFor?.let { slot ->
        AlertDialog(
            onDismissRequest = { meetingFor = null },
            title = { Text("Đặt lịch họp nhóm") },
            text = { Text("${dayTitle(slot.date)}, bắt đầu ${slot.span.start.hhmm()}. Họp trong bao lâu?") },
            confirmButton = {
                Row {
                    listOf(60, 90, 120).filter { it <= slot.span.length }.forEach { m ->
                        TextButton(onClick = { viewModel.createMeeting(slot, m); meetingFor = null }) { Text(if (m == 60) "1 giờ" else if (m == 90) "1g30" else "2 giờ") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { meetingFor = null }) { Text("Huỷ") } }
        )
    }
}

private fun dayTitle(d: LocalDate): String {
    val today = LocalDate.now()
    val rel = when (d) { today -> "Hôm nay · "; today.plusDays(1) -> "Ngày mai · "; else -> "" }
    return rel + dowVi[d.dayOfWeek.value] + " " + d.format(dm)
}

@Composable
private fun MemberRow(name: String, sub: String?, onRemove: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(PastelSky), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = OnPastel)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Xoá") }
    }
}

@Composable
private fun SlotRow(s: CommonSlot, onMeet: () -> Unit) {
    val len = s.span.length
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PastelMint).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon = Icons.Rounded.Groups, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f), size = 38.dp, corner = 12.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${s.span.start.hhmm()} – ${s.span.end.hhmm()}", style = MaterialTheme.typography.titleMedium, color = OnPastel, fontWeight = FontWeight.SemiBold)
            Text("Trống ${len / 60}g${if (len % 60 > 0) "${len % 60}p" else ""} · ${s.people} người", style = MaterialTheme.typography.bodySmall, color = OnPastel.copy(alpha = 0.75f))
        }
        TextButton(onClick = onMeet) { Text("Đặt họp", color = OnPastel) }
    }
}

@Composable
private fun PasteDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dán mã lịch của bạn bè") },
        text = {
            Column {
                OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text("UNIPLAN1:…") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { clipboard.getText()?.text?.let { text = it } }) { Text("Dán từ bộ nhớ tạm") }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(Regex("UNIPLAN1:[A-Za-z0-9_\\-]+").find(text)?.value ?: text) }, enabled = text.isNotBlank()) { Text("Thêm") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } }
    )
}
