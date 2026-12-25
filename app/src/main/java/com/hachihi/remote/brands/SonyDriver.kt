package com.hachihi.remote.brands

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Sony Bravia: IRCC-IP. Người dùng phải bật Settings > Network > IP Control > Pre-Shared Key
 * và nhập PSK vào app ([credential] = PSK). Mã IRCC cần kiểm tra trên TV thật.
 */
class SonyDriver(private val ip: String) : BrandDriver {
    override val brand = Brand.SONY
    private var psk: String = ""

    override suspend fun connect(credential: String?): BrandResult {
        // Mặc định PSK = 0000. Trên TV: Settings > Network > IP Control > Pre-Shared Key = 0000.
        psk = credential?.takeIf { it.isNotBlank() } ?: "0000"
        return BrandResult.Ok(null)
    }

    override suspend fun send(key: RemoteKey): BrandResult {
        val code = IRCC[key] ?: return BrandResult.Fail("Sony chưa hỗ trợ phím này")
        val xml = """<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:X_SendIRCC xmlns:u="urn:schemas-sony-com:service:IRCC:1"><IRCCCode>$code</IRCCCode></u:X_SendIRCC></s:Body></s:Envelope>"""
        return io {
            runCatching {
                val req = Request.Builder().url("http://$ip/sony/IRCC")
                    .header("X-Auth-PSK", psk)
                    .header("SOAPACTION", "\"urn:schemas-sony-com:service:IRCC:1#X_SendIRCC\"")
                    .post(xml.toRequestBody("text/xml; charset=UTF-8".toMediaType())).build()
                LanHttp.client.newCall(req).execute().use {
                    when (it.code) { 200 -> BrandResult.Ok(); 403 -> BrandResult.Fail("Sai PSK: đặt Pre-Shared Key = 0000 và bật IP Control trên TV"); else -> BrandResult.Fail("HTTP ${it.code}") }
                }
            }.getOrElse { BrandResult.Fail(it.message ?: "lỗi mạng") }
        }
    }
    override fun close() {}

    private val IRCC = mapOf(
        RemoteKey.POWER to "AAAAAQAAAAEAAAAVAw==", RemoteKey.VOL_UP to "AAAAAQAAAAEAAAASAw==",
        RemoteKey.VOL_DOWN to "AAAAAQAAAAEAAAATAw==", RemoteKey.MUTE to "AAAAAQAAAAEAAAAUAw==",
        RemoteKey.HOME to "AAAAAQAAAAEAAABgAw==", RemoteKey.UP to "AAAAAQAAAAEAAAB0Aw==",
        RemoteKey.DOWN to "AAAAAQAAAAEAAAB1Aw==", RemoteKey.LEFT to "AAAAAQAAAAEAAAA0Aw==",
        RemoteKey.RIGHT to "AAAAAQAAAAEAAAAzAw==", RemoteKey.OK to "AAAAAQAAAAEAAABlAw==",
        RemoteKey.BACK to "AAAAAgAAAJcAAAAjAw=="
    )
}
