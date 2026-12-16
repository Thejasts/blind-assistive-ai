package com.tevish.priority

import android.util.Log

/**
 * Tracks bounding box area over time to detect approaching objects.
 *
 * If the bounding box area of an object increases rapidly over a sliding
 * window of frames, the object is classified as APPROACHING.
 *
 * Uses temporal consistency — requires the growth trend across multiple
 * frames, not a single-frame spike.
 */
class ApproachTracker {

    companion object {
        private const val TAG = "ApproachTracker"

        /** Number of frames in the sliding window */
        private const val WINDOW_SIZE = 5

        /** Area increase threshold (30% increase over window) */
        private const val GROWTH_THRESHOLD = 0.30f

        /** Maximum age of a tracking entry before it's discarded (ms) */
        private const val MAX_ENTRY_AGE_MS = 2000L
    }

    /**
     * Tracking entry for one object.
     */
    private data class TrackEntry(
        val areas: ArrayDeque<Float> = ArrayDeque(WINDOW_SIZE),
        var lastUpdateMs: Long = 0
    )

    private val tracks = mutableMapOf<String, TrackEntry>()

    /**
     * Update tracking with a new area observation and check if approaching.
     *
     * @param label Object class label (used as tracking key)
     * @param area Current bounding box area (normalized)
     * @return true if the object appears to be approaching
     */
    fun isApproaching(label: String, area: Float): Boolean {
        val now = System.currentTimeMillis()
        val key = label.lowercase()

        val entry = tracks.getOrPut(key) { TrackEntry() }

        // Discard stale tracking data
        if (now - entry.lastUpdateMs > MAX_ENTRY_AGE_MS && entry.areas.isNotEmpty()) {
            entry.areas.clear()
        }

        // Add new area observation
        if (entry.areas.size >= WINDOW_SIZE) {
            entry.areas.removeFirst()
        }
        entry.areas.addLast(area)
        entry.lastUpdateMs = now

        // Need at least 3 observations for reliable detection
        if (entry.areas.size < 3) return false

        // Check if area is consistently growing
        return checkGrowthTrend(entry.areas)
    }

    /**
     * Check if area shows a consistent growth trend.
     *
     * Requirements:
     *   1. Latest area > earliest area by GROWTH_THRESHOLD
     *   2. More than half of consecutive frame pairs show growth
     */
    private fun checkGrowthTrend(areas: ArrayDeque<Float>): Boolean {
        val first = areas.first()
        val last = areas.last()

        if (first <= 0f) return false

        // Check overall growth
        val growthRatio = (last - first) / first
        if (growthRatio < GROWTH_THRESHOLD) return false

        // Check temporal consistency: majority of consecutive pairs must show increase
        var growingPairs = 0
        val areaList = areas.toList()
        for (i in 1 until areaList.size) {
            if (areaList[i] > areaList[i - 1]) {
                growingPairs++
            }
        }

        val totalPairs = areaList.size - 1
        val isConsistent = growingPairs > totalPairs / 2

        if (isConsistent) {
            Log.d(TAG, "Object approaching: growth=${(growthRatio * 100).toInt()}%, " +
                    "consistent=$growingPairs/$totalPairs pairs")
        }

        return isConsistent
    }

    /**
     * Clean up stale tracking entries.
     */
    fun cleanup() {
        val now = System.currentTimeMillis()
        tracks.entries.removeAll { (_, entry) ->
            now - entry.lastUpdateMs > MAX_ENTRY_AGE_MS * 2
        }
    }

    /**
     * Reset all tracking data.
     */
    fun reset() {
        tracks.clear()
    }
}
