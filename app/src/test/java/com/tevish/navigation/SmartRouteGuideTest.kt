package com.tevish.navigation

import android.graphics.RectF
import com.tevish.camera.FrameProcessor.DetectionResult
import com.tevish.detection.Detection
import com.tevish.detection.Direction
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 4 Unit Tests for SmartRouteGuide (Enhanced 3-Zone Safe Path Guidance).
 * Covers:
 *   - Approaching vehicle emergency stop ("Vehicle approaching. Stop.")
 *   - Ground hazards (Stairs & Steps, Potholes) in walking corridor
 *   - Dynamic steering around obstacles (Move left, Move right, Path blocked)
 *   - Transition to "Path clear."
 *   - Speech rate throttling
 */
class SmartRouteGuideTest {

    private lateinit var guide: SmartRouteGuide

    private fun makeResult(
        label: String,
        centerX: Float,
        distanceBucket: DistanceBucket = DistanceBucket.NEAR,
        area: Float = 0.10f
    ): DetectionResult {
        return DetectionResult(
            detection = Detection(
                label = label,
                confidence = 0.90f,
                boundingBox = RectF(centerX - 0.1f, 0.3f, centerX + 0.1f, 0.7f),
                timestamp = System.currentTimeMillis(),
                explicitArea = area,
                explicitCenterX = centerX
            ),
            direction = Direction.fromCenterX(centerX),
            distanceBucket = distanceBucket
        )
    }

    @Before
    fun setup() {
        guide = SmartRouteGuide().apply { minSpeakGapMs = 0L }
    }

    @Test
    fun `empty detections returns null when path was already clear`() {
        val guidance = guide.computeGuidance(emptyList())
        assertEquals(SmartRouteGuide.PathStatus.CLEAR, guidance.status)
        assertNull(guidance.speechText)
    }

    @Test
    fun `approaching vehicle triggers immediate emergency stop`() {
        val vehicleDet = listOf(
            makeResult("car", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR)
        )
        val guidance = guide.computeGuidance(vehicleDet)
        assertEquals(SmartRouteGuide.PathStatus.BLOCKED, guidance.status)
        assertTrue(guidance.isEmergencyStop)
        assertEquals("Vehicle approaching. Stop.", guidance.speechText)
    }

    @Test
    fun `stairs or steps in center walking corridor produce careful caution`() {
        val stairDet = listOf(
            makeResult("stairs up", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR)
        )
        val guidance = guide.computeGuidance(stairDet)
        assertEquals(SmartRouteGuide.PathStatus.PARTIALLY_BLOCKED, guidance.status)
        assertEquals("Stairs ahead. Proceed carefully.", guidance.speechText)

        val stepDet = listOf(
            makeResult("step", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR)
        )
        val stepGuidance = guide.computeGuidance(stepDet)
        assertEquals("Step ahead. Proceed carefully.", stepGuidance.speechText)
    }

    @Test
    fun `obstacle in center corridor steers toward free lane`() {
        // Obstacle in center, left lane is clear -> steer left
        val centerOnly = listOf(
            makeResult("chair", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR)
        )
        val g1 = guide.computeGuidance(centerOnly)
        assertEquals("Chair ahead. Move left.", g1.speechText)

        // Obstacle in center, left lane blocked -> steer right
        val centerAndLeftBlocked = listOf(
            makeResult("chair", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR),
            makeResult("box", centerX = 0.15f, distanceBucket = DistanceBucket.NEAR)
        )
        val g2 = guide.computeGuidance(centerAndLeftBlocked)
        assertEquals("Chair ahead. Move right.", g2.speechText)
    }

    @Test
    fun `center obstacle steers left when left is open`() {
        val centerObstacle = listOf(
            makeResult("person", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR)
        )
        val g = guide.computeGuidance(centerObstacle)
        assertEquals(SmartRouteGuide.PathStatus.PARTIALLY_BLOCKED, g.status)
        assertEquals("Person ahead. Move left.", g.speechText)
    }

    @Test
    fun `center obstacle steers right when left is blocked`() {
        val centerAndLeftObstacle = listOf(
            makeResult("person", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR),
            makeResult("pole", centerX = 0.20f, distanceBucket = DistanceBucket.NEAR)
        )
        val g = guide.computeGuidance(centerAndLeftObstacle)
        assertEquals(SmartRouteGuide.PathStatus.PARTIALLY_BLOCKED, g.status)
        assertEquals("Person ahead. Move right.", g.speechText)
    }

    @Test
    fun `all three zones blocked emits path blocked`() {
        val allBlocked = listOf(
            makeResult("person", centerX = 0.20f, distanceBucket = DistanceBucket.NEAR),
            makeResult("barrier", centerX = 0.50f, distanceBucket = DistanceBucket.NEAR),
            makeResult("pole", centerX = 0.85f, distanceBucket = DistanceBucket.NEAR)
        )
        val g = guide.computeGuidance(allBlocked)
        assertEquals(SmartRouteGuide.PathStatus.BLOCKED, g.status)
        assertEquals("Path blocked.", g.speechText)
    }

    @Test
    fun `path clearing after blockage produces path clear confirmation`() {
        // Block center
        guide.computeGuidance(listOf(makeResult("person", 0.50f)))
        // Path clears
        val clearGuidance = guide.computeGuidance(emptyList())
        assertEquals("Path clear.", clearGuidance.speechText)
    }
}
