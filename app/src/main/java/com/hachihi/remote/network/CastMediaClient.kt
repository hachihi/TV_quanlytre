package com.hachihi.remote.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Lightweight Google Cast v2 TLS client (port 8009) using CastMessage protobuf wire format.
 * Launches the Default Media Receiver (CC1AD845) and controls media playback directly over LAN.
 */
object CastMediaClient {
    private const val CAST_PORT = 8009
    private const val DEFAULT_RECEIVER_APP = "CC1AD845"
    private const val NS_CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
    private const val NS_HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
    private const val NS_RECEIVER = "urn:x-cast:com.google.cast.receiver"
    private const val NS_MEDIA = "urn:x-cast:com.google.cast.media"

    private val reqId = AtomicInteger(1)

    private fun createTrustAllSocket(ip: String, port: Int): SSLSocket {
        val tm = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(c: Array<X509Certificate>, t: String) {}
            override fun checkServerTrusted(c: Array<X509Certificate>, t: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, tm, SecureRandom())
        val socket = ctx.socketFactory.createSocket() as SSLSocket
        socket.soTimeout = 10_000
        socket.connect(InetSocketAddress(ip, port), 8_000)
        socket.startHandshake()
        return socket
    }

    private fun sendCastMessage(out: DataOutputStream, dest: String, namespace: String, payloadUtf8: String) {
        val msg = RemoteProto.ProtoWriter().apply {
            writeIntField(1, 0) // CASTV2_1_0
            writeStringField(2, "sender-0")
            writeStringField(3, dest)
            writeStringField(4, namespace)
            writeIntField(5, 0) // STRING
            writeStringField(6, payloadUtf8)
        }.toByteArray()
        out.writeInt(msg.size)
        out.write(msg)
        out.flush()
    }

    private fun readCastMessage(input: DataInputStream): Pair<String, String> {
        val len = input.readInt()
        if (len <= 0 || len > 524_288) throw IllegalStateException("Cast frame invalid: $len")
        val buf = ByteArray(len)
        input.readFully(buf)
        val fields = RemoteProto.parseFields(buf)
        val ns = fields.firstOrNull { it.number == 4 }?.asString().orEmpty()
        val payload = fields.firstOrNull { it.number == 6 }?.asString().orEmpty()
        return ns to payload
    }

    private fun connectAndFindSession(
        ip: String,
        port: Int,
        input: DataInputStream,
        out: DataOutputStream,
        launchIfMissing: Boolean
    ): String {
        sendCastMessage(out, "receiver-0", NS_CONNECTION, """{"type":"CONNECT"}""")
        sendCastMessage(out, "receiver-0", NS_RECEIVER, """{"type":"GET_STATUS","requestId":${reqId.getAndIncrement()}}""")
        val deadline = System.currentTimeMillis() + 9_000
        var launched = false
        while (System.currentTimeMillis() < deadline) {
            val (ns, payload) = readCastMessage(input)
            if (ns == NS_HEARTBEAT && payload.contains("PING")) {
                sendCastMessage(out, "receiver-0", NS_HEARTBEAT, """{"type":"PONG"}""")
                continue
            }
            if (ns == NS_RECEIVER && payload.contains("RECEIVER_STATUS")) {
                val j = JSONObject(payload)
                val status = j.optJSONObject("status")
                val apps = status?.optJSONArray("applications")
                if (apps != null && apps.length() > 0) {
                    val app = apps.getJSONObject(0)
                    val appId = app.optString("appId")
                    val transportId = app.optString("transportId")
                    if (transportId.isNotEmpty() && (!launchIfMissing || appId == DEFAULT_RECEIVER_APP)) {
                        return transportId
                    }
                }
                if (launchIfMissing && !launched) {
                    launched = true
                    sendCastMessage(
                        out, "receiver-0", NS_RECEIVER,
                        """{"type":"LAUNCH","appId":"$DEFAULT_RECEIVER_APP","requestId":${reqId.getAndIncrement()}}"""
                    )
                } else if (!launchIfMissing) {
                    throw IllegalStateException("TV chưa phát media nào")
                }
            }
        }
        throw IllegalStateException("Quá thời gian chờ Google Cast")
    }

