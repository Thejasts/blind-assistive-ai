package com.tevish.priority

import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket

/**
 * Special priority handling for vehicle classes.
 *
 * Vehicle classes: car, bus, truck, motorcycle, bicycle
 *
 * If a vehicle is:
 *   - AHEAD
 *   - NEAR or IMMEDIATE
 *   - APPROACHING
 * → increase priority significantly and trigger urgent audio/haptic feedback.
 */
object VehiclePriority {

    private val VEHICLE_LABELS = setOf(
        "car", "bus", "truck", "motorcycle", "bicycle"
    )

    /**
     * Check if the label is a vehicle class.
     */
    fun isVehicle(label: String): Boolean {
        return label.lowercase() in VEHICLE_LABELS
    }

    /**
     * Get priority boost for a vehicle detection.
     *
     * Higher boost for:
     *   - Closer vehicles
     *   - Vehicles ahead (in path)
     */
    fun getBoost(result: DetectionResult): Float {
        if (!isVehicle(result.detection.label)) return 0f

        var boost = 20f // Base vehicle boost

        // Distance-based boost
        boost += when (result.distanceBucket) {
            DistanceBucket.IMMEDIATE -> 50f
            DistanceBucket.NEAR -> 30f
            DistanceBucket.MID -> 10f
            DistanceBucket.FAR -> 0f
        }

        // Direction-based boost
        boost += when (result.direction) {
            Direction.AHEAD -> 20f
            Direction.LEFT, Direction.RIGHT -> 10f
            Direction.FAR_LEFT, Direction.FAR_RIGHT -> 0f
        }

        return boost
    }

    /**
     * Check if this vehicle detection should trigger urgent feedback.
     *
     * Urgent = vehicle + ahead + (near|immediate) + approaching
     */
    fun isUrgent(result: DetectionResult, isApproaching: Boolean): Boolean {
        if (!isVehicle(result.detection.label)) return false

        val isAhead = result.direction == Direction.AHEAD ||
                result.direction == Direction.LEFT ||
                result.direction == Direction.RIGHT

        val isClose = result.distanceBucket == DistanceBucket.IMMEDIATE ||
                result.distanceBucket == DistanceBucket.NEAR

        return isAhead && isClose && isApproaching
    }
}
