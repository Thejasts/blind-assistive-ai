package com.tevish.navigation

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 4 Unit Tests for IndoorNavigationManager.
 * Covers:
 *   - Offline topological route planning to destinations (Room 101, Room 204, Restroom)
 *   - Step-by-step turn guidance issuance
 *   - Visual landmark observation matching (OCR room tags, stairs)
 *   - Arrival detection and cancellation
 */
class IndoorNavigationManagerTest {

    private lateinit var navManager: IndoorNavigationManager

    @Before
    fun setup() {
        navManager = IndoorNavigationManager()
    }

    @Test
    fun `available destinations contain default building points of interest`() {
        val dests = IndoorNavigationManager.DEFAULT_DESTINATIONS
        assertTrue(dests.contains("Room 101"))
        assertTrue(dests.contains("Room 204"))
        assertTrue(dests.contains("Restroom"))
    }

    @Test
    fun `starting navigation generates initial direction guidance`() {
        val startMsg = navManager.startNavigation("Room 101")
        assertTrue(navManager.isNavigating())
        assertEquals("Room 101", navManager.state.value.destination)
        assertTrue(startMsg.contains("Navigation started to Room 101"))
        assertTrue(startMsg.contains("Continue forward"))
    }

    @Test
    fun `advancing waypoints reaches final destination`() {
        navManager.startNavigation("Room 101")

        // First step: entrance -> corridor_1 ("Continue forward.")
        val step1Msg = navManager.advanceToNextWaypoint()
        assertTrue(step1Msg.contains("Turn right for Room 101"))

        // Second step: corridor_1 -> room_101 ("Turn right for Room 101.") -> arrives
        val arrivalMsg = navManager.advanceToNextWaypoint()
        assertEquals("You have reached Room 101.", arrivalMsg)
        assertEquals(IndoorNavigationManager.NavigationStatus.ARRIVED, navManager.state.value.status)
        assertEquals(100, navManager.state.value.progressPercent)
    }

    @Test
    fun `landmark observation triggers progressive advance`() {
        navManager.startNavigation("Central Stairs")

        // Landmark observed: "corridor"
        val next1 = navManager.onLandmarkObserved("corridor")
        assertNotNull(next1)

        // Landmark observed: "stairs up"
        val arrival = navManager.onLandmarkObserved("stairs up")
        assertNotNull(arrival)
        assertTrue(arrival?.contains("reached Central Stairs") == true)
    }

    @Test
    fun `stopping navigation resets state to idle`() {
        navManager.startNavigation("Restroom")
        assertTrue(navManager.isNavigating())

        navManager.stopNavigation()
        assertFalse(navManager.isNavigating())
        assertEquals(IndoorNavigationManager.NavigationStatus.IDLE, navManager.state.value.status)
        assertEquals("", navManager.state.value.destination)
    }
}
