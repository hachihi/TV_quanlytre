package com.hachihi.remote.diagnostics

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Cơ chế an toàn: nếu app bị đóng đột ngột, lưu lại báo cáo lỗi (không gửi đi đâu cả).
 * Lần mở sau app hỏi người dùng có muốn gửi báo lỗi qua email hay không.
 */
object CrashReporter {
    private const val FILE = "last_crash.txt"
    private const val MAX_CHARS = 6000

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { File(app.filesDir, FILE).writeText(buildReport(app, thread, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Báo cáo của lần đóng đột ngột gần nhất, hoặc null nếu không có. */
    fun pending(context: Context): String? = runCatching {
        File(context.applicationContext.filesDir, FILE).takeIf { it.exists() }?.readText()
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.applicationContext.filesDir, FILE).delete() }
    }

    private fun buildReport(app: Context, thread: Thread, error: Throwable): String {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val version = runCatching {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrDefault("?")
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("Time: $time")
            appendLine("App: $version")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(sw.toString())
        }.take(MAX_CHARS)
    }
}
