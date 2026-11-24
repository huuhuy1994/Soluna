package com.soluna.weather.util

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

data class InstalledClockApp(
    val packageName: String,
    val label: String
)

object ClockAppHelper {

    private val knownClockPackages = listOf(
        "com.coloros.alarmclock",
        "com.oplus.alarmclock",
        "com.oneplus.deskclock",
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.miui.deskclock",
        "com.huawei.deskclock"
    )

    /**
     * Tạo Intent mở trực tiếp ứng dụng Đồng hồ hệ thống (vượt qua giới hạn implicit intent trên ColorOS / Android 14+).
     */
    fun buildClockLaunchIntent(context: Context, preferredPackage: String = ""): Intent {
        val pm = context.packageManager

        // 1. Ưu tiên ứng dụng người dùng tự chọn trong Cài đặt
        if (preferredPackage.isNotBlank()) {
            pm.getLaunchIntentForPackage(preferredPackage)?.let { launch ->
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launch
            }
        }

        // 2. Dò trực tiếp danh sách các gói Đồng hồ ColorOS / Android gốc
        for (pkg in knownClockPackages) {
            pm.getLaunchIntentForPackage(pkg)?.let { launch ->
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launch
            }
        }

        // 3. Tra cứu qua ACTION_SHOW_ALARMS rồi lấy launch intent tường minh theo package
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val resolved = pm.queryIntentActivities(alarmIntent, 0)
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            pm.getLaunchIntentForPackage(pkg)?.let { launch ->
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launch
            }
        }

        // 4. Fallback cuối cùng
        return Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Liệt kê các ứng dụng Đồng hồ / Báo thức (và các app phổ biến có thể gán khi bấm vào giờ).
     */
    fun getAvailableClockApps(context: Context): List<InstalledClockApp> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, InstalledClockApp>()

        for (pkg in knownClockPackages) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                val label = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                found[pkg] = InstalledClockApp(pkg, label)
            }
        }

        val alarmHandlers = pm.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
        for (ri in alarmHandlers) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg !in found && pm.getLaunchIntentForPackage(pkg) != null) {
                val label = ri.loadLabel(pm)?.toString() ?: pkg
                found[pkg] = InstalledClockApp(pkg, label)
            }
        }

        // Also include any launcher app whose name/package contains clock, alarm, deskclock, timer, calendar
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val allLauncher = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
        for (ri in allLauncher) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || pkg in found) continue
            val label = ri.loadLabel(pm)?.toString() ?: pkg
            val lower = "${pkg.lowercase()} ${label.lowercase()}"
            if (lower.contains("clock") || lower.contains("alarm") || lower.contains("đồng hồ") || lower.contains("báo thức") || lower.contains("calendar") || lower.contains("lịch")) {
                found[pkg] = InstalledClockApp(pkg, label)
            }
        }

        return found.values.toList()
    }

    fun getAppLabel(context: Context, packageName: String): String {
        if (packageName.isBlank()) return "Tự động (Đồng hồ hệ thống)"
        return runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
    }
}
