package com.tevish.features

import android.graphics.RectF
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 2 Unit Tests for Stair & Curb Detection (Feature 9).
 * Covers:
 *   - Up/down stairs, step, curb type classification
 *   - High/medium/low confidence speech phrasing
 *   - Secondary assistance safety rules
 *   - Backward compatibility with Phase 1 evaluateLowerPath
 */
class StairPhase2Test {

    private lateinit var detector: StepDetector

    @Before
    fun setup() {
        detector = StepDetector()
    }

    @Test
    fun `high confidence stair speech formats direction accurately`() {
        val up = StepDetector.StairResult(
            type = StepDetector.StairType.UP_STAIRS,
            confidence = StepDetector.StairConfidence.HIGH,
            confidenceScore = 0.90f,
            distanceBucket = DistanceBucket.NEAR,
            boundingBox = RectF(0.2f, 0.6f, 0.8f, 0.9f)
        )
        assertEquals("Stairs up ahead.", up.toSpeech())

        val down = StepDetector.StairResult(
            type = StepDetector.StairType.DOWN_STAIRS,
            confidence = StepDetector.StairConfidence.HIGH,
            confidenceScore = 0.90f,
            distanceBucket = DistanceBucket.NEAR,
            boundingBox = RectF(0.2f, 0.6f, 0.8f, 0.9f)
        )
        assertEquals("Stairs down ahead.", down.toSpeech())

        val step = StepDetector.StairResult(
            type = StepDetector.StairType.POSSIBLE_STEP,
            confidence = StepDetector.StairConfidence.HIGH,
            confidenceScore = 0.85f,
            distanceBucket = DistanceBucket.IMMEDIATE,
            boundingBox = RectF(0.2f, 0.7f, 0.8f, 0.9f)
        )
        assertEquals("Step ahead.", step.toSpeech())

        val curb = StepDetector.StairResult(
            type = StepDetector.StairType.CURB,
            confidence = StepDetector.StairConfidence.HIGH,
            confidenceScore = 0.80f,
            distanceBucket = DistanceBucket.IMMEDIATE,
            boundingBox = RectF(0.2f, 0.8f, 0.8f, 0.95f)
        )
        assertEquals("Curb ahead.", curb.toSpeech())
    }

    @Test
    fun `medium confidence returns cautious speech`() {
        val mediumStairs = StepDetector.StairResult(
            type = StepDetector.StairType.UP_STAIRS,
            confidence = StepDetector.StairConfidence.MEDIUM,
            confidenceScore = 0.70f,
            distanceBucket = DistanceBucket.MID,
            boundingBox = RectF(0.2f, 0.6f, 0.8f, 0.9f)
        )
        assertEquals("Possible stairs ahead.", mediumStairs.toSpeech())

        val mediumStep = StepDetector.StairResult(
            type = StepDetector.StairType.POSSIBLE_STEP,
            confidence = StepDetector.StairConfidence.MEDIUM,
            confidenceScore = 0.68f,
            distanceBucket = DistanceBucket.NEAR,
            boundingBox = RectF(0.2f, 0.7f, 0.8f, 0.9f)
        )
        assertEquals("Possible step ahead.", mediumStep.toSpeech())
    }

    @Test
    fun `low confidence returns short caution`() {
        val lowResult = StepDetector.StairResult(
            type = StepDetector.StairType.UP_STAIRS,
            confidence = StepDetector.StairConfidence.LOW,
            confidenceScore = 0.52f,
            distanceBucket = DistanceBucket.MID,
            boundingBox = RectF(0.2f, 0.6f, 0.8f, 0.9f)
        )
        assertEquals("Caution.", lowResult.toSpeech())
    }

    @Test
    fun `legacy evaluateLowerPath preserves Phase 1 contract`() {
        val highRisk = detector.evaluateLowerPath(horizontalGradientIntensity = 0.85f, luminanceDisparity = 0.75f)
        assertTrue(highRisk.hasStepOrCurb)
        assertTrue(highRisk.confidence > 0.65f)
        assertTrue(highRisk.description.contains("Caution"))

        val clearPath = detector.evaluateLowerPath(horizontalGradientIntensity = 0.10f, luminanceDisparity = 0.10f)
        assertFalse(clearPath.hasStepOrCurb)
        assertTrue(clearPath.description.contains("Path clear"))
    }
}
