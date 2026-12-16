package com.tevish.detection

import android.graphics.RectF
import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 1 Object Detection & Consistency Filter Unit Tests.
 */
class ObjectDetectionPhase1Test {

    private fun createDetection(label: String, left: Float, top: Float, right: Float, bottom: Float, confidence: Float = 0.85f): Detection {
        return Detection(
            label = label,
            confidence = confidence,
            boundingBox = RectF(left, top, right, bottom),
            timestamp = System.currentTimeMillis(),
            explicitLeft = left,
            explicitTop = top,
            explicitRight = right,
            explicitBottom = bottom,
            explicitCenterX = (left + right) / 2f,
            explicitCenterY = (top + bottom) / 2f
        )
    }

    @Test
    fun `per-class confidence thresholds are configurable and accurate`() {
        val thresholds = TFLiteDetector.DetectionThresholds(
            personConfidence = 0.45f,
            carConfidence = 0.50f,
            bicycleConfidence = 0.45f,
            chairConfidence = 0.40f,
            bottleConfidence = 0.35f,
            defaultConfidence = 0.45f
        )

        assertEquals(0.45f, thresholds.getThreshold("person"), 0.001f)
        assertEquals(0.50f, thresholds.getThreshold("car"), 0.001f)
        assertEquals(0.50f, thresholds.getThreshold("bus"), 0.001f)
        assertEquals(0.45f, thresholds.getThreshold("bicycle"), 0.001f)
        assertEquals(0.40f, thresholds.getThreshold("chair"), 0.001f)
        assertEquals(0.35f, thresholds.getThreshold("bottle"), 0.001f)
        assertEquals(0.45f, thresholds.getThreshold("dog"), 0.001f)
    }

    @Test
    fun `two-of-three voting passes confirmed detection and filters single frame noise`() {
        val filter = FrameConsistencyFilter(requiredVotes = 2, windowSize = 3, minIou = 0.30f)

        val det1 = createDetection("person", 0.3f, 0.2f, 0.6f, 0.8f)
        val det2 = createDetection("person", 0.32f, 0.21f, 0.61f, 0.82f)

        // Frame 1: Only 1 vote -> filtered out
        val frame1 = filter.filter(listOf(det1))
        assertTrue("Frame 1 single occurrence should be filtered", frame1.isEmpty())

        // Frame 2: Same object with strong IoU -> 2 votes in window of 3 -> confirmed!
        val frame2 = filter.filter(listOf(det2))
        assertEquals("Frame 2 should confirm object with 2/3 votes", 1, frame2.size)
        assertEquals("person", frame2[0].label)
    }

    @Test
    fun `spatially separated objects with same label do not falsely reinforce streak`() {
        val filter = FrameConsistencyFilter(requiredVotes = 2, windowSize = 3, minIou = 0.30f)

        // Far left person (0.0 to 0.15)
        val leftPerson = createDetection("person", 0.0f, 0.2f, 0.15f, 0.8f)
        // Far right person (0.85 to 1.0)
        val rightPerson = createDetection("person", 0.85f, 0.2f, 1.0f, 0.8f)

        filter.filter(listOf(leftPerson))
        // Second frame contains different person across the screen (no IoU overlap, far center distance)
        val result = filter.filter(listOf(rightPerson))

        assertTrue("Distinct spatial objects should not falsely vote for each other", result.isEmpty())
    }
}
