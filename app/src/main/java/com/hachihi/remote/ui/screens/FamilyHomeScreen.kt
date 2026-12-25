package com.hachihi.remote.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddAlarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hachihi.remote.MainUiState
import com.hachihi.remote.R
import com.hachihi.remote.data.ChildProfile
import com.hachihi.remote.data.ConnectionState
import com.hachihi.remote.data.FamilyTimerSettings
import com.hachihi.remote.data.TvDevice
import com.hachihi.remote.scheduling.FriendlyAppAndTimetable
import com.hachihi.remote.scheduling.ViewingScheduleCalc
import com.hachihi.remote.ui.components.ChildAvatarUtils
import com.hachihi.remote.ui.theme.CozyMilkWhite
import com.hachihi.remote.ui.theme.CozyOutline
import com.hachihi.remote.ui.theme.SageGreen
import com.hachihi.remote.ui.theme.SageGreenSoft
import com.hachihi.remote.ui.theme.SoftHoney
import com.hachihi.remote.ui.theme.SoftHoneySoft
import com.hachihi.remote.ui.theme.SoftHoneyText
import com.hachihi.remote.ui.theme.SoftIndigo
import com.hachihi.remote.ui.theme.SoftIndigoSoft
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.TextTaupe
import com.hachihi.remote.ui.theme.WarmApricot
import com.hachihi.remote.ui.theme.WarmApricotSoft

