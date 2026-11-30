package com.uniplan.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.uniplan.app.R
import com.uniplan.app.ui.main.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.uniplan.app.data.repository.SemesterRepository
import com.uniplan.app.data.repository.ScheduleRepository
import com.uniplan.app.data.repository.TaskRepository
import com.uniplan.app.domain.usecase.NextClassState
import com.uniplan.app.domain.usecase.NextClassUseCase
import com.uniplan.app.util.DateTimeProvider
import kotlinx.coroutines.flow.first

@AndroidEntryPoint
class UniPlanWidgetProvider : AppWidgetProvider() {

    @Inject lateinit var semesterRepository: SemesterRepository
    @Inject lateinit var scheduleRepository: ScheduleRepository
    @Inject lateinit var taskRepository: TaskRepository
    @Inject lateinit var nextClassUseCase: NextClassUseCase
    @Inject lateinit var dateTimeProvider: DateTimeProvider

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    private fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.uniplan_widget_layout)

        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sem = semesterRepository.currentSemesterFlow.first()
                val today = dateTimeProvider.today()
                val now = dateTimeProvider.now()
                val tasks = taskRepository.openTasksFlow.first()

                val nextClassText = if (sem != null) {
                    val occs = scheduleRepository.observeOccurrencesForDate(sem, today).first()
                    when (val nc = nextClassUseCase.calculate(occs, now)) {
                        is NextClassState.Ongoing -> "Đang học: ${nc.occurrence.subjectName} (còn ${nc.remainingMinutes}p)"
                        is NextClassState.Next -> "Sắp tới: ${nc.occurrence.subjectName} (${nc.occurrence.startTime})"
                        is NextClassState.EndedToday -> "Đã hết tiết học hôm nay"
                        is NextClassState.NoUpcoming -> "Không có tiết học sắp tới"
                    }
                } else {
                    "Chưa thiết lập học kỳ"
                }

                val taskText = if (tasks.isNotEmpty()) {
                    "Nhiệm vụ: ${tasks.first().title} (${tasks.size} việc)"
                } else {
                    "Không có nhiệm vụ tồn đọng"
                }

                views.setTextViewText(R.id.widget_next_class, nextClassText)
                views.setTextViewText(R.id.widget_next_task, taskText)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (_: Exception) {
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
