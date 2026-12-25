package com.hachihi.remote.data

/** Liên kết mở app trên TV. Dùng market://launch?id=<package> để mở thẳng app đã cài, không hiện hộp chọn app/trình duyệt. */
object AppLinks {
    const val YOUTUBE_TV_PACKAGE = "com.google.android.youtube.tv"

    /** Phím trên remote thực chất là lệnh mở app (Android TV không có keycode YouTube). */
    val KEY_LINKS: Map<String, String> = mapOf(
        "YOUTUBE" to "market://launch?id=$YOUTUBE_TV_PACKAGE"
    )

    private val YOUTUBE_ROOT = Regex("^https?://(www\\.|m\\.)?youtube\\.com/?$", RegexOption.IGNORE_CASE)

    /** Link gốc youtube.com (kể cả shortcut đã lưu từ trước) -> mở thẳng app YouTube. */
    fun normalize(url: String): String =
        if (YOUTUBE_ROOT.matches(url.trim())) KEY_LINKS.getValue("YOUTUBE") else url
}
