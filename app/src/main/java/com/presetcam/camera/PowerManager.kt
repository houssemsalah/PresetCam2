package com.presetcam.camera

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import com.presetcam.diagnostics.DiagnosticsLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Battery and heat care while the camera runs: reads the thermal status and forecast, battery
 * level and battery saver every few seconds and publishes a [PowerPlan]. The viewfinder lowers
 * its rate and Smart Auto checks the scene less often before the phone throttles; photos and
 * video keep their full quality. Turned off in Backup, sharing and battery, only the warnings stay.
 */
class CameraPowerManager(context: Context, private val diagnostics: DiagnosticsLog) {
    private val power: android.os.PowerManager = context.getSystemService(android.os.PowerManager::class.java)
    private val battery: BatteryManager? = context.getSystemService(BatteryManager::class.java)
    private val governor = PowerGovernor(SystemClock.elapsedRealtime())
    private val _plan = MutableStateFlow(PowerPlan())
    val plan: StateFlow<PowerPlan> = _plan.asStateFlow()
    private val _reading = MutableStateFlow<PowerReading?>(null)

    /** The newest reading, for Backup, sharing and battery's status line. */
    val reading: StateFlow<PowerReading?> = _reading.asStateFlow()

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            publish()
        }

    @Volatile
    var recording: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            publish()
        }

    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.Default) {
            while (isActive) {
                sample()
                delay(POLL_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    /** Takes one reading now (also used by the settings screen). */
    @Synchronized
    fun sample(): PowerReading {
        val reading = read()
        _reading.value = reading
        val before = governor.level
        val after = governor.update(reading, SystemClock.elapsedRealtime())
        if (after != before) {
            diagnostics.event(TAG, "Power level $before -> $after (${governor.cause}): thermal=${reading.thermalStatus} headroom=${reading.headroom} battery=${reading.batteryPercent}%")
        }
        publish()
        return reading
    }

    private fun publish() {
        val reading = _reading.value ?: return
        _plan.value = PowerPolicy.plan(governor.level, governor.cause, reading, recording, enabled)
    }

    private fun read(): PowerReading {
        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            power.getThermalHeadroom(HEADROOM_FORECAST_SECONDS).takeIf { it.isFinite() && it >= 0f }
        } else {
            null
        }
        val percent = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..FULL_PERCENT }
        return PowerReading(
            thermalStatus = power.currentThermalStatus,
            headroom = headroom,
            batteryPercent = percent,
            charging = battery?.isCharging == true,
            batterySaver = power.isPowerSaveMode,
        )
    }

    private companion object {
        const val TAG = "PowerCare"
        /** getThermalHeadroom may answer NaN when asked more often than about once a second. */
        const val POLL_MS = 5_000L
        const val HEADROOM_FORECAST_SECONDS = 10
        const val FULL_PERCENT = 100
    }
}
