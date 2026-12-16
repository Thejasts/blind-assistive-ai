package com.tevish.distance

/**
 * Coarse distance classification.
 *
 * Never claims centimeter-level accuracy — these are approximate buckets
 * derived from bounding box height and known object sizes.
 *
 *   IMMEDIATE  → < 1m
 *   NEAR       → 1–3m
 *   MID        → 3–6m
 *   FAR        → > 6m
 */
enum class DistanceBucket(val label: String, val minMeters: Float, val maxMeters: Float) {
    IMMEDIATE("immediate", 0f, 1f),
    NEAR("near", 1f, 3f),
    MID("mid range", 3f, 6f),
    FAR("far", 6f, Float.MAX_VALUE);

    companion object {
        /**
         * Classify an estimated distance into a bucket.
         *
         * @param distanceMeters Estimated distance in meters
         * @return The corresponding distance bucket
         */
        fun fromDistance(distanceMeters: Float): DistanceBucket {
            return when {
                distanceMeters < 1f -> IMMEDIATE
                distanceMeters < 3f -> NEAR
                distanceMeters < 6f -> MID
                else -> FAR
            }
        }
    }
}
