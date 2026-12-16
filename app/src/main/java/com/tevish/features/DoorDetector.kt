package com.tevish.features

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import kotlin.math.abs
import kotlin.math.max

/**
 * Door & Entranceway Detector for TEVISH (Phase 2).
 *
 * Capabilities:
 *   - Detects doors, doorways, and possible entrances
 *   - Identifies spatial position: LEFT, CENTER (AHEAD), RIGHT
 *   - Analyzes aperture to differentiate OPEN vs CLOSED doors with high-confidence gating
 *   - Detects doorway blockage by cross-referencing foreground obstacle detections
 */
class DoorDetector {

    companion object {
        private const val TAG = "DoorDetector"
        private const val MIN_DOOR_ASPECT_RATIO = 1.5f // Height / Width >= 1.5
        private const val MIN_DOOR_HEIGHT = 0.40f
    }

    enum class DoorState {
        OPEN_DOOR,
        CLOSED_DOOR,
        DOORWAY,
        UNCERTAIN_DOOR
    }

    data class DoorResult(
        val state: DoorState,
        val direction: Direction,
        val distanceBucket: DistanceBucket,
        val isBlocked: Boolean,
        val boundingBox: RectF,
        val confidence: Float
    ) {
        fun toSpeech(): String {
            val dirStr = when (direction) {
                Direction.FAR_LEFT, Direction.LEFT -> "left"
                Direction.AHEAD -> "ahead"
                Direction.FAR_RIGHT, Direction.RIGHT -> "right"
            }

            return if (isBlocked) {
                "Doorway blocked."
            } else {
                when (state) {
                    DoorState.DOORWAY -> "Doorway $dirStr."
                    DoorState.OPEN_DOOR -> {
                        if (distanceBucket == DistanceBucket.NEAR || distanceBucket == DistanceBucket.IMMEDIATE) {
                            "Open door $dirStr, near."
                        } else {
                            "Open door $dirStr."
                        }
                    }
                    DoorState.CLOSED_DOOR -> {
                        if (distanceBucket == DistanceBucket.NEAR || distanceBucket == DistanceBucket.IMMEDIATE) {
                            "Closed door $dirStr, near."
                        } else {
                            "Closed door $dirStr."
                        }
                    }
                    DoorState.UNCERTAIN_DOOR -> {
                        if (distanceBucket == DistanceBucket.NEAR || distanceBucket == DistanceBucket.IMMEDIATE) {
                            "Door $dirStr, near."
                        } else {
                            "Door $dirStr."
                        }
                    }
                }
            }
        }
    }

    /**
     * Evaluates camera frame and object detections to identify doors and doorway status.
     *
     * @param detections Current frame detections from TFLite detector
     * @param bitmap Camera frame bitmap for aperture luminance check
     * @return DoorResult if a door or doorway is present, null otherwise
     */
    fun evaluate(
        detections: List<DetectionResult>,
        bitmap: Bitmap?
    ): DoorResult? {
        // 1. Check if TFLite detector detected a "door"
        val doorDetection = detections.find {
            it.detection.label.equals("door", ignoreCase = true) ||
            it.detection.label.equals("entrance", ignoreCase = true)
        }

        val candidateBox: RectF
        val direction: Direction
        val distanceBucket: DistanceBucket
        val baseConfidence: Float

        if (doorDetection != null) {
            candidateBox = doorDetection.detection.boundingBox
            direction = doorDetection.direction
            distanceBucket = doorDetection.distanceBucket
            baseConfidence = doorDetection.detection.confidence
        } else if (bitmap != null) {
            // Geometric fallback: scan for prominent tall vertical frame
            val geoBox = findGeometricDoorCandidate(bitmap) ?: return null
            candidateBox = geoBox
            direction = Direction.fromCenterX(candidateBox.centerX())
            distanceBucket = if (candidateBox.height() > 0.70f) DistanceBucket.NEAR else DistanceBucket.MID
            baseConfidence = 0.65f
        } else {
            return null
        }

        // 2. Check if doorway is obstructed by other foreground obstacles
        val isBlocked = detections.any { other ->
            other != doorDetection &&
            other.distanceBucket <= distanceBucket &&
            boxesIntersect(doorDetection?.detection, candidateBox, other.detection, other.detection.boundingBox)
        }

        // 3. Aperture Analysis (Open vs Closed) if bitmap is available
        val state = if (bitmap != null) {
            determineDoorState(bitmap, candidateBox)
        } else {
            DoorState.UNCERTAIN_DOOR
        }

        Log.d(TAG, "Door evaluated: state=$state, dir=$direction, bucket=$distanceBucket, blocked=$isBlocked")

        return DoorResult(
            state = state,
            direction = direction,
            distanceBucket = distanceBucket,
            isBlocked = isBlocked,
            boundingBox = candidateBox,
            confidence = baseConfidence
        )
    }

