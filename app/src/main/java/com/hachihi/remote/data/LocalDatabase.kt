package com.hachihi.remote.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class LocalDatabase(private val context: Context) : SQLiteOpenHelper(context, "hachihi_remote.db", null, 1) {

    private val prefs = context.getSharedPreferences("hachihi_prefs", Context.MODE_PRIVATE)
    private var wrongPinAttempts = 0
    private var pinLockoutUntilMillis = 0L

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS devices(
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                ip TEXT UNIQUE NOT NULL,
                mode TEXT NOT NULL,
                port INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS device_seq(
                singleton INTEGER PRIMARY KEY CHECK(singleton=1),
                last_id INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("INSERT OR IGNORE INTO device_seq(singleton, last_id) VALUES(1, 0)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS logs(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                time TEXT NOT NULL,
                device TEXT NOT NULL,
                action TEXT NOT NULL,
                result TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS shortcuts(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                app TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS schedules(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                time TEXT NOT NULL,
                days TEXT NOT NULL,
                date TEXT NOT NULL DEFAULT '',
                action TEXT NOT NULL,
                targets TEXT NOT NULL DEFAULT '[]',
                last_run TEXT NOT NULL DEFAULT '',
                result TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tcl_keys(
                device INTEGER NOT NULL,
                key_name TEXT NOT NULL,
                result TEXT NOT NULL,
                ts TEXT NOT NULL,
                PRIMARY KEY(device, key_name)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tcl_diag(
                device INTEGER NOT NULL,
                ts TEXT NOT NULL,
                data TEXT NOT NULL
            )
            """.trimIndent()
        )
        // Seed default shortcuts matching tinhnang.py
        db.execSQL("INSERT INTO shortcuts(name, app) VALUES('YouTube', 'https://www.youtube.com')")
        db.execSQL("INSERT INTO shortcuts(name, app) VALUES('Netflix', 'https://www.netflix.com/title')")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial version
    }

    fun utcNow(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun localNow(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    }

    // ---- Devices (with non-reusing device_seq IDs) ----
    @Synchronized
    fun getDevices(): List<TvDevice> {
        val out = mutableListOf<TvDevice>()
        readableDatabase.rawQuery("SELECT id, name, ip, mode, port FROM devices ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                val mode = DeviceMode.fromId(c.getString(3))
                out.add(
                    TvDevice(
                        id = c.getInt(0),
                        name = c.getString(1),
                        ip = c.getString(2),
                        mode = mode,
                        port = c.getInt(4)
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun upsertDevice(name: String, ip: String, mode: DeviceMode, port: Int): TvDevice {
        val cleanIp = ip.trim()
        require(LanUtils.isPrivateIpv4(cleanIp)) { "Chỉ hỗ trợ IPv4 LAN riêng" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            var existingId: Int? = null
            db.rawQuery("SELECT id, mode FROM devices WHERE ip=?", arrayOf(cleanIp)).use { c ->
                if (c.moveToFirst()) existingId = c.getInt(0)
            }
            val finalId = if (existingId != null) {
                val cv = ContentValues().apply {
                    put("name", name.trim().ifEmpty { "Thiết bị" }.take(80))
                    put("mode", mode.id)
                    put("port", port.coerceIn(1, 65535))
                }
                db.update("devices", cv, "id=?", arrayOf(existingId.toString()))
                existingId!!
            } else {
                db.execSQL("UPDATE device_seq SET last_id = last_id + 1 WHERE singleton = 1")
                val nextId = db.rawQuery("SELECT last_id FROM device_seq WHERE singleton = 1", null).use { c ->
                    c.moveToFirst(); c.getInt(0)
                }
                val cv = ContentValues().apply {
                    put("id", nextId)
                    put("name", name.trim().ifEmpty { "Thiết bị" }.take(80))
                    put("ip", cleanIp)
                    put("mode", mode.id)
                    put("port", port.coerceIn(1, 65535))
                }
                db.insertOrThrow("devices", null, cv)
                nextId
            }
            db.setTransactionSuccessful()
            return TvDevice(finalId, name.trim().ifEmpty { "Thiết bị" }.take(80), cleanIp, mode, port.coerceIn(1, 65535))
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun updateDevice(id: Int, name: String, ip: String, mode: DeviceMode, port: Int) {
        val cleanIp = ip.trim()
        require(LanUtils.isPrivateIpv4(cleanIp)) { "Chỉ hỗ trợ IPv4 LAN riêng" }
        val cv = ContentValues().apply {
            put("name", name.trim().ifEmpty { "Thiết bị" }.take(80))
            put("ip", cleanIp)
            put("mode", mode.id)
            put("port", port.coerceIn(1, 65535))
        }
        writableDatabase.update("devices", cv, "id=?", arrayOf(id.toString()))
    }

    @Synchronized
    fun deleteDevice(id: Int) {
        writableDatabase.delete("devices", "id=?", arrayOf(id.toString()))
    }

    // ---- Logs ----
    @Synchronized
    fun addLog(device: String, action: String, result: String) {
        val cv = ContentValues().apply {
            put("time", utcNow())
            put("device", device.take(80))
            put("action", action.take(80))
            put("result", result.take(300))
        }
        writableDatabase.insert("logs", null, cv)
        // Keep last 500 log rows
        writableDatabase.execSQL(
            "DELETE FROM logs WHERE id NOT IN (SELECT id FROM logs ORDER BY id DESC LIMIT 500)"
        )
    }

    @Synchronized
    fun getLogs(limit: Int = 100): List<LogEntry> {
        val out = mutableListOf<LogEntry>()
        readableDatabase.rawQuery(
            "SELECT id, time, device, action, result FROM logs ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(LogEntry(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)))
            }
        }
        return out
    }

    // ---- Shortcuts ----
    @Synchronized
    fun getShortcuts(): List<AppShortcut> {
        val out = mutableListOf<AppShortcut>()
        readableDatabase.rawQuery("SELECT id, name, app FROM shortcuts ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                out.add(AppShortcut(c.getInt(0), c.getString(1), c.getString(2)))
            }
        }
        return out
    }

    @Synchronized
    fun addShortcut(name: String, appUrl: String) {
        val cv = ContentValues().apply {
            put("name", name.trim().take(30))
            put("app", appUrl.trim().take(250))
        }
        writableDatabase.insert("shortcuts", null, cv)
    }

    @Synchronized
    fun deleteShortcut(id: Int) {
        writableDatabase.delete("shortcuts", "id=?", arrayOf(id.toString()))
    }

    // ---- Schedules ----
    @Synchronized
    fun getSchedules(): List<ScheduleEntry> {
        val out = mutableListOf<ScheduleEntry>()
        readableDatabase.rawQuery(
            "SELECT id, time, days, date, action, targets, last_run, result FROM schedules ORDER BY time",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val arr = try { JSONArray(c.getString(5)) } catch (_: Exception) { JSONArray() }
                val ids = (0 until arr.length()).map { arr.getInt(it) }
                out.add(
                    ScheduleEntry(
                        id = c.getInt(0),
                        time = c.getString(1),
                        days = c.getString(2),
                        date = c.getString(3),
                        action = c.getString(4),
                        targetIds = ids,
                        lastRun = c.getString(6),
                        result = c.getString(7)
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun addSchedule(time: String, days: String, date: String, action: String, targetIds: List<Int>) {
        val cv = ContentValues().apply {
            put("time", time)
            put("days", days)
            put("date", date)
            put("action", action)
            put("targets", JSONArray(targetIds).toString())
            put("last_run", "")
            put("result", "")
        }
        writableDatabase.insert("schedules", null, cv)
    }

    @Synchronized
    fun updateScheduleResult(id: Int, lastRun: String, result: String) {
        val cv = ContentValues().apply {
            put("last_run", lastRun)
            put("result", result.take(200))
        }
        writableDatabase.update("schedules", cv, "id=?", arrayOf(id.toString()))
    }

    @Synchronized
    fun deleteSchedule(id: Int) {
        writableDatabase.delete("schedules", "id=?", arrayOf(id.toString()))
    }

    // ---- TCL Diagnostic Lab ----
    @Synchronized
    fun getTclKeyResults(deviceId: Int): Map<String, Pair<String, String>> {
        val out = mutableMapOf<String, Pair<String, String>>()
        readableDatabase.rawQuery(
            "SELECT key_name, result, ts FROM tcl_keys WHERE device=?",
            arrayOf(deviceId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out[c.getString(0)] = c.getString(1) to c.getString(2)
            }
        }
        return out
    }

    @Synchronized
    fun markTclKey(deviceId: Int, key: String, result: String) {
        val cv = ContentValues().apply {
            put("device", deviceId)
            put("key_name", key)
            put("result", result)
            put("ts", localNow())
        }
        writableDatabase.insertWithOnConflict("tcl_keys", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun saveTclDiagnosticJson(deviceId: Int, json: String) {
        val cv = ContentValues().apply {
            put("device", deviceId)
            put("ts", localNow())
            put("data", json)
        }
        writableDatabase.insert("tcl_diag", null, cv)
    }

    @Synchronized
    fun getLatestTclDiagnosticJson(deviceId: Int): Pair<String, String>? {
        readableDatabase.rawQuery(
            "SELECT ts, data FROM tcl_diag WHERE device=? ORDER BY ts DESC LIMIT 1",
            arrayOf(deviceId.toString())
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) to c.getString(1) else null
        }
    }

    // ---- Preferences ----
    fun loadPreferences(): AppPreferences {
        return AppPreferences(
            lang = AppLang.fromId(prefs.getString("lang", "vi") ?: "vi"),
            themeMode = ThemeMode.fromId(prefs.getString("theme", "day") ?: "day"),
            remoteSkin = RemoteSkin.fromId(prefs.getString("skin", "black") ?: "black"),
            remoteLayout = RemoteLayout.fromId(prefs.getString("layout", "auto") ?: "auto"),
            touchpadMode = prefs.getBoolean("touchpad", false),
            extraScanRanges = readStringList("extra_ranges"),
            selectedIds = readIntList("selected_ids"),
            favoriteIds = readIntList("fav_ids"),
            imageSlideSeconds = prefs.getInt("slide_sec", 10).coerceIn(3, 600),
            repeatQueue = prefs.getBoolean("repeat_q", false)
        )
    }

    fun savePreferences(p: AppPreferences) {
        prefs.edit()
            .putString("lang", p.lang.id)
            .putString("theme", p.themeMode.id)
            .putString("skin", p.remoteSkin.id)
            .putString("layout", p.remoteLayout.id)
            .putBoolean("touchpad", p.touchpadMode)
            .putString("extra_ranges", JSONArray(p.extraScanRanges).toString())
            .putString("selected_ids", JSONArray(p.selectedIds).toString())
            .putString("fav_ids", JSONArray(p.favoriteIds).toString())
            .putInt("slide_sec", p.imageSlideSeconds)
            .putBoolean("repeat_q", p.repeatQueue)
            .apply()
    }

    // ---- Groups, Channels, Scenes ----
    fun getGroups(): List<DeviceGroup> {
        val raw = prefs.getString("groups_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                val idsArr = o.optJSONArray("ids") ?: JSONArray()
                DeviceGroup(o.getString("name"), (0 until idsArr.length()).map { idsArr.getInt(it) })
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveGroups(groups: List<DeviceGroup>) {
        val arr = JSONArray()
        for (g in groups) {
            arr.put(JSONObject().apply {
                put("name", g.name)
                put("ids", JSONArray(g.ids))
            })
        }
        prefs.edit().putString("groups_json", arr.toString()).apply()
    }

    fun getChannels(): List<FavoriteChannel> {
        val raw = prefs.getString("channels_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FavoriteChannel(o.getString("id"), o.getString("name"), o.getString("number"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveChannels(list: List<FavoriteChannel>) {
        val arr = JSONArray()
        for (c in list) {
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("number", c.number)
            })
        }
        prefs.edit().putString("channels_json", arr.toString()).apply()
    }

    fun getScenes(): List<SceneAction> {
        val raw = prefs.getString("scenes_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SceneAction(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    appUrl = o.optString("appUrl", ""),
                    volumeDelta = o.optInt("volumeDelta", 0),
                    sleepMinutes = o.optInt("sleepMinutes", 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveScenes(list: List<SceneAction>) {
        val arr = JSONArray()
        for (s in list) {
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("appUrl", s.appUrl)
                put("volumeDelta", s.volumeDelta)
                put("sleepMinutes", s.sleepMinutes)
            })
        }
        prefs.edit().putString("scenes_json", arr.toString()).apply()
    }

    // ---- Parental Lock (PBKDF2-HMAC-SHA256) ----
    private fun hashPin(pin: String, saltHex: String): String {
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val spec = PBEKeySpec(pin.toCharArray(), salt, 65_536, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun getParentalLockState(): ParentalLockState {
        val raw = prefs.getString("parental_lock", null) ?: return ParentalLockState()
        return try {
            val o = JSONObject(raw)
            val on = o.optBoolean("on", false)
            val start = o.optString("start", "06:00")
            val end = o.optString("end", "21:00")
            val until = o.optLong("until", 0L)
            val hasPin = o.optString("hash", "").isNotEmpty()
            ParentalLockState(
                enabled = on,
                hasPin = hasPin,
                startTime = start,
                endTime = end,
                overrideUntilMillis = until,
                isLockedNow = computeIsLocked(on, start, end, until)
            )
        } catch (_: Exception) {
            ParentalLockState()
        }
    }

    private fun computeIsLocked(on: Boolean, start: String, end: String, overrideUntil: Long): Boolean {
        if (!on || System.currentTimeMillis() < overrideUntil) return false
        val cal = Calendar.getInstance()
        val now = "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        val allowed = if (start <= end) (now >= start && now < end) else (now >= start || now < end)
        return !allowed
    }

    fun updateParentalLock(pin: String, enabled: Boolean, start: String, end: String, extraMinutes: Int = 0): Result<ParentalLockState> {
        if (!Regex("^\\d{4,8}$").matches(pin)) {
            return Result.failure(IllegalArgumentException("Mã PIN phải gồm 4–8 chữ số"))
        }
        if (System.currentTimeMillis() < pinLockoutUntilMillis) {
            return Result.failure(IllegalStateException("Sai nhiều lần, vui lòng chờ 1 phút"))
        }
        val existingRaw = prefs.getString("parental_lock", null)
        val existingObj = existingRaw?.let { try { JSONObject(it) } catch (_: Exception) { null } }
        val saltHex = existingObj?.optString("salt", "")?.ifEmpty { null } ?: run {
            val salt = ByteArray(16)
            SecureRandom().nextBytes(salt)
            salt.joinToString("") { "%02x".format(it) }
        }
        val computed = hashPin(pin, saltHex)
        val savedHash = existingObj?.optString("hash", "") ?: ""
        if (savedHash.isNotEmpty() && !MessageDigest.isEqual(computed.toByteArray(), savedHash.toByteArray())) {
            wrongPinAttempts++
            if (wrongPinAttempts >= 5) {
                wrongPinAttempts = 0
                pinLockoutUntilMillis = System.currentTimeMillis() + 60_000L
            }
            return Result.failure(SecurityException("Sai mã PIN"))
        }
        wrongPinAttempts = 0
        val until = if (extraMinutes > 0) System.currentTimeMillis() + extraMinutes * 60_000L else 0L
        val saved = JSONObject().apply {
            put("salt", saltHex)
            put("hash", computed)
            put("on", enabled)
            put("start", start)
            put("end", end)
            put("until", until)
        }
        prefs.edit().putString("parental_lock", saved.toString()).apply()
        return Result.success(getParentalLockState())
    }

    private fun readStringList(key: String): List<String> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readIntList(key: String): List<Int> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getInt(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Exports non-secret configuration (devices, groups, shortcuts, schedules, channels, scenes, preferences).
     * Never exports pairing certificates, private keys, or parental lock PIN hashes.
     */
    @Synchronized
    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("schema", "hachihi-remote-backup-v1")
        root.put("exported_at_utc", utcNow())

        val prefsObj = JSONObject().apply {
            val p = loadPreferences()
            put("lang", p.lang.id)
            put("theme", p.themeMode.id)
            put("skin", p.remoteSkin.id)
            put("layout", p.remoteLayout.id)
            put("touchpad", p.touchpadMode)
            put("extra_ranges", JSONArray(p.extraScanRanges))
            put("slide_sec", p.imageSlideSeconds)
            put("repeat_q", p.repeatQueue)
        }
        root.put("preferences", prefsObj)

        val devArr = JSONArray()
        getDevices().forEach { d ->
            devArr.put(JSONObject().apply {
                put("name", d.name)
                put("ip", d.ip)
                put("mode", d.mode.id)
                put("port", d.port)
            })
        }
        root.put("devices", devArr)

        val scArr = JSONArray()
        getShortcuts().forEach { s ->
            scArr.put(JSONObject().apply {
                put("name", s.name)
                put("app", s.appUrl)
            })
        }
        root.put("shortcuts", scArr)

        val schArr = JSONArray()
        getSchedules().forEach { s ->
            schArr.put(JSONObject().apply {
                put("time", s.time)
                put("days", s.days)
                put("date", s.date)
                put("action", s.action)
                put("targets", JSONArray(s.targetIds))
            })
        }
        root.put("schedules", schArr)

        val chArr = JSONArray()
        getChannels().forEach { c ->
            chArr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("number", c.number)
            })
        }
        root.put("channels", chArr)

        val sceneArr = JSONArray()
        getScenes().forEach { s ->
            sceneArr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("appUrl", s.appUrl)
                put("volumeDelta", s.volumeDelta)
                put("sleepMinutes", s.sleepMinutes)
            })
        }
        root.put("scenes", sceneArr)

        val grpArr = JSONArray()
        getGroups().forEach { g ->
            grpArr.put(JSONObject().apply {
                put("name", g.name)
                put("ids", JSONArray(g.ids))
            })
        }
        root.put("groups", grpArr)

        return root.toString(2)
    }

    @Synchronized
    fun importBackupJson(raw: String): Result<String> = runCatching {
        val root = JSONObject(raw)
        require(root.optString("schema") == "hachihi-remote-backup-v1") {
            "Tệp sao lưu không đúng định dạng HACHIHI Remote"
        }

        var importedDevices = 0
        root.optJSONArray("devices")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ip = o.optString("ip").trim()
                if (!LanUtils.isPrivateIpv4(ip)) continue
                upsertDevice(
                    name = o.optString("name", "Thiết bị"),
                    ip = ip,
                    mode = DeviceMode.fromId(o.optString("mode", "remote")),
                    port = o.optInt("port", 6466)
                )
                importedDevices++
            }
        }

        root.optJSONObject("preferences")?.let { p ->
            val cur = loadPreferences()
            val extra = p.optJSONArray("extra_ranges")?.let { a ->
                (0 until a.length()).map { a.getString(it) }
            } ?: cur.extraScanRanges
            savePreferences(
                cur.copy(
                    lang = AppLang.fromId(p.optString("lang", cur.lang.id)),
                    themeMode = ThemeMode.fromId(p.optString("theme", cur.themeMode.id)),
                    remoteSkin = RemoteSkin.fromId(p.optString("skin", cur.remoteSkin.id)),
                    remoteLayout = RemoteLayout.fromId(p.optString("layout", cur.remoteLayout.id)),
                    touchpadMode = p.optBoolean("touchpad", cur.touchpadMode),
                    extraScanRanges = extra,
                    imageSlideSeconds = p.optInt("slide_sec", cur.imageSlideSeconds).coerceIn(3, 600),
                    repeatQueue = p.optBoolean("repeat_q", cur.repeatQueue)
                )
            )
        }

        root.optJSONArray("channels")?.let { arr ->
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FavoriteChannel(
                    id = o.optString("id", java.util.UUID.randomUUID().toString()),
                    name = o.optString("name").take(30),
                    number = o.optString("number").filter(Char::isDigit).take(4)
                )
            }.filter { it.name.isNotBlank() && it.number.isNotBlank() }
            saveChannels(list)
        }

        root.optJSONArray("scenes")?.let { arr ->
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SceneAction(
                    id = o.optString("id", java.util.UUID.randomUUID().toString()),
                    name = o.optString("name").take(30),
                    appUrl = o.optString("appUrl", "").take(280),
                    volumeDelta = o.optInt("volumeDelta", 0).coerceIn(-20, 20),
                    sleepMinutes = o.optInt("sleepMinutes", 0).coerceIn(0, 600)
                )
            }.filter { it.name.isNotBlank() }
            saveScenes(list)
        }

        var importedSchedules = 0
        root.optJSONArray("schedules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val t = o.optString("time")
                val act = o.optString("action")
                if (t.isBlank() || act.isBlank()) continue
                val targets = o.optJSONArray("targets")?.let { a ->
                    (0 until a.length()).map { a.getInt(it) }
                } ?: emptyList()
                addSchedule(t, o.optString("days"), o.optString("date"), act, targets)
                importedSchedules++
            }
        }

        "Đã khôi phục $importedDevices thiết bị, $importedSchedules lịch hẹn (ghép nối lại TV để bảo mật Keystore)"
    }

    // ---- Family TV Timer: Child Profiles ----
    fun getChildProfiles(): List<ChildProfile> {
        val raw = prefs.getString("family_child_profiles", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ttObj = o.optJSONObject("timetable")
                val timetable = mutableMapOf<Int, String>()
                if (ttObj != null) {
                    ttObj.keys().forEach { k ->
                        k.toIntOrNull()?.let { dayIdx ->
                            val v = ttObj.optString(k, "").trim()
                            if (v.isNotEmpty()) timetable[dayIdx] = v
                        }
                    }
                }
                ChildProfile(
                    id = o.optString("id", java.util.UUID.randomUUID().toString()),
                    name = o.optString("name", "Bé").ifBlank { "Bé" },
                    avatarId = o.optString("avatarId", "bunny"),
                    accentColorHex = o.optString("accentColorHex", "#FF9F68"),
                    isManuallyLocked = o.optBoolean("isManuallyLocked", false),
                    customMessage = o.optString("customMessage", ""),
                    dailyLimitMinutes = o.optInt("dailyLimitMinutes", 90).coerceIn(15, 360),
                    timetable = timetable
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveChildProfiles(profiles: List<ChildProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            val ttObj = JSONObject()
            p.timetable.forEach { (k, v) ->
                if (v.isNotBlank()) ttObj.put(k.toString(), v.trim().take(180))
            }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name.trim().ifEmpty { "Bé" }.take(30))
                put("avatarId", p.avatarId)
                put("accentColorHex", p.accentColorHex)
                put("isManuallyLocked", p.isManuallyLocked)
                put("customMessage", p.customMessage.trim().take(240))
                put("dailyLimitMinutes", p.dailyLimitMinutes.coerceIn(15, 360))
                put("timetable", ttObj)
            })
        }
        prefs.edit().putString("family_child_profiles", arr.toString()).apply()
    }

    // ---- Family TV Timer: Daily Watched Seconds (auto-resets each calendar day) ----
    fun getTodayWatchedSeconds(): Map<String, Int> {
        val todayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val savedDate = prefs.getString("family_watched_date", "")
        if (savedDate != todayKey) {
            return emptyMap()
        }
        val raw = prefs.getString("family_watched_map", "{}") ?: "{}"
        return try {
            val o = JSONObject(raw)
            val out = mutableMapOf<String, Int>()
            o.keys().forEach { k -> out[k] = o.optInt(k, 0).coerceAtLeast(0) }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveTodayWatchedSeconds(map: Map<String, Int>) {
        val todayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v.coerceAtLeast(0)) }
        prefs.edit()
            .putString("family_watched_date", todayKey)
            .putString("family_watched_map", o.toString())
            .apply()
    }

    // ---- Family TV Timer: Viewing Slots ----
    fun getViewingSlots(): List<ViewingSlot> {
        val raw = prefs.getString("family_viewing_slots", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val targetArr = o.optJSONArray("targets") ?: JSONArray()
                ViewingSlot(
                    id = o.optString("id", java.util.UUID.randomUUID().toString()),
                    childId = o.optString("childId", ""),
                    kidName = o.optString("kidName", "Bé").ifBlank { "Bé" },
                    label = o.optString("label", "Giờ xem TV"),
                    startTime = o.optString("startTime", "17:00"),
                    endTime = o.optString("endTime", "17:45"),
                    days = o.optString("days", "01234"),
                    enabled = o.optBoolean("enabled", true),
                    customMessage = o.optString("customMessage", ""),
                    targetDeviceIds = (0 until targetArr.length()).map { targetArr.getInt(it) }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveViewingSlots(slots: List<ViewingSlot>) {
        val arr = JSONArray()
        slots.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("childId", s.childId)
                put("kidName", s.kidName.trim().ifEmpty { "Bé" }.take(30))
                put("label", s.label.trim().take(50))
                put("startTime", s.startTime.take(5))
                put("endTime", s.endTime.take(5))
                put("days", s.days.filter { it in '0'..'6' })
                put("enabled", s.enabled)
                put("customMessage", s.customMessage.trim().take(240))
                put("targets", JSONArray(s.targetDeviceIds))
            })
        }
        prefs.edit().putString("family_viewing_slots", arr.toString()).apply()
    }

    // ---- Family TV Timer: Settings ----
    fun getFamilySettings(): FamilyTimerSettings {
        val raw = prefs.getString("family_settings_json", null) ?: return FamilyTimerSettings()
        return try {
            val o = JSONObject(raw)
            FamilyTimerSettings(
                warnBeforeMinutes = o.optInt("warnBeforeMinutes", 5).coerceIn(1, 15),
                warnOneMinuteEnabled = o.optBoolean("warnOneMinuteEnabled", true),
                chimeEnabled = o.optBoolean("chimeEnabled", true),
                autoPowerOff = o.optBoolean("autoPowerOff", true),
                messageTemplate = o.optString(
                    "messageTemplate",
                    FamilyTimerSettings.DEFAULT_MESSAGE_TEMPLATE
                ).ifBlank { FamilyTimerSettings.DEFAULT_MESSAGE_TEMPLATE },
                nextSlotTemplate = o.optString(
                    "nextSlotTemplate",
                    FamilyTimerSettings.DEFAULT_NEXT_SLOT_TEMPLATE
                ).ifBlank { FamilyTimerSettings.DEFAULT_NEXT_SLOT_TEMPLATE },
                parentsWatchingMode = o.optBoolean("parentsWatchingMode", false)
            )
        } catch (_: Exception) {
            FamilyTimerSettings()
        }
    }

    fun saveFamilySettings(s: FamilyTimerSettings) {
        val obj = JSONObject().apply {
            put("warnBeforeMinutes", s.warnBeforeMinutes.coerceIn(1, 15))
            put("warnOneMinuteEnabled", s.warnOneMinuteEnabled)
            put("chimeEnabled", s.chimeEnabled)
            put("autoPowerOff", s.autoPowerOff)
            put("messageTemplate", s.messageTemplate.trim().take(240))
            put("nextSlotTemplate", s.nextSlotTemplate.trim().take(240))
            put("parentsWatchingMode", s.parentsWatchingMode)
        }
        prefs.edit().putString("family_settings_json", obj.toString()).apply()
    }

    // ---- Family TV Timer: Extension (+10 min) ----
    fun getExtensionUntilMillis(): Long = prefs.getLong("family_ext_until", 0L)
    fun getExtensionStartMillis(): Long = prefs.getLong("family_ext_start", 0L)
    fun getExtensionKidName(): String = prefs.getString("family_ext_kid", "").orEmpty()
    fun getExtensionChildId(): String = prefs.getString("family_ext_child_id", "").orEmpty()

    fun setExtension(untilMillis: Long, startMillis: Long, kidName: String, childId: String = "") {
        prefs.edit()
            .putLong("family_ext_until", untilMillis)
            .putLong("family_ext_start", startMillis)
            .putString("family_ext_kid", kidName.trim().take(30))
            .putString("family_ext_child_id", childId)
            .apply()
    }

    fun clearExtension() {
        prefs.edit()
            .remove("family_ext_until")
            .remove("family_ext_start")
            .remove("family_ext_kid")
            .remove("family_ext_child_id")
            .apply()
    }

    // ---- Family TV Timer: Deduplication stamps for background alarms ----
    fun hasStampFired(key: String, stamp: String): Boolean =
        prefs.getString("family_stamp_$key", "") == stamp

    fun markStampFired(key: String, stamp: String) {
        prefs.edit().putString("family_stamp_$key", stamp).apply()
    }

    // ---- Family TV Timer: Pending "Hết giờ rồi!" Event ----
    fun setPendingTimeUpEvent(event: PendingTimeUpEvent) {
        val obj = JSONObject().apply {
            put("stamp", event.stamp)
            put("childId", event.childId)
            put("kidName", event.kidName)
            put("title", event.title)
            put("message", event.message)
            put("nextSlotText", event.nextSlotText)
            put("tvStatusNote", event.tvStatusNote)
            put("isManualLock", event.isManualLock)
            put("timetableTitle", event.timetableTitle)
            put("timetableSubjects", event.timetableSubjects)
        }
        prefs.edit().putString("family_pending_timeup", obj.toString()).apply()
    }

    fun getPendingTimeUpEvent(): PendingTimeUpEvent? {
        val raw = prefs.getString("family_pending_timeup", null) ?: return null
        return try {
            val o = JSONObject(raw)
            PendingTimeUpEvent(
                stamp = o.optString("stamp", ""),
                childId = o.optString("childId", ""),
                kidName = o.optString("kidName", "Bé"),
                title = o.optString("title", "Hết giờ xem rồi!"),
                message = o.optString("message", ""),
                nextSlotText = o.optString("nextSlotText", ""),
                tvStatusNote = o.optString("tvStatusNote", ""),
                isManualLock = o.optBoolean("isManualLock", false),
                timetableTitle = o.optString("timetableTitle", ""),
                timetableSubjects = o.optString("timetableSubjects", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearPendingTimeUpEvent() {
        prefs.edit().remove("family_pending_timeup").apply()
    }

    // ---- Simplified 4-digit Parent PIN helpers (uses PBKDF2-HMAC-SHA256) ----
    fun hasParentPin(): Boolean {
        val raw = prefs.getString("parental_lock", null) ?: return false
        return try {
            JSONObject(raw).optString("hash", "").isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    fun verifyParentPin(pin: String): Result<Boolean> {
        if (!hasParentPin()) return Result.success(true)
        if (!Regex("^\\d{4}$").matches(pin)) {
            return Result.failure(IllegalArgumentException("Mã PIN gồm đúng 4 chữ số"))
        }
        if (System.currentTimeMillis() < pinLockoutUntilMillis) {
            return Result.failure(IllegalStateException("Nhập sai nhiều lần, vui lòng chờ 1 phút"))
        }
        val existingRaw = prefs.getString("parental_lock", null) ?: return Result.success(true)
        val o = JSONObject(existingRaw)
        val saltHex = o.optString("salt", "")
        val savedHash = o.optString("hash", "")
        val computed = hashPin(pin, saltHex)
        return if (MessageDigest.isEqual(computed.toByteArray(), savedHash.toByteArray())) {
            wrongPinAttempts = 0
            Result.success(true)
        } else {
            wrongPinAttempts++
            if (wrongPinAttempts >= 5) {
                wrongPinAttempts = 0
                pinLockoutUntilMillis = System.currentTimeMillis() + 60_000L
            }
            Result.failure(SecurityException("Mã PIN chưa đúng, ba mẹ thử lại nhé"))
        }
    }

    fun setOrChangeParentPin(oldPin: String?, newPin: String): Result<Unit> {
        if (!Regex("^\\d{4}$").matches(newPin)) {
            return Result.failure(IllegalArgumentException("Mã PIN cần đúng 4 chữ số"))
        }
        if (hasParentPin()) {
            val check = verifyParentPin(oldPin.orEmpty())
            if (check.isFailure) return Result.failure(check.exceptionOrNull()!!)
        }
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hash = hashPin(newPin, saltHex)
        val existing = prefs.getString("parental_lock", null)?.let {
            try { JSONObject(it) } catch (_: Exception) { null }
        } ?: JSONObject()
        existing.put("salt", saltHex)
        existing.put("hash", hash)
        prefs.edit().putString("parental_lock", existing.toString()).apply()
        wrongPinAttempts = 0
        return Result.success(Unit)
    }

    fun clearParentPin(currentPin: String): Result<Unit> {
        val check = verifyParentPin(currentPin)
        if (check.isFailure) return Result.failure(check.exceptionOrNull()!!)
        prefs.edit().remove("parental_lock").apply()
        return Result.success(Unit)
    }
}

