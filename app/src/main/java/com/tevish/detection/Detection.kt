package com.tevish.detection

import android.graphics.RectF

/**
 * Represents a single detected object from the object detector.
 *
 * @param label The class label (e.g., "person", "car", "chair")
 * @param confidence Detection confidence score [0.0, 1.0]
 * @param boundingBox Normalized bounding box [0.0, 1.0] in image coordinates
 * @param timestamp System time in milliseconds when this detection was produced
 */
data class Detection(
    val label: String,
    val confidence: Float,
    val boundingBox: RectF,
    val timestamp: Long = System.currentTimeMillis(),
    val explicitArea: Float? = null,
    val explicitCenterX: Float? = null,
    val explicitCenterY: Float? = null,
    val explicitLeft: Float? = null,
    val explicitTop: Float? = null,
    val explicitRight: Float? = null,
    val explicitBottom: Float? = null
) {
    val left: Float
        get() = explicitLeft ?: boundingBox.left

    val top: Float
        get() = explicitTop ?: boundingBox.top

    val right: Float
        get() = explicitRight ?: boundingBox.right

    val bottom: Float
        get() = explicitBottom ?: boundingBox.bottom

    /**
     * Center X of the bounding box, normalized [0.0, 1.0].
     * 0.0 = far left, 0.5 = center, 1.0 = far right.
     */
    val centerX: Float
        get() = explicitCenterX ?: ((left + right) / 2f)

    /**
     * Center Y of the bounding box, normalized [0.0, 1.0].
     * 0.0 = top, 1.0 = bottom.
     */
    val centerY: Float
        get() = explicitCenterY ?: ((top + bottom) / 2f)

    /**
     * Height of the bounding box in normalized coordinates.
     */
    val boxHeight: Float
        get() = bottom - top

    /**
     * Width of the bounding box in normalized coordinates.
     */
    val boxWidth: Float
        get() = right - left

    /**
     * Area of the bounding box (normalized, used for approach tracking).
     */
    val area: Float
        get() = explicitArea ?: (boxWidth * boxHeight)
}
