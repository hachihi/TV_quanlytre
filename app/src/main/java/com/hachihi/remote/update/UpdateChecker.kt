package com.hachihi.remote.update

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.Strings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateResult {
    data object NotConfigured : UpdateResult()
    data object UpToDate : UpdateResult()
    data class Available(val versionName: String, val notes: String, val url: String) : UpdateResult()
    data class Error(val message: String) : UpdateResult()
}

/**
 * Kiểm tra cập nhật qua một file JSON công khai (host trên GitHub raw, website riêng...):
 * {"versionCode":248,"versionName":"2.4.8","notes_vi":"...","notes_en":"...","url":"https://..."}
 * "url" trống => mở trang app trên Google Play.
 */
object UpdateChecker {
    fun currentVersion(context: Context): Pair<Long, String> {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return PackageInfoCompat.getLongVersionCode(info) to (info.versionName ?: "?")
    }

    suspend fun check(context: Context, lang: AppLang): UpdateResult = withContext<UpdateResult>(Dispatchers.IO) {
        val endpoint = Strings.UPDATE_JSON_URL
        if (endpoint.isBlank()) return@withContext UpdateResult.NotConfigured
        if (!endpoint.startsWith("https://")) return@withContext UpdateResult.Error("URL cập nhật phải dùng https")
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) return@withContext UpdateResult.Error("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val j = JSONObject(body)
            val remoteCode = j.optLong("versionCode", 0L)
            val (localCode, _) = currentVersion(context)
            if (remoteCode <= localCode) return@withContext UpdateResult.UpToDate
            val notes = if (lang == AppLang.EN) j.optString("notes_en") else j.optString("notes_vi")
            val url = j.optString("url").takeIf { it.startsWith("https://") }
                ?: "https://play.google.com/store/apps/details?id=${context.packageName}"
            UpdateResult.Available(j.optString("versionName", remoteCode.toString()), notes, url)
        } catch (e: Exception) {
            UpdateResult.Error(e.message ?: e.javaClass.simpleName)
        } finally {
            conn?.disconnect()
        }
    }
}
