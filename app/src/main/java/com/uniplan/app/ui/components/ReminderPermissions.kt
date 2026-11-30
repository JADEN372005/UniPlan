package com.uniplan.app.ui.components

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

object ReminderPermissions {
    fun notificationsGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Android 12+ cần người dùng cho phép "Báo thức & lời nhắc" để báo đúng phút. */
    fun exactAlarmsGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
}

/** Trạng thái quyền, tự cập nhật mỗi khi người dùng quay lại app (ví dụ sau khi mở Cài đặt hệ thống). */
@Composable
private fun rememberPermissionState(): Pair<Boolean, Boolean> {
    val context = LocalContext.current
    var notif by remember { mutableStateOf(ReminderPermissions.notificationsGranted(context)) }
    var exact by remember { mutableStateOf(ReminderPermissions.exactAlarmsGranted(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notif = ReminderPermissions.notificationsGranted(context)
                exact = ReminderPermissions.exactAlarmsGranted(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return notif to exact
}

/** Thẻ nhắc cấp quyền; không hiện gì khi đã đủ quyền. */
@Composable
fun ReminderPermissionCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val (notifGranted, exactGranted) = rememberPermissionState()
    if (notifGranted && exactGranted) return

    val requestNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Đã từ chối hẳn → hệ thống không hỏi nữa, mở trang cài đặt thông báo của app
        if (!granted) context.startActivity(appNotificationSettings(context))
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cần cấp quyền để nhắc nhở hoạt động", style = MaterialTheme.typography.titleSmall)
            if (!notifGranted) {
                PermissionRow("Hiển thị thông báo", "Không có quyền này, mọi lời nhắc sẽ bị ẩn.") {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        requestNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            if (!exactGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PermissionRow("Báo thức đúng giờ", "Nếu tắt, lời nhắc có thể đến trễ vài phút.") {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, hint: String, onGrant: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onGrant) { Text("Cho phép") }
    }
}

/** Xin quyền thông báo một lần duy nhất (lần đầu vào màn Hôm nay), không làm phiền nếu người dùng đã từ chối. */
@Composable
fun AskNotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("uniplan_permissions", Context.MODE_PRIVATE)
        if (!ReminderPermissions.notificationsGranted(context) && !prefs.getBoolean("asked_notifications", false)) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private fun appNotificationSettings(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
