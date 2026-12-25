package com.hachihi.remote.mirror

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.Surface

enum class ScreenRotationMode { AUTO, LANDSCAPE, PORTRAIT }

/**
 * Đặt hướng xoay màn hình của điện thoại (áp dụng cho mọi app) để khi chiếu lên TV có thể
 * xoay ngang và lấp đầy màn hình TV. Cần quyền "Sửa đổi cài đặt hệ thống" do người dùng tự cấp.
 */
object RotationControl {
    fun canWrite(context: Context): Boolean = Settings.System.canWrite(context)

    /** Mở màn hình cấp quyền cho app. */
    fun requestPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** @return true nếu đã áp dụng; false nếu chưa có quyền hoặc máy từ chối. */
    fun apply(context: Context, mode: ScreenRotationMode): Boolean {
        if (!canWrite(context)) return false
        val resolver = context.contentResolver
        return try {
            when (mode) {
                ScreenRotationMode.AUTO ->
                    Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 1)
                ScreenRotationMode.LANDSCAPE -> {
                    Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(resolver, Settings.System.USER_ROTATION, Surface.ROTATION_90)
                }
                ScreenRotationMode.PORTRAIT -> {
                    Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(resolver, Settings.System.USER_ROTATION, Surface.ROTATION_0)
                }
            }
        } catch (_: SecurityException) {
            false
        }
    }
}
