package com.hachihi.remote.brands

import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Roku ECP: HTTP đơn giản, cổng 8060, không cần ghép nối. */
class RokuDriver(private val ip: String) : BrandDriver {
    override val brand = Brand.ROKU
    private fun post(path: String): BrandResult = runCatching {
        LanHttp.client.newCall(Request.Builder().url("http://$ip:8060$path").post(ByteArray(0).toRequestBody()).build())
            .execute().use { if (it.isSuccessful) BrandResult.Ok() else BrandResult.Fail("HTTP ${it.code}") }
    }.getOrElse { BrandResult.Fail(it.message ?: "lỗi mạng") }

    override suspend fun connect(credential: String?): BrandResult = io {
        runCatching {
            LanHttp.client.newCall(Request.Builder().url("http://$ip:8060/query/device-info").build()).execute()
                .use { if (it.isSuccessful) BrandResult.Ok() else BrandResult.Fail("HTTP ${it.code}") }
        }.getOrElse { BrandResult.Fail("Không thấy Roku (bật Control by mobile apps)") }
    }

    override suspend fun send(key: RemoteKey): BrandResult {
        val k = MAP[key] ?: return BrandResult.Fail("Roku không hỗ trợ phím này")
        return io { post("/keypress/$k") }
    }
    override fun close() {}

    private val MAP = mapOf(
        RemoteKey.POWER to "Power", RemoteKey.HOME to "Home", RemoteKey.BACK to "Back", RemoteKey.UP to "Up",
        RemoteKey.DOWN to "Down", RemoteKey.LEFT to "Left", RemoteKey.RIGHT to "Right", RemoteKey.OK to "Select",
        RemoteKey.MENU to "Info", RemoteKey.VOL_UP to "VolumeUp", RemoteKey.VOL_DOWN to "VolumeDown",
        RemoteKey.MUTE to "VolumeMute", RemoteKey.CH_UP to "ChannelUp", RemoteKey.CH_DOWN to "ChannelDown",
        RemoteKey.PLAY_PAUSE to "Play", RemoteKey.REWIND to "Rev", RemoteKey.FORWARD to "Fwd"
    )
}
