package com.tevish.distance

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for DistanceModule's distance estimation logic.
 */
class DistanceModuleTest {

    private lateinit var module: DistanceModule

    @Before
    fun setUp() {
        module = DistanceModule()
    }

    @Test
    fun `person at large bbox height is NEAR or IMMEDIATE`() {
        // Large bounding box = close object
        val bucket = module.estimateBucket("person", 0.8f)
        assertTrue(bucket == DistanceBucket.NEAR || bucket == DistanceBucket.IMMEDIATE)
    }

    @Test
    fun `person at medium bbox height is NEAR`() {
        val bucket = module.estimateBucket("person", 0.3f)
        // Should be around 2-3m → NEAR
        assertTrue(bucket == DistanceBucket.NEAR || bucket == DistanceBucket.MID)
    }

    @Test
    fun `person at small bbox height is FAR`() {
        val bucket = module.estimateBucket("person", 0.05f)
        // Should be far away
        assertTrue(bucket == DistanceBucket.MID || bucket == DistanceBucket.FAR)
    }

    @Test
    fun `car at large bbox height is IMMEDIATE or NEAR`() {
        val bucket = module.estimateBucket("car", 0.7f)
        assertTrue(bucket == DistanceBucket.IMMEDIATE || bucket == DistanceBucket.NEAR)
    }

    @Test
    fun `bottle at large bbox height is IMMEDIATE`() {
        // Bottle is small (0.25m), even a large bbox = close
        val bucket = module.estimateBucket("bottle", 0.5f)
        assertEquals(DistanceBucket.IMMEDIATE, bucket)
    }

    @Test
    fun `very small bbox returns FAR`() {
        val bucket = module.estimateBucket("person", 0.01f)
        assertEquals(DistanceBucket.FAR, bucket)
    }

    @Test
    fun `zero bbox height returns FAR as default`() {
        val bucket = module.estimateBucket("person", 0.0f)
        assertEquals(DistanceBucket.FAR, bucket)
    }

    @Test
    fun `negative bbox height returns FAR as default`() {
        val bucket = module.estimateBucket("person", -0.1f)
        assertEquals(DistanceBucket.FAR, bucket)
    }

    @Test
    fun `unknown object uses default height`() {
        // Unknown object uses 0.50m default
        val distance = module.estimateDistance("alien_spaceship", 0.3f)
        assertNotNull(distance)
        assertTrue(distance!! > 0f)
    }

    @Test
    fun `estimateDistance returns null for tiny bbox`() {
        val distance = module.estimateDistance("person", 0.005f)
        assertNull(distance)
    }

    @Test
    fun `distance is clamped to reasonable range`() {
        val distance = module.estimateDistance("person", 0.02f)
        if (distance != null) {
            assertTrue(distance <= 50f)
            assertTrue(distance >= 0.1f)
        }
    }
}
