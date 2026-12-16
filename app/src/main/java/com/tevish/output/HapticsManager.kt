package com.tevish.output

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket

/**
 * Haptic feedback manager for TEVISH (Phase 1).
 *
 * Directional patterns:
 *   LEFT:      1 short pulse
 *   RIGHT:     2 short pulses
 *   AHEAD:     1 long pulse
 *   IMMEDIATE: rapid repeated pattern (overrides cooldown)
 *
 * Safety features:
 *   - Checks hardware vibrator availability; safe no-op if absent
 *   - Cooldown timer prevents vibration fatigue and battery drain
 *   - Urgent / Immediate alerts instantly override cooldown
 */
class HapticsManager(context: Context) {

    companion object {
        private const val TAG = "HapticsManager"

        private const val SHORT_PULSE_MS = 60L
        private const val LONG_PULSE_MS = 160L
        private const val PAUSE_MS = 80L
        private const val URGENT_PAUSE_MS = 60L

        private const val NORMAL_COOLDOWN_MS = 800L

        private const val NORMAL_AMPLITUDE = 160
        private const val URGENT_AMPLITUDE = 255
    }

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Unable to access vibrator service: ${t.message}")
        null
    }

    val isAvailable: Boolean = try {
        vibrator?.hasVibrator() == true
    } catch (t: Throwable) {
        false
    }

    private var lastVibrateTime = 0L

    init {
        Log.i(TAG, "Haptics available: $isAvailable")
    }

    /**
     * Trigger directional haptic feedback with cooldown management.
     *
     * @param direction Spatial direction of obstacle
     * @param bucket Distance proximity bucket
     * @param isUrgent High-urgency alert (approaching vehicle, immediate obstacle)
     */
    fun vibrate(
        direction: Direction,
        bucket: DistanceBucket = DistanceBucket.NEAR,
        isUrgent: Boolean = false
    ) {
        if (!isAvailable || vibrator == null) return

        val now = System.currentTimeMillis()
        val isImmediateHazard = isUrgent || bucket == DistanceBucket.IMMEDIATE

        // Check cooldown unless this is an immediate hazard
        if (!isImmediateHazard && (now - lastVibrateTime) < NORMAL_COOLDOWN_MS) {
            return
        }

        val pattern = if (isImmediateHazard) {
            getImmediatePattern()
        } else {
            getDirectionPattern(direction)
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitude = if (isImmediateHazard) URGENT_AMPLITUDE else NORMAL_AMPLITUDE
                val amplitudes = IntArray(pattern.size) { index ->
                    if (index % 2 == 0) 0 else amplitude
                }
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }

            lastVibrateTime = now
            Log.d(TAG, "Vibrate executed: direction=$direction, bucket=$bucket, urgent=$isImmediateHazard")
        } catch (e: Exception) {
            Log.e(TAG, "Haptic vibration execution failed: ${e.message}")
        }
    }

    /**
     * LEFT:  1 short pulse
     * RIGHT: 2 short pulses
     * AHEAD: 1 long pulse
     */
    private fun getDirectionPattern(direction: Direction): LongArray {
        return when (direction) {
            Direction.FAR_LEFT, Direction.LEFT -> {
                longArrayOf(0, SHORT_PULSE_MS)
            }
            Direction.FAR_RIGHT, Direction.RIGHT -> {
                longArrayOf(0, SHORT_PULSE_MS, PAUSE_MS, SHORT_PULSE_MS)
            }
            Direction.AHEAD -> {
                longArrayOf(0, LONG_PULSE_MS)
            }
        }
    }

    /**
     * IMMEDIATE: rapid repeated staccato pattern
     */
    private fun getImmediatePattern(): LongArray {
        return longArrayOf(
            0, LONG_PULSE_MS, URGENT_PAUSE_MS,
            LONG_PULSE_MS, URGENT_PAUSE_MS,
            LONG_PULSE_MS
        )
    }

    /**
     * Cancel any ongoing vibration.
     */
    fun cancel() {
        try {
            vibrator?.cancel()
        } catch (t: Throwable) {
            Log.w(TAG, "Error cancelling vibration: ${t.message}")
        }
    }
}
