package com.tevish.distance

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for HeightTable.
 */
class HeightTableTest {

    @Test
    fun `person height is 1_70m`() {
        assertEquals(1.70f, HeightTable.getHeight("person"), 0.01f)
    }

    @Test
    fun `car height is 1_50m`() {
        assertEquals(1.50f, HeightTable.getHeight("car"), 0.01f)
    }

    @Test
    fun `chair height is 0_90m`() {
        assertEquals(0.90f, HeightTable.getHeight("chair"), 0.01f)
    }

    @Test
    fun `door height is 2_00m`() {
        assertEquals(2.00f, HeightTable.getHeight("door"), 0.01f)
    }

    @Test
    fun `bottle height is 0_25m`() {
        assertEquals(0.25f, HeightTable.getHeight("bottle"), 0.01f)
    }

    @Test
    fun `dog height is 0_50m`() {
        assertEquals(0.50f, HeightTable.getHeight("dog"), 0.01f)
    }

    @Test
    fun `unknown object returns default height`() {
        assertEquals(0.50f, HeightTable.getHeight("unknown_object"), 0.01f)
    }

    @Test
    fun `label lookup is case insensitive`() {
        assertEquals(HeightTable.getHeight("person"), HeightTable.getHeight("Person"), 0.01f)
        assertEquals(HeightTable.getHeight("car"), HeightTable.getHeight("CAR"), 0.01f)
    }

    @Test
    fun `hasHeight returns true for known objects`() {
        assertTrue(HeightTable.hasHeight("person"))
        assertTrue(HeightTable.hasHeight("car"))
        assertTrue(HeightTable.hasHeight("bicycle"))
    }

    @Test
    fun `hasHeight returns false for unknown objects`() {
        assertFalse(HeightTable.hasHeight("spaceship"))
        assertFalse(HeightTable.hasHeight(""))
    }
}
