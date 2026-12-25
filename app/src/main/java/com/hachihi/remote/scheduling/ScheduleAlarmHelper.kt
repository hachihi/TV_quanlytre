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
import com.hachihi.remote.data.PendingTimeUpEvent
import com.hachihi.remote.data.ViewingSlot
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
 * Schedules background family TV timers & warnings via AlarmManager (setAndAllowWhileIdle)
 * so schedules fire reliably even when the phone screen is locked, without requiring restricted
 * SCHEDULE_EXACT_ALARM permission.
 */
object ScheduleAlarmHelper {
    private const val REQUEST_CODE = 24701
    private const val EXTRA_EVENT_TYPE = "event_type"
    private const val EXTRA_KID_NAME = "kid_name"
    private const val EXTRA_STAMP = "stamp"
    private const val EXTRA_MINUTES_LEFT = "minutes_left"
    private const val EXTRA_SLOT_ID = "slot_id"

    fun scheduleNextAlarm(context: Context) {
        val db = LocalDatabase(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()

        val slots = db.getViewingSlots()
        val settings = db.getFamilySettings()
        val extUntil = db.getExtensionUntilMillis()
        val extKid = db.getExtensionKidName()
        val lockedIds = db.getChildProfiles().filter { it.isManuallyLocked }.map { it.id }.toSet()
        val nextFamily = ViewingScheduleCalc.computeNextAlarm(
            slots = slots,
            settings = settings,
            nowMillis = now,
            extensionUntilMillis = extUntil,
            extensionKidName = extKid,
            lockedChildIds = lockedIds
        )

        val legacyNext = db.getSchedules()
            .mapNotNull { computeLegacyTriggerMillis(it.time, it.days, it.date) }
            .minOrNull()

        val chosenMs = listOfNotNull(nextFamily?.triggerAtMillis, legacyNext).minOrNull()
        val pendingIntent = buildPendingIntent(
            context,
            if (nextFamily != null && (legacyNext == null || nextFamily.triggerAtMillis <= legacyNext)) nextFamily else null
        )
        am.cancel(pendingIntent)
        if (chosenMs == null) return

        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, chosenMs, pendingIntent)
        }
    }

    private fun buildPendingIntent(context: Context, event: NextFamilyAlarm?): PendingIntent {
        val intent = Intent(context, ScheduleReceiver::class.java).apply {
            if (event != null) {
                putExtra(EXTRA_EVENT_TYPE, event.type.name)
                putExtra(EXTRA_KID_NAME, event.kidName)
                putExtra(EXTRA_STAMP, event.stamp)
                putExtra(EXTRA_MINUTES_LEFT, event.minutesLeft)
                putExtra(EXTRA_SLOT_ID, event.slot?.id.orEmpty())
            }
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun computeLegacyTriggerMillis(timeHhMm: String, days: String, dateStr: String): Long? {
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
            val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
            if (dow.toString() in days && cal.timeInMillis > now + 5_000L) {
                return cal.timeInMillis
            }
        }
        return null
    }

    /** Safely attempts to power off given TV device IDs. Never throws if TV is offline or unreachable. */
    suspend fun tryPowerOffDevices(context: Context, db: LocalDatabase, deviceIds: List<Int>): String {
        val allDevices = db.getDevices()
        val targets = if (deviceIds.isNotEmpty()) {
            allDevices.filter { it.id in deviceIds }
        } else {
            val savedSel = db.loadPreferences().selectedIds
            allDevices.filter { it.id in savedSel }.ifEmpty { allDevices.take(1) }
        }
        if (targets.isEmpty()) return "Chưa chọn TV gia đình — lời nhắn đã hiện trên điện thoại."

        var anyOk = false
        for (dev in targets) {
            if (dev.mode == DeviceMode.CAST) continue
            runCatching {
                when {
                    dev.mode == DeviceMode.TCL -> {
                        TclLegacyDriver.sendMappedKey(dev.ip, dev.port, "POWER")
                        anyOk = true
                    }
                    BrandSessions.brandOf(dev.mode) != null -> {
                        val sessions = BrandSessions(context)
                        try {
                            val c = sessions.ensure(dev.id, dev.ip, BrandSessions.brandOf(dev.mode)!!)
                            if (c is BrandResult.Ok) {
                                sessions.send(dev.id, "POWER")
                                anyOk = true
                            }
                        } finally {
                            sessions.closeAll()
                        }
                    }
                    dev.mode == DeviceMode.REMOTE -> {
                        val client = AndroidTvRemoteClient(context, dev.ip, dev.port) {}
                        try {
                            client.connect()
                            if (client.currentSnapshot.isOn != false) {
                                client.sendKey(26)
                            }
                            anyOk = true
                        } finally {
                            client.disconnect()
                        }
                    }
                }
            }
        }
        return if (anyOk) {
            "Đã gửi lời chúc ngủ ngon đến TV rồi!"
        } else {
            "TV đang tắt hoặc chưa kết nối Wi-Fi, mình vẫn báo nhẹ trên điện thoại nhé."
        }
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        val eventType = intent.getStringExtra("event_type")
        val kidName = intent.getStringExtra("kid_name").orEmpty().ifBlank { "Bé" }
        val stamp = intent.getStringExtra("stamp").orEmpty()
        val minutesLeft = intent.getIntExtra("minutes_left", 0)
        val slotId = intent.getStringExtra("slot_id").orEmpty()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleFamilyAlarm(appCtx, eventType, kidName, stamp, minutesLeft, slotId)
                executeDueLegacySchedules(appCtx)
            } finally {
                ScheduleAlarmHelper.scheduleNextAlarm(appCtx)
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleFamilyAlarm(
        context: Context,
        eventType: String?,
        kidName: String,
        stamp: String,
        minutesLeft: Int,
        slotId: String
    ) {
        if (eventType.isNullOrBlank() || stamp.isBlank()) return
        val db = LocalDatabase(context)
        val settings = db.getFamilySettings()
        val slots = db.getViewingSlots()
        val slot: ViewingSlot? = slots.firstOrNull { it.id == slotId }

        when (eventType) {
            FamilyAlarmType.WARN_MAIN.name, FamilyAlarmType.WARN_ONE_MIN.name -> {
                if (db.hasStampFired("warn", stamp)) return
                db.markStampFired("warn", stamp)
                FamilyNotifier.notifyWarning(
                    context = context,
                    kidName = kidName,
                    minutesLeft = minutesLeft.coerceAtLeast(1),
                    chimeEnabled = settings.chimeEnabled
                )
            }
            FamilyAlarmType.END.name -> {
                if (db.hasStampFired("end", stamp)) return
                db.markStampFired("end", stamp)

                val now = System.currentTimeMillis()
                if (stamp.startsWith("ext_")) {
                    db.clearExtension()
                }

                val children = db.getChildProfiles()
                val child = slot?.let { s ->
                    children.firstOrNull { it.id == s.childId || it.name.equals(s.kidName, ignoreCase = true) }
                } ?: children.firstOrNull { it.name.equals(kidName, ignoreCase = true) }

                val scopedSlots = if (child != null) {
                    slots.filter { it.childId == child.id || it.kidName.equals(child.name, ignoreCase = true) }
                } else slots

                val nextPair = ViewingScheduleCalc.findNextSlot(scopedSlots, now + 60_000L)
                    ?: ViewingScheduleCalc.findNextSlot(slots, now + 60_000L)
                val nextFriendly = nextPair?.let {
                    ViewingScheduleCalc.formatFriendlyDateTime(it.second, now)
                }.orEmpty()

                val customOverride = slot?.customMessage?.ifBlank { null }
                    ?: child?.customMessage?.ifBlank { null }
                    ?: ""
                val bundle = ViewingScheduleCalc.buildFriendlyMessage(
                    kidName = kidName,
                    nextTimeText = nextFriendly,
                    nowMillis = now,
                    isManualLock = false,
                    customBodyOverride = customOverride
                )

                val tvNote = if (settings.autoPowerOff) {
                    ScheduleAlarmHelper.tryPowerOffDevices(context, db, slot?.targetDeviceIds.orEmpty())
                } else {
                    "Ba mẹ đang để chế độ tự tắt TV bằng tay."
                }

                db.setPendingTimeUpEvent(
                    PendingTimeUpEvent(
                        stamp = stamp,
                        childId = child?.id.orEmpty(),
                        kidName = kidName,
                        title = bundle.title,
                        message = bundle.body,
                        nextSlotText = bundle.nextText,
                        tvStatusNote = tvNote,
                        isManualLock = false
                    )
                )

                FamilyNotifier.notifyTimeUp(
                    context = context,
                    title = bundle.title,
                    message = bundle.body,
                    nextSlotText = bundle.nextText,
                    chimeEnabled = settings.chimeEnabled
                )
            }
        }
    }

    private suspend fun executeDueLegacySchedules(context: Context) {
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
