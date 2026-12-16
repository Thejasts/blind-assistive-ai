package com.tevish.power

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager as AndroidPowerManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors device power state for adaptive behavior.
 *
 * Tracks:
 *   - Battery level and charging state
 *   - Power save mode
 *
 * Provides recommendations for frame rate adjustment.
 */
class PowerManager(context: Context) {

    companion object {
        private const val TAG = "PowerManager"
        private const val LOW_BATTERY_THRESHOLD = 20
        private const val CRITICAL_BATTERY_THRESHOLD = 10
    }

    enum class PowerState {
        NORMAL,
        LOW_BATTERY,
        CRITICAL_BATTERY,
        CHARGING
    }

    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? AndroidPowerManager

    private val _powerState = MutableStateFlow(PowerState.NORMAL)
    val powerState: StateFlow<PowerState> = _powerState.asStateFlow()

    private val _batteryPercent = MutableStateFlow(100)
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    /**
     * Update power state. Call periodically (e.g., every 30s).
     */
    fun update() {
        try {
            val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            val isCharging = try {
                batteryManager?.isCharging == true
            } catch (t: Throwable) {
                false
            }

            _batteryPercent.value = level

            val newState = when {
                isCharging -> PowerState.CHARGING
                level <= CRITICAL_BATTERY_THRESHOLD -> PowerState.CRITICAL_BATTERY
                level <= LOW_BATTERY_THRESHOLD -> PowerState.LOW_BATTERY
                else -> PowerState.NORMAL
            }

            if (newState != _powerState.value) {
                Log.i(TAG, "Power state changed: ${_powerState.value} → $newState (${level}%)")
                _powerState.value = newState
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to update battery state: ${t.message}")
        }
    }

    /**
     * Get recommended FPS based on power state.
     */
    fun getRecommendedMaxFps(): Int {
        return when (_powerState.value) {
            PowerState.CRITICAL_BATTERY -> 3
            PowerState.LOW_BATTERY -> 8
            PowerState.NORMAL -> 15
            PowerState.CHARGING -> 15
        }
    }

    /**
     * Check if power save mode is active.
     */
    fun isPowerSaveMode(): Boolean {
        return try {
            powerManager?.isPowerSaveMode == true
        } catch (t: Throwable) {
            false
        }
    }
}
