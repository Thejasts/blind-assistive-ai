package com.tevish.priority

import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import android.util.Log

/**
 * Prevents repeated announcements of the same object.
 *
 * Key: "label + direction" (e.g., "person_AHEAD")
 * Default cooldown: 4 seconds
 *
 * Cooldown resets when distance changes significantly
 * (e.g., NEAR → IMMEDIATE), because that's new safety-relevant information.
 */
class CooldownTracker(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS
) {

    companion object {
        private const val TAG = "CooldownTracker"
        const val DEFAULT_COOLDOWN_MS = 4000L
        const val STATIONARY_SUPPRESS_MS = 25000L // Do not repeat stationary object in same place for 25s
    }

    /**
     * Tracked cooldown entry.
     */
    private data class CooldownEntry(
        val lastAnnouncedMs: Long,
        val lastBucket: DistanceBucket
    )

    private val cooldowns = mutableMapOf<String, CooldownEntry>()

    /**
     * Create a cooldown key from label and direction.
     */
    fun makeKey(label: String, direction: Direction): String {
        return "${label}_${direction.name}"
    }

    /**
     * Check if this detection is currently on cooldown.
     *
     * @param key The cooldown key (label + direction)
     * @param currentBucket Current distance bucket
     * @return true if the detection should be suppressed
     */
    fun isOnCooldown(key: String, currentBucket: DistanceBucket): Boolean {
        val entry = cooldowns[key] ?: return false

        val elapsed = System.currentTimeMillis() - entry.lastAnnouncedMs

        // Distance changed significantly toward user (e.g. NEAR -> IMMEDIATE) -> reset cooldown
        if (isSignificantApproach(entry.lastBucket, currentBucket)) {
            Log.d(TAG, "Cooldown reset for $key: ${entry.lastBucket} → $currentBucket")
            return false
        }

        // If the object is in the exact same distance bucket and not IMMEDIATE hazard,
        // suppress re-announcements for 25 seconds to avoid repetitive spam
        if (entry.lastBucket == currentBucket && currentBucket != DistanceBucket.IMMEDIATE) {
            return elapsed < STATIONARY_SUPPRESS_MS
        }

        // Normal cooldown for shifting objects
        return elapsed < cooldownMs
    }

    /**
     * Register that a detection was announced.
     */
    fun registerAnnouncement(key: String, bucket: DistanceBucket) {
        cooldowns[key] = CooldownEntry(
            lastAnnouncedMs = System.currentTimeMillis(),
            lastBucket = bucket
        )
    }

    /**
     * Check if the distance change is significant enough to warrant re-announcement.
     * Specifically: the object moved significantly closer to the user.
     */
    private fun isSignificantApproach(
        previousBucket: DistanceBucket,
        currentBucket: DistanceBucket
    ): Boolean {
        val prevOrdinal = previousBucket.ordinal
        val currOrdinal = currentBucket.ordinal

        // Object moved closer by at least one bucket
        // DistanceBucket ordinals: IMMEDIATE(0) < NEAR(1) < MID(2) < FAR(3)
        return currOrdinal < prevOrdinal
    }

    /**
     * Clean up expired cooldown entries.
     * Call periodically to prevent memory growth.
     */
    fun cleanup() {
        val now = System.currentTimeMillis()
        cooldowns.entries.removeAll { (_, entry) ->
            now - entry.lastAnnouncedMs > cooldownMs * 3
        }
    }

    /**
     * Reset all cooldowns.
     */
    fun reset() {
        cooldowns.clear()
    }
}
