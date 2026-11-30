package com.uniplan.app.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/**
 * Báo thức chỉ được đặt trước 7 ngày. Worker này chạy 2 lần/ngày để "trượt" cửa sổ,
 * nhờ vậy sự kiện xa hơn 7 ngày vẫn được nhắc dù người dùng không mở app.
 */
class ReminderRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SchedulerEntryPoint {
        fun reminderScheduler(): ReminderScheduler
    }

    override suspend fun doWork(): Result {
        val scheduler = EntryPointAccessors.fromApplication(applicationContext, SchedulerEntryPoint::class.java)
            .reminderScheduler()
        return runCatching { scheduler.rescheduleAll() }
            .fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
    }

    companion object {
        private const val WORK_NAME = "reminder_refresh"

        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderRefreshWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
