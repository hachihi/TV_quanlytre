package com.hachihi.remote.data

import java.util.Locale

object DeviceCatalog {
    val ITEMS: List<CatalogItem> = listOf(
        CatalogItem("TV Box", "FPT Play Box", "Android TV (Remote v2)", "remote", 6466, "Mã PIN hiện trên TV", "Cổng 6466 (điều khiển) và 6467 (ghép nối). Đã dùng ổn định trong app.", "Stable"),
        CatalogItem("TV Box", "Xiaomi", "Mi Box / Mi TV Stick (Android TV)", "remote", 6466, "Mã PIN hiện trên TV", "Cùng giao thức Android TV Remote v2, chưa kiểm thử riêng.", "Experimental"),
        CatalogItem("Smart TV", "Google / Android TV", "Google TV, Android TV (Sony, Philips, TCL Android...)", "remote", 6466, "Mã PIN hiện trên TV", "Dùng chung giao thức Remote v2. Hỗ trợ thật tùy từng model.", "Beta"),
        CatalogItem("Smart TV", "TCL", "Legacy Smart TV (ví dụ MS6586)", "tcl", 4123, "Không cần", "Chỉ gửi được phím, không mở được link. Mới xác nhận phím giảm âm lượng.", "Experimental"),
        CatalogItem("Smart TV", "TCL", "TCL Android TV", "remote", 6466, "Mã PIN hiện trên TV", "Thử cổng 6466. Nếu không mở, TV có thể thuộc dòng Legacy.", "Beta"),
        CatalogItem("Smart TV", "Samsung", "Tizen (2016 trở lên)", null, 8002, "Bấm cho phép trên TV", "Chưa có driver. Cổng thường 8001/8002.", "Planned"),
        CatalogItem("Smart TV", "LG", "webOS", null, 3000, "Bấm cho phép trên TV", "Chưa có driver. Cổng thường 3000/3001.", "Planned"),
        CatalogItem("Smart TV", "Roku", "Roku TV / Roku ECP", null, 8060, "Không cần", "Chưa có driver. Giao thức HTTP đơn giản.", "Planned"),
        CatalogItem("Smart TV", "Sony", "Bravia IP Control", null, 80, "PSK hoặc PIN", "Chưa có driver. Cần bật Remote Start / IP Control trên TV.", "Planned"),
        CatalogItem("Media Player", "Google", "Chromecast (chỉ phát file)", "cast", 8009, "Không cần", "Chỉ dùng để gửi video, ảnh, nhạc lên TV, không điều khiển phím.", "Beta"),
        CatalogItem("Khác", "Tùy chỉnh", "Tự nhập giao thức và cổng", "custom", 6466, "Tùy giao thức", "Chọn giao thức ở bên dưới. Chỉ hiện các giao thức app đã có driver.", "Experimental")
    )

    val DRIVERS: Map<String, String> = linkedMapOf(
        "remote" to "Android TV Remote v2",
        "tcl" to "TCL Legacy (TCP 4123)",
        "cast" to "Google Cast (chỉ phát file)"
    )

    val ANDROID_KEYS: Map<String, Int> = mapOf(
        "INFO" to 0, "TV" to 0, "GUIDE" to 0, "YOUTUBE" to 0, "ALLAPP" to 0,
        "APPSTORE" to 0, "SMARTTV" to 0, "RED" to 0, "GREEN" to 0, "YELLOW" to 0, "BLUE" to 0,
        "SOURCE" to 178, "DEL" to 67, "SETTINGS" to 176,
        "DPAD_UP" to 19, "DPAD_DOWN" to 20, "DPAD_LEFT" to 21, "DPAD_RIGHT" to 22, "DPAD_CENTER" to 23,
        "HOME" to 3, "BACK" to 4, "MENU" to 82,
        "VOLUME_UP" to 24, "VOLUME_DOWN" to 25, "VOLUME_MUTE" to 164,
        "MEDIA_PLAY_PAUSE" to 85, "MEDIA_STOP" to 86, "MEDIA_REWIND" to 89, "MEDIA_FAST_FORWARD" to 90,
        "POWER" to 26, "CHANNEL_UP" to 166, "CHANNEL_DOWN" to 167,
        "KEYCODE_0" to 7, "KEYCODE_1" to 8, "KEYCODE_2" to 9, "KEYCODE_3" to 10, "KEYCODE_4" to 11,
        "KEYCODE_5" to 12, "KEYCODE_6" to 13, "KEYCODE_7" to 14, "KEYCODE_8" to 15, "KEYCODE_9" to 16
    )