    suspend fun castMedia(
        ip: String,
        port: Int = CAST_PORT,
        mediaUrl: String,
        mimeType: String,
        title: String = "hachihi.vn",
        subtitleUrl: String? = null
    ): String = withContext(Dispatchers.IO) {
        createTrustAllSocket(ip, port).use { socket ->
            val input = DataInputStream(socket.getInputStream())
            val out = DataOutputStream(socket.getOutputStream())
            val transportId = connectAndFindSession(ip, port, input, out, launchIfMissing = true)
            sendCastMessage(out, transportId, NS_CONNECTION, """{"type":"CONNECT"}""")

            val mediaObj = JSONObject().apply {
                put("contentId", mediaUrl)
                put("contentType", mimeType)
                put("streamType", "BUFFERED")
                put("metadata", JSONObject().apply {
                    put("type", 0)
                    put("metadataType", 0)
                    put("title", title)
                })
                if (!subtitleUrl.isNullOrBlank()) {
                    put("tracks", JSONArray().apply {
                        put(JSONObject().apply {
                            put("trackId", 1)
                            put("type", "TEXT")
                            put("trackContentId", subtitleUrl)
                            put("trackContentType", "text/vtt")
                            put("name", "Subtitles")
                            put("subtype", "SUBTITLES")
                        })
                    })
                }
            }
            val loadReq = JSONObject().apply {
                put("type", "LOAD")
                put("requestId", reqId.getAndIncrement())
                put("autoplay", true)
                put("media", mediaObj)
                if (!subtitleUrl.isNullOrBlank()) put("activeTrackIds", JSONArray().put(1))
            }
            sendCastMessage(out, transportId, NS_MEDIA, loadReq.toString())

            val deadline = System.currentTimeMillis() + 8_000
            while (System.currentTimeMillis() < deadline) {
                val (ns, payload) = readCastMessage(input)
                if (ns == NS_HEARTBEAT && payload.contains("PING")) {
                    sendCastMessage(out, "receiver-0", NS_HEARTBEAT, """{"type":"PONG"}""")
                    continue
                }
                if (ns == NS_MEDIA && payload.contains("MEDIA_STATUS")) {
                    if (payload.contains("PLAYING") || payload.contains("BUFFERING") || payload.contains("PAUSED")) {
                        return@withContext "Đang phát trên TV"
                    }
                    if (payload.contains("ERROR")) {
                        throw IllegalStateException("Box không phát được định dạng này hoặc không tải được file")
                    }
                }
            }
            delay(200)
            "Đã gửi (chưa xác nhận trên màn hình)"
        }
    }

    suspend fun control(ip: String, port: Int = CAST_PORT, action: String): String = withContext(Dispatchers.IO) {
        createTrustAllSocket(ip, port).use { socket ->
            val input = DataInputStream(socket.getInputStream())
            val out = DataOutputStream(socket.getOutputStream())
            if (action == "stop") {
                sendCastMessage(out, "receiver-0", NS_CONNECTION, """{"type":"CONNECT"}""")
                sendCastMessage(out, "receiver-0", NS_RECEIVER, """{"type":"STOP","requestId":${reqId.getAndIncrement()}}""")
                return@withContext "Đã dừng"
            }
            val transportId = connectAndFindSession(ip, port, input, out, launchIfMissing = false)
            sendCastMessage(out, transportId, NS_CONNECTION, """{"type":"CONNECT"}""")
            sendCastMessage(out, transportId, NS_MEDIA, """{"type":"GET_STATUS","requestId":${reqId.getAndIncrement()}}""")
            val deadline = System.currentTimeMillis() + 5_000
            var mediaSessionId = 0L
            var playerState = "PLAYING"
            var currentTime = 0.0
            while (System.currentTimeMillis() < deadline) {
                val (ns, payload) = readCastMessage(input)
                if (ns == NS_MEDIA && payload.contains("MEDIA_STATUS")) {
                    val arr = JSONObject(payload).optJSONArray("status")
                    if (arr != null && arr.length() > 0) {
                        val s = arr.getJSONObject(0)
                        mediaSessionId = s.optLong("mediaSessionId", 0L)
                        playerState = s.optString("playerState", "PLAYING")
                        currentTime = s.optDouble("currentTime", 0.0)
                        break
                    }
                }
            }
            if (mediaSessionId == 0L) throw IllegalStateException("Chưa có phiên media đang phát")
            val cmd = when (action) {
                "toggle" -> JSONObject().apply {
                    put("type", if (playerState == "PAUSED") "PLAY" else "PAUSE")
                    put("mediaSessionId", mediaSessionId)
                    put("requestId", reqId.getAndIncrement())
                }
                "back", "next" -> JSONObject().apply {
                    put("type", "SEEK")
                    put("mediaSessionId", mediaSessionId)
                    put("currentTime", (currentTime + if (action == "next") 30.0 else -30.0).coerceAtLeast(0.0))
                    put("requestId", reqId.getAndIncrement())
                }
                else -> throw IllegalArgumentException("Lệnh Cast không hợp lệ")
            }
            sendCastMessage(out, transportId, NS_MEDIA, cmd.toString())
            "Đã gửi"
        }
    }
}
