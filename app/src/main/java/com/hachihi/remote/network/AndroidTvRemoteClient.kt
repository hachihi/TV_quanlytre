package com.hachihi.remote.network

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * Real Android TV Remote v2 TLS client (pairing port 6467, control port 6466).
 */
class AndroidTvRemoteClient(
    private val context: Context,
    val ip: String,
    private val controlPort: Int = 6466,
    private val pairingPort: Int = 6467,
    private val onStateUpdate: (StateSnapshot) -> Unit
) {
    data class StateSnapshot(
        val connected: Boolean = false,
        val isOn: Boolean? = null,
        val currentApp: String = "",
        val volumeLevel: Int = 0,
        val volumeMax: Int = 0,
        val isMuted: Boolean = false,
        val error: String = ""
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var controlSocket: SSLSocket? = null
    private var controlOut: OutputStream? = null
    private var readerJob: Job? = null

    /** TV đã gửi remote_configure chưa (làm đúng thứ tự giao thức: TV nói trước, app trả lời). */
    @Volatile
    private var gotTvConfigure = false

    // Thông tin chẩn đoán, được ghép vào thông báo "Mất kết nối" để biết vì sao TV đóng kết nối.
    @Volatile private var connectedAtMs = 0L
    @Volatile private var tlsInfo = ""
    private val rxFields = java.util.Collections.synchronizedList(mutableListOf<Int>())

    /** Mở TLS: thử TLS 1.2 trước (TV box cũ hay từ chối TLS 1.3 sau bắt tay), lỗi thì dùng mặc định. */
    private fun openTls(sslCtx: SSLContext, port: Int, timeoutMs: Int): SSLSocket {
        fun attempt(protocols: Array<String>?): SSLSocket {
            val sock = sslCtx.socketFactory.createSocket() as SSLSocket
            try {
                if (protocols != null) sock.enabledProtocols = protocols
                sock.soTimeout = timeoutMs
                sock.connect(InetSocketAddress(ip, port), 8_000)
                sock.startHandshake()
                return sock
            } catch (e: Exception) {
                try { sock.close() } catch (_: Exception) {}
                throw e
            }
        }
        return try { attempt(arrayOf("TLSv1.2")) } catch (_: Exception) { attempt(null) }
    }

    private var pairingSocket: SSLSocket? = null
    private var pairingOut: OutputStream? = null
    private var pairingServerCert: X509Certificate? = null
    private var identity: CertUtils.ClientIdentity? = null

    @Volatile
    private var snapshot = StateSnapshot()

    val currentSnapshot: StateSnapshot get() = snapshot

    private fun stripLeadingZero(big: BigInteger): ByteArray {
        val raw = big.toByteArray()
        return if (raw.size > 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
    }

    suspend fun startPairing(): Unit = withContext(Dispatchers.IO) {
        cancelPairing()
        val id = CertUtils.loadOrCreateIdentity(context, ip)
        identity = id
        val (sslCtx, peerCertHolder) = CertUtils.createSslContext(id)
        var socket: SSLSocket? = null
        try {
            val s = openTls(sslCtx, pairingPort, 12_000)
            socket = s
            val serverCert = peerCertHolder[0] ?: throw IllegalStateException("Không đọc được chứng chỉ TV")
            pairingServerCert = serverCert
            val input = s.inputStream
            val output = s.outputStream

            // Step 1: PairingRequest
            RemoteProto.writeFramedMessage(output, RemoteProto.buildPairingRequest("hachihi.vn Smart Remote"))
            verifyOkStatus(input, "PairingRequest")

            // Step 2: PairingOption
            RemoteProto.writeFramedMessage(output, RemoteProto.buildPairingOption())
            verifyOkStatus(input, "PairingOption")

            // Step 3: PairingConfiguration
            RemoteProto.writeFramedMessage(output, RemoteProto.buildPairingConfiguration())
            verifyOkStatus(input, "PairingConfiguration")

            pairingSocket = s
            pairingOut = output
        } catch (e: Exception) {
            try { socket?.close() } catch (_: Exception) {}
            throw e
        }
    }

    suspend fun finishPairing(pinHex: String): Unit = withContext(Dispatchers.IO) {
        val code = pinHex.trim().uppercase()
        require(Regex("^[0-9A-F]{6}$").matches(code)) { "Mã gồm 6 ký tự số hoặc chữ A–F" }
        val socket = pairingSocket ?: throw IllegalStateException("Phiên ghép nối đã hết hạn (30 giây). Bấm Ghép nối để lấy mã mới.")
        val output = pairingOut ?: throw IllegalStateException("Chưa mở kết nối ghép nối")
        val id = identity ?: throw IllegalStateException("Thiếu chứng chỉ máy khách")
        val serverCert = pairingServerCert ?: throw IllegalStateException("Thiếu chứng chỉ TV")

        val clientPub = id.cert.publicKey as RSAPublicKey
        val serverPub = serverCert.publicKey as RSAPublicKey
        val pinBytes = code.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        val md = MessageDigest.getInstance("SHA-256")
        md.update(stripLeadingZero(clientPub.modulus))
        md.update(stripLeadingZero(clientPub.publicExponent))
        md.update(stripLeadingZero(serverPub.modulus))
        md.update(stripLeadingZero(serverPub.publicExponent))
        md.update(pinBytes.copyOfRange(1, pinBytes.size))
        val digest = md.digest()

        if (digest[0] != pinBytes[0]) {
            throw IllegalArgumentException("Mã PIN không khớp với chứng chỉ TV")
        }

        try {
            socket.soTimeout = 10_000
            RemoteProto.writeFramedMessage(output, RemoteProto.buildPairingSecret(digest))
            verifyOkStatus(socket.inputStream, "PairingSecret")
        } finally {
            cancelPairing()
        }
    }

    fun cancelPairing() {
        try { pairingSocket?.close() } catch (_: Exception) {}
        pairingSocket = null
        pairingOut = null
        pairingServerCert = null
    }

    private fun verifyOkStatus(input: InputStream, step: String) {
        val resp = RemoteProto.readFramedMessage(input)
        val fields = RemoteProto.parseFields(resp)
        val status = fields.firstOrNull { it.number == 2 }?.varint?.toInt() ?: 0
        if (status != 200) {
            throw IllegalStateException("$step thất bại (status=$status)")
        }
    }

    suspend fun connect(): Unit = withContext(Dispatchers.IO) {
        disconnect()
        val id = CertUtils.loadOrCreateIdentity(context, ip)
        identity = id
        val (sslCtx, _) = CertUtils.createSslContext(id)
        var socket: SSLSocket? = null
        try {
            val s = openTls(sslCtx, controlPort, 15_000)
            socket = s
            val output = s.outputStream
            val input = s.inputStream

            // Đúng giao thức: TV gửi remote_configure trước, app chỉ trả lời (xem handleIncomingFrame).
            gotTvConfigure = false
            connectedAtMs = System.currentTimeMillis()
            rxFields.clear()
            tlsInfo = s.session.protocol ?: "TLS"
            controlSocket = s
            controlOut = output
            s.soTimeout = 0 // non-timeout background reader
            updateSnapshot(snapshot.copy(connected = true, error = ""))
            startReaderLoop(s, input)
            // Dự phòng: nếu TV im lặng 2.5s thì chủ động gửi cấu hình như bản cũ.
            scope.launch {
                delay(2500)
                if (!gotTvConfigure && controlSocket === s) {
                    runCatching {
                        sendRaw(RemoteProto.buildRemoteConfigure())
                        sendRaw(RemoteProto.buildRemoteSetActive())
                    }
                }
            }
        } catch (e: Exception) {
            try { socket?.close() } catch (_: Exception) {}
            val msg = e.message ?: e.javaClass.simpleName
            val isAuth = msg.contains("bad_certificate", true) ||
                msg.contains("certificate_unknown", true) ||
                msg.contains("handshake", true) ||
                e is javax.net.ssl.SSLHandshakeException
            val errLabel = if (isAuth) "InvalidAuth: Chưa ghép nối, hãy bấm Ghép nối" else "${e.javaClass.simpleName}: $msg"
            updateSnapshot(snapshot.copy(connected = false, error = errLabel))
            throw IllegalStateException(errLabel, e)
        }
    }

    private fun startReaderLoop(socket: SSLSocket, input: InputStream) {
        readerJob = scope.launch {
            try {
                while (!socket.isClosed) {
                    val frame = RemoteProto.readFramedMessage(input)
                    // Lỗi phân tích 1 gói tin KHÔNG được làm rớt kết nối; chỉ lỗi socket mới kết thúc vòng lặp.
                    try {
                        handleIncomingFrame(frame)
                    } catch (e: Exception) {
                        android.util.Log.w("TvRemote", "Bỏ qua gói tin lỗi", e)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("TvRemote", "Reader kết thúc", e)
                if (controlSocket === socket) {
                    val why = when (e) {
                        is java.io.EOFException -> "TV đã đóng kết nối"
                        else -> e.javaClass.simpleName
                    }
                    val secs = "%.1f".format(java.util.Locale.US, (System.currentTimeMillis() - connectedAtMs) / 1000.0)
                    val rx = synchronized(rxFields) { rxFields.joinToString(",") }.ifEmpty { "không gói nào" }
                    updateSnapshot(snapshot.copy(connected = false, error = "Mất kết nối: $why ($tlsInfo, sau ${secs}s, TV gửi: $rx)"))
                }
            }
        }
    }

    private fun handleIncomingFrame(frame: ByteArray) {
        val fields = RemoteProto.parseFields(frame)
        for (f in fields) {
            if (rxFields.size < 12) rxFields.add(f.number)
            when (f.number) {
                1 -> { // remote_configure -> respond with configure
                    gotTvConfigure = true
                    scope.launch { runCatching { sendRaw(RemoteProto.buildRemoteConfigure()) } }
                }
                2 -> { // remote_set_active
                    scope.launch { runCatching { sendRaw(RemoteProto.buildRemoteSetActive()) } }
                }
                8 -> { // remote_ping_request -> reply remote_ping_response
                    val val1 = f.asMessage().firstOrNull { it.number == 1 }?.varint?.toInt() ?: 0
                    scope.launch { runCatching { sendRaw(RemoteProto.buildRemotePingResponse(val1)) } }
                }
                40 -> { // remote_start -> powered on/off
                    val started = f.asMessage().firstOrNull { it.number == 1 }?.varint?.toInt() == 1
                    updateSnapshot(snapshot.copy(isOn = started))
                }
                50 -> { // remote_set_volume_level
                    val sub = f.asMessage()
                    val level = sub.firstOrNull { it.number == 4 }?.varint?.toInt() ?: snapshot.volumeLevel
                    val max = sub.firstOrNull { it.number == 5 }?.varint?.toInt() ?: snapshot.volumeMax
                    val muted = sub.firstOrNull { it.number == 6 }?.varint?.toInt() == 1
                    updateSnapshot(snapshot.copy(volumeLevel = level, volumeMax = max, isMuted = muted))
                }
                22 -> { // remote_ime_show_request / app info
                    val sub = f.asMessage()
                    val pkg = sub.firstOrNull { it.number == 2 }?.asString()
                    if (!pkg.isNullOrBlank()) {
                        updateSnapshot(snapshot.copy(currentApp = pkg))
                    }
                }
                21 -> { // remote_ime_key_inject -> app_info (field 1 -> field 2 package)
                    val appInfo = f.asMessage().firstOrNull { it.number == 1 }?.asMessage()
                    val pkg = appInfo?.firstOrNull { it.number == 2 }?.asString()
                    if (!pkg.isNullOrBlank()) {
                        updateSnapshot(snapshot.copy(currentApp = pkg))
                    }
                }
            }
        }
    }

    @Synchronized
    private fun sendRaw(payload: ByteArray) {
        val out = controlOut ?: throw IllegalStateException("Chưa kết nối Remote v2")
        RemoteProto.writeFramedMessage(out, payload)
    }

    suspend fun sendKey(keyCode: Int) = withContext(Dispatchers.IO) {
        sendRaw(RemoteProto.buildKeyInject(keyCode, 3))
    }

    suspend fun launchApp(appUrl: String) = withContext(Dispatchers.IO) {
        sendRaw(RemoteProto.buildAppLinkLaunch(appUrl))
    }

    suspend fun sendText(text: String) = withContext(Dispatchers.IO) {
        sendRaw(RemoteProto.buildImeBatchEdit(text))
    }

    fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        try { controlSocket?.close() } catch (_: Exception) {}
        controlSocket = null
        controlOut = null
        updateSnapshot(snapshot.copy(connected = false))
    }

    private fun updateSnapshot(next: StateSnapshot) {
        snapshot = next
        onStateUpdate(next)
    }
}
