package com.hachihi.remote.network

import com.hachihi.remote.data.DeviceCatalog
import com.hachihi.remote.data.LanUtils
import com.hachihi.remote.data.TclDiagnosticReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TclLegacyDriver {
    const val DEFAULT_PORT = 4123

    suspend fun probePort(ip: String, port: Int, timeoutMs: Int = 2000): Pair<String, Int?> =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ip, port), timeoutMs)
                    "MỞ" to (System.currentTimeMillis() - start).toInt()
                }
            } catch (_: java.net.SocketTimeoutException) {
                "KHÔNG PHẢN HỒI (timeout)" to null
            } catch (_: Exception) {
                "ĐÓNG" to null
            }
        }

    suspend fun sendRawKey(ip: String, port: Int, tclKeyCode: String, retryOnConnectError: Boolean = true) =
        withContext(Dispatchers.IO) {
            require(LanUtils.isPrivateIpv4(ip)) { "Chỉ hỗ trợ IPv4 LAN riêng" }
            val xml = """<?xml version="1.0" encoding="utf-8"?><root><action name="setKey" eventAction="TR_KEY_$tclKeyCode" keyCode="TR_KEY_$tclKeyCode" /></root>"""
            val payload = xml.toByteArray(Charsets.UTF_8)
            val attempts = if (retryOnConnectError) 2 else 1
            var lastError: Exception? = null
            for (n in 0 until attempts) {
                try {
                    Socket().use { socket ->
                        socket.soTimeout = 3000
                        socket.connect(InetSocketAddress(ip, port), 3000)
                        socket.getOutputStream().write(payload)
                        socket.getOutputStream().flush()
                    }
                    return@withContext
                } catch (e: Exception) {
                    lastError = e
                }
            }
            throw IllegalStateException("Không kết nối được TV (${lastError?.javaClass?.simpleName ?: "IOException"})")
        }

    suspend fun sendMappedKey(ip: String, port: Int, keyName: String) {
        val code = DeviceCatalog.TCL_KEYMAP[keyName]
            ?: throw IllegalArgumentException("UNSUPPORTED_ACTION: TV TCL không có phím $keyName")
        sendRawKey(ip, port, code, retryOnConnectError = keyName != "POWER")
    }

    private fun ssdpUnicast(ip: String, st: String): String {
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 2000
                val msg = "M-SEARCH * HTTP/1.1\r\nHOST: $ip:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: $st\r\n\r\n"
                val bytes = msg.toByteArray(Charsets.ISO_8859_1)
                val target = InetAddress.getByName(ip)
                socket.send(DatagramPacket(bytes, bytes.size, target, 1900))
                val buf = ByteArray(4096)
                val deadline = System.currentTimeMillis() + 2000
                while (System.currentTimeMillis() < deadline) {
                    val pkt = DatagramPacket(buf, buf.size)
                    socket.receive(pkt)
                    if (pkt.address.hostAddress == ip) {
                        val text = String(pkt.data, 0, pkt.length, Charsets.ISO_8859_1)
                        val loc = Regex("(?im)^location:\\s*(\\S+)").find(text)?.groupValues?.get(1)
                        if (!loc.isNullOrBlank()) return loc
                    }
                }
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun sameHostHttp(urlStr: String, ip: String, postEmpty: Boolean = false): Triple<Map<String, String>, String, Int> {
        val url = URL(urlStr)
        require(url.host == ip) { "Địa chỉ không thuộc thiết bị" }
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
            instanceFollowRedirects = false
            requestMethod = if (postEmpty) "POST" else "GET"
            if (postEmpty) {
                doOutput = true
                setFixedLengthStreamingMode(0)
            }
        }
        return try {
            val code = conn.responseCode
            val headers = conn.headerFields
                .filterKeys { it != null }
                .mapValues { it.value.joinToString(", ") }
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText().take(6000)
            } ?: ""
            Triple(headers, body, code)
        } finally {
            conn.disconnect()
        }
    }

    private fun extractXmlTag(xml: String, tag: String): String {
        return Regex("<$tag>(.*?)</$tag>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(xml)?.groupValues?.get(1)?.trim().orEmpty()
    }

    suspend fun runDiagnostics(ip: String): TclDiagnosticReport = withContext(Dispatchers.IO) {
        val portsMap = linkedMapOf<Int, Pair<String, Int?>>()
        for (p in DeviceCatalog.DIAGNOSTIC_PORTS) {
            portsMap[p] = probePort(ip, p, 1000)
        }
        val castState = portsMap[8009]?.first ?: "ĐÓNG"

        val upnpMap = linkedMapOf<String, String>()
        val upnpLoc = ssdpUnicast(ip, "upnp:rootdevice")
        if (upnpLoc.isNotEmpty()) {
            upnpMap["location"] = upnpLoc
            try {
                val (_, body, _) = sameHostHttp(upnpLoc, ip)
                listOf("friendlyName", "manufacturer", "modelName", "modelNumber", "deviceType").forEach { tag ->
                    val v = extractXmlTag(body, tag)
                    if (v.isNotEmpty()) upnpMap[tag] = v
                }
            } catch (e: Exception) {
                upnpMap["loi"] = e.message ?: e.javaClass.simpleName
            }
        } else {
            upnpMap["loi"] = "Không nhận được phản hồi SSDP"
        }

        var dialAppUrl = ""
        var dialYoutubeStatus = "Không phản hồi DIAL"
        val dialLoc = ssdpUnicast(ip, "urn:dial-multiscreen-org:service:dial:1")
        if (dialLoc.isNotEmpty()) {
            try {
                val (headers, _, _) = sameHostHttp(dialLoc, ip)
                dialAppUrl = headers.entries.firstOrNull {
                    it.key.equals("Application-URL", ignoreCase = true)
                }?.value.orEmpty()
                if (dialAppUrl.isNotEmpty()) {
                    val (_, body, code) = sameHostHttp(dialAppUrl.trimEnd('/') + "/YouTube", ip)
                    val state = extractXmlTag(body, "state")
                    dialYoutubeStatus = "HTTP $code • state=${state.ifEmpty { "unknown" }}"
                } else {
                    dialYoutubeStatus = "Thiếu Application-URL"
                }
            } catch (e: Exception) {
                dialYoutubeStatus = "Lỗi: ${e.message ?: e.javaClass.simpleName}"
            }
        }

        TclDiagnosticReport(
            ip = ip,
            timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()),
            ports = portsMap,
            upnp = upnpMap,
            dialUrl = dialAppUrl,
            dialYoutubeStatus = dialYoutubeStatus,
            castState = castState
        )
    }

    suspend fun dialAction(ip: String, launchYoutube: Boolean): String = withContext(Dispatchers.IO) {
        val dialLoc = ssdpUnicast(ip, "urn:dial-multiscreen-org:service:dial:1")
        if (dialLoc.isEmpty()) throw IllegalStateException("UNSUPPORTED_ACTION: TV không phản hồi DIAL")
        val (headers, _, _) = sameHostHttp(dialLoc, ip)
        val appUrl = headers.entries.firstOrNull {
            it.key.equals("Application-URL", ignoreCase = true)
        }?.value.orEmpty()
        if (appUrl.isEmpty()) throw IllegalStateException("UNSUPPORTED_ACTION: TV không có DIAL Application-URL")
        val target = appUrl.trimEnd('/') + "/YouTube"
        val (_, body, code) = sameHostHttp(target, ip, postEmpty = launchYoutube)
        if (launchYoutube) "HTTP $code (đã gửi lệnh mở YouTube)"
        else "HTTP $code • state=${extractXmlTag(body, "state").ifEmpty { "unknown" }}"
    }
}
