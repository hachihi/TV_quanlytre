package com.hachihi.remote.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.hachihi.remote.data.DeviceCatalog
import com.hachihi.remote.data.DeviceMode
import com.hachihi.remote.data.DiscoveredDevice
import com.hachihi.remote.data.LanUtils
import com.hachihi.remote.data.ScanBatchSummary
import com.hachihi.remote.data.ScanReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

/**
 * Multi-channel LAN TV discovery engine ported faithfully from discovery.py v2.4.7:
 * mDNS (6 service types via NsdManager), SSDP multicast & unicast (7 targets),
 * TCP 16-port sweep, HTTP fingerprints (Cast/Samsung/Roku/Sony), UPnP XML description,
 * MAC normalization, non-TV classification, and confidence scoring (0..10).
 */
class LanDiscoveryEngine(private val context: Context) {

    companion object {
        val CORE_PORTS = listOf(6466, 6467, 8008, 8009, 4123, 8001, 8002, 3000, 3001, 8060)
        val ALL_PORTS = CORE_PORTS + listOf(5555, 7000, 7100, 36669, 52323, 55000)

        val MDNS_TYPES = linkedMapOf(
            "_androidtvremote2._tcp." to "Android TV Remote v2",
            "_googlecast._tcp." to "Google Cast",
            "_airplay._tcp." to "AirPlay",
            "_raop._tcp." to "RAOP",
            "_companion-link._tcp." to "Apple Companion",
            "_adb-tls-connect._tcp." to "ADB TLS"
        )

        const val DIAL_ST = "urn:dial-multiscreen-org:service:dial:1"
        val SSDP_BRANDS = mapOf(
            "roku:ecp" to "Roku",
            "urn:samsung.com:device:remotecontrolreceiver:1" to "Samsung",
            "urn:samsung.com:service:maintvagent2:1" to "Samsung",
            "urn:lge-com:service:webos-second-screen:1" to "LG"
        )
        val SSDP_TARGETS = listOf(
            "ssdp:all", DIAL_ST,
            "urn:schemas-upnp-org:device:MediaRenderer:1",
            "roku:ecp",
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "urn:samsung.com:service:MainTVAgent2:1",
            "urn:lge-com:service:webos-second-screen:1"
        )
    }

    private data class MdnsHit(
        var name: String = "",
        val services: MutableSet<String> = Collections.synchronizedSet(mutableSetOf()),
        var modelName: String = "",
        var manufacturer: String = "",
        var hostname: String = ""
    )

