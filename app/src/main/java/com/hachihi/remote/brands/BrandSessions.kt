package com.hachihi.remote.brands

import android.content.Context
import com.hachihi.remote.data.DeviceMode

/** Giữ phiên driver theo từng thiết bị và lưu token/key ghép nối (Samsung token, LG client-key, Sony PSK). */
class BrandSessions(context: Context) {
    private val prefs = context.getSharedPreferences("brand_credentials", Context.MODE_PRIVATE)
    private val sessions = mutableMapOf<Int, BrandDriver>()

    companion object {
        fun brandOf(mode: DeviceMode): Brand? = when (mode) {
            DeviceMode.SAMSUNG -> Brand.SAMSUNG
            DeviceMode.LG -> Brand.LG
            DeviceMode.ROKU -> Brand.ROKU
            DeviceMode.SONY -> Brand.SONY
            else -> null
        }

        /** Tên phím Android trong DeviceCatalog -> phím chuẩn. */
        val KEY_MAP: Map<String, RemoteKey> = mapOf(
            "POWER" to RemoteKey.POWER, "HOME" to RemoteKey.HOME, "BACK" to RemoteKey.BACK, "MENU" to RemoteKey.MENU,
            "DPAD_UP" to RemoteKey.UP, "DPAD_DOWN" to RemoteKey.DOWN, "DPAD_LEFT" to RemoteKey.LEFT,
            "DPAD_RIGHT" to RemoteKey.RIGHT, "DPAD_CENTER" to RemoteKey.OK,
            "VOLUME_UP" to RemoteKey.VOL_UP, "VOLUME_DOWN" to RemoteKey.VOL_DOWN, "VOLUME_MUTE" to RemoteKey.MUTE,
            "CHANNEL_UP" to RemoteKey.CH_UP, "CHANNEL_DOWN" to RemoteKey.CH_DOWN,
            "MEDIA_PLAY_PAUSE" to RemoteKey.PLAY_PAUSE, "MEDIA_REWIND" to RemoteKey.REWIND,
            "MEDIA_FAST_FORWARD" to RemoteKey.FORWARD,
            "KEYCODE_0" to RemoteKey.N0, "KEYCODE_1" to RemoteKey.N1, "KEYCODE_2" to RemoteKey.N2,
            "KEYCODE_3" to RemoteKey.N3, "KEYCODE_4" to RemoteKey.N4, "KEYCODE_5" to RemoteKey.N5,
            "KEYCODE_6" to RemoteKey.N6, "KEYCODE_7" to RemoteKey.N7, "KEYCODE_8" to RemoteKey.N8,
            "KEYCODE_9" to RemoteKey.N9
        )
    }

    /** Kết nối (hoặc dùng lại phiên). Credential mới được lưu tự động. */
    suspend fun ensure(id: Int, ip: String, brand: Brand): BrandResult {
        sessions[id]?.let { return BrandResult.Ok() }
        val driver = BrandDrivers.create(brand, ip) ?: return BrandResult.Fail("IP không thuộc mạng LAN riêng")
        val r = driver.connect(prefs.getString("cred_$id", null))
        if (r is BrandResult.Ok) {
            r.credential?.let { prefs.edit().putString("cred_$id", it).apply() }
            sessions[id] = driver
        } else driver.close()
        return r
    }

    suspend fun send(id: Int, keyName: String): BrandResult {
        val key = KEY_MAP[keyName] ?: return BrandResult.Fail("Hãng này chưa hỗ trợ phím $keyName")
        val d = sessions[id] ?: return BrandResult.Fail("Chưa kết nối")
        val r = d.send(key)
        if (r is BrandResult.Fail) drop(id) // lần sau tự kết nối lại
        return r
    }

    /** Dùng cho Sony: người dùng nhập PSK. */
    fun saveCredential(id: Int, value: String) = prefs.edit().putString("cred_$id", value).apply()

    fun drop(id: Int) { sessions.remove(id)?.close() }
    fun closeAll() { sessions.values.forEach { it.close() }; sessions.clear() }
}
