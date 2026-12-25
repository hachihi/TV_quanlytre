package com.hachihi.remote.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.data.ChildLiveStatus
import com.hachihi.remote.data.ChildProfile
import com.hachihi.remote.data.ViewingSlot
import com.hachihi.remote.scheduling.FriendlyAppAndTimetable
import com.hachihi.remote.scheduling.ViewingScheduleCalc
import com.hachihi.remote.ui.components.ChildAvatarUtils
import com.hachihi.remote.ui.theme.CozyMilkWhite
import com.hachihi.remote.ui.theme.CozyOutline
import com.hachihi.remote.ui.theme.SageGreen
import com.hachihi.remote.ui.theme.SageGreenSoft
import com.hachihi.remote.ui.theme.SoftIndigo
import com.hachihi.remote.ui.theme.SoftIndigoSoft
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.TextTaupe
import com.hachihi.remote.ui.theme.WarmApricot
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildDetailScreen(
    child: ChildProfile,
    otherChildren: List<ChildProfile>,
    slots: List<ViewingSlot>,
    liveStatus: ChildLiveStatus?,
    onBack: () -> Unit,
    onProtectedAction: (String, () -> Unit) -> Unit,
    onSaveChild: (ChildProfile) -> Unit,
    onDeleteChild: (String) -> Unit,
    onToggleLock: (Boolean) -> Unit,
    onGrantBonus10Min: () -> Unit,
    onSaveSlot: (ViewingSlot) -> Unit,
    onToggleSlot: (String, Boolean) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onAddStarterTemplate: (Boolean) -> Unit,
    onCopySchedulesFrom: (String) -> Unit,
    onResetWatchedToday: () -> Unit,
    onShowTimetableBoard: (ChildProfile) -> Unit
) {
    BackHandler(onBack = onBack)

    var nameDraft by remember(child.id, child.name) { mutableStateOf(child.name) }
    var avatarDraft by remember(child.id, child.avatarId) { mutableStateOf(child.avatarId) }
    var colorDraft by remember(child.id, child.accentColorHex) { mutableStateOf(child.accentColorHex) }
    var messageDraft by remember(child.id, child.customMessage) { mutableStateOf(child.customMessage) }
    var dailyLimitDraft by remember(child.id, child.dailyLimitMinutes) { mutableStateOf(child.dailyLimitMinutes) }
    var timetableDraft by remember(child.id, child.timetable) { mutableStateOf(child.timetable) }

    var showSlotDialog by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<ViewingSlot?>(null) }
    var pendingDeleteSlot by remember { mutableStateOf<ViewingSlot?>(null) }
    var showCopyDialog by remember { mutableStateOf(false) }
    var showDeleteChildDialog by remember { mutableStateOf(false) }

    val accent = ChildAvatarUtils.parsePastelColor(colorDraft)

    if (showSlotDialog) {
        ChildSlotEditorDialog(
            child = child,
            initial = editingSlot,
            onSave = { slot ->
                onSaveSlot(slot)
                showSlotDialog = false
                editingSlot = null
            },
            onDismiss = {
                showSlotDialog = false
                editingSlot = null
            }
        )
    }

    pendingDeleteSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSlot = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = CozyMilkWhite,
            title = { Text("Xóa khung giờ này?", color = TextEspresso, fontWeight = FontWeight.Bold) },
            text = { Text("Khung giờ \"${slot.label}\" (${slot.startTime} – ${slot.endTime}) sẽ được xóa khỏi lịch của ${child.name}.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSlot(slot.id)
                        pendingDeleteSlot = null
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WarmApricot, contentColor = TextEspresso)
                ) { Text("Xóa", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSlot = null }) { Text("Giữ lại", color = TextTaupe) }
            }
        )
    }

    if (showCopyDialog) {
        AlertDialog(
            onDismissRequest = { showCopyDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = CozyMilkWhite,
            title = { Text("Sao chép lịch từ bé khác", color = TextEspresso, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Chọn bé muốn chép toàn bộ khung giờ sang cho ${child.name}:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTaupe
                    )
                    otherChildren.forEach { other ->
                        Surface(
                            color = ChildAvatarUtils.softBackgroundFor(other.accentColorHex),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onCopySchedulesFrom(other.id)
                                    showCopyDialog = false
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    ChildAvatarUtils.iconFor(other.avatarId),
                                    contentDescription = null,
                                    tint = TextEspresso,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    other.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextEspresso,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCopyDialog = false }) { Text("Đóng", color = TextTaupe) }
            }
        )
    }

    if (showDeleteChildDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteChildDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = CozyMilkWhite,
            title = { Text("Xóa hồ sơ bé ${child.name}?", color = TextEspresso, fontWeight = FontWeight.Bold) },
            text = { Text("Toàn bộ khung giờ xem TV của ${child.name} cũng sẽ bị xóa theo.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteChildDialog = false
                        onDeleteChild(child.id)
                        onBack()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    )
                ) { Text("Xóa hồ sơ") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChildDialog = false }) { Text("Giữ lại", color = TextTaupe) }
            }
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            // Top inline header with Back button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("child_detail_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Quay lại danh sách các bé",
                        tint = TextEspresso
                    )
                }
                Text(
                    text = "Lịch của ${child.name}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextEspresso,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onProtectedAction("Xóa hồ sơ bé ${child.name}") {
                            showDeleteChildDialog = true
                        }
                    },
                    modifier = Modifier.testTag("child_detail_delete_button")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa hồ sơ bé",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Quick Actions Card (Instant Lock + Bonus +10 min)
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (child.isManuallyLocked) SoftIndigoSoft else CozyMilkWhite
                ),
                border = BorderStroke(1.dp, if (child.isManuallyLocked) SoftIndigo.copy(alpha = 0.45f) else CozyOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.28f))
                        ) {
                            Icon(
                                if (child.isManuallyLocked) Icons.Rounded.Lock else ChildAvatarUtils.iconFor(avatarDraft),
                                contentDescription = null,
                                tint = TextEspresso,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (child.isManuallyLocked) "Đang khóa tạm thời" else "Trạng thái hiện tại",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextEspresso,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = liveStatus?.summaryText?.ifBlank { "Sẵn sàng theo lịch đã đặt" }
                                    ?: "Sẵn sàng theo lịch đã đặt",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTaupe
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val nextLocked = !child.isManuallyLocked
                                onProtectedAction(if (nextLocked) "Khóa ngay cho ${child.name}" else "Mở khóa cho ${child.name}") {
                                    onToggleLock(nextLocked)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (child.isManuallyLocked) SageGreenSoft else SoftIndigoSoft,
                                contentColor = TextEspresso
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("child_detail_lock_toggle")
                        ) {
                            Icon(
                                if (child.isManuallyLocked) Icons.Rounded.LockOpen else Icons.Rounded.Bedtime,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (child.isManuallyLocked) "Mở khóa" else "Khóa ngay",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                onProtectedAction("Thưởng +10 phút cho ${child.name}") {
                                    onGrantBonus10Min()
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarmApricot,
                                contentColor = TextEspresso
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("child_detail_bonus_10")
                        ) {
                            Icon(Icons.Rounded.AddAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Thưởng +10p", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            // Schedules Section
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
                border = BorderStroke(1.dp, CozyOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Khung giờ xem TV",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextEspresso,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = {
                                onProtectedAction("Thêm lịch cho ${child.name}") {
                                    editingSlot = null
                                    showSlotDialog = true
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarmApricot,
                                contentColor = TextEspresso
                            ),
                            modifier = Modifier.height(48.dp).testTag("child_add_slot_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Thêm giờ", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (otherChildren.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onProtectedAction("Sao chép lịch cho ${child.name}") {
                                    showCopyDialog = true
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CozyOutline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextEspresso),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("child_copy_schedule_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sao chép lịch từ bé khác", fontWeight = FontWeight.Medium)
                        }
                    }

                    if (slots.isEmpty()) {
                        Text(
                            "Chưa có lịch xem. Ba mẹ chọn nhanh một mẫu gợi ý nhé:",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTaupe
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onProtectedAction("Thêm lịch gợi ý") { onAddStarterTemplate(false) }
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, CozyOutline),
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Chiều T2–T6", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = {
                                    onProtectedAction("Thêm lịch gợi ý") { onAddStarterTemplate(true) }
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, CozyOutline),
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) {
                                Icon(Icons.Rounded.Weekend, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sáng T7–CN", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    } else {
                        slots.forEach { slot ->
                            Surface(
                                color = if (slot.enabled) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slot.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextEspresso,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${slot.startTime} – ${slot.endTime}",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = if (slot.enabled) TextEspresso else TextTaupe,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Switch(
                                            checked = slot.enabled,
                                            onCheckedChange = { checked ->
                                                onProtectedAction("Bật/tắt khung giờ") {
                                                    onToggleSlot(slot.id, checked)
                                                }
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedTrackColor = SageGreen,
                                                checkedThumbColor = Color.White
                                            )
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            color = accent.copy(alpha = if (slot.enabled) 0.25f else 0.12f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                ViewingScheduleCalc.formatDaySummary(slot.days),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextEspresso,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    onProtectedAction("Sửa khung giờ") {
                                                        editingSlot = slot
                                                        showSlotDialog = true
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = "Sửa khung giờ",
                                                    tint = TextTaupe,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onProtectedAction("Xóa khung giờ") {
                                                        pendingDeleteSlot = slot
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Xóa khung giờ",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp)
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

            // Profile Customization Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
                border = BorderStroke(1.dp, CozyOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Text(
                        "Thông tin & lời nhắn riêng cho bé",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Tên gọi thân mật") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Hình đại diện", style = MaterialTheme.typography.labelLarge, color = TextEspresso)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChildAvatarUtils.avatarOptions.forEach { option ->
                            val selected = avatarDraft == option.id
                            Surface(
                                color = if (selected) accent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape,
                                border = if (selected) BorderStroke(2.dp, accent) else null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { avatarDraft = option.id }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        option.icon,
                                        contentDescription = option.label,
                                        tint = TextEspresso,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text("Màu pastel đại diện", style = MaterialTheme.typography.labelLarge, color = TextEspresso)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ChildProfile.ACCENT_HEX_OPTIONS.forEach { hex ->
                            val selected = colorDraft.equals(hex, ignoreCase = true)
                            val c = ChildAvatarUtils.parsePastelColor(hex)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .clickable { colorDraft = hex }
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = ChildAvatarUtils.colorName(hex),
                                        tint = TextEspresso,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { messageDraft = it },
                        label = { Text("Lời chúc ngủ ngon riêng (tùy chọn)") },
                        placeholder = { Text("Để trống để dùng lời nhắn tự động theo buổi") },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Giới hạn xem mỗi ngày", style = MaterialTheme.typography.labelLarge, color = TextEspresso)
                    val watchedMin = ((liveStatus?.watchedSecondsToday ?: 0) / 60).coerceAtLeast(0)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Hôm nay đã xem: ${FriendlyAppAndTimetable.formatFriendlyMinutes(watchedMin)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTaupe
                        )
                        TextButton(
                            onClick = {
                                onProtectedAction("Đặt lại số phút xem hôm nay") {
                                    onResetWatchedToday()
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Đặt lại 0p", fontWeight = FontWeight.Bold)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChildProfile.DAILY_LIMIT_PRESETS.forEach { min ->
                            FilterChip(
                                selected = dailyLimitDraft == min,
                                onClick = { dailyLimitDraft = min },
                                label = { Text(FriendlyAppAndTimetable.formatFriendlyMinutes(min)) },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onProtectedAction("Lưu thay đổi hồ sơ ${child.name}") {
                                onSaveChild(
                                    child.copy(
                                        name = nameDraft.trim().ifEmpty { child.name },
                                        avatarId = avatarDraft,
                                        accentColorHex = colorDraft,
                                        customMessage = messageDraft.trim(),
                                        dailyLimitMinutes = dailyLimitDraft,
                                        timetable = timetableDraft
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmApricot,
                            contentColor = TextEspresso
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("child_detail_save_profile_button")
                    ) {
                        Text("Lưu thông tin bé", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // School Timetable Card (T2..T7) + Cast cozy board to TV
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
                border = BorderStroke(1.dp, CozyOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = SageGreenSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Color(0xFF235227), modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Thời khóa biểu của ${child.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextEspresso,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Tự động nhắc nhẹ các môn học ngày mai trên màn hình hết giờ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTaupe
                            )
                        }
                    }

                    (0..5).forEach { dayIdx ->
                        OutlinedTextField(
                            value = timetableDraft[dayIdx].orEmpty(),
                            onValueChange = { txt ->
                                timetableDraft = timetableDraft.toMutableMap().apply {
                                    if (txt.isBlank()) remove(dayIdx) else put(dayIdx, txt)
                                }
                            },
                            label = { Text(FriendlyAppAndTimetable.dayName(dayIdx)) },
                            placeholder = { Text("Ví dụ: Toán, Tiếng Việt, Anh văn") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                onProtectedAction("Lưu thời khóa biểu") {
                                    onSaveChild(
                                        child.copy(
                                            name = nameDraft.trim().ifEmpty { child.name },
                                            avatarId = avatarDraft,
                                            accentColorHex = colorDraft,
                                            customMessage = messageDraft.trim(),
                                            dailyLimitMinutes = dailyLimitDraft,
                                            timetable = timetableDraft
                                        )
                                    )
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WarmApricot, contentColor = TextEspresso),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("child_save_timetable_button")
                        ) {
                            Text("Lưu TKB", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                onShowTimetableBoard(
                                    child.copy(
                                        name = nameDraft.trim().ifEmpty { child.name },
                                        dailyLimitMinutes = dailyLimitDraft,
                                        timetable = timetableDraft
                                    )
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SageGreen),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF235227)),
                            modifier = Modifier.weight(1.2f).height(50.dp).testTag("child_cast_timetable_button")
                        ) {
                            Icon(Icons.Rounded.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Chiếu lên TV", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildSlotEditorDialog(
    child: ChildProfile,
    initial: ViewingSlot?,
    onSave: (ViewingSlot) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(initial?.label ?: "Chiều trong tuần") }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "17:00") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "17:45") }
    var days by remember { mutableStateOf(initial?.days ?: "01234") }
    var customMsg by remember { mutableStateOf(initial?.customMessage ?: "") }
    var errorText by remember { mutableStateOf("") }

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val parts = current.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 17
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        TimePickerDialog(context, { _, hour, minute ->
            onPicked("%02d:%02d".format(hour, minute))
        }, h, m, true).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = CozyMilkWhite,
        title = {
            Text(
                if (initial == null) "Thêm giờ xem cho ${child.name}" else "Sửa khung giờ",
                style = MaterialTheme.typography.titleLarge,
                color = TextEspresso,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Tên khung giờ") },
                    placeholder = { Text("Ví dụ: Sáng cuối tuần") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("slot_label_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pickTime(startTime) { startTime = it } },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(54.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Bắt đầu", style = MaterialTheme.typography.labelSmall, color = TextTaupe)
                            Text(startTime, style = MaterialTheme.typography.titleMedium, color = TextEspresso, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = { pickTime(endTime) { endTime = it } },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(54.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Kết thúc", style = MaterialTheme.typography.labelSmall, color = TextTaupe)
                            Text(endTime, style = MaterialTheme.typography.titleMedium, color = TextEspresso, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Quick presets (T2–T6, T7–CN, Cả tuần)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = days == "01234",
                        onClick = { days = "01234" },
                        label = { Text("T2–T6") },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                    )
                    FilterChip(
                        selected = days == "56",
                        onClick = { days = "56" },
                        label = { Text("T7–CN") },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                    )
                    FilterChip(
                        selected = days == "0123456",
                        onClick = { days = "0123456" },
                        label = { Text("Cả tuần") },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
                    )
                }

                val labels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    labels.forEachIndexed { idx, txt ->
                        val key = idx.toString()
                        val active = key in days
                        Surface(
                            color = if (active) WarmApricot else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = TextEspresso,
                            shape = CircleShape,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable {
                                    days = if (active) days.replace(key, "")
                                    else (days + key).toSortedSet().joinToString("")
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(txt, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customMsg,
                    onValueChange = { customMsg = it },
                    label = { Text("Lời nhắn riêng (tùy chọn)") },
                    placeholder = { Text("Để trống để dùng lời nhắn tự động") },
                    maxLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText.isNotEmpty()) {
                    Text(errorText, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (days.isBlank()) {
                        errorText = "Ba mẹ chọn ít nhất 1 ngày trong tuần nhé."
                        return@Button
                    }
                    if (startTime == endTime) {
                        errorText = "Giờ bắt đầu và kết thúc cần khác nhau."
                        return@Button
                    }
                    onSave(
                        ViewingSlot(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            childId = child.id,
                            kidName = child.name,
                            label = label.trim().ifEmpty { "Giờ xem TV" },
                            startTime = startTime,
                            endTime = endTime,
                            days = days,
                            enabled = initial?.enabled ?: true,
                            customMessage = customMsg.trim(),
                            targetDeviceIds = initial?.targetDeviceIds.orEmpty()
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmApricot,
                    contentColor = TextEspresso
                ),
                modifier = Modifier.testTag("slot_save_button")
            ) { Text("Lưu lịch", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = TextTaupe) }
        }
    )
}
