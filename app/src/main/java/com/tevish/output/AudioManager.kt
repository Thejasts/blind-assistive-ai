package com.tevish.output

import android.content.Context
import android.util.Log
import com.tevish.distance.DistanceBucket
import com.tevish.output.TtsEngine.TtsPriority
import com.tevish.priority.PriorityEngine.PrioritizedDetection
import com.tevish.priority.VehiclePriority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Central Multimodal Output Coordinator for TEVISH (Phase 1).
 *
 * Architecture:
 *   Detection
 *       ↓
 *   PriorityEngine
 *       ↓
 *   AudioManager
 *       ├── TTS Engine (Speech synthesis with priority levels)
 *       ├── BeepGenerator (Dynamic PCM AudioTrack synthesizer)
 *       └── HapticsManager (Directional vibration pulses)
 *
 * Single Point of Truth:
 *   Coordinates speech, audio beeps, and vibrations so they work in harmony.
 *   Provides automatic haptic fallback if TTS is unavailable.
 */
class AudioManager(context: Context) {

    companion object {
        private const val TAG = "AudioManager"

        // Minimum interval between proximity beeps (ms)
        private val BEEP_INTERVALS = mapOf(
            DistanceBucket.IMMEDIATE to 180L,
            DistanceBucket.NEAR to 450L,
            DistanceBucket.MID to 1000L,
            DistanceBucket.FAR to 2000L
        )
    }

    val ttsEngine = TtsEngine(context)
    val hapticsManager = HapticsManager(context)
    val beepGenerator = BeepGenerator()

    private var lastBeepTime = 0L

    /**
     * Announce prioritized detections through speech, beeps, and haptics.
     *
     * @param detections Prioritized detections from PriorityEngine
     * @param scope Coroutine scope for async audio beeps
     */
    fun announce(detections: List<PrioritizedDetection>, scope: CoroutineScope) {
        if (detections.isEmpty()) return

        val now = System.currentTimeMillis()
        val primary = detections.first()

        // 1. Determine Urgency & TTS Priority
        val isVehicleUrgent = VehiclePriority.isUrgent(primary.result, primary.isApproaching)
        val isImmediateDistance = primary.result.distanceBucket == DistanceBucket.IMMEDIATE
        val isUrgent = isVehicleUrgent || isImmediateDistance

        val ttsPriority = when {
            isImmediateDistance -> TtsPriority.IMMEDIATE
            isUrgent -> TtsPriority.HIGH
            else -> TtsPriority.NORMAL
        }

        // 2. Dispatch Haptic Feedback (always active, immediate hazard overrides cooldown)
        hapticsManager.vibrate(
            direction = primary.result.direction,
            bucket = primary.result.distanceBucket,
            isUrgent = isUrgent
        )

        // 3. Dispatch Speech (with fallback to haptic pulse if TTS engine is down)
        val speechText = detections.take(2).joinToString(". ") { it.toSpeech() }
        if (ttsEngine.isTtsReady()) {
            ttsEngine.speak(speechText, ttsPriority)
        } else {
            // Haptic fallback confirmation for deaf/blind or TTS failure
            hapticsManager.vibrate(
                direction = primary.result.direction,
                bucket = primary.result.distanceBucket,
                isUrgent = true
            )
            Log.w(TAG, "TTS not ready; dispatched haptic fallback alert.")
        }

        // 4. Dispatch Proximity Beep (scaled by distance bucket and urgency)
        if (primary.result.distanceBucket != DistanceBucket.FAR) {
            val interval = BEEP_INTERVALS[primary.result.distanceBucket] ?: 800L
            if (now - lastBeepTime >= interval) {
                lastBeepTime = now
                scope.launch {
                    if (isUrgent) {
                        // Urgent beeps trigger immediately
                        beepGenerator.playBeep(primary.result.distanceBucket, isUrgent = true)
                    } else {
                        // Small offset so beep doesn't mask initial speech consonant
                        delay(120)
                        beepGenerator.playBeep(primary.result.distanceBucket, isUrgent = false)
                    }
                }
            }
        }

        Log.d(TAG, "Announced: \"$speechText\" [Priority: $ttsPriority, Urgent: $isUrgent]")
    }

    /**
     * Speak a system or gesture confirmation phrase.
     * If TTS is unavailable, emits a tactile confirmation pulse.
     */
    fun speak(text: String, priority: TtsPriority = TtsPriority.NORMAL) {
        if (ttsEngine.isTtsReady()) {
            ttsEngine.speak(text, priority)
        } else {
            // Tactile feedback fallback
            hapticsManager.vibrate(
                direction = com.tevish.detection.Direction.AHEAD,
                bucket = DistanceBucket.NEAR,
                isUrgent = priority == TtsPriority.IMMEDIATE
            )
            Log.w(TAG, "TTS unavailable for \"$text\"; provided haptic pulse fallback.")
        }
    }

    /**
     * Stop all speech, audio beeps, and vibrations immediately.
     */
    fun stopAll() {
        ttsEngine.stop()
        hapticsManager.cancel()
    }

    /**
     * Clean release of all audio and haptic resources.
     */
    fun shutdown() {
        ttsEngine.shutdown()
        hapticsManager.cancel()
        beepGenerator.release()
        Log.i(TAG, "AudioManager shutdown completed")
    }
}
