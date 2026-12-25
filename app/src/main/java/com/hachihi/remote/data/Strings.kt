package com.hachihi.remote.data

object Strings {
    /** ĐỔI TRƯỚC KHI PHÁT HÀNH: email nhận góp ý/báo lỗi của khách hàng. */
    const val SUPPORT_EMAIL = "support@example.com"
    /** ĐỔI TRƯỚC KHI PHÁT HÀNH: link tới file update.json (xem update.json mẫu ở thư mục gốc dự án). Để trống = tắt kiểm tra cập nhật. */
    const val UPDATE_JSON_URL = ""
    /** ĐỔI TRƯỚC KHI PHÁT HÀNH: link trang Chính sách quyền riêng tư (https). Để trống = ẩn nút. */
    const val PRIVACY_URL = ""
    const val FEEDBACK_URL = ""

    fun t(lang: AppLang, vi: String, en: String): String =
        if (lang == AppLang.EN) en else vi

    fun stateLabel(lang: AppLang, state: ConnectionState): String = when (state) {
        ConnectionState.CONNECTED -> t(lang, "Đã kết nối", "Connected")
        ConnectionState.CONNECTING -> t(lang, "Đang kết nối…", "Connecting…")
        ConnectionState.RECONNECTING -> t(lang, "Đang nối lại…", "Reconnecting…")
        ConnectionState.PAIRING -> t(lang, "Chờ mã PIN", "Pairing PIN")
        ConnectionState.ERROR -> t(lang, "Lỗi kết nối", "Error")
        ConnectionState.OFFLINE -> t(lang, "Mất kết nối", "Offline")
        ConnectionState.CAST -> t(lang, "Chỉ phát file (Cast)", "Cast only")
        ConnectionState.UNKNOWN -> t(lang, "Chưa kết nối", "Not connected")
    }

    fun modeLabel(mode: DeviceMode): String = when (mode) {
        DeviceMode.REMOTE -> "Android TV"
        DeviceMode.TCL -> "TCL Legacy"
        DeviceMode.CAST -> "Google Cast"
        DeviceMode.SAMSUNG -> "Samsung Tizen"
        DeviceMode.LG -> "LG webOS"
        DeviceMode.ROKU -> "Roku"
        DeviceMode.SONY -> "Sony Bravia"
    }

    fun themeLabel(lang: AppLang, mode: ThemeMode): String = when (mode) {
        ThemeMode.DAY -> t(lang, "Ban ngày", "Day")
        ThemeMode.NIGHT -> t(lang, "Ban đêm", "Night")
        ThemeMode.DAWN -> t(lang, "Bình minh", "Dawn")
        ThemeMode.DUSK -> t(lang, "Hoàng hôn", "Dusk")
        ThemeMode.AUTO -> t(lang, "Tự động theo giờ", "Auto by time")
        ThemeMode.SYSTEM -> t(lang, "Theo hệ thống", "Follow system")
    }

    fun dayNames(lang: AppLang): List<String> =
        if (lang == AppLang.EN) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    fun actionLabel(lang: AppLang, action: String, shortcuts: List<AppShortcut>): String = when {
        action == "on" -> t(lang, "Bật Box", "Power On")
        action == "off" -> t(lang, "Tắt Box", "Power Off")
        action.startsWith("key:") -> {
            val k = action.removePrefix("key:")
            val map = if (lang == AppLang.EN) DeviceCatalog.SCHEDULE_KEY_LABELS_EN else DeviceCatalog.SCHEDULE_KEY_LABELS_VI
            t(lang, "Nhấn ", "Press ") + (map[k] ?: k)
        }
        action.startsWith("app:") -> {
            val u = action.removePrefix("app:")
            val appName = shortcuts.firstOrNull { it.appUrl == u }?.name ?: u
            t(lang, "Mở ", "Open ") + appName
        }
        else -> action
    }

    fun parseVoiceCommand(transcript: String, shortcuts: List<AppShortcut>): String? {
        val c = transcript.lowercase().trim()
        val matchedApp = shortcuts.firstOrNull {
            val nm = it.name.lowercase()
            c.contains("mở $nm") || c.contains("open $nm")
        }
        if (matchedApp != null) return "app:${matchedApp.appUrl}"

        val patterns = listOf(
            Regex("(tắt|mở) tiếng|\\b(un)?mute") to "key:VOLUME_MUTE",
            Regex("tắt (ti ?vi|tv|box|máy|tất cả)|turn off") to "off",
            Regex("(bật|mở) (ti ?vi|tv|box|máy|tất cả)|turn on") to "on",
            Regex("(tăng|to) .*(tiếng|âm)|to lên|volume up|louder") to "key:VOLUME_UP",
            Regex("(giảm|nhỏ) .*(tiếng|âm)|nhỏ lại|volume down|quieter") to "key:VOLUME_DOWN",
            Regex("trang chủ|home") to "key:HOME",
            Regex("quay lại|back") to "key:BACK",
            Regex("dừng|phát|pause|play") to "key:MEDIA_PLAY_PAUSE",
            Regex("đồng ý|chọn|ok|select") to "key:DPAD_CENTER",
            Regex("lên|up") to "key:DPAD_UP",
            Regex("xuống|down") to "key:DPAD_DOWN",
            Regex("trái|left") to "key:DPAD_LEFT",
            Regex("phải|right") to "key:DPAD_RIGHT"
        )
        return patterns.firstOrNull { it.first.containsMatchIn(c) }?.second
    }
}
