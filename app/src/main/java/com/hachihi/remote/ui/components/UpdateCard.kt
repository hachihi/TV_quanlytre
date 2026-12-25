package com.hachihi.remote.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.Strings
import com.hachihi.remote.update.UpdateChecker
import com.hachihi.remote.update.UpdateResult
import kotlinx.coroutines.launch

@Composable
fun UpdateCard(lang: AppLang) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = remember { UpdateChecker.currentVersion(context) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateResult?>(null) }

    suspend fun runCheck() {
        busy = true
        result = UpdateChecker.check(context, lang)
        busy = false
    }

    // Tự kiểm tra một lần khi mở màn Cài đặt (chỉ khi đã cấu hình link cập nhật).
    LaunchedEffect(Unit) { if (Strings.UPDATE_JSON_URL.isNotBlank()) runCheck() }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                Strings.t(lang, "Phiên bản ${current.second}", "Version ${current.second}"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            val msg: String? = when (val r = result) {
                null -> null
                UpdateResult.NotConfigured -> Strings.t(lang, "Chưa cấu hình kênh cập nhật.", "Update channel is not configured.")
                UpdateResult.UpToDate -> Strings.t(lang, "Bạn đang dùng bản mới nhất.", "You are on the latest version.")
                is UpdateResult.Available -> Strings.t(lang, "Có bản mới ${r.versionName}", "New version ${r.versionName} available") +
                    (if (r.notes.isNotBlank()) "\n${r.notes}" else "")
                is UpdateResult.Error -> Strings.t(lang, "Không kiểm tra được: ${r.message}", "Update check failed: ${r.message}")
            }
            if (msg != null) Text(msg, style = MaterialTheme.typography.bodyMedium)

            val available = result as? UpdateResult.Available
            if (available != null) {
                Button(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(available.url))) } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(Strings.t(lang, "Tải bản cập nhật", "Download update")) }
            }
            OutlinedButton(
                onClick = { scope.launch { runCheck() } },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) Strings.t(lang, "Đang kiểm tra...", "Checking...") else Strings.t(lang, "Kiểm tra cập nhật", "Check for updates")) }
            if (Strings.PRIVACY_URL.startsWith("https://")) {
                TextButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Strings.PRIVACY_URL))) } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(Strings.t(lang, "Chính sách quyền riêng tư", "Privacy policy")) }
            }
        }
    }
}

/** Mở Google Form góp ý (nếu đã cấu hình) hoặc ứng dụng email với thông tin máy điền sẵn. */
fun openFeedback(context: Context, lang: AppLang) {
    if (Strings.FEEDBACK_URL.startsWith("https://")) {
        val formIntent = Intent(Intent.ACTION_VIEW, Uri.parse(Strings.FEEDBACK_URL))
        if (runCatching { context.startActivity(formIntent) }.isSuccess) return
    }
    val (code, name) = UpdateChecker.currentVersion(context)
    val body = Strings.t(lang, "Mô tả vấn đề / góp ý:\n\n\n", "Describe the issue / feedback:\n\n\n") +
        "—\nApp: $name ($code)\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}"
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(Strings.SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, Strings.t(lang, "Góp ý / Báo lỗi - HACHIHI Remote", "Feedback / Bug report - HACHIHI Remote"))
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching { context.startActivity(intent) }
}
