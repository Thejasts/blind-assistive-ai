package com.tevish.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Classifies device orientation using gravity/accelerometer sensors.
 *
 * Orientations:
 *   HAND_HELD → camera likely pointing forward, normal detection
 *   POCKET    → camera likely in pocket, adjust sensitivity
 *   FLAT      → device lying flat, pause detection
 *
 * When FLAT, the system pauses detection to save battery.
 * When HAND_HELD, full detection runs.
 */
class OrientationModule(context: Context) : SensorEventListener {

    companion object {
        private const val TAG = "OrientationModule"

        // Gravity threshold for flat detection (m/s²)
        private const val FLAT_Z_THRESHOLD = 9.0f

        // Gravity threshold for pocket detection
        private const val POCKET_Z_THRESHOLD = -5.0f

        // Smoothing factor for low-pass filter
        private const val ALPHA = 0.8f
    }

    enum class Orientation {
        HAND_HELD,
        POCKET,
        FLAT
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _orientation = MutableStateFlow(Orientation.HAND_HELD)
    val orientation: StateFlow<Orientation> = _orientation.asStateFlow()

    // Low-pass filtered gravity values
    private val gravity = FloatArray(3)

    private var isRegistered = false

    /**
     * Start listening for orientation changes.
     */
    fun start() {
        if (gravitySensor == null || sensorManager == null) {
            Log.w(TAG, "No gravity/accelerometer sensor available")
            return
        }

        try {
            if (!isRegistered) {
                sensorManager.registerListener(
                    this,
                    gravitySensor,
                    SensorManager.SENSOR_DELAY_NORMAL
                )
                isRegistered = true
                Log.i(TAG, "Orientation monitoring started")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to start orientation monitoring: ${t.message}")
        }
    }

    /**
     * Stop listening for orientation changes.
     */
    fun stop() {
        try {
            if (isRegistered && sensorManager != null) {
                sensorManager.unregisterListener(this)
                isRegistered = false
                Log.i(TAG, "Orientation monitoring stopped")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to stop orientation monitoring: ${t.message}")
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Low-pass filter to smooth values
        gravity[0] = ALPHA * gravity[0] + (1 - ALPHA) * event.values[0]
        gravity[1] = ALPHA * gravity[1] + (1 - ALPHA) * event.values[1]
        gravity[2] = ALPHA * gravity[2] + (1 - ALPHA) * event.values[2]

        val newOrientation = classifyOrientation()

        if (newOrientation != _orientation.value) {
            Log.i(TAG, "Orientation changed: ${_orientation.value} → $newOrientation " +
                    "[z=${gravity[2]}]")
            _orientation.value = newOrientation
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not needed
    }

    /**
     * Classify orientation from filtered gravity values.
     *
     * - FLAT: strong gravity on Z axis (device lying face-up/down)
     * - POCKET: negative Z gravity (device upside-down in pocket)
     * - HAND_HELD: everything else (device roughly vertical)
     */
    private fun classifyOrientation(): Orientation {
        val z = gravity[2]

        return when {
            z > FLAT_Z_THRESHOLD -> Orientation.FLAT
            z < POCKET_Z_THRESHOLD -> Orientation.POCKET
            else -> Orientation.HAND_HELD
        }
    }
}
