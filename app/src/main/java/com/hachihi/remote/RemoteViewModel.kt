package com.hachihi.remote

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hachihi.remote.data.AppLang
import com.hachihi.remote.data.AppLinks
import com.hachihi.remote.data.SendStatus
import com.hachihi.remote.data.AppPreferences
import com.hachihi.remote.data.AppShortcut
import com.hachihi.remote.data.CastQueueItem
import com.hachihi.remote.data.ConnectionState
import com.hachihi.remote.data.DeviceCatalog
import com.hachihi.remote.data.DeviceGroup
import com.hachihi.remote.brands.BrandResult
import com.hachihi.remote.brands.BrandSessions
import com.hachihi.remote.data.DeviceMode
import com.hachihi.remote.data.DiscoveredDevice
import com.hachihi.remote.data.FavoriteChannel
import com.hachihi.remote.data.LanUtils
import com.hachihi.remote.data.LocalDatabase
import com.hachihi.remote.data.LogEntry
import com.hachihi.remote.data.ParentalLockState
import com.hachihi.remote.data.RemoteLayout
import com.hachihi.remote.data.RemoteSkin
import com.hachihi.remote.data.ScanReport
import com.hachihi.remote.data.SceneAction
import com.hachihi.remote.data.ScheduleEntry
import com.hachihi.remote.data.Strings
import com.hachihi.remote.data.TclDiagnosticReport
import com.hachihi.remote.data.TclKeyStatus
import com.hachihi.remote.data.ThemeMode
import com.hachihi.remote.data.TvDevice
import com.hachihi.remote.network.AndroidTvRemoteClient
import com.hachihi.remote.network.CastForegroundService
import com.hachihi.remote.network.CastMediaClient
import com.hachihi.remote.network.LanDiscoveryEngine
import com.hachihi.remote.network.LocalMediaServer
import com.hachihi.remote.network.TclLegacyDriver
import com.hachihi.remote.scheduling.ScheduleAlarmHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class MainUiState(
    val prefs: AppPreferences = AppPreferences(),
    val devices: List<TvDevice> = emptyList(),
    val groups: List<DeviceGroup> = emptyList(),
    val shortcuts: List<AppShortcut> = emptyList(),
    val schedules: List<ScheduleEntry> = emptyList(),
    val channels: List<FavoriteChannel> = emptyList(),
    val scenes: List<SceneAction> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val parentalLock: ParentalLockState = ParentalLockState(),
    val groupMode: Boolean = false,
    val remoteOnlyMode: Boolean = false,
    val irSending: Boolean = false,
    val sendStatus: SendStatus = SendStatus.IDLE,
    val toastMessage: String = "",
    // Pairing
    val pairingDeviceId: Int? = null,
    val pairingSecondsLeft: Int = 0,
    val pairingError: String = "",
    // Sleep timers (deviceId -> remaining seconds)
    val sleepTimersSeconds: Map<Int, Int> = emptyMap(),
    // Discovery
    val isScanning: Boolean = false,
    val scanStatus: String = "",
    val scanPartialDevices: List<DiscoveredDevice> = emptyList(),
    val lastScanReport: ScanReport? = null,
    val localNetworks: List<String> = emptyList(),
    val suggestedRanges: List<String> = emptyList(),
    val primaryLocalIp: String = "",
    // Cast Queue
    val castQueue: List<CastQueueItem> = emptyList(),
    val currentCastItemId: String? = null,
    val castMessage: String = "",
    // TCL Lab
    val tclSelectedDeviceId: Int? = null,
    val tclKeyStatuses: List<TclKeyStatus> = emptyList(),
    val tclDiagReport: TclDiagnosticReport? = null,
    val tclLabOutput: String = "",
    val tclDiagBusy: Boolean = false
)

