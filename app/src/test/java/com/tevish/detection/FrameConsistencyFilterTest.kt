package com.tevish.detection

import android.graphics.RectF
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for FrameConsistencyFilter.
 *
 * Verifies that:
 *   - Detections below the required streak are filtered out
 *   - Detections that reach the streak are passed through
 *   - Labels that disappear reset their streak
 *   - reset() clears all state
 */
class FrameConsistencyFilterTest {

    private lateinit var filter: FrameConsistencyFilter

    private fun makeDetection(label: String) = Detection(
        label = label,
        confidence = 0.9f,
        boundingBox = RectF(0.2f, 0.2f, 0.8f, 0.8f),
        timestamp = System.currentTimeMillis()
    )

    @Before
    fun setUp() {
        filter = FrameConsistencyFilter(requiredStreak = 3)
    }

    @Test
    fun `single frame detection is filtered out`() {
        val result = filter.filter(listOf(makeDetection("person")))
        assertTrue("Should be empty before streak reached", result.isEmpty())
    }

    @Test
    fun `two consecutive frames are still filtered out`() {
        filter.filter(listOf(makeDetection("person")))
        val result = filter.filter(listOf(makeDetection("person")))
        assertTrue("Should still be empty after 2 frames", result.isEmpty())
    }

    @Test
    fun `three consecutive frames pass through`() {
        filter.filter(listOf(makeDetection("person")))
        filter.filter(listOf(makeDetection("person")))
        val result = filter.filter(listOf(makeDetection("person")))
        assertEquals("Should contain 1 detection after 3 frames", 1, result.size)
        assertEquals("person", result[0].label)
    }

    @Test
    fun `streak resets when label disappears`() {
        // Build up 2 frames of streak
        filter.filter(listOf(makeDetection("person")))
        filter.filter(listOf(makeDetection("person")))
        // Now person disappears
        filter.filter(emptyList())
        // Person comes back — streak should restart
        filter.filter(listOf(makeDetection("person")))
        filter.filter(listOf(makeDetection("person")))
        val result = filter.filter(listOf(makeDetection("person")))
        assertEquals("Should confirm after 3 new frames", 1, result.size)
    }

    @Test
    fun `label interruption resets streak`() {
        filter.filter(listOf(makeDetection("car")))
        filter.filter(listOf(makeDetection("car")))
        // Different label interrupts
        filter.filter(listOf(makeDetection("person")))
        // car returns — streak must restart
        filter.filter(listOf(makeDetection("car")))
        filter.filter(listOf(makeDetection("car")))
        val result = filter.filter(listOf(makeDetection("car")))
        assertEquals(1, result.size)
        assertEquals("car", result[0].label)
    }

    @Test
    fun `multiple labels tracked independently`() {
        // person and car both appear 3 times in a row
        repeat(3) {
            filter.filter(listOf(makeDetection("person"), makeDetection("car")))
        }
        val result = filter.filter(listOf(makeDetection("person"), makeDetection("car")))
        assertEquals("Both labels should pass through", 2, result.size)
    }

    @Test
    fun `reset clears all streak state`() {
        filter.filter(listOf(makeDetection("person")))
        filter.filter(listOf(makeDetection("person")))
        filter.reset()
        // After reset, streak restarts
        filter.filter(listOf(makeDetection("person")))
        filter.filter(listOf(makeDetection("person")))
        val result = filter.filter(listOf(makeDetection("person")))
        assertEquals("Streak should restart after reset", 1, result.size)
    }
}
