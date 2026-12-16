package com.tevish.priority

import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CooldownTrackerTest {

    private lateinit var tracker: CooldownTracker

    @Before
    fun setup() {
        tracker = CooldownTracker(cooldownMs = 1000L)
    }

    @Test
    fun `new detection is not on cooldown`() {
        val key = tracker.makeKey("person", Direction.AHEAD)
        assertFalse(tracker.isOnCooldown(key, DistanceBucket.NEAR))
    }

    @Test
    fun `registered detection is on cooldown immediately after`() {
        val key = tracker.makeKey("person", Direction.AHEAD)
        tracker.registerAnnouncement(key, DistanceBucket.NEAR)
        assertTrue(tracker.isOnCooldown(key, DistanceBucket.NEAR))
    }

    @Test
    fun `cooldown resets if distance transitions to IMMEDIATE`() {
        val key = tracker.makeKey("person", Direction.AHEAD)
        tracker.registerAnnouncement(key, DistanceBucket.NEAR)

        // When obstacle suddenly becomes IMMEDIATE, cooldown should be bypassed
        assertFalse(tracker.isOnCooldown(key, DistanceBucket.IMMEDIATE))
    }

    @Test
    fun `different directions have independent cooldown keys`() {
        val keyLeft = tracker.makeKey("person", Direction.LEFT)
        val keyRight = tracker.makeKey("person", Direction.RIGHT)

        tracker.registerAnnouncement(keyLeft, DistanceBucket.NEAR)
        assertTrue(tracker.isOnCooldown(keyLeft, DistanceBucket.NEAR))
        assertFalse(tracker.isOnCooldown(keyRight, DistanceBucket.NEAR))
    }
}
