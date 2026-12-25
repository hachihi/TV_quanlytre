package com.hachihi.remote.mirror

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings

object ScreenMirror {
    /** Mở thẳng danh sách TV của chức năng Cast / Smart View. @return false nếu máy không hỗ trợ mở trực tiếp. */
    fun openCastPicker(context: Context): Boolean = try {
        context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
