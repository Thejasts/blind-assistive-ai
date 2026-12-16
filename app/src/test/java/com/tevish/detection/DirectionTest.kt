package com.tevish.detection

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for Direction calculation.
 *
 * Verifies that bounding box center X positions map to the correct
 * directional buckets.
 */
class DirectionTest {

    @Test
    fun `centerX 0_0 maps to FAR_LEFT`() {
        assertEquals(Direction.FAR_LEFT, Direction.fromCenterX(0.0f))
    }

    @Test
    fun `centerX 0_10 maps to FAR_LEFT`() {
        assertEquals(Direction.FAR_LEFT, Direction.fromCenterX(0.10f))
    }

    @Test
    fun `centerX 0_14 maps to FAR_LEFT`() {
        assertEquals(Direction.FAR_LEFT, Direction.fromCenterX(0.14f))
    }

    @Test
    fun `centerX 0_15 maps to LEFT`() {
        assertEquals(Direction.LEFT, Direction.fromCenterX(0.15f))
    }

    @Test
    fun `centerX 0_25 maps to LEFT`() {
        assertEquals(Direction.LEFT, Direction.fromCenterX(0.25f))
    }

    @Test
    fun `centerX 0_34 maps to LEFT`() {
        assertEquals(Direction.LEFT, Direction.fromCenterX(0.34f))
    }

    @Test
    fun `centerX 0_35 maps to AHEAD`() {
        assertEquals(Direction.AHEAD, Direction.fromCenterX(0.35f))
    }

    @Test
    fun `centerX 0_50 maps to AHEAD`() {
        assertEquals(Direction.AHEAD, Direction.fromCenterX(0.50f))
    }

    @Test
    fun `centerX 0_64 maps to AHEAD`() {
        assertEquals(Direction.AHEAD, Direction.fromCenterX(0.64f))
    }

    @Test
    fun `centerX 0_65 maps to RIGHT`() {
        assertEquals(Direction.RIGHT, Direction.fromCenterX(0.65f))
    }

    @Test
    fun `centerX 0_75 maps to RIGHT`() {
        assertEquals(Direction.RIGHT, Direction.fromCenterX(0.75f))
    }

    @Test
    fun `centerX 0_84 maps to RIGHT`() {
        assertEquals(Direction.RIGHT, Direction.fromCenterX(0.84f))
    }

    @Test
    fun `centerX 0_85 maps to FAR_RIGHT`() {
        assertEquals(Direction.FAR_RIGHT, Direction.fromCenterX(0.85f))
    }

    @Test
    fun `centerX 1_0 maps to FAR_RIGHT`() {
        assertEquals(Direction.FAR_RIGHT, Direction.fromCenterX(1.0f))
    }

    @Test
    fun `direction labels are lowercase`() {
        assertEquals("far left", Direction.FAR_LEFT.label)
        assertEquals("left", Direction.LEFT.label)
        assertEquals("ahead", Direction.AHEAD.label)
        assertEquals("right", Direction.RIGHT.label)
        assertEquals("far right", Direction.FAR_RIGHT.label)
    }
}
