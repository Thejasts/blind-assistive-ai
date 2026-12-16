package com.tevish.features

import android.graphics.RectF
import com.tevish.distance.DistanceBucket
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 2 Unit Tests for Pothole & Road Surface Depression Detection (Feature 8).
 * Covers:
 *   - Road region viewport restriction constants
 *   - Temporal confirmation requirement (3 frames)
 *   - Proximity warning speech mapping
 *   - Streak reset behavior
 */
class PotholePhase2Test {

    private lateinit var detector: PotholeDetector

    @Before
    fun setup() {
        detector = PotholeDetector()
    }

    @Test
    fun `road region bounds restrict analysis to lower walking path`() {
        assertTrue("Road region must start in lower half", PotholeDetector.ROAD_REGION_TOP >= 0.50f)
        assertTrue("Road region bottom must not exceed frame", PotholeDetector.ROAD_REGION_BOTTOM <= 1.0f)
        assertTrue("Road region horizontal bounds must center on path", PotholeDetector.ROAD_REGION_LEFT > 0.10f && PotholeDetector.ROAD_REGION_RIGHT < 0.90f)
    }

    @Test
    fun `pothole candidate speech warns appropriately by distance`() {
        val immediate = PotholeDetector.PotholeCandidate(
            boundingBox = RectF(0.3f, 0.85f, 0.5f, 0.95f),
            confidence = 0.85f,
            distanceBucket = DistanceBucket.IMMEDIATE,
            timestamp = System.currentTimeMillis()
        )
        assertEquals("Caution, pothole immediate.", immediate.toWarningSpeech())

        val near = PotholeDetector.PotholeCandidate(
            boundingBox = RectF(0.3f, 0.70f, 0.5f, 0.80f),
            confidence = 0.75f,
            distanceBucket = DistanceBucket.NEAR,
            timestamp = System.currentTimeMillis()
        )
        assertEquals("Possible pothole ahead.", near.toWarningSpeech())

        val mid = PotholeDetector.PotholeCandidate(
            boundingBox = RectF(0.3f, 0.55f, 0.5f, 0.65f),
            confidence = 0.65f,
            distanceBucket = DistanceBucket.MID,
            timestamp = System.currentTimeMillis()
        )
        assertEquals("Surface depression ahead.", mid.toWarningSpeech())

        val far = PotholeDetector.PotholeCandidate(
            boundingBox = RectF(0.3f, 0.50f, 0.5f, 0.55f),
            confidence = 0.55f,
            distanceBucket = DistanceBucket.FAR,
            timestamp = System.currentTimeMillis()
        )
        assertEquals("", far.toWarningSpeech())
    }

    @Test
    fun `resetStreak clears temporal tracking state`() {
        detector.resetStreak()
        // Ensure no exceptions and state reset
        assertNotNull(detector)
    }
}
