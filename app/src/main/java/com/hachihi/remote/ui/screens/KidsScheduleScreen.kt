package com.hachihi.remote.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.MainUiState
import com.hachihi.remote.data.ChildLiveStatus
import com.hachihi.remote.data.ChildProfile
import com.hachihi.remote.ui.components.ChildAvatarUtils
import com.hachihi.remote.ui.theme.CozyMilkWhite
import com.hachihi.remote.ui.theme.CozyOutline
import com.hachihi.remote.ui.theme.SageGreen
import com.hachihi.remote.ui.theme.SageGreenSoft
import com.hachihi.remote.ui.theme.SoftHoneySoft
import com.hachihi.remote.ui.theme.SoftHoneyText
import com.hachihi.remote.ui.theme.SoftIndigo
import com.hachihi.remote.ui.theme.SoftIndigoSoft
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.TextTaupe
import com.hachihi.remote.ui.theme.WarmApricot
import java.util.UUID

@Composable
fun KidsScheduleScreen(
    state: MainUiState,
    onProtectedAction: (String, () -> Unit) -> Unit,
    onOpenChildDetail: (String) -> Unit,
    onSaveChild: (ChildProfile) -> Unit,
    onToggleChildLock: (String, Boolean) -> Unit,
    onLockParentSession: () -> Unit
) {
    var showAddChildDialog by remember { mutableStateOf(false) }

    if (showAddChildDialog) {
        AddChildDialog(
            suggestedColorHex = ChildProfile.ACCENT_HEX_OPTIONS[
                state.childProfiles.size % ChildProfile.ACCENT_HEX_OPTIONS.size
            ],
            suggestedAvatarId = ChildProfile.AVATAR_IDS[
                state.childProfiles.size % ChildProfile.AVATAR_IDS.size
            ],
            onSave = { child ->
                onSaveChild(child)
                showAddChildDialog = false
                onOpenChildDetail(child.id)
            },
            onDismiss = { showAddChildDialog = false }
        )
    }

    val isSessionUnlocked = state.hasParentPin && state.pinSessionSecondsLeft > 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Các bé & Lịch xem",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gạt công tắc để khóa nhanh hoặc chạm vào tên bé để sửa lịch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTaupe
                    )
                }
            }

            // Optional 5-min unlocked parent session pill
            if (isSessionUnlocked) {
                val mins = (state.pinSessionSecondsLeft + 59) / 60
                Surface(
                    color = SageGreenSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = Color(0xFF235227),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Ba mẹ đang mở khóa chỉnh sửa (còn ~$mins phút).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextEspresso,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onLockParentSession) {
                            Text("Khóa lại", fontWeight = FontWeight.Bold, color = Color(0xFF235227))
                        }
                    }
                }
            }

            // Prominent "+ Thêm bé mới" button at top
            Button(
                onClick = {
                    onProtectedAction("Mở khóa để thêm hồ sơ bé") {
                        showAddChildDialog = true
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmApricot,
                    contentColor = TextEspresso
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("kids_add_child_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Thêm bé mới", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            if (state.childProfiles.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
                    border = BorderStroke(1.dp, CozyOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = TextEspresso,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "Chưa có hồ sơ bé nào",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextEspresso,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hãy thêm từng bé (ví dụ: Bắp, Sóc) để đặt lịch riêng, chọn hình đại diện đáng yêu và khóa nhanh khi cần.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextTaupe,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                state.childProfiles.forEach { child ->
                    val status = state.childStatuses[child.id]
                    val slotCount = state.viewingSlots.count { it.childId == child.id && it.enabled }
                    ChildProfileCard(
                        child = child,
                        status = status,
                        activeSlotCount = slotCount,
                        onOpen = { onOpenChildDetail(child.id) },
                        onToggleLock = { locked ->
                            val actionTitle = if (locked) "Khóa lịch của ${child.name}" else "Mở khóa cho ${child.name}"
                            onProtectedAction(actionTitle) {
                                onToggleChildLock(child.id, locked)
                            }
                        }
                    )
                }
            }

            // Friendly bottom tip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        if (state.hasParentPin) Icons.Rounded.Lock else Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = WarmApricot,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (state.hasParentPin) {
                            "Mỗi lần mở khóa PIN, ba mẹ có 5 phút để thoải mái thêm/sửa lịch cho các bé."
                        } else {
                            "Mỗi bé có thể có nhiều khung giờ xem trong ngày và lời chúc ngủ ngon riêng."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTaupe
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ChildProfileCard(
    child: ChildProfile,
    status: ChildLiveStatus?,
    activeSlotCount: Int,
    onOpen: () -> Unit,
    onToggleLock: (Boolean) -> Unit
) {
    val accent = ChildAvatarUtils.parsePastelColor(child.accentColorHex)
    val isLocked = child.isManuallyLocked || status?.isLocked == true
    val isWarning = status?.warningMinutesLeft != null && !isLocked
    val isWatching = status?.isWatchingNow == true && !isLocked

    val badgeBg = when {
        isLocked -> SoftIndigoSoft
        isWarning -> SoftHoneySoft
        isWatching -> SageGreenSoft
        else -> accent.copy(alpha = 0.16f)
    }
    val badgeFg = when {
        isLocked -> SoftIndigo
        isWarning -> SoftHoneyText
        isWatching -> Color(0xFF235227)
        else -> TextTaupe
    }
    val statusText = status?.summaryText?.ifBlank { null } ?: when {
        isLocked -> "Đang khóa nhanh"
        activeSlotCount == 0 -> "Chưa có khung giờ nào"
        else -> "$activeSlotCount khung giờ đang bật"
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isLocked) SoftIndigoSoft.copy(alpha = 0.55f) else CozyMilkWhite
        ),
        border = BorderStroke(
            width = if (isWatching || isWarning) 1.5.dp else 1.dp,
            color = when {
                isLocked -> SoftIndigo.copy(alpha = 0.45f)
                isWarning -> Color(0xFFFFD166)
                isWatching -> SageGreen.copy(alpha = 0.65f)
                else -> CozyOutline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpen)
            .testTag("child_card_${child.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(if (isLocked) SoftIndigo.copy(alpha = 0.18f) else accent.copy(alpha = 0.25f))
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Rounded.Lock else ChildAvatarUtils.iconFor(child.avatarId),
                    contentDescription = child.name,
                    tint = if (isLocked) SoftIndigo else TextEspresso,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = child.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = TextTaupe,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = isLocked,
                    onCheckedChange = onToggleLock,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = SoftIndigo,
                        checkedThumbColor = CozyMilkWhite,
                        uncheckedTrackColor = SageGreenSoft,
                        uncheckedThumbColor = SageGreen,
                        uncheckedBorderColor = SageGreen.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.testTag("child_lock_switch_${child.id}")
                )
                Text(
                    text = if (isLocked) "Khóa" else "Mở",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLocked) SoftIndigo else TextTaupe,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddChildDialog(
    suggestedColorHex: String,
    suggestedAvatarId: String,
    onSave: (ChildProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var avatarId by remember { mutableStateOf(suggestedAvatarId) }
    var accentHex by remember { mutableStateOf(suggestedColorHex) }
    var errorText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = CozyMilkWhite,
        title = {
            Text(
                "Thêm hồ sơ bé mới",
                style = MaterialTheme.typography.titleLarge,
                color = TextEspresso,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = ""
                    },
                    label = { Text("Tên thân mật của bé") },
                    placeholder = { Text("Ví dụ: Bắp, Sóc, Mít…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_child_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chọn hình đại diện", style = MaterialTheme.typography.labelLarge, color = TextEspresso)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChildAvatarUtils.avatarOptions.forEach { option ->
                            val selected = avatarId == option.id
                            val color = ChildAvatarUtils.parsePastelColor(accentHex)
                            Surface(
                                color = if (selected) color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape,
                                border = if (selected) BorderStroke(2.dp, color) else null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { avatarId = option.id }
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
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Màu đại diện", style = MaterialTheme.typography.labelLarge, color = TextEspresso)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ChildProfile.ACCENT_HEX_OPTIONS.forEach { hex ->
                            val selected = accentHex.equals(hex, ignoreCase = true)
                            val c = ChildAvatarUtils.parsePastelColor(hex)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .clickable { accentHex = hex }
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
                }

                if (errorText.isNotEmpty()) {
                    Text(errorText, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorText = "Ba mẹ nhập tên gọi thân mật cho bé nhé."
                        return@Button
                    }
                    onSave(
                        ChildProfile(
                            id = UUID.randomUUID().toString(),
                            name = trimmed,
                            avatarId = avatarId,
                            accentColorHex = accentHex
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmApricot,
                    contentColor = TextEspresso
                ),
                modifier = Modifier.testTag("add_child_save_button")
            ) {
                Text("Tạo hồ sơ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy", color = TextTaupe) }
        }
    )
}
