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
 * Phase 2 Unit Tests for Improved Object Finder (Feature 11).
 * Covers:
 *   - 5-zone horizontal directional guidance (STRONG_LEFT, LEFT, CENTER, RIGHT, STRONG_RIGHT)
 *   - Target locking across frames to prevent hopping
 *   - Distance integration and proximity cues ("ahead, near")
 *   - Confirmation chime gating
 */
class ObjectFinderPhase2Test {

    private lateinit var finder: ObjectFinder

    @Before
    fun setup() {
        finder = ObjectFinder()
    }

    @Test
    fun `directional guidance evaluates 5 distinct horizontal zones`() {
        finder.startSearch("bottle")

        // 1. Far Left (STRONG_LEFT) -> centerX = 0.15f
        val strongLeftDet = listOf(
            DetectionResult(
                Detection("water bottle", 0.9f, RectF(0.05f, 0.3f, 0.25f, 0.7f), 100L, explicitCenterX = 0.15f),
                Direction.FAR_LEFT,
                DistanceBucket.MID
            )
        )
        val res1 = finder.evaluate(strongLeftDet)
        assertNotNull(res1)
        assertEquals(ObjectFinder.GuidanceDirection.STRONG_LEFT, res1?.direction)
        assertFalse(res1!!.isCentered)
        assertTrue(res1.speechText?.contains("Turn left") == true)

        // 2. Slightly Left (LEFT) -> centerX = 0.35f
        val leftDet = listOf(
            DetectionResult(
                Detection("water bottle", 0.9f, RectF(0.25f, 0.3f, 0.45f, 0.7f), 100L, explicitCenterX = 0.35f),
                Direction.LEFT,
                DistanceBucket.MID
            )
        )
        val res2 = finder.evaluate(leftDet)
        assertNotNull(res2)
        assertEquals(ObjectFinder.GuidanceDirection.LEFT, res2?.direction)

        // 3. Center (CENTER) -> centerX = 0.50f
        val centerDet = listOf(
            DetectionResult(
                Detection("water bottle", 0.9f, RectF(0.40f, 0.3f, 0.60f, 0.7f), 100L, explicitCenterX = 0.50f),
                Direction.AHEAD,
                DistanceBucket.MID
            )
        )
        val res3 = finder.evaluate(centerDet)
        assertNotNull(res3)
        assertEquals(ObjectFinder.GuidanceDirection.CENTER, res3?.direction)
        assertTrue(res3!!.isCentered)
        assertTrue(res3.shouldPlayConfirmationTone)

        // 4. Slightly Right (RIGHT) -> centerX = 0.65f
        val rightDet = listOf(
            DetectionResult(
                Detection("water bottle", 0.9f, RectF(0.55f, 0.3f, 0.75f, 0.7f), 100L, explicitCenterX = 0.65f),
                Direction.RIGHT,
                DistanceBucket.MID
            )
        )
        val res4 = finder.evaluate(rightDet)
        assertNotNull(res4)
        assertEquals(ObjectFinder.GuidanceDirection.RIGHT, res4?.direction)

        // 5. Far Right (STRONG_RIGHT) -> centerX = 0.85f
        val strongRightDet = listOf(
            DetectionResult(
                Detection("water bottle", 0.9f, RectF(0.75f, 0.3f, 0.95f, 0.7f), 100L, explicitCenterX = 0.85f),
                Direction.FAR_RIGHT,
                DistanceBucket.MID
            )
        )
        val res5 = finder.evaluate(strongRightDet)
        assertNotNull(res5)
        assertEquals(ObjectFinder.GuidanceDirection.STRONG_RIGHT, res5?.direction)
    }

    @Test
    fun `centered and near object produces ahead near speech`() {
        finder.startSearch("bottle")

        val nearCenterDet = listOf(
            DetectionResult(
                Detection("bottle", 0.95f, RectF(0.40f, 0.2f, 0.60f, 0.8f), 100L, explicitCenterX = 0.50f),
                Direction.AHEAD,
                DistanceBucket.NEAR
            )
        )

        val res = finder.evaluate(nearCenterDet)
        assertNotNull(res)
        assertTrue(res!!.isCentered)
        assertTrue(res.speechText?.contains("ahead, near") == true)
        assertTrue(res.shouldPlayConfirmationTone)
    }

    @Test
    fun `target locking persists on selected target between frames`() {
        finder.startSearch("bottle")

        // Frame 1: Two bottles detected (A at 0.50, B at 0.85)
        val frame1 = listOf(
            DetectionResult(
                Detection("bottle", 0.92f, RectF(0.45f, 0.3f, 0.55f, 0.7f), 100L, explicitCenterX = 0.50f, explicitCenterY = 0.50f),
                Direction.AHEAD,
                DistanceBucket.MID
            ),
            DetectionResult(
                Detection("bottle", 0.85f, RectF(0.80f, 0.3f, 0.90f, 0.7f), 100L, explicitCenterX = 0.85f, explicitCenterY = 0.50f),
                Direction.FAR_RIGHT,
                DistanceBucket.MID
            )
        )

        val res1 = finder.evaluate(frame1)
        assertNotNull(res1)
        assertEquals(ObjectFinder.FindState.TARGET_LOCKED, finder.state.value)
        assertEquals(ObjectFinder.GuidanceDirection.CENTER, res1?.direction)

        // Frame 2: Both bottles still present, slightly shifted
        val frame2 = listOf(
            DetectionResult(
                Detection("bottle", 0.80f, RectF(0.48f, 0.3f, 0.58f, 0.7f), 101L, explicitCenterX = 0.52f, explicitCenterY = 0.50f),
                Direction.AHEAD,
                DistanceBucket.MID
            ),
            DetectionResult(
                Detection("bottle", 0.99f, RectF(0.80f, 0.3f, 0.90f, 0.7f), 101L, explicitCenterX = 0.85f, explicitCenterY = 0.50f),
                Direction.FAR_RIGHT,
                DistanceBucket.MID
            )
        )

        // Despite bottle B having higher confidence (0.99), lock should stick to bottle A (centerX ~0.52)
        val res2 = finder.evaluate(frame2)
        assertNotNull(res2)
        assertEquals(ObjectFinder.GuidanceDirection.CENTER, res2?.direction)
    }
}
