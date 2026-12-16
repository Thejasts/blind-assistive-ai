package com.tevish.navigation

import android.util.Log
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.distance.DistanceBucket

/**
 * RouteGuide — 3-zone safe path guidance for walking assistance.
 *
 * The camera frame is split into three horizontal zones:
 *   LEFT   : centerX in [0.00, 0.33)
 *   CENTER : centerX in [0.33, 0.67)
 *   RIGHT  : centerX in [0.67, 1.00]
 *
 * Decision logic (evaluated once per frame batch):
 *   1. Center clear → null (say nothing / path already clear)
 *   2. Center blocked, left has more free space → "Obstacle ahead, step left"
 *   3. Center blocked, right has more free space → "Obstacle ahead, step right"
 *   4. All three zones blocked                  → "Stop"
 *
 * Proximity heuristic (bounding box area as surrogate for depth):
 *   area ≥ 0.15  → CLOSE  (very near, high urgency)
 *   area ≥ 0.05  → MEDIUM
 *   else         → FAR    (ignore for routing, still used for priority)
 *
 * Speech throttle: a new message is emitted only when the situation
 * changes from the previous call, and at least [MIN_SPEAK_GAP_MS]
 * milliseconds have elapsed.  This prevents continuous TTS spam.
 */
class RouteGuide {

    companion object {
        private const val TAG = "RouteGuide"

        // Zone boundaries (normalized centerX)
        private const val LEFT_MAX  = 0.33f
        private const val RIGHT_MIN = 0.67f

        // Box area thresholds (normalized area = width × height)
        private const val AREA_CLOSE  = 0.15f
        private const val AREA_MEDIUM = 0.05f

        // Minimum gap between successive speech outputs (milliseconds)
        private const val MIN_SPEAK_GAP_MS = 2_000L

        // Speech strings
        const val MSG_PATH_CLEAR   = "Path clear"
        const val MSG_STEP_LEFT    = "Obstacle ahead, step left"
        const val MSG_STEP_RIGHT   = "Obstacle ahead, step right"
        const val MSG_STOP         = "Stop"
    }

    /** Zone classification for a detection. */
    private enum class Zone { LEFT, CENTER, RIGHT }

    /** Internal state for change-detection. */
    private var lastMessage: String? = null
    private var lastSpeakTimeMs: Long = 0L

    /** Configurable speak gap (default 2s, 0 for tests). */
    var minSpeakGapMs: Long = MIN_SPEAK_GAP_MS

    /**
     * Evaluate the current frame's detections and return a navigation
     * instruction, or null if nothing needs to be said.
     *
     * Only walking-relevant, sufficiently close obstacles are considered.
     *
     * @param detections Enriched detections from [FrameProcessor]
     * @return A short TTS string, or null to stay silent
     */
    fun evaluate(detections: List<DetectionResult>): String? {
        val instruction = getCurrentGuidance(detections)
        return throttle(instruction)
    }

    /**
     * Determine the current route guidance instruction without throttling.
     * Used by the visual HUD overlay to show instantaneous status.
     *
     * @param detections Enriched detections from [FrameProcessor]
     * @return The active guidance instruction, or null if center is clear
     */
    fun getCurrentGuidance(detections: List<DetectionResult>): String? {
        // Keep only obstacles that are at least MEDIUM proximity
        val relevant = detections.filter { isRelevant(it) }

        val leftBlocked   = relevant.any { zone(it) == Zone.LEFT }
        val centerBlocked = relevant.any { zone(it) == Zone.CENTER }
        val rightBlocked  = relevant.any { zone(it) == Zone.RIGHT }

        return when {
            !centerBlocked -> null
            centerBlocked && !leftBlocked && !rightBlocked -> MSG_STEP_LEFT
            centerBlocked && !leftBlocked -> MSG_STEP_LEFT
            centerBlocked && !rightBlocked -> MSG_STEP_RIGHT
            else -> MSG_STOP
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** True if this detection is close enough to be a walking hazard. */
    private fun isRelevant(result: DetectionResult): Boolean {
        // Ignore very far objects (small boxes)
        if (result.detection.area < AREA_MEDIUM) return false
        // Ignore objects the distance module classifies as FAR
        return result.distanceBucket != DistanceBucket.FAR
    }

    /** Map a detection to its horizontal zone. */
    private fun zone(result: DetectionResult): Zone {
        val cx = result.detection.centerX
        return when {
            cx < LEFT_MAX  -> Zone.LEFT
            cx < RIGHT_MIN -> Zone.CENTER
            else           -> Zone.RIGHT
        }
    }

    /**
     * Apply change-detection + time-gap throttle.
     * Returns the message only if it differs from the last spoken message
     * AND [minSpeakGapMs] has elapsed since the last speech event.
     */
    private fun throttle(message: String?): String? {
        val now = System.currentTimeMillis()

        // If situation hasn't changed, stay silent
        if (message == lastMessage) return null

        // If clearing message (center clear), update state and return null
        if (message == null) {
            lastMessage = null
            return null
        }

        // If gap is too short, stay silent even when situation changed
        if (lastSpeakTimeMs != 0L && minSpeakGapMs > 0L) {
            val elapsed = now - lastSpeakTimeMs
            if (elapsed < minSpeakGapMs) return null
        }

        lastMessage = message
        lastSpeakTimeMs = now
        Log.d(TAG, "Route guidance: $message")
        return message
    }

    /**
     * Reset internal state (e.g., when switching modes or resuming after pause).
     */
    fun reset() {
        lastMessage     = null
        lastSpeakTimeMs = 0L
    }
}
