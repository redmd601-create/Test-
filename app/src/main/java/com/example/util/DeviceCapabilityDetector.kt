package com.example.util

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.WebView

data class DeviceCapability(
    val isLowEndDevice: Boolean,
    val totalRamMb: Long,
    val cpuCores: Int,
    val isLowRamFlag: Boolean
)

object DeviceCapabilityDetector {

    fun detect(context: Context): DeviceCapability {
        val cores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(4)
        val am = runCatching {
            context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        }.getOrNull()

        val isLowRamFlag = runCatching { am?.isLowRamDevice ?: false }.getOrDefault(false)
        val totalRamMb = runCatching {
            if (am == null) {
                0L
            } else {
                val memInfo = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memInfo)
                memInfo.totalMem / (1024L * 1024L)
            }
        }.getOrDefault(0L)

        val isLowEnd = evaluateLowEndDevice(
            totalRamMb = totalRamMb,
            cpuCores = cores,
            isLowRamFlag = isLowRamFlag
        )

        return DeviceCapability(
            isLowEndDevice = isLowEnd,
            totalRamMb = totalRamMb,
            cpuCores = cores,
            isLowRamFlag = isLowRamFlag
        )
    }

    fun evaluateLowEndDevice(
        totalRamMb: Long,
        cpuCores: Int,
        isLowRamFlag: Boolean,
        slowStartupMs: Long = 0L
    ): Boolean {
        if (isLowRamFlag) return true
        if (totalRamMb in 1L..4200L) return true
        if (cpuCores in 1..4) return true
        if (slowStartupMs >= 650L) return true
        return false
    }

    fun hasPictureInPictureSupport(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        }.getOrDefault(false)
    }

    fun isWebViewAvailable(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WebView.getCurrentWebViewPackage() != null
            } else {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_WEBVIEW)
            }
        }.getOrDefault(false)
    }
}
