package com.tevish.distance

import android.graphics.RectF
import android.util.Log

/**
 * Estimates approximate metric distance and safety buckets using pinhole camera optics.
 *
 * Formula:
 *   distance ≈ (referenceHeight × calibrationFactor × focalLengthPixels) / boundingBoxHeightPixels
 *
 * Notice: This is an approximation for safety categories (IMMEDIATE, NEAR, MID, FAR).
 * It does NOT claim exact centimeter accuracy.
 */
class DistanceModule {

    companion object {
        private const val TAG = "DistanceModule"

        /**
         * Default focal length in pixels for ~70° FOV at 320px image width:
         * focal_length_px ≈ (image_width / 2) / tan(FOV / 2) ≈ 228px
         */
        private const val DEFAULT_FOCAL_LENGTH_PX = 228f
    }

    private var focalLengthPx: Float = DEFAULT_FOCAL_LENGTH_PX
    private var imageHeight: Int = 320

    /**
     * Update camera optical intrinsics when available.
     */
    fun updateCameraParams(focalLengthMm: Float, sensorHeightMm: Float, imageHeightPx: Int) {
        if (sensorHeightMm > 0f && imageHeightPx > 0) {
            this.focalLengthPx = (focalLengthMm / sensorHeightMm) * imageHeightPx
            this.imageHeight = imageHeightPx
            Log.d(TAG, "Camera params updated: focalLengthPx=$focalLengthPx, imageHeight=$imageHeightPx")
        }
    }

    /**
     * Estimate metric distance to an object based on its bounding box height.
     *
     * @param label Object class label for height lookup
     * @param boundingBoxHeightNormalized Bounding box height as fraction of image [0.0, 1.0]
     * @return Estimated distance in meters, or null if estimation is unreliable
     */
    fun estimateDistance(label: String, boundingBoxHeightNormalized: Float): Float? {
        val calibration = HeightTable.getCalibration(label)

        if (boundingBoxHeightNormalized < calibration.minValidBboxHeight || boundingBoxHeightNormalized > 1.0f) {
            Log.v(TAG, "Rejecting invalid box height $boundingBoxHeightNormalized for $label")
            return null
        }

        val bbHeightPx = boundingBoxHeightNormalized * imageHeight
        if (bbHeightPx <= 0f) return null

        val effectiveHeight = calibration.referenceHeightMeters * calibration.calibrationFactor
        val distance = (effectiveHeight * focalLengthPx) / bbHeightPx

        // Clamp to realistic bounds [0.2m, 35m]
        return distance.coerceIn(0.2f, 35.0f)
    }

    /**
     * Estimate distance and map into safety category bucket.
     *
     * @param label Object class label
     * @param boundingBoxHeightNormalized Bounding box height [0.0, 1.0]
     * @return DistanceBucket, defaults to FAR if estimation fails
     */
    fun estimateBucket(label: String, boundingBoxHeightNormalized: Float): DistanceBucket {
        val distance = estimateDistance(label, boundingBoxHeightNormalized)
        val bucket = if (distance != null) {
            DistanceBucket.fromDistance(distance)
        } else {
            DistanceBucket.FAR
        }

        // Structured debug logging
        Log.d(TAG, "DistanceEstimate -> Object: $label, BBox Height: ${"%.3f".format(boundingBoxHeightNormalized)}, " +
                "Estimated Distance: ${distance?.let { "%.2fm".format(it) } ?: "N/A"}, Bucket: ${bucket.name}")

        return bucket
    }

    /**
     * Helper to estimate bucket directly from a normalized RectF.
     */
    fun estimateBucketFromRect(label: String, box: RectF): DistanceBucket {
        return estimateBucket(label, box.height())
    }
}
