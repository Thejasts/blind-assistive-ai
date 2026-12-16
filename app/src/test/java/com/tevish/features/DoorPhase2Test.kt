package com.tevish.features

import android.graphics.RectF
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Detection
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 2 Unit Tests for Door & Entrance Detection (Feature 10).
 * Covers:
 *   - Directional positioning (left, ahead, right)
 *   - Open vs closed vs doorway state phrasing
 *   - Blocked doorway recognition
 *   - Integration with TFLite detection list
 */
class DoorPhase2Test {

    private lateinit var detector: DoorDetector

    @Before
    fun setup() {
        detector = DoorDetector()
    }

    @Test
    fun `door result speech formats direction and open-closed state correctly`() {
        val openLeft = DoorDetector.DoorResult(
            state = DoorDetector.DoorState.OPEN_DOOR,
            direction = Direction.LEFT,
            distanceBucket = DistanceBucket.MID,
            isBlocked = false,
            boundingBox = RectF(0.1f, 0.2f, 0.4f, 0.8f),
            confidence = 0.85f
        )
        assertEquals("Open door left.", openLeft.toSpeech())

        val closedAheadNear = DoorDetector.DoorResult(
            state = DoorDetector.DoorState.CLOSED_DOOR,
            direction = Direction.AHEAD,
            distanceBucket = DistanceBucket.NEAR,
            isBlocked = false,
            boundingBox = RectF(0.35f, 0.2f, 0.65f, 0.8f),
            confidence = 0.88f
        )
        assertEquals("Closed door ahead, near.", closedAheadNear.toSpeech())

        val doorwayRight = DoorDetector.DoorResult(
            state = DoorDetector.DoorState.DOORWAY,
            direction = Direction.RIGHT,
            distanceBucket = DistanceBucket.MID,
            isBlocked = false,
            boundingBox = RectF(0.6f, 0.2f, 0.9f, 0.8f),
            confidence = 0.80f
        )
        assertEquals("Doorway right.", doorwayRight.toSpeech())
    }

    @Test
    fun `blocked doorway overrides standard door speech with warning`() {
        val blockedDoor = DoorDetector.DoorResult(
            state = DoorDetector.DoorState.OPEN_DOOR,
            direction = Direction.AHEAD,
            distanceBucket = DistanceBucket.NEAR,
            isBlocked = true,
            boundingBox = RectF(0.3f, 0.2f, 0.7f, 0.8f),
            confidence = 0.85f
        )
        assertEquals("Doorway blocked.", blockedDoor.toSpeech())
    }

    @Test
    fun `evaluate extracts door detection from object detector results`() {
        val detections = listOf(
            DetectionResult(
                Detection("person", 0.9f, RectF(0f, 0f, 0.2f, 0.5f), 100L, explicitLeft = 0f, explicitTop = 0f, explicitRight = 0.2f, explicitBottom = 0.5f),
                Direction.FAR_LEFT,
                DistanceBucket.FAR
            ),
            DetectionResult(
                Detection("door", 0.82f, RectF(0.35f, 0.1f, 0.65f, 0.9f), 100L, explicitLeft = 0.35f, explicitTop = 0.1f, explicitRight = 0.65f, explicitBottom = 0.9f),
                Direction.AHEAD,
                DistanceBucket.NEAR
            )
        )

        val result = detector.evaluate(detections, bitmap = null)
        assertNotNull(result)
        assertEquals(Direction.AHEAD, result?.direction)
        assertEquals(DistanceBucket.NEAR, result?.distanceBucket)
        assertFalse(result!!.isBlocked)
    }

    @Test
    fun `evaluate marks door as blocked when foreground obstacle intersects`() {
        val detections = listOf(
            DetectionResult(
                Detection("door", 0.85f, RectF(0.3f, 0.1f, 0.7f, 0.9f), 100L, explicitLeft = 0.3f, explicitTop = 0.1f, explicitRight = 0.7f, explicitBottom = 0.9f),
                Direction.AHEAD,
                DistanceBucket.MID
            ),
            // Closer obstacle overlapping door center
            DetectionResult(
                Detection("chair", 0.88f, RectF(0.4f, 0.5f, 0.6f, 0.85f), 100L, explicitLeft = 0.4f, explicitTop = 0.5f, explicitRight = 0.6f, explicitBottom = 0.85f),
                Direction.AHEAD,
                DistanceBucket.NEAR
            )
        )

        val result = detector.evaluate(detections, bitmap = null)
        assertNotNull(result)
        assertTrue(result!!.isBlocked)
        assertEquals("Doorway blocked.", result.toSpeech())
    }
}
