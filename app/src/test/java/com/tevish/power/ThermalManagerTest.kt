package com.tevish.power

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 4 Unit Tests for ThermalManager.
 * Covers:
 *   - Thermal state transitions (NORMAL, LIGHT, MODERATE, SEVERE, CRITICAL)
 *   - Progressive FPS throttling (15 -> 12 -> 10 -> 5 -> 3)
 *   - Secondary feature allowance gating
 *   - User warning generation with cooldown
 */
class ThermalManagerTest {

    private lateinit var thermalManager: ThermalManager

    @Before
    fun setup() {
        thermalManager = ThermalManager()
    }

    @Test
    fun `normal thermal state maintains full frame rate and features`() {
        thermalManager.updateState(ThermalManager.ThermalState.NORMAL)
        assertEquals(15, thermalManager.getRecommendedFps())
        assertTrue(thermalManager.isSecondaryFeatureAllowed())
        assertNull(thermalManager.profile.value.userWarning)
    }

    @Test
    fun `light thermal state slightly reduces frame rate`() {
        thermalManager.updateState(ThermalManager.ThermalState.LIGHT)
        assertEquals(12, thermalManager.getRecommendedFps())
        assertTrue(thermalManager.isSecondaryFeatureAllowed())
    }

    @Test
    fun `moderate thermal state issues warning and throttles to 10 FPS`() {
        thermalManager.updateState(ThermalManager.ThermalState.MODERATE)
        assertEquals(10, thermalManager.getRecommendedFps())
        assertTrue(thermalManager.isSecondaryFeatureAllowed())
        assertEquals(ThermalManager.MSG_DEVICE_WARM, thermalManager.profile.value.userWarning)
    }

    @Test
    fun `severe thermal state disables secondary perception features`() {
        thermalManager.updateState(ThermalManager.ThermalState.SEVERE)
        assertEquals(5, thermalManager.getRecommendedFps())
        assertFalse(thermalManager.isSecondaryFeatureAllowed())
    }

    @Test
    fun `critical thermal state reduces to emergency low-power 3 FPS`() {
        thermalManager.updateState(ThermalManager.ThermalState.CRITICAL)
        assertEquals(3, thermalManager.getRecommendedFps())
        assertFalse(thermalManager.isSecondaryFeatureAllowed())
    }
}
