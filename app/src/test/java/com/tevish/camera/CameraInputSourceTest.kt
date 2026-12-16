package com.tevish.camera

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import com.tevish.detection.Detection
import com.tevish.detection.ObjectDetector
import com.tevish.distance.DistanceModule
import com.tevish.telemetry.LatencyTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CameraInputSourceTest {

    private fun createTestBitmap(): Bitmap {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val field = unsafeClass.getDeclaredField("theUnsafe")
        field.isAccessible = true
        val unsafe = field.get(null)
        val allocateMethod = unsafeClass.getMethod("allocateInstance", Class::class.java)
        return allocateMethod.invoke(unsafe, Bitmap::class.java) as Bitmap
    }

    private class MockDetector(
        private val mockDetections: List<Detection> = listOf(
            Detection("person", 0.85f, RectF(0.4f, 0.2f, 0.6f, 0.8f), System.currentTimeMillis())
        )
    ) : ObjectDetector {
        override suspend fun detect(frame: ImageProxy): List<Detection> = mockDetections
        override suspend fun detect(bitmap: Bitmap): List<Detection> = mockDetections
        override fun close() {}
        override fun isReady(): Boolean = true
        override fun getActiveDelegateName(): String = "CPU"
    }

    @Test
    fun `test CameraInputSource source types`() {
        val simInput = SimulationInput("http://127.0.0.1:8088/frame")
        assertEquals(CameraInputSource.SourceType.SIMULATION, simInput.sourceType)
        assertFalse(simInput.isRunning)

        val tempDir = File("build/tmp/test_frames")
        val videoInput = VideoFileInput(tempDir)
        assertEquals(CameraInputSource.SourceType.VIDEO_FILE, videoInput.sourceType)
        assertFalse(videoInput.isRunning)
    }

    @Test
    fun `test SimulationInput start and stop lifecycle`() {
        val simInput = SimulationInput("http://127.0.0.1:8088/frame")
        var frameReceived = false

        simInput.start { _, _ -> frameReceived = true }
        assertTrue(simInput.isRunning)

        simInput.stop()
        assertFalse(simInput.isRunning)
        assertFalse(frameReceived)
    }

    @Test
    fun `test VideoFileInput start and stop with empty directory`() {
        val tempDir = File("build/tmp/empty_frames")
        tempDir.mkdirs()
        val videoInput = VideoFileInput(tempDir)

        videoInput.start { _, _ -> }
        assertTrue(videoInput.isRunning)

        videoInput.stop()
        assertFalse(videoInput.isRunning)
    }

    @Test
    fun `test Custom CameraInputSource mock dispatch`() {
        var deliveredFrames = 0
        val mockSource = object : CameraInputSource {
            override val sourceType = CameraInputSource.SourceType.SIMULATION
            override var isRunning = false

            override fun start(onFrame: (Bitmap, Long) -> Unit) {
                isRunning = true
                val bmp = createTestBitmap()
                onFrame(bmp, System.currentTimeMillis())
                deliveredFrames++
            }

            override fun stop() {
                isRunning = false
            }
        }

        mockSource.start { _, _ -> }
        assertTrue(mockSource.isRunning)
        assertEquals(1, deliveredFrames)
        mockSource.stop()
        assertFalse(mockSource.isRunning)
    }

    @Test
    fun `test FrameProcessor processFrame with Bitmap input`() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Default)
        val detector = MockDetector()
        val distanceModule = DistanceModule()
        val latencyTracker = LatencyTracker()

        val processor = FrameProcessor(
            detector = detector,
            distanceModule = distanceModule,
            latencyTracker = latencyTracker,
            scope = scope
        )

        assertTrue(processor.isProcessing())

        val testBitmap = createTestBitmap()
        processor.processFrame(testBitmap, 1000L)

        delay(100)

        // Verify processor handles pause and resume
        processor.pause()
        assertFalse(processor.isProcessing())
        processor.resume()
        assertTrue(processor.isProcessing())
    }
}
