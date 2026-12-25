package com.hachihi.remote.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

object LanUtils {
    const val MAX_SCAN_HOSTS = 2048
    const val MAX_EXTRA_RANGES = 8

    fun isPrivateIpv4(ip: String): Boolean {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val a = octets[0]
        val b = octets[1]
        return a == 10 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }

    fun ipToLong(ip: String): Long {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return -1L
        var result = 0L
        for (p in parts) {
            val n = p.toIntOrNull() ?: return -1L
            if (n !in 0..255) return -1L
            result = (result shl 8) or n.toLong()
        }
        return result
    }

    fun longToIp(value: Long): String {
        return "${(value ushr 24) and 0xFF}.${(value ushr 16) and 0xFF}.${(value ushr 8) and 0xFF}.${value and 0xFF}"
    }

    data class CidrRange(val networkLong: Long, val prefixLen: Int) {
        val mask: Long = if (prefixLen == 0) 0L else (-1L shl (32 - prefixLen)) and 0xFFFFFFFFL
        val start: Long = networkLong and mask
        val end: Long = start or (mask.inv() and 0xFFFFFFFFL)
        val cidrString: String = "${longToIp(start)}/$prefixLen"

        fun contains(ip: String): Boolean {
            val v = ipToLong(ip)
            return v in start..end
        }

        fun hosts(): List<String> {
            if (prefixLen == 32) return listOf(longToIp(start))
            if (prefixLen == 31) return listOf(longToIp(start), longToIp(end))
            val out = ArrayList<String>()
            var cur = start + 1
            val limit = end - 1
            while (cur <= limit && out.size < MAX_SCAN_HOSTS + 1) {
                out.add(longToIp(cur))
                cur++
            }
            return out
        }

        fun isPrivateSubnet(): Boolean {
            return isPrivateIpv4(longToIp(start)) && isPrivateIpv4(longToIp(end))
        }
    }

    data class LocalNetworkInfo(val ranges: List<CidrRange>, val ownIps: Set<String>)

