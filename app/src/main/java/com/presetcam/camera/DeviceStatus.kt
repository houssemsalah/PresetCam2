package com.presetcam.camera

import android.content.Context
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.presetcam.domain.PhotoFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor

/**
 * Thermal pressure as Android reports it (PowerManager.THERMAL_STATUS_*), in plain words. A warm
 * phone (MODERATE) gets no viewfinder note: it is reached in ordinary use, Android shows its own,
 * and PresetCam only eases the viewfinder there (PowerPolicy's SAVING); it speaks up from SEVERE.
 */
enum class ThermalLevel(val warning: String?) {
    NORMAL(null),
    LIGHT(null),
    MODERATE(null),
    SEVERE("Phone is hot: recording may stop and the flash is limited"),
    CRITICAL("Phone is too hot: the camera may close to protect it"),
}

/** Free storage and an estimate of how many more photos fit. */
data class StorageState(val freeBytes: Long, val shotsRemaining: Long) {
    val low: Boolean get() = freeBytes < LOW_BYTES

    companion object {
        const val LOW_BYTES: Long = 500L * 1024 * 1024
    }
}

/**
 * Device facts the viewfinder shows: thermal status (PowerManager listener) and free storage.
 * Photo sizes are typical sizes for 12 MP captures, so "shots remaining" is labelled an estimate.
 */
class DeviceStatus(context: Context, private val executor: Executor) {
    private val power: PowerManager = context.getSystemService(PowerManager::class.java)
    private val _thermal = MutableStateFlow(toLevel(power.currentThermalStatus))
    val thermal: StateFlow<ThermalLevel> = _thermal.asStateFlow()
    private val _status = MutableStateFlow(power.currentThermalStatus)

    /** Android's own thermal status (PowerManager.THERMAL_STATUS_*), for decisions finer than [thermal]. */
    val status: StateFlow<Int> = _status.asStateFlow()
    private val listener = PowerManager.OnThermalStatusChangedListener { status ->
        _status.value = status
        _thermal.value = toLevel(status)
    }
    private var listening = false

    fun start() {
        if (listening) return
        power.addThermalStatusListener(executor, listener)
        listening = true
    }

    fun stop() {
        if (!listening) return
        power.removeThermalStatusListener(listener)
        listening = false
    }

    fun storage(format: PhotoFormat): StorageState {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val free = stat.availableBytes
        return StorageState(free, free / bytesPerShot(format))
    }

    private fun toLevel(status: Int): ThermalLevel = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NORMAL
        PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
        PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
        else -> ThermalLevel.CRITICAL
    }

    companion object {
        private const val JPEG_BYTES: Long = 5L * 1024 * 1024
        private const val RAW_BYTES: Long = 24L * 1024 * 1024

        fun bytesPerShot(format: PhotoFormat): Long = when (format) {
            PhotoFormat.JPEG -> JPEG_BYTES
            PhotoFormat.RAW -> RAW_BYTES
            PhotoFormat.RAW_JPEG -> RAW_BYTES + JPEG_BYTES
        }
    }
}
