package com.uniplan.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.data.local.db.ReminderEntity
import com.uniplan.app.data.local.db.ScheduledAlarmEntity
import com.uniplan.app.data.local.prefs.SettingsDataStore
import com.uniplan.app.domain.model.AlarmState
import com.uniplan.app.domain.model.ReminderOwner
import com.uniplan.app.domain.usecase.PlannedAlarm
import com.uniplan.app.domain.usecase.ReminderInputs
import com.uniplan.app.domain.usecase.ReminderPlanner
import com.uniplan.app.util.DateTimeProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Đặt báo thức nhắc nhở bằng AlarmManager cho cửa sổ 7 ngày tới.
 *
 * - [ReminderPlanner] tính cần nhắc gì, lúc nào (logic thuần, có unit test).
 * - Lớp này lưu bảng reminder / scheduled_alarm và đặt/huỷ PendingIntent.
 * - Gọi lại bao nhiêu lần cũng được: luôn huỷ báo thức cũ trước khi đặt mới, nên không bị trùng.
 * - [ReminderRefreshWorker] gọi [rescheduleAll] định kỳ để cửa sổ 7 ngày trượt theo thời gian.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val dateTimeProvider: DateTimeProvider,
    private val settings: SettingsDataStore,
    private val planner: ReminderPlanner,
) {
    companion object {
        const val ACTION_FIRE_ALARM = "com.uniplan.app.ACTION_FIRE_ALARM"
        const val ACTION_FIRE_SNOOZE = "com.uniplan.app.ACTION_FIRE_SNOOZE"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TARGET_DATE = "extra_target_date"
        const val SNOOZE_MINUTES = 10L

        /** Mã thông báo cho báo thức hoãn, tách khỏi dải id của scheduled_alarm. */
        fun snoozeNotificationId(reminderId: Long): Int = (1_000_000 + reminderId).toInt()
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val mutex = Mutex()

    /** Lập lại toàn bộ lịch nhắc: khi mở app, khởi động lại máy, đổi giờ, đổi cài đặt, khôi phục dữ liệu. */
    suspend fun rescheduleAll() = mutex.withLock {
        db.scheduledAlarmDao().getAllScheduled().forEach { cancelAlarm(it.id) }
        db.scheduledAlarmDao().deleteAll()

        val today = dateTimeProvider.today()
        val windowEnd = today.plusDays(ReminderPlanner.WINDOW.toDays() + 1).toString()
        val sem = db.semesterDao().getCurrent()
        val inputs = ReminderInputs(
            semester = sem,
            sessions = sem?.let { db.classSessionDao().getBySemester(it.id) }.orEmpty(),
            exceptions = db.classExceptionDao().getBetween(today.toString(), windowEnd),
            subjects = sem?.let { db.subjectDao().getBySemester(it.id) }.orEmpty().associateBy { it.id },
            tasks = db.taskDao().getOpenWithDue(),
            exams = db.examDao().getBetween(today.toString(), windowEnd + "T23:59"),
            blocks = db.timeBlockDao().getActiveBetween(today.toString(), windowEnd),
        )
        persist(planner.plan(inputs, settings.reminderSettings(), dateTimeProvider.now()))
    }

    /** Lập lại lịch nhắc cho một đối tượng sau khi người dùng tạo/sửa nó. */
    suspend fun rescheduleOwner(ownerType: ReminderOwner, ownerId: Long) = mutex.withLock {
        cancelScheduledOf(ownerType, ownerId)

        val today = dateTimeProvider.today()
        val windowEnd = today.plusDays(ReminderPlanner.WINDOW.toDays() + 1).toString()
        val inputs = when (ownerType) {
            ReminderOwner.TASK -> ReminderInputs(semester = null, tasks = listOfNotNull(db.taskDao().getById(ownerId)))
            ReminderOwner.EXAM -> ReminderInputs(semester = null, exams = listOfNotNull(db.examDao().getById(ownerId)))
            ReminderOwner.BLOCK -> ReminderInputs(semester = null, blocks = listOfNotNull(db.timeBlockDao().getById(ownerId)))
            ReminderOwner.CLASS -> {
                val sem = db.semesterDao().getCurrent()
                val session = db.classSessionDao().getById(ownerId)
                ReminderInputs(
                    semester = sem,
                    sessions = listOfNotNull(session),
                    exceptions = db.classExceptionDao().getBetween(today.toString(), windowEnd).filter { it.sessionId == ownerId },
                    subjects = listOfNotNull(session?.let { db.subjectDao().getById(it.subjectId) }).associateBy { it.id },
                )
            }
        }
        persist(planner.plan(inputs, settings.reminderSettings(), dateTimeProvider.now()))
    }

    /** Huỷ nhắc của đối tượng sắp bị xoá (hoặc đã hoàn thành). */
    suspend fun cancelAlarmsOf(ownerType: ReminderOwner, ownerId: Long) = mutex.withLock {
        cancelScheduledOf(ownerType, ownerId)
        db.reminderDao().deleteByOwner(ownerType, ownerId)
    }

    /** "Hoãn 10 phút": đặt thẳng một báo thức, không lưu vào scheduled_alarm nên không bị huỷ khi lập lại lịch. */
    fun snooze10Minutes(reminderId: Long, targetDate: String?) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_SNOOZE
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_TARGET_DATE, targetDate ?: dateTimeProvider.today().toString())
        }
        val pi = PendingIntent.getBroadcast(
            context, snoozeNotificationId(reminderId), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        setAlarm(dateTimeProvider.nowMillis() + SNOOZE_MINUTES * 60_000L, pi)
    }

    // ---------------------------------------------------------------------

    private suspend fun persist(planned: List<PlannedAlarm>) {
        val reminderIds = HashMap<Triple<ReminderOwner, Long, Int>, Long>()
        for (p in planned) {
            val key = Triple(p.ownerType, p.ownerId, p.offsetMin)
            val reminderId = reminderIds.getOrPut(key) { ensureReminder(p.ownerType, p.ownerId, p.offsetMin) }
            val fireAtMs = toMillis(p.fireAt)
            val alarmId = db.scheduledAlarmDao().insert(
                ScheduledAlarmEntity(reminderId = reminderId, targetDate = p.targetDate.toString(), fireAt = fireAtMs)
            )
            setAlarm(fireAtMs, alarmPendingIntent(alarmId, PendingIntent.FLAG_UPDATE_CURRENT)!!)
        }
    }

    /** Giữ nguyên id nhắc đã có (để báo thức hoãn vẫn tìm thấy), chỉ tạo mới khi chưa có. */
    private suspend fun ensureReminder(type: ReminderOwner, ownerId: Long, offset: Int): Long {
        val existing = db.reminderDao().getByOwner(type, ownerId).firstOrNull { it.offsetMin == offset }
        if (existing != null) return existing.id
        return db.reminderDao().insert(ReminderEntity(ownerType = type, ownerId = ownerId, offsetMin = offset))
    }

    private suspend fun cancelScheduledOf(type: ReminderOwner, ownerId: Long) {
        val ids = db.reminderDao().getByOwner(type, ownerId).map { it.id }
        if (ids.isEmpty()) return
        db.scheduledAlarmDao().scheduledFor(ids).forEach {
            cancelAlarm(it.id)
            db.scheduledAlarmDao().updateState(it.id, AlarmState.CANCELED)
        }
    }

    private fun cancelAlarm(alarmId: Long) {
        alarmPendingIntent(alarmId, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun alarmPendingIntent(alarmId: Long, flag: Int): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_ALARM
            putExtra(EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(context, alarmId.toInt(), intent, PendingIntent.FLAG_IMMUTABLE or flag)
    }

    private fun setAlarm(atMs: Long, pi: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        } else {
            // Người dùng chưa cấp quyền báo thức chính xác → hệ thống có thể trễ vài phút
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    private fun toMillis(t: LocalDateTime): Long = t.atZone(dateTimeProvider.zone()).toInstant().toEpochMilli()
}
