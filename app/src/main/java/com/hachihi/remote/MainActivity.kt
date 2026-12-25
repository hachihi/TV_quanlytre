package com.hachihi.remote

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.scheduling.FamilyNotifier
import com.hachihi.remote.ui.components.FamilyTopBar
import com.hachihi.remote.ui.components.PairingPinDialog
import com.hachihi.remote.ui.components.ParentPinDialog
import com.hachihi.remote.ui.components.TimeUpOverlay
import com.hachihi.remote.ui.components.ToastOverlay
import com.hachihi.remote.ui.components.TvBoardDialog
import com.hachihi.remote.ui.screens.ChildDetailScreen
import com.hachihi.remote.ui.screens.FamilyHomeScreen
import com.hachihi.remote.ui.screens.FamilySettingsScreen
import com.hachihi.remote.ui.screens.KidsScheduleScreen
import com.hachihi.remote.ui.theme.HachihiTheme
import com.hachihi.remote.ui.theme.TextEspresso
import com.hachihi.remote.ui.theme.TextTaupe
import com.hachihi.remote.ui.theme.WarmApricotSoft

private enum class FamilyTab(
    val tag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val label: String
) {
    HOME("tab_home", Icons.Rounded.Home, Icons.Outlined.Home, "Trang chủ"),
    SCHEDULE("tab_schedule", Icons.Rounded.People, Icons.Outlined.PeopleOutline, "Các bé & Lịch"),
    SETTINGS("tab_settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "Cài đặt")
}

private sealed class PinDialogMode {
    data class VerifyAction(val title: String, val onVerified: () -> Unit) : PinDialogMode()
    data object SetNew : PinDialogMode()
    data object ChangeOld : PinDialogMode()
    data class ChangeNew(val oldPin: String) : PinDialogMode()
    data object Remove : PinDialogMode()
}

class MainActivity : ComponentActivity() {
    private val vm: RemoteViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        vm.onAppResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FamilyNotifier.ensureChannels(this)
        enableEdgeToEdge()

        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            HachihiTheme {
                FamilyTvApp(state = state, vm = vm)
            }
        }
    }
}

