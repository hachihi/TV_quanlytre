package com.hachihi.remote

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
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
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.LanUtils
import com.hachihi.remote.data.Strings
import com.hachihi.remote.ui.components.HachihiTopBar
import com.hachihi.remote.ui.components.PairingPinDialog
import com.hachihi.remote.ui.components.ToastOverlay
import com.hachihi.remote.ui.screens.AutomationScreen
import com.hachihi.remote.ui.screens.DevicesScreen
import com.hachihi.remote.ui.screens.MediaScreen
import com.hachihi.remote.ui.screens.RemoteScreen
import com.hachihi.remote.ui.screens.SettingsHelpScreen
import com.hachihi.remote.ui.theme.HachihiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private enum class MainTab(
    val tag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelVi: String,
    val labelEn: String
) {
    REMOTE("tab_remote", Icons.Rounded.SettingsRemote, Icons.Outlined.SettingsRemote, "Remote", "Remote"),
    DEVICES("tab_devices", Icons.Rounded.Devices, Icons.Outlined.Devices, "Thiết bị", "Devices"),
    MEDIA("tab_media", Icons.Rounded.Cast, Icons.Outlined.Cast, "Media", "Media"),
    AUTOMATION("tab_automation", Icons.Rounded.Schedule, Icons.Outlined.Schedule, "Lịch hẹn", "Schedule"),
    SETTINGS("tab_settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "Cài đặt", "Settings");

    fun label(lang: AppLang): String = Strings.t(lang, labelVi, labelEn)
}

class MainActivity : ComponentActivity() {
    private val vm: RemoteViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        vm.onAppResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.hachihi.remote.diagnostics.CrashReporter.install(this)
        enableEdgeToEdge()

        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            HachihiTheme(themeMode = state.prefs.themeMode, remoteOnlyMode = state.remoteOnlyMode) {
                HachihiApp(state = state, vm = vm)
                com.hachihi.remote.ui.components.CrashReportDialog(lang = state.prefs.lang)
            }
        }
    }
}

