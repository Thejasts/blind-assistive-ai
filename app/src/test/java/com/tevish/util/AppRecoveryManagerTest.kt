package com.tevish.util

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 4 Unit Tests for AppRecoveryManager.
 * Covers:
 *   - Camera failure retry with exponential backoff
 *   - Halting camera restart after max 3 failures to prevent battery thrashing
 *   - Non-fatal model loading failure recovery
 *   - TTS fallback to haptic alerts
 *   - Low-memory buffer trimming
 */
class AppRecoveryManagerTest {

    private lateinit var recoveryManager: AppRecoveryManager

    @Before
    fun setup() {
        recoveryManager = AppRecoveryManager()
    }

    @Test
    fun `first camera failure schedules recovery with backoff delay`() {
        val action = recoveryManager.onCameraFailure()
        assertTrue(action.shouldRetry)
        assertEquals(AppRecoveryManager.BASE_BACKOFF_DELAY_MS, action.backoffDelayMs)
        assertTrue(action.userSpeechAdvice.contains("Attempting recovery"))
    }

    @Test
    fun `camera failure halts after 3 attempts to prevent infinite loop`() {
        recoveryManager.onCameraFailure() // attempt 1
        recoveryManager.onCameraFailure() // attempt 2
        recoveryManager.onCameraFailure() // attempt 3

        val fatalAction = recoveryManager.onCameraFailure() // attempt 4
        assertFalse("Must not retry beyond maximum attempt cap", fatalAction.shouldRetry)
        assertTrue(fatalAction.requiresHapticFallback)
        assertTrue(fatalAction.userSpeechAdvice.contains("restart TEVISH"))
    }

    @Test
    fun `model failure returns non-fatal recovery action`() {
        val action = recoveryManager.onModelFailure("yolov8n.tflite", RuntimeException("File not found"))
        assertFalse(action.shouldRetry)
        assertTrue(action.requiresHapticFallback)
        assertTrue(action.userSpeechAdvice.contains("Vision model unavailable"))
    }

    @Test
    fun `tts failure flags haptic fallback`() {
        val action = recoveryManager.onTtsFailure("Obstacle ahead")
        assertTrue(action.requiresHapticFallback)
    }

    @Test
    fun `low memory event invokes trim buffer callback`() {
        var trimmed = false
        val action = recoveryManager.onLowMemory { trimmed = true }
        assertTrue(trimmed)
        assertTrue(action.shouldRetry)
        assertTrue(action.userSpeechAdvice.contains("Reclaiming resources"))
    }
}
