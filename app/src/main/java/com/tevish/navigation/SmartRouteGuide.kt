package com.tevish.navigation

import android.util.Log
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.distance.DistanceBucket
import com.tevish.priority.VehiclePriority

/**
 * SmartRouteGuide — Enhanced 3-Zone Safe Path Guidance for TEVISH (Phase 4).
 *
 * Upgrades TEVISH from simply announcing isolated objects to providing
 * actionable, low-cognitive-load directional steering advice.
 *
 * Scene Division:
 *   LEFT   : centerX in [0.00, 0.33)
 *   CENTER : centerX in [0.33, 0.67]  (Walking Corridor)
 *   RIGHT  : centerX in (0.67, 1.00]
 *
 * Walking Path Status:
 *   - CLEAR
 *   - PARTIALLY_BLOCKED
 *   - BLOCKED
 *
 * Evaluates combined perception inputs:
 *   - Foreground obstacles (person, pole, barrier, furniture)
 *   - Approaching vehicles (car, bus, motorcycle, truck)
 *   - Ground surface depressions (potholes)
 *   - Step and stair hazards (stairs up, stairs down, curbs)
 *   - Doorways and landmarks
 *
 * Strict Assistive Rule:
 *   Never claims autonomous navigation. Guides user around hazards while
 *   remaining secondary to a physical white cane or guide dog.
 */
class SmartRouteGuide {

    companion object {
        private const val TAG = "SmartRouteGuide"

        // Corridor Boundaries (normalized horizontal coordinates)
        const val LEFT_BOUNDARY = 0.33f
        const val RIGHT_BOUNDARY = 0.67f

        // Box Area Threshold for Route Relevance
        const val AREA_CLOSE = 0.15f
        const val AREA_MEDIUM = 0.05f

        // Throttle configuration
        private const val DEFAULT_MIN_SPEAK_GAP_MS = 2500L

        // Standardized Assistive Guidance Phrasings
        const val MSG_PATH_CLEAR = "Path clear."
        const val MSG_MOVE_LEFT = "Obstacle ahead. Move left."
        const val MSG_MOVE_RIGHT = "Obstacle ahead. Move right."
        const val MSG_PATH_BLOCKED = "Path blocked."
        const val MSG_VEHICLE_STOP = "Vehicle approaching. Stop."
        const val MSG_STEP_AHEAD = "Step ahead. Proceed carefully."
        const val MSG_STAIRS_AHEAD = "Stairs ahead. Proceed carefully."
        const val MSG_POTHOLE_LEFT = "Pothole ahead. Move left."
        const val MSG_POTHOLE_RIGHT = "Pothole ahead. Move right."
    }

    enum class Zone {
        LEFT,
        CENTER,
        RIGHT
    }

    enum class PathStatus {
        CLEAR,
        PARTIALLY_BLOCKED,
        BLOCKED
    }

    data class GuidanceOutput(
        val status: PathStatus,
        val speechText: String?,
        val primaryZone: Zone,
        val isEmergencyStop: Boolean
    )

    var minSpeakGapMs: Long = DEFAULT_MIN_SPEAK_GAP_MS

    private var lastSpeech: String? = null
    private var lastSpeakTimeMs: Long = 0L
    private var previousStatus: PathStatus = PathStatus.CLEAR

    /**
     * Evaluates current frame detections and hazards to produce prioritized directional steering.
     *
     * @param detections List of current frame detection results
     * @return Speech instruction if situation requires steering/warning, or null if silent/throttled
     */
    fun evaluate(detections: List<DetectionResult>): String? {
        val guidance = computeGuidance(detections)
        return throttleSpeech(guidance.speechText)
    }

