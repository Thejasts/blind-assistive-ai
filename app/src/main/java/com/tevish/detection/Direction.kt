package com.tevish.detection

/**
 * Directional classification based on where an object appears
 * in the camera frame (horizontal position).
 *
 * Bounding box center X mapping:
 *   0.00 – 0.15 → FAR_LEFT
 *   0.15 – 0.35 → LEFT
 *   0.35 – 0.65 → AHEAD
 *   0.65 – 0.85 → RIGHT
 *   0.85 – 1.00 → FAR_RIGHT
 */
enum class Direction(val label: String) {
    FAR_LEFT("far left"),
    LEFT("left"),
    AHEAD("ahead"),
    RIGHT("right"),
    FAR_RIGHT("far right");

    companion object {
        /**
         * Determine direction from the horizontal center position of a bounding box.
         *
         * @param centerX Normalized horizontal center [0.0, 1.0]
         * @return The direction bucket
         */
        fun fromCenterX(centerX: Float): Direction {
            return when {
                centerX < 0.15f -> FAR_LEFT
                centerX < 0.35f -> LEFT
                centerX < 0.65f -> AHEAD
                centerX < 0.85f -> RIGHT
                else -> FAR_RIGHT
            }
        }
    }
}
