package com.pocket.tune.island

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class IslandPermission(val title: String) {
    ACCESSIBILITY("无障碍服务"),
    NOTIFICATION("通知读取权限"),
    BATTERY("电池无限制"),
    BLUETOOTH("蓝牙无权限")
}

internal object MusicIslandPlatform {
    private val connected = MutableStateFlow(false)
    val accessibilityConnected = connected.asStateFlow()

    // A restarted Activity may resume before the framework finishes rebinding the service.
    private var boundService: MusicIslandAccessibilityService? = null

    fun connected(service: MusicIslandAccessibilityService) {
        boundService = service
        connected.value = true
    }

    fun disconnected(service: MusicIslandAccessibilityService) {
        if (boundService !== service) return
        boundService = null
        connected.value = false
    }

    fun onAppVisible() {
        boundService?.refreshOnAppReturn()
    }

    fun frontCutout(view: android.view.View): android.graphics.Rect? {
        if (Build.VERSION.SDK_INT < 28) return null
        val cutout = view.rootWindowInsets?.displayCutout ?: return null
        return if (Build.VERSION.SDK_INT >= 29) cutout.boundingRectTop.takeUnless { it.isEmpty }
        else cutout.boundingRects.firstOrNull { !it.isEmpty && it.top < cutout.safeInsetTop }
    }

    private fun accessibilityGranted(context: Context): Boolean {
        val component = ComponentName(context, MusicIslandAccessibilityService::class.java)
        val enabled = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull()
        // The enabled list persists while the process and the system binding are being recreated.
        if (enabled != null) return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
        // Connection callbacks can lag a revocation; rely on Android for the grant, not our cached binding.
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
        return runCatching {
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
                val service = it.resolveInfo.serviceInfo
                ComponentName(service.packageName, service.name) == component
            }
        }.getOrDefault(false)
    }

    fun isGranted(context: Context, item: IslandPermission): Boolean = when (item) {
        IslandPermission.ACCESSIBILITY -> accessibilityGranted(context)
        IslandPermission.NOTIFICATION -> {
            if (Build.VERSION.SDK_INT >= 27) {
                context.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(
                    ComponentName(context, MusicIslandNotificationListener::class.java)
                ) == true
            } else {
                context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
            }
        }
        IslandPermission.BATTERY -> context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
        IslandPermission.BLUETOOTH -> Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun missingSystemPermissions(context: Context): List<IslandPermission> =
        IslandPermission.entries.filterNot { isGranted(context, it) }

    fun areAllSystemPermissionsGranted(context: Context): Boolean =
        missingSystemPermissions(context).isEmpty()

    fun open(context: Context, item: IslandPermission): Boolean {
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
        val candidates = when (item) {
            IslandPermission.ACCESSIBILITY -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            IslandPermission.NOTIFICATION -> {
                val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                if (Build.VERSION.SDK_INT >= 30) listOf(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        ComponentName(context, MusicIslandNotificationListener::class.java).flattenToString()
                    ), list
                ) else listOf(list)
            }
            IslandPermission.BATTERY -> buildList {
                if (!isGranted(context, item)) add(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + context.packageName)))
                add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                add(appDetails)
            }
            IslandPermission.BLUETOOTH -> listOf(appDetails, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
        return candidates.any { intent ->
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
    }

    fun readPower(context: Context): IslandDevicePower {
        val battery = context.getSystemService(BatteryManager::class.java)
        val power = context.getSystemService(PowerManager::class.java)
        return IslandDevicePower(
            percent = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1,
            charging = battery?.isCharging == true,
            systemSaver = power?.isPowerSaveMode == true
        )
    }

    fun connectedAudioName(context: Context): String? {
        if (!isGranted(context, IslandPermission.BLUETOOTH)) return null
        val manager = context.getSystemService(AudioManager::class.java) ?: return null
        return runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_HEARING_AID
            }?.productName?.toString()?.takeIf(String::isNotBlank)
        }.getOrNull()
    }
}
