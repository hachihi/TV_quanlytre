package com.hachihi.remote.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hachihi.remote.MainUiState
import com.hachihi.remote.data.CatalogItem
import com.hachihi.remote.data.DeviceCatalog
import com.hachihi.remote.data.DeviceMode
import com.hachihi.remote.data.DiscoveredDevice
import com.hachihi.remote.data.Strings
import com.hachihi.remote.data.TvDevice
import com.hachihi.remote.ui.components.StatusPill
import com.hachihi.remote.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    state: MainUiState,
    onScanNetwork: (Boolean, String?) -> Unit,
    onStopScan: () -> Unit,
    onSaveExtraRanges: (List<String>) -> Unit,
    onAddDiscovered: (DiscoveredDevice) -> Unit,
    onAddAllDiscovered: (List<DiscoveredDevice>) -> Unit,
    onIdentifyIp: suspend (String) -> DiscoveredDevice?,
    onTestTcpPort: suspend (String, Int) -> Pair<String, Int?>,
    onTestTclVolDown: suspend (String, Int) -> Result<String>,
    onSaveDevice: (Int?, String, String, DeviceMode, Int, Boolean) -> Boolean,
    onDeleteDevices: (List<Int>) -> Unit,
    onConnectDevices: (List<Int>) -> Unit,
    onPairDevice: (Int) -> Unit,
    onExportScanCsv: () -> Unit,
    onExportScanJson: () -> Unit,
    onRefreshLogs: () -> Unit,
    onSelectTclDevice: (Int) -> Unit,
    onSendTclKey: (String) -> Unit,
    onMarkTclKey: (String, String) -> Unit,
    onRunTclDiag: () -> Unit,
    onRunTclDial: (Boolean) -> Unit,
    onExportTclReport: (Boolean) -> Unit
) {
    val lang = state.prefs.lang
    val scope = rememberCoroutineScope()

    var filterText by remember { mutableStateOf("") }
    val checkedIds = remember { mutableStateListOf<Int>() }
    var extraRangesText by remember { mutableStateOf(state.prefs.extraScanRanges.joinToString(", ")) }
    var showExtraRanges by remember { mutableStateOf(false) }
    var showOthers by remember { mutableStateOf(false) }
    var showTclLab by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }

    // Form state
    var editId by remember { mutableStateOf<Int?>(null) }
    var selectedCatalogItem by remember { mutableStateOf<CatalogItem>(DeviceCatalog.ITEMS.first()) }
    var formMode by remember { mutableStateOf(DeviceMode.REMOTE) }
    var formName by remember { mutableStateOf("") }
    var formIp by remember { mutableStateOf("") }
    var formPort by remember { mutableStateOf("6466") }
    var formMsg by remember { mutableStateOf("") }
    var catalogExpanded by remember { mutableStateOf(false) }
    var modeExpanded by remember { mutableStateOf(false) }
    var showTclConfirmDialog by remember { mutableStateOf(false) }
    var deleteConfirmIds by remember { mutableStateOf<List<Int>>(emptyList()) }

    if (showTclConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showTclConfirmDialog = false },
            title = { Text(Strings.t(lang, "Xác nhận TV TCL", "Confirm TCL TV")) },
            text = { Text(Strings.t(lang, "TV vừa nhận lệnh GIẢM ÂM LƯỢNG một nấc.\nTV có phản ứng đúng không?", "A VOLUME DOWN test command was sent.\nDid the TV respond?")) },
            confirmButton = {
                Button(onClick = {
                    showTclConfirmDialog = false
                    formMsg = "✓ " + Strings.t(lang, "TV phản hồi đúng. Bấm Lưu.", "TV responded! Tap Save.")
                }) { Text(Strings.t(lang, "Có, phản ứng đúng", "Yes")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTclConfirmDialog = false
                    formMsg = "⚠ " + Strings.t(lang, "TV không phản hồi. Kiểm tra cổng hoặc mẫu TV.", "TV did not respond. Check port/model.")
                }) { Text(Strings.t(lang, "Không", "No")) }
            }
        )
    }

    if (deleteConfirmIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { deleteConfirmIds = emptyList() },
            title = { Text(Strings.t(lang, "Xóa thiết bị", "Delete devices")) },
            text = { Text(Strings.t(lang, "Xóa ${deleteConfirmIds.size} thiết bị đã chọn?", "Delete ${deleteConfirmIds.size} selected devices?")) },
            confirmButton = {
                Button(onClick = {
                    onDeleteDevices(deleteConfirmIds)
                    checkedIds.removeAll(deleteConfirmIds.toSet())
                    deleteConfirmIds = emptyList()
                }) { Text(Strings.t(lang, "Xóa", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmIds = emptyList() }) { Text(Strings.t(lang, "Hủy", "Cancel")) }
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // 1. Saved Devices List
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(Strings.t(lang, "Thiết bị đã lưu", "Saved devices"), style = MaterialTheme.typography.titleMedium)

                OutlinedTextField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    placeholder = { Text(Strings.t(lang, "Lọc theo tên, IP, giao thức…", "Filter by name, IP, protocol…")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val selectedList = state.devices.filter { it.id in checkedIds }
                if (selectedList.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("${selectedList.size}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 4.dp))
                            Button(
                                onClick = { onConnectDevices(selectedList.map { it.id }) },
                                enabled = selectedList.any { it.mode != DeviceMode.CAST }
                            ) { Text(Strings.t(lang, "Kết nối", "Connect")) }
                            OutlinedButton(
                                onClick = { onPairDevice(selectedList.first().id) },
                                enabled = selectedList.size == 1 && selectedList.first().mode == DeviceMode.REMOTE
                            ) { Text("PIN") }
                            IconButton(
                                onClick = {
                                    val d = selectedList.first()
                                    editId = d.id
                                    formName = d.name
                                    formIp = d.ip
                                    formMode = d.mode
                                    formPort = d.port.toString()
                                    selectedCatalogItem = DeviceCatalog.ITEMS.firstOrNull { it.driver == d.mode.id } ?: DeviceCatalog.ITEMS.last()
                                },
                                enabled = selectedList.size == 1
                            ) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                            IconButton(onClick = { deleteConfirmIds = selectedList.map { it.id } }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }

                val filtered = state.devices.filter {
                    val q = filterText.trim().lowercase()
                    q.isEmpty() || "${it.name} ${it.ip} ${Strings.modeLabel(it.mode)}".lowercase().contains(q)
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = if (state.devices.isEmpty()) {
                            Strings.t(lang, "Chưa có thiết bị. Hãy bấm Quét LAN bên dưới hoặc thêm thủ công.", "No devices yet. Scan your LAN below or add manually.")
                        } else Strings.t(lang, "Không có thiết bị khớp bộ lọc", "No matching devices"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filtered.forEach { d ->
                        val isChecked = d.id in checkedIds
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { c -> if (c) checkedIds.add(d.id) else checkedIds.remove(d.id) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${d.ip}:${d.port} • ${Strings.modeLabel(d.mode)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (d.error.isNotEmpty() && d.state != com.hachihi.remote.data.ConnectionState.CONNECTED) {
                                        Text(d.error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2)
                                    }
                                }
                                StatusPill(d.state, lang, if (d.pairSecondsLeft > 0) " (${d.pairSecondsLeft}s)" else "")
                            }
                        }
                    }
                }
            }
        }

        // 2. LAN Auto-Discovery Scanner
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(Strings.t(lang, "Quét tìm TV / Box trong LAN", "Scan LAN for TVs / Boxes"), style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (state.isScanning) {
                        Button(
                            onClick = onStopScan,
                            modifier = Modifier.weight(1f).testTag("stop_scan_button")
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text(Strings.t(lang, "Dừng quét", "Stop scan"))
                        }
                    } else {
                        Button(
                            onClick = { onScanNetwork(false, null) },
                            modifier = Modifier.weight(1f).testTag("scan_lan_button")
                        ) {
                            Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(Strings.t(lang, "Quét LAN hiện tại", "Scan LAN"))
                        }
                    }
                    OutlinedButton(onClick = { showExtraRanges = !showExtraRanges }) {
                        Text(Strings.t(lang, "Dải IP", "Ranges"))
                    }
                }

                AnimatedVisibility(visible = showExtraRanges) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = Strings.t(lang, "LAN tự nhận: ", "Detected LAN: ") + state.localNetworks.joinToString(", ").ifEmpty { "—" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.suggestedRanges.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.suggestedRanges.forEach { preset ->
                                    OutlinedButton(onClick = {
                                        val cur = extraRangesText.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
                                        if (preset !in cur) extraRangesText = (cur + preset).joinToString(", ")
                                    }) { Text("+ $preset", style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = extraRangesText,
                            onValueChange = { extraRangesText = it },
                            label = { Text(Strings.t(lang, "Dải IP bổ sung (CIDR)", "Extra CIDR ranges")) },
                            placeholder = { Text("192.168.1.0/24, 192.168.0.0/24") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onScanNetwork(true, extraRangesText) },
                                enabled = !state.isScanning
                            ) { Text(Strings.t(lang, "Quét LAN + dải bổ sung", "Scan wide")) }
                            OutlinedButton(onClick = {
                                val list = extraRangesText.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
                                onSaveExtraRanges(list)
                            }) { Text(Strings.t(lang, "Lưu dải IP", "Save")) }
                        }
                    }
                }

                if (state.scanStatus.isNotEmpty()) {
                    Text(state.scanStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Progressive live hits while scan is still running
                if (state.isScanning && state.scanPartialDevices.isNotEmpty()) {
                    Text(
                        text = Strings.t(lang, "Thiết bị phát hiện sớm (${state.scanPartialDevices.size}):", "Found so far (${state.scanPartialDevices.size}):"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    state.scanPartialDevices.forEach { d ->
                        DiscoveredDeviceCard(
                            lang = lang,
                            device = d,
                            onAddAndConnect = { onAddDiscovered(d) },
                            onPrefill = {
                                editId = null
                                formIp = d.ip
                                formName = d.name
                                d.suggestion?.item?.let { item ->
                                    selectedCatalogItem = item
                                    if (item.driver != null && item.driver != "custom") {
                                        formMode = DeviceMode.fromId(item.driver)
                                    }
                                    formPort = item.defaultPort.toString()
                                }
                            }
                        )
                    }
                }

                val report = state.lastScanReport
                if (report != null) {
                    val high = report.devices.count { it.confidenceLevel == "high" }
                    val med = report.devices.count { it.confidenceLevel == "medium" }
                    val low = report.devices.count { it.confidenceLevel == "low" }
                    Text(
                        text = Strings.t(lang, "Cao: $high • Vừa: $med • Thấp: $low • Thiết bị khác: ${report.reportOthers.size}", "High: $high • Med: $med • Low: $low • Others: ${report.reportOthers.size}"),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onExportScanCsv) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(onClick = onExportScanJson) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON")
                        }
                    }

                    val newFound = report.devices.filter { !it.added }
                    val usable = newFound.filter { it.mode != null }
                    if (usable.size >= 2) {
                        Button(onClick = { onAddAllDiscovered(usable) }, modifier = Modifier.fillMaxWidth()) {
                            Text(Strings.t(lang, "Thêm tất cả thiết bị dùng được (${usable.size})", "Add all usable (${usable.size})"))
                        }
                    }
                    newFound.forEach { d ->
                        DiscoveredDeviceCard(
                            lang = lang,
                            device = d,
                            onAddAndConnect = { onAddDiscovered(d) },
                            onPrefill = {
                                editId = null
                                formIp = d.ip
                                formName = d.name
                                d.suggestion?.item?.let { item ->
                                    selectedCatalogItem = item
                                    if (item.driver != null && item.driver != "custom") {
                                        formMode = DeviceMode.fromId(item.driver)
                                    }
                                    formPort = item.defaultPort.toString()
                                }
                            }
                        )
                    }

                    if (report.others.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { showOthers = !showOthers }.padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = Strings.t(lang, "Thiết bị khác (${report.others.size})", "Other devices (${report.others.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(if (showOthers) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                        }
                        AnimatedVisibility(visible = showOthers) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                report.others.take(60).forEach { o ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = listOf(o.ip, o.name, o.mac).filter { it.isNotEmpty() }.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = {
                                            editId = null
                                            formIp = o.ip
                                            formName = o.name
                                        }) { Text(Strings.t(lang, "Nhận dạng", "Identify")) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Add / Edit Device Form
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
                Text(
                    text = if (editId != null) Strings.t(lang, "Sửa thiết bị", "Edit device") else Strings.t(lang, "Thêm thiết bị", "Add device"),
                    style = MaterialTheme.typography.titleMedium
                )

                // Brand/Model Catalog dropdown
                ExposedDropdownMenuBox(
                    expanded = catalogExpanded,
                    onExpandedChange = { catalogExpanded = it }
                ) {
                    OutlinedTextField(
                        value = "${selectedCatalogItem.brand} — ${selectedCatalogItem.model}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(Strings.t(lang, "Hãng / Mẫu TV", "Brand / Model")) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catalogExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = catalogExpanded, onDismissRequest = { catalogExpanded = false }) {
                        DeviceCatalog.ITEMS.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.brand} — ${item.model} (${item.status})") },
                                onClick = {
                                    selectedCatalogItem = item
                                    if (item.driver != null && item.driver != "custom") {
                                        formMode = DeviceMode.fromId(item.driver)
                                    }
                                    formPort = item.defaultPort.toString()
                                    catalogExpanded = false
                                }
                            )
                        }
                    }
                }

                // Driver dropdown
                ExposedDropdownMenuBox(
                    expanded = modeExpanded,
                    onExpandedChange = { modeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = DeviceCatalog.DRIVERS[formMode.id] ?: formMode.displayLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(Strings.t(lang, "Giao thức điều khiển", "Control driver")) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = modeExpanded, onDismissRequest = { modeExpanded = false }) {
                        DeviceMode.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(DeviceCatalog.DRIVERS[m.id] ?: m.displayLabel) },
                                onClick = {
                                    formMode = m
                                    formPort = m.defaultPort.toString()
                                    modeExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "${selectedCatalogItem.status} • ${selectedCatalogItem.authMethod} • ${selectedCatalogItem.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = formName,
                    onValueChange = { formName = it },
                    label = { Text(Strings.t(lang, "Tên thiết bị", "Device name")) },
                    placeholder = { Text(Strings.t(lang, "Phòng khách", "Living room")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("device_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = formIp,
                        onValueChange = { formIp = it },
                        label = { Text("IP (LAN)") },
                        placeholder = { Text("192.168.1.100") },
                        singleLine = true,
                        modifier = Modifier.weight(2f).testTag("device_ip_input")
                    )
                    OutlinedTextField(
                        value = formPort,
                        onValueChange = { if (it.all(Char::isDigit)) formPort = it },
                        label = { Text(Strings.t(lang, "Cổng", "Port")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val ip = formIp.trim()
                            if (ip.isEmpty()) return@OutlinedButton
                            formMsg = Strings.t(lang, "Đang nhận dạng…", "Identifying…")
                            scope.launch {
                                val d = onIdentifyIp(ip)
                                if (d == null) {
                                    formMsg = Strings.t(lang, "Không thấy cổng điều khiển mở", "No open control port found")
                                } else {
                                    if (formName.isBlank()) formName = d.name
                                    d.suggestion?.let { s ->
                                        selectedCatalogItem = s.item
                                        if (s.item.driver != null && s.item.driver != "custom") {
                                            formMode = DeviceMode.fromId(s.item.driver)
                                            formPort = s.item.defaultPort.toString()
                                        }
                                        formMsg = "✓ ${s.item.brand} – ${s.item.model} (${s.confidence}) • ${d.ports.joinToString(", ")}"
                                    } ?: run {
                                        formMsg = "${d.name} • ${d.ports.joinToString(", ")}"
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(Strings.t(lang, "Nhận dạng", "Identify"), maxLines = 1) }

                    OutlinedButton(
                        onClick = {
                            val ip = formIp.trim()
                            val port = formPort.toIntOrNull() ?: formMode.defaultPort
                            formMsg = Strings.t(lang, "Đang kiểm tra cổng…", "Probing port…")
                            scope.launch {
                                val (st, ms) = onTestTcpPort(ip, port)
                                if (st != "MỞ") {
                                    formMsg = "✗ Cổng $port: $st"
                                } else if (formMode == DeviceMode.TCL) {
                                    onTestTclVolDown(ip, port).onSuccess {
                                        showTclConfirmDialog = true
                                    }.onFailure { formMsg = "✗ ${it.message}" }
                                } else {
                                    formMsg = "✓ Cổng $port đang mở (${ms ?: 0} ms)"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(Strings.t(lang, "Thử cổng", "Test"), maxLines = 1) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val port = formPort.toIntOrNull() ?: formMode.defaultPort
                            val ok = onSaveDevice(editId, formName, formIp, formMode, port, editId == null)
                            if (ok) {
                                editId = null
                                formName = ""
                                formIp = ""
                                formMsg = "✓ " + Strings.t(lang, "Đã lưu", "Saved")
                            }
                        },
                        enabled = selectedCatalogItem.driver != null,
                        modifier = Modifier.weight(1f).testTag("save_device_button")
                    ) { Text(Strings.t(lang, "Lưu", "Save")) }
                    if (editId != null) {
                        OutlinedButton(onClick = {
                            editId = null; formName = ""; formIp = ""; formMsg = ""
                        }) { Text(Strings.t(lang, "Hủy sửa", "Cancel")) }
                    }
                }

                if (formMsg.isNotEmpty()) {
                    Text(formMsg, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // 4. TCL Diagnostic Lab
        val tclDevices = state.devices.filter { it.mode == DeviceMode.TCL }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { showTclLab = !showTclLab }
                ) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(Strings.t(lang, "Kiểm thử TV TCL & xuất log", "TCL Diagnostic Lab"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(if (showTclLab) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                }
                AnimatedVisibility(visible = showTclLab) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        if (tclDevices.isEmpty()) {
                            Text(Strings.t(lang, "Chưa có TV TCL nào.", "No TCL TV added yet."), style = MaterialTheme.typography.bodySmall)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                tclDevices.forEach { d ->
                                    val sel = state.tclSelectedDeviceId == d.id
                                    OutlinedButton(onClick = { onSelectTclDevice(d.id) }) {
                                        Text((if (sel) "● " else "") + d.name, maxLines = 1)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = onRunTclDiag, enabled = !state.tclDiagBusy) {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(Strings.t(lang, "Chẩn đoán", "Diagnose"))
                                }
                                OutlinedButton(onClick = { onRunTclDial(false) }) { Text("DIAL?") }
                                OutlinedButton(onClick = { onRunTclDial(true) }) { Text("DIAL YT") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { onExportTclReport(false) }) { Text("TXT") }
                                OutlinedButton(onClick = { onExportTclReport(true) }) { Text("JSON") }
                            }
                            if (state.tclLabOutput.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.tclLabOutput,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                            state.tclKeyStatuses.forEach { row ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = row.key + (if (row.mappedNames.isNotEmpty()) " ★" else ""),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = when (row.result) { "ok" -> "✓"; "fail" -> "✗"; "unsure" -> "?"; else -> "·" },
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    TextButton(onClick = { onSendTclKey(row.key) }) { Text(Strings.t(lang, "Gửi", "Send")) }
                                    IconButton(onClick = { onMarkTclKey(row.key, "ok") }) {
                                        Icon(Icons.Rounded.Check, contentDescription = "OK", modifier = Modifier.size(18.dp), tint = Color(0xFF15803D))
                                    }
                                    IconButton(onClick = { onMarkTclKey(row.key, "fail") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Fail", modifier = Modifier.size(18.dp), tint = Color(0xFFB91C1C))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Activity Logs (UTC)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        showLogs = !showLogs
                        if (showLogs) onRefreshLogs()
                    }
                ) {
                    Text(Strings.t(lang, "Nhật ký thao tác (UTC)", "Activity logs (UTC)"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(if (showLogs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                }
                AnimatedVisibility(visible = showLogs) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = onRefreshLogs) { Text(Strings.t(lang, "Tải lại nhật ký", "Refresh logs")) }
                        state.logs.take(40).forEach { log ->
                            Text(
                                text = "${log.timeUtc} | ${log.device} | ${log.action} | ${log.result}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveredDeviceCard(
    lang: com.hachihi.remote.data.AppLang,
    device: DiscoveredDevice,
    onAddAndConnect: () -> Unit,
    onPrefill: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
            Text(device.name, style = MaterialTheme.typography.titleSmall)
            Text(
                text = listOf(device.ip, device.brand.ifEmpty { device.brandHint }, device.model)
                    .filter { it.isNotEmpty() }.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono)
            )
            Text(
                text = Strings.t(lang, "Tin cậy: ${device.confidenceLevel} (${device.confidenceScore}/10) • Cổng: ${device.ports.joinToString(", ").ifEmpty { "—" }}", "Confidence: ${device.confidenceLevel} (${device.confidenceScore}/10) • Ports: ${device.ports.joinToString(", ").ifEmpty { "—" }}"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (device.sources.isNotEmpty()) {
                Text(
                    text = device.sources.joinToString(" · ") + (if (device.mac.isNotEmpty()) " · MAC ${device.mac}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (device.mode != null) {
                    Button(onClick = onAddAndConnect) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(Strings.t(lang, "Thêm & kết nối", "Add & connect"))
                    }
                }
                OutlinedButton(onClick = onPrefill) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(Strings.t(lang, "Chỉnh trước", "Edit first"))
                }
            }
        }
    }
}
