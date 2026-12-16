package com.tevish.priority

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ApproachTrackerTest {

    private lateinit var tracker: ApproachTracker

    @Before
    fun setup() {
        tracker = ApproachTracker()
    }

    @Test
    fun `single frame does not register as approaching`() {
        assertFalse(tracker.isApproaching("car", 0.05f))
    }

    @Test
    fun `stable bounding box does not register as approaching`() {
        tracker.isApproaching("chair", 0.10f)
        tracker.isApproaching("chair", 0.10f)
        tracker.isApproaching("chair", 0.105f)
        assertFalse(tracker.isApproaching("chair", 0.10f))
    }

    @Test
    fun `rapidly expanding bounding box registers as approaching`() {
        tracker.isApproaching("vehicle", 0.05f)
        tracker.isApproaching("vehicle", 0.07f)
        tracker.isApproaching("vehicle", 0.09f)
        // Area growth from 0.05 to 0.12 is >30% growth
        val approaching = tracker.isApproaching("vehicle", 0.12f)
        assertTrue(approaching)
    }

    @Test
    fun `shrinking bounding box receding does not register as approaching`() {
        tracker.isApproaching("car", 0.20f)
        tracker.isApproaching("car", 0.16f)
        tracker.isApproaching("car", 0.12f)
        assertFalse(tracker.isApproaching("car", 0.08f))
    }
}