@Composable
fun FamilyHomeScreen(
    state: MainUiState,
    onSelectChildFilter: (String) -> Unit,
    onToggleParentsWatching: (Boolean) -> Unit,
    onRequestExtend10Min: () -> Unit,
    onFinishViewingNow: () -> Unit,
    onSendQuickMessage: (String) -> Unit,
    onOpenTimetableBoard: (ChildProfile) -> Unit,
    onSendKey: (String) -> Unit,
    onPowerToggle: () -> Unit,
    onGoToSchedules: () -> Unit,
    onGoToSettings: () -> Unit
) {
    val slotStatus = state.activeSlotStatus
    val selectedDevice: TvDevice? = state.devices.firstOrNull { it.id in state.prefs.selectedIds }
        ?: state.devices.firstOrNull()
    val hasActiveSession = slotStatus.activeSlot != null || slotStatus.isExtended
    val isSelectedChildLocked = slotStatus.isLocked
    val focusedChild = state.childProfiles.firstOrNull { it.id == state.selectedChildId }
        ?: state.childProfiles.firstOrNull { it.id == slotStatus.activeChildId }
        ?: state.childProfiles.firstOrNull()
    val currentAppName = remember(selectedDevice?.currentApp) {
        FriendlyAppAndTimetable.friendlyTvAppName(selectedDevice?.currentApp.orEmpty())
    }
    val parentsWatching = state.familySettings.parentsWatchingMode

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
            // 0. Top child filter chips ([Bắp] [Sóc] [Cả nhà])
            if (state.childProfiles.isNotEmpty()) {
                ChildFilterChipStrip(
                    children = state.childProfiles,
                    selectedChildId = state.selectedChildId,
                    onSelectChild = onSelectChildFilter
                )
            }

            // 0.5. Parents Watching Mode toggle (pause counting while parents watch TV!)
            ParentsWatchingCard(
                enabled = parentsWatching,
                onToggle = onToggleParentsWatching
            )

            // 1. Live Daily Quota Card (Better than "Nhắc Con": warm pastel + live TV app + timetable button!)
            if (focusedChild != null) {
                val watchedSec = state.dailyWatchedSeconds[focusedChild.id] ?: 0
                DailyQuotaSummaryCard(
                    child = focusedChild,
                    watchedSeconds = watchedSec,
                    currentAppLabel = currentAppName,
                    isPausedByParents = parentsWatching,
                    onOpenTimetable = { onOpenTimetableBoard(focusedChild) }
                )
            }

            // 2. Contextual Countdown Card (Green -> Honey wiggling -> Soft Indigo when locked/idle)
            when {
                hasActiveSession && !isSelectedChildLocked -> {
                    ActiveCountdownCard(
                        kidName = slotStatus.activeKidName,
                        label = slotStatus.activeLabel,
                        isExtended = slotStatus.isExtended,
                        remainingSeconds = slotStatus.remainingSeconds,
                        totalSeconds = slotStatus.totalSeconds,
                        warningMinutesLeft = slotStatus.warningMinutesLeft,
                        nextSlotFriendlyWhen = slotStatus.nextSlotFriendlyWhen,
                        hasParentPin = state.hasParentPin,
                        onRequestExtend10Min = onRequestExtend10Min,
                        onFinishViewingNow = onFinishViewingNow
                    )
                }

                isSelectedChildLocked -> {
                    val lockedChild = state.childProfiles.firstOrNull { it.id == state.selectedChildId }
                    LockedRestingCard(
                        kidName = lockedChild?.name ?: slotStatus.activeKidName.ifBlank { "Bé" },
                        nextFriendlyWhen = slotStatus.nextSlotFriendlyWhen,
                        hasParentPin = state.hasParentPin,
                        onRequestUnlockAndExtend = onRequestExtend10Min,
                        onGoToSchedules = onGoToSchedules
                    )
                }

                else -> {
                    IdleHeroCard(
                        nextKidName = slotStatus.nextSlot?.kidName.orEmpty(),
                        nextLabel = slotStatus.nextSlotLabel,
                        nextFriendlyWhen = slotStatus.nextSlotFriendlyWhen,
                        hasAnySchedules = state.viewingSlots.any { it.enabled },
                        hasParentPin = state.hasParentPin,
                        onRequestExtend10Min = onRequestExtend10Min,
                        onGoToSchedules = onGoToSchedules
                    )
                }
            }

            // 3. Quick Message to TV Card ("Nhắn lên tivi" — cozy preset chips + custom text + cast PNG!)
            QuickMessageCard(
                targetKidName = focusedChild?.name ?: "bé",
                onSendMessage = onSendQuickMessage
            )

            // 4. Gentle setup reminder when no TV is selected
            AnimatedVisibility(visible = selectedDevice == null) {
                Surface(
                    color = SoftIndigoSoft,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onGoToSettings)
                        .testTag("home_setup_tv_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Surface(
                            color = CozyMilkWhite,
                            shape = CircleShape,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Tv,
                                    contentDescription = null,
                                    tint = SoftIndigo,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chưa chọn TV phòng khách",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextEspresso,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Chạm để tìm TV trong Wi-Fi gia đình để chiếu lời nhắn và tự tắt đúng giờ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTaupe
                            )
                        }
                    }
                }
            }

            // 5. Big Friendly Remote Card
            QuickRemoteCard(
                selectedDevice = selectedDevice,
                onPowerToggle = onPowerToggle,
                onSendKey = onSendKey,
                onFinishViewingNow = onFinishViewingNow
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ParentsWatchingCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        color = if (enabled) SoftIndigoSoft else CozyMilkWhite,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (enabled) SoftIndigo.copy(alpha = 0.5f) else CozyOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parents_watching_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Surface(
                color = if (enabled) SoftIndigo else MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsPaused,
                        contentDescription = null,
                        tint = if (enabled) CozyMilkWhite else TextEspresso,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (enabled) "Bố mẹ đang xem tivi" else "Bố mẹ xem, tạm nghỉ nhắc",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextEspresso,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (enabled) "Đang tạm dừng tính giờ và nhắc nhở cho bé"
                    else "Khi bật, thời gian xem sẽ không tính vào hạn mức của bé",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) SoftIndigo else TextTaupe
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = SoftIndigo,
                    checkedThumbColor = CozyMilkWhite
                ),
                modifier = Modifier.testTag("parents_watching_switch")
            )
        }
    }
}

