package com.presetcam.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.presetcam.domain.ai.DeviceProfile
import org.tensorflow.lite.gpu.CompatibilityList

/** Reads what the phone can give an AI edit at this moment. */
class DeviceProfiler(private val context: Context) {
    private val gpuSupported: Boolean by lazy {
        runCatching {
            val list = CompatibilityList()
            try {
                list.isDelegateSupportedOnThisDevice
            } finally {
                list.close()
            }
        }.getOrDefault(false)
    }

    fun profile(): DeviceProfile {
        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return DeviceProfile(
            totalRamMb = (info.totalMem / MB).toInt(),
            availableRamMb = (info.availMem / MB).toInt(),
            lowRamDevice = am.isLowRamDevice,
            gpuDelegate = gpuSupported,
            supported64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
        )
    }

    private companion object {
        const val MB = 1024L * 1024L
    }
}
