package com.tevish.power

import android.util.Log
import java.nio.ByteBuffer
import kotlin.math.abs

/**
 * Adaptive FPS Controller — throttles frame rate based on scene activity.
 *
 * Principles:
 *   - Static scene (user seated, room still) → throttle to ~3-5 FPS (saves battery & heat)
 *   - Dynamic scene (user walking, objects moving) → scale up to ~15 FPS
 *
 * Employs lightweight pixel subsampling differences on the Y plane to minimize CPU overhead.
 */
class AdaptiveFpsController(
    private val minFps: Int = 3,
    private val maxFps: Int = 15,
    private val motionThreshold: Float = 12.0f
) {

    companion object {
        private const val TAG = "AdaptiveFpsController"
        private const val SAMPLE_STEP = 16 // Downsample grid
    }

    private var previousSamples: IntArray? = null
    private var lastProcessTimestamp = 0L

    @Volatile
    var currentTargetFps: Int = maxFps
        private set

    /**
     * Determines whether the current incoming frame should be analyzed or dropped
     * based on the dynamically adapted frame rate.
     */
    fun shouldProcessFrame(): Boolean {
        val now = System.currentTimeMillis()
        val minIntervalMs = 1000L / currentTargetFps

        return if (now - lastProcessTimestamp >= minIntervalMs) {
            lastProcessTimestamp = now
            true
        } else {
            false
        }
    }

    /**
     * Estimates motion delta between the current frame buffer and previous sample buffer.
     * Updates target FPS accordingly.
     *
     * @param buffer Luminance buffer (e.g. Y plane of YUV or grayscale byte buffer)
     * @param width Frame width
     * @param height Frame height
     * @param rowStride Row stride of the plane
     */
    fun updateMotion(buffer: ByteBuffer, width: Int, height: Int, rowStride: Int) {
        val sampleCols = width / SAMPLE_STEP
        val sampleRows = height / SAMPLE_STEP
        val totalSamples = sampleCols * sampleRows
        if (totalSamples <= 0) return

        val currentSamples = IntArray(totalSamples)
        var sampleIndex = 0

        buffer.rewind()
        val remaining = buffer.remaining()

        for (r in 0 until sampleRows) {
            val rowOffset = r * SAMPLE_STEP * rowStride
            for (c in 0 until sampleCols) {
                val offset = rowOffset + (c * SAMPLE_STEP)
                if (offset < remaining) {
                    val pixel = buffer.get(offset).toInt() and 0xFF
                    currentSamples[sampleIndex++] = pixel
                }
            }
        }

        val prev = previousSamples
        if (prev != null && prev.size == currentSamples.size) {
            var totalDiff = 0L
            for (i in 0 until totalSamples) {
                totalDiff += abs(currentSamples[i] - prev[i])
            }
            val averageDiff = totalDiff.toFloat() / totalSamples

            // Adjust target FPS based on motion
            currentTargetFps = if (averageDiff > motionThreshold) {
                maxFps
            } else {
                minFps
            }
        }

        previousSamples = currentSamples
    }

    /**
     * Resets motion history.
     */
    fun reset() {
        previousSamples = null
        currentTargetFps = maxFps
        lastProcessTimestamp = 0L
    }
}
