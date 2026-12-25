package com.hachihi.remote.brands

import android.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

/** Samsung Tizen: WebSocket wss://ip:8002. Lần đầu TV hiện popup "Cho phép", trả về token để lưu. */
class SamsungDriver(private val ip: String) : BrandDriver {
    override val brand = Brand.SAMSUNG
    private var ws: WebSocket? = null

    override suspend fun connect(credential: String?): BrandResult {
        val name = Base64.encodeToString("HachihiRemote".toByteArray(), Base64.NO_WRAP)
        val tokenPart = if (credential.isNullOrBlank()) "" else "&token=$credential"
        val url = "wss://$ip:8002/api/v2/channels/samsung.remote.control?name=$name$tokenPart"
        val ready = CompletableDeferred<BrandResult>()
        ws = LanHttp.client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val j = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (j.optString("event")) {
                    "ms.channel.connect" ->
                        ready.complete(BrandResult.Ok(j.optJSONObject("data")?.optString("token")?.ifBlank { null } ?: credential))
                    "ms.channel.timeOut", "ms.error" ->
                        ready.complete(BrandResult.Fail("TV từ chối hoặc hết thời gian chờ"))
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                ready.complete(BrandResult.Fail(t.message ?: "Không kết nối được"))
            }
        })
        // Cho người dùng 30 giây bấm "Cho phép" trên TV.
        return withTimeoutOrNull(30_000) { ready.await() }
            ?: BrandResult.NeedsUserAction("Hãy bấm Cho phép trên màn hình TV")
    }

    override suspend fun send(key: RemoteKey): BrandResult {
        val s = ws ?: return BrandResult.Fail("Chưa kết nối")
        val code = KEYS[key] ?: return BrandResult.Fail("Samsung không hỗ trợ phím này")
        val msg = JSONObject().put("method", "ms.remote.control").put(
            "params", JSONObject().put("Cmd", "Click").put("DataOfCmd", code)
                .put("Option", "false").put("TypeOfRemote", "SendRemoteKey")
        )
        return if (s.send(msg.toString())) BrandResult.Ok() else BrandResult.Fail("Mất kết nối")
    }

    override fun close() { ws?.close(1000, null); ws = null }

    private val KEYS = mapOf(
        RemoteKey.POWER to "KEY_POWER", RemoteKey.HOME to "KEY_HOME", RemoteKey.BACK to "KEY_RETURN",
        RemoteKey.UP to "KEY_UP", RemoteKey.DOWN to "KEY_DOWN", RemoteKey.LEFT to "KEY_LEFT",
        RemoteKey.RIGHT to "KEY_RIGHT", RemoteKey.OK to "KEY_ENTER", RemoteKey.MENU to "KEY_MENU",
        RemoteKey.VOL_UP to "KEY_VOLUP", RemoteKey.VOL_DOWN to "KEY_VOLDOWN", RemoteKey.MUTE to "KEY_MUTE",
        RemoteKey.CH_UP to "KEY_CHUP", RemoteKey.CH_DOWN to "KEY_CHDOWN", RemoteKey.PLAY_PAUSE to "KEY_PLAY",
        RemoteKey.REWIND to "KEY_REWIND", RemoteKey.FORWARD to "KEY_FF",
        RemoteKey.N0 to "KEY_0", RemoteKey.N1 to "KEY_1", RemoteKey.N2 to "KEY_2", RemoteKey.N3 to "KEY_3",
        RemoteKey.N4 to "KEY_4", RemoteKey.N5 to "KEY_5", RemoteKey.N6 to "KEY_6", RemoteKey.N7 to "KEY_7",
        RemoteKey.N8 to "KEY_8", RemoteKey.N9 to "KEY_9"
    )
}