    /**
     * Compute instantaneous guidance state (for UI overlay banner and diagnostics).
     */
    fun computeGuidance(detections: List<DetectionResult>): GuidanceOutput {
        if (detections.isEmpty()) {
            val hadObstacle = previousStatus != PathStatus.CLEAR
            previousStatus = PathStatus.CLEAR
            val speech = if (hadObstacle) MSG_PATH_CLEAR else null
            return GuidanceOutput(PathStatus.CLEAR, speech, Zone.CENTER, false)
        }

        // 1. Critical Hazard Check: Approaching Vehicles (Immediate Emergency Stop)
        val approachingVehicle = detections.find {
            VehiclePriority.isVehicle(it.detection.label) &&
            it.distanceBucket <= DistanceBucket.NEAR
        }
        if (approachingVehicle != null) {
            previousStatus = PathStatus.BLOCKED
            return GuidanceOutput(
                status = PathStatus.BLOCKED,
                speechText = MSG_VEHICLE_STOP,
                primaryZone = Zone.CENTER,
                isEmergencyStop = true
            )
        }

        // 2. Critical Ground Hazards in Center Corridor: Stairs & Steps
        val stairHazard = detections.find {
            val label = it.detection.label.lowercase()
            (label.contains("stair") || label.contains("step") || label.contains("curb")) &&
            getZone(it.detection.centerX) == Zone.CENTER &&
            it.distanceBucket <= DistanceBucket.NEAR
        }
        if (stairHazard != null) {
            val label = stairHazard.detection.label.lowercase()
            val text = if (label.contains("stair")) MSG_STAIRS_AHEAD else MSG_STEP_AHEAD
            previousStatus = PathStatus.PARTIALLY_BLOCKED
            return GuidanceOutput(
                status = PathStatus.PARTIALLY_BLOCKED,
                speechText = text,
                primaryZone = Zone.CENTER,
                isEmergencyStop = false
            )
        }

        // Filter walking obstacles that are close enough to obstruct passage
        val relevantObstacles = detections.filter { isObstacleRelevant(it) }

        val leftBlocked = relevantObstacles.any { getZone(it.detection.centerX) == Zone.LEFT }
        val centerBlocked = relevantObstacles.any { getZone(it.detection.centerX) == Zone.CENTER }
        val rightBlocked = relevantObstacles.any { getZone(it.detection.centerX) == Zone.RIGHT }

        val centerObstacle = relevantObstacles.find { getZone(it.detection.centerX) == Zone.CENTER }
        val centerLabel = centerObstacle?.detection?.label?.replaceFirstChar { it.uppercase() } ?: "Obstacle"
        val msgMoveLeft = "$centerLabel ahead. Move left."
        val msgMoveRight = "$centerLabel ahead. Move right."

        // 4. Standard Walking Obstacle Routing
        return when {
            !centerBlocked -> {
                val hadObstacle = previousStatus != PathStatus.CLEAR
                previousStatus = PathStatus.CLEAR
                val speech = if (hadObstacle) MSG_PATH_CLEAR else null
                GuidanceOutput(PathStatus.CLEAR, speech, Zone.CENTER, false)
            }
            centerBlocked && !leftBlocked && !rightBlocked -> {
                previousStatus = PathStatus.PARTIALLY_BLOCKED
                GuidanceOutput(PathStatus.PARTIALLY_BLOCKED, msgMoveLeft, Zone.CENTER, false)
            }
            centerBlocked && !leftBlocked -> {
                previousStatus = PathStatus.PARTIALLY_BLOCKED
                GuidanceOutput(PathStatus.PARTIALLY_BLOCKED, msgMoveLeft, Zone.CENTER, false)
            }
            centerBlocked && !rightBlocked -> {
                previousStatus = PathStatus.PARTIALLY_BLOCKED
                GuidanceOutput(PathStatus.PARTIALLY_BLOCKED, msgMoveRight, Zone.CENTER, false)
            }
            else -> {
                previousStatus = PathStatus.BLOCKED
                GuidanceOutput(PathStatus.BLOCKED, MSG_PATH_BLOCKED, Zone.CENTER, false)
            }
        }
    }

    /**
     * Map normalized horizontal coordinate to Zone.
     */
    fun getZone(centerX: Float): Zone {
        return when {
            centerX < LEFT_BOUNDARY -> Zone.LEFT
            centerX <= RIGHT_BOUNDARY -> Zone.CENTER
            else -> Zone.RIGHT
        }
    }

    /**
     * True if obstacle is within proximity thresholds that require walking avoidance.
     */
    private fun isObstacleRelevant(res: DetectionResult): Boolean {
        if (res.distanceBucket == DistanceBucket.FAR) return false
        if (res.distanceBucket == DistanceBucket.IMMEDIATE) return true
        return res.detection.area >= AREA_MEDIUM
    }

    /**
     * Rate-limits identical or repetitive spoken instructions.
     */
    private fun throttleSpeech(speech: String?): String? {
        if (speech == null) return null
        val now = System.currentTimeMillis()

        // Emergency vehicle stop always bypasses normal throttling
        if (speech == MSG_VEHICLE_STOP) {
            if (speech != lastSpeech || (now - lastSpeakTimeMs) >= 1500L) {
                lastSpeech = speech
                lastSpeakTimeMs = now
                return speech
            }
            return null
        }

        if (speech == lastSpeech && (now - lastSpeakTimeMs) < minSpeakGapMs) {
            return null
        }

        lastSpeech = speech
        lastSpeakTimeMs = now
        return speech
    }

    fun reset() {
        lastSpeech = null
        lastSpeakTimeMs = 0L
        previousStatus = PathStatus.CLEAR
    }
}
