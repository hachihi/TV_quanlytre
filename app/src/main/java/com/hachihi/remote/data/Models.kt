package com.hachihi.remote.data

enum class DeviceMode(val id: String, val defaultPort: Int, val displayLabel: String) {
    REMOTE("remote", 6466, "Android TV"),
    TCL("tcl", 4123, "TCL Legacy"),
    CAST("cast", 8009, "Cast"),
    SAMSUNG("samsung", 8002, "Samsung Tizen"),
    LG("lg", 3001, "LG webOS"),
    ROKU("roku", 8060, "Roku"),
    SONY("sony", 80, "Sony Bravia");

    companion object {
        fun fromId(id: String): DeviceMode = entries.firstOrNull { it.id == id } ?: REMOTE
    }
}

enum class ConnectionState(val id: String) {
    CONNECTED("connected"),
    CONNECTING("connecting"),
    RECONNECTING("reconnecting"),
    PAIRING("pairing"),
    ERROR("error"),
    OFFLINE("offline"),
    UNKNOWN("unknown"),
    CAST("cast")
}

enum class ThemeMode(val id: String) {
    DAY("day"),
    NIGHT("night"),
    DAWN("dawn"),
    DUSK("dusk"),
    AUTO("auto"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String): ThemeMode = entries.firstOrNull { it.id == id } ?: DAY
    }
}

enum class AppLang(val id: String) {
    VI("vi"),
    EN("en");

    companion object {
        fun fromId(id: String): AppLang = entries.firstOrNull { it.id == id } ?: VI
    }
}

enum class RemoteSkin(val id: String) {
    BLACK("black"),
    GREY("grey");

    companion object {
        fun fromId(id: String): RemoteSkin = entries.firstOrNull { it.id == id } ?: BLACK
    }
}

enum class RemoteLayout(val id: String) {
    AUTO("auto"),
    FPT("fpt"),
    TCL("tcl");