    val TCL_KEYMAP: Map<String, String> = mapOf(
        "DPAD_UP" to "UP", "DPAD_DOWN" to "DOWN", "DPAD_LEFT" to "LEFT", "DPAD_RIGHT" to "RIGHT",
        "DPAD_CENTER" to "OK", "BACK" to "BACK", "HOME" to "HOME", "MENU" to "MAINMENU",
        "VOLUME_UP" to "VOL_UP", "VOLUME_DOWN" to "VOL_DOWN", "VOLUME_MUTE" to "MUTE",
        "CHANNEL_UP" to "CH_UP", "CHANNEL_DOWN" to "CH_DOWN",
        "MEDIA_PLAY_PAUSE" to "PLAYPAUSE", "MEDIA_REWIND" to "REW", "MEDIA_FAST_FORWARD" to "FF",
        "SOURCE" to "SOURCE", "POWER" to "POWER", "SETTINGS" to "OPTION",
        "INFO" to "INFOWINDOW", "TV" to "TV", "GUIDE" to "GUIDE",
        "YOUTUBE" to "YOUTUBE", "ALLAPP" to "ALLAPP", "APPSTORE" to "APPSTORE", "SMARTTV" to "SMARTTV",
        "RED" to "RED", "GREEN" to "GREEN", "YELLOW" to "YELLOW", "BLUE" to "BLUE",
        "KEYCODE_0" to "0", "KEYCODE_1" to "1", "KEYCODE_2" to "2", "KEYCODE_3" to "3", "KEYCODE_4" to "4",
        "KEYCODE_5" to "5", "KEYCODE_6" to "6", "KEYCODE_7" to "7", "KEYCODE_8" to "8", "KEYCODE_9" to "9"
    )

    val TCL_ONLY_KEYS: Set<String> = setOf(
        "INFO", "TV", "GUIDE", "YOUTUBE", "ALLAPP", "APPSTORE", "SMARTTV",
        "RED", "GREEN", "YELLOW", "BLUE"
    )

    val TCL_ALL_KEYS: List<String> = listOf(
        "RED", "GREEN", "YELLOW", "BLUE", "INPUT", "TUNER", "VOL_UP", "CH_UP", "MUTE", "VOL_DOWN",
        "CH_DOWN", "LIST", "SMARTTV", "GUIDE", "MAINMENU", "UP", "INFOWINDOW", "LEFT", "OK",
        "RIGHT", "BACK", "DOWN", "EXIT", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "FAVORITE", "YOUTUBE", "AT", "APP", "PICTURE", "SOUND", "MTS", "CC", "USB", "OPTION",
        "SLEEP", "3D", "REW", "PLAYPAUSE", "FF", "PREVIOUS", "SUSPEND", "NEXT", "AIRCABLE", "HOME",
        "SEARCH", "I", "REC", "TV", "AMAZON", "VUDU", "MGO", "ZOOM_DOWN", "ZOOM_UP", "SLEEP_DOWN",
        "SLEEP_UP", "MEDIA", "SOURCE", "TEXT", "PLAY", "PAUSE", "FORMAT", "SCALE", "PRE_CH",
        "FREEZE", "EPG", "SUBTITLE", "DISPLAY", "LANG", "APPSTORE", "ALLAPP", "ECO", "POWER"
    )

