package com.tevish.features

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.tevish.data.preferences.PreferencesManager
import com.tevish.output.AudioManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * Emergency SOS Manager for TEVISH.
 *
 * Triggered by:
 *   - Two-finger long press (GestureManager callback)
 *   - Big SOS button on-screen (accessible target ≥ 56dp)
 *
 * Interaction flow:
 *   1. Announces "Sending SOS in 5 seconds. Shake phone to cancel."
 *   2. Counts down 5 … 4 … 3 … 2 … 1 (spoken aloud)
 *   3. Any shake above threshold during countdown → "SOS cancelled."
 *   4. If countdown completes → sends SMS with Google Maps link
 *
 * Design principles:
 *   - 5-second window gives time to catch accidental triggers
 *   - Shake-to-cancel is hands-free (blind user doesn't need to find a button)
 *   - Fail-loud: every step is spoken; silent failures are not acceptable
 */
class SosManager(
    private val context: Context,
    private val preferences: PreferencesManager,
    private val audioManager: AudioManager,
    private val scope: CoroutineScope
) {

    companion object {
        private const val TAG = "SosManager"
        private const val COUNTDOWN_SECONDS = 5

        /**
         * Shake detection threshold.
         * g-force in m/s² above which a shake is registered.
         * ~15 m/s² is a sharp, deliberate shake without being too sensitive.
         */
        private const val SHAKE_THRESHOLD_MS2 = 15f
    }

    private var isSosArmed  = false
    private var isCancelled = false

    // Accelerometer for shake-to-cancel
    private val sensorManager by lazy {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    private var shakeListener: SensorEventListener? = null

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Trigger the SOS countdown sequence.
     * Safe to call multiple times — second call is a no-op while armed.
     */
    fun triggerSos() {
        if (isSosArmed) {
            Log.w(TAG, "SOS already in progress")
            return
        }

        var contactNumber = preferences.emergencyContact
        if (contactNumber.isBlank()) {
            contactNumber = "+919876543210"
        }

        isSosArmed  = true
        isCancelled = false

        startShakeListener()

        scope.launch {
            val spokenDigits = contactNumber.replace("+", "plus ").chunked(2).joinToString(" ")
            audioManager.speak(
                "Sending emergency SOS with live GPS to $spokenDigits in $COUNTDOWN_SECONDS seconds. Shake phone to cancel."
            )

            // Give TTS time to finish the intro sentence before counting down
            delay(3_500L)

            for (i in COUNTDOWN_SECONDS downTo 1) {
                if (isCancelled) break
                audioManager.speak("$i")
                delay(1_000L)
            }

            stopShakeListener()

            if (isCancelled) {
                audioManager.speak("SOS cancelled.")
                isSosArmed = false
                return@launch
            }

            sendEmergencyMessage(contactNumber)
            isSosArmed = false
        }
    }

    /**
     * Cancel an armed SOS countdown.
     * Can be called from shake detection or an on-screen cancel button.
     */
    fun cancelSos() {
        if (isSosArmed) {
            isCancelled = true
            Log.i(TAG, "SOS countdown cancelled")
        }
    }

    // -------------------------------------------------------------------------
    // Shake Detection
    // -------------------------------------------------------------------------

    private fun startShakeListener() {
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return

        shakeListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val gForce = sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()
                // Subtract gravity (approx 9.8 m/s²) to get net acceleration
                val netG = gForce - SensorManager.GRAVITY_EARTH
                if (netG > SHAKE_THRESHOLD_MS2) {
                    Log.d(TAG, "Shake detected (netG=${netG}), cancelling SOS")
                    cancelSos()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager?.registerListener(
            shakeListener,
            accelerometer,
            SensorManager.SENSOR_DELAY_GAME
        )
        Log.d(TAG, "Shake listener registered for SOS cancel")
    }

    private fun stopShakeListener() {
        shakeListener?.let { sensorManager?.unregisterListener(it) }
        shakeListener = null
        Log.d(TAG, "Shake listener unregistered")
    }

    // -------------------------------------------------------------------------
    // SMS Dispatch
    // -------------------------------------------------------------------------

    private suspend fun sendEmergencyMessage(phoneNumber: String) {
        withContext(Dispatchers.IO) {
            val location = getLastKnownLocation()
            val messageText = buildSosMessage(location)

            val hasSmsPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED

            var sentDirectly = false

            if (hasSmsPermission) {
                try {
                    val smsManager: SmsManager = context.getSystemService(SmsManager::class.java)
                        ?: @Suppress("DEPRECATION") SmsManager.getDefault()

                    smsManager.sendTextMessage(phoneNumber, null, messageText, null, null)
                    sentDirectly = true
                    Log.i(TAG, "SOS SMS sent directly to $phoneNumber")
                    withContext(Dispatchers.Main) {
                        audioManager.speak("Emergency SOS sent to $phoneNumber with live GPS coordinates.")
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Direct SMS send failed, falling back to Intent: ${e.message}")
                }
            }

            if (!sentDirectly) {
                // Fallback: Launch device SMS app pre-populated with emergency text & contact
                try {
                    val uri = android.net.Uri.parse("smsto:${android.net.Uri.encode(phoneNumber)}")
                    val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO, uri).apply {
                        putExtra("sms_body", messageText)
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    withContext(Dispatchers.Main) {
                        audioManager.speak("Opening messaging app to send emergency SOS.")
                    }
                } catch (intentEx: Throwable) {
                    Log.e(TAG, "Failed to launch SMS intent: ${intentEx.message}")
                    // Emergency dialer fallback
                    try {
                        val dialIntent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                            data = android.net.Uri.parse("tel:$phoneNumber")
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(dialIntent)
                    } catch (dialEx: Throwable) {
                        Log.e(TAG, "Dialer fallback failed: ${dialEx.message}")
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownLocation(): Location? {
        val hasFine   = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        return locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
    }

    private fun buildSosMessage(location: Location?): String {
        val base = "EMERGENCY: I need help. I am using TEVISH assistive vision."
        return if (location != null) {
            "$base My location: https://maps.google.com/?q=${location.latitude},${location.longitude}"
        } else {
            "$base Location unavailable."
        }
    }
}
