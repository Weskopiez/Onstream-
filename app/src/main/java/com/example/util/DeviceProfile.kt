package com.example.util

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build

data class TvBoxCapabilities(
    val primaryAbi: String = "armeabi-v7a",
    val isArmV7: Boolean = false,
    val isLowRamDevice: Boolean = false,
    val totalRamMb: Long = 0L,
    val isTvDevice: Boolean = false,
    val lowSpecRecommended: Boolean = false
)

object DeviceProfile {
    private const val PREFS_NAME = "onstream_device_prefs"
    private const val KEY_LOW_SPEC_OVERRIDE = "low_spec_mode_override"

    fun detect(context: Context): TvBoxCapabilities {
        val supportedAbis = Build.SUPPORTED_ABIS.toList()
        val primaryAbi = supportedAbis.firstOrNull().orEmpty().ifBlank { "armeabi-v7a" }
        val isArmV7 = Build.SUPPORTED_64_BIT_ABIS.isEmpty() &&
            supportedAbis.any {
                it.contains("armeabi-v7a", ignoreCase = true) ||
                    it.contains("armeabi", ignoreCase = true)
            }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = activityManager?.isLowRamDevice == true
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)
        val totalRamMb = (memoryInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)

        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTvDevice = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val recommended = isArmV7 || isLowRam || (totalRamMb in 1L..2300L)

        return TvBoxCapabilities(
            primaryAbi = primaryAbi,
            isArmV7 = isArmV7,
            isLowRamDevice = isLowRam,
            totalRamMb = totalRamMb,
            isTvDevice = isTvDevice,
            lowSpecRecommended = recommended
        )
    }

    fun isLowSpecModeEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_LOW_SPEC_OVERRIDE)) {
            prefs.getBoolean(KEY_LOW_SPEC_OVERRIDE, false)
        } else {
            detect(context).lowSpecRecommended
        }
    }

    fun setLowSpecModeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOW_SPEC_OVERRIDE, enabled)
            .apply()
    }
}
