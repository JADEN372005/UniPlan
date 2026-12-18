package com.uniplan.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.uniplan.app.R
import com.uniplan.app.data.plan.StudyPlanner
import com.uniplan.app.data.slink.ScheduleChange
import com.uniplan.app.data.slink.SlinkAcademicRepository
import com.uniplan.app.data.slink.SlinkException
import com.uniplan.app.ui.main.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/**
 * Chạy ~2 lần/ngày:
 *  1. Đồng bộ học vụ với S-Link (nếu đã liên kết) → báo đổi phòng, nghỉ, học bù, lịch thi, điểm mới.
 *  2. Tự chữa lành kế hoạch ôn thi (buổi lỡ → xếp bù).
 */
class DailySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun academic(): SlinkAcademicRepository
        fun planner(): StudyPlanner
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Deps::class.java)
        var retry = false

        val academic = deps.academic()
        if (academic.isLinked) {
            try {
                val outcome = academic.sync()
                if (outcome.newChanges.isNotEmpty()) notifyChanges(applicationContext, outcome.newChanges)
            } catch (e: SlinkException) {
                if (e.needLogin) notify(applicationContext, 7301, "Cần đăng nhập lại S-Link", e.message ?: "")
                else retry = true
            } catch (_: Exception) {
                retry = true
            }
        }

        runCatching { deps.planner().selfHeal() }.getOrNull()?.let {
            notify(applicationContext, 7302, "Kế hoạch ôn thi", it)
        }
        return if (retry && runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        const val CHANNEL = "academic_updates"
        private const val WORK_NAME = "daily_academic_sync"

        fun enqueue(context: Context) {
            val req = PeriodicWorkRequestBuilder<DailySyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL, "Cập nhật học vụ", NotificationManager.IMPORTANCE_HIGH)
                            .apply { description = "Đổi phòng, nghỉ học, học bù, lịch thi và điểm mới từ S-Link" }
                    )
                }
            }
        }

        fun notifyChanges(context: Context, changes: List<ScheduleChange>) {
            val title = if (changes.size == 1) changes[0].title else "${changes.size} cập nhật từ S-Link"
            val text = changes.take(5).joinToString("\n") { "• ${it.title.substringBefore(':')}: ${it.detail}" }
            notify(context, 7300, title, text)
        }

        fun notify(context: Context, id: Int, title: String, text: String) {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val intent = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
            val pi = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(text.lineSequence().firstOrNull() ?: text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(id, n) }
        }
    }
}
