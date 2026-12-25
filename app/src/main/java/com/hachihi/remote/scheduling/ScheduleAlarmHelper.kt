package com.hachihi.remote.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hachihi.remote.brands.BrandResult
import com.hachihi.remote.brands.BrandSessions
import com.hachihi.remote.data.DeviceMode
import com.hachihi.remote.data.LocalDatabase
import com.hachihi.remote.network.AndroidTvRemoteClient
import com.hachihi.remote.network.TclLegacyDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Schedules background TV automation via AlarmManager (setAndAllowWhileIdle) so schedules
 * fire even when the screen is off without requiring restricted SCHEDULE_EXACT_ALARM permission.
 */
object ScheduleAlarmHelper {
    private const val REQUEST_CODE = 24701

    fun scheduleNextAlarm(context: Context) {
        val db = LocalDatabase(context)
        val schedules = db.getSchedules()
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ScheduleReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        am.cancel(pending)

        val nextMillis = schedules.mapNotNull { computeNextTriggerMillis(it.time, it.days, it.date) }.minOrNull()
            ?: return

        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMillis, pending)
        }
    }

    private fun computeNextTriggerMillis(timeHhMm: String, days: String, dateStr: String): Long? {
        val parts = timeHhMm.take(5).split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val min = parts[1].toIntOrNull() ?: return null
        val now = System.currentTimeMillis()

        if (dateStr.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val target = runCatching { sdf.parse("$dateStr $hour:${"%02d".format(min)}")?.time }.getOrNull() ?: return null
            return if (target > now - 30_000L) target else null
        }

        if (days.isBlank()) return null
        for (offset in 0..7) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0..Sun=6
            if (dow.toString() in days && cal.timeInMillis > now + 5_000L) {
                return cal.timeInMillis
            }
        }
        return null
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                executeDueSchedules(context.applicationContext)
            } finally {
                ScheduleAlarmHelper.scheduleNextAlarm(context.applicationContext)
                pendingResult.finish()
            }
        }
    }

    private suspend fun executeDueSchedules(context: Context) {
        val db = LocalDatabase(context)
        val cal = Calendar.getInstance()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val nowHhMm = "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        val stamp = "$today $nowHhMm"
        val devicesById = db.getDevices().associateBy { it.id }

        for (s in db.getSchedules()) {
            val dateMatches = if (s.date.isNotEmpty()) s.date == today else dow.toString() in s.days
            if (dateMatches && s.time.take(5) == nowHhMm && s.lastRun != stamp) {
                val steps = s.action.split("\n").filter { it.isNotBlank() }
                var err = ""
                for ((idx, step) in steps.withIndex()) {
                    if (idx > 0) delay(5000L)
                    for (targetId in s.targetIds) {
                        val dev = devicesById[targetId] ?: continue
                        try {
                            when {
                                dev.mode == DeviceMode.TCL && step.startsWith("key:") -> {
                                    TclLegacyDriver.sendMappedKey(dev.ip, dev.port, step.removePrefix("key:"))
                                }
                                BrandSessions.brandOf(dev.mode) != null && step.startsWith("key:") -> {
                                    val sessions = BrandSessions(context)
                                    try {
                                        val c = sessions.ensure(dev.id, dev.ip, BrandSessions.brandOf(dev.mode)!!)
                                        if (c is BrandResult.Ok) sessions.send(dev.id, step.removePrefix("key:"))
                                    } finally {
                                        sessions.closeAll()
                                    }
                                }
                                dev.mode == DeviceMode.REMOTE -> {
                                    val client = AndroidTvRemoteClient(context, dev.ip, dev.port) {}
                                    try {
                                        client.connect()
                                        when {
                                            step == "on" && client.currentSnapshot.isOn != true -> client.sendKey(26)
                                            step == "off" && client.currentSnapshot.isOn != false -> client.sendKey(26)
                                            step.startsWith("app:") -> client.launchApp(step.removePrefix("app:"))
                                            step.startsWith("key:") -> {
                                                val code = com.hachihi.remote.data.DeviceCatalog.ANDROID_KEYS[step.removePrefix("key:")]
                                                if (code != null && code > 0) client.sendKey(code)
                                            }
                                        }
                                    } finally {
                                        client.disconnect()
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            err = e.message ?: e.javaClass.simpleName
                        }
                    }
                    if (err.isNotEmpty()) break
                }
                val ts = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(Date())
                val status = if (err.isEmpty()) "✓ Đã chạy lúc $ts (nền)" else "✗ ${err.take(60)} lúc $ts"
                db.updateScheduleResult(s.id, stamp, status)
                db.addLog("Lịch hẹn", s.time.take(5), status)
            }
        }
    }
}
