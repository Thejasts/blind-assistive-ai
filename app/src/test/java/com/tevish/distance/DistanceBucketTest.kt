package com.tevish.distance

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for DistanceBucket classification.
 */
class DistanceBucketTest {

    @Test
    fun `distance 0_5m maps to IMMEDIATE`() {
        assertEquals(DistanceBucket.IMMEDIATE, DistanceBucket.fromDistance(0.5f))
    }

    @Test
    fun `distance 0_99m maps to IMMEDIATE`() {
        assertEquals(DistanceBucket.IMMEDIATE, DistanceBucket.fromDistance(0.99f))
    }

    @Test
    fun `distance 1_0m maps to NEAR`() {
        assertEquals(DistanceBucket.NEAR, DistanceBucket.fromDistance(1.0f))
    }

    @Test
    fun `distance 2_0m maps to NEAR`() {
        assertEquals(DistanceBucket.NEAR, DistanceBucket.fromDistance(2.0f))
    }

    @Test
    fun `distance 2_99m maps to NEAR`() {
        assertEquals(DistanceBucket.NEAR, DistanceBucket.fromDistance(2.99f))
    }

    @Test
    fun `distance 3_0m maps to MID`() {
        assertEquals(DistanceBucket.MID, DistanceBucket.fromDistance(3.0f))
    }

    @Test
    fun `distance 5_0m maps to MID`() {
        assertEquals(DistanceBucket.MID, DistanceBucket.fromDistance(5.0f))
    }

    @Test
    fun `distance 5_99m maps to MID`() {
        assertEquals(DistanceBucket.MID, DistanceBucket.fromDistance(5.99f))
    }

    @Test
    fun `distance 6_0m maps to FAR`() {
        assertEquals(DistanceBucket.FAR, DistanceBucket.fromDistance(6.0f))
    }

    @Test
    fun `distance 20_0m maps to FAR`() {
        assertEquals(DistanceBucket.FAR, DistanceBucket.fromDistance(20.0f))
    }

    @Test
    fun `bucket labels are human readable`() {
        assertEquals("immediate", DistanceBucket.IMMEDIATE.label)
        assertEquals("near", DistanceBucket.NEAR.label)
        assertEquals("mid range", DistanceBucket.MID.label)
        assertEquals("far", DistanceBucket.FAR.label)
    }
}
