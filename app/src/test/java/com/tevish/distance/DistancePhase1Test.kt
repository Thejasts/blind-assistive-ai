package com.tevish.distance

import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 1 Distance Estimation & Calibration Unit Tests.
 */
class DistancePhase1Test {

    @Test
    fun `distance buckets map to correct metric safety zones`() {
        assertEquals(DistanceBucket.IMMEDIATE, DistanceBucket.fromDistance(0.5f))
        assertEquals(DistanceBucket.IMMEDIATE, DistanceBucket.fromDistance(0.99f))
        assertEquals(DistanceBucket.NEAR, DistanceBucket.fromDistance(1.0f))
        assertEquals(DistanceBucket.NEAR, DistanceBucket.fromDistance(2.8f))
        assertEquals(DistanceBucket.MID, DistanceBucket.fromDistance(3.1f))
        assertEquals(DistanceBucket.MID, DistanceBucket.fromDistance(5.9f))
        assertEquals(DistanceBucket.FAR, DistanceBucket.fromDistance(6.5f))
        assertEquals(DistanceBucket.FAR, DistanceBucket.fromDistance(15.0f))
    }

    @Test
    fun `invalid or sub-threshold bounding boxes return null and default to FAR`() {
        val distanceModule = DistanceModule()

        // Zero or negative box height
        assertNull(distanceModule.estimateDistance("person", 0.0f))
        assertNull(distanceModule.estimateDistance("person", -0.1f))

        // Below minimum valid bbox height threshold (e.g. 0.01)
        assertNull(distanceModule.estimateDistance("person", 0.01f))

        // Box > 1.0 (invalid normalized bounds)
        assertNull(distanceModule.estimateDistance("person", 1.5f))

        // Estimate bucket fallback for invalid box is safely FAR
        assertEquals(DistanceBucket.FAR, distanceModule.estimateBucket("person", 0.0f))
    }

    @Test
    fun `calibrations exist for all primary Phase 1 classes`() {
        val requiredClasses = listOf("person", "car", "bicycle", "chair", "bottle")
        for (label in requiredClasses) {
            assertTrue("Calibration should exist for $label", HeightTable.hasHeight(label))
            val cal = HeightTable.getCalibration(label)
            assertTrue("Reference height should be positive for $label", cal.referenceHeightMeters > 0f)
            assertTrue("Min bbox height should be sensible", cal.minValidBboxHeight in 0.01f..0.05f)
        }
    }

    @Test
    fun `larger bounding box yields closer distance estimation`() {
        val distanceModule = DistanceModule()

        val nearDist = distanceModule.estimateDistance("person", 0.60f)
        val farDist = distanceModule.estimateDistance("person", 0.15f)

        assertNotNull(nearDist)
        assertNotNull(farDist)
        assertTrue("Higher box should mean closer distance", nearDist!! < farDist!!)
    }
}
