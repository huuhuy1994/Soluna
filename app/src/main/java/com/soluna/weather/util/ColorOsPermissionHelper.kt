package com.soluna.weather.util

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class PermissionChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    /** null = hệ thống không cho app biết trạng thái (ColorOS tự khởi chạy), nên không báo sai là "chưa cấp". */
    val isGranted: Boolean?,
    val actionLabel: String
)

object ColorOsPermissionHelper {

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun getChecklist(context: Context): List<PermissionChecklistItem> {
        return listOf(
            PermissionChecklistItem(
                id = "battery",
                title = "Không tối ưu pin",
                subtitle = "Để máy không dừng cập nhật widget khi tắt màn hình",
                isGranted = isBatteryOptimizationIgnored(context),
                actionLabel = "Cho phép"
            ),
            PermissionChecklistItem(
                id = "autolaunch",
                title = "Tự khởi chạy",
                subtitle = "Để widget chạy lại sau khi khởi động máy",
                isGranted = null,
                actionLabel = "Mở cài đặt"
            ),
            PermissionChecklistItem(
                id = "location",
                title = "Vị trí",
                subtitle = "Để có dự báo đúng phường, quận bạn đang ở",
                isGranted = LocationHelper.hasLocationPermission(context),
                actionLabel = "Cho phép"
            ),
            PermissionChecklistItem(
                id = "notification",
                title = "Thông báo",
                subtitle = "Để nhắc sự kiện và báo trước khi mưa",
                isGranted = hasNotificationPermission(context),
                actionLabel = "Cho phép"
            )
        )
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(directIntent) }.onFailure {
            openAppDetails(context)
        }
    }

    fun openColorOsAutoLaunch(context: Context) {
        val candidates = listOf(
            ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity")
        )
        for (comp in candidates) {
            val intent = Intent().apply {
                component = comp
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
        openAppDetails(context)
    }

    fun openAppDetails(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
