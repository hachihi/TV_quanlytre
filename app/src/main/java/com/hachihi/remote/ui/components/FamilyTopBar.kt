package com.hachihi.remote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.R
import com.hachihi.remote.data.ConnectionState
import com.hachihi.remote.data.TvDevice
import com.hachihi.remote.ui.theme.SageGreen
import com.hachihi.remote.ui.theme.SageGreenSoft
import com.hachihi.remote.ui.theme.SoftHoney
import com.hachihi.remote.ui.theme.SoftHoneyText
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.WarmCoral

@Composable
fun FamilyTopBar(
    selectedDevice: TvDevice?,
    hasParentPin: Boolean,
    pinSessionSecondsLeft: Int,
    onTapDeviceStatus: () -> Unit,
    onLockParentSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when (selectedDevice?.state) {
        ConnectionState.CONNECTED, ConnectionState.CAST -> SageGreen
        ConnectionState.CONNECTING, ConnectionState.RECONNECTING, ConnectionState.PAIRING -> SoftHoney
        null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        else -> WarmCoral
    }

    val friendlyStatus = when {
        selectedDevice == null -> "Chưa chọn TV gia đình"
        selectedDevice.state == ConnectionState.CONNECTED || selectedDevice.state == ConnectionState.CAST ->
            "${selectedDevice.name} · Sẵn sàng"
        selectedDevice.state == ConnectionState.CONNECTING || selectedDevice.state == ConnectionState.RECONNECTING ->
            "${selectedDevice.name} · Đang gọi TV…"
        selectedDevice.state == ConnectionState.PAIRING ->
            "${selectedDevice.name} · Nhập mã trên TV"
        else -> "${selectedDevice.name} · Chưa kết nối"
    }

    val isSessionUnlocked = hasParentPin && pinSessionSecondsLeft > 0

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.statusBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onTapDeviceStatus)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("family_top_device_chip")
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            tint = TextEspresso,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextEspresso,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = friendlyStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isSessionUnlocked) {
                val mins = (pinSessionSecondsLeft + 59) / 60
                Surface(
                    color = SageGreenSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onLockParentSession)
                        .testTag("family_top_lock_session_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = "Khóa lại khu vực ba mẹ",
                            tint = TextEspresso,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Mở ${mins}p",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextEspresso
                        )
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = SoftHoneyText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
