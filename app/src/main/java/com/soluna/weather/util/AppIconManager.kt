package com.soluna.weather.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.soluna.weather.data.model.AppIconVariant

object AppIconManager {

    private val aliasMap = mapOf(
        AppIconVariant.DEFAULT to "com.soluna.weather.LauncherDefault",
        AppIconVariant.DARK to "com.soluna.weather.LauncherDark",
        AppIconVariant.FROSTED to "com.soluna.weather.LauncherFrosted"
    )

    fun applyIconVariant(context: Context, variant: AppIconVariant) {
        val pm = context.packageManager
        // Bật biểu tượng mới trước rồi mới tắt cái cũ, để không có lúc nào app biến mất khỏi launcher
        aliasMap.entries.sortedByDescending { it.key == variant }.forEach { (key, className) ->
            val state = if (key == variant) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(context, className),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
