package com.hachihi.remote.brands

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

/** LG webOS: SSAP qua WebSocket (3001 wss, dự phòng 3000 ws). Phím điều hướng đi qua pointer socket. */
class LgDriver(private val ip: String) : BrandDriver {
    override val brand = Brand.LG
    private var main: WebSocket? = null
    private var pointer: WebSocket? = null
    private val pointerPath = CompletableDeferred<String?>()

    override suspend fun connect(credential: String?): BrandResult {
        for (url in listOf("wss://$ip:3001", "ws://$ip:3000")) {
            val r = tryConnect(url, credential)
            if (r !is BrandResult.Fail) return r
        }
        return BrandResult.Fail("Không kết nối được LG webOS (bật LG Connect Apps trên TV)")
    }

    private suspend fun tryConnect(url: String, key: String?): BrandResult {
        val done = CompletableDeferred<BrandResult>()
        val ws = LanHttp.client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val payload = JSONObject().put("forcePairing", false).put("pairingType", "PROMPT")
                    .put("manifest", JSONObject().put("manifestVersion", 1).put("permissions",
                        org.json.JSONArray(listOf("CONTROL_POWER", "CONTROL_AUDIO", "CONTROL_INPUT_TEXT",
                            "CONTROL_MOUSE_AND_KEYBOARD", "LAUNCH", "READ_RUNNING_APPS"))))
                if (!key.isNullOrBlank()) payload.put("client-key", key)
                webSocket.send(JSONObject().put("type", "register").put("id", "reg").put("payload", payload).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                val j = runCatching { JSONObject(text) }.getOrNull() ?: return
                val p = j.optJSONObject("payload")
                when (j.optString("type")) {
                    "registered" -> done.complete(BrandResult.Ok(p?.optString("client-key")))
                    "error" -> if (j.optString("id") == "ptr") pointerPath.complete(null)
                }
                if (j.optString("id") == "ptr" && p?.has("socketPath") == true) pointerPath.complete(p.getString("socketPath"))
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                done.complete(BrandResult.Fail(t.message ?: "lỗi"))
            }
        })
        // Chờ tối đa 30s để người dùng bấm Chấp nhận trên TV.
        val first = withTimeoutOrNull(30_000) { done.await() }
            ?: BrandResult.NeedsUserAction("Hãy chấp nhận kết nối trên màn hình TV")
        if (first is BrandResult.Ok) { main = ws; openPointer(ws) } else ws.close(1000, null)
        return first
    }

    private suspend fun openPointer(ws: WebSocket) {
        ws.send(JSONObject().put("type", "request").put("id", "ptr")
            .put("uri", "ssap://com.webos.service.networkinput/getPointerInputSocket").toString())
        val path = withTimeoutOrNull(4_000) { pointerPath.await() } ?: return
        pointer = LanHttp.client.newWebSocket(Request.Builder().url(path).build(), object : WebSocketListener() {})
    }

    private fun ssap(uri: String, payload: JSONObject? = null): BrandResult {
        val m = JSONObject().put("type", "request").put("id", "c${System.nanoTime()}").put("uri", uri)
        if (payload != null) m.put("payload", payload)
        return if (main?.send(m.toString()) == true) BrandResult.Ok() else BrandResult.Fail("Mất kết nối")
    }

    private fun button(name: String): BrandResult =
        if (pointer?.send("type:button\nname:$name\n\n") == true) BrandResult.Ok() else BrandResult.Fail("Pointer socket chưa sẵn sàng")

    override suspend fun send(key: RemoteKey): BrandResult {
        return when (key) {
            RemoteKey.POWER -> ssap("ssap://system/turnOff")
            RemoteKey.VOL_UP -> ssap("ssap://audio/volumeUp")
            RemoteKey.VOL_DOWN -> ssap("ssap://audio/volumeDown")
            RemoteKey.MUTE -> ssap("ssap://audio/setMute", JSONObject().put("mute", true))
            RemoteKey.CH_UP -> ssap("ssap://tv/channelUp")
            RemoteKey.CH_DOWN -> ssap("ssap://tv/channelDown")
            RemoteKey.PLAY_PAUSE -> ssap("ssap://media.controls/play")
            RemoteKey.REWIND -> ssap("ssap://media.controls/rewind")
            RemoteKey.FORWARD -> ssap("ssap://media.controls/fastForward")
            else -> {
                val name = BTN[key]
                if (name == null) BrandResult.Fail("LG không hỗ trợ phím này") else button(name)
            }
        }
    }

    override fun close() { pointer?.close(1000, null); main?.close(1000, null); pointer = null; main = null }

    private val BTN = mapOf(
        RemoteKey.HOME to "HOME", RemoteKey.BACK to "BACK", RemoteKey.UP to "UP", RemoteKey.DOWN to "DOWN",
        RemoteKey.LEFT to "LEFT", RemoteKey.RIGHT to "RIGHT", RemoteKey.OK to "ENTER", RemoteKey.MENU to "MENU",
        RemoteKey.N0 to "0", RemoteKey.N1 to "1", RemoteKey.N2 to "2", RemoteKey.N3 to "3", RemoteKey.N4 to "4",
        RemoteKey.N5 to "5", RemoteKey.N6 to "6", RemoteKey.N7 to "7", RemoteKey.N8 to "8", RemoteKey.N9 to "9"
    )
}
