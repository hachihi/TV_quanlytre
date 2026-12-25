package com.hachihi.remote.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.Strings
import com.hachihi.remote.mirror.RotationControl
import com.hachihi.remote.mirror.ScreenRotationMode

/**
 * Chiếu nguyên màn hình điện thoại lên TV bằng tính năng Cast / Smart View có sẵn của máy
 * (độ trễ thấp, có cả âm thanh). TV / box phải hỗ trợ Google Cast (FPT Play Box, Chromecast, Android TV...).
 */
@Composable
fun ScreenMirrorCard(lang: AppLang) {
    val context = LocalContext.current
    var showHelp by remember { mutableStateOf(false) }
    var rotationInfo by remember { mutableStateOf<String?>(null) }

    fun setRotation(mode: ScreenRotationMode, label: String) {
        if (!RotationControl.canWrite(context)) {
            // Lần đầu: mở màn hình cấp quyền, người dùng bật rồi quay lại bấm lại nút.
            rotationInfo = Strings.t(
                lang,
                "Hãy bật quyền \"Sửa đổi cài đặt hệ thống\" cho app, rồi quay lại và bấm lại nút này.",
                "Allow \"Modify system settings\" for this app, then come back and tap this button again."
            )
            runCatching { context.startActivity(RotationControl.requestPermissionIntent(context)) }
            return
        }
        rotationInfo = if (RotationControl.apply(context, mode)) {
            Strings.t(lang, "Đã đặt màn hình: $label", "Screen set to: $label")
        } else {
            Strings.t(lang, "Máy không cho đổi hướng xoay. Hãy dùng thanh cài đặt nhanh.", "This phone refused the change. Use Quick Settings instead.")
        }
    }

    fun startMirroring() {
        if (!com.hachihi.remote.mirror.ScreenMirror.openCastPicker(context)) showHelp = true
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                Strings.t(lang, "Chiếu màn hình điện thoại", "Mirror phone screen"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                Strings.t(
                    lang,
                    "Chiếu toàn bộ màn hình và âm thanh lên TV / Box. Điện thoại và TV cần chung Wi-Fi.",
                    "Cast your whole screen and audio to the TV / box. Phone and TV must be on the same Wi-Fi."
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = { startMirroring() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(Strings.t(lang, "Chiếu màn hình lên TV", "Mirror screen to TV"))
            }

            Text(
                Strings.t(lang, "Hướng màn hình khi chiếu", "Screen orientation while mirroring"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val autoLabel = Strings.t(lang, "Tự động", "Auto")
                val landLabel = Strings.t(lang, "Ngang", "Landscape")
                val portLabel = Strings.t(lang, "Dọc", "Portrait")
                OutlinedButton(onClick = { setRotation(ScreenRotationMode.AUTO, autoLabel) }, modifier = Modifier.weight(1f)) { Text(autoLabel) }
                OutlinedButton(onClick = { setRotation(ScreenRotationMode.LANDSCAPE, landLabel) }, modifier = Modifier.weight(1f)) { Text(landLabel) }
                OutlinedButton(onClick = { setRotation(ScreenRotationMode.PORTRAIT, portLabel) }, modifier = Modifier.weight(1f)) { Text(portLabel) }
            }
            Text(
                rotationInfo ?: Strings.t(
                    lang,
                    "Chọn Ngang rồi mở video / game ở chế độ toàn màn hình: hình sẽ lấp đầy TV, không còn viền đen hai bên.",
                    "Pick Landscape, then play video / games full screen: the picture fills the TV with no side bars."
                ),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("OK") } },
            title = { Text(Strings.t(lang, "Chiếu màn hình thủ công", "Mirror manually")) },
            text = {
                Text(
                    Strings.t(
                        lang,
                        "Máy bạn không mở được màn hình Cast trực tiếp.\n\n1. Vuốt từ trên xuống để mở bảng điều khiển nhanh.\n2. Chọn Cast / Smart View / Phản chiếu màn hình (có thể cần vuốt sang trang kế hoặc bấm nút sửa).\n3. Chọn TV / Box của bạn và bấm Bắt đầu.",
                        "Your phone can't open the Cast screen directly.\n\n1. Swipe down to open Quick Settings.\n2. Tap Cast / Smart View / Screen mirroring (you may need to swipe or edit the tiles).\n3. Pick your TV / box and tap Start."
                    )
                )
            }
        )
    }
}
