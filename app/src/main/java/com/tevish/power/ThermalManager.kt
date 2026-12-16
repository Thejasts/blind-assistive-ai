package com.tevish.power

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thermal Management & Overheating Mitigation for TEVISH (Phase 4).
 *
 * States:
 *   - NORMAL   : 15 FPS, Full perception
 *   - LIGHT    : 12 FPS, Full perception with slight frame rate reduction
 *   - MODERATE : 10 FPS, Throttle non-critical AI processing, warn user once
 *   - SEVERE   : 5 FPS, Disable secondary features (Pothole/Stair heuristics), keep obstacles
 *   - CRITICAL : 3 FPS, Safe emergency low-power mode (audible hazard safety only)
 *
 * Informs the user safely when thermal stress occurs:
 *   "Device is getting warm. Reducing processing."
 */
class ThermalManager(context: Context? = null) {

    companion object {
        private const val TAG = "ThermalManager"
        private const val WARNING_COOLDOWN_MS = 60_000L // Don't spam thermal warning within 1 minute
        const val MSG_DEVICE_WARM = "Device is getting warm. Reducing processing."
    }

    enum class ThermalState {
        NORMAL,
        LIGHT,
        MODERATE,
        SEVERE,
        CRITICAL
    }

    data class ThermalProfile(
        val state: ThermalState,
        val recommendedFps: Int,
        val allowSecondaryFeatures: Boolean,
        val userWarning: String?
    )

    private val powerManager = context?.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val _profile = MutableStateFlow(
        ThermalProfile(
            state = ThermalState.NORMAL,
            recommendedFps = 15,
            allowSecondaryFeatures = true,
            userWarning = null
        )
    )
    val profile: StateFlow<ThermalProfile> = _profile.asStateFlow()

    private var lastWarningTimestamp = 0L

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null && context != null) {
            try {
                val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
                powerManager.addThermalStatusListener(executor) { status ->
                    val newState = mapAndroidThermalStatus(status)
                    updateState(newState)
                }
                Log.i(TAG, "Thermal listener registered on PowerManager")
            } catch (t: Throwable) {
                Log.w(TAG, "Could not register thermal status listener: ${t.message}")
            }
        }
    }

    fun updateState(newState: ThermalState) {
        val now = System.currentTimeMillis()
        var warning: String? = null

        val fps = when (newState) {
            ThermalState.NORMAL -> 15
            ThermalState.LIGHT -> 12
            ThermalState.MODERATE -> 10
            ThermalState.SEVERE -> 5
            ThermalState.CRITICAL -> 3
        }

        val allowSecondary = when (newState) {
            ThermalState.NORMAL, ThermalState.LIGHT, ThermalState.MODERATE -> true
            ThermalState.SEVERE, ThermalState.CRITICAL -> false
        }

        if (newState >= ThermalState.MODERATE && (now - lastWarningTimestamp) > WARNING_COOLDOWN_MS) {
            warning = MSG_DEVICE_WARM
            lastWarningTimestamp = now
        }

        val newProfile = ThermalProfile(newState, fps, allowSecondary, warning)
        if (newProfile.state != _profile.value.state || warning != null) {
            Log.i(TAG, "Thermal state transition: ${_profile.value.state} -> $newState (fps: $fps, allowSecondary: $allowSecondary)")
            _profile.value = newProfile
        }
    }

    private fun mapAndroidThermalStatus(status: Int): ThermalState {
        return when (status) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalState.NORMAL
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalState.LIGHT
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalState.SEVERE
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.CRITICAL
            else -> ThermalState.NORMAL
        }
    }

    fun getRecommendedFps(): Int = _profile.value.recommendedFps

    fun isSecondaryFeatureAllowed(): Boolean = _profile.value.allowSecondaryFeatures
}
