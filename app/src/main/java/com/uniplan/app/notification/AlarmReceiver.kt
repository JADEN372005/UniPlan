package com.uniplan.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.uniplan.app.data.local.db.AppDatabase
import com.uniplan.app.data.local.db.ReminderEntity
import com.uniplan.app.domain.model.AlarmState
import com.uniplan.app.domain.model.ExceptionStatus
import com.uniplan.app.domain.model.ReminderOwner
import com.uniplan.app.domain.model.TaskStatus
import com.uniplan.app.domain.usecase.OccurrenceGenerator
import com.uniplan.app.domain.usecase.TimeBlockExpander
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var db: AppDatabase
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var occurrenceGenerator: OccurrenceGenerator

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ReminderScheduler.ACTION_FIRE_SNOOZE -> {
                        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
                        val reminder = db.reminderDao().getById(reminderId) ?: return@launch
                        val date = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_DATE)
                        show(context, reminder, date, ReminderScheduler.snoozeNotificationId(reminderId))
                    }
                    else -> {
                        val alarmId = intent.getLongExtra(ReminderScheduler.EXTRA_ALARM_ID, -1L)
                        val alarm = db.scheduledAlarmDao().getById(alarmId) ?: return@launch
                        if (alarm.state != AlarmState.SCHEDULED) return@launch
                        // Trước đây tra theo owner_id = reminderId (sai) nên hầu như không bao giờ thấy nhắc
                        val reminder = db.reminderDao().getById(alarm.reminderId)
                        if (reminder != null && reminder.isEnabled) {
                            show(context, reminder, alarm.targetDate, alarmId.toInt())
                        }
                        db.scheduledAlarmDao().updateState(alarmId, AlarmState.FIRED)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun show(context: Context, reminder: ReminderEntity, targetDate: String?, notificationId: Int) {
        val builder = build(reminder, targetDate, notificationId) ?: return
        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Chưa được cấp quyền POST_NOTIFICATIONS
        }
    }

    /** Trả null nếu sự kiện không còn (đã xoá, đã xong, buổi học bị huỷ…). */
    private suspend fun build(r: ReminderEntity, targetDate: String?, notificationId: Int): NotificationCompat.Builder? =
        when (r.ownerType) {
            ReminderOwner.TASK -> {
                val task = db.taskDao().getById(r.ownerId)?.takeIf { it.status != TaskStatus.DONE }
                task?.let {
                    notificationFactory.buildDeadlineNotification(
                        notificationId = notificationId,
                        taskId = it.id,
                        reminderId = r.id,
                        title = "Sắp đến hạn: ${it.title}",
                        content = "Hạn ${it.dueAt?.replace('T', ' ').orEmpty()}",
                        deepLinkUrl = "uniplan://task/${it.id}"
                    )
                }
            }
            ReminderOwner.EXAM -> {
                db.examDao().getById(r.ownerId)?.let { exam ->
                    val subject = db.subjectDao().getById(exam.subjectId)
                    notificationFactory.buildExamNotification(
                        notificationId = notificationId,
                        title = "Lịch thi ${subject?.name.orEmpty()}",
                        content = listOfNotNull(exam.examType, exam.startAt.replace('T', ' '), exam.room?.let { "Phòng $it" })
                            .joinToString(" · "),
                        deepLinkUrl = "uniplan://exam/${exam.id}"
                    )
                }
            }
            ReminderOwner.CLASS -> classNotification(r, targetDate, notificationId)
            ReminderOwner.BLOCK -> {
                val date = targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                db.timeBlockDao().getById(r.ownerId)
                    ?.takeIf { date == null || TimeBlockExpander.occursOn(it, date) }
                    ?.let {
                        notificationFactory.buildClassNotification(
                            notificationId = notificationId,
                            title = "Sắp tới: ${it.title}",
                            content = "${it.startTime} – ${it.endTime}",
                            deepLinkUrl = "uniplan://today"
                        )
                    }
            }
        }

    /** Sinh lại buổi học của đúng ngày đó để lấy phòng/giờ mới nhất (đổi phòng, đổi giờ, nghỉ). */
    private suspend fun classNotification(r: ReminderEntity, targetDate: String?, notificationId: Int): NotificationCompat.Builder? {
        val date = targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val session = db.classSessionDao().getById(r.ownerId) ?: return null
        val subject = db.subjectDao().getById(session.subjectId) ?: return null
        val sem = db.semesterDao().getById(subject.semesterId) ?: return null
        val exceptions = db.classExceptionDao().getBetween(date.toString(), date.toString())
        val occ = occurrenceGenerator.forDate(sem, listOf(session), exceptions, mapOf(subject.id to subject), date)
            .firstOrNull { it.status != ExceptionStatus.CANCELED } ?: return null

        val room = occ.room?.let { "Phòng $it" }
        val changed = when (occ.status) {
            ExceptionStatus.ROOM_CHANGED -> "đổi phòng"
            ExceptionStatus.TIME_CHANGED -> "đổi giờ"
            ExceptionStatus.MAKEUP -> "học bù"
            else -> null
        }
        return notificationFactory.buildClassNotification(
            notificationId = notificationId,
            title = "Sắp vào lớp: ${subject.name}",
            content = listOfNotNull("Bắt đầu ${occ.startTime}", room, changed).joinToString(" · "),
            deepLinkUrl = "uniplan://schedule"
        )
    }
}