    val DIAGNOSTIC_PORTS: List<Int> = listOf(
        4123, 5978, 6550, 6553, 9541, 9999, 10002, 49152, 56789, 56790,
        6466, 6467, 8009, 8008, 8060, 3000, 3001, 8001, 8002, 5555, 80, 443
    )

    val BRAND_PATTERNS: List<Pair<String, Regex>> = listOf(
        "FPT Play Box" to Regex("\\bfpt\\b|play.?box", RegexOption.IGNORE_CASE),
        "Xiaomi" to Regex("\\bxiaomi\\b|mi.?box|mi.?tv", RegexOption.IGNORE_CASE),
        "Samsung" to Regex("\\bsamsung\\b", RegexOption.IGNORE_CASE),
        "LG" to Regex("\\blg\\b", RegexOption.IGNORE_CASE),
        "Sony" to Regex("\\bsony\\b|bravia", RegexOption.IGNORE_CASE),
        "TCL" to Regex("\\btcl\\b|ms6586", RegexOption.IGNORE_CASE),
        "Hisense" to Regex("\\bhisense\\b", RegexOption.IGNORE_CASE),
        "Skyworth" to Regex("\\bskyworth\\b", RegexOption.IGNORE_CASE),
        "Apple" to Regex("apple.?tv", RegexOption.IGNORE_CASE),
        "Roku" to Regex("\\broku\\b", RegexOption.IGNORE_CASE),
        "NVIDIA" to Regex("\\bnvidia\\b|shield android", RegexOption.IGNORE_CASE),
        "Philips" to Regex("\\bphilips\\b", RegexOption.IGNORE_CASE),
        "Panasonic" to Regex("\\bpanasonic\\b|viera", RegexOption.IGNORE_CASE),
        "Toshiba" to Regex("\\btoshiba\\b", RegexOption.IGNORE_CASE),
        "Google" to Regex("\\bgoogle (?:inc|llc)\\b|^google$|chromecast", RegexOption.IGNORE_CASE)
    )

    private val NAME_MAP = listOf(
        "fpt" to ("FPT Play Box" to "Android"),
        "xiaomi" to ("Xiaomi" to "Mi"),
        "mi box" to ("Xiaomi" to "Mi"),
        "tcl" to ("TCL" to "Android"),
        "samsung" to ("Samsung" to "Tizen"),
        "tizen" to ("Samsung" to "Tizen"),
        "lg" to ("LG" to "webOS"),
        "webos" to ("LG" to "webOS"),
        "roku" to ("Roku" to "Roku"),
        "bravia" to ("Sony" to "Bravia"),
        "sony" to ("Sony" to "Bravia")
    )

    fun knownBrand(vararg values: String?): String {
        for (v in values) {
            val clean = v?.trim()?.take(150).orEmpty()
            if (clean.isEmpty()) continue
            for ((brand, regex) in BRAND_PATTERNS) {
                if (regex.containsMatchIn(clean)) return brand
            }
        }
        return ""
    }

    private fun findItem(brand: String, modelKeyword: String): CatalogItem? {
        return ITEMS.firstOrNull {
            it.brand == brand && it.model.lowercase(Locale.ROOT).contains(modelKeyword.lowercase(Locale.ROOT))
        }
    }

