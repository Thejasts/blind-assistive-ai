package com.tevish.data.preferences

import android.content.Context
import android.content.SharedPreferences

/**
 * Manages application preferences using SharedPreferences.
 *
 * Stores:
 *   - First launch flag (for safety disclaimer)
 *   - Language preference
 *   - Detection sensitivity
 *   - Debug mode toggle
 *   - Continuous mode state
 */
class PreferencesManager(context: Context) {

    companion object {
        private const val PREFS_NAME = "tevish_prefs"

        private const val KEY_FIRST_LAUNCH = "first_launch"
        private const val KEY_DISCLAIMER_ACKNOWLEDGED = "disclaimer_acknowledged"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_CONFIDENCE_THRESHOLD = "confidence_threshold"
        private const val KEY_COOLDOWN_SECONDS = "cooldown_seconds"
        private const val KEY_CONTINUOUS_MODE = "continuous_mode"
        private const val KEY_DEBUG_MODE = "debug_mode"
        private const val KEY_EMERGENCY_CONTACT = "emergency_contact"

        // Defaults
        const val DEFAULT_CONFIDENCE_THRESHOLD = 0.45f
        const val DEFAULT_COOLDOWN_SECONDS = 4
        const val DEFAULT_LANGUAGE = "en"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isFirstLaunch: Boolean
        get() = prefs.getBoolean(KEY_FIRST_LAUNCH, true)
        set(value) = prefs.edit().putBoolean(KEY_FIRST_LAUNCH, value).apply()

    var isDisclaimerAcknowledged: Boolean
        get() = prefs.getBoolean(KEY_DISCLAIMER_ACKNOWLEDGED, false)
        set(value) = prefs.edit().putBoolean(KEY_DISCLAIMER_ACKNOWLEDGED, value).apply()

    var language: String
        get() = prefs.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    var confidenceThreshold: Float
        get() = prefs.getFloat(KEY_CONFIDENCE_THRESHOLD, DEFAULT_CONFIDENCE_THRESHOLD)
        set(value) = prefs.edit().putFloat(KEY_CONFIDENCE_THRESHOLD, value).apply()

    var cooldownSeconds: Int
        get() = prefs.getInt(KEY_COOLDOWN_SECONDS, DEFAULT_COOLDOWN_SECONDS)
        set(value) = prefs.edit().putInt(KEY_COOLDOWN_SECONDS, value).apply()

    var isContinuousMode: Boolean
        get() = prefs.getBoolean(KEY_CONTINUOUS_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_CONTINUOUS_MODE, value).apply()

    var isDebugMode: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DEBUG_MODE, value).apply()

    var emergencyContact: String
        get() = prefs.getString(KEY_EMERGENCY_CONTACT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_EMERGENCY_CONTACT, value).apply()
}
