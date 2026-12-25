package com.hachihi.remote.scheduling

import com.hachihi.remote.data.ChildProfile
import java.util.Calendar

/** Friendly helpers for mapping TV app identifiers, formatting daily viewing totals, and picking today/tomorrow school timetable. */
object FriendlyAppAndTimetable {

    private val DAY_NAMES = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
    val SHORT_DAY_LABELS = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    fun dayName(dayIndexMonZero: Int): String = DAY_NAMES.getOrElse(dayIndexMonZero) { "Hôm nay" }

    /** Maps raw TV app package/ID strings to clean, friendly Vietnamese names (zero technical package IDs). */
    fun friendlyTvAppName(rawApp: String): String {
        val low = rawApp.trim().lowercase()
        if (low.isEmpty()) return ""
        return when {
            "youtube.tvkids" in low || "kids" in low -> "YouTube Kids"
            "youtube" in low -> "YouTube"
            "netflix" in low -> "Netflix"
            "fpt" in low -> "FPT Play"
            "vieon" in low -> "VieON"
            "tv360" in low -> "TV360"
            "vtv" in low -> "VTV Go"
            "disney" in low -> "Disney+"
            "prime" in low || "amazon" in low -> "Prime Video"
            "spotify" in low -> "Spotify"
            "kodi" in low -> "Kodi"
            "iqiyi" in low -> "iQIYI"
            "wetv" in low -> "WeTV"
            "galaxy" in low -> "Galaxy Play"
            "mytv" in low -> "MyTV"
            "kplus" in low -> "K+"
            "clip" in low -> "Clip TV"
            "launcher" in low || "home" in low -> "Màn hình chính"
            rawApp.contains('.') -> rawApp.substringAfterLast('.').replaceFirstChar { it.uppercase() }.take(18)
            else -> rawApp.trim().take(24)
        }
    }

    /** Formats seconds or minutes into natural Vietnamese duration like "45 phút" or "1 giờ 15 phút". */
    fun formatFriendlyMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "$h giờ $m phút"
            h > 0 -> "$h giờ"
            else -> "$m phút"
        }
    }

    fun formatWatchedVsLimit(watchedSeconds: Int, limitMinutes: Int): String {
        val watchedMin = (watchedSeconds / 60).coerceAtLeast(0)
        return "Hôm nay đã xem ${formatFriendlyMinutes(watchedMin)} / tối đa ${formatFriendlyMinutes(limitMinutes)}"
    }

    /** Returns Pair(title, subjects) for today (before noon) or tomorrow (afternoon/evening). */
    fun nextRelevantTimetable(
        child: ChildProfile?,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<String, String>? {
        val map = child?.timetable ?: return null
        if (map.isEmpty()) return null
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val todayIdx = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0..Sun=6
        val showTomorrow = hour >= 12
        val targetIdx = if (showTomorrow) (todayIdx + 1) % 7 else todayIdx
        val targetSubjects = map[targetIdx]?.trim().orEmpty()
        if (targetSubjects.isNotEmpty()) {
            val prefix = if (showTomorrow) "Lịch học ngày mai (${DAY_NAMES[targetIdx]})" else "Lịch học hôm nay (${DAY_NAMES[targetIdx]})"
            return prefix to targetSubjects
        }
        // Fallback: search next upcoming day with timetable entry
        for (offset in 1..6) {
            val idx = (todayIdx + offset) % 7
            val subj = map[idx]?.trim().orEmpty()
            if (subj.isNotEmpty()) {
                val prefix = if (offset == 1) "Lịch học ngày mai (${DAY_NAMES[idx]})" else "Lịch học ${DAY_NAMES[idx]}"
                return prefix to subj
            }
        }
        return null
    }
}
