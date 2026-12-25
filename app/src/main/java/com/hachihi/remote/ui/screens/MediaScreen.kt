package com.hachihi.remote.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.MainUiState
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.CastQueueItem
import com.hachihi.remote.data.Strings
import com.hachihi.remote.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaScreen(
    state: MainUiState,
    onPickFiles: () -> Unit,
    onPlayQueue: (String?) -> Unit,
    onControlCast: (String) -> Unit,
    onMoveItem: (String, Boolean) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearQueue: () -> Unit,
    onUpdateSlideSeconds: (Int) -> Unit,
    onToggleRepeat: () -> Unit,
    onCastDirectUrl: (String, String) -> Unit,
    onSendUrlOrCast: (String) -> Unit,
    onNavigateToDevices: () -> Unit
) {
    val lang = state.prefs.lang
    val selectedDevices = state.devices.filter { it.id in state.prefs.selectedIds }
    var slideInput by remember(state.prefs.imageSlideSeconds) {
        mutableStateOf(state.prefs.imageSlideSeconds.toString())
    }
    var directUrl by remember { mutableStateOf("") }
    var directMime by remember { mutableStateOf("video/mp4") }

    val mimeChoices = listOf(
        "video/mp4" to Strings.t(lang, "Video MP4", "Video MP4"),
        "application/x-mpegurl" to "HLS (.m3u8)",
        "audio/mpeg" to Strings.t(lang, "Nhạc MP3", "Audio MP3"),
        "image/jpeg" to Strings.t(lang, "Ảnh JPG", "Image JPG")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp
        val scroll = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Target devices summary strip
            TargetStripCard(
                lang = lang,
                targetNames = selectedDevices.map { it.name },
                onNavigateToDevices = onNavigateToDevices
            )

            com.hachihi.remote.ui.components.ScreenMirrorCard(lang = lang)

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1.15f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QueueCard(
                            lang = lang,
                            queue = state.castQueue,
                            currentItemId = state.currentCastItemId,
                            slideInput = slideInput,
                            repeatQueue = state.prefs.repeatQueue,
                            castMessage = state.castMessage,
                            onSlideInputChange = { raw ->
                                val filtered = raw.filter(Char::isDigit).take(3)
                                slideInput = filtered
                                filtered.toIntOrNull()?.let { if (it in 3..600) onUpdateSlideSeconds(it) }
                            },
                            onCommitSlide = {
                                val sec = (slideInput.toIntOrNull() ?: 10).coerceIn(3, 600)
                                slideInput = sec.toString()
                                onUpdateSlideSeconds(sec)
                            },
                            onToggleRepeat = onToggleRepeat,
                            onPickFiles = onPickFiles,
                            onPlayQueue = onPlayQueue,
                            onControlCast = onControlCast,
                            onMoveItem = onMoveItem,
                            onRemoveItem = onRemoveItem,
                            onClearQueue = onClearQueue
                        )
                    }
                    Column(
                        modifier = Modifier.weight(0.85f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DirectUrlCastCard(
                            lang = lang,
                            directUrl = directUrl,
                            directMime = directMime,
                            mimeChoices = mimeChoices,
                            phoneIp = state.primaryLocalIp,
                            onUrlChange = { directUrl = it },
                            onMimeChange = { directMime = it },
                            onCastUrl = { onCastDirectUrl(directUrl.trim(), directMime) },
                            onAutoSend = { onSendUrlOrCast(directUrl.trim()) }
                        )
                    }
                }
            } else {
                QueueCard(
                    lang = lang,
                    queue = state.castQueue,
                    currentItemId = state.currentCastItemId,
                    slideInput = slideInput,
                    repeatQueue = state.prefs.repeatQueue,
                    castMessage = state.castMessage,
                    onSlideInputChange = { raw ->
                        val filtered = raw.filter(Char::isDigit).take(3)
                        slideInput = filtered
                        filtered.toIntOrNull()?.let { if (it in 3..600) onUpdateSlideSeconds(it) }
                    },
                    onCommitSlide = {
                        val sec = (slideInput.toIntOrNull() ?: 10).coerceIn(3, 600)
                        slideInput = sec.toString()
                        onUpdateSlideSeconds(sec)
                    },
                    onToggleRepeat = onToggleRepeat,
                    onPickFiles = onPickFiles,
                    onPlayQueue = onPlayQueue,
                    onControlCast = onControlCast,
                    onMoveItem = onMoveItem,
                    onRemoveItem = onRemoveItem,
                    onClearQueue = onClearQueue
                )
                DirectUrlCastCard(
                    lang = lang,
                    directUrl = directUrl,
                    directMime = directMime,
                    mimeChoices = mimeChoices,
                    phoneIp = state.primaryLocalIp,
                    onUrlChange = { directUrl = it },
                    onMimeChange = { directMime = it },
                    onCastUrl = { onCastDirectUrl(directUrl.trim(), directMime) },
                    onAutoSend = { onSendUrlOrCast(directUrl.trim()) }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TargetStripCard(
    lang: AppLang,
    targetNames: List<String>,
    onNavigateToDevices: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                Icons.Rounded.Tv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Strings.t(lang, "Thiết bị nhận Cast", "Cast targets"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (targetNames.isEmpty()) {
                        Strings.t(lang, "Chưa chọn TV / Chromecast nào", "No TV / Chromecast selected")
                    } else {
                        targetNames.joinToString(", ")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onNavigateToDevices,
                modifier = Modifier.testTag("media_choose_device_button")
            ) {
                Text(Strings.t(lang, "Chọn TV", "Devices"))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QueueCard(
    lang: AppLang,
    queue: List<CastQueueItem>,
    currentItemId: String?,
    slideInput: String,
    repeatQueue: Boolean,
    castMessage: String,
    onSlideInputChange: (String) -> Unit,
    onCommitSlide: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPickFiles: () -> Unit,
    onPlayQueue: (String?) -> Unit,
    onControlCast: (String) -> Unit,
    onMoveItem: (String, Boolean) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearQueue: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Cast,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Hàng đợi phát file nội bộ", "Local Cast Queue"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${queue.size}/50",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = Strings.t(
                    lang,
                    "Chọn ảnh, video hoặc nhạc trên máy để phát trực tiếp lên TV/Chromecast qua Wi-Fi nội bộ.",
                    "Pick local photos, videos, or music to stream directly to your TV/Chromecast over LAN."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPickFiles,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("media_pick_files_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Strings.t(lang, "Chọn file", "Pick files"))
                }
                OutlinedButton(
                    onClick = { onPlayQueue(null) },
                    enabled = queue.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("media_play_queue_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Strings.t(lang, "Phát tất cả", "Play queue"))
                }
            }

            // Playback controls
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp, horizontal = 6.dp)
                ) {
                    IconButton(
                        onClick = { onControlCast("back") },
                        modifier = Modifier.testTag("cast_back_button")
                    ) {
                        Icon(
                            Icons.Rounded.FastRewind,
                            contentDescription = Strings.t(lang, "Tua lùi 30 giây", "Rewind 30s")
                        )
                    }
                    IconButton(
                        onClick = { onControlCast("toggle") },
                        modifier = Modifier.testTag("cast_toggle_button")
                    ) {
                        Icon(
                            Icons.Rounded.Pause,
                            contentDescription = Strings.t(lang, "Phát / Tạm dừng", "Play / Pause")
                        )
                    }
                    IconButton(
                        onClick = { onControlCast("next") },
                        modifier = Modifier.testTag("cast_forward_button")
                    ) {
                        Icon(
                            Icons.Rounded.FastForward,
                            contentDescription = Strings.t(lang, "Tua tới 30 giây", "Forward 30s")
                        )
                    }
                    IconButton(
                        onClick = { onControlCast("stop") },
                        modifier = Modifier.testTag("cast_stop_button")
                    ) {
                        Icon(
                            Icons.Rounded.Stop,
                            contentDescription = Strings.t(lang, "Dừng phát", "Stop cast"),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    IconButton(
                        onClick = onClearQueue,
                        enabled = queue.isNotEmpty(),
                        modifier = Modifier.testTag("cast_clear_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = Strings.t(lang, "Xóa hàng đợi", "Clear queue")
                        )
                    }
                }
            }

            // Slide interval & repeat options
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = slideInput,
                    onValueChange = onSlideInputChange,
                    label = { Text(Strings.t(lang, "Chuyển ảnh (giây)", "Slide (sec)")) },
                    supportingText = { Text("3–600") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("media_slide_seconds_input")
                )
                OutlinedButton(
                    onClick = onCommitSlide,
                    modifier = Modifier.testTag("media_apply_slide_button")
                ) {
                    Text(Strings.t(lang, "Lưu", "Save"))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Lặp lại danh sách ảnh", "Repeat slideshow"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = repeatQueue,
                    onCheckedChange = { onToggleRepeat() },
                    modifier = Modifier.testTag("media_repeat_switch")
                )
            }

            if (castMessage.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = castMessage,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider()

            if (queue.isEmpty()) {
                Text(
                    text = Strings.t(
                        lang,
                        "Danh sách trống. Bấm “Chọn file” để thêm ảnh, video hoặc nhạc.",
                        "Queue is empty. Tap “Pick files” to add images, videos, or audio."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    queue.forEachIndexed { index, item ->
                        val isActive = item.id == currentItemId
                        Surface(
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        item.isImage -> Icons.Rounded.Image
                                        item.mimeType.startsWith("audio/") -> Icons.Rounded.MusicNote
                                        else -> Icons.Rounded.Videocam
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. ${item.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.mimeType,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { onPlayQueue(item.id) },
                                    modifier = Modifier.testTag("cast_item_play_$index")
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = Strings.t(lang, "Phát mục này", "Play item")
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveItem(item.id, true) },
                                    enabled = index > 0
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowUpward,
                                        contentDescription = Strings.t(lang, "Di chuyển lên", "Move up")
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveItem(item.id, false) },
                                    enabled = index < queue.lastIndex
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowDownward,
                                        contentDescription = Strings.t(lang, "Di chuyển xuống", "Move down")
                                    )
                                }
                                IconButton(onClick = { onRemoveItem(item.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = Strings.t(lang, "Xóa mục", "Remove item"),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectUrlCastCard(
    lang: AppLang,
    directUrl: String,
    directMime: String,
    mimeChoices: List<Pair<String, String>>,
    phoneIp: String,
    onUrlChange: (String) -> Unit,
    onMimeChange: (String) -> Unit,
    onCastUrl: () -> Unit,
    onAutoSend: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Phát trực tiếp từ liên kết", "Cast from URL"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = Strings.t(
                    lang,
                    "Dán link MP4, HLS (.m3u8), MP3, ảnh hoặc YouTube. Điện thoại phát nội bộ qua IP: ${phoneIp.ifBlank { "Wi-Fi chưa kết nối" }}.",
                    "Paste an MP4, HLS (.m3u8), MP3, image, or YouTube URL. Local stream host IP: ${phoneIp.ifBlank { "Wi-Fi disconnected" }}."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = directUrl,
                onValueChange = onUrlChange,
                label = { Text("https://...") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("media_direct_url_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                mimeChoices.forEach { (mime, label) ->
                    FilterChip(
                        selected = directMime == mime,
                        onClick = { onMimeChange(mime) },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCastUrl,
                    enabled = directUrl.trim().startsWith("http", ignoreCase = true),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("media_cast_url_button")
                ) {
                    Icon(Icons.Rounded.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Strings.t(lang, "Cast media", "Cast URL"))
                }
                OutlinedButton(
                    onClick = onAutoSend,
                    enabled = directUrl.trim().startsWith("http", ignoreCase = true),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("media_auto_send_url_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Strings.t(lang, "Mở trên TV", "Open on TV"))
                }
            }
        }
    }
}