@Composable
private fun DailyQuotaSummaryCard(
    child: ChildProfile,
    watchedSeconds: Int,
    currentAppLabel: String,
    isPausedByParents: Boolean,
    onOpenTimetable: () -> Unit
) {
    val limitMin = child.dailyLimitMinutes.coerceAtLeast(15)
    val watchedMin = (watchedSeconds / 60).coerceAtLeast(0)
    val remainingMin = (limitMin - watchedMin).coerceAtLeast(0)
    val ratio = (watchedSeconds / (limitMin * 60f)).coerceIn(0f, 1f)
    val ttPair = remember(child.timetable) { FriendlyAppAndTimetable.nextRelevantTimetable(child) }
    val barColor = when {
        isPausedByParents -> SoftIndigo
        ratio >= 0.85f -> SoftHoney
        else -> SageGreen
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
        border = BorderStroke(1.dp, CozyOutline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (currentAppLabel.isNotBlank()) "Đang mở $currentAppLabel"
                        else "Hạn mức của ${child.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextEspresso,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isPausedByParents) {
                        Surface(color = SoftIndigoSoft, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                "Tạm dừng",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftIndigo,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = SageGreenSoft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenTimetable)
                        .testTag("home_open_timetable_board_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MenuBook,
                            contentDescription = "Xem bảng thời khóa biểu",
                            tint = Color(0xFF235227),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Bảng TKB",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF235227),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = FriendlyAppAndTimetable.formatFriendlyMinutes(watchedMin),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextEspresso,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (remainingMin > 0) {
                        "Mức ${FriendlyAppAndTimetable.formatFriendlyMinutes(limitMin)} · còn ${FriendlyAppAndTimetable.formatFriendlyMinutes(remainingMin)}"
                    } else {
                        "Đã đạt mức ${FriendlyAppAndTimetable.formatFriendlyMinutes(limitMin)} hôm nay"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (remainingMin == 0) SoftHoneyText else TextTaupe,
                    fontWeight = FontWeight.Medium
                )
            }

            LinearProgressIndicator(
                progress = { ratio },
                color = barColor,
                trackColor = CozyOutline,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            if (ttPair != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = WarmApricot, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${ttPair.first}: ${ttPair.second}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextEspresso,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMessageCard(
    targetKidName: String,
    onSendMessage: (String) -> Unit
) {
    var draft by remember { mutableStateOf("Đến giờ học bài rồi nhé!") }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
        border = BorderStroke(1.dp, CozyOutline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Cast, contentDescription = null, tint = WarmApricot, modifier = Modifier.size(20.dp))
                Text(
                    text = "Nhắn nhẹ lên TV cho $targetKidName",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextEspresso,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Viết lời nhắn yêu thương gửi con…") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_quick_msg_input")
            )

            // One-tap preset friendly chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FamilyTimerSettings.QUICK_MESSAGES.forEach { preset ->
                    Surface(
                        color = if (draft == preset) WarmApricotSoft else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        border = if (draft == preset) BorderStroke(1.dp, WarmApricot) else null,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { draft = preset }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextEspresso,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (draft.isNotBlank()) onSendMessage(draft)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmApricot,
                    contentColor = TextEspresso
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("home_send_tv_message_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Gửi lời nhắn lên TV", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChildFilterChipStrip(
    children: List<ChildProfile>,
    selectedChildId: String,
    onSelectChild: (String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("home_child_chip_strip")
    ) {
        children.forEach { child ->
            val selected = selectedChildId == child.id
            val accent = ChildAvatarUtils.parsePastelColor(child.accentColorHex)
            Surface(
                color = if (selected) accent.copy(alpha = 0.28f) else CozyMilkWhite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else CozyOutline
                ),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectChild(child.id) }
                    .testTag("home_child_chip_${child.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (selected) accent else accent.copy(alpha = 0.22f))
                    ) {
                        Icon(
                            imageVector = if (child.isManuallyLocked) Icons.Rounded.Lock else ChildAvatarUtils.iconFor(child.avatarId),
                            contentDescription = null,
                            tint = if (selected) CozyMilkWhite else TextEspresso,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = child.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextEspresso,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        val allSelected = selectedChildId == "all"
        Surface(
            color = if (allSelected) WarmApricotSoft else CozyMilkWhite,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                width = if (allSelected) 2.dp else 1.dp,
                color = if (allSelected) WarmApricot else CozyOutline
            ),
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable { onSelectChild("all") }
                .testTag("home_child_chip_all")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = TextEspresso,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Cả nhà",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextEspresso,
                    fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ActiveCountdownCard(
    kidName: String,
    label: String,
    isExtended: Boolean,
    remainingSeconds: Int,
    totalSeconds: Int,
    warningMinutesLeft: Int?,
    nextSlotFriendlyWhen: String,
    hasParentPin: Boolean,
    onRequestExtend10Min: () -> Unit,
    onFinishViewingNow: () -> Unit
) {
    val progress = if (totalSeconds > 0) {
        (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 500),
        label = "timer_arc"
    )
    val isWarning = warningMinutesLeft != null
    val arcColor = if (isWarning) SoftHoney else SageGreen
    val trackColor = if (isWarning) SoftHoneySoft else SageGreenSoft
    val badgeBg = if (isWarning) SoftHoneySoft else SageGreenSoft
    val badgeText = if (isWarning) SoftHoneyText else Color(0xFF235227)

    val infiniteTransition = rememberInfiniteTransition(label = "warn_wiggle")
    val wiggleAngle by infiniteTransition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "clock_angle"
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
        border = BorderStroke(1.5.dp, if (isWarning) SoftHoney else SageGreen.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = badgeText,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (isWarning) wiggleAngle else 0f)
                    )
                    Text(
                        text = when {
                            isWarning -> "Sắp hết giờ rồi, $kidName ơi!"
                            isExtended -> "Đã thưởng thêm cho $kidName"
                            else -> "Đang xem: $kidName" + if (label.isNotBlank()) " · $label" else ""
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(216.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 20.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animProgress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = ViewingScheduleCalc.formatDurationMmSs(remainingSeconds),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp),
                        fontWeight = FontWeight.Bold,
                        color = TextEspresso
                    )
                    Text(
                        text = if (isWarning) "sắp nghỉ mắt nhé" else "phút còn lại",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isWarning) SoftHoneyText else TextTaupe
                    )
                }
            }

            if (nextSlotFriendlyWhen.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Lần xem tiếp theo: $nextSlotFriendlyWhen",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTaupe,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onRequestExtend10Min,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmApricot,
                        contentColor = TextEspresso
                    ),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(54.dp)
                        .testTag("home_extend_10_button")
                ) {
                    Icon(
                        imageVector = if (hasParentPin) Icons.Rounded.Lock else Icons.Rounded.AddAlarm,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("+10 phút", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onFinishViewingNow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, SoftIndigo.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextEspresso),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("home_bedtime_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = SoftIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Khóa / Tắt", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LockedRestingCard(
    kidName: String,
    nextFriendlyWhen: String,
    hasParentPin: Boolean,
    onRequestUnlockAndExtend: () -> Unit,
    onGoToSchedules: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SoftIndigoSoft),
        border = BorderStroke(1.5.dp, SoftIndigo.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Surface(
                color = SoftIndigo,
                shape = CircleShape,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = CozyMilkWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Đang khóa giờ xem của $kidName",
                style = MaterialTheme.typography.titleLarge,
                color = TextEspresso,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (nextFriendlyWhen.isNotBlank()) {
                    "Hẹn gặp lại $kidName lúc $nextFriendlyWhen nhé!"
                } else {
                    "Cha mẹ đang cho tivi nghỉ ngơi để $kidName đọc sách hoặc vui chơi."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextEspresso.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onRequestUnlockAndExtend,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmApricot,
                        contentColor = TextEspresso
                    ),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(52.dp)
                        .testTag("home_locked_unlock_button")
                ) {
                    Icon(
                        if (hasParentPin) Icons.Rounded.Lock else Icons.Rounded.AddAlarm,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Mở +10 phút", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onGoToSchedules,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, SoftIndigo.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextEspresso),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(52.dp)
                ) {
                    Text("Xem lịch", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun IdleHeroCard(
    nextKidName: String,
    nextLabel: String,
    nextFriendlyWhen: String,
    hasAnySchedules: Boolean,
    hasParentPin: Boolean,
    onRequestExtend10Min: () -> Unit,
    onGoToSchedules: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_family_tv_hero_1798211281599)
    } else null

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
        border = BorderStroke(1.dp, CozyOutline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_family_tv_hero_1798211281599,
                    contentDescription = stringResource(R.string.cd_family_hero),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.06f))
                            )
                        )
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Text(
                    text = if (hasAnySchedules) {
                        "Tivi đang nghỉ ngơi rồi!"
                    } else {
                        "Cùng tạo lịch xem vui vẻ cho bé"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextEspresso,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (nextFriendlyWhen.isNotBlank()) {
                        "Lần tới $nextKidName được xem lúc $nextFriendlyWhen" +
                            if (nextLabel.isNotBlank()) " ($nextLabel)." else "."
                    } else {
                        "Thêm hồ sơ các bé và đặt khung giờ nhẹ nhàng để bé biết trước khi nào tivi đi ngủ."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTaupe,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onGoToSchedules,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmApricot,
                            contentColor = TextEspresso
                        ),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(52.dp)
                            .testTag("home_open_schedules_button")
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasAnySchedules) "Các bé & lịch" else "Thêm bé đầu tiên", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onRequestExtend10Min,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, CozyOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextEspresso),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(52.dp)
                            .testTag("home_quick_10_button")
                    ) {
                        Icon(
                            imageVector = if (hasParentPin) Icons.Rounded.Lock else Icons.Rounded.AddAlarm,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("+10 phút", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRemoteCard(
    selectedDevice: TvDevice?,
    onPowerToggle: () -> Unit,
    onSendKey: (String) -> Unit,
    onFinishViewingNow: () -> Unit
) {
    val isReady = selectedDevice != null &&
        (selectedDevice.state == ConnectionState.CONNECTED || selectedDevice.state == ConnectionState.CAST)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CozyMilkWhite),
        border = BorderStroke(1.dp, CozyOutline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                    text = "Điều khiển nhanh",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextEspresso,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = if (isReady) SageGreenSoft else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = when {
                            selectedDevice == null -> "Chưa chọn TV"
                            isReady -> "Sẵn sàng"
                            else -> "Sẽ tự gọi TV"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isReady) Color(0xFF235227) else TextTaupe,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPowerToggle,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmApricotSoft,
                        contentColor = TextEspresso
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .testTag("quick_power_button")
                ) {
                    Icon(
                        Icons.Rounded.PowerSettingsNew,
                        contentDescription = stringResource(R.string.cd_power),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Bật / Tắt", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onFinishViewingNow,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftIndigoSoft,
                        contentColor = TextEspresso
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .testTag("quick_sleep_message_button")
                ) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = SoftIndigo, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Báo hết giờ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SoftKeyButton(
                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                    label = "Giảm tiếng",
                    onClick = { onSendKey("VOLUME_DOWN") },
                    modifier = Modifier.weight(1f).testTag("quick_vol_down")
                )
                SoftKeyButton(
                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                    label = "Im lặng",
                    onClick = { onSendKey("VOLUME_MUTE") },
                    modifier = Modifier.weight(1f).testTag("quick_mute")
                )
                SoftKeyButton(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Tăng tiếng",
                    onClick = { onSendKey("VOLUME_UP") },
                    modifier = Modifier.weight(1f).testTag("quick_vol_up")
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SoftKeyButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    label = "Kênh −",
                    onClick = { onSendKey("CHANNEL_DOWN") },
                    modifier = Modifier.weight(1f).testTag("quick_ch_down")
                )
                SoftKeyButton(
                    icon = Icons.Rounded.KeyboardArrowUp,
                    label = "Kênh +",
                    onClick = { onSendKey("CHANNEL_UP") },
                    modifier = Modifier.weight(1f).testTag("quick_ch_up")
                )
                SoftKeyButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    label = "Quay lại",
                    onClick = { onSendKey("BACK") },
                    modifier = Modifier.weight(1f).testTag("quick_back")
                )
                SoftKeyButton(
                    icon = Icons.Rounded.Home,
                    label = "Trang chủ",
                    onClick = { onSendKey("HOME") },
                    modifier = Modifier.weight(1f).testTag("quick_home")
                )
            }
        }
    }
}

@Composable
private fun SoftKeyButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = TextEspresso,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextTaupe,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
