package com.hachihi.remote.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hachihi.remote.R
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.AppShortcut
import com.hachihi.remote.data.RemoteSkin
import com.hachihi.remote.data.Strings
import com.hachihi.remote.ui.theme.LocalIsDarkTheme
import com.hachihi.remote.ui.theme.RemoteActiveAccent
import com.hachihi.remote.ui.theme.RemoteBlackBodyBottom
import com.hachihi.remote.ui.theme.RemoteBlackBodyTop
import com.hachihi.remote.ui.theme.RemoteBlackBorderDark
import com.hachihi.remote.ui.theme.RemoteBlackBorderLight
import com.hachihi.remote.ui.theme.RemoteBlackButton
import com.hachihi.remote.ui.theme.RemoteBlackButtonBorder
import com.hachihi.remote.ui.theme.RemoteBlackOk
import com.hachihi.remote.ui.theme.RemoteBlackOkBorder
import com.hachihi.remote.ui.theme.RemoteBlackPower
import com.hachihi.remote.ui.theme.RemoteBlackRing
import com.hachihi.remote.ui.theme.RemoteBlackRingBorder
import com.hachihi.remote.ui.theme.RemoteBlackRocker
import com.hachihi.remote.ui.theme.RemoteBlackRockerBorder
import com.hachihi.remote.ui.theme.RemoteGreyBodyBottom
import com.hachihi.remote.ui.theme.RemoteGreyBodyTop
import com.hachihi.remote.ui.theme.RemoteGreyButton
import com.hachihi.remote.ui.theme.RemoteGreyOk
import com.hachihi.remote.ui.theme.RemoteGreyPower
import com.hachihi.remote.ui.theme.RemoteGreyRing
import com.hachihi.remote.ui.theme.RemoteGreyRingIcon
import com.hachihi.remote.ui.theme.RemoteGreyRocker
import com.hachihi.remote.ui.theme.TclBlue
import com.hachihi.remote.ui.theme.TclGreen
import com.hachihi.remote.ui.theme.TclRed
import com.hachihi.remote.ui.theme.TclYellow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun RemotePad(
    lang: AppLang,
    skin: RemoteSkin,
    isTclLayout: Boolean,
    touchpadMode: Boolean,
    irSending: Boolean,
    controlEnabled: Boolean,
    powerEnabled: Boolean,
    remoteAppsEnabled: Boolean,
    shortcuts: List<AppShortcut>,
    onPressKey: (String) -> Unit,
    onPowerClick: () -> Unit,
    onToggleTouchpad: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onVoiceClick: () -> Unit,
    ledColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val isGrey = skin == RemoteSkin.GREY
    val isDarkTheme = LocalIsDarkTheme.current
    val bodyBrush = if (isGrey) {
        Brush.verticalGradient(listOf(RemoteGreyBodyTop, RemoteGreyBodyBottom))
    } else {
        Brush.verticalGradient(listOf(RemoteBlackBodyTop, RemoteBlackBodyBottom))
    }
    val chassisBorder = when {
        isGrey -> Color.White.copy(alpha = 0.45f)
        isDarkTheme -> RemoteBlackBorderDark
        else -> RemoteBlackBorderLight
    }
    val btnBg = if (isGrey) RemoteGreyButton else RemoteBlackButton
    val btnBorder = if (isGrey) Color.White.copy(alpha = 0.16f) else RemoteBlackButtonBorder
    val rockerBg = if (isGrey) RemoteGreyRocker else RemoteBlackRocker
    val rockerBorder = if (isGrey) Color.White.copy(alpha = 0.2f) else RemoteBlackRockerBorder
    val ringBg = if (isGrey) RemoteGreyRing else RemoteBlackRing
    val ringBorder = if (isGrey) Color(0xFFCBD5E1) else RemoteBlackRingBorder
    val ringIconTint = if (isGrey) RemoteGreyRingIcon else Color(0xFFF1F5F9)
    val okBg = if (isGrey) RemoteGreyOk else RemoteBlackOk
    val powerBg = if (isGrey) Color.White else RemoteBlackPower
    val powerTint = if (isGrey) RemoteGreyPower else Color.White
    val irColor by animateColorAsState(if (irSending) Color(0xFFFF3B30) else Color(0xFF5A1A1A), label = "ir_led")
    var showNumpad by remember { mutableStateOf(false) }
    val remoteShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .widthIn(max = 336.dp)
            .fillMaxWidth()
            .then(if (isDarkTheme) Modifier else Modifier.shadow(4.dp, remoteShape))
            .clip(remoteShape)
            .background(bodyBrush)
            .border(1.2.dp, chassisBorder, remoteShape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Đèn trạng thái nhỏ gọn trên cùng
            Box(
                modifier = Modifier
                    .size(if (ledColor != null) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(ledColor ?: irColor)
                    .then(
                        if (ledColor != null) Modifier.border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                        else if (irSending) Modifier.border(2.dp, Color(0xFFFF6961), CircleShape) else Modifier
                    )
            )

            if (isTclLayout) {
                // ===== TCL Legacy Remote Layout =====
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RoundRemoteButton(Icons.AutoMirrored.Rounded.VolumeOff, stringResource(R.string.cd_mute), btnBg, btnBorder, Color.White, controlEnabled, "btn_mute") { onPressKey("VOLUME_MUTE") }
                    Text("SMART TV", color = Color.White.copy(alpha = 0.9f), letterSpacing = 2.5.sp, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    RoundRemoteButton(Icons.Rounded.PowerSettingsNew, stringResource(R.string.cd_power), powerBg, Color.Transparent, powerTint, powerEnabled, "btn_power", onClick = onPowerClick)
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RoundRemoteButton(Icons.Rounded.Input, "Input", btnBg, btnBorder, Color.White, controlEnabled, "btn_source") { onPressKey("SOURCE") }
                    RoundRemoteButton(Icons.Rounded.Menu, stringResource(R.string.cd_menu), btnBg, btnBorder, Color.White, controlEnabled, "btn_menu") { onPressKey("MENU") }
                }

                DPadRing(ringBg, ringBorder, ringIconTint, okBg, if (isGrey) Color.Transparent else RemoteBlackOkBorder, controlEnabled, onPressKey)

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RoundRemoteButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), btnBg, btnBorder, Color.White, controlEnabled, "btn_back") { onPressKey("BACK") }
                    RoundRemoteButton(Icons.Rounded.Home, stringResource(R.string.cd_home), if (isGrey) Color.White else btnBg, if (isGrey) Color.Transparent else btnBorder, if (isGrey) Color(0xFF1E293B) else Color.White, controlEnabled, "btn_home") { onPressKey("HOME") }
                    RoundRemoteButton(Icons.Rounded.Tv, "Smart TV", btnBg, btnBorder, Color.White, controlEnabled, "btn_smarttv") { onPressKey("SMARTTV") }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VerticalRocker("VOL", rockerBg, rockerBorder, controlEnabled, { onPressKey("VOLUME_UP") }, { onPressKey("VOLUME_DOWN") }, "vol")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundRemoteButton(Icons.Rounded.Info, "Info", btnBg, btnBorder, Color.White, controlEnabled, "btn_info", size = 48.dp) { onPressKey("INFO") }
                            TextRemoteButton("123", btnBg, btnBorder, Color.White, controlEnabled, "btn_numpad_toggle", size = 48.dp) { showNumpad = !showNumpad }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundRemoteButton(Icons.Rounded.Settings, stringResource(R.string.cd_settings), btnBg, btnBorder, Color.White, controlEnabled, "btn_settings", size = 48.dp) { onPressKey("SETTINGS") }
                            RoundRemoteButton(Icons.Rounded.SmartDisplay, "TV", btnBg, btnBorder, Color.White, controlEnabled, "btn_tv", size = 48.dp) { onPressKey("TV") }
                        }
                    }
                    VerticalRocker("CH", rockerBg, rockerBorder, controlEnabled, { onPressKey("CHANNEL_UP") }, { onPressKey("CHANNEL_DOWN") }, "ch")
                }

                if (showNumpad) {
                    NumberPadGrid(btnBg, btnBorder, controlEnabled, includeMuteDel = false, onPressKey = onPressKey)
                }

                MediaRow(btnBg, btnBorder, controlEnabled, onPressKey)

                // TCL Color Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(
                        "RED" to TclRed,
                        "GREEN" to TclGreen,
                        "YELLOW" to TclYellow,
                        "BLUE" to TclBlue
                    ).forEach { (key, col) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(enabled = controlEnabled) { onPressKey(key) }
                                .testTag("btn_tcl_${key.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (controlEnabled) col else col.copy(alpha = 0.4f))
                            )
                        }
                    }
                }

                // TCL App Shortcuts
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PillRemoteButton("YouTube", btnBg, controlEnabled, Modifier.weight(1f)) { onPressKey("YOUTUBE") }
                        PillRemoteButton(Strings.t(lang, "Ứng dụng", "Apps"), btnBg, controlEnabled, Modifier.weight(1f)) { onPressKey("ALLAPP") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PillRemoteButton(Strings.t(lang, "Cửa hàng", "Store"), btnBg, controlEnabled, Modifier.weight(1f)) { onPressKey("APPSTORE") }
                        PillRemoteButton(Strings.t(lang, "Hướng dẫn", "Guide"), btnBg, controlEnabled, Modifier.weight(1f)) { onPressKey("GUIDE") }
                    }
                }
            } else {
                // ===== FPT / Android TV Remote v2 Layout =====
                // Top utility row: Power on left, clearly labeled Touchpad mode toggle on right (removed static dead MIC label)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoundRemoteButton(
                            icon = Icons.Rounded.PowerSettingsNew,
                            contentDescription = stringResource(R.string.cd_power),
                            bg = powerBg,
                            border = Color.Transparent,
                            tint = powerTint,
                            enabled = powerEnabled,
                            testTag = "btn_power",
                            onClick = onPowerClick
                        )
                        Text(
                            text = "TV BOX",
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    // Clearly labeled Touchpad toggle chip with unmistakable active state
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (touchpadMode) RemoteActiveAccent else btnBg,
                        border = BorderStroke(
                            1.dp,
                            if (touchpadMode) Color(0xFF7DD3FC) else btnBorder
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onToggleTouchpad)
                            .testTag("btn_touchpad_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = stringResource(R.string.cd_touchpad),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (touchpadMode) {
                                    Strings.t(lang, "Cảm ứng: Bật", "Touch: On")
                                } else {
                                    Strings.t(lang, "Cảm ứng", "Touchpad")
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Secondary controls row: SET, Menu, Back, Home in one clean horizontal row to save vertical height
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextRemoteButton("SET", btnBg, btnBorder, Color.White, controlEnabled, "btn_settings") { onPressKey("SETTINGS") }
                    RoundRemoteButton(Icons.Rounded.Menu, stringResource(R.string.cd_menu), btnBg, btnBorder, Color.White, controlEnabled, "btn_menu") { onPressKey("MENU") }
                    RoundRemoteButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), btnBg, btnBorder, Color.White, controlEnabled, "btn_back") { onPressKey("BACK") }
                    RoundRemoteButton(
                        icon = Icons.Rounded.Home,
                        contentDescription = stringResource(R.string.cd_home),
                        bg = if (isGrey) Color.White else btnBg,
                        border = if (isGrey) Color.Transparent else btnBorder,
                        tint = if (isGrey) Color(0xFF1E293B) else Color.White,
                        enabled = controlEnabled,
                        testTag = "btn_home"
                    ) { onPressKey("HOME") }
                }

                if (touchpadMode) {
                    SwipeTouchpad(lang, rockerBg, rockerBorder, controlEnabled, onPressKey)
                } else {
                    DPadRing(ringBg, ringBorder, ringIconTint, okBg, if (isGrey) Color.Transparent else RemoteBlackOkBorder, controlEnabled, onPressKey)
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VerticalRocker("CH", rockerBg, rockerBorder, controlEnabled, { onPressKey("CHANNEL_UP") }, { onPressKey("CHANNEL_DOWN") }, "ch")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoundRemoteButton(
                            icon = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_mic),
                            bg = if (isGrey) Color.White else Color(0xFF1D4ED8),
                            border = if (isGrey) Color.Transparent else Color(0xFF60A5FA),
                            tint = if (isGrey) Color(0xFF0A5FC9) else Color.White,
                            enabled = remoteAppsEnabled,
                            testTag = "btn_mic",
                            size = 54.dp,
                            onClick = onVoiceClick
                        )
                        RoundRemoteButton(
                            icon = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.cd_mute),
                            bg = btnBg,
                            border = btnBorder,
                            tint = Color.White,
                            enabled = controlEnabled,
                            testTag = "btn_mute",
                            size = 48.dp
                        ) { onPressKey("VOLUME_MUTE") }
                    }
                    VerticalRocker("VOL", rockerBg, rockerBorder, controlEnabled, { onPressKey("VOLUME_UP") }, { onPressKey("VOLUME_DOWN") }, "vol")
                }

                PillRemoteButton(
                    text = if (showNumpad) Strings.t(lang, "Ẩn phím số", "Hide numbers") else Strings.t(lang, "123 · Phím số", "123 · Numpad"),
                    bg = Color(0xFF3B4758),
                    enabled = true,
                    modifier = Modifier.fillMaxWidth()
                ) { showNumpad = !showNumpad }

                if (showNumpad) {
                    NumberPadGrid(btnBg, btnBorder, controlEnabled, includeMuteDel = true, onPressKey = onPressKey)
                }

                MediaRow(btnBg, btnBorder, controlEnabled, onPressKey)

                // Pinned apps inside remote
                if (shortcuts.isNotEmpty()) {
                    shortcuts.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { s ->
                                PillRemoteButton(
                                    text = s.name,
                                    bg = if (remoteAppsEnabled) Color(0xFF1D4ED8) else btnBg,
                                    enabled = remoteAppsEnabled,
                                    modifier = Modifier.weight(1f)
                                ) { onLaunchApp(s.appUrl) }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Text(
                text = "hachihi.vn",
                color = Color.White.copy(alpha = 0.78f),
                letterSpacing = 2.5.sp,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun DPadRing(
    ringBg: Color,
    ringBorder: Color,
    iconTint: Color,
    okBg: Color,
    okBorder: Color,
    enabled: Boolean,
    onPressKey: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(184.dp)
            .clip(CircleShape)
            .background(ringBg)
            .border(1.2.dp, ringBorder, CircleShape)
    ) {
        RepeatableIconButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            cd = stringResource(R.string.cd_dpad_up),
            tint = iconTint,
            enabled = enabled,
            testTag = "btn_dpad_up",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp)
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPressKey("DPAD_UP")
        }
        RepeatableIconButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            cd = stringResource(R.string.cd_dpad_down),
            tint = iconTint,
            enabled = enabled,
            testTag = "btn_dpad_down",
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPressKey("DPAD_DOWN")
        }
        RepeatableIconButton(
            icon = Icons.Rounded.KeyboardArrowLeft,
            cd = stringResource(R.string.cd_dpad_left),
            tint = iconTint,
            enabled = enabled,
            testTag = "btn_dpad_left",
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 2.dp)
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPressKey("DPAD_LEFT")
        }
        RepeatableIconButton(
            icon = Icons.Rounded.KeyboardArrowRight,
            cd = stringResource(R.string.cd_dpad_right),
            tint = iconTint,
            enabled = enabled,
            testTag = "btn_dpad_right",
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp)
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPressKey("DPAD_RIGHT")
        }

        Surface(
            shape = CircleShape,
            color = if (enabled) okBg else okBg.copy(alpha = 0.85f),
            border = if (okBorder != Color.Transparent) BorderStroke(1.2.dp, okBorder) else null,
            shadowElevation = 2.dp,
            modifier = Modifier
                .size(72.dp)
                .clickable(enabled = enabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPressKey("DPAD_CENTER")
                }
                .testTag("btn_dpad_ok")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "OK",
                    color = if (enabled) Color.White else Color.White.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SwipeTouchpad(
    lang: AppLang,
    bg: Color,
    border: Color,
    enabled: Boolean,
    onPressKey: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(184.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(22.dp))
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPressKey("DPAD_CENTER")
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { dragX = 0f; dragY = 0f },
                    onDrag = { _, dragAmount ->
                        dragX += dragAmount.x
                        dragY += dragAmount.y
                    },
                    onDragEnd = {
                        if (abs(dragX) > 28f || abs(dragY) > 28f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val key = if (abs(dragX) > abs(dragY)) {
                                if (dragX > 0) "DPAD_RIGHT" else "DPAD_LEFT"
                            } else {
                                if (dragY > 0) "DPAD_DOWN" else "DPAD_UP"
                            }
                            onPressKey(key)
                        }
                    }
                )
            }
            .testTag("swipe_touchpad")
    ) {
        Text(
            text = Strings.t(lang, "↕ ↔  Vuốt để di chuyển\nChạm để OK", "↕ ↔  Swipe to navigate\nTap for OK"),
            color = Color.White.copy(alpha = 0.9f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun VerticalRocker(
    label: String,
    bg: Color,
    border: Color,
    enabled: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    tagPrefix: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(26.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(26.dp))
            .padding(vertical = 2.dp, horizontal = 3.dp)
    ) {
        RepeatableIconButton(
            icon = if (label == "VOL") Icons.Rounded.Add else Icons.Rounded.KeyboardArrowUp,
            cd = "$label +",
            tint = Color.White,
            enabled = enabled,
            testTag = "btn_${tagPrefix}_up",
            onAction = onUp
        )
        Text(
            label,
            color = Color.White.copy(alpha = if (enabled) 0.95f else 0.78f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        RepeatableIconButton(
            icon = if (label == "VOL") Icons.Rounded.Remove else Icons.Rounded.KeyboardArrowDown,
            cd = "$label -",
            tint = Color.White,
            enabled = enabled,
            testTag = "btn_${tagPrefix}_down",
            onAction = onDown
        )
    }
}

@Composable
private fun MediaRow(bg: Color, border: Color, enabled: Boolean, onPressKey: (String) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        RoundRemoteButton(Icons.Rounded.FastRewind, "Rewind", bg, border, Color.White, enabled, "btn_rewind") { onPressKey("MEDIA_REWIND") }
        RoundRemoteButton(Icons.Rounded.PlayArrow, "Play/Pause", bg, border, Color.White, enabled, "btn_play_pause") { onPressKey("MEDIA_PLAY_PAUSE") }
        RoundRemoteButton(Icons.Rounded.FastForward, "Forward", bg, border, Color.White, enabled, "btn_forward") { onPressKey("MEDIA_FAST_FORWARD") }
    }
}

@Composable
private fun NumberPadGrid(
    bg: Color,
    border: Color,
    enabled: Boolean,
    includeMuteDel: Boolean,
    onPressKey: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { d ->
                    TextRemoteButton(d, bg, border, Color.White, enabled, "btn_num_$d") { onPressKey("KEYCODE_$d") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            if (includeMuteDel) {
                RoundRemoteButton(Icons.AutoMirrored.Rounded.VolumeOff, stringResource(R.string.cd_mute), bg, border, Color.White, enabled, "btn_mute_num") { onPressKey("VOLUME_MUTE") }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            TextRemoteButton("0", bg, border, Color.White, enabled, "btn_num_0") { onPressKey("KEYCODE_0") }
            if (includeMuteDel) {
                RoundRemoteButton(Icons.AutoMirrored.Rounded.Backspace, "Delete", bg, border, Color.White, enabled, "btn_del") { onPressKey("DEL") }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }
    }
}

@Composable
private fun RoundRemoteButton(
    icon: ImageVector,
    contentDescription: String,
    bg: Color,
    border: Color,
    tint: Color,
    enabled: Boolean,
    testTag: String,
    size: Dp = 48.dp,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = CircleShape,
        color = if (enabled) bg else bg.copy(alpha = 0.82f),
        border = if (border != Color.Transparent) BorderStroke(1.dp, border) else null,
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = Modifier
            .size(size.coerceAtLeast(48.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.74f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun TextRemoteButton(
    label: String,
    bg: Color,
    border: Color,
    tint: Color,
    enabled: Boolean,
    testTag: String,
    size: Dp = 48.dp,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = CircleShape,
        color = if (enabled) bg else bg.copy(alpha = 0.82f),
        border = if (border != Color.Transparent) BorderStroke(1.dp, border) else null,
        shadowElevation = if (enabled) 2.dp else 0.dp,
        modifier = Modifier
            .size(size.coerceAtLeast(48.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (enabled) tint else tint.copy(alpha = 0.78f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PillRemoteButton(
    text: String,
    bg: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.2f else 0.12f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = Color.White,
            disabledContainerColor = bg.copy(alpha = 0.78f),
            disabledContentColor = Color.White.copy(alpha = 0.78f)
        ),
        modifier = modifier.height(48.dp)
    ) {
        Text(text = text, maxLines = 1, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RepeatableIconButton(
    icon: ImageVector,
    cd: String,
    tint: Color,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onAction: () -> Unit
) {
    val scope = rememberCoroutineScope()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { onAction() },
                    onPress = {
                        val repeatJob = scope.launch {
                            delay(450L)
                            while (true) {
                                onAction()
                                delay(250L)
                            }
                        }
                        tryAwaitRelease()
                        repeatJob.cancel()
                    }
                )
            }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = cd,
            tint = if (enabled) tint else tint.copy(alpha = 0.72f),
            modifier = Modifier.size(26.dp)
        )
    }
}
