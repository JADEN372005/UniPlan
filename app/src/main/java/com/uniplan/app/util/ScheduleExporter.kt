package com.uniplan.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.uniplan.app.domain.model.Occurrence
import java.io.File
import java.io.FileOutputStream

object ScheduleExporter {

    fun exportAsImage(
        context: Context,
        occurrencesByDay: Map<Int, List<Occurrence>>,
        weekLabel: String
    ): File? {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint().apply { color = Color.parseColor("#FAF8F5") }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val titlePaint = Paint().apply {
            color = Color.parseColor("#1F1B1A")
            textSize = 48f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        canvas.drawText("UniPlan - $weekLabel", 40f, 80f, titlePaint)

        val headerPaint = Paint().apply {
            color = Color.parseColor("#FF6F61")
            textSize = 36f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }

        val bodyPaint = Paint().apply {
            color = Color.parseColor("#524442")
            textSize = 28f
            isAntiAlias = true
        }

        val dayNames = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        var y = 160f

        for (dayIndex in 1..7) {
            if (y > height - 160f) break
            val occs = occurrencesByDay[dayIndex] ?: emptyList()
            canvas.drawText(dayNames[dayIndex - 1], 40f, y, headerPaint)
            y += 40f

            if (occs.isEmpty()) {
                canvas.drawText("Trống", 60f, y, bodyPaint)
                y += 40f
            } else {
                for (occ in occs) {
                    if (y > height - 120f) break
                    val cardPaint = Paint().apply {
                        color = occ.subjectColor
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(50f, y - 25f, width - 50f, y + 55f, 16f, 16f, cardPaint)

                    val textOnCard = Paint().apply {
                        color = Color.WHITE
                        textSize = 26f
                        isAntiAlias = true
                    }
                    canvas.drawText("${occ.subjectName}  ${occ.startTime}-${occ.endTime}  P.${occ.room ?: "?"}", 70f, y + 20f, textOnCard)
                    y += 80f
                }
            }
            y += 20f
        }

        val watermark = Paint().apply {
            color = Color.parseColor("#AAAAAA")
            textSize = 24f
            isAntiAlias = true
        }
        canvas.drawText("Tạo bởi UniPlan", 40f, height - 40f, watermark)

        val file = File(context.cacheDir, "uniplan_schedule.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return file
    }

    fun shareImage(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Chia sẻ thời khóa biểu"))
    }
}
