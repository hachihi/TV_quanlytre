package com.hachihi.remote.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.MainUiState
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.AppShortcut
import com.hachihi.remote.data.DeviceCatalog
import com.hachihi.remote.data.FavoriteChannel
import com.hachihi.remote.data.ParentalLockState
import com.hachihi.remote.data.SceneAction
import com.hachihi.remote.data.ScheduleEntry
import com.hachihi.remote.data.Strings
import com.hachihi.remote.data.TvDevice
import com.hachihi.remote.ui.components.PinPromptDialog
import com.hachihi.remote.ui.theme.JetBrainsMono
import com.hachihi.remote.ui.theme.StatusBadBg
import com.hachihi.remote.ui.theme.StatusBadText
import com.hachihi.remote.ui.theme.StatusGoodBg
import com.hachihi.remote.ui.theme.StatusGoodText

@Composable
fun AutomationScreen(
    state: MainUiState,
    onAddSchedule: (String, String, String, List<String>) -> Unit,
    onDeleteSchedule: (Int) -> Unit,
    onAddChannel: (String, String) -> Unit,
    onDeleteChannel: (String) -> Unit,
    onTuneChannel: (FavoriteChannel) -> Unit,
    onAddScene: (String, String, Int, Int) -> Unit,
    onDeleteScene: (String) -> Unit,
    onRunScene: (SceneAction) -> Unit,
    onSaveParentalLock: (String, Boolean, String, String, Int) -> Boolean
) {
    val lang = state.prefs.lang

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
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SchedulesCard(
                            lang = lang,
                            schedules = state.schedules,
                            shortcuts = state.shortcuts,
                            devices = state.devices,
                            selectedIds = state.prefs.selectedIds,
                            onAddSchedule = onAddSchedule,
                            onDeleteSchedule = onDeleteSchedule
                        )
                        BatteryOptimizationCard(lang = lang)
                        ParentalLockCard(
                            lang = lang,
                            lockState = state.parentalLock,
                            onSaveLock = onSaveParentalLock
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FavoriteChannelsCard(
                            lang = lang,
                            channels = state.channels,
                            onAddChannel = onAddChannel,
                            onDeleteChannel = onDeleteChannel,
                            onTuneChannel = onTuneChannel
                        )
                        ScenesCard(
                            lang = lang,
                            scenes = state.scenes,
                            onAddScene = onAddScene,
                            onDeleteScene = onDeleteScene,
                            onRunScene = onRunScene
                        )
                    }
                }
            } else {
                SchedulesCard(
                    lang = lang,
                    schedules = state.schedules,
                    shortcuts = state.shortcuts,
                    devices = state.devices,
                    selectedIds = state.prefs.selectedIds,
                    onAddSchedule = onAddSchedule,
                    onDeleteSchedule = onDeleteSchedule
                )
                BatteryOptimizationCard(lang = lang)
                FavoriteChannelsCard(
                    lang = lang,
                    channels = state.channels,
                    onAddChannel = onAddChannel,
                    onDeleteChannel = onDeleteChannel,
                    onTuneChannel = onTuneChannel
                )
                ScenesCard(
                    lang = lang,
                    scenes = state.scenes,
                    onAddScene = onAddScene,
                    onDeleteScene = onDeleteScene,
                    onRunScene = onRunScene
                )
                ParentalLockCard(
                    lang = lang,
                    lockState = state.parentalLock,
                    onSaveLock = onSaveParentalLock
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SchedulesCard(
    lang: AppLang,
    schedules: List<ScheduleEntry>,
    shortcuts: List<AppShortcut>,
    devices: List<TvDevice>,
    selectedIds: List<Int>,
    onAddSchedule: (String, String, String, List<String>) -> Unit,
    onDeleteSchedule: (Int) -> Unit
) {
    var timeText by remember { mutableStateOf("07:00") }
    var useSpecificDate by remember { mutableStateOf(false) }
    var dateText by remember { mutableStateOf("") }
    val selectedDays = remember { mutableStateListOf("0", "1", "2", "3", "4") }
    val actions = remember { mutableStateListOf<String>() }
    var keyMenuExpanded by remember { mutableStateOf(false) }
    var appMenuExpanded by remember { mutableStateOf(false) }

    val dayLabels = Strings.dayNames(lang)
    val keyMap = if (lang == AppLang.EN) DeviceCatalog.SCHEDULE_KEY_LABELS_EN else DeviceCatalog.SCHEDULE_KEY_LABELS_VI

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
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Lịch hẹn tự động", "Schedules"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            val selectedNames = devices.filter { it.id in selectedIds }.map { it.name }
            Text(
                text = Strings.t(
                    lang,
                    "Áp dụng cho TV đang chọn: ${selectedNames.joinToString(", ").ifEmpty { "Chưa chọn" }}",
                    "Targets currently selected: ${selectedNames.joinToString(", ").ifEmpty { "None" }}"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = timeText,
                onValueChange = { if (it.length <= 5) timeText = it },
                label = { Text(Strings.t(lang, "Giờ (HH:MM)", "Time (HH:MM)")) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_time_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = !useSpecificDate,
                    onClick = { useSpecificDate = false },
                    label = { Text(Strings.t(lang, "Lặp theo tuần", "Weekly")) }
                )
                FilterChip(
                    selected = useSpecificDate,
                    onClick = { useSpecificDate = true },
                    label = { Text(Strings.t(lang, "Ngày cụ thể", "Specific date")) }
                )
            }

            if (useSpecificDate) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { if (it.length <= 10) dateText = it },
                    label = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_date_input")
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    dayLabels.forEachIndexed { idx, label ->
                        val key = idx.toString()
                        val checked = key in selectedDays
                        FilterChip(
                            selected = checked,
                            onClick = {
                                if (checked) selectedDays.remove(key) else selectedDays.add(key)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Action builder buttons
            Text(
                text = Strings.t(lang, "Thêm bước thao tác (chạy nối tiếp, cách nhau 5 giây):", "Add chained actions (5s apart):"),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(onClick = { actions.add("on") }) {
                    Text(Strings.t(lang, "+ Bật TV", "+ Power On"))
                }
                OutlinedButton(onClick = { actions.add("off") }) {
                    Text(Strings.t(lang, "+ Tắt TV", "+ Power Off"))
                }

                ExposedDropdownMenuBox(
                    expanded = keyMenuExpanded,
                    onExpandedChange = { keyMenuExpanded = it }
                ) {
                    OutlinedButton(
                        onClick = { keyMenuExpanded = true },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    ) {
                        Text(Strings.t(lang, "+ Phím", "+ Key"))
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = keyMenuExpanded)
                    }
                    ExposedDropdownMenu(
                        expanded = keyMenuExpanded,
                        onDismissRequest = { keyMenuExpanded = false }
                    ) {
                        keyMap.forEach { (k, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    actions.add("key:$k")
                                    keyMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                if (shortcuts.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = appMenuExpanded,
                        onExpandedChange = { appMenuExpanded = it }
                    ) {
                        OutlinedButton(
                            onClick = { appMenuExpanded = true },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        ) {
                            Text(Strings.t(lang, "+ Ứng dụng", "+ App"))
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = appMenuExpanded)
                        }
                        ExposedDropdownMenu(
                            expanded = appMenuExpanded,
                            onDismissRequest = { appMenuExpanded = false }
                        ) {
                            shortcuts.forEach { sc ->
                                DropdownMenuItem(
                                    text = { Text(sc.name) },
                                    onClick = {
                                        actions.add("app:${sc.appUrl}")
                                        appMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (actions.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        actions.forEachIndexed { idx, act ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${idx + 1}. ${Strings.actionLabel(lang, act, shortcuts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { actions.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove step", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val timeOk = Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(timeText.trim())
                    if (!timeOk) return@Button
                    val daysStr = if (useSpecificDate) "" else selectedDays.sorted().joinToString("")
                    val dateStr = if (useSpecificDate) dateText.trim() else ""
                    onAddSchedule(timeText.trim(), daysStr, dateStr, actions.toList())
                    actions.clear()
                },
                enabled = actions.isNotEmpty() && Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(timeText.trim()),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_save_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(Strings.t(lang, "Lưu lịch hẹn", "Save schedule"))
            }

            HorizontalDivider()

            if (schedules.isEmpty()) {
                Text(
                    text = Strings.t(lang, "Chưa có lịch hẹn nào.", "No schedules saved yet."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    schedules.forEach { entry ->
                        val whenLabel = if (entry.date.isNotEmpty()) {
                            entry.date
                        } else {
                            entry.days.mapNotNull { ch ->
                                ch.digitToIntOrNull()?.let { dayLabels.getOrNull(it) }
                            }.joinToString(" ")
                        }
                        val stepsText = entry.action.split("\n")
                            .filter { it.isNotBlank() }
                            .joinToString(" → ") { Strings.actionLabel(lang, it, shortcuts) }
                        val targetNames = entry.targetIds.mapNotNull { id ->
                            devices.firstOrNull { it.id == id }?.name ?: "#$id"
                        }.joinToString(", ")

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${entry.time.take(5)}  •  $whenLabel",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(text = stepsText, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = targetNames,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.result.isNotBlank()) {
                                        Text(
                                            text = entry.result,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteSchedule(entry.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = Strings.t(lang, "Xóa lịch", "Delete schedule"),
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
private fun FavoriteChannelsCard(
    lang: AppLang,
    channels: List<FavoriteChannel>,
    onAddChannel: (String, String) -> Unit,
    onDeleteChannel: (String) -> Unit,
    onTuneChannel: (FavoriteChannel) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }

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
                Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Kênh yêu thích", "Favorite channels"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text(Strings.t(lang, "Tên kênh", "Channel name")) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) number = it },
                    label = { Text(Strings.t(lang, "Số", "No.")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    modifier = Modifier.weight(0.8f)
                )
                Button(
                    onClick = {
                        onAddChannel(name, number)
                        name = ""
                        number = ""
                    },
                    enabled = name.isNotBlank() && number.isNotBlank(),
                    modifier = Modifier.testTag("channel_add_button")
                ) {
                    Text("+")
                }
            }

            if (channels.isEmpty()) {
                Text(
                    text = Strings.t(lang, "Thêm kênh (ví dụ VTV1 → 1) để chuyển nhanh bằng 1 chạm.", "Add channels (e.g. News → 12) for one-tap tuning."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    channels.forEach { ch ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp)
                            ) {
                                TextButton(onClick = { onTuneChannel(ch) }) {
                                    Text(
                                        text = "${ch.number} • ${ch.name}",
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                IconButton(onClick = { onDeleteChannel(ch.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = Strings.t(lang, "Xóa kênh", "Delete channel"),
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun ScenesCard(
    lang: AppLang,
    scenes: List<SceneAction>,
    onAddScene: (String, String, Int, Int) -> Unit,
    onDeleteScene: (String) -> Unit,
    onRunScene: (SceneAction) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var appUrl by remember { mutableStateOf("") }
    var volDelta by remember { mutableStateOf("0") }
    var sleepMin by remember { mutableStateOf("0") }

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
                Icon(Icons.Rounded.SmartButton, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Kịch bản 1 chạm", "One-tap scenes"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                label = { Text(Strings.t(lang, "Tên kịch bản (VD: Xem phim tối)", "Scene name (e.g. Movie Night)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = appUrl,
                onValueChange = { appUrl = it },
                label = { Text(Strings.t(lang, "Link / App (tùy chọn)", "App URL (optional)")) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = volDelta,
                    onValueChange = { if (it.length <= 3) volDelta = it },
                    label = { Text(Strings.t(lang, "Âm lượng (±20)", "Vol (±20)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sleepMin,
                    onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) sleepMin = it },
                    label = { Text(Strings.t(lang, "Hẹn tắt (phút)", "Sleep (min)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    onAddScene(
                        name,
                        appUrl,
                        volDelta.toIntOrNull() ?: 0,
                        sleepMin.toIntOrNull() ?: 0
                    )
                    name = ""
                    appUrl = ""
                    volDelta = "0"
                    sleepMin = "0"
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_add_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(Strings.t(lang, "Lưu kịch bản", "Save scene"))
            }

            if (scenes.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scenes.forEach { scene ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(scene.name, fontWeight = FontWeight.SemiBold)
                                    val meta = buildList {
                                        if (scene.appUrl.isNotBlank()) add(scene.appUrl)
                                        if (scene.volumeDelta != 0) add("Vol ${if (scene.volumeDelta > 0) "+" else ""}${scene.volumeDelta}")
                                        if (scene.sleepMinutes > 0) add("${scene.sleepMinutes}′")
                                    }.joinToString(" • ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = { onRunScene(scene) }) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = Strings.t(lang, "Chạy kịch bản", "Run scene"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteScene(scene.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = Strings.t(lang, "Xóa kịch bản", "Delete scene"),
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

@Composable
private fun ParentalLockCard(
    lang: AppLang,
    lockState: ParentalLockState,
    onSaveLock: (String, Boolean, String, String, Int) -> Boolean
) {
    var enabled by remember(lockState.enabled) { mutableStateOf(lockState.enabled) }
    var startTime by remember(lockState.startTime) { mutableStateOf(lockState.startTime) }
    var endTime by remember(lockState.endTime) { mutableStateOf(lockState.endTime) }
    var pendingAction by remember { mutableStateOf<Int?>(null) } // 0 = save config, 30 = +30m override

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
                Icon(Icons.Rounded.ChildCare, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Khóa trẻ em", "Parental lock"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (lockState.isLockedNow) StatusBadBg else StatusGoodBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (lockState.isLockedNow) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (lockState.isLockedNow) StatusBadText else StatusGoodText,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (lockState.isLockedNow) Strings.t(lang, "Đang khóa", "Locked")
                            else Strings.t(lang, "Đang mở", "Unlocked"),
                            color = if (lockState.isLockedNow) StatusBadText else StatusGoodText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = Strings.t(lang, "Bật giới hạn giờ xem TV", "Enable viewing time limits"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    modifier = Modifier.testTag("parental_enable_switch")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { if (it.length <= 5) startTime = it },
                    label = { Text(Strings.t(lang, "Từ (HH:MM)", "From")) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endTime,
                    onValueChange = { if (it.length <= 5) endTime = it },
                    label = { Text(Strings.t(lang, "Đến (HH:MM)", "Until")) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { pendingAction = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parental_save_button")
                ) {
                    Text(Strings.t(lang, "Lưu (cần PIN)", "Save (PIN)"))
                }
                OutlinedButton(
                    onClick = { pendingAction = 30 },
                    enabled = lockState.hasPin,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parental_extend_button")
                ) {
                    Text(Strings.t(lang, "Mở thêm 30′", "+30 min"))
                }
            }
        }
    }

    pendingAction?.let { extra ->
        PinPromptDialog(
            lang = lang,
            title = if (extra > 0) Strings.t(lang, "Mở thêm 30 phút", "Extend 30 minutes")
            else Strings.t(lang, "Xác nhận PIN phụ huynh", "Confirm parental PIN"),
            onConfirm = { pin ->
                if (onSaveLock(pin, enabled, startTime.trim(), endTime.trim(), extra)) {
                    pendingAction = null
                }
            },
            onDismiss = { pendingAction = null }
        )
    }
}

@Composable
private fun BatteryOptimizationCard(lang: AppLang) {
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Strings.t(lang, "Lưu ý chạy nền & tối ưu pin", "Background & Battery Notice"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = Strings.t(
                    lang,
                    "Trên Android 10+ (đặc biệt Samsung, Xiaomi), chế độ ngủ sâu (Doze) và tối ưu pin có thể làm lịch hẹn chạy trễ vài phút khi tắt màn hình. Để lịch hẹn hoạt động ổn định, hãy chọn “Không hạn chế” cho HACHIHI Remote trong cài đặt pin.",
                    "On Android 10+ (especially Samsung and Xiaomi), Doze mode and battery optimization can delay background schedules while the screen is off. For reliable timing, set HACHIHI Remote to Unrestricted in Battery settings."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.testTag("open_battery_settings_button")
            ) {
                Text(Strings.t(lang, "Mở cài đặt tối ưu pin", "Open battery settings"))
            }
        }
    }
}
