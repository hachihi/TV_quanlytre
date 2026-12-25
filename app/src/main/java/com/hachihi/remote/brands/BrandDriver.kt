package com.hachihi.remote.brands

import com.hachihi.remote.data.LanUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** Phím chuẩn dùng chung cho mọi hãng; mỗi driver tự ánh xạ sang mã riêng. */
enum class RemoteKey {
    POWER, HOME, BACK, UP, DOWN, LEFT, RIGHT, OK, MENU,
    VOL_UP, VOL_DOWN, MUTE, CH_UP, CH_DOWN, PLAY_PAUSE, REWIND, FORWARD,
    N0, N1, N2, N3, N4, N5, N6, N7, N8, N9
}

enum class Brand(val label: String, val defaultPort: Int) {
    SAMSUNG("Samsung (Tizen)", 8002),
    LG("LG (webOS)", 3001),
    ROKU("Roku", 8060),
    SONY("Sony Bravia", 80)
}

/** Kết quả kết nối: cần ghép nối bằng popup trên TV, hoặc lưu được credential. */
sealed class BrandResult {
    data class Ok(val credential: String? = null) : BrandResult()
    data class NeedsUserAction(val message: String) : BrandResult()
    data class Fail(val reason: String) : BrandResult()
}

interface BrandDriver {
    val brand: Brand
    /** [credential]: token (Samsung) / client-key (LG) / PSK (Sony), lưu lại sau lần ghép nối đầu. */
    suspend fun connect(credential: String?): BrandResult
    suspend fun send(key: RemoteKey): BrandResult
    fun close()
}

object BrandDrivers {
    fun create(brand: Brand, ip: String): BrandDriver? {
        // Chỉ cho phép IP LAN riêng: app không bao giờ nói chuyện với internet.
        if (!LanUtils.isPrivateIpv4(ip)) return null
        return when (brand) {
            Brand.SAMSUNG -> SamsungDriver(ip)
            Brand.LG -> LgDriver(ip)
            Brand.ROKU -> RokuDriver(ip)
            Brand.SONY -> SonyDriver(ip)
        }
    }
}

/** TV dùng chứng chỉ tự ký nên phải bỏ kiểm tra CA, nhưng CHỈ dùng cho IP LAN đã lọc ở trên. */
internal object LanHttp {
    private val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(c: Array<X509Certificate>, a: String) {}
        override fun checkServerTrusted(c: Array<X509Certificate>, a: String) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
    val client: OkHttpClient by lazy {
        val ctx = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }
        OkHttpClient.Builder()
            .sslSocketFactory(ctx.socketFactory, trustAll)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
}

internal suspend inline fun <T> io(crossinline block: () -> T): T = withContext(Dispatchers.IO) { block() }
