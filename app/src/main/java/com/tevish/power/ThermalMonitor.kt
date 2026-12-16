package com.tevish.power

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors device thermal state to prevent overheating.
 *
 * When the device overheats:
 *   - Reduce FPS
 *   - Reduce inference resolution
 *   - Pause non-essential processing
 *
 * Uses Android PowerManager thermal status API (API 29+).
 */
class ThermalMonitor(context: Context) {

    companion object {
        private const val TAG = "ThermalMonitor"
    }

    enum class ThermalState {
        NORMAL,
        MODERATE,
        SEVERE,
        CRITICAL,
        SHUTDOWN
    }

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val _thermalState = MutableStateFlow(ThermalState.NORMAL)
    val thermalState: StateFlow<ThermalState> = _thermalState.asStateFlow()

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            try {
                val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
                powerManager.addThermalStatusListener(executor) { status ->
                    val newState = mapThermalStatus(status)
                    if (newState != _thermalState.value) {
                        Log.i(TAG, "Thermal state changed: ${_thermalState.value} → $newState")
                        _thermalState.value = newState
                    }
                }
                Log.i(TAG, "Thermal monitoring active")
            } catch (t: Throwable) {
                Log.w(TAG, "Thermal monitoring unavailable: ${t.message}")
            }
        } else {
            Log.i(TAG, "Thermal API not available or powerManager is null")
        }
    }

    private fun mapThermalStatus(status: Int): ThermalState {
        return when (status) {
            PowerManager.THERMAL_STATUS_NONE,
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalState.NORMAL
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalState.SEVERE
            PowerManager.THERMAL_STATUS_CRITICAL -> ThermalState.CRITICAL
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.SHUTDOWN
            else -> ThermalState.NORMAL
        }
    }

    /**
     * Get recommended max FPS based on thermal state.
     */
    fun getRecommendedMaxFps(): Int {
        return when (_thermalState.value) {
            ThermalState.NORMAL -> 15
            ThermalState.MODERATE -> 10
            ThermalState.SEVERE -> 5
            ThermalState.CRITICAL -> 3
            ThermalState.SHUTDOWN -> 1
        }
    }

    /**
     * Check if processing should be paused due to thermal state.
     */
    fun shouldPauseProcessing(): Boolean {
        return _thermalState.value == ThermalState.SHUTDOWN
    }
}