@Composable
private fun FamilyTvApp(
    state: MainUiState,
    vm: RemoteViewModel
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(FamilyTab.HOME) }
    var activeChildDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var pinDialogMode by remember { mutableStateOf<PinDialogMode?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* best-effort gentle notification permission */ }

    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun runWithParentPin(title: String, action: () -> Unit) {
        if (!state.hasParentPin || vm.isPinSessionUnlocked()) {
            action()
        } else {
            pinDialogMode = PinDialogMode.VerifyAction(title, action)
        }
    }

    BackHandler(enabled = currentTab != FamilyTab.HOME && activeChildDetailId == null) {
        currentTab = FamilyTab.HOME
    }

    val selectedDevice = state.devices.firstOrNull { it.id in state.prefs.selectedIds }
        ?: state.devices.firstOrNull()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp
        val navItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = TextEspresso,
            selectedTextColor = TextEspresso,
            indicatorColor = WarmApricotSoft,
            unselectedIconColor = TextTaupe,
            unselectedTextColor = TextTaupe
        )
        val railItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = TextEspresso,
            selectedTextColor = TextEspresso,
            indicatorColor = WarmApricotSoft,
            unselectedIconColor = TextTaupe,
            unselectedTextColor = TextTaupe
        )

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                FamilyTopBar(
                    selectedDevice = selectedDevice,
                    hasParentPin = state.hasParentPin,
                    pinSessionSecondsLeft = state.pinSessionSecondsLeft,
                    onTapDeviceStatus = {
                        activeChildDetailId = null
                        currentTab = FamilyTab.SETTINGS
                    },
                    onLockParentSession = vm::lockParentSession
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = NavigationBarDefaults.windowInsets
                        ) {
                            FamilyTab.entries.forEach { tab ->
                                val isSelected = currentTab == tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        currentTab = tab
                                        if (tab != FamilyTab.SCHEDULE) activeChildDetailId = null
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = navItemColors,
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Vertical + WindowInsetsSides.Start
                            ),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            FamilyTab.entries.forEach { tab ->
                                val isSelected = currentTab == tab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = {
                                        currentTab = tab
                                        if (tab != FamilyTab.SCHEDULE) activeChildDetailId = null
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = railItemColors,
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (currentTab) {
                            FamilyTab.HOME -> FamilyHomeScreen(
                                state = state,
                                onSelectChildFilter = vm::selectChildFilter,
                                onToggleParentsWatching = { enabled ->
                                    if (enabled) {
                                        runWithParentPin("Xác nhận bố mẹ đang xem") {
                                            vm.toggleParentsWatchingMode(true)
                                        }
                                    } else {
                                        vm.toggleParentsWatchingMode(false)
                                    }
                                },
                                onRequestExtend10Min = {
                                    runWithParentPin("Xác nhận thêm 10 phút") {
                                        ensureNotifPermission()
                                        val targetId = state.selectedChildId.takeIf { it != "all" }
                                        vm.extendViewingTime(10, targetId)
                                    }
                                },
                                onFinishViewingNow = {
                                    val targetId = state.selectedChildId.takeIf { it != "all" }
                                    vm.finishViewingNow(targetId)
                                },
                                onSendQuickMessage = { msg ->
                                    val targetId = state.selectedChildId.takeIf { it != "all" }
                                    vm.sendQuickMessageToTv(msg, targetId)
                                },
                                onOpenTimetableBoard = { child ->
                                    vm.showTimetableBoardOnTv(child)
                                },
                                onSendKey = { key ->
                                    if (selectedDevice == null) {
                                        vm.showToast("Ba mẹ hãy chọn TV phòng khách ở mục Cài đặt trước nhé.")
                                        currentTab = FamilyTab.SETTINGS
                                    } else {
                                        vm.sendKey(key)
                                    }
                                },
                                onPowerToggle = {
                                    if (selectedDevice == null) {
                                        vm.showToast("Ba mẹ hãy chọn TV phòng khách ở mục Cài đặt trước nhé.")
                                        currentTab = FamilyTab.SETTINGS
                                    } else {
                                        vm.sendKey("POWER")
                                    }
                                },
                                onGoToSchedules = { currentTab = FamilyTab.SCHEDULE },
                                onGoToSettings = { currentTab = FamilyTab.SETTINGS }
                            )

                            FamilyTab.SCHEDULE -> {
                                val detailChild = activeChildDetailId?.let { cid ->
                                    state.childProfiles.firstOrNull { it.id == cid }
                                }
                                if (detailChild != null) {
                                    ChildDetailScreen(
                                        child = detailChild,
                                        otherChildren = state.childProfiles.filter { it.id != detailChild.id },
                                        slots = state.viewingSlots.filter { it.childId == detailChild.id },
                                        liveStatus = state.childStatuses[detailChild.id],
                                        onBack = { activeChildDetailId = null },
                                        onProtectedAction = ::runWithParentPin,
                                        onSaveChild = vm::saveChildProfile,
                                        onDeleteChild = vm::deleteChildProfile,
                                        onToggleLock = { locked -> vm.toggleChildManualLock(detailChild.id, locked) },
                                        onGrantBonus10Min = {
                                            ensureNotifPermission()
                                            vm.extendViewingTime(10, detailChild.id)
                                        },
                                        onSaveSlot = { slot ->
                                            ensureNotifPermission()
                                            vm.saveViewingSlot(slot)
                                        },
                                        onToggleSlot = vm::toggleViewingSlot,
                                        onDeleteSlot = vm::deleteViewingSlot,
                                        onAddStarterTemplate = { isWeekend ->
                                            ensureNotifPermission()
                                            vm.addStarterTemplateForChild(detailChild, isWeekend)
                                        },
                                        onCopySchedulesFrom = { srcId ->
                                            ensureNotifPermission()
                                            vm.copySchedulesFromChild(srcId, detailChild.id)
                                        },
                                        onResetWatchedToday = {
                                            vm.resetChildWatchedToday(detailChild.id)
                                        },
                                        onShowTimetableBoard = vm::showTimetableBoardOnTv
                                    )
                                } else {
                                    KidsScheduleScreen(
                                        state = state,
                                        onProtectedAction = ::runWithParentPin,
                                        onOpenChildDetail = { childId -> activeChildDetailId = childId },
                                        onSaveChild = vm::saveChildProfile,
                                        onToggleChildLock = vm::toggleChildManualLock,
                                        onLockParentSession = vm::lockParentSession
                                    )
                                }
                            }

                            FamilyTab.SETTINGS -> FamilySettingsScreen(
                                state = state,
                                onScanWifiTvs = { vm.scanNetwork(false, null) },
                                onStopScan = vm::stopScan,
                                onAddDiscoveredTv = { disc -> vm.addMultipleDiscovered(listOf(disc)) },
                                onSelectPrimaryTv = vm::selectPrimaryDevice,
                                onPairTv = vm::startPairing,
                                onDeleteTv = { id -> vm.deleteSelectedDevices(listOf(id)) },
                                onAddManualTv = { name, address, mode ->
                                    vm.addOrUpdateDevice(
                                        editId = null,
                                        name = name.ifBlank { "TV Phòng khách" },
                                        ip = address,
                                        mode = mode,
                                        port = mode.defaultPort,
                                        autoConnectAndPair = true
                                    )
                                },
                                onSaveSettings = vm::saveFamilySettings,
                                onTestChime = { vm.testGentleChime(isBedtime = true) },
                                onPreviewTimeUp = vm::previewTimeUpScreen,
                                onRequestSetPin = { pinDialogMode = PinDialogMode.SetNew },
                                onRequestChangePin = { pinDialogMode = PinDialogMode.ChangeOld },
                                onRequestRemovePin = { pinDialogMode = PinDialogMode.Remove }
                            )
                        }
                    }
                }

                ToastOverlay(
                    message = state.toastMessage,
                    onDismiss = vm::clearToast,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    // Friendly starry full-screen "Hết giờ xem rồi!" overlay
    state.pendingTimeUpEvent?.let { event ->
        TimeUpOverlay(
            event = event,
            onDismiss = vm::dismissTimeUpEvent,
            onRequestExtend = {
                val targetId = event.childId.ifBlank { null }
                runWithParentPin("Cha mẹ mở khóa & thưởng +10 phút") {
                    ensureNotifPermission()
                    vm.extendViewingTime(10, targetId)
                }
            }
        )
    }

    // Cozy TV quick message & school timetable board preview
    state.activeTvBoardEvent?.let { boardEvent ->
        TvBoardDialog(
            event = boardEvent,
            onDismiss = vm::dismissTvBoard
        )
    }

    // 4-digit Parent PIN modal
    when (val mode = pinDialogMode) {
        is PinDialogMode.VerifyAction -> ParentPinDialog(
            title = mode.title,
            subtitle = "Nhập mã 4 số của ba mẹ (mở khóa 5 phút)",
            onVerify = { pin -> vm.verifyParentPin(pin) },
            onSuccess = {
                pinDialogMode = null
                mode.onVerified()
            },
            onDismiss = { pinDialogMode = null }
        )

        PinDialogMode.SetNew -> ParentPinDialog(
            title = "Đặt mã PIN cha mẹ",
            subtitle = "Chọn 4 chữ số dễ nhớ cho ba mẹ",
            onVerify = { pin -> vm.setOrChangeParentPin(null, pin) },
            onSuccess = { pinDialogMode = null },
            onDismiss = { pinDialogMode = null }
        )

        PinDialogMode.ChangeOld -> ParentPinDialog(
            title = "Nhập mã PIN hiện tại",
            subtitle = "Xác nhận trước khi đổi mã mới",
            onVerify = { pin -> vm.verifyParentPin(pin) },
            onSuccess = { oldPin -> pinDialogMode = PinDialogMode.ChangeNew(oldPin) },
            onDismiss = { pinDialogMode = null }
        )

        is PinDialogMode.ChangeNew -> ParentPinDialog(
            title = "Chọn mã PIN mới",
            subtitle = "Nhập 4 chữ số mới",
            onVerify = { newPin -> vm.setOrChangeParentPin(mode.oldPin, newPin) },
            onSuccess = { pinDialogMode = null },
            onDismiss = { pinDialogMode = null }
        )

        PinDialogMode.Remove -> ParentPinDialog(
            title = "Tắt mã PIN cha mẹ",
            subtitle = "Nhập mã 4 số hiện tại để tắt",
            onVerify = { pin -> vm.clearParentPin(pin) },
            onSuccess = { pinDialogMode = null },
            onDismiss = { pinDialogMode = null }
        )

        null -> Unit
    }

    // TV pairing confirmation dialog when connecting an Android TV for the first time
    val pairingDevId = state.pairingDeviceId
    if (pairingDevId != null) {
        val devName = state.devices.firstOrNull { it.id == pairingDevId }?.name ?: "TV phòng khách"
        PairingPinDialog(
            lang = AppLang.VI,
            deviceName = devName,
            secondsLeft = state.pairingSecondsLeft,
            error = state.pairingError,
            onSubmit = vm::submitPairingPin,
            onCancel = { vm.cancelPairing(pairingDevId) }
        )
    }
}
