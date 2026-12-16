package com.tevish.power

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.nio.ByteBuffer

class AdaptiveFpsControllerTest {

    private lateinit var controller: AdaptiveFpsController

    @Before
    fun setup() {
        controller = AdaptiveFpsController(minFps = 3, maxFps = 15, motionThreshold = 10f)
    }

    @Test
    fun `initial target FPS defaults to maxFps`() {
        assertEquals(15, controller.currentTargetFps)
    }

    @Test
    fun `static identical frames drop target FPS to minFps`() {
        val width = 64
        val height = 64
        val buffer = ByteBuffer.allocate(width * height)
        for (i in 0 until width * height) {
            buffer.put(128.toByte())
        }

        // Send two identical frames
        controller.updateMotion(buffer, width, height, width)
        controller.updateMotion(buffer, width, height, width)

        assertEquals(3, controller.currentTargetFps)
    }

    @Test
    fun `high motion frames increase target FPS to maxFps`() {
        val width = 64
        val height = 64

        val darkBuffer = ByteBuffer.allocate(width * height)
        for (i in 0 until width * height) darkBuffer.put(20.toByte())

        val lightBuffer = ByteBuffer.allocate(width * height)
        for (i in 0 until width * height) lightBuffer.put(200.toByte())

        controller.updateMotion(darkBuffer, width, height, width)
        controller.updateMotion(lightBuffer, width, height, width)

        assertEquals(15, controller.currentTargetFps)
    }
}
