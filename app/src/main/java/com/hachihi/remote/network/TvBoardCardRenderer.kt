package com.hachihi.remote.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.hachihi.remote.R
import com.hachihi.remote.data.TvBoardEvent
import com.hachihi.remote.scheduling.FriendlyAppAndTimetable
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Renders warm, cozy Soft Pastel 1280x720 PNG cards using bundled Be Vietnam Pro font
 * so parents can cast friendly reminders or school timetables straight to the living room TV.
 */
object TvBoardCardRenderer {

    private const val WIDTH = 1280
    private const val HEIGHT = 720

    fun renderPngBytes(context: Context, event: TvBoardEvent): ByteArray {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val font = ResourcesCompat.getFont(context, R.font.be_vietnam_pro) ?: Typeface.SANS_SERIF
        val boldFont = Typeface.create(font, Typeface.BOLD)

        if (event.isTimetableBoard) {
            drawTimetableBoard(canvas, font, boldFont, event)
        } else {
            drawMessageCard(canvas, font, boldFont, event)
        }

        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 92, bos)
        bmp.recycle()
        return bos.toByteArray()
    }

    private fun drawMessageCard(
        canvas: Canvas,
        font: Typeface,
        boldFont: Typeface,
        event: TvBoardEvent
    ) {
        // Warm lavender-to-cream gentle background (never harsh red!)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                intArrayOf(
                    Color.parseColor("#8C97D6"),
                    Color.parseColor("#D5D2EB"),
                    Color.parseColor("#FFF9F0")
                ),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // Soft decorative moon & clouds
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 255, 255, 255) }
        canvas.drawCircle(110f, 120f, 74f, cloudPaint)
        canvas.drawCircle(195f, 130f, 56f, cloudPaint)
        canvas.drawCircle(1160f, 125f, 82f, cloudPaint)
        canvas.drawCircle(1070f, 145f, 58f, cloudPaint)

        // Main rounded milk-white card
        val cardRect = RectF(100f, 88f, WIDTH - 100f, HEIGHT - 84f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 61, 53, 46) }
        canvas.drawRoundRect(RectF(cardRect.left, cardRect.top + 8f, cardRect.right, cardRect.bottom + 8f), 44f, 44f, shadowPaint)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFDF9") }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

        // Top badge
        val badgeText = "Lời nhắn yêu thương từ ba mẹ"
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFF3CC")
        }
        val badgeRect = RectF(WIDTH / 2f - 240f, 130f, WIDTH / 2f + 240f, 186f)
        canvas.drawRoundRect(badgeRect, 28f, 28f, badgePaint)
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B4E00")
            typeface = boldFont
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(badgeText, WIDTH / 2f, 166f, badgeTextPaint)

        // Main Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3D352E")
            typeface = boldFont
            textSize = 54f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(event.title.ifBlank { "Nhắc nhẹ cho ${event.childName}" }, WIDTH / 2f, 268f, titlePaint)

        // Message body wrapped nicely
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3D352E")
            typeface = font
            textSize = 38f
        }
        val layout = StaticLayout.Builder.obtain(
            event.message, 0, event.message.length, bodyPaint, 920
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(8f, 1.0f).build()
        canvas.save()
        canvas.translate(WIDTH / 2f - 460f, 304f)
        layout.draw(canvas)
        canvas.restore()

        // Progress bar for daily viewing quota
        if (event.watchedSummary.isNotBlank()) {
            val barBg = RectF(200f, 444f, WIDTH - 200f, 474f)
            canvas.drawRoundRect(barBg, 15f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F0E3D3") })
            val fillWidth = (barBg.width() * event.progressFraction.coerceIn(0f, 1f)).coerceAtLeast(24f)
            val fillColor = if (event.progressFraction >= 0.9f) Color.parseColor("#FFD166") else Color.parseColor("#7BC47F")
            canvas.drawRoundRect(
                RectF(barBg.left, barBg.top, barBg.left + fillWidth, barBg.bottom),
                15f, 15f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            )
            val sumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8C7E75")
                typeface = boldFont
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(event.watchedSummary, WIDTH / 2f, 514f, sumPaint)
        }

        // School timetable reminder pill
        if (event.timetableSubjects.isNotBlank()) {
            val ttRect = RectF(170f, 536f, WIDTH - 170f, 610f)
            canvas.drawRoundRect(ttRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E3F5E4") })
            val ttPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#235227")
                typeface = boldFont
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            val line = "${event.timetableTitle}: ${event.timetableSubjects}".take(72)
            canvas.drawText(line, WIDTH / 2f, 582f, ttPaint)
        }
    }

    private fun drawTimetableBoard(
        canvas: Canvas,
        font: Typeface,
        boldFont: Typeface,
        event: TvBoardEvent
    ) {
        // Warm cream background
        canvas.drawColor(Color.parseColor("#FFF9F0"))

        // Left sage-green cozy clock panel
        val leftRect = RectF(0f, 0f, 360f, HEIGHT.toFloat())
        canvas.drawRect(leftRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E3F5E4") })

        val now = Date()
        val timeText = SimpleDateFormat("HH:mm", Locale.US).format(now)
        val dateText = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(now)
        val cal = Calendar.getInstance()
        val dowIdx = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#235227")
            typeface = boldFont
            textSize = 30f
        }
        canvas.drawText("Bảng của ${event.childName}", 40f, 92f, namePaint)

        val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3D352E")
            typeface = boldFont
            textSize = 104f
        }
        canvas.drawText(timeText, 40f, 260f, clockPaint)

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF9F68")
            typeface = boldFont
            textSize = 36f
        }
        canvas.drawText(FriendlyAppAndTimetable.dayName(dowIdx), 40f, 330f, dayPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8C7E75")
            typeface = font
            textSize = 28f
        }
        canvas.drawText(dateText, 40f, 375f, datePaint)

        // Daily quota bar on left panel
        if (event.watchedSummary.isNotBlank()) {
            val sumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3D352E")
                typeface = boldFont
                textSize = 22f
            }
            val sl = StaticLayout.Builder.obtain(
                event.watchedSummary, 0, event.watchedSummary.length, sumPaint, 280
            ).build()
            canvas.save()
            canvas.translate(40f, 455f)
            sl.draw(canvas)
            canvas.restore()

            val barBg = RectF(40f, 540f, 316f, 562f)
            canvas.drawRoundRect(barBg, 11f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val fillW = (barBg.width() * event.progressFraction.coerceIn(0f, 1f)).coerceAtLeast(16f)
            canvas.drawRoundRect(
                RectF(barBg.left, barBg.top, barBg.left + fillW, barBg.bottom),
                11f, 11f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#7BC47F") }
            )
        }

        // Right panel: Warm rounded weekly timetable grid
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3D352E")
            typeface = boldFont
            textSize = 40f
        }
        canvas.drawText("Thời khóa biểu của ${event.childName}", 410f, 88f, headerPaint)

        var y = 132f
        val daysToShow = listOf(0, 1, 2, 3, 4, 5)
        daysToShow.forEach { d ->
            val isToday = d == dowIdx
            val rowRect = RectF(410f, y, WIDTH - 48f, y + 78f)
            canvas.drawRoundRect(
                rowRect,
                20f, 20f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isToday) Color.parseColor("#FFF3CC") else Color.WHITE
                }
            )
            if (isToday) {
                canvas.drawRoundRect(
                    rowRect, 20f, 20f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                        color = Color.parseColor("#FFD166")
                    }
                )
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isToday) Color.parseColor("#6B4E00") else Color.parseColor("#FF9F68")
                typeface = boldFont
                textSize = 26f
            }
            canvas.drawText(FriendlyAppAndTimetable.dayName(d), 436f, y + 48f, labelPaint)

            val subj = event.timetableMap[d]?.ifBlank { null } ?: "Chưa nhập môn học"
            val subjPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (event.timetableMap[d].isNullOrBlank()) Color.parseColor("#8C7E75") else Color.parseColor("#3D352E")
                typeface = font
                textSize = 24f
            }
            canvas.drawText(subj.take(46), 600f, y + 48f, subjPaint)
            y += 92f
        }
    }
}
