package com.tevish.priority

import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import android.util.Log

/**
 * Priority Engine — selects the most useful 1–2 announcements from all detections.
 *
 * Pipeline:
 *   detections → path filter → distance rank → approaching status →
 *   cooldown → vehicle priority → ranking → max 1–2 announcements
 *
 * The user should NEVER be bombarded with object announcements.
 * One useful warning > Ten unnecessary warnings.
 */
class PriorityEngine(
    private val cooldownTracker: CooldownTracker,
    private val approachTracker: ApproachTracker
) {

    companion object {
        private const val TAG = "PriorityEngine"
        private const val MAX_ANNOUNCEMENTS = 2
        private const val PATH_CENTER_MIN = 0.25f
        private const val PATH_CENTER_MAX = 0.75f
    }

    /**
     * Enriched detection with priority scoring.
     */
    data class PrioritizedDetection(
        val result: DetectionResult,
        val isApproaching: Boolean,
        val priorityScore: Float,
        val isOnPath: Boolean
    ) {
        fun toSpeech(): String {
            val base = result.toSpeech()
            return if (isApproaching) {
                "$base, approaching"
            } else {
                base
            }
        }
    }

    /**
     * Process detections through the priority pipeline.
     *
     * @param detections Raw detection results from FrameProcessor
     * @return Prioritized list of max 1–2 announcements to make
     */
    fun process(detections: List<DetectionResult>): List<PrioritizedDetection> {
        if (detections.isEmpty()) return emptyList()

        val prioritized = detections.map { result ->
            val isOnPath = isOnPrimaryPath(result)
            val isApproaching = approachTracker.isApproaching(
                result.detection.label,
                result.detection.area
            )

            val score = calculatePriorityScore(result, isOnPath, isApproaching)

            PrioritizedDetection(
                result = result,
                isApproaching = isApproaching,
                priorityScore = score,
                isOnPath = isOnPath
            )
        }

        // Sort by priority score descending
        val sorted = prioritized.sortedByDescending { it.priorityScore }

        // Apply cooldown filter
        val filtered = sorted.filter { detection ->
            val key = cooldownTracker.makeKey(
                detection.result.detection.label,
                detection.result.direction
            )
            !cooldownTracker.isOnCooldown(key, detection.result.distanceBucket)
        }

        // Take top N
        val announcements = filtered.take(MAX_ANNOUNCEMENTS)

        // Register cooldowns for announced items
        announcements.forEach { detection ->
            val key = cooldownTracker.makeKey(
                detection.result.detection.label,
                detection.result.direction
            )
            cooldownTracker.registerAnnouncement(key, detection.result.distanceBucket)
        }

        if (announcements.isNotEmpty()) {
            Log.d(TAG, "Announcing ${announcements.size}/${detections.size}: " +
                    announcements.joinToString { it.toSpeech() })
        }

        return announcements
    }

    /**
     * Check if a detection is within the primary path (central 50% of frame).
     * Objects outside the path are ignored unless IMMEDIATE.
     */
    private fun isOnPrimaryPath(result: DetectionResult): Boolean {
        val centerX = result.detection.centerX
        val isCenter = centerX in PATH_CENTER_MIN..PATH_CENTER_MAX

        // Always include IMMEDIATE objects regardless of position
        if (result.distanceBucket == DistanceBucket.IMMEDIATE) return true

        return isCenter
    }

    /**
     * Calculate priority score for ranking.
     *
     * Factors:
     *   - Distance (closer = higher priority)
     *   - On primary path (center of frame)
     *   - Approaching status
     *   - Vehicle class boost
     *   - Confidence
     */
    private fun calculatePriorityScore(
        result: DetectionResult,
        isOnPath: Boolean,
        isApproaching: Boolean
    ): Float {
        var score = 0f

        // Distance score: closer objects are higher priority
        score += when (result.distanceBucket) {
            DistanceBucket.IMMEDIATE -> 100f
            DistanceBucket.NEAR -> 60f
            DistanceBucket.MID -> 30f
            DistanceBucket.FAR -> 10f
        }

        // Path relevance
        if (isOnPath) score += 20f

        // Approaching bonus
        if (isApproaching) score += 40f

        // Vehicle priority boost
        if (VehiclePriority.isVehicle(result.detection.label)) {
            score += VehiclePriority.getBoost(result)
            if (isApproaching) score += 30f // Extra boost for approaching vehicles
        }

        // Confidence factor (small contribution)
        score += result.detection.confidence * 10f

        // Direction bonus: ahead objects are slightly more relevant
        if (result.direction == Direction.AHEAD) score += 10f

        // Phase 2: Structural Ground Hazards & Navigation Features
        val label = result.detection.label.lowercase()
        when {
            label.contains("stair") || label.contains("step") || label.contains("curb") -> {
                // Elevated trip/fall hazard boost
                score += if (result.distanceBucket == DistanceBucket.IMMEDIATE) 60f else 35f
            }
            label.contains("pothole") -> {
                // Road depression hazard boost
                score += if (result.distanceBucket == DistanceBucket.IMMEDIATE) 50f else 30f
            }
            label.contains("door") -> {
                // Landmark / egress cue boost
                score += 15f
            }
        }

        // Penalize off-path objects (but don't exclude — done in filter)
        if (!isOnPath && result.distanceBucket != DistanceBucket.IMMEDIATE) {
            score *= 0.5f
        }

        return score
    }
}
