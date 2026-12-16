package com.tevish.power

import android.content.Context
import android.graphics.Bitmap
import android.os.BatteryManager as AndroidBatteryManager
import android.os.PowerManager as AndroidPowerManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Intelligent Battery Manager & Workload Optimizer for TEVISH (Phase 4).
 *
 * Implements adaptive resource throttling based on device energy reserves:
 *   - NORMAL (>20%): 15 FPS, standard full perception pipeline
 *   - LOW_BATTERY (10%-20%): 10 FPS, throttles secondary CV heuristics to every 6 frames
 *   - CRITICAL_BATTERY (<10%): 5 FPS, preserves immediate safety obstacle detection only
 *
 * Resource Discipline:
 *   - Bitmap recycling & buffer reuse
 *   - Feature execution scheduling
 *   - Speech & haptic rate conservation
 */
class BatteryManager(context: Context? = null) {

    companion object {
        private const val TAG = "BatteryManager"

        const val LOW_BATTERY_PERCENT = 20
        const val CRITICAL_BATTERY_PERCENT = 10

        const val FPS_NORMAL = 15
        const val FPS_LOW = 10
        const val FPS_CRITICAL = 5
    }

    enum class BatteryTier {
        NORMAL,
        LOW,
        CRITICAL,
        CHARGING
    }

    data class BatteryProfile(
        val tier: BatteryTier,
        val percentage: Int,
        val targetFps: Int,
        val secondaryFeatureIntervalFrames: Int,
        val isPowerSaveActive: Boolean
    )

    private val androidBatteryManager = context?.getSystemService(Context.BATTERY_SERVICE) as? AndroidBatteryManager
    private val androidPowerManager = context?.getSystemService(Context.POWER_SERVICE) as? AndroidPowerManager

    private val _profile = MutableStateFlow(
        BatteryProfile(
            tier = BatteryTier.NORMAL,
            percentage = 100,
            targetFps = FPS_NORMAL,
            secondaryFeatureIntervalFrames = 3,
            isPowerSaveActive = false
        )
    )
    val profile: StateFlow<BatteryProfile> = _profile.asStateFlow()

    /**
     * Poll and update battery status.
     */
    fun update() {
        val pct = androidBatteryManager?.getIntProperty(AndroidBatteryManager.BATTERY_PROPERTY_CAPACITY) ?: _profile.value.percentage
        val isCharging = try {
            androidBatteryManager?.isCharging == true
        } catch (t: Throwable) {
            false
        }
        val isPowerSave = try {
            androidPowerManager?.isPowerSaveMode == true
        } catch (t: Throwable) {
            false
        }

        val tier = when {
            isCharging -> BatteryTier.CHARGING
            pct <= CRITICAL_BATTERY_PERCENT || isPowerSave -> BatteryTier.CRITICAL
            pct <= LOW_BATTERY_PERCENT -> BatteryTier.LOW
            else -> BatteryTier.NORMAL
        }

        val fps = when (tier) {
            BatteryTier.CHARGING, BatteryTier.NORMAL -> FPS_NORMAL
            BatteryTier.LOW -> FPS_LOW
            BatteryTier.CRITICAL -> FPS_CRITICAL
        }

        val secondaryInterval = when (tier) {
            BatteryTier.CHARGING, BatteryTier.NORMAL -> 3
            BatteryTier.LOW -> 6
            BatteryTier.CRITICAL -> 12 // Infrequent secondary scans to conserve power
        }

        val newProfile = BatteryProfile(tier, pct, fps, secondaryInterval, isPowerSave)
        if (newProfile != _profile.value) {
            Log.i(TAG, "Battery profile updated: tier=$tier ($pct%), targetFps=$fps, interval=$secondaryInterval")
            _profile.value = newProfile
        }
    }

    /**
     * Sets battery percentage directly (useful for tests and synthetic power states).
     */
    fun setSimulatedPercentage(percentage: Int, isCharging: Boolean = false) {
        val tier = when {
            isCharging -> BatteryTier.CHARGING
            percentage <= CRITICAL_BATTERY_PERCENT -> BatteryTier.CRITICAL
            percentage <= LOW_BATTERY_PERCENT -> BatteryTier.LOW
            else -> BatteryTier.NORMAL
        }

        val fps = when (tier) {
            BatteryTier.CHARGING, BatteryTier.NORMAL -> FPS_NORMAL
            BatteryTier.LOW -> FPS_LOW
            BatteryTier.CRITICAL -> FPS_CRITICAL
        }

        val secondaryInterval = when (tier) {
            BatteryTier.CHARGING, BatteryTier.NORMAL -> 3
            BatteryTier.LOW -> 6
            BatteryTier.CRITICAL -> 12
        }

        _profile.value = BatteryProfile(tier, percentage, fps, secondaryInterval, false)
    }

    fun getTargetFps(): Int = _profile.value.targetFps

    fun getSecondaryInterval(): Int = _profile.value.secondaryFeatureIntervalFrames

    fun isCritical(): Boolean = _profile.value.tier == BatteryTier.CRITICAL

    /**
     * Safely recycles an unused Bitmap if not already recycled.
     */
    fun recycleSafely(bitmap: Bitmap?) {
        try {
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error recycling bitmap: ${t.message}")
        }
    }
}