@Composable
private fun HachihiApp(
    state: MainUiState,
    vm: RemoteViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = state.prefs.lang
    var currentTab by rememberSaveable { mutableStateOf(MainTab.REMOTE) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }

    // Exit fullscreen remote-only mode or return to Remote tab on Back
    BackHandler(enabled = state.remoteOnlyMode || currentTab != MainTab.REMOTE) {
        if (state.remoteOnlyMode) {
            vm.toggleRemoteOnly(false)
        } else {
            currentTab = MainTab.REMOTE
        }
    }

    // Media picker (zero-permission document picker)
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            vm.addMediaUris(uris)
        }
    }

    // Export file creator (CSV / JSON / TXT)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                vm.showToast(Strings.t(lang, "✓ Đã xuất báo cáo", "✓ Report exported"))
            }.onFailure { err ->
                vm.showToast("✗ ${err.message}")
            }
        }
    }

    // Backup restore picker (JSON)
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { raw ->
                if (!raw.isNullOrBlank()) vm.importBackupJson(raw)
            }.onFailure { err ->
                vm.showToast("✗ ${err.message}")
            }
        }
    }

    // APK export launcher (copies the real installed APK via zero-permission SAF)
    val apkExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val splits = context.applicationInfo.splitSourceDirs
                    require(splits.isNullOrEmpty()) {
                        Strings.t(
                            lang,
                            "Bản cài hiện tại là Split APK (nhiều tệp). Hãy tải APK gốc từ menu Xuất/APK của AI Studio.",
                            "Current install uses split APKs. Export a universal APK from AI Studio's menu."
                        )
                    }
                    val apkFile = File(context.applicationInfo.sourceDir)
                    require(apkFile.exists() && apkFile.canRead()) {
                        Strings.t(lang, "Không đọc được file APK hiện tại", "Cannot read installed APK file")
                    }
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error(Strings.t(lang, "Không mở được vị trí lưu", "Cannot open destination file"))
                    out.use { output ->
                        apkFile.inputStream().use { input ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    }
                    apkFile.length()
                }
            }
            result.onSuccess { bytes ->
                val mb = "%.1f".format(Locale.US, bytes / (1024.0 * 1024.0))
                vm.showToast(
                    Strings.t(
                        lang,
                        "✓ Đã lưu file APK (${mb} MB). Bạn có thể cài hoặc chép sang máy khác.",
                        "✓ Saved APK (${mb} MB). You can copy it to another device."
                    )
                )
            }.onFailure { err ->
                vm.showToast("✗ ${err.message}")
            }
        }
    }

    // Notification permission launcher (Android 13+ for foreground cast notification)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* best-effort; foreground service still functions */ }

    // Speech recognizer for voice commands
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val transcript = matches?.firstOrNull()
        if (!transcript.isNullOrBlank()) {
            vm.handleVoiceTranscript(transcript)
        }
    }

    fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (lang == AppLang.EN) "en-US" else "vi-VN"
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                Strings.t(lang, "Nói lệnh điều khiển TV…", "Speak a TV command…")
            )
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            vm.showToast(
                Strings.t(
                    lang,
                    "Thiết bị không có dịch vụ nhận diện giọng nói",
                    "Speech recognition service unavailable on this device"
                )
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSpeechRecognizer()
        } else {
            vm.showToast(
                Strings.t(
                    lang,
                    "Cần quyền micro để dùng lệnh giọng nói",
                    "Microphone permission is required for voice commands"
                )
            )
        }
    }

    fun onVoiceClick() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchSpeechRecognizer()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val selectedDevices = state.devices.filter { it.id in state.prefs.selectedIds }

    val apkVersionName = remember(context) {
        com.hachihi.remote.update.UpdateChecker.currentVersion(context).second
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp && !state.remoteOnlyMode
        val navItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val railItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (!state.remoteOnlyMode) {
                    HachihiTopBar(
                        lang = lang,
                        themeMode = state.prefs.themeMode,
                        selectedDevices = selectedDevices,
                        isRemoteScreen = currentTab == MainTab.REMOTE,
                        remoteOnlyMode = state.remoteOnlyMode,
                        onSelectTheme = vm::updateTheme,
                        onToggleRemoteOnly = { vm.toggleRemoteOnly(!state.remoteOnlyMode) },
                        onTapDeviceChip = { currentTab = MainTab.DEVICES }
                    )
                }
            },
            bottomBar = {
                if (!useNavRail && !state.remoteOnlyMode) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = NavigationBarDefaults.windowInsets
                        ) {
                            MainTab.entries.forEach { tab ->
                                val isSelected = currentTab == tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label(lang)
                                        )
                                    },
                                    label = {
                                        Text(
                                            tab.label(lang),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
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
                            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            MainTab.entries.forEach { tab ->
                                val isSelected = currentTab == tab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label(lang)
                                        )
                                    },
                                    label = {
                                        Text(
                                            tab.label(lang),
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
                            MainTab.REMOTE -> RemoteScreen(
                                state = state,
                                onSelectDevice = vm::selectDevice,
                                onSelectIds = vm::selectIds,
                                onSetGroupMode = vm::setGroupMode,
                                onToggleFavorite = vm::toggleFavoriteDevice,
                                onSaveGroup = vm::saveGroup,
                                onDeleteGroup = vm::deleteGroup,
                                onConnectDevices = { ids -> vm.connectDevices(ids, force = true) },
                                onPressKey = vm::sendKey,
                                onPerformAction = { act -> vm.performAction(act) },
                                onSendText = vm::sendText,
                                onSearchYouTube = vm::searchYouTube,
                                onSendUrl = vm::sendUrlOrCast,
                                onPinCurrentApp = vm::addShortcut,
                                onDeleteShortcut = vm::deleteShortcut,
                                onSetSleepTimer = vm::setSleepTimer,
                                onToggleTouchpad = vm::toggleTouchpad,
                                onToggleRemoteOnly = vm::toggleRemoteOnly,
                                onVoiceClick = ::onVoiceClick,
                                onNavigateToDevices = { currentTab = MainTab.DEVICES },
                                onNavigateToMedia = { currentTab = MainTab.MEDIA }
                            )

                            MainTab.DEVICES -> DevicesScreen(
                                state = state,
                                onScanNetwork = vm::scanNetwork,
                                onStopScan = vm::stopScan,
                                onSaveExtraRanges = vm::saveExtraRanges,
                                onAddDiscovered = { d -> vm.addMultipleDiscovered(listOf(d)) },
                                onAddAllDiscovered = vm::addMultipleDiscovered,
                                onIdentifyIp = vm::identifyIp,
                                onTestTcpPort = vm::testTcpPort,
                                onTestTclVolDown = vm::sendTclTestVolumeDown,
                                onSaveDevice = vm::addOrUpdateDevice,
                                onDeleteDevices = vm::deleteSelectedDevices,
                                onConnectDevices = { ids -> vm.connectDevices(ids, force = true) },
                                onPairDevice = vm::startPairing,
                                onExportScanCsv = {
                                    val report = state.lastScanReport ?: return@DevicesScreen
                                    pendingExportText = LanUtils.buildScanReportCsv(report)
                                    exportLauncher.launch("hachihi_scan_report.csv")
                                },
                                onExportScanJson = {
                                    val report = state.lastScanReport ?: return@DevicesScreen
                                    pendingExportText = LanUtils.buildScanReportJson(report)
                                    exportLauncher.launch("hachihi_scan_report.json")
                                },
                                onRefreshLogs = vm::refreshLogs,
                                onSelectTclDevice = vm::selectTclLabDevice,
                                onSendTclKey = vm::sendTclLabKey,
                                onMarkTclKey = vm::markTclLabKey,
                                onRunTclDiag = vm::runTclDiagnostics,
                                onRunTclDial = vm::runTclDial,
                                onExportTclReport = { asJson ->
                                    val content = vm.buildTclReportText(asJson)
                                    if (content.isNotBlank()) {
                                        pendingExportText = content
                                        val ext = if (asJson) "json" else "txt"
                                        exportLauncher.launch("hachihi_tcl_report.$ext")
                                    }
                                }
                            )

                            MainTab.MEDIA -> MediaScreen(
                                state = state,
                                onPickFiles = {
                                    mediaPicker.launch(arrayOf("image/*", "video/*", "audio/*"))
                                },
                                onPlayQueue = { startId ->
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    vm.playCastQueue(startId)
                                },
                                onControlCast = vm::controlCast,
                                onMoveItem = vm::moveCastItem,
                                onRemoveItem = vm::removeCastItem,
                                onClearQueue = vm::clearCastQueue,
                                onUpdateSlideSeconds = vm::updateSlideSeconds,
                                onToggleRepeat = vm::toggleRepeatQueue,
                                onCastDirectUrl = vm::castDirectUrl,
                                onSendUrlOrCast = vm::sendUrlOrCast,
                                onNavigateToDevices = { currentTab = MainTab.DEVICES }
                            )

                            MainTab.AUTOMATION -> AutomationScreen(
                                state = state,
                                onAddSchedule = vm::addSchedule,
                                onDeleteSchedule = vm::deleteSchedule,
                                onAddChannel = vm::addChannel,
                                onDeleteChannel = vm::deleteChannel,
                                onTuneChannel = vm::tuneChannel,
                                onAddScene = vm::addScene,
                                onDeleteScene = vm::deleteScene,
                                onRunScene = vm::runScene,
                                onSaveParentalLock = vm::saveParentalLock
                            )

                            MainTab.SETTINGS -> SettingsHelpScreen(
                                state = state,
                                onSelectLanguage = vm::updateLanguage,
                                onSelectTheme = vm::updateTheme,
                                onSelectSkin = vm::updateSkin,
                                onSelectLayout = vm::updateLayout,
                                onBackupConfig = {
                                    pendingExportText = vm.exportBackupJson()
                                    exportLauncher.launch("hachihi_remote_backup.json")
                                },
                                onRestoreConfig = {
                                    restoreLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onExportApk = {
                                    apkExportLauncher.launch("HACHIHI-Remote-v$apkVersionName.apk")
                                },
                                onShareApk = {
                                    scope.launch {
                                        val shareResult = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val splits = context.applicationInfo.splitSourceDirs
                                                require(splits.isNullOrEmpty()) {
                                                    Strings.t(
                                                        lang,
                                                        "Bản cài hiện tại là Split APK. Hãy xuất APK gốc từ menu Cài đặt của AI Studio.",
                                                        "Current install uses split APKs. Export a universal APK from AI Studio."
                                                    )
                                                }
                                                val src = File(context.applicationInfo.sourceDir)
                                                require(src.exists() && src.canRead()) {
                                                    Strings.t(lang, "Không đọc được file APK hiện tại", "Cannot read installed APK")
                                                }
                                                val dir = File(context.cacheDir, "apk_share").apply { mkdirs() }
                                                val dest = File(dir, "HACHIHI-Remote-v$apkVersionName.apk")
                                                src.inputStream().use { input ->
                                                    dest.outputStream().use { output ->
                                                        input.copyTo(output, bufferSize = 64 * 1024)
                                                    }
                                                }
                                                FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    dest
                                                )
                                            }
                                        }
                                        shareResult.onSuccess { uri ->
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/vnd.android.package-archive"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    sendIntent,
                                                    Strings.t(lang, "Chia sẻ file APK", "Share APK file")
                                                )
                                            )
                                        }.onFailure { err ->
                                            vm.showToast("✗ ${err.message}")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Floating toast feedback overlay
                ToastOverlay(
                    message = state.toastMessage,
                    onDismiss = vm::clearToast,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    // Pairing PIN dialog
    val pairingDevId = state.pairingDeviceId
    if (pairingDevId != null) {
        val devName = state.devices.firstOrNull { it.id == pairingDevId }?.name ?: "TV"
        PairingPinDialog(
            lang = lang,
            deviceName = devName,
            secondsLeft = state.pairingSecondsLeft,
            error = state.pairingError,
            onSubmit = vm::submitPairingPin,
            onCancel = { vm.cancelPairing(pairingDevId) }
        )
    }
}