    private data class SsdpHit(
        val locations: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet()),
        val types: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    )

    private data class HttpFingerprint(
        val protocol: String,
        val brand: String = "",
        val model: String = "",
        val name: String = "",
        val displaySupported: Boolean? = null,
        val reportedMac: String = ""
    )

    suspend fun discover(
        extraRangesRaw: List<String>,
        existingDeviceIps: Map<String, DeviceMode>,
        onProgress: ((scannedSoFar: Int, totalHosts: Int, partialDevices: List<DiscoveredDevice>) -> Unit)? = null
    ): ScanReport = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val localInfo = LanUtils.detectLocalNetworks()
        val (extraRanges, rangeErrors) = LanUtils.parseExtraRanges(extraRangesRaw)
        if (rangeErrors.isNotEmpty()) {
            throw IllegalArgumentException(rangeErrors.joinToString("; "))
        }
        val (batches, planWarnings) = LanUtils.planScan(localInfo, extraRanges)
        val warnings = planWarnings.toMutableList()
        if (localInfo.ranges.isEmpty()) {
            warnings.add("Không tìm thấy card mạng LAN (IPv4 riêng)")
        }

        val localHosts = batches.filter { it.scope == "local" }.flatMap { it.hosts }
        val extraHosts = batches.filter { it.scope == "extra" }.flatMap { it.hosts }
        val totalHosts = (localHosts.size + extraHosts.size).coerceAtLeast(1)
        val scannedCounter = java.util.concurrent.atomic.AtomicInteger(0)
        val localSet = localHosts.toSet()

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("hachihi_discovery_lock")?.apply {
            setReferenceCounted(false)
            try { acquire() } catch (_: Exception) {}
        }

        val mdnsHits = ConcurrentHashMap<String, MdnsHit>()
        val ssdpHits = ConcurrentHashMap<String, SsdpHit>()
        val openPorts = ConcurrentHashMap<String, List<Int>>()

        fun emitPartial() {
            if (onProgress == null) return
            val ips = (openPorts.keys + mdnsHits.keys + ssdpHits.keys)
                .distinct()
                .sortedBy { LanUtils.ipToLong(it) }
            val partial = ips.map { ip ->
                val ports = openPorts[ip].orEmpty()
                val md = mdnsHits[ip]
                val sd = ssdpHits[ip]
                val sug = DeviceCatalog.suggest(ports, emptyMap(), md?.name.orEmpty())
                val mode = when {
                    6466 in ports || 6467 in ports || md?.services?.contains("Android TV Remote v2") == true -> DeviceMode.REMOTE
                    4123 in ports -> DeviceMode.TCL
                    8009 in ports || md?.services?.contains("Google Cast") == true -> DeviceMode.CAST
                    else -> null
                }
                DiscoveredDevice(
                    ip = ip,
                    name = md?.name.orEmpty().ifBlank { sug?.item?.let { "${it.brand} ${it.model}" }.orEmpty() },
                    ports = ports,
                    mode = mode,
                    suggestion = sug,
                    sources = buildList {
                        if (md != null) add("mDNS")
                        if (sd != null) add("SSDP")
                        if (ports.isNotEmpty()) add("TCP")
                    },
                    confidenceLevel = if (mode != null) "medium" else "low",
                    confidenceScore = if (mode != null) 6 else 2,
                    added = existingDeviceIps.containsKey(ip)
                )
            }
            onProgress(scannedCounter.get(), totalHosts, partial)
        }

        try {
            coroutineScope {
                val mdnsJob = if (localHosts.isNotEmpty()) async { runMdns(localSet, mdnsHits) } else null
                val ssdpJob = if (localHosts.isNotEmpty()) async { runSsdpMulticast(localSet, ssdpHits) } else null
                val routedJob = if (extraHosts.isNotEmpty()) async { runSsdpRouted(extraHosts, ssdpHits) } else null

                val tcpSem = Semaphore(96)
                val localSweepJob = async {
                    localHosts.chunked(32).forEach { chunk ->
                        chunk.map { ip ->
                            async {
                                val found = scanHostPorts(ip, tcpSem, timeoutMs = 450)
                                if (found.isNotEmpty()) openPorts[ip] = found
                                scannedCounter.incrementAndGet()
                            }
                        }.awaitAll()
                        emitPartial()
                    }
                }
                val extraSweepJob = async {
                    extraHosts.chunked(32).forEach { chunk ->
                        chunk.map { ip ->
                            async {
                                val found = scanHostPorts(ip, tcpSem, timeoutMs = 600)
                                if (found.isNotEmpty()) openPorts[ip] = found
                                scannedCounter.incrementAndGet()
                            }
                        }.awaitAll()
                        emitPartial()
                    }
                }

                localSweepJob.await()
                extraSweepJob.await()
                mdnsJob?.await()
                ssdpJob?.await()
                routedJob?.await()
                emitPartial()

                // Re-probe mDNS/SSDP candidates that didn't answer quick sweep
                val retryCandidates = (mdnsHits.keys + ssdpHits.keys)
                    .filter { !openPorts.containsKey(it) }
                retryCandidates.map { ip ->
                    async {
                        val found = scanHostPorts(ip, tcpSem, timeoutMs = 1200)
                        if (found.isNotEmpty()) openPorts[ip] = found
                    }
                }.awaitAll()
            }
        } finally {
            try { if (multicastLock?.isHeld == true) multicastLock.release() } catch (_: Exception) {}
        }

        val candidates = (openPorts.keys + mdnsHits.keys + ssdpHits.keys)
            .distinct()
            .sortedBy { LanUtils.ipToLong(it) }

        val infoSem = Semaphore(12)
        val details = coroutineScope {
            candidates.map { ip ->
                async {
                    infoSem.withPermit {
                        val ports = openPorts[ip].orEmpty()
                        val upnp = readUpnpInfo(ip, ssdpHits[ip])
                        val fps = readHttpFingerprints(ip, ports)
                        Triple(ip, upnp, fps)
                    }
                }
            }.awaitAll()
        }.associateBy({ it.first }, { it.second to it.third })

        val batchByIp = batches.flatMap { b -> b.hosts.map { it to b } }.toMap()
        val devices = mutableListOf<DiscoveredDevice>()
        val others = mutableListOf<DiscoveredDevice>()

        for (ip in candidates) {
            val ports = openPorts[ip].orEmpty()
            val md = mdnsHits[ip]
            val sd = ssdpHits[ip]
            val (upnp, fps) = details[ip] ?: (emptyMap<String, String>() to emptyList())
            val batch = batchByIp[ip]
            val isMediaOrTv = ports.isNotEmpty() || md != null || hasMediaHint(upnp) || hasTvMetadataHint(upnp)
            if (isMediaOrTv) {
                val dev = buildDiscoveredDevice(
                    ip = ip,
                    ports = ports,
                    upnp = upnp,
                    md = md,
                    hadSsdp = sd != null,
                    fps = fps,
                    network = batch?.network.orEmpty(),
                    scope = batch?.scope ?: "local",
                    existingMode = existingDeviceIps[ip]
                )
                devices.add(dev)
            } else {
                others.add(
                    DiscoveredDevice(
                        ip = ip,
                        name = upnp["friendlyName"].orEmpty(),
                        brand = upnp["manufacturer"].orEmpty(),
                        model = upnp["modelName"].orEmpty(),
                        deviceKind = if (isNonTvMetadata(upnp)) "non_tv" else "unidentified",
                        sources = if (sd != null || upnp.isNotEmpty()) listOf("SSDP/UPnP") else emptyList(),
                        network = batch?.network.orEmpty(),
                        scope = batch?.scope ?: "local"
                    )
                )
            }
        }

        // Sort: TV/box candidates before media/non-tv, higher confidence first, driver available first, IP asc
        devices.sortWith(
            compareBy<DiscoveredDevice>(
                { it.deviceKind == "media" || it.deviceKind == "non_tv" },
                { -it.confidenceScore },
                { it.mode == null },
                { LanUtils.ipToLong(it.ip) }
            )
        )

        val detectedIps = devices.map { it.ip }.toSet()
        val summaries = batches.map { b ->
            ScanBatchSummary(
                network = b.network,
                scope = b.scope,
                scanned = b.hosts.size,
                detected = b.hosts.count { it in detectedIps }
            )
        }

        val elapsed = ((System.currentTimeMillis() - t0) / 100.0).toInt() / 10.0
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val filteredOthers = others.filter { it.ip !in existingDeviceIps }

        ScanReport(
            generatedAtIso = isoFormat.format(Date()),
            networks = batches.map { it.network },
            scannedCount = localHosts.size + extraHosts.size,
            durationSeconds = elapsed,
            aliveCount = (detectedIps + others.map { it.ip }).size,
            warnings = warnings,
            summary = summaries,
            devices = devices,
            others = filteredOthers,
            reportOthers = others
        )
    }

    suspend fun identifySingleIp(ip: String): DiscoveredDevice? = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        require(LanUtils.isPrivateIpv4(cleanIp)) { "Địa chỉ IP không hợp lệ (cần IP mạng nội bộ)" }
        val sem = Semaphore(16)
        var ports = scanHostPorts(cleanIp, sem, timeoutMs = 1500)
        if (ports.isEmpty()) ports = scanHostPorts(cleanIp, sem, timeoutMs = 2000)
        val ssdpMap = ConcurrentHashMap<String, SsdpHit>()
        runSsdpRouted(listOf(cleanIp), ssdpMap)
        val upnp = readUpnpInfo(cleanIp, ssdpMap[cleanIp])
        val fps = readHttpFingerprints(cleanIp, ports)
        if (ports.isEmpty() && !hasMediaHint(upnp) && !hasTvMetadataHint(upnp)) return@withContext null
        buildDiscoveredDevice(
            ip = cleanIp,
            ports = ports,
            upnp = upnp,
            md = null,
            hadSsdp = ssdpMap.containsKey(cleanIp),
            fps = fps,
            network = "",
            scope = "local",
            existingMode = null
        )
    }

    private suspend fun scanHostPorts(ip: String, sem: Semaphore, timeoutMs: Int): List<Int> = coroutineScope {
        ALL_PORTS.map { port ->
            async {
                sem.withPermit {
                    try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(ip, port), timeoutMs)
                            port
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }.awaitAll().filterNotNull().sorted()
    }

    private suspend fun runMdns(scope: Set<String>, out: ConcurrentHashMap<String, MdnsHit>) {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        for ((type, label) in MDNS_TYPES) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                override fun onDiscoveryStarted(serviceType: String?) {}
                override fun onDiscoveryStopped(serviceType: String?) {}
                override fun onServiceLost(serviceInfo: NsdServiceInfo?) {}
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    try {
                        @Suppress("DEPRECATION")
                        nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo?, err: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val host = resolved.host ?: return
                                if (host !is Inet4Address) return
                                val ip = host.hostAddress ?: return
                                if (ip !in scope || !LanUtils.isPrivateIpv4(ip)) return
                                val attrs = resolved.attributes
                                fun attr(key: String) = attrs?.get(key)?.toString(Charsets.UTF_8)?.trim()?.take(100).orEmpty()
                                val hit = out.getOrPut(ip) { MdnsHit() }
                                hit.services.add(label)
                                val fn = if (label == "Google Cast") attr("fn") else ""
                                val name = fn.ifEmpty { resolved.serviceName.orEmpty().take(100) }
                                if (name.isNotEmpty() && (label == "Google Cast" || hit.name.isEmpty())) hit.name = name
                                if (label == "Google Cast" && attr("md").isNotEmpty()) hit.modelName = attr("md")
                                if (label in setOf("AirPlay", "RAOP", "Apple Companion")) {
                                    if (hit.modelName.isEmpty() && attr("model").isNotEmpty()) hit.modelName = attr("model")
                                    if (hit.manufacturer.isEmpty() && attr("manufacturer").isNotEmpty()) hit.manufacturer = attr("manufacturer")
                                }
                                hit.hostname = host.hostName?.take(150).orEmpty()
                            }
                        })
                    } catch (_: Exception) {}
                }
            }
            try {
                nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
                listeners.add(listener)
            } catch (_: Exception) {}
        }
        delay(3500)
        for (l in listeners) {
            try { nsd.stopServiceDiscovery(l) } catch (_: Exception) {}
        }
    }

    private fun runSsdpMulticast(scope: Set<String>, out: ConcurrentHashMap<String, SsdpHit>) {
        try {
            DatagramSocket().use { socket ->
                val dest = InetAddress.getByName("239.255.255.250")
                for (st in SSDP_TARGETS) {
                    val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: $st\r\n\r\n"
                    val data = msg.toByteArray(Charsets.ISO_8859_1)
                    try { socket.send(DatagramPacket(data, data.size, dest, 1900)) } catch (_: Exception) {}
                }
                receiveSsdp(socket, scope, System.currentTimeMillis() + 2600, out)
            }
        } catch (_: Exception) {}
    }

    private fun runSsdpRouted(hosts: List<String>, out: ConcurrentHashMap<String, SsdpHit>) {
        hosts.distinct().filter { LanUtils.isPrivateIpv4(it) }.take(LanUtils.MAX_SCAN_HOSTS).chunked(64).forEach { batch ->
            try {
                DatagramSocket().use { socket ->
                    val batchSet = batch.toSet()
                    val sts = listOf(
                        "upnp:rootdevice", DIAL_ST, "roku:ecp",
                        "urn:samsung.com:device:RemoteControlReceiver:1",
                        "urn:lge-com:service:webos-second-screen:1"
                    )
                    for (ip in batch) {
                        val addr = InetAddress.getByName(ip)
                        for (st in sts) {
                            val msg = "M-SEARCH * HTTP/1.1\r\nHOST: $ip:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: $st\r\n\r\n"
                            val data = msg.toByteArray(Charsets.ISO_8859_1)
                            try { socket.send(DatagramPacket(data, data.size, addr, 1900)) } catch (_: Exception) {}
                        }
                    }
                    receiveSsdp(socket, batchSet, System.currentTimeMillis() + 1800, out)
                }
            } catch (_: Exception) {}
        }
    }

    private fun receiveSsdp(socket: DatagramSocket, scope: Set<String>, deadline: Long, out: ConcurrentHashMap<String, SsdpHit>) {
        val buf = ByteArray(8192)
        while (true) {
            val rem = (deadline - System.currentTimeMillis()).toInt()
            if (rem <= 0) break
            try {
                socket.soTimeout = rem
                val pkt = DatagramPacket(buf, buf.size)
                socket.receive(pkt)
                val ip = pkt.address.hostAddress ?: continue
                if (ip !in scope || !LanUtils.isPrivateIpv4(ip)) continue
                val text = String(pkt.data, 0, pkt.length, Charsets.ISO_8859_1)
                val lines = text.lines()
                if (lines.isEmpty() || !Regex("^HTTP/1\\.[01] 200(?: |$)", RegexOption.IGNORE_CASE).containsMatchIn(lines[0])) continue
                val headers = mutableMapOf<String, String>()
                for (l in lines.drop(1)) {
                    val idx = l.indexOf(':')
                    if (idx > 0) headers[l.substring(0, idx).trim().lowercase(Locale.ROOT)] = l.substring(idx + 1).trim()
                }
                val hit = out.getOrPut(ip) { SsdpHit() }
                val st = headers["st"].orEmpty().lowercase(Locale.ROOT)
                if (st == DIAL_ST || st in SSDP_BRANDS || st == "urn:schemas-upnp-org:device:mediarenderer:1") {
                    hit.types.add(st)
                }
                val loc = headers["location"].orEmpty()
                if (loc.length <= 2048 && isSafeLocation(loc, ip) && hit.locations.size < 2) {
                    hit.locations.add(loc)
                }
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun isSafeLocation(urlStr: String, ip: String): Boolean {
        return try {
            val u = URL(urlStr)
            LanUtils.isPrivateIpv4(ip) && u.protocol in setOf("http", "https") && u.host == ip && u.userInfo == null
        } catch (_: Exception) { false }
    }

    private fun readSameHostGet(urlStr: String, ip: String): String {
        if (!isSafeLocation(urlStr, ip)) return ""
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1800
                readTimeout = 1800
                instanceFollowRedirects = false
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode !in 200..299) return ""
                val bytes = conn.inputStream.use { it.readBytesLimit(65_536) }
                bytes.toString(Charsets.UTF_8)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) { "" }
    }

    private fun java.io.InputStream.readBytesLimit(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (total <= max) {
            val n = read(buf)
            if (n <= 0) break
            total += n
            if (total > max) return ByteArray(0)
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun parseUpnpXml(raw: String): Map<String, String> {
        if (raw.isBlank() || raw.contains("<!doctype", true) || raw.contains("<!entity", true)) return emptyMap()
        val wanted = setOf("friendlyName", "manufacturer", "modelName", "modelNumber", "deviceType")
        val out = mutableMapOf<String, String>()
        try {
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(StringReader(raw))
            var inDevice = false
            var currentTag: String? = null
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name
                        if (name == "device" && !inDevice) inDevice = true
                        else if (inDevice && name in wanted && name !in out) currentTag = name
                    }
                    XmlPullParser.TEXT -> {
                        if (currentTag != null) {
                            val v = parser.text.trim().take(150)
                            if (v.isNotEmpty()) out[currentTag] = v
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == currentTag) currentTag = null
                        else if (parser.name == "device" && inDevice && out.isNotEmpty()) break
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {}
        return out
    }

    private fun readUpnpInfo(ip: String, ssdp: SsdpHit?): Map<String, String> {
        val out = mutableMapOf<String, String>()
        ssdp?.locations?.take(2)?.forEach { loc ->
            parseUpnpXml(readSameHostGet(loc, ip)).forEach { (k, v) -> out.putIfAbsent(k, v) }
        }
        val types = ssdp?.types.orEmpty()
        if (DIAL_ST in types) out["dial"] = "true"
        val brandTypes = types.filter { it != DIAL_ST }
        if (brandTypes.isNotEmpty()) out["ssdp_types"] = brandTypes.sorted().joinToString(",")
        return out
    }

    private fun readHttpFingerprints(ip: String, ports: List<Int>): List<HttpFingerprint> {
        val out = mutableListOf<HttpFingerprint>()
        if (8008 in ports) {
            val raw = readSameHostGet("http://$ip:8008/setup/eureka_info?params=device_info,name", ip)
                .ifEmpty { readSameHostGet("http://$ip:8008/setup/eureka_info", ip) }
            try {
                val j = JSONObject(raw)
                val di = j.optJSONObject("device_info") ?: JSONObject()
                val cap = di.optJSONObject("capabilities") ?: JSONObject()
                val model = di.optString("model_name").ifEmpty { j.optString("model_name") }.take(150)
                val name = j.optString("name").take(150)
                if ((model.isNotEmpty() || name.isNotEmpty()) &&
                    (j.optString("cast_build_revision").isNotEmpty() || cap.has("display_supported") || di.optString("manufacturer").isNotEmpty())
                ) {
                    val mac = LanUtils.normalizeMac(j.optString("mac_address"))
                        .ifEmpty { LanUtils.normalizeMac(di.optString("mac_address")) }
                    out.add(
                        HttpFingerprint(
                            protocol = "Google Cast",
                            brand = di.optString("manufacturer").take(150),
                            model = model,
                            name = name,
                            displaySupported = if (cap.has("display_supported")) cap.optBoolean("display_supported") else null,
                            reportedMac = mac
                        )
                    )
                }
            } catch (_: Exception) {}
        }
        if (8001 in ports) {
            val raw = readSameHostGet("http://$ip:8001/api/v2/", ip)
            try {
                val j = JSONObject(raw)
                val dev = j.optJSONObject("device")
                if (dev != null) {
                    val model = dev.optString("modelName").ifEmpty { dev.optString("model") }.take(150)
                    val sig = listOf(j.optString("type"), dev.optString("type"), dev.optString("OS"), dev.optString("manufacturer"))
                        .joinToString(" ").lowercase(Locale.ROOT)
                    if (model.isNotEmpty() && ("samsung" in sig || "tizen" in sig)) {
                        out.add(
                            HttpFingerprint(
                                protocol = "Samsung Tizen",
                                brand = "Samsung",
                                model = model,
                                name = dev.optString("name").ifEmpty { j.optString("name") }.take(150),
                                displaySupported = true,
                                reportedMac = LanUtils.normalizeMac(dev.optString("wifiMac"))
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        if (8060 in ports) {
            val raw = readSameHostGet("http://$ip:8060/query/device-info", ip)
            if (raw.contains("device-info")) {
                fun tag(t: String) = Regex("<$t>(.*?)</$t>", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.trim().orEmpty()
                val model = tag("model-name")
                if (model.isNotEmpty() && (tag("vendor-name").contains("roku", true) || raw.contains("is-tv") || raw.contains("software-version"))) {
                    out.add(
                        HttpFingerprint(
                            protocol = "Roku ECP",
                            brand = "Roku",
                            model = model,
                            name = tag("user-device-name").ifEmpty { tag("friendly-device-name") },
                            displaySupported = true
                        )
                    )
                }
            }
        }
        if (52323 in ports) {
            val u = parseUpnpXml(readSameHostGet("http://$ip:52323/dmr.xml", ip))
            val sig = (u["manufacturer"].orEmpty() + " " + u["modelName"].orEmpty())
            if (Regex("\\b(?:sony|bravia)\\b", RegexOption.IGNORE_CASE).containsMatchIn(sig)) {
                out.add(
                    HttpFingerprint(
                        protocol = "Sony UPnP",
                        brand = "Sony",
                        model = u["modelName"].orEmpty(),
                        name = u["friendlyName"].orEmpty(),
                        displaySupported = true
                    )
                )
            }
        }
        return out
    }

    private fun hasMediaHint(upnp: Map<String, String>): Boolean {
        return upnp["dial"] == "true" || !upnp["ssdp_types"].isNullOrEmpty() ||
            Regex(":(?:MediaRenderer|DIALDevice|DigitalMediaRenderer):", RegexOption.IGNORE_CASE)
                .containsMatchIn(upnp["deviceType"].orEmpty())
    }

    private fun hasTvMetadataHint(upnp: Map<String, String>): Boolean {
        val brand = DeviceCatalog.knownBrand(upnp["manufacturer"], upnp["modelName"])
        if (brand.isEmpty()) return false
        val txt = listOf(upnp["modelName"], upnp["friendlyName"], upnp["deviceType"]).joinToString(" ")
        return Regex("\\b(?:smart.?tv|tv|television|box|bravia|apple.?tv|chromecast|shield android)\\b|ms6586|mi.?box|mi.?tv|\\bS[56]50\\b", RegexOption.IGNORE_CASE)
            .containsMatchIn(txt)
    }

    private fun isNonTvMetadata(upnp: Map<String, String>): Boolean {
        return Regex(":(?:InternetGatewayDevice|WANDevice|WANConnectionDevice|Printer|Scanner|DigitalSecurityCamera|NetworkVideoTransmitter):", RegexOption.IGNORE_CASE)
            .containsMatchIn(upnp["deviceType"].orEmpty())
    }

    private fun buildDiscoveredDevice(
        ip: String,
        ports: List<Int>,
        upnp: Map<String, String>,
        md: MdnsHit?,
        hadSsdp: Boolean,
        fps: List<HttpFingerprint>,
        network: String,
        scope: String,
        existingMode: DeviceMode?
    ): DiscoveredDevice {
        val pSet = ports.toSet()
        val services = md?.services.orEmpty()
        val ssdpTypes = upnp["ssdp_types"].orEmpty().split(",").filter { it.isNotEmpty() }.toSet()
        val proofs = fps.map { it.protocol }.toSet()
        val ssdpBrands = ssdpTypes.mapNotNull { SSDP_BRANDS[it] }.toSet()
        val model = fps.firstOrNull { it.model.isNotEmpty() }?.model
            ?: upnp["modelName"].orEmpty().ifEmpty { md?.modelName.orEmpty() }
        val brand = DeviceCatalog.knownBrand(
            *fps.map { it.brand }.toTypedArray(),
            upnp["manufacturer"],
            md?.manufacturer,
            model
        ).ifEmpty { if (ssdpBrands.size == 1) ssdpBrands.first() else "" }
        val hint = brand.ifEmpty { DeviceCatalog.knownBrand(upnp["friendlyName"], md?.name) }

        val apple = brand == "Apple" && Regex("apple.?tv", RegexOption.IGNORE_CASE).containsMatchIn(model)
        val audioOnly = (fps.any { it.displaySupported == false } && fps.none { it.displaySupported == true } &&
            !(6466 in pSet && 6467 in pSet) && "Android TV Remote v2" !in services) ||
            (!apple && Regex("homepod|speaker|cast audio|chromecast audio", RegexOption.IGNORE_CASE).containsMatchIn(model) &&
                !(6466 in pSet && 6467 in pSet))
        val strong = proofs.isNotEmpty() || ssdpBrands.isNotEmpty() || apple || "Android TV Remote v2" in services
        var score = 0
        if (proofs.isNotEmpty()) score += 6
        if (ssdpBrands.isNotEmpty()) score += 4
        if ("Android TV Remote v2" in services) score += 4
        if ("Google Cast" in services) score += 3
        if (apple) score += 4
        score += when {
            6466 in pSet && 6467 in pSet -> 3
            pSet.any { it in CORE_PORTS || it in setOf(36669, 52323, 55000) } -> 2
            pSet.isNotEmpty() || services.isNotEmpty() -> 1
            else -> 0
        }
        if ((hasMediaHint(upnp) || hasTvMetadataHint(upnp)) && ssdpBrands.isEmpty()) score += 2
        if (brand.isNotEmpty() && model.isNotEmpty()) score += 1
        val nonTv = isNonTvMetadata(upnp) && !strong && "Google Cast" !in services && !(6466 in pSet && 6467 in pSet)
        if (audioOnly || nonTv) score = score.coerceAtMost(2)
        score = score.coerceAtMost(10)
        val level = when {
            score >= 6 -> "high"
            score >= 3 -> "medium"
            else -> "low"
        }
        val platform = when {
            "Android TV Remote v2" in services || (6466 in pSet && 6467 in pSet) -> "android_tv"
            apple -> "tvos"
            "Samsung Tizen" in proofs || "Samsung" in ssdpBrands -> "tizen"
            "LG" in ssdpBrands || (brand == "LG" && pSet.any { it == 3000 || it == 3001 }) -> "webos"
            "Roku ECP" in proofs || "Roku" in ssdpBrands -> "roku"
            brand == "Hisense" && 36669 in pSet -> "vidaa_candidate"
            else -> "unknown"
        }
        val typedTv = fps.any { it.displaySupported == true } || apple || "Android TV Remote v2" in services ||
            ssdpBrands.isNotEmpty() || (6466 in pSet && 6467 in pSet) || hasTvMetadataHint(upnp) ||
            (brand.isNotEmpty() && Regex("\\b(?:tv|television|box|bravia)\\b|ms6586|mitv|mibox", RegexOption.IGNORE_CASE).containsMatchIn(model))
        val kind = when {
            nonTv -> "non_tv"
            audioOnly -> "media"
            typedTv || (score >= 3 && strong) -> "tv_candidate"
            else -> "candidate"
        }

        val enrichedUpnp = upnp.toMutableMap()
        if (brand.isNotEmpty() && enrichedUpnp["manufacturer"].isNullOrEmpty()) enrichedUpnp["manufacturer"] = brand
        if (model.isNotEmpty() && enrichedUpnp["modelName"].isNullOrEmpty()) enrichedUpnp["modelName"] = model

        val rawName = fps.firstOrNull { it.name.isNotEmpty() }?.name
            ?: enrichedUpnp["friendlyName"]
            ?: md?.name.orEmpty()
        val oldSuggestion = DeviceCatalog.suggest(ports, upnp, md?.name.orEmpty())
        var suggestion = DeviceCatalog.suggest(ports, enrichedUpnp, rawName)
        if (oldSuggestion?.item?.driver != null && suggestion?.item?.driver == null) suggestion = oldSuggestion
        if (kind == "non_tv") suggestion = null

        val reportedMacs = fps.mapNotNull { it.reportedMac.ifEmpty { null } }.distinct().sorted()
        val mac = if (reportedMacs.size == 1) reportedMacs.first() else ""
        val macSource = if (mac.isNotEmpty()) "device_api" else ""

        val sources = mutableListOf<String>()
        if (ports.isNotEmpty()) sources.add("TCP")
        if (reportedMacs.isNotEmpty()) sources.add("MAC do API báo")
        services.sorted().forEach { sources.add("mDNS: $it") }
        if (hadSsdp || upnp.isNotEmpty()) sources.add("SSDP/UPnP")
        if (upnp["dial"] == "true") sources.add("DIAL")
        if (5555 in pSet) sources.add("ADB (TCP 5555)")
        if (7000 in pSet || 7100 in pSet) sources.add("AirPlay (TCP)")
        proofs.sorted().forEach { sources.add("HTTP: $it") }

        // Ưu tiên điều khiển được (Android TV Remote v2) hơn Cast: thiết bị có Remote v2 luôn dùng chế độ REMOTE.
        val hasRemoteV2 = "Android TV Remote v2" in services || (6466 in pSet && 6467 in pSet)
        val driverMode = if (kind != "non_tv") {
            if (hasRemoteV2) DeviceMode.REMOTE
            else suggestion?.item?.driver?.let {
                if (it in setOf("remote", "tcl", "cast")) DeviceMode.fromId(it) else null
            }
        } else null

        val finalName = rawName.ifEmpty {
            model.ifEmpty {
                "${brand.ifEmpty { suggestion?.item?.brand ?: "Thiết bị" }} ${ip.substringAfterLast('.')}"
            }
        }.take(80)

        val added = existingMode != null && (existingMode == driverMode || (existingMode == DeviceMode.REMOTE && driverMode == DeviceMode.CAST))

        return DiscoveredDevice(
            ip = ip,
            name = finalName,
            brand = brand,
            brandHint = hint,
            model = model,
            ports = ports,
            mode = driverMode,
            suggestion = suggestion,
            mac = mac,
            macSource = macSource,
            reportedMacs = reportedMacs,
            sources = sources,
            verifiedProtocols = proofs.sorted(),
            deviceKind = kind,
            osPlatform = platform,
            confidenceScore = score,
            confidenceLevel = level,
            hostname = md?.hostname.orEmpty(),
            network = network,
            scope = scope,
            added = added
        )
    }
}
