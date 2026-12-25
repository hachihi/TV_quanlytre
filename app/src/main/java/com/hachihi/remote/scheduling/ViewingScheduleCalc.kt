package com.hachihi.remote.scheduling

import com.hachihi.remote.data.ActiveSlotStatus
import com.hachihi.remote.data.ChildLiveStatus
import com.hachihi.remote.data.ChildProfile
import com.hachihi.remote.data.FamilyTimerSettings
import com.hachihi.remote.data.ViewingSlot
import java.util.Calendar

enum class FamilyAlarmType { WARN_MAIN, WARN_ONE_MIN, END }

data class NextFamilyAlarm(
    val triggerAtMillis: Long,
    val type: FamilyAlarmType,
    val slot: ViewingSlot?,
    val kidName: String,
    val stamp: String,
    val minutesLeft: Int
)

data class FriendlyMessageBundle(
    val title: String,
    val body: String,
    val nextText: String
)

/**
 * Pure schedule calculator shared by UI live countdown, Kids Profiles status,
 * and background AlarmManager receiver. Includes cheerful Vietnamese time-of-day templates.
 */
object ViewingScheduleCalc {

    fun parseMinutes(hhMm: String): Int? {
        val parts = hhMm.take(5).split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatDurationMmSs(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val hours = s / 3600
        val mins = (s % 3600) / 60
        val secs = s % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    fun partOfDayVi(hour: Int): String = when (hour) {
        in 5..10 -> "sáng"
        in 11..12 -> "trưa"
        in 13..17 -> "chiều"
        in 18..21 -> "tối"
        else -> "đêm"
    }

    fun weekdayVi(dowMon0: Int): String = when (dowMon0) {
        0 -> "Thứ 2"
        1 -> "Thứ 3"
        2 -> "Thứ 4"
        3 -> "Thứ 5"
        4 -> "Thứ 6"
        5 -> "Thứ 7"
        else -> "Chủ nhật"
    }

    fun formatDaySummary(days: String): String {
        val clean = days.filter { it in '0'..'6' }.toSortedSet().joinToString("")
        return when (clean) {
            "0123456" -> "Hằng ngày"
            "01234" -> "T2–T6"
            "56" -> "T7–CN"
            "" -> "Chưa chọn ngày"
            else -> clean.map { ch ->
                when (ch) {
                    '0' -> "T2"
                    '1' -> "T3"
                    '2' -> "T4"
                    '3' -> "T5"
                    '4' -> "T6"
                    '5' -> "T7"
                    else -> "CN"
                }
            }.joinToString(", ")
        }
    }

    fun formatFriendlyDateTime(targetMillis: Long, nowMillis: Long): String {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetMillis }
        val hh = targetCal.get(Calendar.HOUR_OF_DAY)
        val mm = targetCal.get(Calendar.MINUTE)
        val timeText = "%02d:%02d".format(hh, mm)
        val part = partOfDayVi(hh)

        val nowDayKey = nowCal.get(Calendar.YEAR) * 400 + nowCal.get(Calendar.DAY_OF_YEAR)
        val targetDayKey = targetCal.get(Calendar.YEAR) * 400 + targetCal.get(Calendar.DAY_OF_YEAR)
        val dayDiff = targetDayKey - nowDayKey
        val dowMon0 = (targetCal.get(Calendar.DAY_OF_WEEK) + 5) % 7

        return when {
            dayDiff == 0 -> "$timeText $part nay"
            dayDiff == 1 -> "$timeText $part mai"
            else -> "$timeText $part ${weekdayVi(dowMon0)}"
        }
    }

    fun formatTemplate(template: String, kidName: String, nextTimeText: String): String {
        val safeKid = kidName.trim().ifEmpty { "bé" }
        val safeNext = nextTimeText.trim().ifEmpty { "khung giờ tiếp theo" }
        return template
            .replace("{ten_be}", safeKid)
            .replace("{gio_tiep_theo}", safeNext)
            .replace("{gio_tiep}", safeNext)
    }

    /**
     * Generates warm, encouraging Vietnamese copy tailored to time of day or manual parent lock.
     * Supports child-level or slot-level custom message override.
     */
    fun buildFriendlyMessage(
        kidName: String,
        nextTimeText: String,
        nowMillis: Long,
        isManualLock: Boolean,
        customBodyOverride: String = ""
    ): FriendlyMessageBundle {
        val safeKid = kidName.trim().ifEmpty { "bé" }
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        val hasNext = nextTimeText.isNotBlank()

        val (title, defaultBody, defaultNext) = when {
            isManualLock -> Triple(
                "Tạm nghỉ một chút nha, $safeKid!",
                "Ba mẹ vừa gửi lời nhắn cho $safeKid nghỉ mắt một lát.",
                if (hasNext) "Khung giờ tiếp theo của bé là $nextTimeText."
                else "Mình cùng đi uống nước hoặc chơi đồ chơi chút nhé!"
            )
            hour in 5..10 -> Triple(
                "Hết giờ xem rồi, $safeKid ơi!",
                "Tivi đi ngủ để nạp năng lượng, còn $safeKid đi ăn sáng và chuẩn bị đồ chơi nhé.",
                if (hasNext) "Hẹn gặp lại lúc $nextTimeText nhé!"
                else "Chúc $safeKid một buổi sáng thật vui tươi!"
            )
            hour in 11..13 -> Triple(
                "Giờ nghỉ trưa tới rồi, $safeKid ơi!",
                "Mình cùng nhắm mắt nghỉ ngơi một chút để chiều chơi thật sung nhé.",
                if (hasNext) "Lần tới xem TV sẽ là $nextTimeText nè!"
                else "Nghỉ trưa ngoan nha $safeKid!"
            )
            else -> Triple(
                "Tivi đi ngủ rồi, $safeKid ơi!",
                "Hôm nay $safeKid xem ngoan lắm! Giờ mình dọn đồ chơi và chuẩn bị đi ngủ thôi.",
                if (hasNext) "Hẹn gặp lại vào $nextTimeText nha!"
                else "Chúc $safeKid ngủ thật ngon nhé!"
            )
        }

        val body = if (customBodyOverride.isNotBlank()) {
            formatTemplate(customBodyOverride, safeKid, nextTimeText)
        } else {
            defaultBody
        }
        return FriendlyMessageBundle(title = title, body = body, nextText = defaultNext)
    }

    /** Returns (slot, startMillis, endMillis) if `nowMillis` is inside an enabled viewing slot. */
    fun findActiveWindow(slots: List<ViewingSlot>, nowMillis: Long): Triple<ViewingSlot, Long, Long>? {
        val enabled = slots.filter { it.enabled && it.days.isNotBlank() }
        if (enabled.isEmpty()) return null

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dowToday = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val dowYesterday = (dowToday + 6) % 7
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        for (slot in enabled) {
            val startMin = parseMinutes(slot.startTime) ?: continue
            val endMin = parseMinutes(slot.endTime) ?: continue
            if (startMin == endMin) continue

            if (startMin < endMin) {
                if (dowToday.toString() in slot.days && nowMin >= startMin && nowMin < endMin) {
                    return Triple(slot, dayAtMinutes(nowMillis, 0, startMin), dayAtMinutes(nowMillis, 0, endMin))
                }
            } else {
                if (dowToday.toString() in slot.days && nowMin >= startMin) {
                    return Triple(slot, dayAtMinutes(nowMillis, 0, startMin), dayAtMinutes(nowMillis, 1, endMin))
                }
                if (dowYesterday.toString() in slot.days && nowMin < endMin) {
                    return Triple(slot, dayAtMinutes(nowMillis, -1, startMin), dayAtMinutes(nowMillis, 0, endMin))
                }
            }
        }
        return null
    }

    /** Finds the nearest upcoming viewing slot strictly after `afterMillis` (next 8 days). */
    fun findNextSlot(slots: List<ViewingSlot>, afterMillis: Long): Pair<ViewingSlot, Long>? {
        val enabled = slots.filter { it.enabled && it.days.isNotBlank() }
        if (enabled.isEmpty()) return null

        var best: Pair<ViewingSlot, Long>? = null
        for (dayOffset in 0..7) {
            val baseCal = Calendar.getInstance().apply {
                timeInMillis = afterMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val dow = (baseCal.get(Calendar.DAY_OF_WEEK) + 5) % 7
            for (slot in enabled) {
                if (dow.toString() !in slot.days) continue
                val startMin = parseMinutes(slot.startTime) ?: continue
                val triggerMs = Calendar.getInstance().apply {
                    timeInMillis = baseCal.timeInMillis
                    set(Calendar.HOUR_OF_DAY, startMin / 60)
                    set(Calendar.MINUTE, startMin % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                if (triggerMs > afterMillis + 15_000L) {
                    if (best == null || triggerMs < best.second) {
                        best = slot to triggerMs
                    }
                }
            }
        }
        return best
    }

    fun computeChildStatus(
        child: ChildProfile,
        allSlots: List<ViewingSlot>,
        settings: FamilyTimerSettings,
        nowMillis: Long,
        extensionChildId: String,
        extensionUntilMillis: Long
    ): ChildLiveStatus {
        val childSlots = allSlots.filter { it.childId == child.id || (it.childId.isEmpty() && it.kidName.equals(child.name, ignoreCase = true)) }
        val extActive = extensionUntilMillis > nowMillis && (extensionChildId == child.id || extensionChildId.isEmpty())
        val activeWin = if (!child.isManuallyLocked) findActiveWindow(childSlots, nowMillis) else null
        val nextPair = findNextSlot(
            childSlots,
            if (activeWin != null) activeWin.third else if (extActive) extensionUntilMillis else nowMillis
        )
        val nextFriendly = nextPair?.let { formatFriendlyDateTime(it.second, nowMillis) }.orEmpty()

        return when {
            child.isManuallyLocked -> ChildLiveStatus(
                childId = child.id,
                isWatchingNow = false,
                isLocked = true,
                nextSlotFriendlyWhen = nextFriendly,
                summaryText = if (nextFriendly.isNotBlank()) "Đang khóa – Hẹn $nextFriendly" else "Đang khóa tạm thời"
            )
            extActive -> {
                val remMin = (((extensionUntilMillis - nowMillis) / 1000L).toInt().coerceAtLeast(0) + 59) / 60
                ChildLiveStatus(
                    childId = child.id,
                    isWatchingNow = true,
                    isLocked = false,
                    remainingMinutes = remMin,
                    warningMinutesLeft = if (remMin <= settings.warnBeforeMinutes) remMin else null,
                    nextSlotFriendlyWhen = nextFriendly,
                    summaryText = "Đang thưởng thêm (còn $remMin phút)"
                )
            }
            activeWin != null -> {
                val remSec = ((activeWin.third - nowMillis) / 1000L).toInt().coerceAtLeast(0)
                val remMin = (remSec + 59) / 60
                ChildLiveStatus(
                    childId = child.id,
                    isWatchingNow = true,
                    isLocked = false,
                    remainingMinutes = remMin,
                    warningMinutesLeft = computeWarningMin(remSec, settings),
                    nextSlotFriendlyWhen = nextFriendly,
                    summaryText = if (remMin <= settings.warnBeforeMinutes) {
                        "Sắp hết giờ (còn $remMin phút)"
                    } else {
                        "Đang xem (còn $remMin phút)"
                    }
                )
            }
            else -> ChildLiveStatus(
                childId = child.id,
                isWatchingNow = false,
                isLocked = false,
                nextSlotFriendlyWhen = nextFriendly,
                summaryText = if (nextFriendly.isNotBlank()) "Đang nghỉ – Hẹn $nextFriendly" else "Chưa đặt khung giờ"
            )
        }
    }

    fun computeStatus(
        slots: List<ViewingSlot>,
        children: List<ChildProfile>,
        selectedChildId: String,
        settings: FamilyTimerSettings,
        nowMillis: Long,
        extensionStartMillis: Long,
        extensionUntilMillis: Long,
        extensionKidName: String,
        extensionChildId: String
    ): ActiveSlotStatus {
        val selectedChild = if (selectedChildId != "all") {
            children.firstOrNull { it.id == selectedChildId }
        } else null

        val lockedChildIds = children.filter { it.isManuallyLocked }.map { it.id }.toSet()
        val scopedSlots = if (selectedChild != null) {
            slots.filter {
                it.childId == selectedChild.id ||
                    (it.childId.isEmpty() && it.kidName.equals(selectedChild.name, ignoreCase = true))
            }
        } else {
            slots.filter { it.childId.isEmpty() || it.childId !in lockedChildIds }
        }

        val extMatchesScope = extensionUntilMillis > nowMillis &&
            (selectedChild == null || extensionChildId.isEmpty() || extensionChildId == selectedChild.id)

        val isSelectedLocked = selectedChild?.isManuallyLocked == true && !extMatchesScope
        val activeWindow = if (!isSelectedLocked) findActiveWindow(scopedSlots, nowMillis) else null

        val nextPair = when {
            activeWindow != null -> findNextSlot(scopedSlots, activeWindow.third)
            extMatchesScope -> findNextSlot(scopedSlots, extensionUntilMillis)
            else -> findNextSlot(scopedSlots, nowMillis)
        }
        val nextFriendly = nextPair?.let { formatFriendlyDateTime(it.second, nowMillis) }.orEmpty()

        return when {
            isSelectedLocked -> ActiveSlotStatus(
                isLocked = true,
                activeChildId = selectedChild?.id.orEmpty(),
                activeKidName = selectedChild?.name.orEmpty(),
                activeLabel = "Đang khóa tạm thời",
                nextSlot = nextPair?.first,
                nextSlotLabel = nextPair?.first?.label.orEmpty(),
                nextSlotFriendlyWhen = nextFriendly
            )
            extMatchesScope -> {
                val remSec = ((extensionUntilMillis - nowMillis) / 1000L).toInt().coerceAtLeast(0)
                val totalSec = ((extensionUntilMillis - extensionStartMillis) / 1000L).toInt().coerceAtLeast(600)
                ActiveSlotStatus(
                    activeSlot = null,
                    activeChildId = extensionChildId,
                    isExtended = true,
                    activeKidName = extensionKidName.ifBlank { selectedChild?.name ?: "Bé" },
                    activeLabel = "Thưởng thêm giờ",
                    remainingSeconds = remSec,
                    totalSeconds = totalSec,
                    warningMinutesLeft = computeWarningMin(remSec, settings),
                    nextSlot = nextPair?.first,
                    nextSlotLabel = nextPair?.first?.label.orEmpty(),
                    nextSlotFriendlyWhen = nextFriendly
                )
            }
            activeWindow != null -> {
                val (slot, startMs, endMs) = activeWindow
                val remSec = ((endMs - nowMillis) / 1000L).toInt().coerceAtLeast(0)
                val totalSec = ((endMs - startMs) / 1000L).toInt().coerceAtLeast(60)
                ActiveSlotStatus(
                    activeSlot = slot,
                    activeChildId = slot.childId,
                    isExtended = false,
                    activeKidName = slot.kidName.ifBlank { "Bé" },
                    activeLabel = slot.label.ifBlank { "Giờ xem TV" },
                    remainingSeconds = remSec,
                    totalSeconds = totalSec,
                    warningMinutesLeft = computeWarningMin(remSec, settings),
                    nextSlot = nextPair?.first,
                    nextSlotLabel = nextPair?.first?.label.orEmpty(),
                    nextSlotFriendlyWhen = nextFriendly
                )
            }
            else -> ActiveSlotStatus(
                activeChildId = selectedChild?.id.orEmpty(),
                activeKidName = selectedChild?.name.orEmpty(),
                nextSlot = nextPair?.first,
                nextSlotLabel = nextPair?.first?.label.orEmpty(),
                nextSlotFriendlyWhen = nextFriendly
            )
        }
    }

    private fun computeWarningMin(remainingSec: Int, settings: FamilyTimerSettings): Int? {
        if (remainingSec <= 0) return null
        if (settings.warnOneMinuteEnabled && remainingSec <= 60) return 1
        if (remainingSec <= settings.warnBeforeMinutes * 60) return ((remainingSec + 59) / 60).coerceAtLeast(1)
        return null
    }

    /** Finds earliest upcoming warning or end alarm event for AlarmManager scheduling. */
    fun computeNextAlarm(
        slots: List<ViewingSlot>,
        settings: FamilyTimerSettings,
        nowMillis: Long,
        extensionUntilMillis: Long,
        extensionKidName: String = "Bé",
        lockedChildIds: Set<String> = emptySet()
    ): NextFamilyAlarm? {
        val candidates = mutableListOf<NextFamilyAlarm>()

        if (extensionUntilMillis > nowMillis + 1_000L) {
            addWindowEvents(
                candidates = candidates,
                endMs = extensionUntilMillis,
                slot = null,
                kidName = extensionKidName.ifBlank { "Bé" },
                stampPrefix = "ext_$extensionUntilMillis",
                settings = settings,
                nowMillis = nowMillis
            )
        }

        val enabled = slots.filter {
            it.enabled && it.days.isNotBlank() && (it.childId.isEmpty() || it.childId !in lockedChildIds)
        }
        for (dayOffset in 0..7) {
            val dayBase = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val dow = (dayBase.get(Calendar.DAY_OF_WEEK) + 5) % 7
            for (slot in enabled) {
                if (dow.toString() !in slot.days) continue
                val startMin = parseMinutes(slot.startTime) ?: continue
                val endMin = parseMinutes(slot.endTime) ?: continue
                if (startMin == endMin) continue
                val endDayOffset = if (endMin > startMin) dayOffset else dayOffset + 1
                val endMs = dayAtMinutes(nowMillis, endDayOffset, endMin)
                if (endMs <= nowMillis + 1_000L) continue
                addWindowEvents(
                    candidates = candidates,
                    endMs = endMs,
                    slot = slot,
                    kidName = slot.kidName.ifBlank { "Bé" },
                    stampPrefix = "${slot.id}_$endMs",
                    settings = settings,
                    nowMillis = nowMillis
                )
            }
        }
        return candidates.minByOrNull { it.triggerAtMillis }
    }

    private fun addWindowEvents(
        candidates: MutableList<NextFamilyAlarm>,
        endMs: Long,
        slot: ViewingSlot?,
        kidName: String,
        stampPrefix: String,
        settings: FamilyTimerSettings,
        nowMillis: Long
    ) {
        val warnMs = endMs - settings.warnBeforeMinutes * 60_000L
        if (settings.warnBeforeMinutes > 1 && warnMs > nowMillis + 2_000L) {
            candidates.add(
                NextFamilyAlarm(
                    triggerAtMillis = warnMs,
                    type = FamilyAlarmType.WARN_MAIN,
                    slot = slot,
                    kidName = kidName,
                    stamp = "${stampPrefix}_w${settings.warnBeforeMinutes}",
                    minutesLeft = settings.warnBeforeMinutes
                )
            )
        }
        if (settings.warnOneMinuteEnabled) {
            val warn1Ms = endMs - 60_000L
            if (warn1Ms > nowMillis + 2_000L) {
                candidates.add(
                    NextFamilyAlarm(
                        triggerAtMillis = warn1Ms,
                        type = FamilyAlarmType.WARN_ONE_MIN,
                        slot = slot,
                        kidName = kidName,
                        stamp = "${stampPrefix}_w1",
                        minutesLeft = 1
                    )
                )
            }
        }
        candidates.add(
            NextFamilyAlarm(
                triggerAtMillis = endMs,
                type = FamilyAlarmType.END,
                slot = slot,
                kidName = kidName,
                stamp = "${stampPrefix}_end",
                minutesLeft = 0
            )
        )
    }

    private fun dayAtMinutes(baseMillis: Long, dayOffset: Int, minutesOfDay: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, minutesOfDay / 60)
            set(Calendar.MINUTE, minutesOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
