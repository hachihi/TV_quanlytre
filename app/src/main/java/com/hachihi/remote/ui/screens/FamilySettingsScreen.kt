package com.hachihi.remote.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.MainUiState
import com.hachihi.remote.data.ConnectionState
import com.hachihi.remote.data.DeviceMode
import com.hachihi.remote.data.DiscoveredDevice
import com.hachihi.remote.data.FamilyTimerSettings
import com.hachihi.remote.data.TvDevice
import com.hachihi.remote.ui.theme.WarmSage
import com.hachihi.remote.ui.theme.WarmSky

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FamilySettingsScreen(
    state: MainUiState,
    onScanWifiTvs: () -> Unit,
    onStopScan: () -> Unit,
    onAddDiscoveredTv: (DiscoveredDevice) -> Unit,
    onSelectPrimaryTv: (Int) -> Unit,
    onPairTv: (Int) -> Unit,
    onDeleteTv: (Int) -> Unit,
    onAddManualTv: (String, String, DeviceMode) -> Boolean,
    onSaveSettings: (FamilyTimerSettings) -> Unit,
    onTestChime: () -> Unit,
    onPreviewTimeUp: () -> Unit,
    onRequestSetPin: () -> Unit,
    onRequestChangePin: () -> Unit,
    onRequestRemovePin: () -> Unit
) {
    val settings = state.familySettings
    var msgDraft by remember(settings.messageTemplate) { mutableStateOf(settings.messageTemplate) }
    var nextDraft by remember(settings.nextSlotTemplate) { mutableStateOf(settings.nextSlotTemplate) }
    var showManualAdd by remember { mutableStateOf(false) }
    var manualName by remember { mutableStateOf("TV Phòng khách") }
    var manualAddress by remember { mutableStateOf("") }
    var manualBrand by remember { mutableStateOf(DeviceMode.REMOTE) }
    var brandMenuExpanded by remember { mutableStateOf(false) }

    val selectedId = state.prefs.selectedIds.firstOrNull()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            // 1. Living room TV Selection Card (zero technical jargon!)
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Tv, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TV gia đình", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Chọn TV để ứng dụng gửi lời chúc ngủ ngon và tự tắt đúng giờ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.devices.isNotEmpty()) {
                        state.devices.forEach { d ->
                            FriendlyTvRow(
                                device = d,
                                isSelected = d.id == selectedId,
                                onSelect = { onSelectPrimaryTv(d.id) },
                                onPair = { onPairTv(d.id) },
                                onDelete = { onDeleteTv(d.id) }
                            )
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Chưa có TV nào được lưu. Bấm nút bên dưới để tìm TV đang dùng chung Wi-Fi với điện thoại nhé.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (state.isScanning) {
                            Button(
                                onClick = onStopScan,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Dừng tìm")
                            }
                        } else {
                            Button(
                                onClick = onScanWifiTvs,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_scan_tv_button")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tìm TV trong Wi-Fi")
                            }
                        }
                    }

                    // Show friendly discovered TVs without technical metrics
                    val foundList = (if (state.isScanning) state.scanPartialDevices else state.lastScanReport?.devices.orEmpty())
                        .filter { !it.added && it.mode != null }
                    if (foundList.isNotEmpty()) {
                        Text(
                            text = "Tìm thấy trong nhà:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        foundList.forEach { disc ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(disc.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = friendlyBrandLabel(disc.mode),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { onAddDiscoveredTv(disc) },
                                        shape = RoundedCornerShape(18.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Chọn")
                                    }
                                }
                            }
                        }
                    } else if (state.scanStatus.isNotBlank() && !state.isScanning) {
                        Text(
                            text = "Đã tìm xong trong Wi-Fi gia đình.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Collapsible manual fallback (friendly copy)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showManualAdd = !showManualAdd }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "Thêm TV thủ công nếu chưa thấy",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (showManualAdd) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    AnimatedVisibility(visible = showManualAdd) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = manualName,
                                onValueChange = { manualName = it },
                                label = { Text("Tên gọi thân thiện") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = manualAddress,
                                onValueChange = { manualAddress = it },
                                label = { Text("Địa chỉ TV trong mạng nhà") },
                                placeholder = { Text("Ví dụ: 192.168.1.100") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            ExposedDropdownMenuBox(
                                expanded = brandMenuExpanded,
                                onExpandedChange = { brandMenuExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = friendlyBrandLabel(manualBrand),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Loại TV") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = brandMenuExpanded) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = brandMenuExpanded,
                                    onDismissRequest = { brandMenuExpanded = false }
                                ) {
                                    listOf(
                                        DeviceMode.REMOTE,
                                        DeviceMode.SAMSUNG,
                                        DeviceMode.LG,
                                        DeviceMode.SONY,
                                        DeviceMode.ROKU,
                                        DeviceMode.TCL
                                    ).forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text(friendlyBrandLabel(mode)) },
                                            onClick = {
                                                manualBrand = mode
                                                brandMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    val ok = onAddManualTv(manualName, manualAddress, manualBrand)
                                    if (ok) {
                                        manualAddress = ""
                                        showManualAdd = false
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Lưu TV này") }
                        }
                    }
                }
            }

            // 2. Parent PIN Card (4 digits)
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = WarmSage)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mã PIN cha mẹ (4 số)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (state.hasParentPin) "Đang bật — mở khóa 1 lần sẽ chỉnh sửa thoải mái trong 5 phút."
                                else "Chưa bật — ba mẹ nên đặt 4 số để bé không tự gia hạn giờ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!state.hasParentPin) {
                            Button(
                                onClick = onRequestSetPin,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("settings_set_pin_button")
                            ) { Text("Đặt mã PIN") }
                        } else {
                            Button(
                                onClick = onRequestChangePin,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Đổi mã PIN") }
                            OutlinedButton(
                                onClick = onRequestRemovePin,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Tắt mã PIN") }
                        }
                    }
                }
            }

            // 3. Gentle Reminders & Friendly Messages Card
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = WarmSky)
                            }
                        }
                        Text("Nhắc nhở & lời nhắn cho bé", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Text("Nhắc nhẹ trước khi hết giờ:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 10).forEach { min ->
                            FilterChip(
                                selected = settings.warnBeforeMinutes == min,
                                onClick = { onSaveSettings(settings.copy(warnBeforeMinutes = min)) },
                                label = { Text("$min phút") },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }

                    SettingToggleRow(
                        title = "Nhắc thêm khi còn 1 phút",
                        subtitle = "Giúp bé kịp chào tạm biệt nhân vật yêu thích",
                        checked = settings.warnOneMinuteEnabled,
                        onCheckedChange = { onSaveSettings(settings.copy(warnOneMinuteEnabled = it)) }
                    )

                    SettingToggleRow(
                        title = "Tự động tắt TV khi hết giờ",
                        subtitle = "Gửi lệnh nghỉ ngơi đến TV phòng khách",
                        checked = settings.autoPowerOff,
                        onCheckedChange = { onSaveSettings(settings.copy(autoPowerOff = it)) }
                    )

                    SettingToggleRow(
                        title = "Nhạc chuông êm dịu",
                        subtitle = "Âm thanh hộp nhạc nhẹ nhàng thay vì tiếng báo động",
                        checked = settings.chimeEnabled,
                        onCheckedChange = { onSaveSettings(settings.copy(chimeEnabled = it)) }
                    )

                    OutlinedButton(
                        onClick = onTestChime,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_test_chime_button")
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Nghe thử tiếng chuông êm dịu")
                    }

                    OutlinedTextField(
                        value = msgDraft,
                        onValueChange = { msgDraft = it },
                        label = { Text("Lời nhắn khi hết giờ") },
                        supportingText = { Text("Dùng {ten_be} để tự chèn tên bé.") },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = nextDraft,
                        onValueChange = { nextDraft = it },
                        label = { Text("Lời hẹn khung giờ tiếp theo") },
                        supportingText = { Text("Dùng {ten_be} và {gio_tiep} để tự điền giờ.") },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                onSaveSettings(
                                    settings.copy(
                                        messageTemplate = msgDraft.trim().ifBlank { FamilyTimerSettings.DEFAULT_MESSAGE_TEMPLATE },
                                        nextSlotTemplate = nextDraft.trim().ifBlank { FamilyTimerSettings.DEFAULT_NEXT_SLOT_TEMPLATE }
                                    )
                                )
                            },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_messages_button")
                        ) { Text("Lưu lời nhắn") }

                        OutlinedButton(
                            onClick = onPreviewTimeUp,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_preview_timeup_button")
                        ) {
                            Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Xem thử")
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FriendlyTvRow(
    device: TvDevice,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPair: () -> Unit,
    onDelete: () -> Unit
) {
    val isReady = device.state == ConnectionState.CONNECTED || device.state == ConnectionState.CAST
    Surface(
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Tv,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(device.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    text = friendlyBrandLabel(device.mode) + " · " + when {
                        isReady -> "Sẵn sàng"
                        device.state == ConnectionState.PAIRING -> "Đang chờ nhập mã trên TV"
                        else -> "Chưa kết nối"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isReady) WarmSage else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (device.mode == DeviceMode.REMOTE && !isReady) {
                OutlinedButton(
                    onClick = onPair,
                    shape = RoundedCornerShape(16.dp)
                ) { Text("Kết nối", style = MaterialTheme.typography.labelMedium) }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Gỡ TV",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = WarmSage,
                checkedThumbColor = Color.White
            )
        )
    }
}

private fun friendlyBrandLabel(mode: DeviceMode?): String = when (mode) {
    DeviceMode.REMOTE -> "Android TV / Google TV"
    DeviceMode.SAMSUNG -> "TV Samsung"
    DeviceMode.LG -> "TV LG"
    DeviceMode.SONY -> "TV Sony"
    DeviceMode.ROKU -> "Roku TV"
    DeviceMode.TCL -> "TV TCL đời cũ"
    DeviceMode.CAST -> "Thiết bị phát gia đình"
    null -> "TV thông minh"
}