class RemoteViewModel(application: Application) : AndroidViewModel(application) {
    private val db = LocalDatabase(application)
    private val discovery = LanDiscoveryEngine(application)
    private val mediaServer = LocalMediaServer(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val remoteClients = ConcurrentHashMap<Int, AndroidTvRemoteClient>()
    private val deviceLocks = ConcurrentHashMap<Int, Mutex>()
    private val pairingJobs = ConcurrentHashMap<Int, Job>()
    private val sleepJobs = ConcurrentHashMap<Int, Job>()
    private val sleepDeadlines = ConcurrentHashMap<Int, Long>()
    private var toastJob: Job? = null
    private var castQueueJob: Job? = null
    private var scanJob: Job? = null

    init {
        loadInitialData()
        startBackgroundLoops()
        connectSavedDevicesOnce()
        ScheduleAlarmHelper.scheduleNextAlarm(getApplication())
    }

    private fun lockFor(id: Int): Mutex = deviceLocks.getOrPut(id) { Mutex() }

    private fun loadInitialData() {
        val prefs = db.loadPreferences()
        val devices = db.getDevices().map { d ->
            if (!LanUtils.isPrivateIpv4(d.ip)) {
                d.copy(state = ConnectionState.ERROR, error = "IP không thuộc mạng LAN riêng. Hãy sửa IP.")
            } else d
        }
        val validSel = prefs.selectedIds.filter { id -> devices.any { it.id == id } }
            .ifEmpty { devices.firstOrNull()?.let { listOf(it.id) }.orEmpty() }
        val localInfo = LanUtils.detectLocalNetworks()
        val localNets = localInfo.ranges.map { it.cidrString }
        val suggested = listOf("192.168.0.0/24", "192.168.1.0/24").filter { s ->
            localNets.none { it == s }
        }
        val tclFirst = devices.firstOrNull { it.mode == DeviceMode.TCL }?.id

        _uiState.update {
            it.copy(
                prefs = prefs.copy(selectedIds = validSel),
                devices = devices,
                groups = db.getGroups(),
                shortcuts = db.getShortcuts(),
                schedules = db.getSchedules(),
                channels = db.getChannels(),
                scenes = db.getScenes(),
                logs = db.getLogs(100),
                parentalLock = db.getParentalLockState(),
                groupMode = validSel.size > 1,
                localNetworks = localNets,
                suggestedRanges = suggested,
                primaryLocalIp = LanUtils.getPrimaryLocalIp().orEmpty(),
                tclSelectedDeviceId = tclFirst
            )
        }
        if (tclFirst != null) loadTclKeys(tclFirst)
    }

    private fun startBackgroundLoops() {
        // Live sleep countdown + parental lock refresh every 1s
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val timers = sleepDeadlines.mapValues { ((it.value - now) / 1000L).toInt().coerceAtLeast(0) }
                    .filterValues { it > 0 }
                val lock = db.getParentalLockState()
                _uiState.update { it.copy(sleepTimersSeconds = timers, parentalLock = lock) }
            }
        }
        // Scheduler tick every 15s (exact matching date or weekly weekday+time)
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                delay(15_000L)
                runDueSchedules()
                if (db.getParentalLockState().isLockedNow) {
                    remoteClients.forEach { (_, client) ->
                        if (client.currentSnapshot.isOn == true) {
                            try { client.sendKey(26) } catch (_: Exception) {}
                        }
                    }
                }
            }
        }
    }

    private suspend fun runDueSchedules() {
        val cal = Calendar.getInstance()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0..Sun=6
        val nowHhMm = "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        val stamp = "$today $nowHhMm"
        val schedules = db.getSchedules()
        for (s in schedules) {
            val sHhMm = s.time.take(5)
            val dateMatches = if (s.date.isNotEmpty()) s.date == today else dow.toString() in s.days
            if (dateMatches && sHhMm == nowHhMm && s.lastRun != stamp) {
                db.updateScheduleResult(s.id, stamp, "⏳ Đang chạy")
                refreshSchedules()
                val steps = s.action.split("\n").filter { it.isNotBlank() }
                var err = ""
                for ((idx, step) in steps.withIndex()) {
                    if (idx > 0) delay(5000L)
                    val res = performActionInternal(step, s.targetIds)
                    err = res.firstOrNull { !it.second }?.third.orEmpty()
                    if (err.isNotEmpty()) break
                }
                val ts = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(Date())
                val statusText = if (err.isEmpty()) "✓ Đã chạy lúc $ts" else "✗ ${err.take(80)} lúc $ts"
                db.updateScheduleResult(s.id, stamp, statusText)
                refreshSchedules()
            }
        }
    }

    private val reconnectTries = ConcurrentHashMap<Int, Int>()
    private val reconnectJobs = ConcurrentHashMap<Int, kotlinx.coroutines.Job>()
    private var lastResumeCheck = 0L

    private fun scheduleReconnect(id: Int) {
        if (reconnectJobs[id]?.isActive == true) return
        val tries = reconnectTries[id] ?: 0
        val waits = longArrayOf(1500L, 4000L, 10000L, 20000L)
        if (tries >= waits.size) return
        reconnectJobs[id] = viewModelScope.launch {
            delay(waits[tries])
            reconnectTries[id] = tries + 1
            connectDeviceInternal(id, force = true, silent = true)
        }
    }

    /** Gọi khi mở lại app: kết nối lại những TV đang mất kết nối (trừ TV chưa ghép nối PIN). */
    fun onAppResumed() {
        val now = System.currentTimeMillis()
        if (now - lastResumeCheck < 3000L) return
        lastResumeCheck = now
        _uiState.value.devices.filter {
            it.mode != DeviceMode.CAST && LanUtils.isPrivateIpv4(it.ip) &&
                it.state != ConnectionState.CONNECTED && it.state != ConnectionState.CONNECTING &&
                !it.error.startsWith("InvalidAuth")
        }.forEach { d ->
            reconnectTries.remove(d.id)
            viewModelScope.launch { connectDeviceInternal(d.id, force = false, silent = true) }
        }
    }

    private fun connectSavedDevicesOnce() {
        val toConnect = _uiState.value.devices.filter {
            it.mode != DeviceMode.CAST && LanUtils.isPrivateIpv4(it.ip)
        }
        if (toConnect.isEmpty()) return
        val sem = Semaphore(4)
        toConnect.forEach { d ->
            viewModelScope.launch {
                sem.withPermit {
                    connectDeviceInternal(d.id, force = false, silent = true)
                }
            }
        }
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = msg) }
        toastJob = viewModelScope.launch {
            delay(5000L)
            _uiState.update { it.copy(toastMessage = "") }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = "") }
    }

    private var statusResetJob: kotlinx.coroutines.Job? = null

    private fun setSendStatus(status: SendStatus) {
        _uiState.update { it.copy(sendStatus = status) }
        statusResetJob?.cancel()
        statusResetJob = viewModelScope.launch {
            delay(if (status == SendStatus.FAIL) 4000L else 2500L)
            _uiState.update { it.copy(sendStatus = SendStatus.IDLE) }
        }
    }

    /** Thay cho toast "Đã gửi...": thành công -> đèn xanh (không che remote); lỗi -> đèn đỏ + 1 thông báo ngắn. */
    private fun reportResults(results: List<Triple<String, Boolean, String>>) {
        val ok = results.isNotEmpty() && results.all { it.second }
        setSendStatus(if (ok) SendStatus.OK else SendStatus.FAIL)
        if (!ok) showToast(results.filter { !it.second }.joinToString("\n") { "✗ ${it.first}: ${it.third}" })
    }

    private fun pulseIrLed() {
        setSendStatus(SendStatus.SENDING)
        _uiState.update { it.copy(irSending = true) }
        viewModelScope.launch {
            delay(200L)
            _uiState.update { it.copy(irSending = false) }
        }
    }

    private fun checkParentalUnlocked(): Boolean {
        val lock = db.getParentalLockState()
        _uiState.update { it.copy(parentalLock = lock) }
        if (lock.isLockedNow) {
            showToast(Strings.t(_uiState.value.prefs.lang, "Đang khoá trẻ em, ngoài giờ được xem", "Parental lock active outside viewing hours"))
            return false
        }
        return true
    }

    // ---- Preferences ----
    fun updateLanguage(lang: AppLang) = updatePrefs { it.copy(lang = lang) }
    fun updateTheme(mode: ThemeMode) = updatePrefs { it.copy(themeMode = mode) }
    fun updateSkin(skin: RemoteSkin) = updatePrefs { it.copy(remoteSkin = skin) }
    fun updateLayout(layout: RemoteLayout) = updatePrefs { it.copy(remoteLayout = layout) }
    fun toggleTouchpad() = updatePrefs { it.copy(touchpadMode = !it.touchpadMode) }
    fun toggleRemoteOnly(enable: Boolean) { _uiState.update { it.copy(remoteOnlyMode = enable) } }
    fun setGroupMode(enable: Boolean) {
        _uiState.update { state ->
            val nextSel = if (!enable && state.prefs.selectedIds.size > 1) {
                listOf(state.prefs.selectedIds.first())
            } else state.prefs.selectedIds
            val nextPrefs = state.prefs.copy(selectedIds = nextSel)
            db.savePreferences(nextPrefs)
            state.copy(groupMode = enable, prefs = nextPrefs)
        }
    }

    private fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        _uiState.update { state ->
            val next = transform(state.prefs)
            db.savePreferences(next)
            state.copy(prefs = next)
        }
    }

    // ---- Selection, Favorites, Groups ----
    fun selectDevice(id: Int) {
        val state = _uiState.value
        val nextIds = if (state.groupMode) {
            val cur = state.prefs.selectedIds.toMutableList()
            if (id in cur) cur.remove(id) else cur.add(id)
            cur
        } else {
            listOf(id)
        }
        updatePrefs { it.copy(selectedIds = nextIds) }
    }

    fun selectIds(ids: List<Int>, enableGroupMode: Boolean = ids.size > 1) {
        val valid = ids.filter { id -> _uiState.value.devices.any { it.id == id } }
        _uiState.update { state ->
            val nextPrefs = state.prefs.copy(selectedIds = valid)
            db.savePreferences(nextPrefs)
            state.copy(prefs = nextPrefs, groupMode = enableGroupMode)
        }
    }

    fun toggleFavoriteDevice(id: Int) {
        updatePrefs { p ->
            val set = p.favoriteIds.toMutableSet()
            if (!set.add(id)) set.remove(id)
            p.copy(favoriteIds = set.toList())
        }
    }

    fun saveGroup(name: String) {
        val ids = _uiState.value.prefs.selectedIds
        val clean = name.trim().take(60)
        if (clean.isEmpty() || ids.size < 2) {
            showToast(Strings.t(_uiState.value.prefs.lang, "Chọn ít nhất 2 thiết bị để lưu nhóm", "Select at least 2 devices"))
            return
        }
        val next = _uiState.value.groups.filter { it.name != clean } + DeviceGroup(clean, ids)
        db.saveGroups(next)
        _uiState.update { it.copy(groups = next) }
        showToast("✓ $clean")
    }

    fun deleteGroup(name: String) {
        val next = _uiState.value.groups.filter { it.name != name }
        db.saveGroups(next)
        _uiState.update { it.copy(groups = next) }
    }

    // ---- Device CRUD ----
    private fun updateDeviceInState(id: Int, transform: (TvDevice) -> TvDevice) {
        _uiState.update { state ->
            state.copy(devices = state.devices.map { if (it.id == id) transform(it) else it })
        }
    }

    private fun reloadDevicesPreservingState() {
        val live = _uiState.value.devices.associateBy { it.id }
        val fresh = db.getDevices().map { d ->
            val prev = live[d.id]
            if (!LanUtils.isPrivateIpv4(d.ip)) {
                d.copy(state = ConnectionState.ERROR, error = "IP không thuộc mạng LAN riêng. Hãy sửa IP.")
            } else if (prev != null && prev.ip == d.ip && prev.mode == d.mode && prev.port == d.port) {
                d.copy(
                    state = prev.state,
                    statusText = prev.statusText,
                    error = prev.error,
                    isOn = prev.isOn,
                    currentApp = prev.currentApp,
                    volumeLevel = prev.volumeLevel,
                    volumeMax = prev.volumeMax,
                    isMuted = prev.isMuted
                )
            } else d
        }
        val tclId = _uiState.value.tclSelectedDeviceId?.takeIf { id -> fresh.any { it.id == id && it.mode == DeviceMode.TCL } }
            ?: fresh.firstOrNull { it.mode == DeviceMode.TCL }?.id
        _uiState.update {
            val validSel = it.prefs.selectedIds.filter { id -> fresh.any { d -> d.id == id } }
            val nextPrefs = it.prefs.copy(selectedIds = validSel)
            db.savePreferences(nextPrefs)
            it.copy(devices = fresh, prefs = nextPrefs, tclSelectedDeviceId = tclId)
        }
        if (tclId != null) loadTclKeys(tclId)
    }

    fun addOrUpdateDevice(
        editId: Int?,
        name: String,
        ip: String,
        mode: DeviceMode,
        port: Int,
        autoConnectAndPair: Boolean = false
    ): Boolean {
        val cleanIp = ip.trim()
        if (!LanUtils.isPrivateIpv4(cleanIp)) {
            showToast(Strings.t(_uiState.value.prefs.lang, "Chỉ hỗ trợ IPv4 LAN riêng (10.x, 172.16-31.x, 192.168.x)", "Only private RFC1918 IPv4 allowed"))
            return false
        }
        return try {
            val saved = if (editId != null) {
                disconnectDevice(editId)
                db.updateDevice(editId, name, cleanIp, mode, port)
                TvDevice(editId, name.trim().ifEmpty { "Thiết bị" }, cleanIp, mode, port)
            } else {
                db.upsertDevice(name, cleanIp, mode, port)
            }
            reloadDevicesPreservingState()
            if (autoConnectAndPair) {
                selectIds(listOf(saved.id), enableGroupMode = false)
                if (saved.mode != DeviceMode.CAST) {
                    viewModelScope.launch {
                        val ok = connectDeviceInternal(saved.id, force = true, silent = false)
                        if (!ok && saved.mode == DeviceMode.REMOTE) {
                            val err = _uiState.value.devices.firstOrNull { it.id == saved.id }?.error.orEmpty()
                            if (err.startsWith("InvalidAuth")) startPairing(saved.id)
                        }
                    }
                }
            } else {
                showToast("✓ ${saved.name}")
            }
            true
        } catch (e: Exception) {
            showToast("✗ ${e.message}")
            false
        }
    }

    fun addMultipleDiscovered(list: List<DiscoveredDevice>) {
        val addedIds = mutableListOf<Int>()
        for (d in list) {
            val mode = d.mode ?: continue
            val sugg = d.suggestion?.item
            // Chỉ dùng cổng của gợi ý khi gợi ý cùng giao thức; tránh REMOTE bị gán cổng Cast 8009.
            val port = if (sugg != null && sugg.driver == mode.id) sugg.defaultPort else mode.defaultPort
            try {
                val dev = db.upsertDevice(d.name, d.ip, mode, port)
                addedIds.add(dev.id)
            } catch (_: Exception) {}
        }
        reloadDevicesPreservingState()
        if (addedIds.isNotEmpty()) {
            selectIds(addedIds, enableGroupMode = addedIds.size > 1)
            showToast("✓ Đã thêm ${addedIds.size} thiết bị")
            addedIds.forEach { id ->
                viewModelScope.launch { connectDeviceInternal(id, force = false, silent = true) }
            }
        }
    }

    fun deleteSelectedDevices(ids: List<Int>) {
        ids.forEach { id ->
            disconnectDevice(id)
            cancelPairing(id)
            db.deleteDevice(id)
        }
        reloadDevicesPreservingState()
        showToast("✓ Đã xóa ${ids.size} thiết bị")
    }

    fun disconnectDevice(id: Int) {
        remoteClients.remove(id)?.disconnect()
    }

    // ---- Connect & Pairing ----
    fun connectDevices(ids: List<Int>, force: Boolean = true) {
        ids.forEach { id ->
            viewModelScope.launch { connectDeviceInternal(id, force = force, silent = false) }
        }
    }

    private suspend fun connectDeviceInternal(id: Int, force: Boolean, silent: Boolean): Boolean {
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return false
        if (dev.mode == DeviceMode.CAST) return true
        if (!LanUtils.isPrivateIpv4(dev.ip)) {
            updateDeviceInState(id) { it.copy(state = ConnectionState.ERROR, error = "IP không thuộc mạng LAN riêng") }
            return false
        }
        val mutex = lockFor(id)
        if (!mutex.tryLock()) {
            if (!silent) showToast(Strings.t(_uiState.value.prefs.lang, "Đang kết nối, vui lòng đợi vài giây", "Connecting, please wait"))
            return false
        }
        try {
            cancelPairing(id)
            if (!force && dev.state == ConnectionState.CONNECTED) return true
            updateDeviceInState(id) { it.copy(state = ConnectionState.CONNECTING, error = "") }

            BrandSessions.brandOf(dev.mode)?.let { brand ->
                brandSessions.drop(id)
                val r = brandSessions.ensure(id, dev.ip, brand)
                return if (r is BrandResult.Ok) {
                    updateDeviceInState(id) { it.copy(state = ConnectionState.CONNECTED, statusText = brand.label, error = "") }
                    if (!silent) showToast("✓ ${dev.name}: Đã kết nối ${brand.label}")
                    true
                } else {
                    val err = when (r) { is BrandResult.NeedsUserAction -> r.message; is BrandResult.Fail -> r.reason; else -> "" }
                    updateDeviceInState(id) { it.copy(state = ConnectionState.ERROR, error = err) }
                    if (!silent) showToast("✗ ${dev.name}: $err")
                    false
                }
            }

            if (dev.mode == DeviceMode.TCL) {
                val (status, ms) = TclLegacyDriver.probePort(dev.ip, dev.port, 2500)
                return if (status == "MỞ") {
                    updateDeviceInState(id) {
                        it.copy(state = ConnectionState.CONNECTED, statusText = "TCL ${ms ?: 0}ms", error = "")
                    }
                    if (!silent) showToast("✓ ${dev.name}: Cổng điều khiển TCL đang mở")
                    true
                } else {
                    val err = "PORT_CLOSED: Không mở được cổng ${dev.port}"
                    updateDeviceInState(id) { it.copy(state = ConnectionState.ERROR, error = err) }
                    if (!silent) showToast("✗ ${dev.name}: $err")
                    false
                }
            }

            // Android TV Remote v2
            disconnectDevice(id)
            val client = AndroidTvRemoteClient(getApplication(), dev.ip, controlPort = dev.port, pairingPort = 6467) { snap ->
                updateDeviceInState(id) { cur ->
                    cur.copy(
                        state = when {
                            snap.connected -> ConnectionState.CONNECTED
                            snap.error.startsWith("Mất kết nối") -> ConnectionState.OFFLINE
                            else -> cur.state
                        },
                        isOn = snap.isOn ?: cur.isOn,
                        currentApp = snap.currentApp.ifEmpty { cur.currentApp },
                        volumeLevel = if (snap.volumeMax > 0) snap.volumeLevel else cur.volumeLevel,
                        volumeMax = if (snap.volumeMax > 0) snap.volumeMax else cur.volumeMax,
                        isMuted = snap.isMuted,
                        error = snap.error
                    )
                }
                // Tự kết nối lại khi TV đóng kết nối / mạng chập chờn (tối đa 4 lần, giãn dần).
                if (snap.connected) {
                    reconnectTries.remove(id)
                } else if (snap.error.startsWith("Mất kết nối")) {
                    scheduleReconnect(id)
                }
            }
            client.connect()
            remoteClients[id] = client
            updateDeviceInState(id) { it.copy(state = ConnectionState.CONNECTED, statusText = "Remote v2", error = "") }
            if (!silent) showToast("✓ ${dev.name}: Đã kết nối Remote v2")
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            updateDeviceInState(id) { it.copy(state = ConnectionState.ERROR, error = msg) }
            if (!silent) showToast("✗ ${dev.name}: $msg")
            return false
        } finally {
            mutex.unlock()
        }
    }

    fun startPairing(deviceId: Int) {
        val dev = _uiState.value.devices.firstOrNull { it.id == deviceId } ?: return
        if (dev.mode != DeviceMode.REMOTE) {
            showToast("Chỉ Android TV Remote v2 hỗ trợ ghép nối PIN")
            return
        }
        viewModelScope.launch {
            disconnectDevice(deviceId)
            cancelPairing(deviceId)
            updateDeviceInState(deviceId) { it.copy(state = ConnectionState.CONNECTING, error = "") }
            try {
                val client = AndroidTvRemoteClient(getApplication(), dev.ip, controlPort = dev.port, pairingPort = 6467) {}
                client.startPairing()
                remoteClients[deviceId] = client
                updateDeviceInState(deviceId) { it.copy(state = ConnectionState.PAIRING, pairSecondsLeft = 30, error = "") }
                _uiState.update { it.copy(pairingDeviceId = deviceId, pairingSecondsLeft = 30, pairingError = "") }
                pairingJobs[deviceId] = viewModelScope.launch {
                    for (sec in 29 downTo 0) {
                        delay(1000L)
                        if (_uiState.value.pairingDeviceId != deviceId) return@launch
                        _uiState.update { it.copy(pairingSecondsLeft = sec) }
                        updateDeviceInState(deviceId) { it.copy(pairSecondsLeft = sec) }
                    }
                    cancelPairing(deviceId)
                    updateDeviceInState(deviceId) {
                        it.copy(state = ConnectionState.UNKNOWN, error = "Hết 30 giây chờ nhập mã. Bấm Ghép nối để lấy mã mới.")
                    }
                }
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                updateDeviceInState(deviceId) { it.copy(state = ConnectionState.ERROR, error = msg) }
                _uiState.update { it.copy(pairingDeviceId = null, pairingError = msg) }
                showToast("✗ ${dev.name}: $msg")
            }
        }
    }

    fun submitPairingPin(code: String) {
        val deviceId = _uiState.value.pairingDeviceId ?: return
        val client = remoteClients[deviceId] ?: run {
            _uiState.update { it.copy(pairingError = "Phiên ghép nối đã hết hạn") }
            return
        }
        viewModelScope.launch {
            try {
                client.finishPairing(code)
                cancelPairing(deviceId)
                val ok = connectDeviceInternal(deviceId, force = true, silent = false)
                if (ok) showToast("✓ Đã ghép nối và kết nối")
            } catch (e: Exception) {
                _uiState.update { it.copy(pairingError = e.message ?: "Sai mã PIN") }
            }
        }
    }

    fun cancelPairing(deviceId: Int? = _uiState.value.pairingDeviceId) {
        if (deviceId == null) return
        pairingJobs.remove(deviceId)?.cancel()
        remoteClients[deviceId]?.cancelPairing()
        if (_uiState.value.pairingDeviceId == deviceId) {
            _uiState.update { it.copy(pairingDeviceId = null, pairingSecondsLeft = 0, pairingError = "") }
            updateDeviceInState(deviceId) {
                if (it.state == ConnectionState.PAIRING) it.copy(state = ConnectionState.UNKNOWN, pairSecondsLeft = 0) else it
            }
        }
    }

    // ---- Commands & Actions ----
    fun sendKey(keyName: String) {
        if (!checkParentalUnlocked()) return
        val ids = _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) {
            showToast(Strings.t(_uiState.value.prefs.lang, "Chọn ít nhất một TV / Box", "Select at least one TV / Box"))
            return
        }
        if (keyName == "POWER" && ids.size > 1) {
            showToast(Strings.t(_uiState.value.prefs.lang, "Phím nguồn chỉ dùng với 1 TV. Dùng Bật/Tắt riêng cho nhóm.", "Power button is single-device only."))
            return
        }
        pulseIrLed()
        viewModelScope.launch {
            val results = ids.map { id -> sendKeyToDevice(id, keyName) }
            reportResults(results)
            refreshLogs()
        }
    }

    private val brandSessions by lazy { BrandSessions(getApplication<Application>()) }

    private suspend fun sendKeyToDevice(id: Int, keyName: String): Triple<String, Boolean, String> {
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return Triple("#$id", false, "Không tìm thấy")
        if (!LanUtils.isPrivateIpv4(dev.ip)) return Triple(dev.name, false, "IP ngoài LAN")
        BrandSessions.brandOf(dev.mode)?.let { brand ->
            val c = brandSessions.ensure(id, dev.ip, brand)
            if (c !is BrandResult.Ok) {
                val msg = when (c) { is BrandResult.NeedsUserAction -> c.message; is BrandResult.Fail -> c.reason; else -> "" }
                updateDeviceInState(id) { it.copy(state = ConnectionState.ERROR, error = msg) }
                db.addLog(dev.name, keyName, msg)
                return Triple(dev.name, false, msg)
            }
            val r = brandSessions.send(id, keyName)
            val ok = r is BrandResult.Ok
            val msg = if (ok) "Đã gửi" else (r as? BrandResult.Fail)?.reason ?: "Lỗi"
            updateDeviceInState(id) { it.copy(state = if (ok) ConnectionState.CONNECTED else ConnectionState.ERROR, error = if (ok) "" else msg) }
            db.addLog(dev.name, keyName, msg)
            return Triple(dev.name, ok, msg)
        }
        val keyCode = DeviceCatalog.ANDROID_KEYS[keyName] ?: return Triple(dev.name, false, "Phím không hợp lệ")
        return try {
            if (dev.mode == DeviceMode.TCL) {
                TclLegacyDriver.sendMappedKey(dev.ip, dev.port, keyName)
                updateDeviceInState(id) { it.copy(state = ConnectionState.CONNECTED, error = "") }
                val msg = "Đã gửi (TCL không báo xác nhận)"
                db.addLog(dev.name, keyName, msg)
                Triple(dev.name, true, msg)
            } else if (dev.mode == DeviceMode.REMOTE) {
                if (keyName in DeviceCatalog.TCL_ONLY_KEYS && keyName !in AppLinks.KEY_LINKS) {
                    return Triple(dev.name, false, "Phím này chỉ dành cho TV TCL")
                }
                var client = remoteClients[id]
                if (client == null || !client.currentSnapshot.connected) {
                    val ok = connectDeviceInternal(id, force = true, silent = true)
                    if (!ok) {
                        val err = _uiState.value.devices.firstOrNull { it.id == id }?.error.orEmpty()
                        db.addLog(dev.name, keyName, err)
                        return Triple(dev.name, false, err)
                    }
                    client = remoteClients[id]
                }
                val appLink = AppLinks.KEY_LINKS[keyName]
                try {
                    if (appLink != null) client!!.launchApp(appLink) else client!!.sendKey(keyCode)
                } catch (first: Exception) {
                    // Socket cũ đã chết: kết nối lại 1 lần rồi gửi lại.
                    if (!connectDeviceInternal(id, force = true, silent = true)) throw first
                    val c2 = remoteClients[id]!!
                    if (appLink != null) c2.launchApp(appLink) else c2.sendKey(keyCode)
                }
                val msg = "Đã gửi (chưa xác nhận trên màn hình)"
                db.addLog(dev.name, keyName, msg)
                Triple(dev.name, true, msg)
            } else {
                Triple(dev.name, false, "Thiết bị Cast chỉ phát media")
            }
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            updateDeviceInState(id) { it.copy(state = ConnectionState.ERROR, error = msg) }
            db.addLog(dev.name, keyName, msg)
            Triple(dev.name, false, msg)
        }
    }

    fun performAction(action: String, overrideIds: List<Int>? = null) {
        if (!checkParentalUnlocked()) return
        val ids = overrideIds ?: _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) {
            showToast(Strings.t(_uiState.value.prefs.lang, "Chọn ít nhất một TV / Box", "Select at least one TV / Box"))
            return
        }
        pulseIrLed()
        viewModelScope.launch {
            val results = performActionInternal(action, ids)
            reportResults(results)
            refreshLogs()
        }
    }

    private suspend fun performActionInternal(action: String, ids: List<Int>): List<Triple<String, Boolean, String>> {
        if (action.startsWith("key:")) {
            val key = action.removePrefix("key:")
            return ids.map { sendKeyToDevice(it, key) }
        }
        return ids.map { id ->
            val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return@map Triple("#$id", false, "Không tìm thấy")
            if (dev.mode != DeviceMode.REMOTE) {
                return@map Triple(dev.name, false, "Chỉ hỗ trợ Android TV Remote v2")
            }
            try {
                var client = remoteClients[id]
                if (client == null || !client.currentSnapshot.connected) {
                    val ok = connectDeviceInternal(id, force = true, silent = true)
                    if (!ok) throw IllegalStateException(_uiState.value.devices.firstOrNull { it.id == id }?.error ?: "Lỗi kết nối")
                    client = remoteClients[id]
                }
                when {
                    action == "on" || action == "off" -> {
                        val targetOn = action == "on"
                        val isOn = client!!.currentSnapshot.isOn
                        if (isOn == null) {
                            client.sendKey(26)
                        } else if (isOn != targetOn) {
                            client.sendKey(26)
                        }
                    }
                    action.startsWith("app:") -> {
                        client!!.launchApp(AppLinks.normalize(action.removePrefix("app:")))
                    }
                }
                db.addLog(dev.name, action, "Đã gửi")
                Triple(dev.name, true, "Đã gửi")
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                db.addLog(dev.name, action, msg)
                Triple(dev.name, false, msg)
            }
        }
    }

    fun sendText(text: String) {
        if (!checkParentalUnlocked()) return
        val clean = text.trim()
        val ids = _uiState.value.prefs.selectedIds
        if (clean.isEmpty() || ids.isEmpty()) return
        viewModelScope.launch {
            val out = ids.map { id ->
                val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return@map "#$id: lỗi"
                if (dev.mode != DeviceMode.REMOTE) return@map "✗ ${dev.name}: Chỉ hỗ trợ Remote v2"
                try {
                    val client = remoteClients[id] ?: run {
                        connectDeviceInternal(id, force = true, silent = true)
                        remoteClients[id]
                    } ?: throw IllegalStateException("Chưa kết nối")
                    client.sendText(clean)
                    "✓ ${dev.name}: Đã gửi"
                } catch (e: Exception) {
                    "✗ ${dev.name}: ${e.message}"
                }
            }
            showToast(out.joinToString("\n"))
        }
    }

    fun searchYouTube(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val url = "https://www.youtube.com/results?search_query=" + Uri.encode(q)
        performAction("app:$url")
    }

    fun sendUrlOrCast(url: String) {
        if (!checkParentalUnlocked()) return
        val clean = url.trim()
        if (!Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(clean)) {
            showToast("Link phải bắt đầu bằng http:// hoặc https://")
            return
        }
        val isMedia = Regex("\\.(mp4|m4v|webm|mkv|mp3|m4a|m3u8|jpe?g|png)(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(clean)
        if (isMedia) {
            val mime = guessMimeFromUrl(clean)
            castDirectUrl(clean, mime)
        } else {
            performAction("app:$clean")
        }
    }

    /**
     * Giọng nói: điện thoại nhận diện thành chữ rồi gửi sang TV.
     *  - "tìm / search ..." -> tìm trên YouTube của TV
     *  - "gõ / nhập / type ..." -> gõ chữ vào ô đang chọn trên TV
     *  - lệnh quen thuộc (tăng tiếng, về trang chủ, mở YouTube...) -> phím / app tương ứng
     *  - câu khác -> tìm trên YouTube
     */
    fun handleVoiceTranscript(transcript: String) {
        val text = transcript.trim()
        if (text.isEmpty()) return
        Regex("^(gõ|nhập|type)\\s+(.+)", RegexOption.IGNORE_CASE).find(text)?.let {
            showToast("🎤 Gõ: ${it.groupValues[2]}")
            sendText(it.groupValues[2])
            return
        }
        Regex("^(tìm kiếm|tìm|search|find)\\s+(.+)", RegexOption.IGNORE_CASE).find(text)?.let {
            showToast("🎤 Tìm YouTube: ${it.groupValues[2]}")
            searchYouTube(it.groupValues[2])
            return
        }
        val action = Strings.parseVoiceCommand(text, _uiState.value.shortcuts)
        if (action != null) {
            showToast("🎤 \"$text\" → $action")
            performAction(action)
        } else {
            showToast("🎤 Tìm YouTube: $text")
            searchYouTube(text)
        }
    }

    // ---- Sleep Timer ----
    fun setSleepTimer(minutes: Int) {
        if (!checkParentalUnlocked()) return
        val ids = _uiState.value.prefs.selectedIds.filter { id ->
            _uiState.value.devices.any { it.id == id && it.mode == DeviceMode.REMOTE }
        }
        if (ids.isEmpty()) {
            showToast("Chọn Android TV / Box để hẹn giờ tắt")
            return
        }
        ids.forEach { id ->
            sleepJobs.remove(id)?.cancel()
            sleepDeadlines.remove(id)
            if (minutes > 0) {
                sleepDeadlines[id] = System.currentTimeMillis() + minutes * 60_000L
                sleepJobs[id] = viewModelScope.launch {
                    delay(minutes * 60_000L)
                    performActionInternal("off", listOf(id))
                    sleepDeadlines.remove(id)
                }
            }
        }
        showToast(if (minutes > 0) "😴 Hẹn tắt sau ${minutes}′" else "✓ Đã hủy hẹn tắt")
    }

    // ---- Discovery (progressive + cancellable) ----
    fun scanNetwork(includeExtra: Boolean, rawRangesText: String? = null) {
        if (_uiState.value.isScanning) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    scanPartialDevices = emptyList(),
                    scanStatus = if (includeExtra) "Đang quét LAN + dải bổ sung…" else "Đang quét mạng LAN…"
                )
            }
            try {
                val extraRanges = if (rawRangesText != null) {
                    val parsedList = rawRangesText.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
                    saveExtraRanges(parsedList)
                    parsedList
                } else if (includeExtra) _uiState.value.prefs.extraScanRanges else emptyList()

                if (includeExtra && extraRanges.isEmpty()) {
                    throw IllegalArgumentException("Chọn hoặc nhập ít nhất một dải IP bổ sung")
                }

                val existingMap = _uiState.value.devices.associate { it.ip to it.mode }
                val report = discovery.discover(
                    extraRangesRaw = if (includeExtra) extraRanges else emptyList(),
                    existingDeviceIps = existingMap
                ) { scanned, total, partial ->
                    _uiState.update {
                        it.copy(
                            scanPartialDevices = partial,
                            scanStatus = "Đang quét $scanned/$total IP • tạm tìm thấy ${partial.size} thiết bị…"
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanPartialDevices = emptyList(),
                        lastScanReport = report,
                        scanStatus = "Đã quét ${report.scannedCount} IP trong ${report.networks.joinToString(", ")} • ${report.durationSeconds}s • ${report.aliveCount} hoạt động • ${report.devices.size} nhận dạng"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanStatus = Strings.t(it.prefs.lang, "Đã dừng quét mạng LAN.", "LAN scan stopped.")
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanPartialDevices = emptyList(),
                        scanStatus = "⚠ ${e.message}"
                    )
                }
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update {
            it.copy(
                isScanning = false,
                scanStatus = Strings.t(it.prefs.lang, "Đã dừng quét mạng LAN.", "LAN scan stopped.")
            )
        }
    }

    fun saveExtraRanges(ranges: List<String>) {
        val (valid, errors) = LanUtils.parseExtraRanges(ranges)
        if (errors.isNotEmpty()) {
            showToast("⚠ ${errors.joinToString("; ")}")
            return
        }
        updatePrefs { it.copy(extraScanRanges = valid.map { r -> r.cidrString }) }
    }

    suspend fun identifyIp(ip: String): DiscoveredDevice? {
        return try {
            discovery.identifySingleIp(ip)
        } catch (e: Exception) {
            showToast("⚠ ${e.message}")
            null
        }
    }

    suspend fun testTcpPort(ip: String, port: Int): Pair<String, Int?> {
        if (!LanUtils.isPrivateIpv4(ip)) return "IP ngoài mạng LAN riêng" to null
        return TclLegacyDriver.probePort(ip, port, 2500)
    }

    suspend fun sendTclTestVolumeDown(ip: String, port: Int): Result<String> {
        return try {
            TclLegacyDriver.sendRawKey(ip, port, "VOL_DOWN", retryOnConnectError = true)
            Result.success("Đã gửi lệnh giảm âm lượng (TV không báo xác nhận)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- Shortcuts ----
    fun addShortcut(name: String, appUrl: String) {
        if (name.isBlank() || appUrl.isBlank()) return
        db.addShortcut(name, appUrl)
        _uiState.update { it.copy(shortcuts = db.getShortcuts()) }
        showToast("✓ $name")
    }

    fun deleteShortcut(id: Int) {
        db.deleteShortcut(id)
        _uiState.update { it.copy(shortcuts = db.getShortcuts()) }
    }

    // ---- Schedules ----
    fun addSchedule(time: String, days: String, date: String, actions: List<String>) {
        val ids = _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) {
            showToast("Hãy chọn thiết bị nhận lịch")
            return
        }
        if (actions.isEmpty() || (days.isEmpty() && date.isEmpty())) {
            showToast("Chọn ngày/thứ và ít nhất một thao tác")
            return
        }
        db.addSchedule(time, days, date, actions.joinToString("\n"), ids)
        refreshSchedules()
        showToast("✓ Đã lưu lịch")
    }

    fun deleteSchedule(id: Int) {
        db.deleteSchedule(id)
        refreshSchedules()
    }

    private fun refreshSchedules() {
        _uiState.update { it.copy(schedules = db.getSchedules()) }
        ScheduleAlarmHelper.scheduleNextAlarm(getApplication())
    }

    // ---- Backup & Restore (excludes Keystore keys & PIN hash) ----
    fun exportBackupJson(): String = db.exportBackupJson()

    fun importBackupJson(raw: String) {
        db.importBackupJson(raw).fold(
            onSuccess = { msg ->
                loadInitialData()
                ScheduleAlarmHelper.scheduleNextAlarm(getApplication())
                showToast("✓ $msg")
            },
            onFailure = { e ->
                showToast("✗ ${e.message}")
            }
        )
    }

    // ---- Channels, Scenes, Parental Lock ----
    fun addChannel(name: String, number: String) {
        val num = number.filter { it.isDigit() }.take(4)
        if (name.isBlank() || num.isEmpty()) return
        val next = _uiState.value.channels + FavoriteChannel(UUID.randomUUID().toString(), name.trim().take(30), num)
        db.saveChannels(next)
        _uiState.update { it.copy(channels = next) }
    }

    fun deleteChannel(id: String) {
        val next = _uiState.value.channels.filter { it.id != id }
        db.saveChannels(next)
        _uiState.update { it.copy(channels = next) }
    }

    fun tuneChannel(channel: FavoriteChannel) {
        if (!checkParentalUnlocked()) return
        viewModelScope.launch {
            showToast("📺 ${channel.name} (${channel.number})")
            for (ch in channel.number) {
                performActionInternal("key:KEYCODE_$ch", _uiState.value.prefs.selectedIds)
                delay(300L)
            }
        }
    }

    fun addScene(name: String, appUrl: String, volumeDelta: Int, sleepMinutes: Int) {
        if (name.isBlank()) return
        val next = _uiState.value.scenes + SceneAction(
            id = UUID.randomUUID().toString(),
            name = name.trim().take(30),
            appUrl = appUrl.trim().take(280),
            volumeDelta = volumeDelta.coerceIn(-20, 20),
            sleepMinutes = sleepMinutes.coerceIn(0, 600)
        )
        db.saveScenes(next)
        _uiState.update { it.copy(scenes = next) }
    }

    fun deleteScene(id: String) {
        val next = _uiState.value.scenes.filter { it.id != id }
        db.saveScenes(next)
        _uiState.update { it.copy(scenes = next) }
    }

    fun runScene(scene: SceneAction) {
        if (!checkParentalUnlocked()) return
        val ids = _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) { showToast("Chọn thiết bị trước"); return }
        viewModelScope.launch {
            showToast("🎬 ${scene.name}…")
            performActionInternal("on", ids)
            delay(3500L)
            if (scene.appUrl.isNotBlank()) {
                performActionInternal("app:${scene.appUrl}", ids)
                delay(1500L)
            }
            if (scene.volumeDelta != 0) {
                val key = if (scene.volumeDelta > 0) "key:VOLUME_UP" else "key:VOLUME_DOWN"
                repeat(kotlin.math.abs(scene.volumeDelta)) {
                    performActionInternal(key, ids)
                    delay(200L)
                }
            }
            if (scene.sleepMinutes > 0) setSleepTimer(scene.sleepMinutes)
            showToast("✓ ${scene.name}")
        }
    }

    fun saveParentalLock(pin: String, enabled: Boolean, start: String, end: String, extraMinutes: Int = 0): Boolean {
        val res = db.updateParentalLock(pin, enabled, start, end, extraMinutes)
        return res.fold(
            onSuccess = { st ->
                _uiState.update { it.copy(parentalLock = st) }
                showToast("✓ Đã cập nhật khóa trẻ em")
                true
            },
            onFailure = { e ->
                showToast("✗ ${e.message}")
                false
            }
        )
    }

    // ---- Logs ----
    fun refreshLogs() {
        _uiState.update { it.copy(logs = db.getLogs(100)) }
    }

    // ---- Cast Media Queue ----
    fun addMediaUris(uris: List<Uri>) {
        val context: Context = getApplication()
        val resolver = context.contentResolver
        val items = mutableListOf<CastQueueItem>()
        for (uri in uris) {
            var displayName = "media_${System.currentTimeMillis()}"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) displayName = c.getString(0) ?: displayName
            }
            val mime = resolver.getType(uri) ?: guessMimeFromUrl(displayName)
            val isImage = mime.startsWith("image/")
            items.add(
                CastQueueItem(
                    id = UUID.randomUUID().toString(),
                    name = displayName.take(120),
                    uriString = uri.toString(),
                    mimeType = mime,
                    isImage = isImage
                )
            )
        }
        _uiState.update { it.copy(castQueue = (it.castQueue + items).take(50)) }
        showToast("✓ Đã thêm ${items.size} file vào hàng đợi")
    }

    fun moveCastItem(id: String, up: Boolean) {
        val list = _uiState.value.castQueue.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val target = if (up) idx - 1 else idx + 1
        if (target !in list.indices) return
        val tmp = list[idx]
        list[idx] = list[target]
        list[target] = tmp
        _uiState.update { it.copy(castQueue = list) }
    }

    fun removeCastItem(id: String) {
        _uiState.update { it.copy(castQueue = it.castQueue.filter { q -> q.id != id }) }
    }

    fun clearCastQueue() {
        stopCast()
        mediaServer.clear()
        _uiState.update { it.copy(castQueue = emptyList(), currentCastItemId = null) }
    }

    fun updateSlideSeconds(sec: Int) = updatePrefs { it.copy(imageSlideSeconds = sec.coerceIn(3, 600)) }
    fun toggleRepeatQueue() = updatePrefs { it.copy(repeatQueue = !it.repeatQueue) }

    fun playCastQueue(startId: String? = null) {
        if (!checkParentalUnlocked()) return
        val queue = _uiState.value.castQueue
        if (queue.isEmpty()) { showToast("Danh sách đang trống"); return }
        val ids = _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) { showToast("Chọn ít nhất một thiết bị"); return }
        val startIndex = if (startId != null) queue.indexOfFirst { it.id == startId }.coerceAtLeast(0) else 0
        castQueueJob?.cancel()
        castQueueJob = viewModelScope.launch {
            val port = mediaServer.ensureStarted()
            val phoneIp = LanUtils.getPrimaryLocalIp()
            if (phoneIp == null) {
                _uiState.update { it.copy(castMessage = "⚠ Không tìm thấy IP Wi-Fi/LAN") }
                return@launch
            }
            var idx = startIndex
            while (idx in _uiState.value.castQueue.indices) {
                val item = _uiState.value.castQueue[idx]
                CastForegroundService.start(getApplication(), item.name)
                _uiState.update { it.copy(currentCastItemId = item.id, castMessage = "Đang gửi: ${item.name}") }
                val token = mediaServer.registerUri(Uri.parse(item.uriString), item.mimeType)
                val url = "http://$phoneIp:$port/media/$token"
                val results = ids.map { id ->
                    val d = _uiState.value.devices.firstOrNull { it.id == id } ?: return@map "#$id: lỗi"
                    try {
                        val res = CastMediaClient.castMedia(d.ip, 8009, url, item.mimeType, item.name)
                        "✓ ${d.name}: $res"
                    } catch (e: Exception) {
                        "✗ ${d.name}: ${e.message}"
                    }
                }
                _uiState.update { it.copy(castMessage = results.joinToString(" | ")) }
                if (item.isImage) {
                    delay(_uiState.value.prefs.imageSlideSeconds * 1000L)
                } else {
                    break
                }
                idx++
                if (idx >= _uiState.value.castQueue.size && _uiState.value.prefs.repeatQueue) idx = 0
            }
        }
    }

    fun castDirectUrl(url: String, mime: String) {
        if (!checkParentalUnlocked()) return
        val ids = _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) { showToast("Chọn thiết bị trước"); return }
        viewModelScope.launch {
            val results = ids.map { id ->
                val d = _uiState.value.devices.firstOrNull { it.id == id } ?: return@map "#$id: lỗi"
                try {
                    val res = CastMediaClient.castMedia(d.ip, 8009, url, mime)
                    "✓ ${d.name}: $res"
                } catch (e: Exception) {
                    "✗ ${d.name}: ${e.message}"
                }
            }
            val msg = results.joinToString(" | ")
            _uiState.update { it.copy(castMessage = msg) }
            showToast(msg)
        }
    }

    fun controlCast(action: String) {
        val ids = _uiState.value.prefs.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val results = ids.map { id ->
                val d = _uiState.value.devices.firstOrNull { it.id == id } ?: return@map "#$id: lỗi"
                try {
                    val res = CastMediaClient.control(d.ip, 8009, action)
                    "✓ ${d.name}: $res"
                } catch (e: Exception) {
                    "✗ ${d.name}: ${e.message}"
                }
            }
            _uiState.update { it.copy(castMessage = results.joinToString(" | ")) }
        }
    }

    fun stopCast() {
        castQueueJob?.cancel()
        CastForegroundService.stop(getApplication())
        _uiState.update { it.copy(currentCastItemId = null) }
        controlCast("stop")
    }

    private fun guessMimeFromUrl(nameOrUrl: String): String {
        val clean = nameOrUrl.substringBefore('?').lowercase(Locale.ROOT)
        return when {
            clean.endsWith(".mp4") || clean.endsWith(".m4v") -> "video/mp4"
            clean.endsWith(".webm") -> "video/webm"
            clean.endsWith(".mkv") -> "video/x-matroska"
            clean.endsWith(".m3u8") -> "application/x-mpegurl"
            clean.endsWith(".mp3") -> "audio/mpeg"
            clean.endsWith(".m4a") -> "audio/mp4"
            clean.endsWith(".aac") -> "audio/aac"
            clean.endsWith(".wav") -> "audio/wav"
            clean.endsWith(".flac") -> "audio/flac"
            clean.endsWith(".png") -> "image/png"
            clean.endsWith(".gif") -> "image/gif"
            clean.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    // ---- TCL Diagnostic Lab ----
    fun selectTclLabDevice(id: Int) {
        _uiState.update { it.copy(tclSelectedDeviceId = id) }
        loadTclKeys(id)
    }

    private fun loadTclKeys(deviceId: Int) {
        val results = db.getTclKeyResults(deviceId)
        val rows = DeviceCatalog.TCL_ALL_KEYS.map { key ->
            val mapped = DeviceCatalog.TCL_KEYMAP.entries.filter { it.value == key }.map { it.key }
            val r = results[key]
            TclKeyStatus(key, mapped, r?.first.orEmpty(), r?.second.orEmpty())
        }
        _uiState.update { it.copy(tclKeyStatuses = rows) }
    }

    fun sendTclLabKey(key: String) {
        val id = _uiState.value.tclSelectedDeviceId ?: return
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            try {
                TclLegacyDriver.sendRawKey(dev.ip, dev.port, key, retryOnConnectError = key != "POWER")
                val msg = "COMMAND_UNCONFIRMED: đã gửi TR_KEY_$key"
                db.addLog(dev.name, "TEST TR_KEY_$key", msg)
                _uiState.update { it.copy(tclLabOutput = msg) }
                refreshLogs()
            } catch (e: Exception) {
                val msg = "LỖI: ${e.message}"
                db.addLog(dev.name, "TEST TR_KEY_$key", msg)
                _uiState.update { it.copy(tclLabOutput = msg) }
            }
        }
    }

    fun markTclLabKey(key: String, result: String) {
        val id = _uiState.value.tclSelectedDeviceId ?: return
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return
        db.markTclKey(id, key, result)
        db.addLog(dev.name, "ĐÁNH DẤU TR_KEY_$key", result)
        loadTclKeys(id)
    }

    fun runTclDiagnostics() {
        val id = _uiState.value.tclSelectedDeviceId ?: return
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(tclDiagBusy = true, tclLabOutput = "Đang chẩn đoán 22 cổng + UPnP + DIAL…") }
            val report = TclLegacyDriver.runDiagnostics(dev.ip)
            val openPorts = report.ports.filterValues { it.first == "MỞ" }.keys.toList()
            val summary = buildString {
                appendLine("IP: ${report.ip} (${report.timestamp})")
                appendLine("Cổng mở: ${openPorts.joinToString(", ").ifEmpty { "Không có" }}")
                appendLine("Cast 8009: ${report.castState}")
                if (report.upnp.isNotEmpty()) appendLine("UPnP: ${report.upnp}")
                appendLine("DIAL: ${report.dialUrl.ifEmpty { "không" }}")
                appendLine("YouTube DIAL: ${report.dialYoutubeStatus}")
            }
            val json = JSONObject().apply {
                put("ip", report.ip)
                put("timestamp", report.timestamp)
                put("open_ports", JSONArray(openPorts))
                put("upnp", JSONObject(report.upnp))
                put("dial_url", report.dialUrl)
                put("dial_youtube", report.dialYoutubeStatus)
            }.toString(2)
            db.saveTclDiagnosticJson(id, json)
            db.addLog(dev.name, "CHẨN ĐOÁN", "cổng mở: $openPorts")
            _uiState.update { it.copy(tclDiagBusy = false, tclDiagReport = report, tclLabOutput = summary) }
            refreshLogs()
        }
    }

    fun runTclDial(launch: Boolean) {
        val id = _uiState.value.tclSelectedDeviceId ?: return
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            try {
                val res = TclLegacyDriver.dialAction(dev.ip, launch)
                db.addLog(dev.name, if (launch) "DIAL launch" else "DIAL status", res)
                _uiState.update { it.copy(tclLabOutput = res) }
            } catch (e: Exception) {
                _uiState.update { it.copy(tclLabOutput = "LỖI: ${e.message}") }
            }
        }
    }

    fun buildTclReportText(asJson: Boolean): String {
        val id = _uiState.value.tclSelectedDeviceId ?: return ""
        val dev = _uiState.value.devices.firstOrNull { it.id == id } ?: return ""
        val keys = db.getTclKeyResults(id)
        val diag = db.getLatestTclDiagnosticJson(id)
        val logs = db.getLogs(100).filter { it.device == dev.name }
        if (asJson) {
            return JSONObject().apply {
                put("app", "v2.4.7")
                put("device", JSONObject().apply {
                    put("name", dev.name); put("ip", dev.ip); put("port", dev.port); put("mode", dev.mode.id)
                })
                put("diagnose", diag?.second?.let { JSONObject(it) } ?: JSONObject.NULL)
                put("keys", JSONArray().apply {
                    keys.toSortedMap().forEach { (k, v) ->
                        put(JSONObject().apply { put("key", k); put("result", v.first); put("ts", v.second) })
                    }
                })
            }.toString(2)
        }
        return buildString {
            appendLine("BÁO CÁO KIỂM THỬ TV TCL - HACHIHI Remote v2.4.7")
            appendLine("Thiết bị: ${dev.name} ${dev.ip}:${dev.port}")
            appendLine("\n== KẾT QUẢ TỪNG PHÍM ==")
            keys.toSortedMap().forEach { (k, v) ->
                appendLine("TR_KEY_$k: ${v.first.uppercase()} (${v.second})")
            }
            appendLine("\n== CHẨN ĐOÁN ==")
            appendLine(diag?.second ?: "(chưa chạy)")
            appendLine("\n== NHẬT KÝ ==")
            logs.forEach { appendLine("${it.timeUtc} | ${it.action} | ${it.result}") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        scanJob?.cancel()
        CastForegroundService.stop(getApplication())
        remoteClients.values.forEach { it.disconnect(); it.cancelPairing() }
        mediaServer.stop()
    }
}
