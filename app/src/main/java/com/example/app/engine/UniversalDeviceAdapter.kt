package com.example.app.engine
import android.os.Build

enum class DeviceVendor { SAMSUNG, XIAOMI, GENERIC_AOSP }

object UniversalDeviceAdapter {
    fun detectVendor(): DeviceVendor = when {
        Build.MANUFACTURER.lowercase().contains("samsung") -> DeviceVendor.SAMSUNG
        listOf("xiaomi", "redmi", "poco").any { Build.MANUFACTURER.lowercase().contains(it) } -> DeviceVendor.XIAOMI
        else -> DeviceVendor.GENERIC_AOSP
    }
    fun vendorDisplayName() = when (detectVendor()) {
        DeviceVendor.SAMSUNG -> "Samsung OneUI"
        DeviceVendor.XIAOMI -> "Xiaomi / HyperOS / MIUI"
        DeviceVendor.GENERIC_AOSP -> "${Build.MANUFACTURER} (Estándar AOSP)"
    }
    fun buildExclusiveModeCommands() = listOf("settings put secure night_display_activated 0", "settings put system blue_light_filter 0")
    fun buildVendorOptimizationCommand() = when (detectVendor()) {
        DeviceVendor.SAMSUNG -> "settings put system screen_mode_setting 0"
        DeviceVendor.XIAOMI -> "settings put system screen_optimize_mode 2"
        DeviceVendor.GENERIC_AOSP -> null
    }
}
