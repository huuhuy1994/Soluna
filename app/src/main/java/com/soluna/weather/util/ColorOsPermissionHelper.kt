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
    val isGranted: Boolean,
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
                title = "Không tối ưu hóa pin",
                subtitle = "Ngăn ColorOS đóng băng tiến trình cập nhật widget ở chế độ nền",
                isGranted = isBatteryOptimizationIgnored(context),
                actionLabel = "Cấp quyền"
            ),
            PermissionChecklistItem(
                id = "autolaunch",
                title = "Tự khởi chạy (Auto-launch ColorOS)",
                subtitle = "Cho phép Soluna tự khôi phục widget sau khi khởi động lại máy",
                isGranted = false,
                actionLabel = "Mở ColorOS"
            ),
            PermissionChecklistItem(
                id = "location",
                title = "Quyền vị trí (GPS)",
                subtitle = "Cập nhật thời tiết tự động theo quận/huyện bạn đang di chuyển",
                isGranted = LocationHelper.hasLocationPermission(context),
                actionLabel = "Cấp quyền"
            ),
            PermissionChecklistItem(
                id = "notification",
                title = "Thông báo cảnh báo sớm",
                subtitle = "Nhắc mưa to, gió lạnh, AQI xấu cô đọng cho màn hình khóa & đồng hồ",
                isGranted = hasNotificationPermission(context),
                actionLabel = "Cấp quyền"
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
        context.startActivity(intent)
    }
}