    companion object {
        fun fromId(id: String): RemoteLayout = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class TvDevice(
    val id: Int,
    val name: String,
    val ip: String,
    val mode: DeviceMode,
    val port: Int,
    val state: ConnectionState = if (mode == DeviceMode.CAST) ConnectionState.CAST else ConnectionState.UNKNOWN,
    val statusText: String = "",
    val error: String = "",
    val isOn: Boolean? = null,
    val currentApp: String = "",
    val volumeLevel: Int = 0,
    val volumeMax: Int = 0,
    val isMuted: Boolean = false,
    val pairSecondsLeft: Int = 0
)

data class CatalogItem(
    val category: String,
    val brand: String,
    val model: String,
    val driver: String?, // "remote", "tcl", "cast", "custom", or null (Planned)
    val defaultPort: Int,
    val authMethod: String,
    val notes: String,
    val status: String // "Stable", "Beta", "Experimental", "Planned"
)

data class IdentifySuggestion(
    val item: CatalogItem,
    val confidence: String, // "cao"/"high", "vừa"/"medium", "thấp"/"low"
    val reasons: List<String>
)

data class DiscoveredDevice(
    val ip: String,
    val name: String,
    val brand: String = "",
    val brandHint: String = "",
    val model: String = "",
    val ports: List<Int> = emptyList(),
    val mode: DeviceMode? = null,
    val suggestion: IdentifySuggestion? = null,
    val mac: String = "",
    val macSource: String = "",
    val reportedMacs: List<String> = emptyList(),
    val sources: List<String> = emptyList(),
    val verifiedProtocols: List<String> = emptyList(),
    val deviceKind: String = "candidate", // "tv_candidate", "media", "non_tv", "candidate", "unidentified"
    val osPlatform: String = "unknown",
    val confidenceScore: Int = 0,
    val confidenceLevel: String = "low",
    val hostname: String = "",
    val network: String = "",
    val scope: String = "local",
    val added: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis() / 1000L
)

data class ScanBatchSummary(
    val network: String,
    val scope: String,
    val scanned: Int,
    val detected: Int
)

data class ScanReport(
    val generatedAtIso: String,
    val networks: List<String>,
    val scannedCount: Int,
    val durationSeconds: Double,
    val aliveCount: Int,
    val warnings: List<String>,
    val summary: List<ScanBatchSummary>,
    val devices: List<DiscoveredDevice>,
    val others: List<DiscoveredDevice>,
    val reportOthers: List<DiscoveredDevice>
)

data class AppShortcut(
    val id: Int,
    val name: String,
    val appUrl: String
)

data class ScheduleEntry(
    val id: Int,
    val time: String,
    val days: String, // "0123456" where Mon=0..Sun=6
    val date: String, // "YYYY-MM-DD" or empty for weekly
    val action: String, // newline-separated actions: on, off, app:..., key:...
    val targetIds: List<Int>,
    val lastRun: String = "",
    val result: String = ""
)

data class LogEntry(
    val id: Int,
    val timeUtc: String,
    val device: String,
    val action: String,
    val result: String
)

data class FavoriteChannel(
    val id: String,
    val name: String,
    val number: String
)

data class SceneAction(
    val id: String,
    val name: String,
    val appUrl: String,
    val volumeDelta: Int,
    val sleepMinutes: Int
)

data class ParentalLockState(
    val enabled: Boolean = false,
    val hasPin: Boolean = false,
    val startTime: String = "06:00",
    val endTime: String = "21:00",
    val overrideUntilMillis: Long = 0L,
    val isLockedNow: Boolean = false
)

data class DeviceGroup(
    val name: String,
    val ids: List<Int>
)

data class CastQueueItem(
    val id: String,
    val name: String,
    val uriString: String,
    val mimeType: String,
    val subtitleUriString: String = "",
    val isImage: Boolean = false,
    val error: String = ""
)

data class TclKeyStatus(
    val key: String,
    val mappedNames: List<String>,
    val result: String // "", "ok", "fail", "unsure"
    ,
    val timestamp: String
)

data class TclDiagnosticReport(
    val ip: String,
    val timestamp: String,
    val ports: Map<Int, Pair<String, Int?>>,
    val upnp: Map<String, String>,
    val dialUrl: String,
    val dialYoutubeStatus: String,
    val castState: String
)

data class CommandFeedback(
    val deviceName: String,
    val ok: Boolean,
    val message: String
)

data class AppPreferences(
    val lang: AppLang = AppLang.VI,
    val themeMode: ThemeMode = ThemeMode.DAY,
    val remoteSkin: RemoteSkin = RemoteSkin.BLACK,
    val remoteLayout: RemoteLayout = RemoteLayout.AUTO,
    val touchpadMode: Boolean = false,
    val extraScanRanges: List<String> = emptyList(),
    val selectedIds: List<Int> = emptyList(),
    val favoriteIds: List<Int> = emptyList(),
    val imageSlideSeconds: Int = 10,
    val repeatQueue: Boolean = false
)

/** Trạng thái gửi lệnh gần nhất, hiển thị bằng đèn LED trên remote. */
enum class SendStatus { IDLE, SENDING, OK, FAIL }

/** Hồ sơ từng bé trong gia đình với avatar, màu pastel, hạn mức ngày, thời khóa biểu và lời nhắn riêng. */
data class ChildProfile(
    val id: String,
    val name: String,
    val avatarId: String = "bunny",
    val accentColorHex: String = "#FF9F68",
    val isManuallyLocked: Boolean = false,
    val customMessage: String = "",
    val dailyLimitMinutes: Int = 90,
    val timetable: Map<Int, String> = emptyMap() // 0=T2..6=CN -> môn học
) {
    companion object {
        val AVATAR_IDS = listOf("bunny", "bear", "cat", "chick", "fox", "panda", "star", "heart")
        val ACCENT_HEX_OPTIONS = listOf(
            "#FF9F68", // Cam đào
            "#7BC47F", // Xanh bơ dịu
            "#7A86CB", // Xanh tím pastel
            "#FFD166", // Vàng mật ong
            "#F2A6B8", // Hồng phấn
            "#78B7D0"  // Xanh da trời dịu
        )
        val DAILY_LIMIT_PRESETS = listOf(30, 45, 60, 90, 120, 150, 180)
    }
}

/** Khung giờ xem TV thân thiện dành cho bé theo ngày trong tuần. */
data class ViewingSlot(
    val id: String,
    val childId: String = "",
    val kidName: String,
    val label: String,
    val startTime: String, // "HH:mm"
    val endTime: String,   // "HH:mm"
    val days: String,      // "0123456" (Mon=0..Sun=6)
    val enabled: Boolean = true,
    val customMessage: String = "",
    val targetDeviceIds: List<Int> = emptyList()
)

/** Cài đặt chung của gia đình cho nhắc nhở và lời nhắn thân thiện. */
data class FamilyTimerSettings(
    val warnBeforeMinutes: Int = 5,
    val warnOneMinuteEnabled: Boolean = true,
    val chimeEnabled: Boolean = true,
    val autoPowerOff: Boolean = true,
    val messageTemplate: String = DEFAULT_MESSAGE_TEMPLATE,
    val nextSlotTemplate: String = DEFAULT_NEXT_SLOT_TEMPLATE,
    val parentsWatchingMode: Boolean = false
) {
    companion object {
        const val DEFAULT_MESSAGE_TEMPLATE =
            "Tivi cũng cần đi ngủ để nạp năng lượng đấy, {ten_be} đi chơi đồ chơi hoặc đọc sách thôi!"
        const val DEFAULT_NEXT_SLOT_TEMPLATE =
            "Hẹn gặp lại lúc {gio_tiep} nhé!"
        val QUICK_MESSAGES = listOf(
            "Đến giờ ăn cơm rồi con ơi!",
            "Đến giờ học bài rồi nhé!",
            "Nhớ uống một cốc nước nha!",
            "Rửa tay sạch sẽ trước khi ăn!",
            "Chào tạm biệt tivi đi ngủ nhé!"
        )
    }
}

/** Sự kiện hết giờ đang chờ hiển thị trên màn hình gia đình. */
data class PendingTimeUpEvent(
    val stamp: String,
    val childId: String = "",
    val kidName: String,
    val title: String,
    val message: String,
    val nextSlotText: String,
    val tvStatusNote: String = "",
    val isManualLock: Boolean = false,
    val timetableTitle: String = "",
    val timetableSubjects: String = ""
)

/** Bảng xem nhanh lời nhắn hoặc Thời khóa biểu gửi lên TV / xem trên điện thoại. */
data class TvBoardEvent(
    val childName: String,
    val title: String,
    val message: String,
    val watchedSummary: String = "",
    val progressFraction: Float = 0f,
    val timetableTitle: String = "",
    val timetableSubjects: String = "",
    val castNote: String = "",
    val isTimetableBoard: Boolean = false,
    val timetableMap: Map<Int, String> = emptyMap(),
    val accentColorHex: String = "#FF9F68"
)

/** Trạng thái trực tiếp của từng bé để hiển thị trên danh sách Kids Profiles. */
data class ChildLiveStatus(
    val childId: String,
    val isWatchingNow: Boolean = false,
    val isLocked: Boolean = false,
    val remainingMinutes: Int = 0,
    val warningMinutesLeft: Int? = null,
    val nextSlotFriendlyWhen: String = "",
    val summaryText: String = "",
    val watchedSecondsToday: Int = 0,
    val dailyLimitMinutes: Int = 90
)

/** Trạng thái khung giờ đang xem & khung giờ tiếp theo (cập nhật mỗi giây). */
data class ActiveSlotStatus(
    val activeSlot: ViewingSlot? = null,
    val activeChildId: String = "",
    val isExtended: Boolean = false,
    val isLocked: Boolean = false,
    val activeKidName: String = "",
    val activeLabel: String = "",
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val warningMinutesLeft: Int? = null,
    val nextSlot: ViewingSlot? = null,
    val nextSlotLabel: String = "",
    val nextSlotFriendlyWhen: String = ""
)



