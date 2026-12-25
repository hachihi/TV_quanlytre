package com.hachihi.remote.network

import android.content.Context
import com.hachihi.remote.data.DeviceMode
import com.hachihi.remote.data.LanUtils
import com.hachihi.remote.data.TclDiagnosticReport

sealed class DriverResult<out T> {
    data class Success<T>(val value: T, val message: String = "") : DriverResult<T>()
    data class Failure(val reason: String, val cause: Throwable? = null) : DriverResult<Nothing>()
}

/**
 * Common isolated interface for all TV/media protocol drivers.
 * Implementations must catch protocol/socket errors and return DriverResult
 * so a failing driver can never crash the app.
 */
interface TvDriver {
    val mode: DeviceMode

    suspend fun probe(ip: String, port: Int, timeoutMs: Int = 2500): DriverResult<Int?>
    suspend fun connect(ip: String, port: Int): DriverResult<Unit>
    suspend fun pair(ip: String, pinHex: String?): DriverResult<Unit>
    suspend fun sendKey(ip: String, port: Int, keyName: String): DriverResult<String>
    suspend fun launchApp(ip: String, port: Int, appUrl: String): DriverResult<String>
    suspend fun diagnose(ip: String, port: Int): DriverResult<String>
}

class AndroidTvRemoteDriver(
    private val context: Context,
    private val clientProvider: () -> AndroidTvRemoteClient?
) : TvDriver {
    override val mode: DeviceMode = DeviceMode.REMOTE

    override suspend fun probe(ip: String, port: Int, timeoutMs: Int): DriverResult<Int?> {
        if (!LanUtils.isPrivateIpv4(ip)) return DriverResult.Failure("Chỉ hỗ trợ IPv4 LAN riêng")
        return try {
            val (status, ms) = TclLegacyDriver.probePort(ip, port, timeoutMs)
            if (status == "MỞ") DriverResult.Success(ms, "Cổng $port mở")
            else DriverResult.Failure("Cổng $port: $status")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun connect(ip: String, port: Int): DriverResult<Unit> {
        if (!LanUtils.isPrivateIpv4(ip)) return DriverResult.Failure("Chỉ hỗ trợ IPv4 LAN riêng")
        return try {
            val client = clientProvider() ?: return DriverResult.Failure("Chưa khởi tạo client")
            client.connect()
            DriverResult.Success(Unit, "Đã kết nối Remote v2")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun pair(ip: String, pinHex: String?): DriverResult<Unit> {
        if (!LanUtils.isPrivateIpv4(ip)) return DriverResult.Failure("Chỉ hỗ trợ IPv4 LAN riêng")
        return try {
            val client = clientProvider() ?: return DriverResult.Failure("Chưa khởi tạo client")
            if (pinHex.isNullOrBlank()) {
                client.startPairing()
            } else {
                client.finishPairing(pinHex)
            }
            DriverResult.Success(Unit)
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun sendKey(ip: String, port: Int, keyName: String): DriverResult<String> {
        return DriverResult.Failure("Gửi phím qua AndroidTvRemoteClient đang giữ phiên TLS")
    }

    override suspend fun launchApp(ip: String, port: Int, appUrl: String): DriverResult<String> {
        return try {
            val client = clientProvider() ?: return DriverResult.Failure("Chưa kết nối TV")
            client.launchApp(appUrl)
            DriverResult.Success("Đã gửi lệnh mở ứng dụng")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun diagnose(ip: String, port: Int): DriverResult<String> {
        if (!LanUtils.isPrivateIpv4(ip)) return DriverResult.Failure("Chỉ hỗ trợ IPv4 LAN riêng")
        return try {
            val c6466 = TclLegacyDriver.probePort(ip, 6466, 1500)
            val c6467 = TclLegacyDriver.probePort(ip, 6467, 1500)
            DriverResult.Success("6466: ${c6466.first} • 6467: ${c6467.first}")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }
}

class TclDriverAdapter : TvDriver {
    override val mode: DeviceMode = DeviceMode.TCL

    override suspend fun probe(ip: String, port: Int, timeoutMs: Int): DriverResult<Int?> {
        if (!LanUtils.isPrivateIpv4(ip)) return DriverResult.Failure("Chỉ hỗ trợ IPv4 LAN riêng")
        return try {
            val (status, ms) = TclLegacyDriver.probePort(ip, port, timeoutMs)
            if (status == "MỞ") DriverResult.Success(ms, "Cổng $port mở")
            else DriverResult.Failure("Cổng $port: $status")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun connect(ip: String, port: Int): DriverResult<Unit> {
        return when (val p = probe(ip, port)) {
            is DriverResult.Success -> DriverResult.Success(Unit, "Cổng điều khiển TCP $port đang mở")
            is DriverResult.Failure -> p
        }
    }

    override suspend fun pair(ip: String, pinHex: String?): DriverResult<Unit> {
        return DriverResult.Success(Unit, "TCL Legacy không yêu cầu ghép nối")
    }

    override suspend fun sendKey(ip: String, port: Int, keyName: String): DriverResult<String> {
        return try {
            // Note: TclLegacyDriver.sendMappedKey never retries POWER
            TclLegacyDriver.sendMappedKey(ip, port, keyName)
            DriverResult.Success("Đã gửi (TV không báo xác nhận)")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun launchApp(ip: String, port: Int, appUrl: String): DriverResult<String> {
        return try {
            val msg = TclLegacyDriver.dialAction(ip, launchYoutube = true)
            DriverResult.Success(msg)
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun diagnose(ip: String, port: Int): DriverResult<String> {
        return try {
            val report: TclDiagnosticReport = TclLegacyDriver.runDiagnostics(ip)
            val open = report.ports.filterValues { it.first == "MỞ" }.keys
            DriverResult.Success("Cổng mở: ${open.joinToString(", ").ifEmpty { "Không có" }} • DIAL: ${report.dialYoutubeStatus}")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }
}

class CastDriverAdapter : TvDriver {
    override val mode: DeviceMode = DeviceMode.CAST

    override suspend fun probe(ip: String, port: Int, timeoutMs: Int): DriverResult<Int?> {
        if (!LanUtils.isPrivateIpv4(ip)) return DriverResult.Failure("Chỉ hỗ trợ IPv4 LAN riêng")
        return try {
            val (status, ms) = TclLegacyDriver.probePort(ip, port, timeoutMs)
            if (status == "MỞ") DriverResult.Success(ms, "Google Cast $port mở")
            else DriverResult.Failure("Cổng $port: $status")
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun connect(ip: String, port: Int): DriverResult<Unit> {
        return when (val p = probe(ip, port)) {
            is DriverResult.Success -> DriverResult.Success(Unit, "Google Cast sẵn sàng")
            is DriverResult.Failure -> p
        }
    }

    override suspend fun pair(ip: String, pinHex: String?): DriverResult<Unit> {
        return DriverResult.Success(Unit, "Google Cast không yêu cầu mã PIN")
    }

    override suspend fun sendKey(ip: String, port: Int, keyName: String): DriverResult<String> {
        return DriverResult.Failure("Thiết bị Cast chỉ hỗ trợ phát media")
    }

    override suspend fun launchApp(ip: String, port: Int, appUrl: String): DriverResult<String> {
        return try {
            val msg = CastMediaClient.castMedia(ip, port, appUrl, "video/mp4")
            DriverResult.Success(msg)
        } catch (e: Exception) {
            DriverResult.Failure(e.message ?: e.javaClass.simpleName, e)
        }
    }

    override suspend fun diagnose(ip: String, port: Int): DriverResult<String> {
        return when (val p = probe(ip, port)) {
            is DriverResult.Success -> DriverResult.Success("Cổng Cast $port mở (${p.value ?: 0}ms)")
            is DriverResult.Failure -> p
        }
    }
}
