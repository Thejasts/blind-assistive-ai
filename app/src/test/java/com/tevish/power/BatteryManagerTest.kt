package com.tevish.power

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 4 Unit Tests for BatteryManager.
 * Covers:
 *   - Normal, Low, and Critical battery level adaptations
 *   - Target FPS throttling (15 -> 10 -> 5)
 *   - Secondary feature execution scheduling interval (3 -> 6 -> 12)
 */
class BatteryManagerTest {

    private lateinit var batteryManager: BatteryManager

    @Before
    fun setup() {
        batteryManager = BatteryManager()
    }

    @Test
    fun `normal battery level sets 15 FPS and full feature interval`() {
        batteryManager.setSimulatedPercentage(85)
        val profile = batteryManager.profile.value
        assertEquals(BatteryManager.BatteryTier.NORMAL, profile.tier)
        assertEquals(BatteryManager.FPS_NORMAL, batteryManager.getTargetFps())
        assertEquals(3, batteryManager.getSecondaryInterval())
        assertFalse(batteryManager.isCritical())
    }

    @Test
    fun `low battery level reduces FPS to 10 and widens scan interval`() {
        batteryManager.setSimulatedPercentage(18)
        val profile = batteryManager.profile.value
        assertEquals(BatteryManager.BatteryTier.LOW, profile.tier)
        assertEquals(BatteryManager.FPS_LOW, batteryManager.getTargetFps())
        assertEquals(6, batteryManager.getSecondaryInterval())
        assertFalse(batteryManager.isCritical())
    }

    @Test
    fun `critical battery level reduces FPS to 5 and throttles secondary scans`() {
        batteryManager.setSimulatedPercentage(8)
        val profile = batteryManager.profile.value
        assertEquals(BatteryManager.BatteryTier.CRITICAL, profile.tier)
        assertEquals(BatteryManager.FPS_CRITICAL, batteryManager.getTargetFps())
        assertEquals(12, batteryManager.getSecondaryInterval())
        assertTrue(batteryManager.isCritical())
    }

    @Test
    fun `charging state restores full performance profile`() {
        batteryManager.setSimulatedPercentage(12, isCharging = true)
        val profile = batteryManager.profile.value
        assertEquals(BatteryManager.BatteryTier.CHARGING, profile.tier)
        assertEquals(BatteryManager.FPS_NORMAL, batteryManager.getTargetFps())
        assertEquals(3, batteryManager.getSecondaryInterval())
    }
}
