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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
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