    fun detectLocalNetworks(): LocalNetworkInfo {
        val ranges = LinkedHashSet<CidrRange>()
        val ownIps = LinkedHashSet<String>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return LocalNetworkInfo(emptyList(), emptySet())
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.interfaceAddresses) {
                    val inet = addr.address
                    if (inet is Inet4Address && !inet.isLoopbackAddress) {
                        val ip = inet.hostAddress ?: continue
                        if (!isPrivateIpv4(ip)) continue
                        ownIps.add(ip)
                        val prefix = addr.networkPrefixLength.toInt().coerceIn(24, 32)
                        val ipLong = ipToLong(ip)
                        val mask = (-1L shl (32 - prefix)) and 0xFFFFFFFFL
                        ranges.add(CidrRange(ipLong and mask, prefix))
                    }
                }
            }
        } catch (_: Exception) {
            // Best-effort network enumeration
        }
        return LocalNetworkInfo(ranges.sortedBy { it.cidrString }, ownIps)
    }

    fun getPrimaryLocalIp(): String? {
        val info = detectLocalNetworks()
        return info.ownIps.firstOrNull { it.startsWith("192.168.") }
            ?: info.ownIps.firstOrNull()
    }

    fun parseExtraRanges(rawRanges: List<String>): Pair<List<CidrRange>, List<String>> {
        val cleaned = rawRanges.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.size > MAX_EXTRA_RANGES) {
            return emptyList<CidrRange>() to listOf("Chỉ nhập tối đa $MAX_EXTRA_RANGES dải mạng")
        }
        val valid = LinkedHashSet<CidrRange>()
        val errors = mutableListOf<String>()
        for (raw in cleaned) {
            val candidate = if ('/' in raw) raw else "$raw/24"
            val parts = candidate.split('/')
            if (parts.size != 2) {
                errors.add("$raw: không đúng định dạng, ví dụ 192.168.1.0/24")
                continue
            }
            val ipVal = ipToLong(parts[0])
            val prefix = parts[1].toIntOrNull()
            if (ipVal < 0 || prefix == null || prefix !in 0..32) {
                errors.add("$raw: không đúng định dạng, ví dụ 192.168.1.0/24")
                continue
            }
            val range = CidrRange(ipVal, prefix)
            if (!range.isPrivateSubnet()) {
                errors.add("$raw: chỉ nhận IPv4 riêng (192.168.x, 10.x, 172.16-31.x)")
            } else if (prefix < 21) {
                errors.add("$raw: dải quá lớn, tối đa /21")
            } else {
                valid.add(range)
            }
        }
        return valid.toList() to errors
    }

    data class ScanBatch(val network: String, val scope: String, val hosts: List<String>)

    fun planScan(
        local: LocalNetworkInfo,
        extra: List<CidrRange>
    ): Pair<List<ScanBatch>, List<String>> {
        val seen = local.ownIps.toMutableSet()
        val batches = mutableListOf<ScanBatch>()
        var total = 0

        for (r in local.ranges) {
            val hosts = r.hosts().filter { isPrivateIpv4(it) && seen.add(it) }
            total += hosts.size
            batches.add(ScanBatch(r.cidrString, "local", hosts))
        }
        for (r in extra) {
            val hosts = r.hosts().filter { isPrivateIpv4(it) && seen.add(it) }
            total += hosts.size
            batches.add(ScanBatch(r.cidrString, "extra", hosts))
        }
        val warnings = mutableListOf<String>()
        if (total > MAX_SCAN_HOSTS) {
            if (extra.isNotEmpty()) {
                throw IllegalArgumentException("Có $total IP cần quét, vượt giới hạn $MAX_SCAN_HOSTS. Hãy bỏ bớt dải hoặc chia lượt.")
            }
            var remaining = MAX_SCAN_HOSTS
            val trimmed = batches.map { b ->
                val slice = b.hosts.take(remaining)
                remaining -= slice.size
                b.copy(hosts = slice)
            }
            warnings.add("Mạng LAN vượt $MAX_SCAN_HOSTS IP; chỉ quét $MAX_SCAN_HOSTS địa chỉ đầu.")
            return trimmed to warnings
        }
        return batches to warnings
    }

    fun normalizeMac(value: String?): String {
        if (value.isNullOrBlank()) return ""
        var v = value.trim().take(40).replace('-', ':').lowercase(Locale.ROOT)
        if (Regex("^[0-9a-f]{12}$").matches(v)) {
            v = v.chunked(2).joinToString(":")
        }
        if (!Regex("^(?:[0-9a-f]{2}:){5}[0-9a-f]{2}$").matches(v)) return ""
        if (v == "00:00:00:00:00:00") return ""
        val firstOctet = v.substring(0, 2).toInt(16)
        if ((firstOctet and 1) != 0) return "" // reject multicast MAC
        return v
    }

    fun buildScanReportCsv(report: ScanReport): String {
        val headers = listOf(
            "ip", "name", "brand", "model", "device_kind", "confidence_level",
            "confidence_score", "os_platform", "mac", "mac_source", "reported_macs",
            "ports", "verified_protocols", "sources", "hostname", "net", "scope",
            "mode", "added", "last_seen"
        )
        fun escapeCell(raw: Any?): String {
            var s = when (raw) {
                is List<*> -> raw.joinToString(" | ")
                null -> ""
                else -> raw.toString()
            }
            // Excel formula neutralization matching index.html scanReportCSV
            if (Regex("^[\\s]*[=+@-]|^[\\t\\r\\n]").containsMatchIn(s)) {
                s = "'$s"
            }
            return "\"" + s.replace("\"", "\"\"") + "\""
        }
        val sb = StringBuilder("\uFEFF")
        sb.append(headers.joinToString(",")).append("\r\n")
        val all = report.devices + report.reportOthers
        for (d in all) {
            val row = listOf(
                d.ip, d.name, d.brand, d.model, d.deviceKind, d.confidenceLevel,
                d.confidenceScore, d.osPlatform, d.mac, d.macSource, d.reportedMacs,
                d.ports, d.verifiedProtocols, d.sources, d.hostname, d.network, d.scope,
                d.mode?.id ?: "", d.added, d.lastSeen
            )
            sb.append(row.joinToString(",") { escapeCell(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun buildScanReportJson(report: ScanReport): String {
        fun deviceToJson(d: DiscoveredDevice): JSONObject = JSONObject().apply {
            put("ip", d.ip)
            put("name", d.name)
            put("brand", d.brand)
            put("model", d.model)
            put("device_kind", d.deviceKind)
            put("confidence_level", d.confidenceLevel)
            put("confidence_score", d.confidenceScore)
            put("os_platform", d.osPlatform)
            put("mac", d.mac)
            put("mac_source", d.macSource)
            put("reported_macs", JSONArray(d.reportedMacs))
            put("ports", JSONArray(d.ports))
            put("verified_protocols", JSONArray(d.verifiedProtocols))
            put("sources", JSONArray(d.sources))
            put("hostname", d.hostname)
            put("net", d.network)
            put("scope", d.scope)
            put("mode", d.mode?.id ?: JSONObject.NULL)
            put("added", d.added)
            put("last_seen", d.lastSeen)
        }
        return JSONObject().apply {
            put("generated_at", report.generatedAtIso)
            put("networks", JSONArray(report.networks))
            put("scanned", report.scannedCount)
            put("seconds", report.durationSeconds)
            put("alive", report.aliveCount)
            put("warnings", JSONArray(report.warnings))
            put("scan_summary", JSONArray().apply {
                for (s in report.summary) {
                    put(JSONObject().apply {
                        put("network", s.network)
                        put("scope", s.scope)
                        put("scanned", s.scanned)
                        put("detected", s.detected)
                    })
                }
            })
            put("devices", JSONArray().apply { report.devices.forEach { put(deviceToJson(it)) } })
            put("others", JSONArray().apply { report.reportOthers.forEach { put(deviceToJson(it)) } })
        }.toString(2)
    }
}
