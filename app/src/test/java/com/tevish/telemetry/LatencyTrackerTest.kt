package com.tevish.telemetry

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for LatencyTracker.
 */
class LatencyTrackerTest {

    private lateinit var tracker: LatencyTracker

    @Before
    fun setUp() {
        tracker = LatencyTracker()
    }

    @Test
    fun `initial stats are zero`() {
        val stats = tracker.stats.value
        assertEquals(0L, stats.avgMs)
        assertEquals(0L, stats.p50Ms)
        assertEquals(0L, stats.p95Ms)
        assertEquals(0f, stats.fps, 0.01f)
        assertEquals(0, stats.sampleCount)
    }

    @Test
    fun `marking stages and finalizing records timing`() {
        tracker.markCapture()
        Thread.sleep(5)
        tracker.markPreprocess()
        Thread.sleep(5)
        tracker.markInference()
        Thread.sleep(5)
        tracker.markDistance()
        Thread.sleep(5)
        tracker.markPriority()
        tracker.markOutputAndFinalize()

        val timings = tracker.lastTimings.value
        assertTrue("Total should be > 0, was ${timings.totalMs}", timings.totalMs > 0)

        val stats = tracker.stats.value
        assertEquals(1, stats.sampleCount)
        assertTrue(stats.avgMs > 0)
    }

    @Test
    fun `reset clears all data`() {
        tracker.markCapture()
        tracker.markPreprocess()
        tracker.markInference()
        tracker.markDistance()
        tracker.markPriority()
        tracker.markOutputAndFinalize()

        assertTrue(tracker.stats.value.sampleCount > 0)

        tracker.reset()

        assertEquals(0, tracker.stats.value.sampleCount)
        assertEquals(0L, tracker.stats.value.avgMs)
    }
}
