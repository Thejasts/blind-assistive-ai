package com.tevish.util

import android.util.Log

/**
 * Resilient Crash Recovery & Self-Healing Manager for TEVISH (Phase 4).
 *
 * Prevents catastrophic application crashes and unhandled state corruptions by:
 *   - Guarding camera restarts with exponential backoff and max retry capping (prevents infinite reboot loops)
 *   - Gracefully handling missing or corrupted TFLite vision models without killing the process
 *   - Auto-switching to tactile haptic alerts if the Android TTS speech engine fails
 *   - Managing low-memory / OOM warnings by clearing volatile buffers and heuristic streaks
 *   - Safe error reporting and fallback recovery
 */
class AppRecoveryManager {

    companion object {
        private const val TAG = "AppRecoveryManager"
        const val MAX_CAMERA_RECOVERY_ATTEMPTS = 3
        const val BASE_BACKOFF_DELAY_MS = 1500L
    }

    enum class FailureType {
        CAMERA_STREAM_DROPPED,
        MODEL_CORRUPT_OR_MISSING,
        TTS_ENGINE_UNAVAILABLE,
        OCR_ENGINE_FAILED,
        OUT_OF_MEMORY,
        THERMAL_CRITICAL
    }

    data class RecoveryAction(
        val shouldRetry: Boolean,
        val userSpeechAdvice: String,
        val backoffDelayMs: Long,
        val requiresHapticFallback: Boolean
    )

    private var cameraFailureCount = 0
    private var lastCameraFailureTime = 0L

    /**
     * Handles CameraX stream dropouts or camera binding failures.
     */
    fun onCameraFailure(): RecoveryAction {
        val now = System.currentTimeMillis()
        if (now - lastCameraFailureTime > 30_000L) {
            // Reset retry count if previous failure was over 30s ago
            cameraFailureCount = 0
        }

        cameraFailureCount++
        lastCameraFailureTime = now

        return if (cameraFailureCount <= MAX_CAMERA_RECOVERY_ATTEMPTS) {
            val delay = BASE_BACKOFF_DELAY_MS * (1 shl (cameraFailureCount - 1))
            Log.w(TAG, "Camera failure #$cameraFailureCount. Attempting recovery in ${delay}ms...")
            RecoveryAction(
                shouldRetry = true,
                userSpeechAdvice = "Camera unavailable. Attempting recovery.",
                backoffDelayMs = delay,
                requiresHapticFallback = false
            )
        } else {
            Log.e(TAG, "Camera failed $cameraFailureCount times. Halting auto-restart to prevent battery thrash.")
            RecoveryAction(
                shouldRetry = false,
                userSpeechAdvice = "Camera unavailable. Please restart TEVISH or check camera permissions.",
                backoffDelayMs = 0L,
                requiresHapticFallback = true
            )
        }
    }

    /**
     * Handles TFLite model load errors (e.g. missing asset or incompatible delegate).
     */
    fun onModelFailure(modelName: String, error: Throwable): RecoveryAction {
        Log.e(TAG, "Model loading failure for '$modelName': ${error.message}", error)
        return RecoveryAction(
            shouldRetry = false,
            userSpeechAdvice = "Vision model unavailable. Standard obstacle detection offline.",
            backoffDelayMs = 0L,
            requiresHapticFallback = true
        )
    }

    /**
     * Handles Android TextToSpeech engine failures.
     */
    fun onTtsFailure(phrase: String): RecoveryAction {
        Log.w(TAG, "TTS synthesis failed for phrase: '$phrase'. Falling back to haptic alert.")
        return RecoveryAction(
            shouldRetry = true,
            userSpeechAdvice = "",
            backoffDelayMs = 0L,
            requiresHapticFallback = true
        )
    }

    /**
     * Handles Out of Memory / Low Memory events.
     */
    fun onLowMemory(onTrimBuffers: () -> Unit): RecoveryAction {
        Log.w(TAG, "Low memory condition detected. Executing buffer trim and garbage collection.")
        try {
            onTrimBuffers()
            System.gc()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed during memory trim: ${t.message}")
        }

        return RecoveryAction(
            shouldRetry = true,
            userSpeechAdvice = "System memory low. Reclaiming resources.",
            backoffDelayMs = 500L,
            requiresHapticFallback = false
        )
    }

    fun resetCameraRetries() {
        cameraFailureCount = 0
    }
}
