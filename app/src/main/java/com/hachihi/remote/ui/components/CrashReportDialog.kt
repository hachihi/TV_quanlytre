package com.hachihi.remote.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.Strings
import com.hachihi.remote.diagnostics.CrashReporter

/** Hiện khi lần chạy trước app đóng đột ngột: cho người dùng chọn gửi báo lỗi hoặc bỏ qua. */
@Composable
fun CrashReportDialog(lang: AppLang) {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashReporter.pending(context)) }
    val text = report ?: return

    AlertDialog(
        onDismissRequest = {
            CrashReporter.clear(context)
            report = null
        },
        title = { Text(Strings.t(lang, "Ứng dụng đã đóng đột ngột", "The app closed unexpectedly")) },
        text = {
            Text(
                Strings.t(
                    lang,
                    "Rất tiếc, lần trước ứng dụng gặp lỗi. Bạn có muốn gửi báo lỗi (chỉ gồm thông tin kỹ thuật, không có dữ liệu cá nhân) để chúng tôi khắc phục không?",
                    "Sorry, the app hit an error last time. Send a report (technical details only, no personal data) so we can fix it?"
                )
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:")
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(Strings.SUPPORT_EMAIL))
                    putExtra(Intent.EXTRA_SUBJECT, Strings.t(lang, "Báo lỗi ứng dụng - Smart Remote", "Crash report - Smart Remote"))
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching { context.startActivity(intent) }
                CrashReporter.clear(context)
                report = null
            }) { Text(Strings.t(lang, "Gửi báo lỗi", "Send report")) }
        },
        dismissButton = {
            TextButton(onClick = {
                CrashReporter.clear(context)
                report = null
            }) { Text(Strings.t(lang, "Bỏ qua", "Dismiss")) }
        }
    )
}