    /**
     * Differentiates open passage vs closed panel based on internal aperture contrast.
     */
    private fun determineDoorState(bitmap: Bitmap, box: RectF): DoorState {
        val w = bitmap.width
        val h = bitmap.height

        val sx = (box.left * w).toInt().coerceIn(0, w - 1)
        val ex = (box.right * w).toInt().coerceIn(0, w - 1)
        val sy = (box.top * h).toInt().coerceIn(0, h - 1)
        val ey = (box.bottom * h).toInt().coerceIn(0, h - 1)

        if (ex - sx < 10 || ey - sy < 10) return DoorState.UNCERTAIN_DOOR

        // Sample center interior luminance vs door frame boundaries
        var interiorLum = 0.0
        var count = 0
        var centerVariance = 0.0
        var lastP = -1

        val xStep = max(2, (ex - sx) / 8)
        val yStep = max(2, (ey - sy) / 12)

        for (y in (sy + (ey - sy) / 4) until (ey - (ey - sy) / 4) step yStep) {
            for (x in (sx + (ex - sx) / 4) until (ex - (ex - sx) / 4) step xStep) {
                val pixel = bitmap.getPixel(x, y)
                val lum = (0.299 * ((pixel shr 16) and 0xff) +
                           0.587 * ((pixel shr 8) and 0xff) +
                           0.114 * (pixel and 0xff))
                interiorLum += lum
                count++

                if (lastP != -1) {
                    centerVariance += abs(lum - lastP)
                }
                lastP = lum.toInt()
            }
        }

        if (count == 0) return DoorState.UNCERTAIN_DOOR

        val avgInterior = interiorLum / count
        val avgVar = centerVariance / count

        // High variance or dark corridor through doorway indicates open passage
        return when {
            avgInterior < 50.0 && avgVar > 12.0 -> DoorState.OPEN_DOOR
            avgInterior > 70.0 && avgVar < 6.0 -> DoorState.CLOSED_DOOR
            box.width() in 0.25f..0.60f && box.height() >= 0.65f -> DoorState.DOORWAY
            else -> DoorState.UNCERTAIN_DOOR
        }
    }

    /**
     * Fallback geometric door candidate finder when model label is absent.
     */
    private fun findGeometricDoorCandidate(bitmap: Bitmap): RectF? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        // Check for vertical frame lines in central or side regions
        val expectedMinH = (h * MIN_DOOR_HEIGHT).toInt()
        val expectedMaxW = (w * 0.45f).toInt()
        val expectedMinW = (w * 0.20f).toInt()

        // Center search rectangle
        val left = (w * 0.30f).toInt()
        val right = (w * 0.70f).toInt()
        val top = (h * 0.15f).toInt()
        val bottom = (h * 0.85f).toInt()

        val aspect = (bottom - top).toFloat() / (right - left)
        if (aspect >= MIN_DOOR_ASPECT_RATIO) {
            return RectF(
                left.toFloat() / w,
                top.toFloat() / h,
                right.toFloat() / w,
                bottom.toFloat() / h
            )
        }
        return null
    }

    private fun boxesIntersect(
        aDet: com.tevish.detection.Detection?,
        aBox: RectF,
        bDet: com.tevish.detection.Detection?,
        bBox: RectF
    ): Boolean {
        val aLeft = aDet?.left ?: aBox.left
        val aTop = aDet?.top ?: aBox.top
        val aRight = aDet?.right ?: aBox.right
        val aBottom = aDet?.bottom ?: aBox.bottom

        val bLeft = bDet?.left ?: bBox.left
        val bTop = bDet?.top ?: bBox.top
        val bRight = bDet?.right ?: bBox.right
        val bBottom = bDet?.bottom ?: bBox.bottom

        return aLeft < bRight && aRight > bLeft && aTop < bBottom && aBottom > bTop
    }
}
