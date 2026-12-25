package com.hachihi.remote.scheduling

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
import com.hachihi.remote.MainActivity
import com.hachihi.remote.R

/**
 * Posts warm, gentle notifications to parents/kids for upcoming end warnings and "Hết giờ rồi!" events.
 * Uses calm low/default priority channels without harsh alarms.
 */
object FamilyNotifier {
    private const val CHANNEL_WARN = "family_tv_warning"
    private const val CHANNEL_TIMEUP = "family_tv_timeup"
    private const val NOTIF_ID_WARN = 25101
    private const val NOTIF_ID_TIMEUP = 25102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val warnChannel = NotificationChannel(
            CHANNEL_WARN,
            "Nhắc sắp hết giờ xem TV",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Thông báo nhẹ nhàng trước khi hết giờ để bé chuẩn bị tâm lý"
            setSound(null, null)
            enableVibration(false)
        }

        val timeUpChannel = NotificationChannel(
            CHANNEL_TIMEUP,
            "Hết giờ xem TV của bé",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Lời nhắn vui vẻ khi TV chuẩn bị đi ngủ"
            setSound(null, null) // GentleChimePlayer handles warm music-box sound
            enableVibration(true)
        }

        nm.createNotificationChannel(warnChannel)
        nm.createNotificationChannel(timeUpChannel)
    }

    private fun canPostNotifications(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            25100,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun notifyWarning(context: Context, kidName: String, minutesLeft: Int, chimeEnabled: Boolean) {
        ensureChannels(context)
        if (chimeEnabled) GentleChimePlayer.playSoftChime(isBedtime = false)
        if (!canPostNotifications(context)) return

        val safeKid = kidName.trim().ifEmpty { "bé" }
        val title = "Sắp hết giờ xem rồi, $safeKid ơi!"
        val body = if (minutesLeft <= 1) {
            "Chỉ còn khoảng 1 phút nữa thôi. Mình tạm biệt Tivi nhé!"
        } else {
            "Còn $minutesLeft phút nữa Tivi sẽ đi ngủ. Bé chuẩn bị cất gọn đồ để nghỉ nha."
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_WARN)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_WARN, notif)
        }
    }

    fun notifyTimeUp(
        context: Context,
        title: String,
        message: String,
        nextSlotText: String,
        chimeEnabled: Boolean
    ) {
        ensureChannels(context)
        if (chimeEnabled) GentleChimePlayer.playSoftChime(isBedtime = true)
        if (!canPostNotifications(context)) return

        val fullText = listOf(message, nextSlotText).filter { it.isNotBlank() }.joinToString("\n")
        val notif = NotificationCompat.Builder(context, CHANNEL_TIMEUP)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_TIMEUP, notif)
        }
    }
}
