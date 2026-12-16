package com.tevish.detection

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * FrameConsistencyFilter — eliminates spurious one-shot detections and flicker.
 *
 * Verifies detections across a temporal window:
 *   - Object label must match
 *   - Bounding boxes must have spatial consistency (IoU >= [minIou] or close center distance)
 *   - Must appear in at least [requiredVotes] of the last [windowSize] frames (e.g. 2 of 3)
 *   - Frame history expires after [maxAgeMs] to prevent stale matching across camera pauses
 */
class FrameConsistencyFilter(
    private val requiredVotes: Int = 2,
    private val windowSize: Int = 3,
    private val minIou: Float = 0.30f,
    private val maxAgeMs: Long = 1000L
) {

    /**
     * Backward-compatible constructor for tests and older callers expecting `requiredStreak`.
     */
    constructor(requiredStreak: Int) : this(
        requiredVotes = requiredStreak,
        windowSize = requiredStreak,
        minIou = 0.30f
    )

    private data class TimestampedDetections(
        val timestamp: Long,
        val detections: List<Detection>
    )

    // Sliding window of recent frame detections
    private val history = ArrayDeque<TimestampedDetections>()

    /**
     * Filter the current frame's raw detections against recent frame history.
     *
     * @param rawDetections Detections from the current frame
     * @param currentTimestamp Timestamp of the current frame (defaults to System.currentTimeMillis)
     * @return List of detections confirmed across the temporal window
     */
    @Synchronized
    fun filter(
        rawDetections: List<Detection>,
        currentTimestamp: Long = System.currentTimeMillis()
    ): List<Detection> {
        // 1. Prune expired frames older than maxAgeMs
        while (history.isNotEmpty() && (currentTimestamp - history.first().timestamp) > maxAgeMs) {
            history.removeFirst()
        }

        // 2. For each candidate detection in current frame, count matching frames in history
        val confirmedDetections = mutableListOf<Detection>()

        for (candidate in rawDetections) {
            // Current detection counts as 1 vote
            var votes = 1

            for (pastFrame in history) {
                val hasMatch = pastFrame.detections.any { past ->
                    isMatchingDetection(candidate, past)
                }
                if (hasMatch) {
                    votes++
                }
            }

            if (votes >= requiredVotes) {
                confirmedDetections.add(candidate)
            }
        }

        // 3. Append current frame to history
        history.addLast(TimestampedDetections(currentTimestamp, rawDetections))

        // 4. Maintain sliding window size
        while (history.size > windowSize) {
            history.removeFirst()
        }

        return confirmedDetections
    }

    /**
     * Check if two detections represent the same physical obstacle across frames.
     */
    private fun isMatchingDetection(d1: Detection, d2: Detection): Boolean {
        if (!d1.label.equals(d2.label, ignoreCase = true)) {
            return false
        }

        val iou = calculateIoU(d1, d2)
        if (iou >= minIou) {
            return true
        }

        // Proximity fallback using Detection centers
        val centerDist = hypot(d1.centerX - d2.centerX, d1.centerY - d2.centerY)
        return centerDist <= 0.15f
    }

    /**
     * Calculate Intersection-over-Union (IoU) between two detections using normalized coordinates.
     */
    private fun calculateIoU(d1: Detection, d2: Detection): Float {
        val xA = max(d1.left, d2.left)
        val yA = max(d1.top, d2.top)
        val xB = min(d1.right, d2.right)
        val yB = min(d1.bottom, d2.bottom)

        val intersectionArea = max(0f, xB - xA) * max(0f, yB - yA)
        if (intersectionArea <= 0f) return 0f

        val boxAArea = max(0f, d1.right - d1.left) * max(0f, d1.bottom - d1.top)
        val boxBArea = max(0f, d2.right - d2.left) * max(0f, d2.bottom - d2.top)
        val unionArea = boxAArea + boxBArea - intersectionArea

        return if (unionArea > 0f) intersectionArea / unionArea else 0f
    }

    /**
     * Clear all history (call when detection is paused or mode changed).
     */
    @Synchronized
    fun reset() {
        history.clear()
    }
}