    fun suggest(ports: List<Int>, upnp: Map<String, String>, name: String = ""): IdentifySuggestion? {
        val text = listOf(
            upnp["manufacturer"].orEmpty(),
            upnp["modelName"].orEmpty(),
            upnp["friendlyName"].orEmpty(),
            name
        ).joinToString(" ").lowercase(Locale.ROOT)
        val brandByName = NAME_MAP.firstOrNull { (k, _) ->
            Regex("\\b${Regex.escape(k)}\\b").containsMatchIn(text)
        }?.second

        val reasons = mutableListOf<String>()
        var item: CatalogItem? = null
        var confidence = "thấp"

        when {
            6466 in ports && 6467 in ports -> {
                reasons.add("Mở cổng 6466 và 6467 (Android TV Remote v2)")
                if (brandByName != null && brandByName.first in setOf("FPT Play Box", "Xiaomi", "TCL")) {
                    item = findItem(brandByName.first, brandByName.second)
                    confidence = "cao"
                    reasons.add("Tên/hãng thiết bị khớp: ${brandByName.first}")
                }
                if (item == null) {
                    item = findItem("Google / Android TV", "Android")
                    confidence = "vừa"
                }
            }
            4123 in ports -> {
                reasons.add("Mở cổng 4123 (TV TCL đời cũ)")
                item = findItem("TCL", "Legacy")
                confidence = if ("tcl" in text) "cao" else "vừa"
            }
            8002 in ports || 8001 in ports -> {
                reasons.add("Mở cổng 8001/8002 (Samsung Tizen)")
                item = findItem("Samsung", "Tizen")
                confidence = if ("samsung" in text) "cao" else "vừa"
            }
            8060 in ports -> {
                reasons.add("Mở cổng 8060 (Roku ECP)")
                item = findItem("Roku", "Roku")
                confidence = "cao"
            }
            3000 in ports || 3001 in ports -> {
                reasons.add("Mở cổng 3000/3001 (LG webOS)")
                item = findItem("LG", "webOS")
                confidence = if ("lg" in text) "vừa" else "thấp"
            }
            brandByName?.first == "Sony" -> {
                reasons.add("Hãng báo qua UPnP: Sony")
                item = findItem("Sony", "Bravia")
                confidence = "vừa"
            }
            8009 in ports || 8008 in ports -> {
                reasons.add("Mở cổng Google Cast (8008/8009)")
                item = findItem("Google", "Chromecast")
                confidence = "vừa"
            }
        }
        val finalItem = item ?: return null
        val mfg = upnp["manufacturer"].orEmpty()
        val mdl = upnp["modelName"].orEmpty()
        if (mfg.isNotEmpty() || mdl.isNotEmpty()) {
            reasons.add("UPnP: " + listOf(mfg, mdl).filter { it.isNotEmpty() }.joinToString(" "))
        }
        return IdentifySuggestion(finalItem, confidence, reasons)
    }

    val SCHEDULE_KEY_LABELS_VI = linkedMapOf(
        "HOME" to "Trang chủ",
        "BACK" to "Quay lại",
        "DPAD_CENTER" to "OK",
        "DPAD_UP" to "Lên",
        "DPAD_DOWN" to "Xuống",
        "DPAD_LEFT" to "Trái",
        "DPAD_RIGHT" to "Phải",
        "VOLUME_UP" to "Tăng âm",
        "VOLUME_DOWN" to "Giảm âm",
        "VOLUME_MUTE" to "Tắt tiếng",
        "CHANNEL_UP" to "Kênh +",
        "CHANNEL_DOWN" to "Kênh −",
        "MEDIA_PLAY_PAUSE" to "Phát/Dừng"
    )

    val SCHEDULE_KEY_LABELS_EN = linkedMapOf(
        "HOME" to "Home",
        "BACK" to "Back",
        "DPAD_CENTER" to "OK",
        "DPAD_UP" to "Up",
        "DPAD_DOWN" to "Down",
        "DPAD_LEFT" to "Left",
        "DPAD_RIGHT" to "Right",
        "VOLUME_UP" to "Volume +",
        "VOLUME_DOWN" to "Volume −",
        "VOLUME_MUTE" to "Mute",
        "CHANNEL_UP" to "Channel +",
        "CHANNEL_DOWN" to "Channel −",
        "MEDIA_PLAY_PAUSE" to "Play/Pause"
    )
}
